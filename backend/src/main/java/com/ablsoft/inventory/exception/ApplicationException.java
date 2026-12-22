package com.ablsoft.inventory.exception;

import java.util.List;

/**
 * Base type for every business exception. The global handler maps any subclass to the
 * uniform {@code ApiErrorResponse} using its {@link ErrorCode}; adding a new error type
 * therefore never requires touching the handler.
 */
public abstract class ApplicationException extends RuntimeException {

    private final ErrorCode errorCode;
    private final transient List<ErrorDetail> details;

    protected ApplicationException(ErrorCode errorCode, String message, List<ErrorDetail> details) {
        super(message == null ? errorCode.defaultMessage() : message);
        this.errorCode = errorCode;
        this.details = details == null ? List.of() : List.copyOf(details);
    }

    protected ApplicationException(ErrorCode errorCode, String message) {
        this(errorCode, message, List.of());
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }

    public List<ErrorDetail> getDetails() {
        return details;
    }
}
