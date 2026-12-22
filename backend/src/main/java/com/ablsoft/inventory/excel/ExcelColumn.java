package com.ablsoft.inventory.excel;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Single source of truth for the import file layout. Parser, validator, error messages and
 * the downloadable template are all driven by this enum: adding / renaming a column here
 * updates every one of them. (The frontend mirrors it in {@code excel-schema.ts}.)
 */
public enum ExcelColumn {

    SKU("Product SKU", "sku", "SKU-1001"),
    PRODUCT_NAME("Product Name", "productName", "Wireless Mouse"),
    CATEGORY("Category", "category", "Electronics"),
    PURCHASE_DATE("Purchase Date", "purchaseDate", "2025-01-15"),
    UNIT_PRICE("Unit Price", "unitPrice", "24.99"),
    QUANTITY("Quantity", "quantity", "120");

    private static final Map<String, ExcelColumn> BY_HEADER = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(c -> normalize(c.header), Function.identity()));
    private static final Map<String, ExcelColumn> BY_FIELD = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(c -> c.field, Function.identity()));

    private final String header;
    private final String field;
    private final String example;

    ExcelColumn(String header, String field, String example) {
        this.header = header;
        this.field = field;
        this.example = example;
    }

    public String header() {
        return header;
    }

    public String field() {
        return field;
    }

    public String example() {
        return example;
    }

    /** Case-insensitive, whitespace tolerant header lookup ("  product   sku " matches). */
    public static Optional<ExcelColumn> fromHeader(String rawHeader) {
        return rawHeader == null ? Optional.empty() : Optional.ofNullable(BY_HEADER.get(normalize(rawHeader)));
    }

    public static Optional<ExcelColumn> fromField(String field) {
        return Optional.ofNullable(BY_FIELD.get(field));
    }

    static String normalize(String value) {
        return value.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }
}
