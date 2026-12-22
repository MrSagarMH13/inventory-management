package com.ablsoft.inventory.exception;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * A single, field/row level problem. Used for request-parameter validation as well as for
 * Excel cell validation, so the client renders every kind of error with one component.
 *
 * @param row           1-based Excel row number (null when not row related)
 * @param column        Excel column header, e.g. "Unit Price" (null when not column related)
 * @param field         API/DTO field name, e.g. "unitPrice"
 * @param rejectedValue the offending value rendered as text
 * @param code          machine readable reason, e.g. REQUIRED, INVALID_DATE, FORMULA_ERROR
 * @param message       human readable explanation
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorDetail(
        Integer row,
        String column,
        String field,
        String rejectedValue,
        String code,
        String message) {

    public static ErrorDetail forField(String field, String rejectedValue, String code, String message) {
        return new ErrorDetail(null, null, field, rejectedValue, code, message);
    }

    public static ErrorDetail forRow(int row, String code, String message) {
        return new ErrorDetail(row, null, null, null, code, message);
    }
}
