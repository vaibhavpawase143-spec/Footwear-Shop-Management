package com.footwear.saas.modules.license.repository;

import com.footwear.saas.modules.license.entity.PaymentUtrRegistry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PaymentUtrRegistryRepository extends JpaRepository<PaymentUtrRegistry, String> {

    Optional<PaymentUtrRegistry> findByNormalizedUtr(String normalizedUtr);

    boolean existsByNormalizedUtr(String normalizedUtr);

    void deleteByPaymentRequestId(Long paymentRequestId);
}

