import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { LoadingService } from '../../../core/services/loading.service';

/** Thin global progress bar driven by the loading interceptor. */
@Component({
  selector: 'app-progress-bar',
  template: `
    @if (loading.isLoading()) {
      <div class="bar" role="progressbar" aria-label="Loading" data-testid="progress-bar"></div>
    }
  `,
  styles: `
    :host { position: fixed; top: 0; left: 0; right: 0; height: 3px; z-index: 1001; overflow: hidden; }
    .bar {
      height: 100%; width: 40%; background: var(--color-primary);
      animation: indeterminate 1s ease-in-out infinite;
    }
    @keyframes indeterminate { from { transform: translateX(-100%); } to { transform: translateX(250%); } }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ProgressBarComponent {
  protected readonly loading = inject(LoadingService);
}
