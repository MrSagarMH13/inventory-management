export type SortDirection = 'asc' | 'desc';

export interface SortState<K extends string = string> {
  active: K;
  direction: SortDirection;
}

export interface PageState {
  page: number;
  size: number;
}

/** Mirrors the backend PageResponse<T>. */
export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  sortBy: string;
  direction: SortDirection;
}
