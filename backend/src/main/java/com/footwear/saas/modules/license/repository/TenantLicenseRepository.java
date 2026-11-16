package com.footwear.saas.modules.license.repository;

import com.footwear.saas.modules.license.entity.LicenseStatus;
import com.footwear.saas.modules.license.entity.TenantLicense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface TenantLicenseRepository extends JpaRepository<TenantLicense, Long> {

    Optional<TenantLicense> findByTenantId(String tenantId);

    boolean existsByTenantId(String tenantId);

    List<TenantLicense> findByLicenseStatus(LicenseStatus licenseStatus);

    List<TenantLicense> findByLicenseStatusAndTrialExpiresAtBefore(LicenseStatus licenseStatus, Instant now);

    List<TenantLicense> findByLicenseStatusAndPaidExpiresAtBefore(LicenseStatus licenseStatus, Instant now);

    List<TenantLicense> findByLicenseStatusAndGracePeriodEndsAtBefore(LicenseStatus licenseStatus, Instant now);
}
