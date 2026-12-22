package com.ablsoft.inventory.exception;

import java.util.List;

/**
 * Duplicate rows were found, either inside the uploaded file or against data that already
 * exists in the system. Each detail explains which row duplicates which record.
 */
public class DuplicateRecordException extends ApplicationException {

    public DuplicateRecordException(String message, List<ErrorDetail> details) {
        super(ErrorCode.DUPLICATE_RECORD, message, details);
    }
}
