package com.ablsoft.inventory.validation;

import com.ablsoft.inventory.excel.ProductRow;
import com.ablsoft.inventory.exception.ErrorDetail;
import com.ablsoft.inventory.support.TestClocks;
import com.ablsoft.inventory.support.TestValidators;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ProductRowValidatorTest {

    private final ProductRowValidator validator = TestValidators.productRowValidator();

    private static ProductRow row(String sku, String name, String category, LocalDate date, String price, Integer qty) {
        return new ProductRow(7, sku, name, category, date, price == null ? null : new BigDecimal(price), qty);
    }

    private List<String> codes(ProductRow row) {
        return validator.validate(row, Set.of()).stream().map(ErrorDetail::code).toList();
    }

    @Test
    void validRowHasNoErrors() {
        assertThat(codes(row("SKU-1", "Name", "Cat", TestClocks.TODAY, "0.01", 0))).isEmpty();
    }

    @Test
    void reportsRowNumberColumnAndField() {
        ErrorDetail error = validator.validate(row("SKU-1", "Name", "Cat", TestClocks.TODAY, "0", 1), Set.of()).getFirst();

        assertThat(error.row()).isEqualTo(7);
        assertThat(error.column()).isEqualTo("Unit Price");
        assertThat(error.field()).isEqualTo("unitPrice");
        assertThat(error.rejectedValue()).isEqualTo("0");
    }

    @Test
    void requiredFields() {
        assertThat(codes(row(null, " ", "", null, null, null)))
                .containsExactly("REQUIRED", "REQUIRED", "REQUIRED", "REQUIRED", "REQUIRED", "REQUIRED");
    }

    @Test
    void suppressesFieldsThatAlreadyFailedConversion() {
        List<ErrorDetail> errors = validator.validate(row("SKU-1", "Name", "Cat", null, "1", 1), Set.of("purchaseDate"));

        assertThat(errors).isEmpty();
    }

    @Test
    void lengthAndFormatRules() {
        assertThat(codes(row("X".repeat(51), "N".repeat(256), "C".repeat(101), TestClocks.TODAY, "1", 1)))
                .containsExactly("TOO_LONG", "TOO_LONG", "TOO_LONG");
        assertThat(codes(row("SKU 1", "N", "C", TestClocks.TODAY, "1", 1))).containsExactly("INVALID_FORMAT");
    }

    @Test
    void numericRanges() {
        assertThat(codes(row("A", "N", "C", TestClocks.TODAY, "-1", -1))).containsExactly("OUT_OF_RANGE", "OUT_OF_RANGE");
        assertThat(codes(row("A", "N", "C", TestClocks.TODAY, "1000000000000", 10_000_001)))
                .containsExactly("OUT_OF_RANGE", "OUT_OF_RANGE");
    }

    @Test
    void purchaseDateCannotBeInTheFutureOrTooOld() {
        assertThat(codes(row("A", "N", "C", TestClocks.TODAY.plusDays(1), "1", 1))).containsExactly("FUTURE_DATE");
        assertThat(codes(row("A", "N", "C", LocalDate.of(1899, 12, 31), "1", 1))).containsExactly("DATE_TOO_OLD");
        assertThat(codes(row("A", "N", "C", ProductRowValidator.MIN_PURCHASE_DATE, "1", 1))).isEmpty();
    }
}
