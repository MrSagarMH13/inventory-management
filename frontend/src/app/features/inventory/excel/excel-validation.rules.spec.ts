import { EXCEL_COLUMNS, ExcelColumnDef, findColumnByHeader, normalizeHeader } from './excel-schema';
import {
  RawCell,
  describeHeaderProblems,
  findDuplicateRows,
  hasExcelSignature,
  localIsoToday,
  resolveHeaders,
  toInteger,
  toIsoDate,
  toMoney,
  toText,
  validateFileMetadata,
  validateRow,
  ParsedRow,
} from './excel-validation.rules';

const text = (value: string): RawCell => ({ kind: 'text', value });
const num = (value: number, date = false, dateParts?: { y: number; m: number; d: number }): RawCell => ({ kind: 'number', value, date, dateParts });
const BLANK: RawCell = { kind: 'blank' };
const TODAY = '2026-06-30';

function cells(values: RawCell[]): Map<ExcelColumnDef, RawCell> {
  return new Map(EXCEL_COLUMNS.map((column, i) => [column, values[i] ?? BLANK]));
}

function codeOf<T>(result: { ok: true; value: T } | { ok: false; code: string } | { ok: 'skip' }): string {
  return result.ok === false ? result.code : result.ok === 'skip' ? 'SKIP' : 'OK';
}

describe('excel-schema', () => {
  it('ignores case, spacing and punctuation in headers', () => {
    expect(normalizeHeader('  Product_SKU ')).toBe('productsku');
  });

  it.each(['Product SKU', 'product sku', 'ProductSKU', 'productSku', 'product_sku', 'PRODUCT-SKU', 'SKU', 'sku', 'SkU', 'Item SKU'])(
    'matches %s to Product SKU',
    (header) => expect(findColumnByHeader(header)?.field).toBe('sku'),
  );

  it.each([
    ['Name', 'productName'],
    ['Price', 'unitPrice'],
    ['unitPrice', 'unitPrice'],
    ['QTY', 'quantity'],
    ['purchase_date', 'purchaseDate'],
    ['Product Category', 'category'],
  ])('matches alias %s to %s', (header, field) => expect(findColumnByHeader(header)?.field).toBe(field));

  it('does not match unrelated headers and keeps every accepted name unique', () => {
    expect(findColumnByHeader('Notes')).toBeUndefined();
    expect(findColumnByHeader('Product')).toBeUndefined();
    const names = EXCEL_COLUMNS.flatMap((c) => [c.header, ...c.aliases].map(normalizeHeader));
    expect(new Set(names).size).toBe(names.length);
  });

  it('defines the six specified columns in order', () => {
    expect(EXCEL_COLUMNS.map((c) => c.header)).toEqual(['Product SKU', 'Product Name', 'Category', 'Purchase Date', 'Unit Price', 'Quantity']);
  });
});

describe('validateFileMetadata', () => {
  it.each([
    [{ name: 'a.xlsx', size: 0 }, 'FILE_EMPTY'],
    [{ name: 'a.xlsx', size: 6 * 1024 * 1024 }, 'FILE_TOO_LARGE'],
    [{ name: 'a.csv', size: 10 }, 'INVALID_FILE_TYPE'],
    [{ name: 'noext', size: 10 }, 'INVALID_FILE_TYPE'],
  ])('rejects %o with %s', (file, code) => {
    expect(validateFileMetadata(file)?.code).toBe(code);
  });

  it.each(['a.xlsx', 'A.XLSX', 'b.xls'])('accepts %s', (name) => {
    expect(validateFileMetadata({ name, size: 100 })).toBeNull();
  });
});

describe('hasExcelSignature', () => {
  it('checks zip signature for xlsx and OLE2 for xls', () => {
    const zip = new Uint8Array([0x50, 0x4b, 0x03, 0x04, 0]);
    const ole = new Uint8Array([0xd0, 0xcf, 0x11, 0xe0, 0xa1, 0xb1, 0x1a, 0xe1]);
    expect(hasExcelSignature('a.xlsx', zip)).toBe(true);
    expect(hasExcelSignature('a.xls', ole)).toBe(true);
    expect(hasExcelSignature('a.xlsx', ole)).toBe(false);
    expect(hasExcelSignature('a.xls', zip)).toBe(false);
    expect(hasExcelSignature('a.xlsx', new TextEncoder().encode('sku,name'))).toBe(false);
    expect(hasExcelSignature('a.xlsx', new Uint8Array([0x50]))).toBe(false);
  });
});

describe('resolveHeaders', () => {
  it('maps columns in any order and ignores blank header cells', () => {
    const { columns, errors } = resolveHeaders(['Quantity', null, 'unit price', 'Purchase Date', 'Category', 'Product Name', 'PRODUCT SKU']);
    expect(errors).toEqual([]);
    expect(columns.get(EXCEL_COLUMNS[0])).toBe(6);
    expect(columns.get(EXCEL_COLUMNS[5])).toBe(0);
  });

  it('accepts aliases in any casing and ignores extra columns', () => {
    const { columns, errors } = resolveHeaders(['SkU', 'NAME', 'category', 'purchase_date', 'Price', 'qty', 'Notes']);
    expect(errors).toEqual([]);
    expect(columns.size).toBe(6);
  });

  it('reports duplicate and missing columns together', () => {
    const { errors } = resolveHeaders(['SKU', 'Product SKU', 'Product Name', 'Category', 'Purchase Date', 'Notes']);
    expect(errors.map((e) => [e.code, e.column])).toEqual([
      ['DUPLICATE_COLUMN', 'Product SKU'],
      ['MISSING_COLUMN', 'Unit Price'],
      ['MISSING_COLUMN', 'Quantity'],
    ]);
    expect(errors[1].message).toContain('also accepted: Price');
    expect(describeHeaderProblems(errors)).toBe('Missing required column(s): Unit Price, Quantity. Duplicate column(s): Product SKU.');
    expect(describeHeaderProblems([])).toBe('The header row is invalid.');
  });
});

describe('cell converters', () => {
  it('toText trims and stringifies numbers', () => {
    expect(toText(text('  Mouse '))).toEqual({ ok: true, value: 'Mouse' });
    expect(toText(num(10045))).toEqual({ ok: true, value: '10045' });
    expect(codeOf(toText(BLANK))).toBe('REQUIRED');
    expect(codeOf(toText(text('   ')))).toBe('REQUIRED');
    expect(codeOf(toText({ kind: 'bool', value: true }))).toBe('INVALID_TEXT');
  });

  it('propagates formula errors and skips un-cached formulas', () => {
    const error: RawCell = { kind: 'error', message: '#DIV/0!' };
    expect(codeOf(toText(error))).toBe('FORMULA_ERROR');
    expect(codeOf(toMoney(error))).toBe('FORMULA_ERROR');
    expect(codeOf(toInteger({ kind: 'uncomputed' }))).toBe('SKIP');
  });

  it.each(['2025-01-31', '31/01/2025', '31-01-2025', '2025/01/31', '31-Jan-2025', '31 JAN 2025'])('toIsoDate parses %s', (value) => {
    expect(toIsoDate(text(value))).toEqual({ ok: true, value: '2025-01-31' });
  });

  it.each(['2025-02-30', '31/31/2025', 'yesterday', '01/13/2025', '2025-1-5'])('toIsoDate rejects %s', (value) => {
    expect(codeOf(toIsoDate(text(value)))).toBe('INVALID_DATE');
  });

  it('toIsoDate accepts date formatted numbers only', () => {
    expect(toIsoDate(num(45000, true, { y: 2023, m: 3, d: 15 }))).toEqual({ ok: true, value: '2023-03-15' });
    expect(codeOf(toIsoDate(num(45000)))).toBe('INVALID_DATE');
    expect(codeOf(toIsoDate({ kind: 'bool', value: false }))).toBe('INVALID_DATE');
    expect(codeOf(toIsoDate(BLANK))).toBe('REQUIRED');
  });

  it.each([
    ['24.99', 24.99],
    ['$1,249.50', 1249.5],
    ['€ 10', 10],
    ['USD 7.5', 7.5],
    ['3.14159', 3.14],
    ['1.005', 1.01],
  ])('toMoney parses %s', (value, expected) => {
    expect(toMoney(text(value))).toEqual({ ok: true, value: expected });
  });

  it('toMoney rounds numbers and rejects garbage', () => {
    expect(toMoney(num(10 / 3))).toEqual({ ok: true, value: 3.33 });
    expect(codeOf(toMoney(text('ten dollars')))).toBe('INVALID_NUMBER');
    expect(codeOf(toMoney(text('1.2.3')))).toBe('INVALID_NUMBER');
    expect(codeOf(toMoney({ kind: 'bool', value: true }))).toBe('INVALID_NUMBER');
  });

  it('toInteger accepts whole numbers only', () => {
    expect(toInteger(num(42))).toEqual({ ok: true, value: 42 });
    expect(toInteger(text('1,200'))).toEqual({ ok: true, value: 1200 });
    expect(codeOf(toInteger(num(2.5)))).toBe('INVALID_INTEGER');
    expect(codeOf(toInteger(text('2.5')))).toBe('INVALID_INTEGER');
    expect(codeOf(toInteger(text('abc')))).toBe('INVALID_INTEGER');
    expect(codeOf(toInteger(num(1e12)))).toBe('INVALID_INTEGER');
    expect(codeOf(toInteger({ kind: 'bool', value: true }))).toBe('INVALID_INTEGER');
  });
});

describe('validateRow', () => {
  const valid = [text('sku-1'), text('Mouse'), text('Electronics'), text('2026-06-01'), num(24.99), num(5)];

  it('returns a normalised row when everything is valid', () => {
    const result = validateRow(2, cells(valid), TODAY);
    expect(result.errors).toEqual([]);
    expect(result.row).toEqual({ rowNumber: 2, sku: 'SKU-1', productName: 'Mouse', category: 'Electronics', purchaseDate: '2026-06-01', unitPrice: 24.99, quantity: 5 });
  });

  it('collects every error of the row with row number and column', () => {
    const result = validateRow(7, cells([text('bad sku!'), BLANK, text('C'.repeat(101)), text('2030-01-01'), num(0), num(-1)]), TODAY);
    expect(result.row).toBeNull();
    expect(result.errors.map((e) => [e.row, e.column, e.code])).toEqual([
      [7, 'Product SKU', 'INVALID_FORMAT'],
      [7, 'Product Name', 'REQUIRED'],
      [7, 'Category', 'TOO_LONG'],
      [7, 'Purchase Date', 'FUTURE_DATE'],
      [7, 'Unit Price', 'OUT_OF_RANGE'],
      [7, 'Quantity', 'OUT_OF_RANGE'],
    ]);
  });

  it('applies upper bounds and the minimum date', () => {
    const result = validateRow(3, cells([text('X'.repeat(51)), text('N'), text('C'), text('1899-12-31'), num(1e13), num(10_000_001)]), TODAY);
    expect(result.errors.map((e) => e.code)).toEqual(['TOO_LONG', 'DATE_TOO_OLD', 'OUT_OF_RANGE', 'OUT_OF_RANGE']);
  });

  it('defers rows with un-cached formulas to the server', () => {
    const result = validateRow(2, cells([...valid.slice(0, 4), { kind: 'uncomputed' }, num(1)]), TODAY);
    expect(result).toEqual({ row: null, errors: [], deferred: true });
  });

  it('includes the rejected value', () => {
    const result = validateRow(2, cells([...valid.slice(0, 4), text('ten'), num(1)]), TODAY);
    expect(result.errors[0].rejectedValue).toBe('ten');
  });
});

describe('findDuplicateRows', () => {
  const row = (rowNumber: number, sku: string, name = 'Mouse'): ParsedRow => ({ rowNumber, sku, productName: name, category: 'C', purchaseDate: '2026-01-01', unitPrice: 1, quantity: 1 });

  it('reports exact duplicates and key conflicts against the first occurrence', () => {
    const errors = findDuplicateRows([row(2, 'A'), row(3, 'B'), row(4, 'A'), row(5, 'A', 'Other')]);
    expect(errors.map((e) => [e.row, e.code])).toEqual([
      [4, 'DUPLICATE_ROW'],
      [5, 'DUPLICATE_KEY'],
    ]);
    expect(errors[0].message).toBe('Row 4 is an exact duplicate of row 2.');
  });

  it('treats same SKU on different dates as distinct', () => {
    expect(findDuplicateRows([row(2, 'A'), { ...row(3, 'A'), purchaseDate: '2026-01-02' }])).toEqual([]);
  });
});

describe('localIsoToday', () => {
  it('formats the local date', () => {
    expect(localIsoToday(new Date(2026, 0, 5, 23, 59))).toBe('2026-01-05');
  });
});
