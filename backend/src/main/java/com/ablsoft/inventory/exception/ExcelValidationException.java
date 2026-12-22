package com.ablsoft.inventory.exception;

import java.util.List;

/** One or more cells failed type conversion, formula evaluation or business validation. */
public class ExcelValidationException extends ApplicationException {

    public ExcelValidationException(String message, List<ErrorDetail> details) {
        super(ErrorCode.EXCEL_VALIDATION_FAILED, message, details);
    }
}
