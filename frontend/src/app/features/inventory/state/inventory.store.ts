import { Injectable, computed, inject, signal } from '@angular/core';
import { Subscription, firstValueFrom } from 'rxjs';
import { APP_SETTINGS } from '../../../core/config/app.config';
import { ApiError, CLIENT_ERROR_CODES } from '../../../core/models/api-error.model';
import { PageState, SortState } from '../../../core/models/page.model';
import { NotificationService } from '../../../core/services/notification.service';
import { clientError, toApiError } from '../../../core/utils/api-error.mapper';
import { ImportApiService } from '../data-access/import-api.service';
import { ProductApiService } from '../data-access/product-api.service';
import { ExcelFileValidatorService } from '../excel/excel-file-validator.service';
import { FileChecksumService } from '../excel/file-checksum.service';
import { ImportResult } from '../models/import.model';
import { InventorySummary, Product, ProductSortField } from '../models/product.model';

export type ImportStage = 'idle' | 'validating' | 'checking' | 'uploading';

interface InventoryState {
  products: Product[];
  totalElements: number;
  page: PageState;
  sort: SortState<ProductSortField>;
  summary: InventorySummary | null;
  loadingProducts: boolean;
  loadingSummary: boolean;
  loadError: ApiError | null;
  importStage: ImportStage;
  importError: ApiError | null;
  lastImport: ImportResult | null;
}

export const DEFAULT_SORT: SortState<ProductSortField> = { active: 'purchaseDate', direction: 'desc' };

/**
 * Signal based store for the dashboard: single source of truth for table, summary and the
 * import workflow. Components only read signals and call intent methods.
 */
@Injectable()
export class InventoryStore {
  private readonly productApi = inject(ProductApiService);
  private readonly importApi = inject(ImportApiService);
  private readonly validator = inject(ExcelFileValidatorService);
  private readonly checksum = inject(FileChecksumService);
  private readonly notifications = inject(NotificationService);
  private readonly settings = inject(APP_SETTINGS);

  private readonly state = signal<InventoryState>({
    products: [],
    totalElements: 0,
    page: { page: 0, size: this.settings.defaultPageSize },
    sort: DEFAULT_SORT,
    summary: null,
    loadingProducts: false,
    loadingSummary: false,
    loadError: null,
    importStage: 'idle',
    importError: null,
    lastImport: null,
  });
  private productsRequest?: Subscription;
  private summaryRequest?: Subscription;

  readonly products = computed(() => this.state().products);
  readonly totalElements = computed(() => this.state().totalElements);
  readonly page = computed(() => this.state().page);
  readonly sort = computed(() => this.state().sort);
  readonly summary = computed(() => this.state().summary);
  readonly loadingProducts = computed(() => this.state().loadingProducts);
  readonly loadingSummary = computed(() => this.state().loadingSummary);
  readonly loadError = computed(() => this.state().loadError);
  readonly importStage = computed(() => this.state().importStage);
  readonly importing = computed(() => this.state().importStage !== 'idle');
  readonly importError = computed(() => this.state().importError);
  readonly lastImport = computed(() => this.state().lastImport);
  readonly templateUrl = this.importApi.templateUrl;

  init(): void {
    this.loadProducts();
    this.loadSummary();
  }

  refresh(): void {
    this.init();
  }

  changeSort(sort: SortState): void {
    this.patch({ sort: sort as SortState<ProductSortField>, page: { ...this.state().page, page: 0 } });
    this.loadProducts();
  }

  changePage(page: PageState): void {
    this.patch({ page });
    this.loadProducts();
  }

  dismissImportError(): void {
    this.patch({ importError: null });
  }

  /**
   * validate locally → reject already processed files by checksum → upload → refresh.
   * Resolves to true when the file was imported.
   */
  async importFile(file: File): Promise<boolean> {
    if (this.importing()) {
      return false;
    }
    this.patch({ importStage: 'validating', importError: null });
    try {
      const validation = await this.validator.validate(file);
      if (!validation.valid) {
        return this.failImport(validation.error ?? clientError(CLIENT_ERROR_CODES.clientValidation, 'The file is invalid.'));
      }

      this.patch({ importStage: 'checking' });
      const hash = await this.checksum.sha256(file);
      const lookup = await firstValueFrom(this.importApi.lookupChecksum(hash)).catch(() => null);
      if (lookup?.processed) {
        const previous = lookup.importBatch;
        const when = previous ? new Date(previous.importedAt).toLocaleString(this.settings.locale) : 'earlier';
        return this.failImport(
          clientError(
            CLIENT_ERROR_CODES.duplicateFile,
            `This file was already processed on ${when}${previous ? ` as '${previous.fileName}'` : ''}. Nothing was imported.`,
            [{ field: 'checksum', rejectedValue: hash, code: CLIENT_ERROR_CODES.duplicateFile, message: 'A file with the same SHA-256 checksum was imported previously.' }],
          ),
        );
      }

      this.patch({ importStage: 'uploading' });
      const result = await firstValueFrom(this.importApi.upload(file));
      this.patch({ importStage: 'idle', lastImport: result, page: { ...this.state().page, page: 0 } });
      this.notifications.success('Import complete', result.message);
      this.init();
      return true;
    } catch (error) {
      return this.failImport(toApiError(error));
    }
  }

  /** The error panel on the page explains the failure in full, so no toast here. */
  private failImport(error: ApiError): false {
    this.patch({ importStage: 'idle', importError: error });
    return false;
  }

  private loadProducts(): void {
    this.productsRequest?.unsubscribe();
    this.patch({ loadingProducts: true, loadError: null });
    const { page, sort } = this.state();
    this.productsRequest = this.productApi.getProducts(page, sort).subscribe({
      next: (result) =>
        this.patch({
          products: result.content,
          totalElements: result.totalElements,
          page: { page: result.page, size: result.size },
          loadingProducts: false,
        }),
      error: (error: unknown) => this.patch({ loadingProducts: false, loadError: toApiError(error) }),
    });
  }

  private loadSummary(): void {
    this.summaryRequest?.unsubscribe();
    this.patch({ loadingSummary: true });
    this.summaryRequest = this.productApi.getSummary().subscribe({
      next: (summary) => this.patch({ summary, loadingSummary: false }),
      error: (error: unknown) => this.patch({ loadingSummary: false, loadError: toApiError(error) }),
    });
  }

  private patch(partial: Partial<InventoryState>): void {
    this.state.update((current) => ({ ...current, ...partial }));
  }
}
