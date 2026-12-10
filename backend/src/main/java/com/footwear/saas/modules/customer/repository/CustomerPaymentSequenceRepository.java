package com.footwear.saas.modules.customer.repository;

import com.footwear.saas.modules.customer.entity.CustomerPaymentSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CustomerPaymentSequenceRepository extends JpaRepository<CustomerPaymentSequence, String> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM CustomerPaymentSequence s WHERE s.tenantId = :tenantId")
    Optional<CustomerPaymentSequence> findByTenantIdWithLock(@Param("tenantId") String tenantId);
}

