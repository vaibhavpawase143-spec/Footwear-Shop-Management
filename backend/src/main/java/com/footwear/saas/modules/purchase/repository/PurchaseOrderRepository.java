package com.footwear.saas.modules.purchase.repository;

import com.footwear.saas.modules.purchase.entity.PurchaseOrder;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {
    List<PurchaseOrder> findByTenantIdOrderByCreatedAtDesc(String tenantId);
    List<PurchaseOrder> findByTenantIdAndLocationIdOrderByCreatedAtDesc(String tenantId, Long locationId);
    List<PurchaseOrder> findByTenantIdAndStatusOrderByCreatedAtDesc(String tenantId, String status);
    List<PurchaseOrder> findByTenantIdAndLocationIdAndStatusOrderByCreatedAtDesc(String tenantId, Long locationId, String status);
    Optional<PurchaseOrder> findByIdAndTenantId(Long id, String tenantId);
    long countByTenantId(String tenantId);
}
