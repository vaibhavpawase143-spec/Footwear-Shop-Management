package com.footwear.saas.modules.license.repository;

import com.footwear.saas.modules.license.entity.LicenseKeyRegeneration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface LicenseKeyRegenerationRepository extends JpaRepository<LicenseKeyRegeneration, Long> {

    List<LicenseKeyRegeneration> findByTenantIdOrderByCreatedAtDesc(String tenantId);
}

