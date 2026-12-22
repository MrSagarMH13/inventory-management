package com.ablsoft.inventory.validation;

import com.ablsoft.inventory.excel.ExcelColumn;
import com.ablsoft.inventory.excel.ProductRow;
import com.ablsoft.inventory.exception.ErrorDetail;
import com.ablsoft.inventory.service.StockAgeCalculator;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Business validation of a converted row. Declarative rules live on {@link ProductRow};
 * rules that depend on "today" are checked here with the injectable clock.
 */
@Component
public class ProductRowValidator {

    public static final LocalDate MIN_PURCHASE_DATE = LocalDate.of(1900, 1, 1);

    private final Validator validator;
    private final StockAgeCalculator stockAgeCalculator;

    public ProductRowValidator(Validator validator, StockAgeCalculator stockAgeCalculator) {
        this.validator = validator;
        this.stockAgeCalculator = stockAgeCalculator;
    }

    /**
     * @param fieldsAlreadyInError fields that failed conversion; their "required" violations
     *                             are suppressed so the user sees the conversion error only
     */
    public List<ErrorDetail> validate(ProductRow row, Set<String> fieldsAlreadyInError) {
        List<ErrorDetail> errors = new ArrayList<>();
        validator.validate(row).stream()
                .filter(v -> !fieldsAlreadyInError.contains(v.getPropertyPath().toString()))
                .sorted(Comparator.comparing((ConstraintViolation<ProductRow> v) -> columnOrder(v.getPropertyPath().toString()))
                        .thenComparing(ConstraintViolation::getMessage))
                .forEach(v -> errors.add(detail(row.rowNumber(), v.getPropertyPath().toString(),
                        Objects.toString(v.getInvalidValue(), null), codeOf(v), v.getMessage())));

        LocalDate purchaseDate = row.purchaseDate();
        if (purchaseDate != null) {
            LocalDate today = stockAgeCalculator.today();
            if (purchaseDate.isAfter(today)) {
                errors.add(detail(row.rowNumber(), ExcelColumn.PURCHASE_DATE.field(), purchaseDate.toString(),
                        "FUTURE_DATE", "Purchase Date cannot be in the future (today is %s).".formatted(today)));
            } else if (purchaseDate.isBefore(MIN_PURCHASE_DATE)) {
                errors.add(detail(row.rowNumber(), ExcelColumn.PURCHASE_DATE.field(), purchaseDate.toString(),
                        "DATE_TOO_OLD", "Purchase Date must be on or after %s.".formatted(MIN_PURCHASE_DATE)));
            }
        }
        return errors;
    }

    public static ErrorDetail detail(int row, String field, String rejectedValue, String code, String message) {
        String column = ExcelColumn.fromField(field).map(ExcelColumn::header).orElse(null);
        return new ErrorDetail(row, column, field, rejectedValue, code, message);
    }

    private static int columnOrder(String field) {
        return ExcelColumn.fromField(field).map(Enum::ordinal).orElse(Integer.MAX_VALUE);
    }

    private static String codeOf(ConstraintViolation<?> violation) {
        String annotation = violation.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName();
        return switch (annotation) {
            case "NotBlank", "NotNull" -> "REQUIRED";
            case "Size" -> "TOO_LONG";
            case "Pattern" -> "INVALID_FORMAT";
            default -> "OUT_OF_RANGE";
        };
    }
}
