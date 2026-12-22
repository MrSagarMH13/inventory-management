package com.ablsoft.inventory.excel;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class ExcelColumnTest {

    @ParameterizedTest
    @ValueSource(strings = {"Product SKU", "product sku", "  PRODUCT   SKU ", "Product\tSKU", "ProductSKU",
            "productSku", "product_sku", "PRODUCT-SKU", "SKU", "sku", "SkU", "Item SKU"})
    void headerLookupIgnoresCaseSpacingAndPunctuationAndAcceptsAliases(String header) {
        assertThat(ExcelColumn.fromHeader(header)).contains(ExcelColumn.SKU);
    }

    @ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({
            "Name,PRODUCT_NAME", "product_name,PRODUCT_NAME", "Price,UNIT_PRICE", "unitPrice,UNIT_PRICE",
            "Qty,QUANTITY", "QTY,QUANTITY", "purchase_date,PURCHASE_DATE", "Date Purchased,PURCHASE_DATE",
            "CATEGORY,CATEGORY", "Product Category,CATEGORY"})
    void aliasesMapToTheirColumn(String header, ExcelColumn expected) {
        assertThat(ExcelColumn.fromHeader(header)).contains(expected);
    }

    @Test
    void unknownHeadersAreNotMatched() {
        assertThat(ExcelColumn.fromHeader("Notes")).isEmpty();
        assertThat(ExcelColumn.fromHeader("Product")).isEmpty();
        assertThat(ExcelColumn.fromHeader(null)).isEmpty();
    }

    @Test
    void everyAcceptedNameIsUniqueAcrossColumns() {
        long names = java.util.Arrays.stream(ExcelColumn.values()).mapToLong(c -> c.acceptedNames().size()).sum();
        long distinct = java.util.Arrays.stream(ExcelColumn.values()).flatMap(c -> c.acceptedNames().stream())
                .map(ExcelColumn::normalize).distinct().count();
        assertThat(distinct).isEqualTo(names);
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
