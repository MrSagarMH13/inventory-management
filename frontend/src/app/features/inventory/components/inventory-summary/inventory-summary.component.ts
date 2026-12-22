import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { StatCardComponent } from '../../../../shared/components/stat-card/stat-card.component';
import { CellFormatPipe } from '../../../../shared/pipes/cell-format.pipe';
import { InventorySummary } from '../../models/product.model';

/** The summary required on the dashboard: products, inventory value, average stock age. */
@Component({
  selector: 'app-inventory-summary',
  imports: [StatCardComponent],
  providers: [CellFormatPipe],
  template: `
    <section class="summary" aria-label="Inventory summary">
      <app-stat-card label="Products" [loading]="loading()" [value]="totalProducts()" [hint]="unitsHint()"
        data-testid="summary-total-products" />
      <app-stat-card label="Inventory value" [loading]="loading()" [value]="totalValue()" hint="Unit price × quantity"
        data-testid="summary-total-value" />
      <app-stat-card label="Average stock age" [loading]="loading()" [value]="averageAge()" [hint]="asOfHint()"
        data-testid="summary-average-age" />
    </section>
  `,
  styles: `
    .summary {
      display: grid;
      grid-template-columns: repeat(3, minmax(0, 1fr));
      background: var(--color-surface);
      border: 1px solid var(--color-border);
      border-radius: var(--radius-md);
    }
    app-stat-card + app-stat-card { border-left: 1px solid var(--color-border); }
    @media (max-width: 720px) {
      .summary { grid-template-columns: 1fr; }
      app-stat-card + app-stat-card { border-left: 0; border-top: 1px solid var(--color-border); }
    }
  `,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class InventorySummaryComponent {
  private readonly format = inject(CellFormatPipe);

  readonly summary = input<InventorySummary | null>(null);
  readonly loading = input(false);

  protected readonly totalProducts = computed(() => this.format.transform(this.summary()?.totalProducts ?? 0, 'number'));
  protected readonly totalValue = computed(() => this.format.transform(this.summary()?.totalInventoryValue ?? 0, 'currency'));
  protected readonly averageAge = computed(() => this.format.transform(this.summary()?.averageStockAgeDays ?? 0, 'days'));
  protected readonly unitsHint = computed(
    () => `${this.format.transform(this.summary()?.totalQuantity ?? 0, 'number')} units in stock`,
  );
  protected readonly asOfHint = computed(() => {
    const asOf = this.summary()?.asOf;
    return asOf ? `Days since purchase, as of ${this.format.transform(asOf, 'date')}` : 'Days since purchase';
  });
}
