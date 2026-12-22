import { HttpContextToken } from '@angular/common/http';

/** Set to true on a request whose errors the caller renders itself (no global toast). */
export const SKIP_GLOBAL_ERROR_TOAST = new HttpContextToken<boolean>(() => false);

/** Set to true for background requests that should not show the global progress bar. */
export const SKIP_LOADING_INDICATOR = new HttpContextToken<boolean>(() => false);
