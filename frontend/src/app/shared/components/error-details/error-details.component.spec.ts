import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ErrorDetailsComponent } from './error-details.component';
import { ApiError } from '../../../core/models/api-error.model';

const ERROR: ApiError = {
  status: 422,
  code: 'EXCEL_VALIDATION_FAILED',
  message: 'Found 3 error(s)',
  requestId: 'req-1',
  totalErrors: 3,
  details: [
    { row: 2, column: 'Unit Price', rejectedValue: 'ten', code: 'INVALID_NUMBER', message: 'Unit Price: not valid' },
    { row: 3, column: 'Quantity', code: 'REQUIRED', message: 'Quantity: required' },
    { row: 4, field: 'sku', code: 'INVALID_FORMAT', message: 'bad sku' },
  ],
};

describe('ErrorDetailsComponent', () => {
  let fixture: ComponentFixture<ErrorDetailsComponent>;
  let element: HTMLElement;

  const render = async (error: ApiError, maxRows = 100) => {
    fixture.componentRef.setInput('error', error);
    fixture.componentRef.setInput('maxRows', maxRows);
    await fixture.whenStable();
  };

  beforeEach(() => {
    fixture = TestBed.createComponent(ErrorDetailsComponent);
    element = fixture.nativeElement;
  });

  it('renders the message, code, reference and every detail row', async () => {
    await render(ERROR);
    expect(element.querySelector('[data-testid="error-message"]')?.textContent).toBe('Found 3 error(s)');
    expect(element.textContent).toContain('EXCEL_VALIDATION_FAILED');
    expect(element.textContent).toContain('ref req-1');
    const rows = element.querySelectorAll('[data-testid="error-detail-row"]');
    expect(rows).toHaveLength(3);
    expect(rows[0].textContent).toContain('ten');
    expect(rows[2].textContent).toContain('sku');
    expect(element.querySelector('[role="alert"]')).not.toBeNull();
  });

  it('caps the number of rows and tells how many are hidden', async () => {
    await render({ ...ERROR, totalErrors: 250 }, 2);
    expect(element.querySelectorAll('[data-testid="error-detail-row"]')).toHaveLength(2);
    expect(element.querySelector('[data-testid="hidden-count"]')?.textContent).toContain('248 more');
  });

  it('omits the row column for errors without row information', async () => {
    await render({ ...ERROR, details: [{ field: 'checksum', code: 'DUPLICATE_FILE', message: 'dup' }], totalErrors: 1 });
    expect([...element.querySelectorAll('th')].map((th) => th.textContent)).toEqual(['Column', 'Value', 'Problem']);
  });

  it('renders without a details table', async () => {
    await render({ ...ERROR, details: [], totalErrors: 0 });
    expect(element.querySelector('table')).toBeNull();
  });

  it('emits dismissed', async () => {
    await render(ERROR);
    const spy = vi.fn();
    fixture.componentInstance.dismissed.subscribe(spy);
    (element.querySelector('button') as HTMLButtonElement).click();
    expect(spy).toHaveBeenCalled();
  });
});
