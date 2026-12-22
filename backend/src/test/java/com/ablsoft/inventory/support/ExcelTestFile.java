package com.ablsoft.inventory.support;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Fluent builder for in-memory Excel files used across tests. Values starting with '=' are
 * written as formulas; {@link LocalDate}s as date formatted numeric cells.
 */
public final class ExcelTestFile {

    public static final List<String> HEADERS =
            List.of("Product SKU", "Product Name", "Category", "Purchase Date", "Unit Price", "Quantity");

    private List<String> headers = HEADERS;
    private final List<List<Object>> rows = new ArrayList<>();
    private boolean legacyXls;

    private ExcelTestFile() {
    }

    public static ExcelTestFile create() {
        return new ExcelTestFile();
    }

    public ExcelTestFile headers(String... values) {
        this.headers = List.of(values);
        return this;
    }

    public ExcelTestFile row(Object... values) {
        List<Object> row = new ArrayList<>();
        for (Object value : values) {
            row.add(value);
        }
        rows.add(row);
        return this;
    }

    public ExcelTestFile validRow(String sku, LocalDate purchaseDate) {
        return row(sku, "Product " + sku, "Electronics", purchaseDate, 10.5, 3);
    }

    public ExcelTestFile emptyRow() {
        rows.add(new ArrayList<>());
        return this;
    }

    public ExcelTestFile asXls() {
        this.legacyXls = true;
        return this;
    }

    public byte[] build() {
        try (Workbook workbook = legacyXls ? new HSSFWorkbook() : new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle dateStyle = workbook.createCellStyle();
            dateStyle.setDataFormat(workbook.getCreationHelper().createDataFormat().getFormat("yyyy-mm-dd"));
            Sheet sheet = workbook.createSheet("Products");
            if (!headers.isEmpty()) {
                Row header = sheet.createRow(0);
                for (int c = 0; c < headers.size(); c++) {
                    header.createCell(c).setCellValue(headers.get(c));
                }
            }
            for (int r = 0; r < rows.size(); r++) {
                Row row = sheet.createRow(r + 1);
                List<Object> values = rows.get(r);
                for (int c = 0; c < values.size(); c++) {
                    write(row.createCell(c), values.get(c), dateStyle);
                }
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void write(Cell cell, Object value, CellStyle dateStyle) {
        switch (value) {
            case null -> cell.setBlank();
            case String s when s.startsWith("=") -> cell.setCellFormula(s.substring(1));
            case String s -> cell.setCellValue(s);
            case LocalDate d -> {
                cell.setCellValue(d);
                cell.setCellStyle(dateStyle);
            }
            case Number n -> cell.setCellValue(n.doubleValue());
            case Boolean b -> cell.setCellValue(b);
            default -> throw new IllegalArgumentException("Unsupported test value " + value);
        }
    }
}
