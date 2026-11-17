package com.footwear.saas.modules.backup.repository;

import com.footwear.saas.modules.backup.entity.BackupRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface BackupRecordRepository extends JpaRepository<BackupRecord, Long> {

    List<BackupRecord> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    Optional<BackupRecord> findByIdAndTenantId(Long id, String tenantId);

    Optional<BackupRecord> findByTenantIdAndBackupNumber(String tenantId, String backupNumber);

    Optional<BackupRecord> findByDownloadTokenAndTokenExpiresAtAfter(String token, Instant now);

    List<BackupRecord> findByTenantIdAndCreatedAtBefore(String tenantId, Instant cutoff);
}
