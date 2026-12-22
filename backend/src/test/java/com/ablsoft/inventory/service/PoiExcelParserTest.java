package com.ablsoft.inventory.service;

import com.ablsoft.inventory.config.ImportProperties;
import com.ablsoft.inventory.excel.CellConverters;
import com.ablsoft.inventory.excel.ExcelParseResult;
import com.ablsoft.inventory.excel.ProductRow;
import com.ablsoft.inventory.exception.ErrorCode;
import com.ablsoft.inventory.exception.ErrorDetail;
import com.ablsoft.inventory.exception.ExcelFormatException;
import com.ablsoft.inventory.exception.InvalidFileException;
import com.ablsoft.inventory.service.impl.PoiExcelParser;
import com.ablsoft.inventory.support.ExcelTestFile;
import com.ablsoft.inventory.support.TestValidators;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.util.unit.DataSize;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PoiExcelParserTest {

    private static final LocalDate DATE = LocalDate.of(2026, 3, 1);

    private final PoiExcelParser parser = parserWithMaxRows(100);

    private static PoiExcelParser parserWithMaxRows(int maxRows) {
        return new PoiExcelParser(new ImportProperties(DataSize.ofMegabytes(5), maxRows, Set.of("xlsx", "xls")),
                TestValidators.productRowValidator());
    }

    private static ErrorDetail onlyError(ExcelParseResult result) {
        assertThat(result.errors()).hasSize(1);
        return result.errors().getFirst();
    }

    @Nested
    class ValidFiles {

        @Test
        void parsesAllColumnsAndNormalisesSku() {
            byte[] file = ExcelTestFile.create()
                    .row("sku-1", "  Wireless Mouse ", "Electronics", DATE, 24.99, 120)
                    .build();

            ExcelParseResult result = parser.parse(file);

            assertThat(result.errors()).isEmpty();
            assertThat(result.rows()).singleElement().satisfies(row -> {
                assertThat(row.rowNumber()).isEqualTo(2);
                assertThat(row.sku()).isEqualTo("SKU-1");
                assertThat(row.productName()).isEqualTo("Wireless Mouse");
                assertThat(row.category()).isEqualTo("Electronics");
                assertThat(row.purchaseDate()).isEqualTo(DATE);
                assertThat(row.unitPrice()).isEqualByComparingTo("24.99");
                assertThat(row.quantity()).isEqualTo(120);
            });
        }

        @Test
        void acceptsColumnsInAnyOrderAndCaseInsensitiveHeaders() {
            byte[] file = ExcelTestFile.create()
                    .headers("quantity", "UNIT PRICE", "Purchase Date", "category", "Product Name", "product sku")
                    .row(5, 2.5, "2026-03-01", "Cat", "Name", "A1")
                    .build();

            ProductRow row = parser.parse(file).rows().getFirst();

            assertThat(row.sku()).isEqualTo("A1");
            assertThat(row.quantity()).isEqualTo(5);
            assertThat(row.unitPrice()).isEqualByComparingTo("2.50");
        }

        @Test
        void evaluatesFormulas() {
            byte[] file = ExcelTestFile.create()
                    .row("=\"SKU-\"&\"9\"", "=UPPER(\"pen\")", "Office", "=TEXT(DATE(2026,3,1),\"yyyy-mm-dd\")", "=ROUND(10/3,2)", "=SUM(2,3)*2")
                    .build();

            ExcelParseResult result = parser.parse(file);

            assertThat(result.errors()).isEmpty();
            ProductRow row = result.rows().getFirst();
            assertThat(row.sku()).isEqualTo("SKU-9");
            assertThat(row.productName()).isEqualTo("PEN");
            assertThat(row.purchaseDate()).isEqualTo(DATE);
            assertThat(row.unitPrice()).isEqualByComparingTo("3.33");
            assertThat(row.quantity()).isEqualTo(10);
        }

        @Test
        void skipsBlankRows() {
            byte[] file = ExcelTestFile.create()
                    .validRow("A", DATE)
                    .emptyRow()
                    .row(null, "", null, null, null, null)
                    .validRow("B", DATE)
                    .build();

            assertThat(parser.parse(file).rows()).extracting(ProductRow::rowNumber).containsExactly(2, 5);
        }

        @Test
        void readsLegacyXlsWorkbooks() {
            byte[] file = ExcelTestFile.create().validRow("X1", DATE).asXls().build();

            assertThat(parser.parse(file).rows()).hasSize(1);
        }

        @Test
        void acceptsNumericSku() {
            byte[] file = ExcelTestFile.create().row(10045, "Name", "Cat", DATE, 1, 1).build();

            assertThat(parser.parse(file).rows().getFirst().sku()).isEqualTo("10045");
        }
    }

    @Nested
    class FormulaErrors {

        @Test
        void divisionByZeroIsReportedPerCell() {
            byte[] file = ExcelTestFile.create().row("A", "Name", "Cat", DATE, "=1/0", 1).build();

            ErrorDetail error = onlyError(parser.parse(file));

            assertThat(error.row()).isEqualTo(2);
            assertThat(error.column()).isEqualTo("Unit Price");
            assertThat(error.code()).isEqualTo(CellConverters.FORMULA_ERROR);
            assertThat(error.message()).contains("#DIV/0!");
        }

        @Test
        void unsupportedFunctionIsReported() {
            byte[] file = ExcelTestFile.create().row("A", "Name", "Cat", DATE, 1, "=WEBSERVICE(\"http://x\")").build();

            ErrorDetail error = onlyError(parser.parse(file));

            assertThat(error.column()).isEqualTo("Quantity");
            assertThat(error.code()).isEqualTo(CellConverters.FORMULA_ERROR);
        }

        @Test
        void referenceErrorIsReported() {
            byte[] file = ExcelTestFile.create().row("A", "Name", "Cat", DATE, 1, "=#REF!+1").build();

            assertThat(onlyError(parser.parse(file)).message()).contains("#REF!");
        }

        @Test
        void formulaReturningWrongTypeIsAValidationError() {
            byte[] file = ExcelTestFile.create().row("A", "Name", "Cat", DATE, "=\"abc\"", 1).build();

            assertThat(onlyError(parser.parse(file)).code()).isEqualTo(CellConverters.INVALID_NUMBER);
        }
    }

    @Nested
    class InvalidData {

        @Test
        void collectsEveryErrorOfEveryRow() {
            byte[] file = ExcelTestFile.create()
                    .row(null, null, "Cat", "not-a-date", -1, 2.5)
                    .row("ok-1", "Name", "Cat", DATE, 1, 1)
                    .row("bad sku!", "Name", "Cat", LocalDate.of(2099, 1, 1), 1, -3)
                    .build();

            ExcelParseResult result = parser.parse(file);

            assertThat(result.rows()).extracting(ProductRow::sku).containsExactly("OK-1");
            assertThat(result.errors()).extracting(ErrorDetail::row, ErrorDetail::column, ErrorDetail::code)
                    .containsExactlyInAnyOrder(
                            org.assertj.core.groups.Tuple.tuple(2, "Product SKU", "REQUIRED"),
                            org.assertj.core.groups.Tuple.tuple(2, "Product Name", "REQUIRED"),
                            org.assertj.core.groups.Tuple.tuple(2, "Purchase Date", "INVALID_DATE"),
                            org.assertj.core.groups.Tuple.tuple(2, "Unit Price", "OUT_OF_RANGE"),
                            org.assertj.core.groups.Tuple.tuple(2, "Quantity", "INVALID_INTEGER"),
                            org.assertj.core.groups.Tuple.tuple(4, "Product SKU", "INVALID_FORMAT"),
                            org.assertj.core.groups.Tuple.tuple(4, "Purchase Date", "FUTURE_DATE"),
                            org.assertj.core.groups.Tuple.tuple(4, "Quantity", "OUT_OF_RANGE"));
        }

        @Test
        void conversionErrorDoesNotAlsoReportRequired() {
            byte[] file = ExcelTestFile.create().row("A", "Name", "Cat", "bad", 1, 1).build();

            assertThat(onlyError(parser.parse(file)).code()).isEqualTo(CellConverters.INVALID_DATE);
        }

        @Test
        void rejectedValueIsReported() {
            byte[] file = ExcelTestFile.create().row("A", "Name", "Cat", DATE, "ten", 1).build();

            assertThat(onlyError(parser.parse(file)).rejectedValue()).isEqualTo("ten");
        }
    }

    @Nested
    class Structure {

        @Test
        void acceptsAliasesAnyCasingAndIgnoresExtraColumns() {
            byte[] file = ExcelTestFile.create()
                    .headers("SkU", "NAME", "category", "purchase_date", "Price", "qty", "Notes")
                    .row("a-1", "Mouse", "Electronics", DATE, 2.5, 4, "ignored")
                    .build();

            ExcelParseResult result = parser.parse(file);

            assertThat(result.errors()).isEmpty();
            assertThat(result.rows()).singleElement().satisfies(row -> {
                assertThat(row.sku()).isEqualTo("A-1");
                assertThat(row.productName()).isEqualTo("Mouse");
                assertThat(row.unitPrice()).isEqualByComparingTo("2.50");
                assertThat(row.quantity()).isEqualTo(4);
            });
        }

        @Test
        void missingColumnsAreAllReportedWithAcceptedNames() {
            byte[] file = ExcelTestFile.create()
                    .headers("SKU", "Product Name", "Category", "Notes")
                    .row("A", "B", "C", "x")
                    .build();

            assertThatThrownBy(() -> parser.parse(file))
                    .isInstanceOfSatisfying(ExcelFormatException.class, e -> {
                        assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_EXCEL_FORMAT);
                        assertThat(e.getDetails()).extracting(ErrorDetail::column)
                                .containsExactly("Purchase Date", "Unit Price", "Quantity");
                        assertThat(e.getDetails()).extracting(ErrorDetail::code).containsOnly("MISSING_COLUMN");
                        assertThat(e.getDetails().get(1).message()).contains("also accepted: Price");
                        assertThat(e.getMessage()).isEqualTo("Missing required column(s): Purchase Date, Unit Price, Quantity.");
                    });
        }

        @Test
        void duplicateColumnIsReported() {
            byte[] file = ExcelTestFile.create()
                    .headers("Product SKU", "Product Name", "Category", "Purchase Date", "Unit Price", "Quantity", "SKU")
                    .build();

            assertThatThrownBy(() -> parser.parse(file))
                    .isInstanceOfSatisfying(ExcelFormatException.class, e -> {
                        assertThat(e.getDetails()).extracting(ErrorDetail::code).containsExactly("DUPLICATE_COLUMN");
                        assertThat(e.getMessage()).isEqualTo("Duplicate column(s): Product SKU.");
                    });
        }

        @Test
        void headerOnlyFileIsRejected() {
            byte[] file = ExcelTestFile.create().build();

            assertThatThrownBy(() -> parser.parse(file))
                    .isInstanceOf(ExcelFormatException.class)
                    .hasMessageContaining("no data rows");
        }

        @Test
        void emptySheetIsRejected() {
            byte[] file = ExcelTestFile.create().headers().build();

            assertThatThrownBy(() -> parser.parse(file))
                    .isInstanceOf(ExcelFormatException.class)
                    .hasMessageContaining("is empty");
        }

        @Test
        void tooManyRowsIsRejected() {
            ExcelTestFile builder = ExcelTestFile.create();
            for (int i = 0; i < 4; i++) {
                builder.validRow("S" + i, DATE);
            }

            assertThatThrownBy(() -> parserWithMaxRows(3).parse(builder.build()))
                    .isInstanceOf(ExcelFormatException.class)
                    .hasMessageContaining("more than 3 data rows");
        }

        @Test
        void workbookWithoutSheetsIsRejected() throws Exception {
            byte[] file;
            try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                workbook.write(out);
                file = out.toByteArray();
            }

            assertThatThrownBy(() -> parser.parse(file)).isInstanceOf(ExcelFormatException.class);
        }

        @Test
        void corruptContentIsRejected() {
            byte[] notExcel = {0x50, 0x4B, 0x03, 0x04, 1, 2, 3, 4, 5};

            assertThatThrownBy(() -> parser.parse(notExcel))
                    .isInstanceOfSatisfying(InvalidFileException.class,
                            e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.CORRUPT_FILE));
        }
    }
}
