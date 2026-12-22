package com.ablsoft.inventory.mapper;

import com.ablsoft.inventory.dto.ProductResponse;
import com.ablsoft.inventory.entity.ImportBatch;
import com.ablsoft.inventory.entity.Product;
import com.ablsoft.inventory.excel.ProductRow;
import com.ablsoft.inventory.service.StockAgeCalculator;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;

@Component
public class ProductMapper {

    private final StockAgeCalculator stockAgeCalculator;

    public ProductMapper(StockAgeCalculator stockAgeCalculator) {
        this.stockAgeCalculator = stockAgeCalculator;
    }

    public ProductResponse toResponse(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getSku(),
                product.getName(),
                product.getCategory(),
                product.getPurchaseDate(),
                product.getUnitPrice(),
                product.getQuantity(),
                product.getUnitPrice().multiply(BigDecimal.valueOf(product.getQuantity())),
                stockAgeCalculator.stockAgeDays(product.getPurchaseDate()));
    }

    public Product toEntity(ProductRow row, ImportBatch batch, Instant createdAt) {
        return new Product(row.sku(), row.productName(), row.category(), row.purchaseDate(), row.unitPrice(),
                row.quantity(), batch, createdAt);
    }

    public ProductRow toRow(Product product) {
        return new ProductRow(0, product.getSku(), product.getName(), product.getCategory(),
                product.getPurchaseDate(), product.getUnitPrice(), product.getQuantity());
    }
}
