import { ChangeDetectionStrategy, Component, input } from '@angular/core';

export type StatTone = 'primary' | 'success' | 'warning' | 'neutral';

/** Small KPI tile used by every summary on the dashboard. */
@Component({
  selector: 'app-stat-card',
  template: `
    <article class="stat-card" [class]="'tone-' + tone()" [attr.aria-busy]="loading()">
      <span class="icon" aria-hidden="true">{{ icon() }}</span>
      <div>
        <h3 class="label">{{ label() }}</h3>
        <p class="value" data-testid="stat-value">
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
    </article>
  `,
  styleUrl: './stat-card.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class StatCardComponent {
  readonly label = input.required<string>();
  readonly value = input.required<string>();
  readonly hint = input<string>('');
  readonly icon = input<string>('');
  readonly tone = input<StatTone>('primary');
  readonly loading = input(false);
}
