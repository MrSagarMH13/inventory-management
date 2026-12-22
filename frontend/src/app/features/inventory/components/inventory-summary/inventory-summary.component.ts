import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { StatCardComponent } from '../../../../shared/components/stat-card/stat-card.component';
import { CellFormatPipe } from '../../../../shared/pipes/cell-format.pipe';
import { InventorySummary } from '../../models/product.model';

/** The three KPI cards required on the dashboard (+ units in stock). */
@Component({
  selector: 'app-inventory-summary',
  imports: [StatCardComponent],
  providers: [CellFormatPipe],
  template: `
    <div class="summary-grid">
      <app-stat-card label="Total products" icon="📦" tone="primary" [loading]="loading()"
        [value]="totalProducts()" [hint]="unitsHint()" data-testid="summary-total-products" />
      <app-stat-card label="Total inventory value" icon="💰" tone="success" [loading]="loading()"
        [value]="totalValue()" hint="Σ unit price × quantity" data-testid="summary-total-value" />
      <app-stat-card label="Average stock age" icon="⏳" tone="warning" [loading]="loading()"
        [value]="averageAge()" [hint]="asOfHint()" data-testid="summary-average-age" />
    </div>
  `,
  styles: `
    .summary-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(15rem, 1fr));
      gap: var(--space-4);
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
  protected readonly unitsHint = computed(() =>
    `${this.format.transform(this.summary()?.totalQuantity ?? 0, 'number')} units in stock`,
  );
  protected readonly asOfHint = computed(() => {
    const asOf = this.summary()?.asOf;
    return asOf ? `as of ${this.format.transform(asOf, 'date')}` : 'days since purchase';
  });
}
