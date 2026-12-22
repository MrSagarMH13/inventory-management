import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** One labelled figure. Laid out side by side by its container (see inventory-summary). */
@Component({
  selector: 'app-stat-card',
  template: `
    <div class="stat" [attr.aria-busy]="loading()">
      <h3 class="label">{{ label() }}</h3>
      <p class="value num" data-testid="stat-value">
        @if (loading()) {
          <span class="skeleton"></span>
        } @else {
          {{ value() }}
        }
      </p>
      @if (hint()) {
        <p class="hint">{{ hint() }}</p>
      }
    </div>
  `,
  styles: `
    :host { display: block; }
    .stat { padding: var(--space-5) var(--space-6); }
    .label { margin: 0; font-size: var(--text-sm); font-weight: 500; color: var(--color-text-muted); letter-spacing: 0; }
    .value { margin: var(--space-2) 0 0; font-size: 1.75rem; font-weight: 600; line-height: 1.2; letter-spacing: -0.02em; }
    .hint { margin: var(--space-1) 0 0; font-size: var(--text-sm); color: var(--color-text-muted); }
    .skeleton { display: inline-block; width: 7rem; height: 1.75rem; border-radius: var(--radius-sm); background: var(--color-surface-muted); }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class StatCardComponent {
  readonly label = input.required<string>();
  readonly value = input.required<string>();
  readonly hint = input<string>('');
  readonly loading = input(false);
}
