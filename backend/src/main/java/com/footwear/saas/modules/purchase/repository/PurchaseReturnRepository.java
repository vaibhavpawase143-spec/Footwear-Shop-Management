package com.footwear.saas.modules.purchase.repository;

import com.footwear.saas.modules.purchase.entity.PurchaseReturn;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PurchaseReturnRepository extends JpaRepository<PurchaseReturn, Long> {
    List<PurchaseReturn> findByTenantIdOrderByCreatedAtDesc(String tenantId);
    List<PurchaseReturn> findByTenantIdAndLocationIdOrderByCreatedAtDesc(String tenantId, Long locationId);
    long countByTenantId(String tenantId);
}
