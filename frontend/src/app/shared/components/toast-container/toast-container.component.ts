import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { NotificationService } from '../../../core/services/notification.service';

@Component({
  selector: 'app-toast-container',
  template: `
    <div class="toast-stack" aria-live="polite" aria-atomic="false">
      @for (toast of notifications.toasts(); track toast.id) {
        <div class="toast" [class]="'toast toast-' + toast.type" role="status" data-testid="toast">
          <div class="toast-body">
            <strong>{{ toast.title }}</strong>
            @if (toast.message) {
              <p>{{ toast.message }}</p>
            }
          </div>
          <button type="button" class="close" (click)="notifications.dismiss(toast.id)" aria-label="Dismiss">×</button>
        </div>
      }
    </div>
  `,
  styles: `
    .toast-stack {
      position: fixed; right: var(--space-5); bottom: var(--space-5); z-index: 1000;
      display: flex; flex-direction: column; gap: var(--space-2); max-width: 26rem;
    }
    .toast {
      display: flex; gap: var(--space-3); align-items: flex-start;
      padding: var(--space-3) var(--space-4); border-radius: var(--radius-md);
      background: var(--color-surface); box-shadow: var(--shadow-lg);
      border-left: 4px solid var(--toast-accent);
      animation: slide-in 160ms ease-out;
    }
    .toast-success { --toast-accent: var(--color-success); }
    .toast-error { --toast-accent: var(--color-danger); }
    .toast-warning { --toast-accent: var(--color-warning); }
    .toast-info { --toast-accent: var(--color-primary); }
    .toast-body { flex: 1; font-size: 0.875rem; }
    .toast-body p { margin: var(--space-1) 0 0; color: var(--color-text-muted); }
    .close { all: unset; cursor: pointer; font-size: 1.2rem; line-height: 1; color: var(--color-text-muted); }
    @keyframes slide-in { from { transform: translateY(8px); opacity: 0; } }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ToastContainerComponent {
  protected readonly notifications = inject(NotificationService);
}
