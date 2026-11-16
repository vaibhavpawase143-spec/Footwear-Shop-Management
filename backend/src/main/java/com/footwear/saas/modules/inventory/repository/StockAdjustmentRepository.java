package com.footwear.saas.modules.inventory.repository;

import com.footwear.saas.modules.inventory.entity.StockAdjustment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface StockAdjustmentRepository extends JpaRepository<StockAdjustment, Long> {

    Optional<StockAdjustment> findByIdAndTenantId(Long id, String tenantId);

    Page<StockAdjustment> findAllByTenantIdOrderByCreatedAtDesc(String tenantId, Pageable pageable);

    boolean existsByTenantIdAndAdjustmentNumberIgnoreCase(String tenantId, String adjustmentNumber);
}

