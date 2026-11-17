package com.footwear.saas.modules.license.repository;

import com.footwear.saas.modules.license.entity.LicensePaymentTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LicensePaymentTransactionRepository extends JpaRepository<LicensePaymentTransaction, Long> {

    List<LicensePaymentTransaction> findByTenantIdOrderByVerifiedAtDesc(String tenantId);

    Optional<LicensePaymentTransaction> findByPaymentMethodAndTransactionReference(String paymentMethod, String transactionReference);

    boolean existsByPaymentMethodAndTransactionReference(String paymentMethod, String transactionReference);

    boolean existsByTransactionReference(String transactionReference);

    boolean existsByTransactionReferenceIgnoreCase(String transactionReference);

    Optional<LicensePaymentTransaction> findByTransactionReferenceIgnoreCase(String transactionReference);

    Optional<LicensePaymentTransaction> findByLicensePaymentRequestId(Long licensePaymentRequestId);
}
