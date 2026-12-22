package com.ablsoft.inventory.service.impl;

import com.ablsoft.inventory.excel.CellConverters;
import com.ablsoft.inventory.excel.ExcelColumn;
import com.ablsoft.inventory.service.ExcelTemplateService;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;

/** Generates the import template from {@link ExcelColumn}, so it can never drift from the parser. */
@Service
public class PoiExcelTemplateService implements ExcelTemplateService {

    static final String DATA_SHEET = "Products";
    static final String HELP_SHEET = "Instructions";

    @Override
    public byte[] createTemplate() {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle headerStyle = workbook.createCellStyle();
            Font bold = workbook.createFont();
            bold.setBold(true);
            headerStyle.setFont(bold);

            Sheet data = workbook.createSheet(DATA_SHEET);
            Row header = data.createRow(0);
            for (ExcelColumn column : ExcelColumn.values()) {
                var cell = header.createCell(column.ordinal());
                cell.setCellValue(column.header());
                cell.setCellStyle(headerStyle);
                data.setColumnWidth(column.ordinal(), 22 * 256);
            }
            data.createFreezePane(0, 1);

            Sheet help = workbook.createSheet(HELP_SHEET);
            List<String> lines = List.of(
                    "Fill the '" + DATA_SHEET + "' sheet (only the first sheet is imported). Columns may be in any order;"
                            + " header case/spacing is ignored, common names are accepted (e.g. SKU, Price, Qty) and extra columns are ignored.",
                    "Product SKU: required, letters/digits/.-_ only, max 50 chars (stored upper-case).",
                    "Product Name: required, max 255 chars. Category: required, max 100 chars.",
                    "Purchase Date: date cell or text in one of " + String.join(", ", CellConverters.DATE_PATTERNS)
                            .replace("uuuu", "yyyy") + "; not in the future.",
                    "Unit Price: number > 0 (currency symbols and thousands separators allowed), rounded to 2 decimals.",
                    "Quantity: whole number >= 0.",
                    "Product SKU + Purchase Date must be unique. Formulas are evaluated; formula errors are rejected.",
                    "Example: " + String.join(" | ", java.util.Arrays.stream(ExcelColumn.values())
                            .map(c -> c.header() + "=" + c.example()).toList()));
            for (int i = 0; i < lines.size(); i++) {
                help.createRow(i).createCell(0).setCellValue(lines.get(i));
            }
            help.setColumnWidth(0, 120 * 256);

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not generate the Excel template", e);
        }
    }
}
