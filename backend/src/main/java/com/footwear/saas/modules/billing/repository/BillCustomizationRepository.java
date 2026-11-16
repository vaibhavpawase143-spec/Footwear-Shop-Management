package com.footwear.saas.modules.billing.repository;

import com.footwear.saas.modules.billing.entity.BillCustomization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface BillCustomizationRepository extends JpaRepository<BillCustomization, Long> {
    Optional<BillCustomization> findByTenantId(String tenantId);
    boolean existsByTenantId(String tenantId);
}

