package com.ablsoft.inventory.exception;

import java.time.Instant;
import java.util.List;

/** The exact same file (same SHA-256 checksum) has already been imported. */
public class DuplicateFileException extends ApplicationException {

    public DuplicateFileException(String checksum, String originalFileName, Instant importedAt) {
        super(ErrorCode.DUPLICATE_FILE,
                "This file was already processed on %s as '%s'. Upload a file with new data."
                        .formatted(importedAt, originalFileName),
                List.of(ErrorDetail.forField("checksum", checksum, "DUPLICATE_FILE",
                        "A file with the same SHA-256 checksum was imported previously.")));
    }
}
