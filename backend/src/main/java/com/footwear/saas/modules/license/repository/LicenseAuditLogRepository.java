package com.footwear.saas.modules.license.repository;

import com.footwear.saas.modules.license.entity.LicenseAction;
import com.footwear.saas.modules.license.entity.LicenseAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public interface LicenseAuditLogRepository extends JpaRepository<LicenseAuditLog, Long> {

    List<LicenseAuditLog> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    List<LicenseAuditLog> findByLicenseIdOrderByCreatedAtDesc(Long licenseId);

    List<LicenseAuditLog> findByAction(LicenseAction action);

    @Transactional
    void deleteByTenantId(String tenantId);
}

