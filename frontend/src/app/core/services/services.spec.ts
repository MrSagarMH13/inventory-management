import { TestBed } from '@angular/core/testing';
import { APP_SETTINGS, DEFAULT_APP_SETTINGS } from '../config/app.config';
import { LoadingService } from './loading.service';
import { NotificationService } from './notification.service';

describe('NotificationService', () => {
  beforeEach(() => vi.useFakeTimers());
  afterEach(() => vi.useRealTimers());

  it('shows typed toasts and auto-dismisses them', () => {
    const service = TestBed.inject(NotificationService);
    service.success('Saved', 'ok');
    service.error('Failed');
    service.info('Info');
    service.warning('Careful');
    expect(service.toasts().map((t) => t.type)).toEqual(['success', 'error', 'info', 'warning']);
    vi.advanceTimersByTime(DEFAULT_APP_SETTINGS.toastDurationMs);
    expect(service.toasts()).toEqual([]);
  });

  it('dismisses a single toast', () => {
    const service = TestBed.inject(NotificationService);
    const id = service.info('a');
    service.info('b');
    service.dismiss(id);
    expect(service.toasts().map((t) => t.title)).toEqual(['b']);
  });

  it('keeps toasts when auto-dismiss is disabled', () => {
    TestBed.configureTestingModule({ providers: [{ provide: APP_SETTINGS, useValue: { ...DEFAULT_APP_SETTINGS, toastDurationMs: 0 } }] });
    const service = TestBed.inject(NotificationService);
    service.info('sticky');
    vi.advanceTimersByTime(60_000);
    expect(service.toasts()).toHaveLength(1);
  });
});

describe('LoadingService', () => {
  it('counts pending work and never goes negative', () => {
    const service = TestBed.inject(LoadingService);
    expect(service.isLoading()).toBe(false);
    service.start();
    service.start();
    service.stop();
    expect(service.isLoading()).toBe(true);
    service.stop();
    service.stop();
    expect(service.isLoading()).toBe(false);
    service.start();
    expect(service.isLoading()).toBe(true);
  });
});
