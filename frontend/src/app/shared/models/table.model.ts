export type CellType = 'text' | 'number' | 'currency' | 'date' | 'days';

/** Declarative column definition consumed by <app-data-table>. */
export interface TableColumn<T> {
  key: Extract<keyof T, string>;
  header: string;
  type?: CellType;
  sortable?: boolean;
  /** Numbers/currency are right aligned by default. */
  align?: 'start' | 'end';
}
