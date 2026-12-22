package com.ablsoft.inventory.excel;

import org.apache.poi.ss.usermodel.DateUtil;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class CellConvertersTest {

    private static final RawCellValue.Failed FORMULA_FAILURE =
            new RawCellValue.Failed(CellConverters.FORMULA_ERROR, "Formula '=1/0' evaluates to an error #DIV/0!.");

    private static <T> T success(Conversion<T> conversion) {
        assertThat(conversion).isInstanceOf(Conversion.Success.class);
        return ((Conversion.Success<T>) conversion).value();
    }

    private static String failureCode(Conversion<?> conversion) {
        assertThat(conversion).isInstanceOf(Conversion.Failure.class);
        return ((Conversion.Failure<?>) conversion).code();
    }

    @Nested
    class ToText {

        @Test
        void trimsText() {
            assertThat(success(CellConverters.toText(new RawCellValue.Text("  Mouse  ")))).isEqualTo("Mouse");
        }

        @Test
        void rendersWholeNumbersWithoutDecimals() {
            assertThat(success(CellConverters.toText(new RawCellValue.Numeric(10045, false)))).isEqualTo("10045");
            assertThat(success(CellConverters.toText(new RawCellValue.Numeric(1.5, false)))).isEqualTo("1.5");
        }

        @Test
        void blankIsRequired() {
            assertThat(failureCode(CellConverters.toText(RawCellValue.BLANK))).isEqualTo(CellConverters.REQUIRED);
            assertThat(failureCode(CellConverters.toText(new RawCellValue.Text("   ")))).isEqualTo(CellConverters.REQUIRED);
        }

        @Test
        void booleanIsRejected() {
            assertThat(failureCode(CellConverters.toText(new RawCellValue.Bool(true)))).isEqualTo(CellConverters.INVALID_TEXT);
        }

        @Test
        void formulaFailureIsPropagated() {
            assertThat(failureCode(CellConverters.toText(FORMULA_FAILURE))).isEqualTo(CellConverters.FORMULA_ERROR);
        }
    }

    @Nested
    class ToDate {

        @ParameterizedTest
        @ValueSource(strings = {"2025-01-31", "31/01/2025", "31-01-2025", "2025/01/31", "31-Jan-2025", "31 jan 2025"})
        void parsesSupportedTextFormats(String text) {
            assertThat(success(CellConverters.toDate(new RawCellValue.Text(text)))).isEqualTo(LocalDate.of(2025, 1, 31));
        }

        @ParameterizedTest
        @ValueSource(strings = {"2025-02-30", "31/31/2025", "yesterday", "2025-1-5x", "01/13/2025"})
        void rejectsInvalidDates(String text) {
            assertThat(failureCode(CellConverters.toDate(new RawCellValue.Text(text)))).isEqualTo(CellConverters.INVALID_DATE);
        }

        @Test
        void convertsDateFormattedNumericCells() {
            double serial = DateUtil.getExcelDate(LocalDate.of(2024, 2, 29));
            assertThat(success(CellConverters.toDate(new RawCellValue.Numeric(serial, true))))
                    .isEqualTo(LocalDate.of(2024, 2, 29));
        }

        @Test
        void rejectsPlainNumbers() {
            assertThat(failureCode(CellConverters.toDate(new RawCellValue.Numeric(45000, false))))
                    .isEqualTo(CellConverters.INVALID_DATE);
        }

        @Test
        void rejectsInvalidExcelSerial() {
            assertThat(failureCode(CellConverters.toDate(new RawCellValue.Numeric(-1, true))))
                    .isEqualTo(CellConverters.INVALID_DATE);
        }

        @Test
        void blankAndBooleanAndFormulaFailures() {
            assertThat(failureCode(CellConverters.toDate(RawCellValue.BLANK))).isEqualTo(CellConverters.REQUIRED);
            assertThat(failureCode(CellConverters.toDate(new RawCellValue.Bool(false)))).isEqualTo(CellConverters.INVALID_DATE);
            assertThat(failureCode(CellConverters.toDate(FORMULA_FAILURE))).isEqualTo(CellConverters.FORMULA_ERROR);
        }
    }

    @Nested
    class ToMoney {

        @ParameterizedTest
        @CsvSource(delimiter = ';', value = {
                "24.99;24.99", "$1,249.50;1249.50", "€ 10;10.00", "USD 7.5;7.50", "3.14159;3.14", "0.005;0.01"})
        void parsesTextAmounts(String text, String expected) {
            assertThat(success(CellConverters.toMoney(new RawCellValue.Text(text)))).isEqualByComparingTo(expected);
        }

        @Test
        void roundsNumericValuesToTwoDecimals() {
            BigDecimal value = success(CellConverters.toMoney(new RawCellValue.Numeric(10.0 / 3, false)));
            assertThat(value).isEqualByComparingTo("3.33");
            assertThat(value.scale()).isEqualTo(2);
        }

        @Test
        void rejectsNonNumericText() {
            assertThat(failureCode(CellConverters.toMoney(new RawCellValue.Text("ten dollars"))))
                    .isEqualTo(CellConverters.INVALID_NUMBER);
        }

        @Test
        void blankBooleanAndFormulaFailures() {
            assertThat(failureCode(CellConverters.toMoney(RawCellValue.BLANK))).isEqualTo(CellConverters.REQUIRED);
            assertThat(failureCode(CellConverters.toMoney(new RawCellValue.Text(" ")))).isEqualTo(CellConverters.REQUIRED);
            assertThat(failureCode(CellConverters.toMoney(new RawCellValue.Bool(true)))).isEqualTo(CellConverters.INVALID_NUMBER);
            assertThat(failureCode(CellConverters.toMoney(FORMULA_FAILURE))).isEqualTo(CellConverters.FORMULA_ERROR);
        }
    }

    @Nested
    class ToInteger {

        @Test
        void acceptsWholeNumbers() {
            assertThat(success(CellConverters.toInteger(new RawCellValue.Numeric(42, false)))).isEqualTo(42);
            assertThat(success(CellConverters.toInteger(new RawCellValue.Numeric(42.0, false)))).isEqualTo(42);
            assertThat(success(CellConverters.toInteger(new RawCellValue.Text("1,200")))).isEqualTo(1200);
        }

        @ParameterizedTest
        @ValueSource(strings = {"2.5", "abc", "99999999999"})
        void rejectsInvalidText(String text) {
            assertThat(failureCode(CellConverters.toInteger(new RawCellValue.Text(text))))
                    .isEqualTo(CellConverters.INVALID_INTEGER);
        }

        @Test
        void rejectsFractionsAndOverflow() {
            assertThat(failureCode(CellConverters.toInteger(new RawCellValue.Numeric(2.5, false))))
                    .isEqualTo(CellConverters.INVALID_INTEGER);
            assertThat(failureCode(CellConverters.toInteger(new RawCellValue.Numeric(1e12, false))))
                    .isEqualTo(CellConverters.INVALID_INTEGER);
        }

        @Test
        void blankBooleanAndFormulaFailures() {
            assertThat(failureCode(CellConverters.toInteger(RawCellValue.BLANK))).isEqualTo(CellConverters.REQUIRED);
            assertThat(failureCode(CellConverters.toInteger(new RawCellValue.Text("")))).isEqualTo(CellConverters.REQUIRED);
            assertThat(failureCode(CellConverters.toInteger(new RawCellValue.Bool(true)))).isEqualTo(CellConverters.INVALID_INTEGER);
            assertThat(failureCode(CellConverters.toInteger(FORMULA_FAILURE))).isEqualTo(CellConverters.FORMULA_ERROR);
        }
    }
}
