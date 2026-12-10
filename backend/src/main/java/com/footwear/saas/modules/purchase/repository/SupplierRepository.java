package com.footwear.saas.modules.purchase.repository;

import com.footwear.saas.modules.purchase.entity.Supplier;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SupplierRepository extends JpaRepository<Supplier, Long> {
    List<Supplier> findByTenantIdOrderByNameAsc(String tenantId);
    Optional<Supplier> findByIdAndTenantId(Long id, String tenantId);
    boolean existsByTenantIdAndCodeIgnoreCase(String tenantId, String code);
}
