package com.ablsoft.inventory.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ProductResponse(
        Long id,
        String sku,
        String productName,
        String category,
        LocalDate purchaseDate,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal totalValue,
        long stockAgeDays) {
}
