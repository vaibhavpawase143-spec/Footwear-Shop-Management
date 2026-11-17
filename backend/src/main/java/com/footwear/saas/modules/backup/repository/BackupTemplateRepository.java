package com.footwear.saas.modules.backup.repository;

import com.footwear.saas.modules.backup.entity.BackupTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BackupTemplateRepository extends JpaRepository<BackupTemplate, Long> {

    List<BackupTemplate> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    Optional<BackupTemplate> findByIdAndTenantId(Long id, String tenantId);
}
