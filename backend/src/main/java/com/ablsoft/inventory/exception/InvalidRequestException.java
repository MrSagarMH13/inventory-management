package com.ablsoft.inventory.exception;

import java.util.List;

/** Generic 400 for request parameters that pass binding but are semantically wrong. */
public class InvalidRequestException extends ApplicationException {

    public InvalidRequestException(String message, List<ErrorDetail> details) {
        super(ErrorCode.VALIDATION_FAILED, message, details);
    }
}
