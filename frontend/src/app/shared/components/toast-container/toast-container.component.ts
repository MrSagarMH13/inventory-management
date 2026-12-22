import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { NotificationService } from '../../../core/services/notification.service';
import { IconComponent } from '../icon/icon.component';

@Component({
  selector: 'app-toast-container',
  imports: [IconComponent],
  template: `
    <div class="toast-stack" aria-live="polite" aria-atomic="false">
      @for (toast of notifications.toasts(); track toast.id) {
        <div [class]="'toast toast-' + toast.type" role="status" data-testid="toast">
          <div class="toast-body">
            <strong>{{ toast.title }}</strong>
            @if (toast.message) {
              <p>{{ toast.message }}</p>
            }
          </div>
          <button type="button" class="close" (click)="notifications.dismiss(toast.id)" aria-label="Dismiss">
            <app-icon name="close" [size]="14" />
          </button>
        </div>
      }
    </div>
  `,
  styles: `
    .toast-stack {
      position: fixed; right: var(--space-6); bottom: var(--space-6); z-index: 1000;
      display: flex; flex-direction: column; gap: var(--space-2); width: min(24rem, calc(100vw - 3rem));
    }
    .toast {
      display: flex; gap: var(--space-3); align-items: flex-start;
      padding: var(--space-3) var(--space-4); border-radius: var(--radius-md);
      background: var(--color-ink); color: #f3f2ee; font-size: var(--text-sm);
      box-shadow: 0 4px 16px rgb(0 0 0 / 0.12);
      animation: enter 140ms ease-out;
    }
    .toast-error strong { color: #f2b8b0; }
    .toast-body { flex: 1; min-width: 0; }
    .toast-body strong { font-weight: 600; }
    .toast-body p { margin: 2px 0 0; color: #bdbab2; overflow-wrap: anywhere; }
    .close { all: unset; cursor: pointer; color: #9a978f; padding: 2px; border-radius: var(--radius-sm); }
    .close:hover { color: #fff; }
    @keyframes enter { from { transform: translateY(4px); opacity: 0; } }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ToastContainerComponent {
  protected readonly notifications = inject(NotificationService);
}
