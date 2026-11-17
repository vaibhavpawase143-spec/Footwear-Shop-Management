package com.footwear.saas.modules.importexport.repository;

import com.footwear.saas.modules.importexport.entity.ProductImportHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductImportHistoryRepository extends JpaRepository<ProductImportHistory, Long> {

    List<ProductImportHistory> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    Optional<ProductImportHistory> findByIdAndTenantId(Long id, String tenantId);

    Optional<ProductImportHistory> findByTenantIdAndImportNumber(String tenantId, String importNumber);
}
