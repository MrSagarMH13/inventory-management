/** Mirrors backend ProductResponse. */
export interface Product {
  id: number;
  sku: string;
  productName: string;
  category: string;
  /** ISO date yyyy-MM-dd */
  purchaseDate: string;
  unitPrice: number;
  quantity: number;
  totalValue: number;
  stockAgeDays: number;
}

/** Server-side sortable fields (mirrors ProductSortField.java). */
export type ProductSortField =
  | 'sku'
  | 'productName'
  | 'category'
  | 'purchaseDate'
  | 'unitPrice'
  | 'quantity'
  | 'stockAgeDays';

export interface InventorySummary {
  totalProducts: number;
  totalQuantity: number;
  totalInventoryValue: number;
  averageStockAgeDays: number;
  asOf: string;
}
