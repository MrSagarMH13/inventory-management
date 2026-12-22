import { ComponentFixture, TestBed } from '@angular/core/testing';
import { DataTableComponent } from './data-table.component';
import { TableColumn } from '../../models/table.model';
import { SortState } from '../../../core/models/page.model';

interface Row {
  id: number;
  name: string;
  price: number;
}

const COLUMNS: TableColumn<Row>[] = [
  { key: 'name', header: 'Name', sortable: true },
  { key: 'price', header: 'Price', type: 'currency', sortable: true },
  { key: 'id', header: 'Id', align: 'start' },
];

describe('DataTableComponent', () => {
  let fixture: ComponentFixture<DataTableComponent<Row>>;
  let element: HTMLElement;

  const render = async (rows: Row[], sort: SortState | null = null, loading = false) => {
    fixture.componentRef.setInput('columns', COLUMNS);
    fixture.componentRef.setInput('rows', rows);
    fixture.componentRef.setInput('sort', sort);
    fixture.componentRef.setInput('loading', loading);
    await fixture.whenStable();
  };

  beforeEach(() => {
    fixture = TestBed.createComponent(DataTableComponent<Row>);
    element = fixture.nativeElement;
  });

  it('renders headers and formatted cells', async () => {
    await render([{ id: 1, name: 'Mouse', price: 24.5 }]);
    expect([...element.querySelectorAll('th')].map((th) => th.textContent?.trim())).toEqual(['Name', 'Price', 'Id']);
    expect(element.querySelectorAll('th app-icon')).toHaveLength(2);
    const cells = [...element.querySelectorAll('tbody td')].map((td) => td.textContent?.trim());
    expect(cells).toEqual(['Mouse', '$24.50', '1']);
    expect(element.querySelectorAll('tbody td')[1].classList).toContain('end');
    expect(element.querySelectorAll('tbody td')[2].classList).not.toContain('end');
  });

  it('shows the empty message when there are no rows', async () => {
    fixture.componentRef.setInput('emptyMessage', 'Nothing here');
    await render([]);
    expect(element.querySelector('.empty-row')?.textContent?.trim()).toBe('Nothing here');
  });

  it('hides the empty message while loading', async () => {
    await render([], null, true);
    expect(element.querySelector('.empty-row')).toBeNull();
    expect(element.querySelector('.table-wrapper')?.classList).toContain('is-loading');
  });

  it('emits ascending sort on first click and toggles on the active column', async () => {
    const emitted: SortState[] = [];
    fixture.componentInstance.sortChange.subscribe((s) => emitted.push(s));
    await render([{ id: 1, name: 'a', price: 1 }], { active: 'price', direction: 'asc' });

    (element.querySelector('[data-testid="sort-name"]') as HTMLButtonElement).click();
    (element.querySelector('[data-testid="sort-price"]') as HTMLButtonElement).click();

    expect(emitted).toEqual([
      { active: 'name', direction: 'asc' },
      { active: 'price', direction: 'desc' },
    ]);
  });

  it('exposes aria-sort for accessibility', async () => {
    await render([], { active: 'price', direction: 'desc' });
    const headers = element.querySelectorAll('th');
    expect(headers[0].getAttribute('aria-sort')).toBe('none');
    expect(headers[1].getAttribute('aria-sort')).toBe('descending');
    expect(headers[2].hasAttribute('aria-sort')).toBe(false);
    expect(headers[1].querySelector('app-icon path')?.getAttribute('d')).toBe('M8 3.5v9M4.5 9 8 12.5 11.5 9'); // arrow-down
  });
});
