package com.ablsoft.inventory.controller;

import com.ablsoft.inventory.config.TimeConfig;
import com.ablsoft.inventory.dto.ChecksumLookupResponse;
import com.ablsoft.inventory.dto.ImportBatchResponse;
import com.ablsoft.inventory.dto.ImportResultResponse;
import com.ablsoft.inventory.exception.DuplicateFileException;
import com.ablsoft.inventory.exception.DuplicateRecordException;
import com.ablsoft.inventory.exception.ErrorCode;
import com.ablsoft.inventory.exception.ErrorDetail;
import com.ablsoft.inventory.exception.ExcelFormatException;
import com.ablsoft.inventory.exception.ExcelValidationException;
import com.ablsoft.inventory.exception.InvalidFileException;
import com.ablsoft.inventory.service.ExcelTemplateService;
import com.ablsoft.inventory.service.ImportService;
import com.ablsoft.inventory.web.error.ApiErrorResponseFactory;
import com.ablsoft.inventory.web.interceptor.RequestCorrelation;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ImportController.class)
@Import({ApiErrorResponseFactory.class, TimeConfig.class})
class ImportControllerTest {

    private static final String CHECKSUM = "f".repeat(64);

    @Autowired
    private MockMvc mockMvc;
    @MockitoBean
    private ImportService importService;
    @MockitoBean
    private ExcelTemplateService templateService;

    private final MockMultipartFile file = new MockMultipartFile("file", "stock.xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", new byte[]{1});

    @Test
    void importReturns201WithResult() throws Exception {
        when(importService.importFile(any())).thenReturn(new ImportResultResponse(1L, "stock.xlsx", CHECKSUM, 12,
                Instant.parse("2026-06-30T10:00:00Z"), "Successfully imported 12 product(s)."));

        mockMvc.perform(multipart(ApiPaths.IMPORTS).file(file).header(RequestCorrelation.HEADER, "req-123"))
                .andExpect(status().isCreated())
                .andExpect(header().string(RequestCorrelation.HEADER, "req-123"))
                .andExpect(jsonPath("$.importedRows").value(12))
                .andExpect(jsonPath("$.checksum").value(CHECKSUM))
                .andExpect(jsonPath("$.message").value("Successfully imported 12 product(s)."));
    }

    @Test
    void duplicateFileReturns409() throws Exception {
        when(importService.importFile(any())).thenThrow(new DuplicateFileException(CHECKSUM, "old.xlsx", Instant.EPOCH));

        mockMvc.perform(multipart(ApiPaths.IMPORTS).file(file).header(RequestCorrelation.HEADER, "req-9"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_FILE"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message", containsString("already processed")))
                .andExpect(jsonPath("$.path").value(ApiPaths.IMPORTS))
                .andExpect(jsonPath("$.requestId").value("req-9"))
                .andExpect(jsonPath("$.timestamp", notNullValue()))
                .andExpect(jsonPath("$.details[0].rejectedValue").value(CHECKSUM));
    }

    @Test
    void duplicateRecordsReturn409WithDetails() throws Exception {
        when(importService.importFile(any())).thenThrow(new DuplicateRecordException("Found 1 duplicate record(s).",
                List.of(new ErrorDetail(3, "Product SKU", "sku", "A / 2026-01-01", "DUPLICATE_ROW", "Row 3 is an exact duplicate of row 2."))));

        mockMvc.perform(multipart(ApiPaths.IMPORTS).file(file))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_RECORD"))
                .andExpect(jsonPath("$.totalErrors").value(1))
                .andExpect(jsonPath("$.details[0].row").value(3))
                .andExpect(jsonPath("$.details[0].code").value("DUPLICATE_ROW"));
    }

    @Test
    void validationErrorsReturn422AndAreCapped() throws Exception {
        List<ErrorDetail> errors = IntStream.rangeClosed(2, 302)
                .mapToObj(r -> new ErrorDetail(r, "Quantity", "quantity", "x", "INVALID_INTEGER", "bad")).toList();
        when(importService.importFile(any())).thenThrow(new ExcelValidationException("Found 301 error(s).", errors));

        mockMvc.perform(multipart(ApiPaths.IMPORTS).file(file))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("EXCEL_VALIDATION_FAILED"))
                .andExpect(jsonPath("$.details", hasSize(200)))
                .andExpect(jsonPath("$.totalErrors").value(301));
    }

    @Test
    void badHeadersReturn422() throws Exception {
        when(importService.importFile(any())).thenThrow(new ExcelFormatException("The header row is invalid."));

        mockMvc.perform(multipart(ApiPaths.IMPORTS).file(file))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_EXCEL_FORMAT"))
                .andExpect(jsonPath("$.details").doesNotExist());
    }

    @Test
    void invalidFileTypeReturns400() throws Exception {
        when(importService.importFile(any())).thenThrow(new InvalidFileException(ErrorCode.INVALID_FILE_TYPE));

        mockMvc.perform(multipart(ApiPaths.IMPORTS).file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_FILE_TYPE"))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_FILE_TYPE.defaultMessage()));
    }

    @Test
    void tooLargeFileReturns413() throws Exception {
        when(importService.importFile(any())).thenThrow(new InvalidFileException(ErrorCode.FILE_TOO_LARGE));

        mockMvc.perform(multipart(ApiPaths.IMPORTS).file(file))
                .andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.code").value("FILE_TOO_LARGE"));
    }

    @Test
    void missingFilePartReturns400() throws Exception {
        mockMvc.perform(multipart(ApiPaths.IMPORTS).file(new MockMultipartFile("other", "x.xlsx", null, new byte[]{1})))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FILE_REQUIRED"));
    }

    @Test
    void nonMultipartRequestReturns415() throws Exception {
        mockMvc.perform(post(ApiPaths.IMPORTS).contentType("application/json").content("{}"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void unexpectedErrorsReturn500WithoutLeakingDetails() throws Exception {
        when(importService.importFile(any())).thenThrow(new IllegalStateException("secret stack info"));

        mockMvc.perform(multipart(ApiPaths.IMPORTS).file(file))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.message").value(ErrorCode.INTERNAL_ERROR.defaultMessage()));
    }

    @Test
    void checksumLookup() throws Exception {
        when(importService.lookupChecksum(CHECKSUM)).thenReturn(ChecksumLookupResponse.processed(
                new ImportBatchResponse(4L, "a.xlsx", CHECKSUM, 10, 3, Instant.EPOCH)));

        mockMvc.perform(get(ApiPaths.IMPORTS + "/checksums/{c}", CHECKSUM))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.processed").value(true))
                .andExpect(jsonPath("$.importBatch.fileName").value("a.xlsx"));
    }

    @Test
    void checksumLookupNotProcessedOmitsBatch() throws Exception {
        when(importService.lookupChecksum(CHECKSUM)).thenReturn(ChecksumLookupResponse.notProcessed());

        mockMvc.perform(get(ApiPaths.IMPORTS + "/checksums/{c}", CHECKSUM))
                .andExpect(jsonPath("$.processed").value(false))
                .andExpect(jsonPath("$.importBatch").doesNotExist());
    }

    @Test
    void recentImports() throws Exception {
        when(importService.recentImports()).thenReturn(List.of(
                new ImportBatchResponse(1L, "a.xlsx", CHECKSUM, 10, 3, Instant.EPOCH)));

        mockMvc.perform(get(ApiPaths.IMPORTS))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].rowCount").value(3));
    }

    @Test
    void templateDownload() throws Exception {
        when(templateService.createTemplate()).thenReturn(new byte[]{9, 8, 7});

        mockMvc.perform(get(ApiPaths.IMPORTS + ApiPaths.IMPORTS_TEMPLATE))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("product-import-template.xlsx")))
                .andExpect(content().contentType(ImportController.XLSX))
                .andExpect(content().bytes(new byte[]{9, 8, 7}));
    }

    @Test
    void unsupportedMethodReturns405() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(ApiPaths.IMPORTS))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }
}
