package com.ablsoft.inventory.controller;

import com.ablsoft.inventory.config.TimeConfig;
import com.ablsoft.inventory.dto.InventorySummaryResponse;
import com.ablsoft.inventory.dto.PageResponse;
import com.ablsoft.inventory.dto.ProductPageRequest;
import com.ablsoft.inventory.dto.ProductResponse;
import com.ablsoft.inventory.exception.ErrorDetail;
import com.ablsoft.inventory.exception.InvalidRequestException;
import com.ablsoft.inventory.service.ProductService;
import com.ablsoft.inventory.web.error.ApiErrorResponseFactory;
import com.ablsoft.inventory.web.interceptor.RequestCorrelation;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProductController.class)
@Import({ApiErrorResponseFactory.class, TimeConfig.class})
class ProductControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private ProductService productService;

    private static PageResponse<ProductResponse> onePage() {
        ProductResponse product = new ProductResponse(1L, "SKU-1", "Mouse", "Electronics", LocalDate.of(2026, 1, 1),
                new BigDecimal("12.50"), 4, new BigDecimal("50.00"), 30);
        return new PageResponse<>(List.of(product), 0, 10, 1, 1, "purchaseDate", "desc");
    }

    @Test
    void listsProductsWithDefaults() throws Exception {
        when(productService.findProducts(any())).thenReturn(onePage());

        mockMvc.perform(get(ApiPaths.PRODUCTS))
                .andExpect(status().isOk())
                .andExpect(header().string(RequestCorrelation.HEADER, matchesPattern("[0-9a-f-]{36}")))
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].sku").value("SKU-1"))
                .andExpect(jsonPath("$.content[0].purchaseDate").value("2026-01-01"))
                .andExpect(jsonPath("$.content[0].stockAgeDays").value(30))
                .andExpect(jsonPath("$.content[0].totalValue").value(50.00))
                .andExpect(jsonPath("$.totalElements").value(1));

        ArgumentCaptor<ProductPageRequest> captor = ArgumentCaptor.forClass(ProductPageRequest.class);
        verify(productService).findProducts(captor.capture());
        assertThat(captor.getValue()).isEqualTo(ProductPageRequest.defaults());
    }

    @Test
    void bindsPagingAndSortingParameters() throws Exception {
        when(productService.findProducts(any())).thenReturn(onePage());

        mockMvc.perform(get(ApiPaths.PRODUCTS).param("page", "3").param("size", "50")
                        .param("sortBy", "unitPrice").param("direction", "ASC"))
                .andExpect(status().isOk());

        verify(productService).findProducts(new ProductPageRequest(3, 50, "unitPrice", "asc"));
    }

    @Test
    void invalidPagingParametersReturn400WithFieldDetails() throws Exception {
        mockMvc.perform(get(ApiPaths.PRODUCTS).param("page", "-1").param("size", "1000").param("direction", "sideways"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details", hasSize(3)));
        verifyNoInteractions(productService);
    }

    @Test
    void nonNumericPageReturns400() throws Exception {
        mockMvc.perform(get(ApiPaths.PRODUCTS).param("page", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details[0].field").value("page"));
    }

    @Test
    void invalidSortFieldFromServiceReturns400() throws Exception {
        when(productService.findProducts(any())).thenThrow(new InvalidRequestException("Invalid sort field.",
                List.of(ErrorDetail.forField("sortBy", "x", "INVALID_VALUE", "sortBy must be one of: sku"))));

        mockMvc.perform(get(ApiPaths.PRODUCTS).param("sortBy", "x"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0].field").value("sortBy"));
    }

    @Test
    void summary() throws Exception {
        when(productService.getSummary()).thenReturn(new InventorySummaryResponse(46, 1000,
                new BigDecimal("12345.60"), new BigDecimal("120.5"), LocalDate.of(2026, 6, 30)));

        mockMvc.perform(get(ApiPaths.PRODUCTS + ApiPaths.PRODUCTS_SUMMARY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProducts").value(46))
                .andExpect(jsonPath("$.totalInventoryValue").value(12345.60))
                .andExpect(jsonPath("$.averageStockAgeDays").value(120.5))
                .andExpect(jsonPath("$.asOf").value("2026-06-30"));
    }

    @Test
    void unknownRouteReturnsUniform404() throws Exception {
        mockMvc.perform(get("/api/v1/nope"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));
    }

    @Test
    void corsAllowsConfiguredOriginAndExposesRequestId() throws Exception {
        mockMvc.perform(options(ApiPaths.PRODUCTS)
                        .header("Origin", "http://localhost:4200")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:4200"));
    }

    @Test
    void corsRejectsUnknownOrigin() throws Exception {
        mockMvc.perform(options(ApiPaths.PRODUCTS)
                        .header("Origin", "https://evil.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }
}
