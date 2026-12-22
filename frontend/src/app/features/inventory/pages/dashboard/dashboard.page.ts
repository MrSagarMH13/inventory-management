import { ChangeDetectionStrategy, Component, OnInit, computed, inject } from '@angular/core';
import { APP_SETTINGS } from '../../../../core/config/app.config';
import { DataTableComponent } from '../../../../shared/components/data-table/data-table.component';
import { ErrorDetailsComponent } from '../../../../shared/components/error-details/error-details.component';
import { IconComponent } from '../../../../shared/components/icon/icon.component';
import { FileUploadButtonComponent } from '../../../../shared/components/file-upload-button/file-upload-button.component';
import { PaginatorComponent } from '../../../../shared/components/paginator/paginator.component';
import { InventorySummaryComponent } from '../../components/inventory-summary/inventory-summary.component';
import { PRODUCT_COLUMNS } from '../../components/product-columns';
import { InventoryStore } from '../../state/inventory.store';

const STAGE_LABELS = {
  idle: 'Import data',
  validating: 'Validating…',
  checking: 'Checking…',
  uploading: 'Uploading…',
} as const;

@Component({
  selector: 'app-dashboard-page',
  imports: [IconComponent, DataTableComponent, PaginatorComponent, FileUploadButtonComponent, ErrorDetailsComponent, InventorySummaryComponent],
  providers: [InventoryStore],
  templateUrl: './dashboard.page.html',
  styleUrl: './dashboard.page.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DashboardPage implements OnInit {
  protected readonly store = inject(InventoryStore);
  protected readonly settings = inject(APP_SETTINGS);
  protected readonly columns = PRODUCT_COLUMNS;
  protected readonly busyLabel = computed(() => STAGE_LABELS[this.store.importStage()]);
  protected readonly importErrorTitle = computed(() =>
    this.store.importError()?.status === -1 ? 'File rejected before upload' : 'Import rejected',
  );

  ngOnInit(): void {
    this.store.init();
  }

  protected onFileSelected(file: File): void {
    void this.store.importFile(file);
  }
}
