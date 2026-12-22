import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { CellFormatPipe } from '../../pipes/cell-format.pipe';
import { IconComponent } from '../icon/icon.component';
import { TableColumn } from '../../models/table.model';
import { SortDirection, SortState } from '../../../core/models/page.model';

/**
 * Generic, presentational, server-side sortable table. It never sorts data itself: it emits
 * the requested sort and renders whatever rows it is given.
 */
@Component({
  selector: 'app-data-table',
  imports: [CellFormatPipe, IconComponent],
  templateUrl: './data-table.component.html',
  styleUrl: './data-table.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DataTableComponent<T extends object> {
  readonly columns = input.required<TableColumn<T>[]>();
  readonly rows = input.required<T[]>();
  readonly sort = input<SortState | null>(null);
  readonly loading = input(false);
  readonly emptyMessage = input('No data to display.');
  readonly caption = input<string>('');
  readonly trackKey = input<Extract<keyof T, string> | null>(null);

  readonly sortChange = output<SortState>();

  protected readonly isEmpty = computed(() => !this.loading() && this.rows().length === 0);

  protected isEnd(column: TableColumn<T>): boolean {
    return (column.align ?? (['number', 'currency', 'days'].includes(column.type ?? 'text') ? 'end' : 'start')) === 'end';
  }

  protected ariaSort(column: TableColumn<T>): 'ascending' | 'descending' | 'none' | null {
    if (!column.sortable) {
      return null;
    }
    const sort = this.sort();
    if (sort?.active !== column.key) {
      return 'none';
    }
    return sort.direction === 'asc' ? 'ascending' : 'descending';
  }

  protected toggleSort(column: TableColumn<T>): void {
    if (!column.sortable) {
      return;
    }
    const current = this.sort();
    const direction: SortDirection =
      current?.active === column.key && current.direction === 'asc' ? 'desc' : 'asc';
    this.sortChange.emit({ active: column.key, direction });
  }

  protected track(row: T, index: number): unknown {
    const key = this.trackKey();
    return key ? row[key] : index;
  }

  protected value(row: T, column: TableColumn<T>): unknown {
    return row[column.key];
  }
}
