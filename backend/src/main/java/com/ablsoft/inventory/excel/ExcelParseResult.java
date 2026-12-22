package com.ablsoft.inventory.excel;

import com.ablsoft.inventory.exception.ErrorDetail;

import java.util.List;

/** Rows that converted cleanly plus every cell-level error found while reading the sheet. */
public record ExcelParseResult(List<ProductRow> rows, List<ErrorDetail> errors) {

    public ExcelParseResult {
        rows = List.copyOf(rows);
        errors = List.copyOf(errors);
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }
}
