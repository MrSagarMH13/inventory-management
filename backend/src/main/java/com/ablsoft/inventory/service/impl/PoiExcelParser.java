package com.ablsoft.inventory.service.impl;

import com.ablsoft.inventory.config.ImportProperties;
import com.ablsoft.inventory.excel.CellConverters;
import com.ablsoft.inventory.excel.Conversion;
import com.ablsoft.inventory.excel.ExcelColumn;
import com.ablsoft.inventory.excel.ExcelParseResult;
import com.ablsoft.inventory.excel.PoiCellReader;
import com.ablsoft.inventory.excel.ProductRow;
import com.ablsoft.inventory.excel.RawCellValue;
import com.ablsoft.inventory.exception.ApplicationException;
import com.ablsoft.inventory.exception.ErrorCode;
import com.ablsoft.inventory.exception.ErrorDetail;
import com.ablsoft.inventory.exception.ExcelFormatException;
import com.ablsoft.inventory.exception.InvalidFileException;
import com.ablsoft.inventory.service.ExcelParser;
import com.ablsoft.inventory.validation.ProductRowValidator;
import org.apache.poi.EncryptedDocumentException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.ss.util.CellReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Apache POI based {@link ExcelParser}. Reads the first sheet, locates columns by header
 * name (any order, case/spacing insensitive, common aliases), ignores extra columns,
 * evaluates formulas and converts every cell, collecting all errors.
 */
@Service
public class PoiExcelParser implements ExcelParser {

    private static final Logger log = LoggerFactory.getLogger(PoiExcelParser.class);

    private final ImportProperties properties;
    private final ProductRowValidator rowValidator;

    public PoiExcelParser(ImportProperties properties, ProductRowValidator rowValidator) {
        this.properties = properties;
        this.rowValidator = rowValidator;
    }

    @Override
    public ExcelParseResult parse(byte[] workbookContent) {
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(workbookContent))) {
            return parseWorkbook(workbook);
        } catch (ApplicationException e) {
            throw e;
        } catch (EncryptedDocumentException e) {
            throw new InvalidFileException(ErrorCode.CORRUPT_FILE, "Password protected workbooks are not supported.");
        } catch (IOException | RuntimeException e) {
            log.warn("Unreadable workbook: {}", e.toString());
            throw new InvalidFileException(ErrorCode.CORRUPT_FILE);
        }
    }

    private ExcelParseResult parseWorkbook(Workbook workbook) {
        if (workbook.getNumberOfSheets() == 0) {
            throw new ExcelFormatException("The workbook does not contain any sheet.");
        }
        Sheet sheet = workbook.getSheetAt(0);
        if (sheet.getPhysicalNumberOfRows() == 0) {
            throw new ExcelFormatException("The first sheet '%s' is empty. Expected a header row with: %s."
                    .formatted(sheet.getSheetName(), expectedHeaders()));
        }
        FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();
        int headerIndex = sheet.getFirstRowNum();
        Map<ExcelColumn, Integer> columns = resolveHeader(sheet.getRow(headerIndex), evaluator);

        List<ProductRow> rows = new ArrayList<>();
        List<ErrorDetail> errors = new ArrayList<>();
        int dataRows = 0;
        for (int r = headerIndex + 1; r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (row == null) {
                continue;
            }
            Map<ExcelColumn, RawCellValue> values = new EnumMap<>(ExcelColumn.class);
            columns.forEach((column, index) -> values.put(column, PoiCellReader.read(row.getCell(index), evaluator)));
            if (values.values().stream().allMatch(RawCellValue::isBlank)) {
                continue; // tolerate empty spacer rows
            }
            if (++dataRows > properties.maxRows()) {
                throw new ExcelFormatException("The file contains more than %d data rows. Split it into smaller files."
                        .formatted(properties.maxRows()));
            }
            convertRow(r + 1, values, rows, errors);
        }
        if (dataRows == 0) {
            throw new ExcelFormatException("The file contains a header row but no data rows.");
        }
        return new ExcelParseResult(rows, errors);
    }

    private Map<ExcelColumn, Integer> resolveHeader(Row header, FormulaEvaluator evaluator) {
        Map<ExcelColumn, Integer> columns = new EnumMap<>(ExcelColumn.class);
        List<ErrorDetail> problems = new ArrayList<>();
        int headerRowNumber = header.getRowNum() + 1;
        for (int c = 0; c < Math.max(header.getLastCellNum(), 0); c++) {
            Cell cell = header.getCell(c);
            RawCellValue raw = PoiCellReader.read(cell, evaluator);
            if (raw.isBlank()) {
                continue;
            }
            String text = display(raw);
            String cellRef = new CellReference(header.getRowNum(), c).formatAsString();
            var column = ExcelColumn.fromHeader(text);
            if (column.isEmpty()) {
                // Extra columns (notes, internal codes...) are allowed and simply not imported.
                log.debug("Ignoring unrecognised column '{}' in cell {}", text, cellRef);
            } else if (columns.putIfAbsent(column.get(), c) != null) {
                problems.add(new ErrorDetail(headerRowNumber, column.get().header(), column.get().field(), text,
                        "DUPLICATE_COLUMN", "Column '%s' appears more than once (cell %s holds '%s')."
                        .formatted(column.get().header(), cellRef, text)));
            }
        }
        Arrays.stream(ExcelColumn.values())
                .filter(column -> !columns.containsKey(column))
                .forEach(column -> problems.add(new ErrorDetail(headerRowNumber, column.header(), column.field(),
                        null, "MISSING_COLUMN", "Required column '%s' is missing (also accepted: %s)."
                        .formatted(column.header(), String.join(", ", column.acceptedNames().subList(1, column.acceptedNames().size()))))));
        if (!problems.isEmpty()) {
            throw new ExcelFormatException(describeHeaderProblems(problems), problems);
        }
        return columns;
    }

    private void convertRow(int rowNumber, Map<ExcelColumn, RawCellValue> values,
                            List<ProductRow> rows, List<ErrorDetail> errors) {
        RowConverter converter = new RowConverter(rowNumber, values);
        String sku = converter.take(ExcelColumn.SKU, CellConverters::toText);
        String name = converter.take(ExcelColumn.PRODUCT_NAME, CellConverters::toText);
        String category = converter.take(ExcelColumn.CATEGORY, CellConverters::toText);
        LocalDate purchaseDate = converter.take(ExcelColumn.PURCHASE_DATE, CellConverters::toDate);
        BigDecimal unitPrice = converter.take(ExcelColumn.UNIT_PRICE, CellConverters::toMoney);
        Integer quantity = converter.take(ExcelColumn.QUANTITY, CellConverters::toInteger);

        ProductRow row = new ProductRow(rowNumber, sku == null ? null : sku.toUpperCase(Locale.ROOT), name, category,
                purchaseDate, unitPrice, quantity);
        List<ErrorDetail> rowErrors = new ArrayList<>(converter.errors);
        rowErrors.addAll(rowValidator.validate(row, converter.failedFields));
        if (rowErrors.isEmpty()) {
            rows.add(row);
        } else {
            errors.addAll(rowErrors);
        }
    }

    /** One sentence naming exactly what is wrong, e.g. "Missing required column(s): Unit Price, Quantity." */
    static String describeHeaderProblems(List<ErrorDetail> problems) {
        String missing = columnsWithCode(problems, "MISSING_COLUMN");
        String duplicate = columnsWithCode(problems, "DUPLICATE_COLUMN");
        StringBuilder message = new StringBuilder();
        if (!missing.isEmpty()) {
            message.append("Missing required column(s): ").append(missing).append('.');
        }
        if (!duplicate.isEmpty()) {
            message.append(message.isEmpty() ? "" : " ").append("Duplicate column(s): ").append(duplicate).append('.');
        }
        return message.isEmpty() ? "The header row is invalid." : message.toString();
    }

    private static String columnsWithCode(List<ErrorDetail> problems, String code) {
        return String.join(", ", problems.stream().filter(p -> code.equals(p.code())).map(ErrorDetail::column).toList());
    }

    private static String expectedHeaders() {
        return String.join(", ", Arrays.stream(ExcelColumn.values()).map(ExcelColumn::header).toList());
    }

    static String display(RawCellValue raw) {
        return switch (raw) {
            case RawCellValue.Text(String value) -> value.strip();
            case RawCellValue.Numeric(double value, boolean ignored) ->
                    BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
            case RawCellValue.Bool(boolean value) -> String.valueOf(value);
            case RawCellValue.Failed(String code, String message) -> "#" + code;
            case RawCellValue.Blank ignored -> "";
        };
    }

    /** Collects conversion errors for one row. */
    private static final class RowConverter {
        private final int rowNumber;
        private final Map<ExcelColumn, RawCellValue> values;
        private final List<ErrorDetail> errors = new ArrayList<>();
        private final Set<String> failedFields = new HashSet<>();

        RowConverter(int rowNumber, Map<ExcelColumn, RawCellValue> values) {
            this.rowNumber = rowNumber;
            this.values = values;
        }

        <T> T take(ExcelColumn column, Function<RawCellValue, Conversion<T>> converter) {
            RawCellValue raw = values.getOrDefault(column, RawCellValue.BLANK);
            return switch (converter.apply(raw)) {
                case Conversion.Success<T>(T value) -> value;
                case Conversion.Failure<T>(String code, String message) -> {
                    failedFields.add(column.field());
                    String rejected = raw.isBlank() ? null : display(raw);
                    errors.add(new ErrorDetail(rowNumber, column.header(), column.field(), rejected, code,
                            "%s: %s".formatted(column.header(), message)));
                    yield null;
                }
            };
        }
    }
}
