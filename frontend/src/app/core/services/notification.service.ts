import { Injectable, inject, signal } from '@angular/core';
import { APP_SETTINGS } from '../config/app.config';

export type ToastType = 'success' | 'error' | 'info' | 'warning';

export interface Toast {
  id: number;
  type: ToastType;
  title: string;
  message?: string;
}

/** App-wide toast notifications, rendered once by <app-toast-container>. */
@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly settings = inject(APP_SETTINGS);
  private readonly items = signal<Toast[]>([]);
  private nextId = 1;

  readonly toasts = this.items.asReadonly();

  success(title: string, message?: string): number {
    return this.show('success', title, message);
  }

  error(title: string, message?: string): number {
    return this.show('error', title, message);
  }

  info(title: string, message?: string): number {
    return this.show('info', title, message);
  }

  warning(title: string, message?: string): number {
    return this.show('warning', title, message);
  }

  dismiss(id: number): void {
    this.items.update((list) => list.filter((t) => t.id !== id));
  }

  private show(type: ToastType, title: string, message?: string): number {
    const id = this.nextId++;
    this.items.update((list) => [...list, { id, type, title, message }]);
    if (this.settings.toastDurationMs > 0) {
      setTimeout(() => this.dismiss(id), this.settings.toastDurationMs);
    }
    return id;
  }
}
