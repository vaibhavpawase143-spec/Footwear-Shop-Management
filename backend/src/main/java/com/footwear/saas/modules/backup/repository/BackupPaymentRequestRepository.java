package com.footwear.saas.modules.backup.repository;

import com.footwear.saas.modules.backup.entity.BackupPaymentRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BackupPaymentRequestRepository extends JpaRepository<BackupPaymentRequest, Long> {

    List<BackupPaymentRequest> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    List<BackupPaymentRequest> findByStatusOrderByCreatedAtAsc(String status);

    Optional<BackupPaymentRequest> findByIdAndTenantId(Long id, String tenantId);

    boolean existsByPaymentMethodAndTransactionReferenceIgnoreCase(String paymentMethod, String ref);
}
