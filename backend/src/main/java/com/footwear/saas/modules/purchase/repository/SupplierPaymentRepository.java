package com.footwear.saas.modules.purchase.repository;

import com.footwear.saas.modules.purchase.entity.SupplierPayment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupplierPaymentRepository extends JpaRepository<SupplierPayment, Long> {
    List<SupplierPayment> findByTenantIdOrderByCreatedAtDesc(String tenantId);
    List<SupplierPayment> findByTenantIdAndSupplierIdOrderByCreatedAtDesc(String tenantId, Long supplierId);
    long countByTenantId(String tenantId);
}
