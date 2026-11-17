package com.footwear.saas.modules.license.repository;

import com.footwear.saas.modules.license.entity.LicenseActivationAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface LicenseActivationAttemptRepository extends JpaRepository<LicenseActivationAttempt, Long> {

    List<LicenseActivationAttempt> findByTenantIdOrderByAttemptedAtDesc(String tenantId);

    @Query("SELECT COUNT(a) FROM LicenseActivationAttempt a WHERE a.tenantId = :tenantId AND a.success = false AND a.attemptedAt >= :since")
    long countFailedAttemptsByTenantSince(@Param("tenantId") String tenantId, @Param("since") Instant since);

    @Query("SELECT COUNT(a) FROM LicenseActivationAttempt a WHERE a.ipAddress = :ipAddress AND a.success = false AND a.attemptedAt >= :since")
    long countFailedAttemptsByIpSince(@Param("ipAddress") String ipAddress, @Param("since") Instant since);
}

