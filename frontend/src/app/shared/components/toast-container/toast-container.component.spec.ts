import { TestBed } from '@angular/core/testing';
import { ToastContainerComponent } from './toast-container.component';
import { NotificationService } from '../../../core/services/notification.service';
import { ProgressBarComponent } from '../progress-bar/progress-bar.component';
import { LoadingService } from '../../../core/services/loading.service';

describe('ToastContainerComponent', () => {
  it('renders toasts from the service and dismisses on click', async () => {
    const fixture = TestBed.createComponent(ToastContainerComponent);
    const notifications = TestBed.inject(NotificationService);
    notifications.success('Imported', '46 rows');
    notifications.error('Failed');
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    const toasts = el.querySelectorAll('[data-testid="toast"]');
    expect(toasts).toHaveLength(2);
    expect(toasts[0].classList).toContain('toast-success');
    expect(toasts[0].textContent).toContain('46 rows');

    (toasts[0].querySelector('button') as HTMLButtonElement).click();
    await fixture.whenStable();
    expect(el.querySelectorAll('[data-testid="toast"]')).toHaveLength(1);
  });
});

describe('ProgressBarComponent', () => {
  it('is visible only while loading', async () => {
    const fixture = TestBed.createComponent(ProgressBarComponent);
    const loading = TestBed.inject(LoadingService);
    await fixture.whenStable();
    const el: HTMLElement = fixture.nativeElement;
    expect(el.querySelector('[data-testid="progress-bar"]')).toBeNull();
    loading.start();
    await fixture.whenStable();
    expect(el.querySelector('[data-testid="progress-bar"]')).not.toBeNull();
  });
});
