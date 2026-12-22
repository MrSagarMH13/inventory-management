import { InjectionToken } from '@angular/core';

export interface AppSettings {
  /** ISO currency code used for every money value in the UI. */
  currency: string;
  locale: string;
  defaultPageSize: number;
  pageSizeOptions: readonly number[];
  toastDurationMs: number;
}

export const DEFAULT_APP_SETTINGS: AppSettings = {
  currency: 'USD',
  locale: 'en-US',
  defaultPageSize: 10,
  pageSizeOptions: [10, 25, 50, 100],
  toastDurationMs: 6000,
};

export const APP_SETTINGS = new InjectionToken<AppSettings>('APP_SETTINGS', {
  providedIn: 'root',
  factory: () => DEFAULT_APP_SETTINGS,
});
