import { HttpInterceptorFn } from '@angular/common/http';
import { REQUEST_ID_HEADER } from '../config/api.config';
import { generateRequestId } from '../utils/request-id';

/** Tags each request with a correlation id that the backend logs and echoes back. */
export const requestIdInterceptor: HttpInterceptorFn = (req, next) =>
  next(
    req.headers.has(REQUEST_ID_HEADER)
      ? req
      : req.clone({ setHeaders: { [REQUEST_ID_HEADER]: generateRequestId() } }),
  );
