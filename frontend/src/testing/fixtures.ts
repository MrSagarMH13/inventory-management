import { Page } from '../app/core/models/page.model';
import { ImportResult } from '../app/features/inventory/models/import.model';
import { InventorySummary, Product } from '../app/features/inventory/models/product.model';

export function product(overrides: Partial<Product> = {}): Product {
  return {
    id: 1,
    sku: 'SKU-1',
    productName: 'Wireless Mouse',
    category: 'Electronics',
    purchaseDate: '2026-06-01',
    unitPrice: 24.99,
    quantity: 10,
    totalValue: 249.9,
    stockAgeDays: 29,
    ...overrides,
  };
}

export function page<T>(content: T[], overrides: Partial<Page<T>> = {}): Page<T> {
  return { content, page: 0, size: 10, totalElements: content.length, totalPages: 1, sortBy: 'purchaseDate', direction: 'desc', ...overrides };
}

export const SUMMARY: InventorySummary = {
  totalProducts: 46,
  totalQuantity: 10795,
  totalInventoryValue: 3925297.28,
  averageStockAgeDays: 366.4,
  asOf: '2026-12-22',
};

export const IMPORT_RESULT: ImportResult = {
  importId: 1,
  fileName: 'stock.xlsx',
  checksum: 'a'.repeat(64),
  importedRows: 46,
  importedAt: '2026-12-22T10:00:00Z',
  message: 'Successfully imported 46 product(s).',
};
