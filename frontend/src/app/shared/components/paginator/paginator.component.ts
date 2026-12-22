import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { PageState } from '../../../core/models/page.model';
import { IconComponent } from '../icon/icon.component';

@Component({
  selector: 'app-paginator',
  imports: [IconComponent],
  templateUrl: './paginator.component.html',
  styleUrl: './paginator.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PaginatorComponent {
  /** zero-based page index */
  readonly page = input.required<number>();
  readonly size = input.required<number>();
  readonly total = input.required<number>();
  readonly pageSizeOptions = input<readonly number[]>([10, 25, 50, 100]);
  readonly disabled = input(false);

  readonly pageChange = output<PageState>();

  protected readonly totalPages = computed(() => Math.max(1, Math.ceil(this.total() / this.size())));
  protected readonly from = computed(() => (this.total() === 0 ? 0 : this.page() * this.size() + 1));
  protected readonly to = computed(() => Math.min(this.total(), (this.page() + 1) * this.size()));
  protected readonly hasPrevious = computed(() => this.page() > 0);
  protected readonly hasNext = computed(() => this.page() < this.totalPages() - 1);

  protected goTo(page: number): void {
    const target = Math.min(Math.max(0, page), this.totalPages() - 1);
    if (target !== this.page()) {
      this.pageChange.emit({ page: target, size: this.size() });
    }
  }

  protected changeSize(event: Event): void {
    const size = Number((event.target as HTMLSelectElement).value);
    // keep the first visible row on screen after the size change
    const page = Math.floor((this.page() * this.size()) / size);
    this.pageChange.emit({ page, size });
  }
}
