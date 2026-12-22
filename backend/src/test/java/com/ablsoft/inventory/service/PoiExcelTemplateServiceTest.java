package com.ablsoft.inventory.service;

import com.ablsoft.inventory.excel.ExcelColumn;
import com.ablsoft.inventory.exception.ExcelFormatException;
import com.ablsoft.inventory.service.impl.PoiExcelParser;
import com.ablsoft.inventory.service.impl.PoiExcelTemplateService;
import com.ablsoft.inventory.config.ImportProperties;
import com.ablsoft.inventory.support.TestValidators;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PoiExcelTemplateServiceTest {

    private final byte[] template = new PoiExcelTemplateService().createTemplate();

    @Test
    void firstSheetHasExactlyTheExpectedHeaders() throws Exception {
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(template))) {
            Row header = workbook.getSheetAt(0).getRow(0);
            assertThat(header.getLastCellNum()).isEqualTo((short) ExcelColumn.values().length);
            Arrays.stream(ExcelColumn.values()).forEach(column ->
                    assertThat(header.getCell(column.ordinal()).getStringCellValue()).isEqualTo(column.header()));
            assertThat(workbook.getSheetAt(1).getSheetName()).isEqualTo("Instructions");
        }
    }

    @Test
    void templateHeaderIsAcceptedByTheParser() {
        PoiExcelParser parser = new PoiExcelParser(new ImportProperties(null, 0, null), TestValidators.productRowValidator());

        // header-only: structure passes, then "no data rows" is the only complaint
        assertThatThrownBy(() -> parser.parse(template))
                .isInstanceOf(ExcelFormatException.class)
                .hasMessageContaining("no data rows");
    }
}
