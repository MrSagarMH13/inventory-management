import { Injectable } from '@angular/core';
import * as XLSX from 'xlsx';
import { ApiError, ErrorDetail } from '../../../core/models/api-error.model';
import { clientError } from '../../../core/utils/api-error.mapper';
import { ExcelColumnDef, FILE_ERROR_CODES, IMPORT_RULES } from './excel-schema';
import {
  ParsedRow,
  RawCell,
  describeHeaderProblems,
  findDuplicateRows,
  hasExcelSignature,
  isBlank,
  localIsoToday,
  resolveHeaders,
  validateFileMetadata,
  validateRow,
} from './excel-validation.rules';

export interface ClientValidationResult {
  valid: boolean;
  rowCount: number;
  error?: ApiError;
}

/**
 * Validates an Excel file in the browser before it is uploaded, using the same rules and
 * error codes as the backend, so users get instant, identical feedback. The backend still
 * re-validates everything: this is a convenience, not a trust boundary.
 */
@Injectable({ providedIn: 'root' })
export class ExcelFileValidatorService {
  async validate(file: File, today: string = localIsoToday()): Promise<ClientValidationResult> {
    const metaError = validateFileMetadata(file);
    if (metaError) {
      return this.invalid(metaError.code, metaError.message, [], 0);
    }

    const bytes = new Uint8Array(await file.arrayBuffer());
    if (!hasExcelSignature(file.name, bytes)) {
      return this.invalid(FILE_ERROR_CODES.invalidType, `The content of '${file.name}' is not a valid Excel workbook.`, [], 0);
    }

    let workbook: XLSX.WorkBook;
    try {
      workbook = XLSX.read(bytes, { type: 'array', cellDates: false, cellNF: true, cellFormula: true, sheetRows: IMPORT_RULES.maxRows + 50 });
    } catch {
      return this.invalid(FILE_ERROR_CODES.corrupt, 'The file could not be read as an Excel workbook.', [], 0);
    }

    const sheetName = workbook.SheetNames[0];
    const sheet = sheetName ? workbook.Sheets[sheetName] : undefined;
    if (!sheet || !sheet['!ref']) {
      return this.invalid(FILE_ERROR_CODES.invalidFormat, 'The first sheet is empty. Expected a header row.', [], 0);
    }

    const range = XLSX.utils.decode_range(sheet['!ref']);
    const headerRow = range.s.r;
    const headers: (string | null)[] = [];
    for (let c = 0; c <= range.e.c; c++) {
      const cell = readCell(sheet, headerRow, c);
      headers[c] = cell.kind === 'text' ? cell.value : cell.kind === 'number' ? String(cell.value) : null;
    }
    const { columns, errors: headerErrors } = resolveHeaders(headers, headerRow + 1);
    if (headerErrors.length) {
      return this.invalid(FILE_ERROR_CODES.invalidFormat, describeHeaderProblems(headerErrors), headerErrors, 0);
    }

    const rows: ParsedRow[] = [];
    const errors: ErrorDetail[] = [];
    let dataRows = 0;
    for (let r = headerRow + 1; r <= range.e.r; r++) {
      const cells = new Map<ExcelColumnDef, RawCell>();
      columns.forEach((index, column) => cells.set(column, readCell(sheet, r, index)));
      if ([...cells.values()].every(isBlank)) {
        continue;
      }
      if (++dataRows > IMPORT_RULES.maxRows) {
        return this.invalid(FILE_ERROR_CODES.invalidFormat, `The file contains more than ${IMPORT_RULES.maxRows} data rows.`, [], dataRows);
      }
      const result = validateRow(r + 1, cells, today);
      errors.push(...result.errors);
      if (result.row) {
        rows.push(result.row);
      }
    }

    if (dataRows === 0) {
      return this.invalid(FILE_ERROR_CODES.invalidFormat, 'The file contains a header row but no data rows.', [], 0);
    }
    if (errors.length) {
      const rowsInError = new Set(errors.map((e) => e.row)).size;
      return this.invalid(FILE_ERROR_CODES.validationFailed, `Found ${errors.length} error(s) in ${rowsInError} row(s). Fix the file and try again.`, errors, dataRows);
    }
    const duplicates = findDuplicateRows(rows);
    if (duplicates.length) {
      return this.invalid(FILE_ERROR_CODES.duplicateRecord, `Found ${duplicates.length} duplicate record(s) in the file.`, duplicates, dataRows);
    }
    // cells holding un-cached formulas are skipped here; the server evaluates them
    return { valid: true, rowCount: dataRows };
  }

  private invalid(code: string, message: string, details: ErrorDetail[], rowCount: number): ClientValidationResult {
    return { valid: false, rowCount, error: clientError(code, message, details) };
  }
}

/** Adapts a SheetJS cell to the library independent {@link RawCell}. */
export function readCell(sheet: XLSX.WorkSheet, r: number, c: number): RawCell {
  const cell = sheet[XLSX.utils.encode_cell({ r, c })] as XLSX.CellObject | undefined;
  if (!cell || cell.t === 'z') {
    return { kind: 'blank' };
  }
  if (cell.f !== undefined && cell.v === undefined) {
    return { kind: 'uncomputed' };
  }
  switch (cell.t) {
    case 'e':
      return { kind: 'error', message: `Formula${cell.f ? ` '=${cell.f}'` : ''} evaluates to an error ${cell.w ?? '#ERROR'}.` };
    case 'b':
      return { kind: 'bool', value: Boolean(cell.v) };
    case 'n': {
      const value = Number(cell.v);
      const format = typeof cell.z === 'string' ? cell.z : undefined;
      const date = !!format && XLSX.SSF.is_date(format);
      const parsed = date ? XLSX.SSF.parse_date_code(value) : undefined;
      return { kind: 'number', value, date, dateParts: parsed ? { y: parsed.y, m: parsed.m, d: parsed.d } : undefined };
    }
    case 'd': {
      const d = cell.v as Date;
      return { kind: 'number', value: 0, date: true, dateParts: { y: d.getFullYear(), m: d.getMonth() + 1, d: d.getDate() } };
    }
    default:
      return { kind: 'text', value: String(cell.v ?? '') };
  }
}
