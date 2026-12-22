package com.ablsoft.inventory.service;

import com.ablsoft.inventory.dto.ChecksumLookupResponse;
import com.ablsoft.inventory.dto.ImportBatchResponse;
import com.ablsoft.inventory.dto.ImportResultResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface ImportService {

    /**
     * Validates and imports an Excel file atomically: either every row is stored or none.
     *
     * @throws com.ablsoft.inventory.exception.InvalidFileException      file missing/empty/too large/wrong type
     * @throws com.ablsoft.inventory.exception.DuplicateFileException    file already processed (checksum)
     * @throws com.ablsoft.inventory.exception.ExcelFormatException      wrong sheet structure / headers
     * @throws com.ablsoft.inventory.exception.ExcelValidationException  invalid cell values or formulas
     * @throws com.ablsoft.inventory.exception.DuplicateRecordException  duplicates in file or vs. database
     */
    ImportResultResponse importFile(MultipartFile file);

    ChecksumLookupResponse lookupChecksum(String checksum);

    List<ImportBatchResponse> recentImports();
}
