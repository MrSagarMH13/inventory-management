import { InjectionToken } from '@angular/core';

/** Base path of the REST API. Relative: nginx (docker) and the dev-server proxy forward it. */
export const API_BASE_URL = new InjectionToken<string>('API_BASE_URL', {
  providedIn: 'root',
  factory: () => '/api/v1',
});

/** Every backend route in one place (mirrors ApiPaths.java). */
export const API_ENDPOINTS = {
  products: '/products',
  productsSummary: '/products/summary',
  imports: '/imports',
  importChecksum: (checksum: string) => `/imports/checksums/${encodeURIComponent(checksum)}`,
  importTemplate: '/imports/template',
} as const;

/** Header used to correlate browser requests with backend logs. */
export const REQUEST_ID_HEADER = 'X-Request-Id';
