import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HTTP_INTERCEPTORS } from '../../../../core/interceptors';
import { IMPORT_RESULT, SUMMARY, page, product } from '../../../../../testing/fixtures';
import { buildWorkbook, toFile } from '../../../../../testing/excel-test-file';
import { DashboardPage } from './dashboard.page';

/** Page level test: real store, services, validators and interceptors; only HTTP is faked. */
describe('DashboardPage', () => {
  let fixture: ComponentFixture<DashboardPage>;
  let http: HttpTestingController;
  let element: HTMLElement;

  const flushInitialLoad = (products = [product(), product({ id: 2, sku: 'SKU-2', stockAgeDays: 400 })]) => {
    http.expectOne((r) => r.url === '/api/v1/products').flush(page(products, { totalElements: 46, totalPages: 5 }));
    http.expectOne('/api/v1/products/summary').flush(SUMMARY);
  };
  const testId = (id: string) => element.querySelector(`[data-testid="${id}"]`) as HTMLElement;
  const settle = async () => {
    await new Promise((resolve) => setTimeout(resolve, 0));
    await fixture.whenStable();
  };

  beforeEach(async () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors(HTTP_INTERCEPTORS)), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DashboardPage);
    element = fixture.nativeElement;
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  it('renders the dashboard: import button, summary cards and the product table with stock age', async () => {
    flushInitialLoad();
    await fixture.whenStable();

    expect(element.querySelector('h1')?.textContent).toBe('Inventory');
    expect(testId('import-button').textContent).toContain('Import data');
    expect(testId('template-link').getAttribute('href')).toBe('/api/v1/imports/template');
    expect(element.textContent).toContain('$3,925,297.28');
    expect(element.textContent).toContain('366.4 days');
    const headers = [...element.querySelectorAll('app-data-table th')].map((th) => th.textContent?.trim());
    expect(headers).toEqual(['SKU', 'Product name', 'Category', 'Purchase date', 'Unit price', 'Quantity', 'Total value', 'Stock age (days)']);
    expect(element.textContent).not.toMatch(/[\u{1F300}-\u{1FAFF}]/u); // no emoji anywhere
    expect(element.querySelectorAll('app-data-table tbody tr')).toHaveLength(2);
    expect(element.querySelector('app-data-table tbody tr')?.textContent).toContain('$24.99');
    expect(testId('page-range').textContent?.trim()).toBe('1–10 of 46');
  });

  it('sorts on the server when a header is clicked', async () => {
    flushInitialLoad();
    await fixture.whenStable();

    testId('sort-stockAgeDays').click();
    const req = http.expectOne((r) => r.url === '/api/v1/products');
    expect(req.request.params.get('sortBy')).toBe('stockAgeDays');
    expect(req.request.params.get('direction')).toBe('asc');
    expect(req.request.params.get('page')).toBe('0');
    req.flush(page([product()]));
  });

  it('paginates on the server', async () => {
    flushInitialLoad();
    await fixture.whenStable();

    testId('next').click();
    const req = http.expectOne((r) => r.url === '/api/v1/products');
    expect(req.request.params.get('page')).toBe('1');
    req.flush(page([product()], { page: 1, totalElements: 46 }));
    await fixture.whenStable();
    expect(testId('page-range').textContent?.trim()).toBe('11–20 of 46');
  });

  it('imports a valid file and refreshes table and summary', async () => {
    flushInitialLoad();
    await fixture.whenStable();
    const file = toFile(buildWorkbook([['SKU-9', 'Pen', 'Office', '2026-01-01', 1.5, 3]]));

    const done = fixture.componentInstance['store'].importFile(file);
    await vi.waitFor(() => http.expectOne((r) => r.url.startsWith('/api/v1/imports/checksums/')).flush({ processed: false }));
    await vi.waitFor(() => http.expectOne('/api/v1/imports').flush(IMPORT_RESULT));
    await done;
    flushInitialLoad([product({ sku: 'SKU-9' })]);
    await settle();

    expect(element.querySelector('app-data-table tbody')?.textContent).toContain('SKU-9');
    expect(element.querySelector('[data-testid="error-details"]')).toBeNull();
  });

  it('shows client side validation errors without calling the server', async () => {
    flushInitialLoad();
    await fixture.whenStable();
    const file = toFile(buildWorkbook([['bad sku!', '', 'Office', '2026-01-01', -1, 3]]));

    await fixture.componentInstance['store'].importFile(file);
    await settle();

    const panel = testId('error-details');
    expect(panel.textContent).toContain('File rejected before upload');
    expect(panel.querySelectorAll('[data-testid="error-detail-row"]')).toHaveLength(3);
    http.expectNone('/api/v1/imports');
  });

  it('shows the server error panel for duplicate records and can dismiss it', async () => {
    flushInitialLoad();
    await fixture.whenStable();
    const file = toFile(buildWorkbook([['SKU-1', 'Mouse', 'E', '2026-01-01', 1, 1]]));

    const done = fixture.componentInstance['store'].importFile(file);
    await vi.waitFor(() => http.expectOne((r) => r.url.startsWith('/api/v1/imports/checksums/')).flush({ processed: false }));
    await vi.waitFor(() =>
      http.expectOne('/api/v1/imports').flush(
        { code: 'DUPLICATE_RECORD', message: 'Found 1 duplicate record(s).', details: [{ row: 2, column: 'Product SKU', code: 'RECORD_EXISTS', message: 'Row 2 already exists' }], totalErrors: 1 },
        { status: 409, statusText: 'Conflict' },
      ),
    );
    await done;
    await settle();

    const panel = testId('error-details');
    expect(panel.textContent).toContain('Import rejected');
    expect(panel.textContent).toContain('RECORD_EXISTS');

    (panel.querySelector('button') as HTMLButtonElement).click();
    await settle();
    expect(element.querySelector('[data-testid="error-details"]')).toBeNull();
  });

  it('shows a load error when products cannot be fetched', async () => {
    http.expectOne((r) => r.url === '/api/v1/products').flush({ code: 'INTERNAL_ERROR', message: 'DB down' }, { status: 500, statusText: 'err' });
    http.expectOne('/api/v1/products/summary').flush(SUMMARY);
    await fixture.whenStable();
    expect(testId('load-error').textContent).toContain('DB down');
  });

  it('refreshes on demand', async () => {
    flushInitialLoad();
    await fixture.whenStable();
    testId('refresh').click();
    flushInitialLoad();
  });
});
