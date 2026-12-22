package com.ablsoft.inventory.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

import java.util.Set;

/**
 * Tunables for Excel import. Bound from {@code app.import.*} so limits can be changed per
 * environment without code changes.
 */
@Validated
@ConfigurationProperties(prefix = "app.import")
public record ImportProperties(
        DataSize maxFileSize,
        @Min(1) int maxRows,
        @NotEmpty Set<String> allowedExtensions) {

    public ImportProperties {
        maxFileSize = maxFileSize == null ? DataSize.ofMegabytes(5) : maxFileSize;
        maxRows = maxRows <= 0 ? 10_000 : maxRows;
        allowedExtensions = allowedExtensions == null || allowedExtensions.isEmpty()
                ? Set.of("xlsx", "xls") : Set.copyOf(allowedExtensions);
    }
}
