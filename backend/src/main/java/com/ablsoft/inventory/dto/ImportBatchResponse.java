package com.ablsoft.inventory.dto;

import java.time.Instant;

public record ImportBatchResponse(
        Long id,
        String fileName,
        String checksum,
        long fileSize,
        int rowCount,
        Instant importedAt) {
}
