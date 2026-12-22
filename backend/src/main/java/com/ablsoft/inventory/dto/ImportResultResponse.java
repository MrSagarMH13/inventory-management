package com.ablsoft.inventory.dto;

import java.time.Instant;

public record ImportResultResponse(
        Long importId,
        String fileName,
        String checksum,
        int importedRows,
        Instant importedAt,
        String message) {
}
