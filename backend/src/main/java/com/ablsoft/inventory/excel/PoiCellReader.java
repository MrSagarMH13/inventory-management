package com.ablsoft.inventory.excel;

import org.apache.poi.ss.formula.eval.NotImplementedException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.ss.usermodel.FormulaEvaluator;

/**
 * Adapts Apache POI cells to {@link RawCellValue}. Formulas are evaluated with the
 * workbook's {@link FormulaEvaluator}; evaluation problems (unsupported functions, external
 * references, #DIV/0!, #REF!, circular references...) become {@link RawCellValue.Failed}
 * so they are reported per cell instead of aborting the import.
 */
public final class PoiCellReader {

    private PoiCellReader() {
    }

    public static RawCellValue read(Cell cell, FormulaEvaluator evaluator) {
        if (cell == null) {
            return RawCellValue.BLANK;
        }
        return switch (cell.getCellType()) {
            case FORMULA -> evaluateFormula(cell, evaluator);
            case STRING -> new RawCellValue.Text(cell.getStringCellValue());
            case NUMERIC -> new RawCellValue.Numeric(cell.getNumericCellValue(), isDateFormatted(cell));
            case BOOLEAN -> new RawCellValue.Bool(cell.getBooleanCellValue());
            case ERROR -> excelError(cell.getErrorCellValue(), "Cell contains an error value");
            case BLANK, _NONE -> RawCellValue.BLANK;
        };
    }

    private static RawCellValue evaluateFormula(Cell cell, FormulaEvaluator evaluator) {
        String formula = safeFormula(cell);
        CellValue value;
        try {
            value = evaluator.evaluate(cell);
        } catch (NotImplementedException e) {
            return new RawCellValue.Failed(CellConverters.FORMULA_ERROR,
                    "Formula '=%s' uses an unsupported function.".formatted(formula));
        } catch (RuntimeException e) {
            return new RawCellValue.Failed(CellConverters.FORMULA_ERROR,
                    "Formula '=%s' could not be evaluated: %s".formatted(formula, rootMessage(e)));
        }
        if (value == null) {
            return RawCellValue.BLANK;
        }
        return switch (value.getCellType()) {
            case STRING -> new RawCellValue.Text(value.getStringValue());
            case NUMERIC -> new RawCellValue.Numeric(value.getNumberValue(), isDateFormatted(cell));
            case BOOLEAN -> new RawCellValue.Bool(value.getBooleanValue());
            case ERROR -> excelError(value.getErrorValue(), "Formula '=%s' evaluates to an error".formatted(formula));
            case BLANK, _NONE, FORMULA -> RawCellValue.BLANK;
        };
    }

    private static RawCellValue excelError(byte errorCode, String prefix) {
        String text;
        try {
            text = FormulaError.forInt(errorCode).getString();
        } catch (IllegalArgumentException e) {
            text = "#ERROR";
        }
        return new RawCellValue.Failed(CellConverters.FORMULA_ERROR, "%s %s.".formatted(prefix, text));
    }

    private static boolean isDateFormatted(Cell cell) {
        CellStyle style = cell.getCellStyle();
        return style != null && DateUtil.isADateFormat(style.getDataFormat(), style.getDataFormatString());
    }

    private static String safeFormula(Cell cell) {
        try {
            return cell.getCellFormula();
        } catch (RuntimeException e) {
            return "?";
        }
    }

    private static String rootMessage(Throwable throwable) {
        Throwable root = throwable;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root.getMessage() == null ? root.getClass().getSimpleName() : root.getMessage();
    }
}
