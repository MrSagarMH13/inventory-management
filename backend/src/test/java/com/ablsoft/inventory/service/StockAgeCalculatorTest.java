package com.ablsoft.inventory.service;

import com.ablsoft.inventory.support.TestClocks;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StockAgeCalculatorTest {

    private final StockAgeCalculator calculator = new StockAgeCalculator(TestClocks.FIXED);

    @Test
    void ageIsDaysBetweenPurchaseDateAndToday() {
        assertThat(calculator.today()).isEqualTo(TestClocks.TODAY);
        assertThat(calculator.stockAgeDays(TestClocks.TODAY)).isZero();
        assertThat(calculator.stockAgeDays(TestClocks.TODAY.minusDays(45))).isEqualTo(45);
        assertThat(calculator.stockAgeDays(TestClocks.TODAY.minusYears(1))).isEqualTo(365);
    }
}
