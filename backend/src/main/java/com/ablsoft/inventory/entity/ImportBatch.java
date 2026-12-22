package com.ablsoft.inventory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "import_batch")
public class ImportBatch {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "import_batch_seq")
    @SequenceGenerator(name = "import_batch_seq", sequenceName = "import_batch_seq", allocationSize = 1)
    private Long id;

    @Column(name = "file_name", nullable = false)
    private String fileName;

    @Column(name = "checksum", nullable = false, unique = true, length = 64)
    private String checksum;

    @Column(name = "file_size", nullable = false)
    private long fileSize;

    @Column(name = "row_count", nullable = false)
    private int rowCount;

    @Column(name = "imported_at", nullable = false)
    private Instant importedAt;

    protected ImportBatch() {
        // for JPA
    }

    public ImportBatch(String fileName, String checksum, long fileSize, int rowCount, Instant importedAt) {
        this.fileName = fileName;
        this.checksum = checksum;
        this.fileSize = fileSize;
        this.rowCount = rowCount;
        this.importedAt = importedAt;
    }

    public Long getId() {
        return id;
    }

    public String getFileName() {
        return fileName;
    }

    public String getChecksum() {
        return checksum;
    }

    public long getFileSize() {
        return fileSize;
    }

    public int getRowCount() {
        return rowCount;
    }

    public Instant getImportedAt() {
        return importedAt;
    }
}
