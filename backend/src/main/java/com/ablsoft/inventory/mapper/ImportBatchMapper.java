package com.ablsoft.inventory.mapper;

import com.ablsoft.inventory.dto.ImportBatchResponse;
import com.ablsoft.inventory.entity.ImportBatch;
import org.springframework.stereotype.Component;

@Component
public class ImportBatchMapper {

    public ImportBatchResponse toResponse(ImportBatch batch) {
        return new ImportBatchResponse(batch.getId(), batch.getFileName(), batch.getChecksum(), batch.getFileSize(),
                batch.getRowCount(), batch.getImportedAt());
    }
}
