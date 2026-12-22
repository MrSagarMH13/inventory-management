package com.ablsoft.inventory.dto;

import java.util.Arrays;
import java.util.Optional;

/**
 * Whitelist of sortable columns: maps the public API name to the entity property. Stock age
 * is derived from purchase date, so sorting by it sorts by purchase date in reverse.
 */
public enum ProductSortField {

    SKU("sku", "sku", false),
    PRODUCT_NAME("productName", "name", false),
    CATEGORY("category", "category", false),
    PURCHASE_DATE("purchaseDate", "purchaseDate", false),
    UNIT_PRICE("unitPrice", "unitPrice", false),
    QUANTITY("quantity", "quantity", false),
    STOCK_AGE_DAYS("stockAgeDays", "purchaseDate", true);

    private final String apiName;
    private final String property;
    private final boolean inverted;

    ProductSortField(String apiName, String property, boolean inverted) {
        this.apiName = apiName;
        this.property = property;
        this.inverted = inverted;
    }

    public String apiName() {
        return apiName;
    }

    public String property() {
        return property;
    }

    public boolean inverted() {
        return inverted;
    }

    public static Optional<ProductSortField> fromApiName(String name) {
        return Arrays.stream(values()).filter(f -> f.apiName.equalsIgnoreCase(name)).findFirst();
    }

    public static String allowedNames() {
        return String.join(", ", Arrays.stream(values()).map(ProductSortField::apiName).toList());
    }
}
