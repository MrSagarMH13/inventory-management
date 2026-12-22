import { ErrorDetail } from '../../../core/models/api-error.model';
import {
  EXCEL_COLUMNS,
  ExcelColumnDef,
  FILE_ERROR_CODES,
  IMPORT_RULES,
  VALIDATION_CODES as C,
  findColumnByHeader,
} from './excel-schema';

/** Library independent cell model (SheetJS cells are adapted to this in the service). */
export type RawCell =
  | { kind: 'blank' }
  | { kind: 'text'; value: string }
  | { kind: 'number'; value: number; date: boolean; dateParts?: { y: number; m: number; d: number } }
  | { kind: 'bool'; value: boolean }
  | { kind: 'error'; message: string }
  /** a formula without a cached result – only the server can evaluate it */
  | { kind: 'uncomputed' };

export interface ParsedRow {
  rowNumber: number;
  sku: string;
  productName: string;
  category: string;
  purchaseDate: string;
  unitPrice: number;
  quantity: number;
}

type Conversion<T> = { ok: true; value: T } | { ok: false; code: string; message: string } | { ok: 'skip' };

const MONTHS = ['jan', 'feb', 'mar', 'apr', 'may', 'jun', 'jul', 'aug', 'sep', 'oct', 'nov', 'dec'];
const DATE_PATTERNS: { regex: RegExp; order: ('y' | 'm' | 'd' | 'mon')[] }[] = [
  { regex: /^(\d{4})-(\d{2})-(\d{2})$/, order: ['y', 'm', 'd'] },
  { regex: /^(\d{2})\/(\d{2})\/(\d{4})$/, order: ['d', 'm', 'y'] },
  { regex: /^(\d{2})-(\d{2})-(\d{4})$/, order: ['d', 'm', 'y'] },
  { regex: /^(\d{4})\/(\d{2})\/(\d{2})$/, order: ['y', 'm', 'd'] },
  { regex: /^(\d{2})-([a-z]{3})-(\d{4})$/i, order: ['d', 'mon', 'y'] },
  { regex: /^(\d{2}) ([a-z]{3}) (\d{4})$/i, order: ['d', 'mon', 'y'] },
];
const CURRENCY_NOISE = /[\s,$€£₹¥]|\b(USD|EUR|GBP|INR)\b/gi;

// ---------------------------------------------------------------- file level

export function fileExtension(name: string): string {
  const index = name.lastIndexOf('.');
  return index < 0 ? '' : name.slice(index + 1).toLowerCase();
}

export function validateFileMetadata(file: Pick<File, 'name' | 'size'>): ErrorDetail | null {
  if (file.size === 0) {
    return { code: FILE_ERROR_CODES.empty, message: 'The selected file is empty.' };
  }
  if (file.size > IMPORT_RULES.maxFileSizeBytes) {
    const mb = (IMPORT_RULES.maxFileSizeBytes / 1024 / 1024).toFixed(0);
    return { code: FILE_ERROR_CODES.tooLarge, message: `The file exceeds the ${mb} MB limit.` };
  }
  if (!IMPORT_RULES.allowedExtensions.includes(fileExtension(file.name))) {
    return {
      code: FILE_ERROR_CODES.invalidType,
      rejectedValue: file.name,
      message: `'${file.name}' is not an Excel file. Allowed: ${IMPORT_RULES.allowedExtensions.map((e) => '.' + e).join(', ')}.`,
    };
  }
  return null;
}

const XLSX_SIGNATURE = [0x50, 0x4b, 0x03, 0x04];
const XLS_SIGNATURE = [0xd0, 0xcf, 0x11, 0xe0, 0xa1, 0xb1, 0x1a, 0xe1];

/** Magic-byte check: a renamed CSV/PDF is rejected before parsing. */
export function hasExcelSignature(fileName: string, bytes: Uint8Array): boolean {
  const signature = fileExtension(fileName) === 'xls' ? XLS_SIGNATURE : XLSX_SIGNATURE;
  return bytes.length >= signature.length && signature.every((b, i) => bytes[i] === b);
}

// ---------------------------------------------------------------- headers

export interface HeaderResolution {
  columns: Map<ExcelColumnDef, number>;
  errors: ErrorDetail[];
}

export function resolveHeaders(headers: (string | null)[], headerRowNumber = 1): HeaderResolution {
  const columns = new Map<ExcelColumnDef, number>();
  const errors: ErrorDetail[] = [];
  headers.forEach((raw, index) => {
    const text = raw?.trim() ?? '';
    if (!text) {
      return;
    }
    const column = findColumnByHeader(text);
    if (!column) {
      return; // extra columns are allowed and simply not imported
    }
    if (columns.has(column)) {
      errors.push({ row: headerRowNumber, column: column.header, field: column.field, rejectedValue: text, code: C.duplicateColumn, message: `Column '${column.header}' appears more than once ('${text}').` });
    } else {
      columns.set(column, index);
    }
  });
  EXCEL_COLUMNS.filter((c) => !columns.has(c)).forEach((c) =>
    errors.push({ row: headerRowNumber, column: c.header, field: c.field, code: C.missingColumn, message: `Required column '${c.header}' is missing (also accepted: ${c.aliases.join(', ')}).` }),
  );
  return { columns, errors };
}

/** One sentence naming exactly what is wrong with the header row (same wording as the backend). */
export function describeHeaderProblems(errors: ErrorDetail[]): string {
  const names = (code: string) => errors.filter((e) => e.code === code).map((e) => e.column).join(', ');
  const parts: string[] = [];
  if (names(C.missingColumn)) parts.push(`Missing required column(s): ${names(C.missingColumn)}.`);
  if (names(C.duplicateColumn)) parts.push(`Duplicate column(s): ${names(C.duplicateColumn)}.`);
  return parts.join(' ') || 'The header row is invalid.';
}

// ---------------------------------------------------------------- cells

export function isBlank(cell: RawCell): boolean {
  return cell.kind === 'blank' || (cell.kind === 'text' && cell.value.trim() === '');
}

export function displayValue(cell: RawCell): string | undefined {
  switch (cell.kind) {
    case 'text':
      return cell.value.trim() || undefined;
    case 'number':
      return String(cell.value);
    case 'bool':
      return String(cell.value);
    case 'error':
      return '#ERROR';
    default:
      return undefined;
  }
}

function common<T>(cell: RawCell): Conversion<T> | null {
  if (cell.kind === 'uncomputed') return { ok: 'skip' };
  if (cell.kind === 'error') return { ok: false, code: C.formulaError, message: cell.message };
  if (isBlank(cell)) return { ok: false, code: C.required, message: 'Value is required.' };
  return null;
}

export function toText(cell: RawCell): Conversion<string> {
  const early = common<string>(cell);
  if (early) return early;
  if (cell.kind === 'text') return { ok: true, value: cell.value.trim() };
  if (cell.kind === 'number') return { ok: true, value: String(cell.value) };
  return { ok: false, code: C.invalidText, message: 'Expected text but found a boolean.' };
}

export function toIsoDate(cell: RawCell): Conversion<string> {
  const early = common<string>(cell);
  if (early) return early;
  if (cell.kind === 'number') {
    if (!cell.date || !cell.dateParts) {
      return { ok: false, code: C.invalidDate, message: `Number '${cell.value}' is not formatted as a date.` };
    }
    const { y, m, d } = cell.dateParts;
    return isoIfValid(y, m, d) ?? { ok: false, code: C.invalidDate, message: `'${cell.value}' is not a valid Excel date.` };
  }
  if (cell.kind === 'text') {
    const text = cell.value.trim();
    for (const pattern of DATE_PATTERNS) {
      const match = pattern.regex.exec(text);
      if (!match) continue;
      const parts: Record<string, number> = {};
      pattern.order.forEach((part, i) => {
        const raw = match[i + 1];
        if (part === 'mon') parts['m'] = MONTHS.indexOf(raw.toLowerCase()) + 1;
        else parts[part] = Number(raw);
      });
      const result = isoIfValid(parts['y'], parts['m'], parts['d']);
      if (result) return result;
    }
    return { ok: false, code: C.invalidDate, message: `'${text}' is not a valid date. Accepted formats: ${IMPORT_RULES.dateFormats.join(', ')}.` };
  }
  return { ok: false, code: C.invalidDate, message: 'Expected a date but found a boolean.' };
}

export function toMoney(cell: RawCell): Conversion<number> {
  const early = common<number>(cell);
  if (early) return early;
  let value: number;
  if (cell.kind === 'number') {
    value = cell.value;
  } else if (cell.kind === 'text') {
    const cleaned = cell.value.replace(CURRENCY_NOISE, '');
    value = /^-?(\d+\.?\d*|\.\d+)$/.test(cleaned) ? Number(cleaned) : NaN;
    if (Number.isNaN(value)) {
      return { ok: false, code: C.invalidNumber, message: `'${cell.value.trim()}' is not a valid amount.` };
    }
  } else {
    return { ok: false, code: C.invalidNumber, message: 'Expected an amount but found a boolean.' };
  }
  return { ok: true, value: Math.round((value + Number.EPSILON) * 100) / 100 };
}

export function toInteger(cell: RawCell): Conversion<number> {
  const early = common<number>(cell);
  if (early) return early;
  let value: number;
  if (cell.kind === 'number') {
    value = cell.value;
  } else if (cell.kind === 'text') {
    const cleaned = cell.value.trim().replace(/,/g, '');
    value = /^-?\d+(\.\d+)?$/.test(cleaned) ? Number(cleaned) : NaN;
  } else {
    return { ok: false, code: C.invalidInteger, message: 'Expected a number but found a boolean.' };
  }
  if (!Number.isInteger(value) || Math.abs(value) > 2_147_483_647) {
    return { ok: false, code: C.invalidInteger, message: `'${displayValue(cell)}' is not a whole number.` };
  }
  return { ok: true, value };
}

function isoIfValid(y: number, m: number, d: number): Conversion<string> | null {
  if (!y || !m || !d || m < 1 || m > 12) return null;
  const date = new Date(Date.UTC(y, m - 1, d));
  if (date.getUTCFullYear() !== y || date.getUTCMonth() !== m - 1 || date.getUTCDate() !== d) return null;
  return { ok: true, value: `${String(y).padStart(4, '0')}-${String(m).padStart(2, '0')}-${String(d).padStart(2, '0')}` };
}

/** Today as yyyy-MM-dd in the user's local time zone. */
export function localIsoToday(now: Date = new Date()): string {
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  const d = String(now.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

// ---------------------------------------------------------------- rows

export interface RowValidation {
  row: ParsedRow | null;
  errors: ErrorDetail[];
  /** true when a formula could not be evaluated locally – the server will check it */
  deferred: boolean;
}

/** Converts and validates one data row with the same rules as the backend. */
export function validateRow(rowNumber: number, cells: Map<ExcelColumnDef, RawCell>, today: string): RowValidation {
  const errors: ErrorDetail[] = [];
  let deferred = false;
  const values: Partial<ParsedRow> = { rowNumber };

  const fail = (column: ExcelColumnDef, cell: RawCell | undefined, code: string, message: string) =>
    errors.push({ row: rowNumber, column: column.header, field: column.field, rejectedValue: cell ? displayValue(cell) : undefined, code, message: `${column.header}: ${message}` });

  for (const column of EXCEL_COLUMNS) {
    const cell = cells.get(column) ?? { kind: 'blank' };
    const result: Conversion<string | number> =
      column.kind === 'date' ? toIsoDate(cell)
        : column.kind === 'money' ? toMoney(cell)
          : column.kind === 'integer' ? toInteger(cell)
            : toText(cell);
    if (result.ok === 'skip') {
      deferred = true;
      continue;
    }
    if (!result.ok) {
      fail(column, cell, result.code, result.message);
      continue;
    }
    const value = result.value;
    switch (column.kind) {
      case 'sku': {
        const sku = String(value).toUpperCase();
        if (column.maxLength && sku.length > column.maxLength) fail(column, cell, C.tooLong, `must be at most ${column.maxLength} characters.`);
        else if (!IMPORT_RULES.skuPattern.test(sku)) fail(column, cell, C.invalidFormat, "may only contain letters, digits, '.', '_' and '-'.");
        values.sku = sku;
        break;
      }
      case 'text':
        if (column.maxLength && String(value).length > column.maxLength) fail(column, cell, C.tooLong, `must be at most ${column.maxLength} characters.`);
        (values as Record<string, unknown>)[column.field] = value;
        break;
      case 'date':
        if (String(value) > today) fail(column, cell, C.futureDate, `cannot be in the future (today is ${today}).`);
        else if (String(value) < IMPORT_RULES.minPurchaseDate) fail(column, cell, C.dateTooOld, `must be on or after ${IMPORT_RULES.minPurchaseDate}.`);
        values.purchaseDate = String(value);
        break;
      case 'money':
        if (Number(value) < IMPORT_RULES.minUnitPrice) fail(column, cell, C.outOfRange, 'must be greater than 0.');
        else if (Number(value) > IMPORT_RULES.maxUnitPrice) fail(column, cell, C.outOfRange, 'is too large.');
        values.unitPrice = Number(value);
        break;
      case 'integer':
        if (Number(value) < 0) fail(column, cell, C.outOfRange, 'cannot be negative.');
        else if (Number(value) > IMPORT_RULES.maxQuantity) fail(column, cell, C.outOfRange, `must be at most ${IMPORT_RULES.maxQuantity.toLocaleString('en-US')}.`);
        values.quantity = Number(value);
        break;
    }
  }
  const complete = !deferred && errors.length === 0;
  return { row: complete ? (values as ParsedRow) : null, errors, deferred };
}

// ---------------------------------------------------------------- duplicates

export function rowKey(row: ParsedRow): string {
  return `${row.sku}|${row.purchaseDate}`;
}

export function sameContent(a: ParsedRow, b: ParsedRow): boolean {
  return (
    a.sku === b.sku &&
    a.productName === b.productName &&
    a.category === b.category &&
    a.purchaseDate === b.purchaseDate &&
    a.unitPrice === b.unitPrice &&
    a.quantity === b.quantity
  );
}

/** Same semantics as DuplicateRecordDetector#findDuplicatesWithinFile. */
export function findDuplicateRows(rows: ParsedRow[]): ErrorDetail[] {
  const firstByKey = new Map<string, ParsedRow>();
  const errors: ErrorDetail[] = [];
  for (const row of rows) {
    const first = firstByKey.get(rowKey(row));
    if (!first) {
      firstByKey.set(rowKey(row), row);
      continue;
    }
    const base = { row: row.rowNumber, column: 'Product SKU', field: 'sku', rejectedValue: `${row.sku} / ${row.purchaseDate}` };
    errors.push(
      sameContent(row, first)
        ? { ...base, code: C.duplicateRow, message: `Row ${row.rowNumber} is an exact duplicate of row ${first.rowNumber}.` }
        : {
            ...base,
            code: C.duplicateKey,
            message: `Row ${row.rowNumber} has the same Product SKU '${row.sku}' and Purchase Date ${row.purchaseDate} as row ${first.rowNumber} but different values. SKU + Purchase Date must be unique.`,
          },
    );
  }
  return errors;
}
