package com.footwear.saas.modules.customer.repository;

import com.footwear.saas.modules.customer.entity.CustomerPayment;
import com.footwear.saas.modules.reports.repository.projection.PaymentMethodSummaryProjection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerPaymentRepository extends JpaRepository<CustomerPayment, Long> {

    List<CustomerPayment> findByTenantIdAndCustomerIdOrderByCreatedAtDesc(String tenantId, Long customerId);

    Page<CustomerPayment> findByTenantIdAndCustomerIdOrderByCreatedAtDesc(String tenantId, Long customerId, Pageable pageable);

    Optional<CustomerPayment> findByTenantIdAndReceiptNumber(String tenantId, String receiptNumber);

    List<CustomerPayment> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    @Query("""
        SELECT 
            cp.paymentMethod AS paymentMethod,
            COALESCE(SUM(cp.amount), 0) AS totalAmount,
            COUNT(cp.id) AS paymentCount
        FROM CustomerPayment cp
        WHERE cp.tenantId = :tenantId
          AND (cast(:startDate as java.time.Instant) IS NULL OR cp.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR cp.createdAt < :endDate)
        GROUP BY cp.paymentMethod
    """)
    List<PaymentMethodSummaryProjection> aggregateCustomerPaymentsByMethod(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            cp.paymentMethod AS paymentMethod,
            COALESCE(SUM(cp.amount), 0) AS totalAmount,
            COUNT(cp.id) AS paymentCount
        FROM CustomerPayment cp
        WHERE cp.tenantId = :tenantId
          AND cp.receivedBy = :receivedBy
          AND (cast(:startDate as java.time.Instant) IS NULL OR cp.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR cp.createdAt < :endDate)
        GROUP BY cp.paymentMethod
    """)
    List<PaymentMethodSummaryProjection> aggregateCustomerPaymentsByMethodAndStaff(
            @Param("tenantId") String tenantId,
            @Param("receivedBy") String receivedBy,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );
}

