package com.ablsoft.inventory.excel;

import org.apache.poi.ss.usermodel.DateUtil;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Pure functions that turn raw cell values into typed values. Every failure path returns a
 * {@link Conversion.Failure} with a stable code instead of throwing, so one bad cell never
 * hides the errors in the rest of the file.
 */
public final class CellConverters {

    public static final String REQUIRED = "REQUIRED";
    public static final String FORMULA_ERROR = "FORMULA_ERROR";
    public static final String INVALID_DATE = "INVALID_DATE";
    public static final String INVALID_NUMBER = "INVALID_NUMBER";
    public static final String INVALID_INTEGER = "INVALID_INTEGER";
    public static final String INVALID_TEXT = "INVALID_TEXT";

    /** Accepted textual date formats (strict, so 2025-02-30 is rejected). */
    public static final List<String> DATE_PATTERNS = List.of("uuuu-MM-dd", "dd/MM/uuuu", "dd-MM-uuuu",
            "uuuu/MM/dd", "dd-MMM-uuuu", "dd MMM uuuu");

    private static final List<DateTimeFormatter> DATE_FORMATTERS = DATE_PATTERNS.stream()
            .map(p -> new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(p)
                    .toFormatter(Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT))
            .toList();

    private static final Pattern CURRENCY_NOISE = Pattern.compile("[\\s,$€£₹¥]|(?i)\\b(USD|EUR|GBP|INR)\\b");

    private CellConverters() {
    }

    public static Conversion<String> toText(RawCellValue raw) {
        return switch (raw) {
            case RawCellValue.Failed(String code, String message) -> Conversion.failure(code, message);
            case RawCellValue.Blank ignored -> Conversion.failure(REQUIRED, "Value is required.");
            case RawCellValue.Text(String value) -> value.isBlank()
                    ? Conversion.failure(REQUIRED, "Value is required.")
                    : Conversion.success(value.strip());
            case RawCellValue.Numeric(double value, boolean ignored) ->
                    Conversion.success(BigDecimal.valueOf(value).stripTrailingZeros().toPlainString());
            case RawCellValue.Bool(boolean value) ->
                    Conversion.failure(INVALID_TEXT, "Expected text but found boolean '%s'.".formatted(value));
        };
    }

    public static Conversion<LocalDate> toDate(RawCellValue raw) {
        return switch (raw) {
            case RawCellValue.Failed(String code, String message) -> Conversion.failure(code, message);
            case RawCellValue.Blank ignored -> Conversion.failure(REQUIRED, "Value is required.");
            case RawCellValue.Numeric(double value, boolean dateFormatted) -> {
                if (!dateFormatted) {
                    yield Conversion.failure(INVALID_DATE,
                            "Number '%s' is not formatted as a date. Use a date cell or text such as 2025-01-31."
                                    .formatted(BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()));
                }
                yield DateUtil.isValidExcelDate(value)
                        ? Conversion.success(DateUtil.getLocalDateTime(value).toLocalDate())
                        : Conversion.failure(INVALID_DATE, "'%s' is not a valid Excel date.".formatted(value));
            }
            case RawCellValue.Text(String value) -> value.isBlank()
                    ? Conversion.failure(REQUIRED, "Value is required.")
                    : parseDate(value.strip());
            case RawCellValue.Bool(boolean value) ->
                    Conversion.failure(INVALID_DATE, "Expected a date but found boolean '%s'.".formatted(value));
        };
    }

    public static Conversion<BigDecimal> toMoney(RawCellValue raw) {
        return switch (raw) {
            case RawCellValue.Failed(String code, String message) -> Conversion.failure(code, message);
            case RawCellValue.Blank ignored -> Conversion.failure(REQUIRED, "Value is required.");
            case RawCellValue.Numeric(double value, boolean ignored) -> money(BigDecimal.valueOf(value));
            case RawCellValue.Text(String value) -> {
                if (value.isBlank()) {
                    yield Conversion.failure(REQUIRED, "Value is required.");
                }
                String cleaned = CURRENCY_NOISE.matcher(value).replaceAll("");
                try {
                    yield money(new BigDecimal(cleaned));
                } catch (NumberFormatException e) {
                    yield Conversion.failure(INVALID_NUMBER, "'%s' is not a valid amount.".formatted(value.strip()));
                }
            }
            case RawCellValue.Bool(boolean value) ->
                    Conversion.failure(INVALID_NUMBER, "Expected an amount but found boolean '%s'.".formatted(value));
        };
    }

    public static Conversion<Integer> toInteger(RawCellValue raw) {
        return switch (raw) {
            case RawCellValue.Failed(String code, String message) -> Conversion.failure(code, message);
            case RawCellValue.Blank ignored -> Conversion.failure(REQUIRED, "Value is required.");
            case RawCellValue.Numeric(double value, boolean ignored) -> integer(BigDecimal.valueOf(value), value);
            case RawCellValue.Text(String value) -> {
                if (value.isBlank()) {
                    yield Conversion.failure(REQUIRED, "Value is required.");
                }
                try {
                    yield integer(new BigDecimal(value.strip().replace(",", "")), value.strip());
                } catch (NumberFormatException e) {
                    yield Conversion.failure(INVALID_INTEGER, "'%s' is not a whole number.".formatted(value.strip()));
                }
            }
            case RawCellValue.Bool(boolean value) ->
                    Conversion.failure(INVALID_INTEGER, "Expected a number but found boolean '%s'.".formatted(value));
        };
    }

    private static Conversion<BigDecimal> money(BigDecimal amount) {
        // Formula results such as =10/3 legitimately produce more decimals; currency is 2dp.
        return Conversion.success(amount.setScale(2, RoundingMode.HALF_UP));
    }

    private static Conversion<Integer> integer(BigDecimal number, Object original) {
        if (number.stripTrailingZeros().scale() > 0) {
            return Conversion.failure(INVALID_INTEGER, "'%s' is not a whole number.".formatted(original));
        }
        try {
            return Conversion.success(number.intValueExact());
        } catch (ArithmeticException e) {
            return Conversion.failure(INVALID_INTEGER, "'%s' is out of range.".formatted(original));
        }
    }

    private static Conversion<LocalDate> parseDate(String text) {
        for (DateTimeFormatter formatter : DATE_FORMATTERS) {
            try {
                return Conversion.success(LocalDate.parse(text, formatter));
            } catch (DateTimeParseException ignored) {
                // try next format
            }
        }
        return Conversion.failure(INVALID_DATE, "'%s' is not a valid date. Accepted formats: %s."
                .formatted(text, String.join(", ", DATE_PATTERNS).replace("uuuu", "yyyy")));
    }
}
