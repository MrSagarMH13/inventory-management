package com.ablsoft.inventory.service.impl;

import com.ablsoft.inventory.dto.InventorySummaryResponse;
import com.ablsoft.inventory.dto.PageResponse;
import com.ablsoft.inventory.dto.ProductPageRequest;
import com.ablsoft.inventory.dto.ProductResponse;
import com.ablsoft.inventory.dto.ProductSortField;
import com.ablsoft.inventory.exception.ErrorDetail;
import com.ablsoft.inventory.exception.InvalidRequestException;
import com.ablsoft.inventory.mapper.ProductMapper;
import com.ablsoft.inventory.repository.ProductRepository;
import com.ablsoft.inventory.repository.PurchaseDateCount;
import com.ablsoft.inventory.service.ProductService;
import com.ablsoft.inventory.service.StockAgeCalculator;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final ProductMapper productMapper;
    private final StockAgeCalculator stockAgeCalculator;

    public ProductServiceImpl(ProductRepository productRepository, ProductMapper productMapper,
                              StockAgeCalculator stockAgeCalculator) {
        this.productRepository = productRepository;
        this.productMapper = productMapper;
        this.stockAgeCalculator = stockAgeCalculator;
    }

    @Override
    public PageResponse<ProductResponse> findProducts(ProductPageRequest request) {
        ProductSortField field = ProductSortField.fromApiName(request.sortBy())
                .orElseThrow(() -> new InvalidRequestException("Invalid sort field.", List.of(ErrorDetail.forField(
                        "sortBy", request.sortBy(), "INVALID_VALUE",
                        "sortBy must be one of: " + ProductSortField.allowedNames()))));
        Sort.Direction requested = Sort.Direction.fromString(request.direction());
        Sort.Direction effective = field.inverted()
                ? (requested.isAscending() ? Sort.Direction.DESC : Sort.Direction.ASC)
                : requested;
        // Secondary keys make paging deterministic when the primary value repeats.
        Sort sort = Sort.by(effective, field.property()).and(Sort.by("sku", "id"));
        var page = productRepository.findAll(PageRequest.of(request.page(), request.size(), sort));
        return PageResponse.from(page, productMapper::toResponse, field.apiName(), request.direction());
    }

    @Override
    public InventorySummaryResponse getSummary() {
        long totalProducts = productRepository.count();
        BigDecimal totalValue = productRepository.sumInventoryValue().setScale(2, RoundingMode.HALF_UP);
        long totalQuantity = productRepository.sumQuantity();
        return new InventorySummaryResponse(totalProducts, totalQuantity, totalValue,
                averageStockAge(productRepository.countByPurchaseDate()), stockAgeCalculator.today());
    }

    private BigDecimal averageStockAge(List<PurchaseDateCount> counts) {
        long total = counts.stream().mapToLong(PurchaseDateCount::count).sum();
        if (total == 0) {
            return BigDecimal.ZERO.setScale(1, RoundingMode.UNNECESSARY);
        }
        BigDecimal ageSum = counts.stream()
                .map(c -> BigDecimal.valueOf(stockAgeCalculator.stockAgeDays(c.purchaseDate()))
                        .multiply(BigDecimal.valueOf(c.count())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return ageSum.divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
    }
}
