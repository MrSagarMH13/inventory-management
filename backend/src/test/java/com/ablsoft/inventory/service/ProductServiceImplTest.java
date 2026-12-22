package com.ablsoft.inventory.service;

import com.ablsoft.inventory.dto.InventorySummaryResponse;
import com.ablsoft.inventory.dto.PageResponse;
import com.ablsoft.inventory.dto.ProductPageRequest;
import com.ablsoft.inventory.dto.ProductResponse;
import com.ablsoft.inventory.entity.ImportBatch;
import com.ablsoft.inventory.entity.Product;
import com.ablsoft.inventory.exception.InvalidRequestException;
import com.ablsoft.inventory.mapper.ProductMapper;
import com.ablsoft.inventory.repository.ProductRepository;
import com.ablsoft.inventory.repository.PurchaseDateCount;
import com.ablsoft.inventory.service.impl.ProductServiceImpl;
import com.ablsoft.inventory.support.TestClocks;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {

    @Mock
    private ProductRepository productRepository;

    private ProductServiceImpl service;

    @BeforeEach
    void setUp() {
        StockAgeCalculator calculator = new StockAgeCalculator(TestClocks.FIXED);
        service = new ProductServiceImpl(productRepository, new ProductMapper(calculator), calculator);
    }

    private Pageable capturePageable(ProductPageRequest request) {
        when(productRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of()));
        service.findProducts(request);
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(productRepository).findAll(captor.capture());
        return captor.getValue();
    }

    @Test
    void defaultsToNewestPurchaseFirst() {
        Pageable pageable = capturePageable(ProductPageRequest.defaults());

        assertThat(pageable.getPageNumber()).isZero();
        assertThat(pageable.getPageSize()).isEqualTo(10);
        assertThat(pageable.getSort().getOrderFor("purchaseDate").getDirection()).isEqualTo(Sort.Direction.DESC);
        assertThat(pageable.getSort().getOrderFor("id")).isNotNull();
    }

    @ParameterizedTest
    @CsvSource({
            "sku,asc,sku,ASC",
            "productName,desc,name,DESC",
            "category,asc,category,ASC",
            "unitPrice,desc,unitPrice,DESC",
            "QUANTITY,asc,quantity,ASC",
            "stockAgeDays,asc,purchaseDate,DESC",
            "stockAgeDays,desc,purchaseDate,ASC"})
    void mapsApiSortFieldsToEntityProperties(String sortBy, String direction, String property, Sort.Direction expected) {
        Pageable pageable = capturePageable(new ProductPageRequest(2, 25, sortBy, direction));

        assertThat(pageable.getPageNumber()).isEqualTo(2);
        assertThat(pageable.getPageSize()).isEqualTo(25);
        assertThat(pageable.getSort().iterator().next().getProperty()).isEqualTo(property);
        assertThat(pageable.getSort().iterator().next().getDirection()).isEqualTo(expected);
    }

    @Test
    void rejectsUnknownSortField() {
        assertThatThrownBy(() -> service.findProducts(new ProductPageRequest(0, 10, "password", "asc")))
                .isInstanceOfSatisfying(InvalidRequestException.class, e ->
                        assertThat(e.getDetails().getFirst().message()).contains("stockAgeDays"));
    }

    @Test
    void mapsProductsWithTotalValueAndStockAge() {
        ImportBatch batch = new ImportBatch("f.xlsx", "c".repeat(64), 1, 1, Instant.EPOCH);
        Product product = new Product("SKU-1", "Mouse", "Electronics", TestClocks.TODAY.minusDays(30),
                new BigDecimal("12.50"), 4, batch, Instant.EPOCH);
        when(productRepository.findAll(any(Pageable.class))).thenReturn(new PageImpl<>(List.of(product)));

        PageResponse<ProductResponse> page = service.findProducts(new ProductPageRequest(0, 10, "sku", "ASC"));

        assertThat(page.sortBy()).isEqualTo("sku");
        assertThat(page.direction()).isEqualTo("asc");
        assertThat(page.content()).singleElement().satisfies(p -> {
            assertThat(p.productName()).isEqualTo("Mouse");
            assertThat(p.totalValue()).isEqualByComparingTo("50.00");
            assertThat(p.stockAgeDays()).isEqualTo(30);
        });
    }

    @Test
    void summaryComputesWeightedAverageStockAge() {
        when(productRepository.count()).thenReturn(3L);
        when(productRepository.sumQuantity()).thenReturn(30L);
        when(productRepository.sumInventoryValue()).thenReturn(new BigDecimal("123.456"));
        when(productRepository.countByPurchaseDate()).thenReturn(List.of(
                new PurchaseDateCount(TestClocks.TODAY.minusDays(10), 2),
                new PurchaseDateCount(TestClocks.TODAY.minusDays(25), 1)));

        InventorySummaryResponse summary = service.getSummary();

        assertThat(summary.totalProducts()).isEqualTo(3);
        assertThat(summary.totalQuantity()).isEqualTo(30);
        assertThat(summary.totalInventoryValue()).isEqualByComparingTo("123.46");
        assertThat(summary.averageStockAgeDays()).isEqualByComparingTo("15.0");
        assertThat(summary.asOf()).isEqualTo(TestClocks.TODAY);
    }

    @Test
    void summaryOfEmptyInventoryIsZero() {
        when(productRepository.count()).thenReturn(0L);
        when(productRepository.sumQuantity()).thenReturn(0L);
        when(productRepository.sumInventoryValue()).thenReturn(BigDecimal.ZERO);
        when(productRepository.countByPurchaseDate()).thenReturn(List.of());

        InventorySummaryResponse summary = service.getSummary();

        assertThat(summary.totalInventoryValue()).isEqualByComparingTo("0");
        assertThat(summary.averageStockAgeDays()).isEqualByComparingTo("0");
    }
}
