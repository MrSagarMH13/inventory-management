import { TestBed } from '@angular/core/testing';
import { Subject, of, throwError } from 'rxjs';
import { ApiError } from '../../../core/models/api-error.model';
import { Page } from '../../../core/models/page.model';
import { NotificationService } from '../../../core/services/notification.service';
import { IMPORT_RESULT, SUMMARY, page, product } from '../../../../testing/fixtures';
import { ImportApiService } from '../data-access/import-api.service';
import { ProductApiService } from '../data-access/product-api.service';
import { ExcelFileValidatorService } from '../excel/excel-file-validator.service';
import { FileChecksumService } from '../excel/file-checksum.service';
import { Product } from '../models/product.model';
import { InventoryStore } from './inventory.store';

describe('InventoryStore', () => {
  let store: InventoryStore;
  let productApi: { getProducts: ReturnType<typeof vi.fn>; getSummary: ReturnType<typeof vi.fn> };
  let importApi: { upload: ReturnType<typeof vi.fn>; lookupChecksum: ReturnType<typeof vi.fn>; templateUrl: string };
  let validator: { validate: ReturnType<typeof vi.fn> };
  let checksum: { sha256: ReturnType<typeof vi.fn> };
  let notifications: NotificationService;
  const file = new File(['x'], 'stock.xlsx');
  const serverError = (status: number, code: string): ApiError => ({ status, code, message: `${code} message`, details: [], totalErrors: 0 });

  beforeEach(() => {
    productApi = { getProducts: vi.fn((p: { page: number; size: number }) => of(page([product()], { page: p.page, size: p.size, totalElements: 46 }))), getSummary: vi.fn(() => of(SUMMARY)) };
    importApi = { upload: vi.fn(() => of(IMPORT_RESULT)), lookupChecksum: vi.fn(() => of({ processed: false })), templateUrl: '/t' };
    validator = { validate: vi.fn(async () => ({ valid: true, rowCount: 3 })) };
    checksum = { sha256: vi.fn(async () => 'c'.repeat(64)) };
    TestBed.configureTestingModule({
      providers: [
        InventoryStore,
        { provide: ProductApiService, useValue: productApi },
        { provide: ImportApiService, useValue: importApi },
        { provide: ExcelFileValidatorService, useValue: validator },
        { provide: FileChecksumService, useValue: checksum },
      ],
    });
    store = TestBed.inject(InventoryStore);
    notifications = TestBed.inject(NotificationService);
  });

  describe('loading', () => {
    it('loads the first page sorted by newest purchase plus the summary', () => {
      store.init();
      expect(productApi.getProducts).toHaveBeenCalledWith({ page: 0, size: 10 }, { active: 'purchaseDate', direction: 'desc' });
      expect(store.products()).toHaveLength(1);
      expect(store.totalElements()).toBe(46);
      expect(store.summary()).toEqual(SUMMARY);
      expect(store.loadingProducts()).toBe(false);
    });

    it('resets to the first page when sorting changes', () => {
      store.changePage({ page: 3, size: 25 });
      store.changeSort({ active: 'unitPrice', direction: 'asc' });
      expect(productApi.getProducts).toHaveBeenLastCalledWith({ page: 0, size: 25 }, { active: 'unitPrice', direction: 'asc' });
    });

    it('applies the page returned by the server', () => {
      productApi.getProducts.mockReturnValue(of(page([product()], { page: 2, size: 25 })));
      store.changePage({ page: 2, size: 25 });
      expect(store.page()).toEqual({ page: 2, size: 25 });
    });

    it('cancels a stale request when a newer one starts', () => {
      const first = new Subject<Page<Product>>();
      productApi.getProducts.mockReturnValueOnce(first);
      store.changePage({ page: 1, size: 10 });
      store.changePage({ page: 2, size: 10 });
      first.next(page([product({ sku: 'STALE' })]));
      expect(store.products()[0].sku).toBe('SKU-1');
      expect(first.observed).toBe(false);
    });

    it('exposes load errors', () => {
      productApi.getProducts.mockReturnValue(throwError(() => serverError(500, 'INTERNAL_ERROR')));
      store.init();
      expect(store.loadError()?.code).toBe('INTERNAL_ERROR');
      expect(store.loadingProducts()).toBe(false);
    });

    it('exposes summary errors', () => {
      productApi.getSummary.mockReturnValue(throwError(() => serverError(0, 'NETWORK_ERROR')));
      store.init();
      expect(store.loadingSummary()).toBe(false);
      expect(store.loadError()?.code).toBe('NETWORK_ERROR');
    });
  });

  describe('importFile', () => {
    it('validates, checks the checksum, uploads and refreshes', async () => {
      const success = vi.spyOn(notifications, 'success');
      store.changePage({ page: 3, size: 10 });

      await expect(store.importFile(file)).resolves.toBe(true);

      expect(validator.validate).toHaveBeenCalledWith(file);
      expect(importApi.lookupChecksum).toHaveBeenCalledWith('c'.repeat(64));
      expect(importApi.upload).toHaveBeenCalledWith(file);
      expect(store.lastImport()).toEqual(IMPORT_RESULT);
      expect(store.importing()).toBe(false);
      expect(store.importError()).toBeNull();
      expect(success).toHaveBeenCalledWith('Import complete', IMPORT_RESULT.message);
      expect(productApi.getProducts).toHaveBeenLastCalledWith({ page: 0, size: 10 }, expect.anything());
      expect(productApi.getSummary).toHaveBeenCalled();
    });

    it('stops at client validation without calling the server', async () => {
      const clientError: ApiError = { status: -1, code: 'EXCEL_VALIDATION_FAILED', message: 'bad', details: [{ row: 2, code: 'REQUIRED', message: 'x' }], totalErrors: 1 };
      validator.validate.mockResolvedValue({ valid: false, rowCount: 1, error: clientError });
      const error = vi.spyOn(notifications, 'error');

      await expect(store.importFile(file)).resolves.toBe(false);

      expect(store.importError()).toEqual(clientError);
      expect(checksum.sha256).not.toHaveBeenCalled();
      expect(importApi.upload).not.toHaveBeenCalled();
      expect(error).not.toHaveBeenCalled(); // the page's error panel shows it
    });

    it('rejects a file that was already processed (checksum match)', async () => {
      importApi.lookupChecksum.mockReturnValue(of({ processed: true, importBatch: { id: 1, fileName: 'first.xlsx', checksum: 'c', fileSize: 1, rowCount: 1, importedAt: '2026-12-01T10:00:00Z' } }));

      await expect(store.importFile(file)).resolves.toBe(false);

      expect(importApi.upload).not.toHaveBeenCalled();
      expect(store.importError()?.code).toBe('DUPLICATE_FILE');
      expect(store.importError()?.message).toContain("as 'first.xlsx'");
      expect(store.importError()?.details[0].rejectedValue).toBe('c'.repeat(64));
    });

    it('still uploads when the checksum lookup itself fails (server stays authoritative)', async () => {
      importApi.lookupChecksum.mockReturnValue(throwError(() => serverError(0, 'NETWORK_ERROR')));
      await expect(store.importFile(file)).resolves.toBe(true);
      expect(importApi.upload).toHaveBeenCalled();
    });

    it('shows server side rejections such as duplicate records', async () => {
      importApi.upload.mockReturnValue(throwError(() => serverError(409, 'DUPLICATE_RECORD')));
      await expect(store.importFile(file)).resolves.toBe(false);
      expect(store.importError()?.code).toBe('DUPLICATE_RECORD');
      expect(store.importing()).toBe(false);
    });

    it('normalises unexpected exceptions', async () => {
      checksum.sha256.mockRejectedValue(new Error('crypto unavailable'));
      await expect(store.importFile(file)).resolves.toBe(false);
      expect(store.importError()?.message).toBe('crypto unavailable');
    });

    it('reports progress stages and ignores a second import while busy', async () => {
      let release!: () => void;
      validator.validate.mockReturnValue(new Promise((resolve) => (release = () => resolve({ valid: true, rowCount: 1 }))));
      const first = store.importFile(file);
      expect(store.importStage()).toBe('validating');
      await expect(store.importFile(file)).resolves.toBe(false);
      release();
      await first;
      expect(store.importStage()).toBe('idle');
      expect(importApi.upload).toHaveBeenCalledTimes(1);
    });

    it('can dismiss the import error', async () => {
      importApi.upload.mockReturnValue(throwError(() => serverError(422, 'EXCEL_VALIDATION_FAILED')));
      await store.importFile(file);
      store.dismissImportError();
      expect(store.importError()).toBeNull();
    });
  });
});
