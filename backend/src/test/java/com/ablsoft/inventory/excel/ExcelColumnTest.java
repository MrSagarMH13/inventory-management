package com.ablsoft.inventory.excel;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class ExcelColumnTest {

    @ParameterizedTest
    @ValueSource(strings = {"Product SKU", "product sku", "  PRODUCT   SKU ", "Product\tSKU"})
    void headerLookupIsCaseAndWhitespaceInsensitive(String header) {
        assertThat(ExcelColumn.fromHeader(header)).contains(ExcelColumn.SKU);
    }

    @Test
    void unknownHeadersAreNotMatched() {
        assertThat(ExcelColumn.fromHeader("SKU")).isEmpty();
        assertThat(ExcelColumn.fromHeader(null)).isEmpty();
    }

    @Test
    void fieldLookup() {
        assertThat(ExcelColumn.fromField("unitPrice")).contains(ExcelColumn.UNIT_PRICE);
        assertThat(ExcelColumn.fromField("nope")).isEmpty();
    }

    @Test
    void definesTheSixSpecifiedColumnsInOrder() {
        assertThat(ExcelColumn.values()).extracting(ExcelColumn::header).containsExactly(
                "Product SKU", "Product Name", "Category", "Purchase Date", "Unit Price", "Quantity");
    }
}
