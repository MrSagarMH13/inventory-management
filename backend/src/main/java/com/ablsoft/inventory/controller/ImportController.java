package com.ablsoft.inventory.controller;

import com.ablsoft.inventory.dto.ChecksumLookupResponse;
import com.ablsoft.inventory.dto.ImportBatchResponse;
import com.ablsoft.inventory.dto.ImportResultResponse;
import com.ablsoft.inventory.service.ExcelTemplateService;
import com.ablsoft.inventory.service.ImportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping(ApiPaths.IMPORTS)
@Tag(name = "Imports", description = "Upload product inventory Excel files")
public class ImportController {

    static final MediaType XLSX = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ImportService importService;
    private final ExcelTemplateService templateService;

    public ImportController(ImportService importService, ExcelTemplateService templateService) {
        this.importService = importService;
        this.templateService = templateService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Import an Excel file (all-or-nothing)")
    public ImportResultResponse importFile(@RequestPart("file") MultipartFile file) {
        return importService.importFile(file);
    }

    @GetMapping
    @Operation(summary = "Most recent successful imports")
    public List<ImportBatchResponse> recentImports() {
        return importService.recentImports();
    }

    @GetMapping(ApiPaths.IMPORTS_CHECKSUM)
    @Operation(summary = "Check whether a file with this SHA-256 checksum was already processed")
    public ChecksumLookupResponse lookupChecksum(@PathVariable String checksum) {
        return importService.lookupChecksum(checksum);
    }

    @GetMapping(ApiPaths.IMPORTS_TEMPLATE)
    @Operation(summary = "Download an empty import template")
    public ResponseEntity<byte[]> template() {
        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("product-import-template.xlsx").build().toString())
                .body(templateService.createTemplate());
    }
}
