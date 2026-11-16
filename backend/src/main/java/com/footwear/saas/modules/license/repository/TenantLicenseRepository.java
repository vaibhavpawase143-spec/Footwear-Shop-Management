package com.footwear.saas.modules.license.repository;

import com.footwear.saas.modules.license.entity.LicenseStatus;
import com.footwear.saas.modules.license.entity.TenantLicense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface TenantLicenseRepository extends JpaRepository<TenantLicense, Long> {

    Optional<TenantLicense> findByTenantId(String tenantId);

    @Query("SELECT tl FROM TenantLicense tl JOIN FETCH tl.licensePlan WHERE tl.tenantId = :tenantId")
    Optional<TenantLicense> findByTenantIdWithPlan(@Param("tenantId") String tenantId);

    boolean existsByTenantId(String tenantId);

    @Transactional
    void deleteByTenantId(String tenantId);

    List<TenantLicense> findByLicenseStatus(LicenseStatus licenseStatus);

    List<TenantLicense> findByLicenseStatusAndTrialExpiresAtBefore(LicenseStatus licenseStatus, Instant now);

    List<TenantLicense> findByLicenseStatusAndPaidExpiresAtBefore(LicenseStatus licenseStatus, Instant now);

    List<TenantLicense> findByLicenseStatusAndGracePeriodEndsAtBefore(LicenseStatus licenseStatus, Instant now);
}

