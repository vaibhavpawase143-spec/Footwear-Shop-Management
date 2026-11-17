package com.footwear.saas.modules.license.repository;

import com.footwear.saas.modules.license.entity.HistoricalDataExport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface HistoricalDataExportRepository extends JpaRepository<HistoricalDataExport, Long> {

    Optional<HistoricalDataExport> findByDownloadToken(String downloadToken);

    List<HistoricalDataExport> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    List<HistoricalDataExport> findByStatusAndTokenExpiresAtBefore(String status, Instant threshold);
}

