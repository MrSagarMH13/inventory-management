package com.ablsoft.inventory.service;

import com.ablsoft.inventory.dto.ChecksumLookupResponse;
import com.ablsoft.inventory.dto.ImportResultResponse;
import com.ablsoft.inventory.entity.ImportBatch;
import com.ablsoft.inventory.entity.Product;
import com.ablsoft.inventory.excel.ExcelParseResult;
import com.ablsoft.inventory.excel.ProductRow;
import com.ablsoft.inventory.exception.DuplicateFileException;
import com.ablsoft.inventory.exception.DuplicateRecordException;
import com.ablsoft.inventory.exception.ErrorCode;
import com.ablsoft.inventory.exception.ErrorDetail;
import com.ablsoft.inventory.exception.ExcelValidationException;
import com.ablsoft.inventory.exception.InvalidFileException;
import com.ablsoft.inventory.exception.InvalidRequestException;
import com.ablsoft.inventory.mapper.ImportBatchMapper;
import com.ablsoft.inventory.mapper.ProductMapper;
import com.ablsoft.inventory.repository.ImportBatchRepository;
import com.ablsoft.inventory.repository.ProductRepository;
import com.ablsoft.inventory.service.impl.ImportServiceImpl;
import com.ablsoft.inventory.support.TestClocks;
import com.ablsoft.inventory.validation.DuplicateRecordDetector;
import com.ablsoft.inventory.validation.UploadedFileValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImportServiceImplTest {

    private static final String CHECKSUM = "a".repeat(64);
    private static final LocalDate DATE = LocalDate.of(2026, 1, 15);

    @Mock
    private UploadedFileValidator fileValidator;
    @Mock
    private ChecksumService checksumService;
    @Mock
    private ExcelParser excelParser;
    @Mock
    private ImportBatchRepository importBatchRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private TransactionTemplate transactionTemplate;

    private ImportServiceImpl service;
    private final MockMultipartFile file = new MockMultipartFile("file", "stock.xlsx", null, new byte[]{1, 2, 3});

    @BeforeEach
    void setUp() {
        service = new ImportServiceImpl(fileValidator, checksumService, excelParser, new DuplicateRecordDetector(),
                importBatchRepository, productRepository, new ProductMapper(new StockAgeCalculator(TestClocks.FIXED)),
                new ImportBatchMapper(), transactionTemplate, TestClocks.FIXED);
        lenient().when(checksumService.sha256(any())).thenReturn(CHECKSUM);
        lenient().when(transactionTemplate.execute(any())).thenAnswer(invocation ->
                invocation.<TransactionCallback<?>>getArgument(0).doInTransaction(null));
    }

    private static ProductRow row(int number, String sku) {
        return new ProductRow(number, sku, "Name", "Cat", DATE, new BigDecimal("2.50"), 4);
    }

    @Test
    void importsValidFileAndRecordsChecksum() throws Exception {
        when(importBatchRepository.findByChecksum(CHECKSUM)).thenReturn(Optional.empty());
        when(excelParser.parse(file.getBytes())).thenReturn(new ExcelParseResult(List.of(row(2, "A"), row(3, "B")), List.of()));
        when(importBatchRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ImportResultResponse result = service.importFile(file);

        assertThat(result.importedRows()).isEqualTo(2);
        assertThat(result.checksum()).isEqualTo(CHECKSUM);
        assertThat(result.fileName()).isEqualTo("stock.xlsx");
        assertThat(result.importedAt()).isEqualTo(TestClocks.FIXED.instant());

        ArgumentCaptor<ImportBatch> batch = ArgumentCaptor.forClass(ImportBatch.class);
        verify(importBatchRepository).save(batch.capture());
        assertThat(batch.getValue().getChecksum()).isEqualTo(CHECKSUM);
        assertThat(batch.getValue().getRowCount()).isEqualTo(2);
        assertThat(batch.getValue().getFileSize()).isEqualTo(3);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Product>> products = ArgumentCaptor.forClass(List.class);
        verify(productRepository).saveAll(products.capture());
        assertThat(products.getValue()).extracting(Product::getSku).containsExactly("A", "B");
        verify(productRepository).flush();
    }

    @Test
    void invalidFileStopsBeforeReadingContent() {
        doThrow(new InvalidFileException(ErrorCode.FILE_EMPTY)).when(fileValidator).validateMetadata(file);

        assertThatThrownBy(() -> service.importFile(file)).isInstanceOf(InvalidFileException.class);
        verifyNoInteractions(checksumService, excelParser, importBatchRepository, productRepository);
    }

    @Test
    void alreadyProcessedFileIsRejectedBeforeParsing() {
        ImportBatch previous = new ImportBatch("old.xlsx", CHECKSUM, 3, 10, Instant.parse("2026-01-01T10:00:00Z"));
        when(importBatchRepository.findByChecksum(CHECKSUM)).thenReturn(Optional.of(previous));

        assertThatThrownBy(() -> service.importFile(file))
                .isInstanceOf(DuplicateFileException.class)
                .hasMessageContaining("already processed")
                .hasMessageContaining("old.xlsx");
        verifyNoInteractions(excelParser);
        verify(productRepository, never()).saveAll(anyList());
    }

    @Test
    void cellErrorsAbortTheWholeImport() {
        when(importBatchRepository.findByChecksum(CHECKSUM)).thenReturn(Optional.empty());
        List<ErrorDetail> errors = List.of(new ErrorDetail(3, "Quantity", "quantity", "x", "INVALID_INTEGER", "bad"),
                new ErrorDetail(3, "Unit Price", "unitPrice", "y", "INVALID_NUMBER", "bad"));
        when(excelParser.parse(any())).thenReturn(new ExcelParseResult(List.of(row(2, "A")), errors));

        assertThatThrownBy(() -> service.importFile(file))
                .isInstanceOfSatisfying(ExcelValidationException.class, e -> {
                    assertThat(e.getDetails()).hasSize(2);
                    assertThat(e.getMessage()).contains("2 error(s) in 1 row(s)");
                });
        verify(importBatchRepository, never()).save(any());
    }

    @Test
    void duplicatesWithinFileAbortTheImport() {
        when(importBatchRepository.findByChecksum(CHECKSUM)).thenReturn(Optional.empty());
        when(excelParser.parse(any())).thenReturn(new ExcelParseResult(List.of(row(2, "A"), row(3, "A")), List.of()));

        assertThatThrownBy(() -> service.importFile(file))
                .isInstanceOfSatisfying(DuplicateRecordException.class, e -> assertThat(e.getDetails())
                        .extracting(ErrorDetail::code).containsExactly(DuplicateRecordDetector.DUPLICATE_ROW));
        verify(importBatchRepository, never()).save(any());
    }

    @Test
    void duplicatesAgainstStoredProductsAbortTheImport() {
        when(importBatchRepository.findByChecksum(CHECKSUM)).thenReturn(Optional.empty());
        when(excelParser.parse(any())).thenReturn(new ExcelParseResult(List.of(row(2, "A"), row(3, "B")), List.of()));
        ImportBatch previous = new ImportBatch("first.xlsx", "b".repeat(64), 1, 1, Instant.EPOCH);
        Product sameKeyOtherDate = new Product("A", "Name", "Cat", DATE.minusDays(1), new BigDecimal("2.50"), 4, previous, Instant.EPOCH);
        Product exact = new Product("B", "Name", "Cat", DATE, new BigDecimal("2.5"), 4, previous, Instant.EPOCH);
        when(productRepository.findBySkuIn(any())).thenReturn(List.of(sameKeyOtherDate, exact));

        assertThatThrownBy(() -> service.importFile(file))
                .isInstanceOfSatisfying(DuplicateRecordException.class, e -> assertThat(e.getDetails())
                        .singleElement().satisfies(d -> {
                            assertThat(d.row()).isEqualTo(3);
                            assertThat(d.code()).isEqualTo(DuplicateRecordDetector.RECORD_EXISTS);
                            assertThat(d.message()).contains("first.xlsx");
                        }));
    }

    @Test
    void concurrentDuplicateChecksumIsReportedAsDuplicateFile() {
        when(importBatchRepository.findByChecksum(CHECKSUM)).thenReturn(Optional.empty());
        when(excelParser.parse(any())).thenReturn(new ExcelParseResult(List.of(row(2, "A")), List.of()));
        when(importBatchRepository.save(any())).thenThrow(new DataIntegrityViolationException("x",
                new SQLException("duplicate key value violates unique constraint \"uk_import_batch_checksum\"")));

        assertThatThrownBy(() -> service.importFile(file)).isInstanceOf(DuplicateFileException.class);
    }

    @Test
    void concurrentDuplicateProductIsReportedAsDuplicateRecord() {
        when(importBatchRepository.findByChecksum(CHECKSUM)).thenReturn(Optional.empty());
        when(excelParser.parse(any())).thenReturn(new ExcelParseResult(List.of(row(2, "A")), List.of()));
        when(importBatchRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        doThrow(new DataIntegrityViolationException("x", new SQLException("uk_product_sku_purchase_date")))
                .when(productRepository).flush();

        assertThatThrownBy(() -> service.importFile(file)).isInstanceOf(DuplicateRecordException.class);
    }

    @Test
    void checksumLookupValidatesAndNormalisesInput() {
        assertThatThrownBy(() -> service.lookupChecksum("xyz")).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> service.lookupChecksum(null)).isInstanceOf(InvalidRequestException.class);

        when(importBatchRepository.findByChecksum(CHECKSUM)).thenReturn(Optional.empty());
        assertThat(service.lookupChecksum(CHECKSUM.toUpperCase())).isEqualTo(ChecksumLookupResponse.notProcessed());
    }

    @Test
    void checksumLookupReturnsPreviousImport() {
        ImportBatch previous = new ImportBatch("old.xlsx", CHECKSUM, 3, 10, Instant.EPOCH);
        when(importBatchRepository.findByChecksum(CHECKSUM)).thenReturn(Optional.of(previous));

        ChecksumLookupResponse response = service.lookupChecksum(CHECKSUM);

        assertThat(response.processed()).isTrue();
        assertThat(response.importBatch().fileName()).isEqualTo("old.xlsx");
    }

    @Test
    void recentImportsAreMapped() {
        when(importBatchRepository.findTop50ByOrderByImportedAtDesc())
                .thenReturn(List.of(new ImportBatch("a.xlsx", CHECKSUM, 3, 10, Instant.EPOCH)));

        assertThat(service.recentImports()).singleElement().satisfies(b -> {
            assertThat(b.fileName()).isEqualTo("a.xlsx");
            assertThat(b.rowCount()).isEqualTo(10);
        });
    }
}
