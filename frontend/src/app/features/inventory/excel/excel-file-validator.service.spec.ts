import { TestBed } from '@angular/core/testing';
import { buildWorkbook, toFile } from '../../../../testing/excel-test-file';
import * as XLSX from 'xlsx';
import { ExcelFileValidatorService, readCell } from './excel-file-validator.service';

const TODAY = '2026-06-30';

describe('ExcelFileValidatorService', () => {
  let service: ExcelFileValidatorService;

  beforeEach(() => {
    service = TestBed.inject(ExcelFileValidatorService);
  });

  const validate = (bytes: Uint8Array | string, name?: string) => service.validate(toFile(bytes, name), TODAY);

  it('accepts a valid workbook', async () => {
    const result = await validate(
      buildWorkbook([
        ['SKU-1', 'Mouse', 'Electronics', { date: '2026-06-01' }, 24.99, 120],
        ['SKU-2', 'Desk', 'Furniture', '15/06/2026', '$1,249.50', '4'],
      ]),
    );
    expect(result).toEqual({ valid: true, rowCount: 2 });
  });

  it('accepts legacy .xls workbooks', async () => {
    const result = await validate(buildWorkbook([['SKU-1', 'Mouse', 'E', '2026-06-01', 1, 1]], { bookType: 'xls' }), 'old.xls');
    expect(result.valid).toBe(true);
  });

  it('rejects files that are not Excel before parsing', async () => {
    const csv = await validate('sku,name\n1,2', 'data.xlsx');
    expect(csv.error?.code).toBe('INVALID_FILE_TYPE');
    const ext = await validate(buildWorkbook([]), 'data.csv');
    expect(ext.error?.code).toBe('INVALID_FILE_TYPE');
    const empty = await validate(new Uint8Array(), 'empty.xlsx');
    expect(empty.error?.code).toBe('FILE_EMPTY');
  });

  it('rejects a corrupt zip', async () => {
    const result = await validate(new Uint8Array([0x50, 0x4b, 0x03, 0x04, 1, 2, 3]));
    expect(result.error?.code).toBe('CORRUPT_FILE');
  });

  it('accepts alternative header names and extra columns', async () => {
    const result = await validate(
      buildWorkbook([['A-1', 'Mouse', 'E', '2026-01-01', 1, 1, 'note']], { headers: ['SKU', 'Name', 'category', 'Purchase_Date', 'Price', 'QTY', 'Notes'] }),
    );
    expect(result).toEqual({ valid: true, rowCount: 1 });
  });

  it('rejects missing headers with details', async () => {
    const result = await validate(buildWorkbook([['A', 'B', 'C']], { headers: ['SKU', 'Product Name', 'Category'] }));
    expect(result.error?.code).toBe('INVALID_EXCEL_FORMAT');
    expect(result.error?.details.map((d) => d.column)).toEqual(['Purchase Date', 'Unit Price', 'Quantity']);
    expect(result.error?.message).toBe('Missing required column(s): Purchase Date, Unit Price, Quantity.');
  });

  it('rejects header-only and empty sheets', async () => {
    expect((await validate(buildWorkbook([]))).error?.message).toContain('no data rows');
    expect((await validate(buildWorkbook([], { headers: null }))).error?.message).toContain('empty');
  });

  it('reports cell errors including cached formula errors, skipping blank rows', async () => {
    const result = await validate(
      buildWorkbook([
        ['SKU-1', 'Mouse', 'E', '2026-06-01', 1, 1],
        [null, null, null, null, null, null],
        ['SKU-2', '', 'E', 'not a date', { error: '#DIV/0!' }, 2.5],
      ]),
    );
    expect(result.valid).toBe(false);
    expect(result.rowCount).toBe(2);
    expect(result.error?.code).toBe('EXCEL_VALIDATION_FAILED');
    expect(result.error?.details.map((d) => [d.row, d.column, d.code])).toEqual([
      [4, 'Product Name', 'REQUIRED'],
      [4, 'Purchase Date', 'INVALID_DATE'],
      [4, 'Unit Price', 'FORMULA_ERROR'],
      [4, 'Quantity', 'INVALID_INTEGER'],
    ]);
    expect(result.error?.message).toContain('4 error(s) in 1 row(s)');
  });

  it('uses cached formula results and defers un-cached formulas to the server', async () => {
    const result = await validate(
      buildWorkbook([
        ['SKU-1', 'Mouse', 'E', '2026-06-01', { formula: 'ROUND(10/3,2)', cached: 3.33 }, { formula: 'SUM(2,3)' }],
      ]),
    );
    expect(result.valid).toBe(true);
  });

  it('rejects duplicate rows inside the file', async () => {
    const result = await validate(
      buildWorkbook([
        ['SKU-1', 'Mouse', 'E', '2026-06-01', 1, 1],
        ['sku-1', 'Mouse', 'E', '2026-06-01', 1, 1],
        ['SKU-1', 'Mouse v2', 'E', '01/06/2026', 1, 1],
      ]),
    );
    expect(result.error?.code).toBe('DUPLICATE_RECORD');
    expect(result.error?.details.map((d) => d.code)).toEqual(['DUPLICATE_ROW', 'DUPLICATE_KEY']);
  });

  it('rejects future purchase dates', async () => {
    const result = await validate(buildWorkbook([['SKU-1', 'Mouse', 'E', { date: '2026-07-01' }, 1, 1]]));
    expect(result.error?.details[0].code).toBe('FUTURE_DATE');
  });

  describe('readCell', () => {
    const sheet = (cell: XLSX.CellObject): XLSX.WorkSheet => ({ A1: cell, '!ref': 'A1' });

    it('treats a formula stub without cached result as uncomputed (server evaluates it)', () => {
      // regression: files written by scripts store <f>SUM(10,15)</f><v/>; SheetJS exposes them as stubs
      expect(readCell(sheet({ t: 'z', f: 'SUM(10,15)', v: 0 } as XLSX.CellObject), 0, 0)).toEqual({ kind: 'uncomputed' });
      expect(readCell(sheet({ t: 'n', f: 'SUM(10,15)' }), 0, 0)).toEqual({ kind: 'uncomputed' });
    });

    it('treats plain stubs and missing cells as blank', () => {
      expect(readCell(sheet({ t: 'z' }), 0, 0)).toEqual({ kind: 'blank' });
      expect(readCell(sheet({ t: 'z' }), 5, 5)).toEqual({ kind: 'blank' });
    });

    it('uses cached formula results and reads error cells', () => {
      expect(readCell(sheet({ t: 'n', f: 'ROUND(1/3,2)', v: 0.33 }), 0, 0)).toMatchObject({ kind: 'number', value: 0.33 });
      expect(readCell(sheet({ t: 'e', f: '1/0', v: 7, w: '#DIV/0!' }), 0, 0)).toMatchObject({ kind: 'error' });
      expect(readCell(sheet({ t: 'b', v: true }), 0, 0)).toEqual({ kind: 'bool', value: true });
    });
  });
});
