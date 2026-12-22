import { requestIdInterceptor } from './request-id.interceptor';
import { loadingInterceptor } from './loading.interceptor';
import { errorInterceptor } from './error.interceptor';

/** Order matters: id first (so errors carry it), loading around everything, errors last. */
export const HTTP_INTERCEPTORS = [requestIdInterceptor, loadingInterceptor, errorInterceptor];
