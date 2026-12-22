package com.ablsoft.inventory.repository;

import com.ablsoft.inventory.entity.ImportBatch;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ImportBatchRepository extends JpaRepository<ImportBatch, Long> {

    Optional<ImportBatch> findByChecksum(String checksum);

    List<ImportBatch> findTop50ByOrderByImportedAtDesc();
}
