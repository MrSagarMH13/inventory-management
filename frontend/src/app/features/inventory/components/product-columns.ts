import { TableColumn } from '../../../shared/models/table.model';
import { Product } from '../models/product.model';

/** Dashboard table definition – add/reorder a column here and the table follows. */
export const PRODUCT_COLUMNS: TableColumn<Product>[] = [
  { key: 'sku', header: 'SKU', sortable: true },
  { key: 'productName', header: 'Product name', sortable: true },
  { key: 'category', header: 'Category', sortable: true },
  { key: 'purchaseDate', header: 'Purchase date', type: 'date', sortable: true },
  { key: 'unitPrice', header: 'Unit price', type: 'currency', sortable: true },
  { key: 'quantity', header: 'Quantity', type: 'number', sortable: true },
  { key: 'totalValue', header: 'Total value', type: 'currency' },
  { key: 'stockAgeDays', header: 'Stock age (days)', type: 'number', sortable: true },
];
