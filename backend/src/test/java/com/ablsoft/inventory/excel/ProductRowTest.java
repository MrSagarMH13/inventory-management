package com.ablsoft.inventory.excel;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class ProductRowTest {

    private static final LocalDate DATE = LocalDate.of(2026, 1, 1);

    private static ProductRow row(int number, String name, String price, int quantity) {
        return new ProductRow(number, "SKU-1", name, "Cat", DATE, new BigDecimal(price), quantity);
    }

    @Test
    void sameContentIgnoresRowNumberAndPriceScale() {
        assertThat(row(2, "A", "10.5", 1).sameContentAs(row(9, "A", "10.50", 1))).isTrue();
    }

    @Test
    void differentValuesAreNotSameContent() {
        assertThat(row(2, "A", "10.5", 1).sameContentAs(row(3, "B", "10.5", 1))).isFalse();
        assertThat(row(2, "A", "10.5", 1).sameContentAs(row(3, "A", "11", 1))).isFalse();
        assertThat(row(2, "A", "10.5", 1).sameContentAs(row(3, "A", "10.5", 2))).isFalse();
    }

    @Test
    void keyIsSkuAndPurchaseDate() {
        assertThat(row(2, "A", "1", 1).key()).isEqualTo(new ProductRow.ProductKey("SKU-1", DATE));
    }
}
