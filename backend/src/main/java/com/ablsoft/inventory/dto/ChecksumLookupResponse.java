package com.ablsoft.inventory.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/** Answer to "has a file with this checksum already been processed?". */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ChecksumLookupResponse(boolean processed, ImportBatchResponse importBatch) {

    public static ChecksumLookupResponse notProcessed() {
        return new ChecksumLookupResponse(false, null);
    }

    public static ChecksumLookupResponse processed(ImportBatchResponse batch) {
        return new ChecksumLookupResponse(true, batch);
    }
}
