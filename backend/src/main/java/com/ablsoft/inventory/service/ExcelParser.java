package com.ablsoft.inventory.service;

import com.ablsoft.inventory.excel.ExcelParseResult;

/**
 * Reads an Excel workbook into typed product rows. Structural problems throw
 * {@code ExcelFormatException}; cell level problems are collected in the result.
 */
public interface ExcelParser {

    ExcelParseResult parse(byte[] workbookContent);
}
