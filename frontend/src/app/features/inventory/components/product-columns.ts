import { TableColumn } from '../../../shared/models/table.model';
import { Product } from '../models/product.model';

/** Dashboard table definition – add/reorder a column here and the table follows. */
export const PRODUCT_COLUMNS: TableColumn<Product>[] = [
  { key: 'sku', header: 'Product SKU', sortable: true },
  { key: 'productName', header: 'Product Name', sortable: true },
  { key: 'category', header: 'Category', sortable: true },
  { key: 'purchaseDate', header: 'Purchase Date', type: 'date', sortable: true },
  { key: 'unitPrice', header: 'Unit Price', type: 'currency', sortable: true },
  { key: 'quantity', header: 'Quantity', type: 'number', sortable: true },
  { key: 'totalValue', header: 'Total Value', type: 'currency' },
  { key: 'stockAgeDays', header: 'Stock Age (Days)', type: 'number', sortable: true },
];
