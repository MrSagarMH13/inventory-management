package com.ablsoft.inventory.exception;

import org.springframework.http.HttpStatus;

/**
 * Single catalogue of every error the API can emit. The {@link #name()} is the stable,
 * machine readable code sent to clients (the frontend switches on it), the status is the
 * HTTP status used by the global exception handler and the default message is used when
 * a more specific one is not supplied.
 */
public enum ErrorCode {

    // ---- Request / generic -------------------------------------------------------------
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "The request is invalid."),
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "One or more request parameters are invalid."),
    RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "The requested resource was not found."),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "The HTTP method is not supported for this resource."),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "The content type is not supported."),
    DATA_INTEGRITY_VIOLATION(HttpStatus.CONFLICT, "The data violates a database constraint."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred. Please try again later."),

    // ---- File level ----------------------------------------------------------------------
    FILE_REQUIRED(HttpStatus.BAD_REQUEST, "An Excel file is required."),
    FILE_EMPTY(HttpStatus.BAD_REQUEST, "The uploaded file is empty."),
    FILE_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "The uploaded file exceeds the maximum allowed size."),
    INVALID_FILE_TYPE(HttpStatus.BAD_REQUEST, "Only Excel files (.xlsx, .xls) are accepted."),
    CORRUPT_FILE(HttpStatus.BAD_REQUEST, "The file could not be read as an Excel workbook."),
    DUPLICATE_FILE(HttpStatus.CONFLICT, "This file has already been processed."),

    // ---- Workbook structure / content ----------------------------------------------------
    INVALID_EXCEL_FORMAT(HttpStatus.UNPROCESSABLE_CONTENT, "The Excel file does not match the expected format."),
    EXCEL_VALIDATION_FAILED(HttpStatus.UNPROCESSABLE_CONTENT, "The Excel file contains invalid data."),
    DUPLICATE_RECORD(HttpStatus.CONFLICT, "The Excel file contains duplicate records.");

    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
