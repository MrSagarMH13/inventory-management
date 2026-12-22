import * as XLSX from 'xlsx';

export const HEADERS = ['Product SKU', 'Product Name', 'Category', 'Purchase Date', 'Unit Price', 'Quantity'];

export type TestCell = string | number | boolean | null | { date: string } | { formula: string; cached?: number | string } | { error: string };

/** Builds real .xlsx/.xls files in memory with SheetJS for validator tests. */
export function buildWorkbook(rows: TestCell[][], options: { headers?: string[] | null; bookType?: 'xlsx' | 'xls' } = {}): Uint8Array {
  const headers = options.headers === undefined ? HEADERS : options.headers;
  const sheet: XLSX.WorkSheet = {};
  const all: TestCell[][] = headers ? [headers, ...rows] : rows;
  let maxCol = 0;
  all.forEach((row, r) =>
    row.forEach((value, c) => {
      maxCol = Math.max(maxCol, c);
      const cell = toCell(value);
      if (cell) {
        sheet[XLSX.utils.encode_cell({ r, c })] = cell;
      }
    }),
  );
  if (all.length) {
    sheet['!ref'] = XLSX.utils.encode_range({ s: { r: 0, c: 0 }, e: { r: all.length - 1, c: maxCol } });
  }
  const workbook = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(workbook, sheet, 'Products');
  return new Uint8Array(XLSX.write(workbook, { type: 'array', bookType: options.bookType ?? 'xlsx', cellStyles: true }));
}

export function toFile(bytes: Uint8Array | string, name = 'products.xlsx'): File {
  return new File([bytes as BlobPart], name);
}

export function excelSerial(iso: string): number {
  const [y, m, d] = iso.split('-').map(Number);
  return (Date.UTC(y, m - 1, d) - Date.UTC(1899, 11, 30)) / 86_400_000;
}

function toCell(value: TestCell): XLSX.CellObject | null {
  if (value === null) return null;
  if (typeof value === 'string') return { t: 's', v: value };
  if (typeof value === 'number') return { t: 'n', v: value };
  if (typeof value === 'boolean') return { t: 'b', v: value };
  if ('date' in value) return { t: 'n', v: excelSerial(value.date), z: 'yyyy-mm-dd' };
  if ('error' in value) return { t: 'e', v: 0x07, w: value.error, f: '1/0' };
  const cell: XLSX.CellObject = { t: typeof value.cached === 'string' ? 's' : 'n', f: value.formula };
  if (value.cached !== undefined) cell.v = value.cached;
  return cell;
}
