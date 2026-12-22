package com.ablsoft.inventory.exception;

import java.util.List;

/** The workbook structure is wrong (no sheet, bad/missing/duplicate headers, too many rows...). */
public class ExcelFormatException extends ApplicationException {

    public ExcelFormatException(String message, List<ErrorDetail> details) {
        super(ErrorCode.INVALID_EXCEL_FORMAT, message, details);
    }

    public ExcelFormatException(String message) {
        this(message, List.of());
    }
}
