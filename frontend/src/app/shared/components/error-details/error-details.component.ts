import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { ApiError } from '../../../core/models/api-error.model';

/**
 * Renders any ApiError – server or client side – including its row/column details. Used
 * for every import failure so all validation feedback looks the same.
 */
@Component({
  selector: 'app-error-details',
  templateUrl: './error-details.component.html',
  styleUrl: './error-details.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ErrorDetailsComponent {
  readonly error = input.required<ApiError>();
  readonly title = input('Import failed');
  readonly maxRows = input(100);

  readonly dismissed = output<void>();

  protected readonly visibleDetails = computed(() => this.error().details.slice(0, this.maxRows()));
  protected readonly hiddenCount = computed(
    () => Math.max(this.error().totalErrors, this.error().details.length) - this.visibleDetails().length,
  );
  protected readonly hasRowInfo = computed(() => this.error().details.some((d) => d.row !== undefined));
}
