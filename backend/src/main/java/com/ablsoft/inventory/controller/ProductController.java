package com.ablsoft.inventory.controller;

import com.ablsoft.inventory.dto.InventorySummaryResponse;
import com.ablsoft.inventory.dto.PageResponse;
import com.ablsoft.inventory.dto.ProductPageRequest;
import com.ablsoft.inventory.dto.ProductResponse;
import com.ablsoft.inventory.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiPaths.PRODUCTS)
@Tag(name = "Products", description = "Query imported inventory")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    @Operation(summary = "Paginated, sortable list of products",
            description = "sortBy: sku, productName, category, purchaseDate, unitPrice, quantity, stockAgeDays")
    public PageResponse<ProductResponse> list(
            @Parameter(description = "page (0-based), size (1-100), sortBy, direction (asc|desc)")
            @ParameterObject @Valid @ModelAttribute ProductPageRequest request) {
        return productService.findProducts(request);
    }

    @GetMapping(ApiPaths.PRODUCTS_SUMMARY)
    @Operation(summary = "Totals: products, inventory value, average stock age")
    public InventorySummaryResponse summary() {
        return productService.getSummary();
    }
}
