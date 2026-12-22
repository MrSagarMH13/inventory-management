package com.ablsoft.inventory.excel;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import java.util.stream.Collectors;

/**
 * Single source of truth for the import file layout. Parser, validator, error messages and
 * the downloadable template are all driven by this enum: adding / renaming a column here
 * updates every one of them. (The frontend mirrors it in {@code excel-schema.ts}.)
 */
public enum ExcelColumn {

    SKU("Product SKU", "sku", "SKU-1001", "SKU", "Item SKU"),
    PRODUCT_NAME("Product Name", "productName", "Wireless Mouse", "Name", "Item Name"),
    CATEGORY("Category", "category", "Electronics", "Product Category"),
    PURCHASE_DATE("Purchase Date", "purchaseDate", "2025-01-15", "Date Purchased", "Purchased On"),
    UNIT_PRICE("Unit Price", "unitPrice", "24.99", "Price", "Unit Cost", "Price Per Unit"),
    QUANTITY("Quantity", "quantity", "120", "Qty", "Units");

    /** Every accepted spelling (header + aliases), normalised, mapped to its column. */
    private static final Map<String, ExcelColumn> BY_HEADER = Arrays.stream(values())
            .flatMap(c -> c.acceptedNames().stream().map(name -> Map.entry(normalize(name), c)))
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    private static final Map<String, ExcelColumn> BY_FIELD = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(c -> c.field, Function.identity()));

    private final String header;
    private final String field;
    private final String example;
    private final List<String> aliases;

    ExcelColumn(String header, String field, String example, String... aliases) {
        this.header = header;
        this.field = field;
        this.example = example;
        this.aliases = List.of(aliases);
    }

    /** The canonical header followed by its aliases. */
    public List<String> acceptedNames() {
        return Stream.concat(Stream.of(header), aliases.stream()).toList();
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

    /**
     * Lenient header lookup: case, spaces, underscores, hyphens and dots are ignored, so
     * "Product SKU", "product_sku", "ProductSKU", "productSku" and the alias "sku" all match.
     */
    public static Optional<ExcelColumn> fromHeader(String rawHeader) {
        return rawHeader == null ? Optional.empty() : Optional.ofNullable(BY_HEADER.get(normalize(rawHeader)));
    }

    public static Optional<ExcelColumn> fromField(String field) {
        return Optional.ofNullable(BY_FIELD.get(field));
    }

    static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }
}
