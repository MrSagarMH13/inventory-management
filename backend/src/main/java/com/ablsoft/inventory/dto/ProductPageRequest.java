package com.ablsoft.inventory.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;

/**
 * Query parameters of GET /api/v1/products, bound from the query string and validated.
 * Defaults: page 0, size 10, newest purchase first.
 */
public record ProductPageRequest(
        @Min(value = 0, message = "page must be 0 or greater") Integer page,
        @Min(value = 1, message = "size must be between 1 and 100")
        @Max(value = 100, message = "size must be between 1 and 100") Integer size,
        String sortBy,
        @Pattern(regexp = "(?i)asc|desc", message = "direction must be 'asc' or 'desc'") String direction) {

    public static final int DEFAULT_SIZE = 10;
    public static final String DEFAULT_SORT = "purchaseDate";
    public static final String DEFAULT_DIRECTION = "desc";

    public ProductPageRequest {
        page = page == null ? 0 : page;
        size = size == null ? DEFAULT_SIZE : size;
        sortBy = sortBy == null || sortBy.isBlank() ? DEFAULT_SORT : sortBy.strip();
        direction = direction == null || direction.isBlank() ? DEFAULT_DIRECTION : direction.strip().toLowerCase();
    }

    public static ProductPageRequest defaults() {
        return new ProductPageRequest(null, null, null, null);
    }
}
