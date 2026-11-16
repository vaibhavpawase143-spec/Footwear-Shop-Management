package com.footwear.saas.modules.license.repository;

import com.footwear.saas.modules.license.entity.LicenseKey;
import com.footwear.saas.modules.license.entity.LicenseKeyStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LicenseKeyRepository extends JpaRepository<LicenseKey, Long> {

    Optional<LicenseKey> findByKeyHash(String keyHash);

    List<LicenseKey> findByTenantId(String tenantId);

    Optional<LicenseKey> findByTenantLicenseId(Long tenantLicenseId);

    List<LicenseKey> findByKeyStatus(LicenseKeyStatus keyStatus);

    boolean existsByKeyHash(String keyHash);
}

