import { ComponentFixture, TestBed } from '@angular/core/testing';
import { PaginatorComponent } from './paginator.component';
import { PageState } from '../../../core/models/page.model';

describe('PaginatorComponent', () => {
  let fixture: ComponentFixture<PaginatorComponent>;
  let element: HTMLElement;
  let emitted: PageState[];

  const render = async (page: number, size: number, total: number, disabled = false) => {
    fixture.componentRef.setInput('page', page);
    fixture.componentRef.setInput('size', size);
    fixture.componentRef.setInput('total', total);
    fixture.componentRef.setInput('disabled', disabled);
    await fixture.whenStable();
  };
  const button = (id: string) => element.querySelector(`[data-testid="${id}"]`) as HTMLButtonElement;
  const text = (id: string) => element.querySelector(`[data-testid="${id}"]`)?.textContent?.trim();

  beforeEach(() => {
    fixture = TestBed.createComponent(PaginatorComponent);
    element = fixture.nativeElement;
    emitted = [];
    fixture.componentInstance.pageChange.subscribe((p) => emitted.push(p));
  });

  it('shows the visible range and page count', async () => {
    await render(1, 10, 46);
    expect(text('page-range')).toBe('11–20 of 46');
    expect(text('page-indicator')).toBe('Page 2 of 5');
  });

  it('handles an empty result', async () => {
    await render(0, 10, 0);
    expect(text('page-range')).toBe('0–0 of 0');
    expect(text('page-indicator')).toBe('Page 1 of 1');
    expect(button('next').disabled).toBe(true);
    expect(button('previous').disabled).toBe(true);
  });

  it('navigates first / previous / next / last', async () => {
    await render(2, 10, 46);
    button('first').click();
    button('previous').click();
    button('next').click();
    button('last').click();
    expect(emitted.map((e) => e.page)).toEqual([0, 1, 3, 4]);
  });

  it('disables navigation at the edges and when disabled', async () => {
    await render(0, 10, 46);
    expect(button('first').disabled).toBe(true);
    expect(button('next').disabled).toBe(false);
    await render(4, 10, 46);
    expect(button('last').disabled).toBe(true);
    await render(2, 10, 46, true);
    expect(button('next').disabled).toBe(true);
  });

  it('keeps the first visible row when the page size changes', async () => {
    await render(3, 10, 100);
    const select = element.querySelector('select') as HTMLSelectElement;
    select.value = '25';
    select.dispatchEvent(new Event('change'));
    expect(emitted).toEqual([{ page: 1, size: 25 }]);
  });
});
