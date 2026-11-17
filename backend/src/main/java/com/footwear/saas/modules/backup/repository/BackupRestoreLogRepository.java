package com.footwear.saas.modules.backup.repository;

import com.footwear.saas.modules.backup.entity.BackupRestoreLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BackupRestoreLogRepository extends JpaRepository<BackupRestoreLog, Long> {

    List<BackupRestoreLog> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    Optional<BackupRestoreLog> findByIdAndTenantId(Long id, String tenantId);
}
