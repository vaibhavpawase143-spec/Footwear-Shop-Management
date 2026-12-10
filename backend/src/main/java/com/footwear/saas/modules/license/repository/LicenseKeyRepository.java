package com.footwear.saas.modules.license.repository;

import com.footwear.saas.modules.license.entity.LicenseKey;
import com.footwear.saas.modules.license.entity.LicenseKeyStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface LicenseKeyRepository extends JpaRepository<LicenseKey, Long> {

    Optional<LicenseKey> findByKeyHash(String keyHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT k FROM LicenseKey k WHERE k.keyHash = :keyHash")
    Optional<LicenseKey> findByKeyHashForUpdate(@Param("keyHash") String keyHash);

    List<LicenseKey> findByTenantId(String tenantId);

    Optional<LicenseKey> findByTenantLicenseId(Long tenantLicenseId);

    Optional<LicenseKey> findByPaymentRequestId(Long paymentRequestId);

    Optional<LicenseKey> findByIdempotencyKey(String idempotencyKey);

    List<LicenseKey> findByKeyStatus(LicenseKeyStatus keyStatus);

    @Query("SELECT k FROM LicenseKey k WHERE k.tenantId = :tenantId AND k.keyStatus IN ('GENERATED', 'ASSIGNED')")
    Optional<LicenseKey> findPendingKeyByTenantId(@Param("tenantId") String tenantId);

    List<LicenseKey> findByTenantIdAndKeyStatusIn(String tenantId, Collection<LicenseKeyStatus> statuses);

    boolean existsByKeyHash(String keyHash);

    boolean existsByPaymentRequestId(Long paymentRequestId);
}
