import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { SKIP_GLOBAL_ERROR_TOAST } from '../../../core/interceptors/http-context.tokens';
import { IMPORT_RESULT, SUMMARY, page, product } from '../../../../testing/fixtures';
import { ImportApiService } from './import-api.service';
import { ProductApiService } from './product-api.service';

describe('API services', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  describe('ProductApiService', () => {
    it('requests a page with paging and sorting params', () => {
      const api = TestBed.inject(ProductApiService);
      let result: unknown;
      api.getProducts({ page: 2, size: 25 }, { active: 'stockAgeDays', direction: 'asc' }).subscribe((r) => (result = r));
      const req = controller.expectOne((r) => r.url === '/api/v1/products');
      expect(req.request.method).toBe('GET');
      expect(req.request.params.toString()).toBe('page=2&size=25&sortBy=stockAgeDays&direction=asc');
      const body = page([product()]);
      req.flush(body);
      expect(result).toEqual(body);
    });

    it('requests the summary', () => {
      const api = TestBed.inject(ProductApiService);
      let result: unknown;
      api.getSummary().subscribe((r) => (result = r));
      controller.expectOne('/api/v1/products/summary').flush(SUMMARY);
      expect(result).toEqual(SUMMARY);
    });
  });

  describe('ImportApiService', () => {
    it('uploads the file as multipart form data and renders its own errors', () => {
      const api = TestBed.inject(ImportApiService);
      const file = new File(['x'], 'stock.xlsx');
      let result: unknown;
      api.upload(file).subscribe((r) => (result = r));
      const req = controller.expectOne('/api/v1/imports');
      expect(req.request.method).toBe('POST');
      expect((req.request.body as FormData).get('file')).toBeInstanceOf(File);
      expect(req.request.context.get(SKIP_GLOBAL_ERROR_TOAST)).toBe(true);
      req.flush(IMPORT_RESULT);
      expect(result).toEqual(IMPORT_RESULT);
    });

    it('looks up a checksum', () => {
      const api = TestBed.inject(ImportApiService);
      api.lookupChecksum('ab12').subscribe();
      const req = controller.expectOne('/api/v1/imports/checksums/ab12');
      expect(req.request.context.get(SKIP_GLOBAL_ERROR_TOAST)).toBe(true);
      req.flush({ processed: false });
    });

    it('lists recent imports and exposes the template url', () => {
      const api = TestBed.inject(ImportApiService);
      api.recentImports().subscribe();
      controller.expectOne('/api/v1/imports').flush([]);
      expect(api.templateUrl).toBe('/api/v1/imports/template');
    });
  });
});
