import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { NotificationService } from '../services/notification.service';
import { toApiError } from '../utils/api-error.mapper';
import { SKIP_GLOBAL_ERROR_TOAST } from './http-context.tokens';

/**
 * Uniform error handling: every HTTP failure is normalised to an ApiError before it reaches
 * a service, and infrastructure failures (network, 5xx) are announced once, globally.
 * Business errors (4xx) are left to the feature, which knows how to render their details.
 */
export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const notifications = inject(NotificationService);
  return next(req).pipe(
    catchError((error: unknown) => {
      const apiError = toApiError(error);
      const isInfrastructure = apiError.status === 0 || apiError.status >= 500;
      if (isInfrastructure && !req.context.get(SKIP_GLOBAL_ERROR_TOAST)) {
        const reference = apiError.requestId ? ` (ref: ${apiError.requestId})` : '';
        notifications.error('Something went wrong', apiError.message + reference);
      }
      return throwError(() => apiError);
    }),
  );
};
