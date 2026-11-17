package com.footwear.saas.modules.license.repository;

import com.footwear.saas.modules.license.entity.LicenseActivationLock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface LicenseActivationLockRepository extends JpaRepository<LicenseActivationLock, Long> {

    @Query("SELECT l FROM LicenseActivationLock l WHERE l.tenantId = :tenantId AND l.isActive = true AND l.lockedUntil > :now ORDER BY l.lockedUntil DESC")
    List<LicenseActivationLock> findActiveLocksByTenant(@Param("tenantId") String tenantId, @Param("now") Instant now);

    @Query("SELECT l FROM LicenseActivationLock l WHERE l.ipAddress = :ipAddress AND l.isActive = true AND l.lockedUntil > :now ORDER BY l.lockedUntil DESC")
    List<LicenseActivationLock> findActiveLocksByIp(@Param("ipAddress") String ipAddress, @Param("now") Instant now);

    List<LicenseActivationLock> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    List<LicenseActivationLock> findByIsActiveTrue();

    Optional<LicenseActivationLock> findFirstByTenantIdAndIsActiveTrueOrderByCreatedAtDesc(String tenantId);
}

