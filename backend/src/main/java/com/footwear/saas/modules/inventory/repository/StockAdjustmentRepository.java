package com.footwear.saas.modules.inventory.repository;

import com.footwear.saas.modules.inventory.entity.StockAdjustment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface StockAdjustmentRepository extends JpaRepository<StockAdjustment, Long> {

    Optional<StockAdjustment> findByIdAndTenantId(Long id, String tenantId);

    Page<StockAdjustment> findAllByTenantIdOrderByCreatedAtDesc(String tenantId, Pageable pageable);

    @Query("""
        SELECT sa FROM StockAdjustment sa
        WHERE sa.tenantId = :tenantId
          AND (:search IS NULL OR :search = ''
               OR LOWER(sa.adjustmentNumber) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(sa.reason) LIKE LOWER(CONCAT('%', :search, '%'))
               OR LOWER(sa.adjustmentType) LIKE LOWER(CONCAT('%', :search, '%')))
        ORDER BY sa.createdAt DESC
    """)
    Page<StockAdjustment> searchByTenantId(
            @Param("tenantId") String tenantId,
            @Param("search") String search,
            Pageable pageable
    );

    boolean existsByTenantIdAndAdjustmentNumberIgnoreCase(String tenantId, String adjustmentNumber);
}

