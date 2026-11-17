package com.footwear.saas.modules.importexport.repository;

import com.footwear.saas.modules.importexport.entity.ProductImportDraft;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProductImportDraftRepository extends JpaRepository<ProductImportDraft, Long> {

    List<ProductImportDraft> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    Optional<ProductImportDraft> findByIdAndTenantId(Long id, String tenantId);

    long countByTenantIdAndStatusIn(String tenantId, List<String> statuses);

    List<ProductImportDraft> findByTenantIdAndRecoveryUntilLessThanEqual(String tenantId, Instant cutoff);

    List<ProductImportDraft> findByRecoveryUntilLessThanEqual(Instant cutoff);
}
