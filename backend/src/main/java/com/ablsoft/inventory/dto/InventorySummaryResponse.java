package com.ablsoft.inventory.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * @param totalProducts       number of product records (SKU + purchase date)
 * @param totalQuantity       sum of all quantities in stock
 * @param totalInventoryValue sum of unit price x quantity
 * @param averageStockAgeDays average days between purchase date and {@code asOf}
 * @param asOf                the "today" used for stock age
 */
public record InventorySummaryResponse(
        long totalProducts,
        long totalQuantity,
        BigDecimal totalInventoryValue,
        BigDecimal averageStockAgeDays,
        LocalDate asOf) {
}
