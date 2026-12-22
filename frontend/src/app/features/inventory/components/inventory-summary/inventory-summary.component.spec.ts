import { TestBed } from '@angular/core/testing';
import { SUMMARY } from '../../../../../testing/fixtures';
import { InventorySummaryComponent } from './inventory-summary.component';

describe('InventorySummaryComponent', () => {
  const value = (el: HTMLElement, id: string) => el.querySelector(`[data-testid="${id}"] [data-testid="stat-value"]`)?.textContent?.trim();

  it('shows total products, inventory value and average stock age', async () => {
    const fixture = TestBed.createComponent(InventorySummaryComponent);
    fixture.componentRef.setInput('summary', SUMMARY);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    expect(value(el, 'summary-total-products')).toBe('46');
    expect(value(el, 'summary-total-value')).toBe('$3,925,297.28');
    expect(value(el, 'summary-average-age')).toBe('366.4 days');
    expect(el.textContent).toContain('10,795 units in stock');
    expect(el.textContent).toContain('as of Dec 22, 2026');
  });

  it('shows zeros when there is no data yet', async () => {
    const fixture = TestBed.createComponent(InventorySummaryComponent);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    expect(value(el, 'summary-total-value')).toBe('$0.00');
    expect(value(el, 'summary-average-age')).toBe('0 days');
  });
});
