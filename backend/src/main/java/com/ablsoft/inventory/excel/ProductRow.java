package com.ablsoft.inventory.excel;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * One data row of the import file after type conversion. Business constraints are declared
 * once with Bean Validation annotations; field names match {@link ExcelColumn#field()}.
 *
 * @param rowNumber 1-based Excel row number, used in error messages
 */
public record ProductRow(
        int rowNumber,

        @NotBlank(message = "Product SKU is required.")
        @Size(max = 50, message = "Product SKU must be at most 50 characters.")
        @Pattern(regexp = "^[A-Z0-9][A-Z0-9._-]*$",
                message = "Product SKU may only contain letters, digits, '.', '_' and '-'.")
        String sku,

        @NotBlank(message = "Product Name is required.")
        @Size(max = 255, message = "Product Name must be at most 255 characters.")
        String productName,

        @NotBlank(message = "Category is required.")
        @Size(max = 100, message = "Category must be at most 100 characters.")
        String category,

        @NotNull(message = "Purchase Date is required.")
        LocalDate purchaseDate,

        @NotNull(message = "Unit Price is required.")
        @DecimalMin(value = "0.01", message = "Unit Price must be greater than 0.")
        @DecimalMax(value = "999999999999.99", message = "Unit Price is too large.")
        BigDecimal unitPrice,

        @NotNull(message = "Quantity is required.")
        @PositiveOrZero(message = "Quantity cannot be negative.")
        @Max(value = 10_000_000, message = "Quantity must be at most 10,000,000.")
        Integer quantity) {

    /** The natural key required by the specification. */
    public ProductKey key() {
        return new ProductKey(sku, purchaseDate);
    }

    /** True when every business column (not the row number) is equal. */
    public boolean sameContentAs(ProductRow other) {
        return Objects.equals(sku, other.sku)
                && Objects.equals(productName, other.productName)
                && Objects.equals(category, other.category)
                && Objects.equals(purchaseDate, other.purchaseDate)
                && unitPrice != null && other.unitPrice != null && unitPrice.compareTo(other.unitPrice) == 0
                && Objects.equals(quantity, other.quantity);
    }

    public record ProductKey(String sku, LocalDate purchaseDate) {
    }
}
