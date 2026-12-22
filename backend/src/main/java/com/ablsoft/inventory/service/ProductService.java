package com.ablsoft.inventory.service;

import com.ablsoft.inventory.dto.InventorySummaryResponse;
import com.ablsoft.inventory.dto.PageResponse;
import com.ablsoft.inventory.dto.ProductPageRequest;
import com.ablsoft.inventory.dto.ProductResponse;

public interface ProductService {

    PageResponse<ProductResponse> findProducts(ProductPageRequest request);

    InventorySummaryResponse getSummary();
}
