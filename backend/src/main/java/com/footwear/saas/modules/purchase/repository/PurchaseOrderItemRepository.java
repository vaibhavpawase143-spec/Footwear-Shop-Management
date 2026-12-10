package com.footwear.saas.modules.purchase.repository;

import com.footwear.saas.modules.purchase.entity.PurchaseOrderItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PurchaseOrderItemRepository extends JpaRepository<PurchaseOrderItem, Long> {
    Optional<PurchaseOrderItem> findByIdAndTenantId(Long id, String tenantId);
}
