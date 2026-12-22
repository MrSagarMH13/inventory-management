import { HttpClient, HttpContext, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { ApiError } from '../models/api-error.model';
import { LoadingService } from '../services/loading.service';
import { NotificationService } from '../services/notification.service';
import { SKIP_GLOBAL_ERROR_TOAST, SKIP_LOADING_INDICATOR } from './http-context.tokens';
import { HTTP_INTERCEPTORS } from './index';

describe('HTTP interceptors', () => {
  let http: HttpClient;
  let controller: HttpTestingController;
  let loading: LoadingService;
  let notifications: NotificationService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors(HTTP_INTERCEPTORS)), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpClient);
    controller = TestBed.inject(HttpTestingController);
    loading = TestBed.inject(LoadingService);
    notifications = TestBed.inject(NotificationService);
  });

  afterEach(() => controller.verify());

  describe('requestIdInterceptor', () => {
    it('adds a correlation id to every request', () => {
      http.get('/api/a').subscribe();
      http.get('/api/b').subscribe();
      const [a, b] = controller.match(() => true);
      expect(a.request.headers.get('X-Request-Id')).toMatch(/^[0-9a-f-]{36}$/);
      expect(a.request.headers.get('X-Request-Id')).not.toBe(b.request.headers.get('X-Request-Id'));
      a.flush({});
      b.flush({});
    });

    it('keeps an id set by the caller', () => {
      http.get('/api/a', { headers: { 'X-Request-Id': 'mine' } }).subscribe();
      const req = controller.expectOne('/api/a');
      expect(req.request.headers.get('X-Request-Id')).toBe('mine');
      req.flush({});
    });
  });

  describe('loadingInterceptor', () => {
    it('tracks in-flight requests', () => {
      http.get('/api/a').subscribe();
      http.get('/api/b').subscribe({ error: () => undefined });
      expect(loading.isLoading()).toBe(true);
      controller.expectOne('/api/a').flush({});
      expect(loading.isLoading()).toBe(true);
      controller.expectOne('/api/b').flush('x', { status: 500, statusText: 'err' });
      expect(loading.isLoading()).toBe(false);
    });

    it('can be skipped per request', () => {
      http.get('/api/a', { context: new HttpContext().set(SKIP_LOADING_INDICATOR, true) }).subscribe();
      expect(loading.isLoading()).toBe(false);
      controller.expectOne('/api/a').flush({});
    });
  });

  describe('errorInterceptor', () => {
    it('normalises errors to ApiError', async () => {
      const result = firstValueFrom(http.get('/api/a')).catch((e: ApiError) => e);
      controller.expectOne('/api/a').flush({ code: 'VALIDATION_FAILED', message: 'Bad', details: [] }, { status: 400, statusText: 'Bad Request' });
      await expect(result).resolves.toMatchObject({ status: 400, code: 'VALIDATION_FAILED', message: 'Bad' });
    });

    it('does not toast business (4xx) errors', async () => {
      const spy = vi.spyOn(notifications, 'error');
      const result = firstValueFrom(http.get('/api/a')).catch(() => null);
      controller.expectOne('/api/a').flush({ code: 'X', message: 'm' }, { status: 409, statusText: 'Conflict' });
      await result;
      expect(spy).not.toHaveBeenCalled();
    });

    it('toasts server errors with the request reference', async () => {
      const spy = vi.spyOn(notifications, 'error');
      const result = firstValueFrom(http.get('/api/a')).catch(() => null);
      controller.expectOne('/api/a').flush({ code: 'INTERNAL_ERROR', message: 'Oops', requestId: 'r-7' }, { status: 500, statusText: 'Server Error' });
      await result;
      expect(spy).toHaveBeenCalledWith('Something went wrong', 'Oops (ref: r-7)');
    });

    it('toasts network errors unless suppressed', async () => {
      const spy = vi.spyOn(notifications, 'error');
      const first = firstValueFrom(http.get('/api/a')).catch(() => null);
      controller.expectOne('/api/a').error(new ProgressEvent('error'));
      await first;
      expect(spy).toHaveBeenCalledTimes(1);

      const second = firstValueFrom(http.get('/api/b', { context: new HttpContext().set(SKIP_GLOBAL_ERROR_TOAST, true) })).catch(() => null);
      controller.expectOne('/api/b').error(new ProgressEvent('error'));
      await second;
      expect(spy).toHaveBeenCalledTimes(1);
    });
  });
});
