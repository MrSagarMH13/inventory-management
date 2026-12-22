package com.ablsoft.inventory.service.impl;

import com.ablsoft.inventory.dto.ChecksumLookupResponse;
import com.ablsoft.inventory.dto.ImportBatchResponse;
import com.ablsoft.inventory.dto.ImportResultResponse;
import com.ablsoft.inventory.entity.ImportBatch;
import com.ablsoft.inventory.entity.Product;
import com.ablsoft.inventory.excel.ExcelParseResult;
import com.ablsoft.inventory.excel.ProductRow;
import com.ablsoft.inventory.excel.ProductRow.ProductKey;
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
import com.ablsoft.inventory.service.ChecksumService;
import com.ablsoft.inventory.service.ExcelParser;
import com.ablsoft.inventory.service.ImportService;
import com.ablsoft.inventory.validation.DuplicateRecordDetector;
import com.ablsoft.inventory.validation.DuplicateRecordDetector.ExistingRecord;
import com.ablsoft.inventory.validation.UploadedFileValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Import pipeline. Every check runs before anything is written, and the write itself is a
 * single transaction, so a file is imported completely or not at all:
 * <ol>
 *     <li>file metadata (presence, size, extension) and binary signature</li>
 *     <li>SHA-256 checksum against previously processed files</li>
 *     <li>sheet structure, cell conversion, formula evaluation, business rules</li>
 *     <li>duplicates inside the file and against stored products</li>
 *     <li>persist batch + products (DB unique constraints guard against races)</li>
 * </ol>
 */
@Service
public class ImportServiceImpl implements ImportService {

    private static final Logger log = LoggerFactory.getLogger(ImportServiceImpl.class);
    private static final Pattern SHA256_HEX = Pattern.compile("^[0-9a-f]{64}$");
    private static final int LOOKUP_CHUNK = 1_000;

    private final UploadedFileValidator fileValidator;
    private final ChecksumService checksumService;
    private final ExcelParser excelParser;
    private final DuplicateRecordDetector duplicateDetector;
    private final ImportBatchRepository importBatchRepository;
    private final ProductRepository productRepository;
    private final ProductMapper productMapper;
    private final ImportBatchMapper importBatchMapper;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    public ImportServiceImpl(UploadedFileValidator fileValidator, ChecksumService checksumService,
                             ExcelParser excelParser, DuplicateRecordDetector duplicateDetector,
                             ImportBatchRepository importBatchRepository, ProductRepository productRepository,
                             ProductMapper productMapper, ImportBatchMapper importBatchMapper,
                             TransactionTemplate transactionTemplate, Clock clock) {
        this.fileValidator = fileValidator;
        this.checksumService = checksumService;
        this.excelParser = excelParser;
        this.duplicateDetector = duplicateDetector;
        this.importBatchRepository = importBatchRepository;
        this.productRepository = productRepository;
        this.productMapper = productMapper;
        this.importBatchMapper = importBatchMapper;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock;
    }

    @Override
    public ImportResultResponse importFile(MultipartFile file) {
        fileValidator.validateMetadata(file);
        String fileName = UploadedFileValidator.sanitizeFileName(file.getOriginalFilename());
        byte[] content = readContent(file);
        fileValidator.validateContent(fileName, content);

        String checksum = checksumService.sha256(content);
        importBatchRepository.findByChecksum(checksum).ifPresent(existing -> {
            throw new DuplicateFileException(checksum, existing.getFileName(), existing.getImportedAt());
        });

        ExcelParseResult parsed = excelParser.parse(content);
        if (parsed.hasErrors()) {
            long rowsInError = parsed.errors().stream().map(ErrorDetail::row).distinct().count();
            throw new ExcelValidationException("Found %d error(s) in %d row(s). Nothing was imported; fix the file and upload again."
                    .formatted(parsed.errors().size(), rowsInError), parsed.errors());
        }

        List<ProductRow> rows = parsed.rows();
        List<ErrorDetail> duplicates = new ArrayList<>(duplicateDetector.findDuplicatesWithinFile(rows));
        duplicates.addAll(duplicateDetector.findDuplicatesAgainstExisting(rows, loadExisting(rows)));
        if (!duplicates.isEmpty()) {
            throw new DuplicateRecordException("Found %d duplicate record(s). Nothing was imported."
                    .formatted(duplicates.size()), duplicates);
        }

        ImportBatch batch = persist(fileName, checksum, content.length, rows);
        log.info("Imported {} product(s) from '{}' (checksum {})", rows.size(), fileName, checksum);
        return new ImportResultResponse(batch.getId(), batch.getFileName(), checksum, rows.size(),
                batch.getImportedAt(), "Successfully imported %d product(s).".formatted(rows.size()));
    }

    @Override
    @Transactional(readOnly = true)
    public ChecksumLookupResponse lookupChecksum(String checksum) {
        String normalized = checksum == null ? "" : checksum.strip().toLowerCase(Locale.ROOT);
        if (!SHA256_HEX.matcher(normalized).matches()) {
            throw new InvalidRequestException("Invalid checksum.", List.of(ErrorDetail.forField("checksum", checksum,
                    "INVALID_FORMAT", "Checksum must be a 64 character hexadecimal SHA-256 value.")));
        }
        return importBatchRepository.findByChecksum(normalized)
                .map(importBatchMapper::toResponse)
                .map(ChecksumLookupResponse::processed)
                .orElseGet(ChecksumLookupResponse::notProcessed);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ImportBatchResponse> recentImports() {
        return importBatchRepository.findTop50ByOrderByImportedAtDesc().stream()
                .map(importBatchMapper::toResponse)
                .toList();
    }

    private static byte[] readContent(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new InvalidFileException(ErrorCode.CORRUPT_FILE, "The uploaded file could not be read.");
        }
    }

    private Map<ProductKey, ExistingRecord> loadExisting(List<ProductRow> rows) {
        Set<ProductKey> keys = rows.stream().map(ProductRow::key).collect(Collectors.toSet());
        List<String> skus = keys.stream().map(ProductKey::sku).distinct().toList();
        Map<ProductKey, ExistingRecord> existing = new HashMap<>();
        for (int i = 0; i < skus.size(); i += LOOKUP_CHUNK) {
            List<String> chunk = skus.subList(i, Math.min(i + LOOKUP_CHUNK, skus.size()));
            for (Product product : productRepository.findBySkuIn(chunk)) {
                ProductKey key = new ProductKey(product.getSku(), product.getPurchaseDate());
                if (keys.contains(key)) {
                    existing.put(key, new ExistingRecord(productMapper.toRow(product),
                            product.getImportBatch().getFileName()));
                }
            }
        }
        return existing;
    }

    private ImportBatch persist(String fileName, String checksum, long size, List<ProductRow> rows) {
        Instant now = Instant.now(clock);
        try {
            return transactionTemplate.execute(status -> {
                ImportBatch batch = importBatchRepository.save(new ImportBatch(fileName, checksum, size, rows.size(), now));
                productRepository.saveAll(rows.stream().map(row -> productMapper.toEntity(row, batch, now)).toList());
                productRepository.flush();
                return batch;
            });
        } catch (DataIntegrityViolationException e) {
            // Lost a race with a concurrent upload: the unique constraints have the final word.
            String cause = String.valueOf(e.getMostSpecificCause().getMessage()).toLowerCase(Locale.ROOT);
            if (cause.contains("checksum")) {
                throw new DuplicateFileException(checksum, fileName, now);
            }
            throw new DuplicateRecordException("Another import stored one or more of these products at the same time. Nothing was imported.",
                    List.of());
        }
    }
}
