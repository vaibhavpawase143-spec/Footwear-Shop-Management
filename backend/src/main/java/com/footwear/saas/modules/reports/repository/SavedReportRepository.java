package com.footwear.saas.modules.reports.repository;

import com.footwear.saas.modules.reports.entity.SavedReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SavedReportRepository extends JpaRepository<SavedReport, Long> {

    List<SavedReport> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    List<SavedReport> findByTenantIdAndCategoryOrderByCreatedAtDesc(String tenantId, String category);

    Optional<SavedReport> findByIdAndTenantId(Long id, String tenantId);

    List<SavedReport> findByIsGlobalTemplateTrue();
}
