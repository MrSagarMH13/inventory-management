/**
 * Client copy of the import contract (backend: ExcelColumn.java, ProductRow.java,
 * ImportProperties). Change both sides together; every validator below reads from here.
 */
export type ColumnKind = 'sku' | 'text' | 'date' | 'money' | 'integer';

export interface ExcelColumnDef {
  header: string;
  field: 'sku' | 'productName' | 'category' | 'purchaseDate' | 'unitPrice' | 'quantity';
  kind: ColumnKind;
  maxLength?: number;
}

export const EXCEL_COLUMNS: readonly ExcelColumnDef[] = [
  { header: 'Product SKU', field: 'sku', kind: 'sku', maxLength: 50 },
  { header: 'Product Name', field: 'productName', kind: 'text', maxLength: 255 },
  { header: 'Category', field: 'category', kind: 'text', maxLength: 100 },
  { header: 'Purchase Date', field: 'purchaseDate', kind: 'date' },
  { header: 'Unit Price', field: 'unitPrice', kind: 'money' },
  { header: 'Quantity', field: 'quantity', kind: 'integer' },
];

export const IMPORT_RULES = {
  maxFileSizeBytes: 5 * 1024 * 1024,
  maxRows: 10_000,
  allowedExtensions: ['xlsx', 'xls'] as readonly string[],
  skuPattern: /^[A-Z0-9][A-Z0-9._-]*$/,
  minUnitPrice: 0.01,
  maxUnitPrice: 999_999_999_999.99,
  maxQuantity: 10_000_000,
  minPurchaseDate: '1900-01-01',
  dateFormats: ['yyyy-MM-dd', 'dd/MM/yyyy', 'dd-MM-yyyy', 'yyyy/MM/dd', 'dd-MMM-yyyy', 'dd MMM yyyy'] as readonly string[],
} as const;

/** Error codes shared with the backend so UI handling is identical for both sources. */
export const VALIDATION_CODES = {
  required: 'REQUIRED',
  invalidFormat: 'INVALID_FORMAT',
  tooLong: 'TOO_LONG',
  invalidText: 'INVALID_TEXT',
  invalidDate: 'INVALID_DATE',
  futureDate: 'FUTURE_DATE',
  dateTooOld: 'DATE_TOO_OLD',
  invalidNumber: 'INVALID_NUMBER',
  invalidInteger: 'INVALID_INTEGER',
  outOfRange: 'OUT_OF_RANGE',
  formulaError: 'FORMULA_ERROR',
  unknownColumn: 'UNKNOWN_COLUMN',
  missingColumn: 'MISSING_COLUMN',
  duplicateColumn: 'DUPLICATE_COLUMN',
  duplicateRow: 'DUPLICATE_ROW',
  duplicateKey: 'DUPLICATE_KEY',
} as const;

export const FILE_ERROR_CODES = {
  empty: 'FILE_EMPTY',
  tooLarge: 'FILE_TOO_LARGE',
  invalidType: 'INVALID_FILE_TYPE',
  corrupt: 'CORRUPT_FILE',
  invalidFormat: 'INVALID_EXCEL_FORMAT',
  validationFailed: 'EXCEL_VALIDATION_FAILED',
  duplicateRecord: 'DUPLICATE_RECORD',
} as const;

export function normalizeHeader(value: string): string {
  return value.trim().replace(/\s+/g, ' ').toLowerCase();
}

export function findColumnByHeader(header: string): ExcelColumnDef | undefined {
  const normalized = normalizeHeader(header);
  return EXCEL_COLUMNS.find((c) => normalizeHeader(c.header) === normalized);
}
