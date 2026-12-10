package com.footwear.saas.modules.license.repository;

import com.footwear.saas.modules.license.entity.LicensePaymentRequest;
import com.footwear.saas.modules.license.entity.PaymentRequestStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface LicensePaymentRequestRepository extends JpaRepository<LicensePaymentRequest, Long>, JpaSpecificationExecutor<LicensePaymentRequest> {

    List<LicensePaymentRequest> findByTenantIdOrderBySubmittedAtDesc(String tenantId);

    Optional<LicensePaymentRequest> findByTenantIdAndId(String tenantId, Long id);

    List<LicensePaymentRequest> findByPaymentRequestStatus(PaymentRequestStatus status);

    List<LicensePaymentRequest> findByTenantIdAndPaymentRequestStatus(String tenantId, PaymentRequestStatus status);

    boolean existsByTenantIdAndPaymentRequestStatus(String tenantId, PaymentRequestStatus status);

    boolean existsByTransactionReference(String transactionReference);

    boolean existsByTransactionReferenceIgnoreCase(String transactionReference);

    boolean existsByTransactionReferenceAndPaymentRequestStatusIn(String transactionReference, Collection<PaymentRequestStatus> statuses);

    boolean existsByTransactionReferenceIgnoreCaseAndPaymentRequestStatusIn(String transactionReference, Collection<PaymentRequestStatus> statuses);

    Optional<LicensePaymentRequest> findByTransactionReference(String transactionReference);

    List<LicensePaymentRequest> findAllByTransactionReferenceIgnoreCase(String transactionReference);
}
