package com.ablsoft.inventory.repository;

import com.ablsoft.inventory.entity.ImportBatch;
import com.ablsoft.inventory.entity.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Runs against the Flyway schema (H2 in PostgreSQL mode) to verify constraints and queries. */
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ProductRepositoryTest {

    private static final LocalDate D1 = LocalDate.of(2026, 1, 1);
    private static final LocalDate D2 = LocalDate.of(2026, 2, 1);

    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private ImportBatchRepository importBatchRepository;

    private ImportBatch batch;

    @BeforeEach
    void setUp() {
        batch = importBatchRepository.save(new ImportBatch("a.xlsx", "a".repeat(64), 10, 3, Instant.EPOCH));
    }

    private Product product(String sku, LocalDate date, String price, int quantity) {
        return new Product(sku, "Name", "Cat", date, new BigDecimal(price), quantity, batch, Instant.EPOCH);
    }

    @Test
    void aggregates() {
        productRepository.saveAllAndFlush(List.of(product("A", D1, "2.50", 4), product("A", D2, "1.25", 2),
                product("B", D1, "10.00", 1)));

        assertThat(productRepository.sumInventoryValue()).isEqualByComparingTo("22.50");
        assertThat(productRepository.sumQuantity()).isEqualTo(7);
        assertThat(productRepository.countByPurchaseDate())
                .containsExactlyInAnyOrder(new PurchaseDateCount(D1, 2), new PurchaseDateCount(D2, 1));
    }

    @Test
    void aggregatesOfEmptyTableAreZero() {
        assertThat(productRepository.sumInventoryValue()).isEqualByComparingTo("0");
        assertThat(productRepository.sumQuantity()).isZero();
        assertThat(productRepository.countByPurchaseDate()).isEmpty();
    }

    @Test
    void findsBySkuWithImportBatch() {
        productRepository.saveAllAndFlush(List.of(product("A", D1, "1", 1), product("B", D1, "1", 1)));

        assertThat(productRepository.findBySkuIn(List.of("A", "Z")))
                .singleElement()
                .satisfies(p -> assertThat(p.getImportBatch().getFileName()).isEqualTo("a.xlsx"));
        assertThat(productRepository.existsBySkuAndPurchaseDate("B", D1)).isTrue();
        assertThat(productRepository.existsBySkuAndPurchaseDate("B", D2)).isFalse();
    }

    @Test
    void skuAndPurchaseDateMustBeUnique() {
        productRepository.saveAndFlush(product("A", D1, "1", 1));

        assertThatThrownBy(() -> productRepository.saveAndFlush(product("A", D1, "2", 2)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void checksumMustBeUnique() {
        assertThatThrownBy(() -> importBatchRepository.saveAndFlush(
                new ImportBatch("b.xlsx", "a".repeat(64), 1, 1, Instant.EPOCH)))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(importBatchRepository.findByChecksum("a".repeat(64))).isPresent();
    }

    @Test
    void databaseRejectsNonPositivePrice() {
        assertThatThrownBy(() -> productRepository.saveAndFlush(product("A", D1, "0", 1)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
