import { TestBed } from '@angular/core/testing';
import { StatCardComponent } from './stat-card.component';

describe('StatCardComponent', () => {
  it('renders label, value, hint and tone', async () => {
    const fixture = TestBed.createComponent(StatCardComponent);
    fixture.componentRef.setInput('label', 'Total products');
    fixture.componentRef.setInput('value', '46');
    fixture.componentRef.setInput('hint', '10 units');
    fixture.componentRef.setInput('tone', 'success');
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    expect(el.querySelector('.label')?.textContent).toBe('Total products');
    expect(el.querySelector('[data-testid="stat-value"]')?.textContent?.trim()).toBe('46');
    expect(el.querySelector('.hint')?.textContent).toBe('10 units');
    expect(el.querySelector('article')?.classList).toContain('tone-success');
  });

  it('shows a skeleton while loading', async () => {
    const fixture = TestBed.createComponent(StatCardComponent);
    fixture.componentRef.setInput('label', 'x');
    fixture.componentRef.setInput('value', '1');
    fixture.componentRef.setInput('loading', true);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    expect(el.querySelector('.skeleton')).not.toBeNull();
    expect(el.querySelector('.hint')).toBeNull();
  });
});
