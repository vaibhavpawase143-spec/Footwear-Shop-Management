package com.footwear.saas.modules.license.repository;

import com.footwear.saas.modules.license.entity.LicensePaymentRequest;
import com.footwear.saas.modules.license.entity.PaymentRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LicensePaymentRequestRepository extends JpaRepository<LicensePaymentRequest, Long> {

    List<LicensePaymentRequest> findByTenantIdOrderBySubmittedAtDesc(String tenantId);

    Optional<LicensePaymentRequest> findByTenantIdAndId(String tenantId, Long id);

    List<LicensePaymentRequest> findByPaymentRequestStatus(PaymentRequestStatus status);

    List<LicensePaymentRequest> findByTenantIdAndPaymentRequestStatus(String tenantId, PaymentRequestStatus status);
}

