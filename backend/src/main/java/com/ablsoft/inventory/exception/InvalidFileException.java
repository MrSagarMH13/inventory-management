package com.ablsoft.inventory.exception;

/** The uploaded file itself is unacceptable (missing, empty, too large, wrong type, corrupt). */
public class InvalidFileException extends ApplicationException {

    public InvalidFileException(ErrorCode errorCode, String message) {
        super(errorCode, message);
    }

    public InvalidFileException(ErrorCode errorCode) {
        super(errorCode, null);
    }
}
