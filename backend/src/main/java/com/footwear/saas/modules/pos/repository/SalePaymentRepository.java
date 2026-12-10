package com.footwear.saas.modules.pos.repository;

import com.footwear.saas.modules.pos.entity.SalePayment;
import com.footwear.saas.modules.reports.repository.projection.PaymentMethodSummaryProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface SalePaymentRepository extends JpaRepository<SalePayment, Long> {

    List<SalePayment> findAllBySaleIdAndTenantId(Long saleId, String tenantId);

    List<SalePayment> findByTenantId(String tenantId);

    @Query("""
        SELECT 
            p.paymentMethod AS paymentMethod,
            COALESCE(SUM(p.amount), 0) AS totalAmount,
            COUNT(p.id) AS paymentCount
        FROM SalePayment p
        JOIN p.sale s
        WHERE p.tenantId = :tenantId
          AND s.tenantId = :tenantId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR p.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR p.createdAt < :endDate)
        GROUP BY p.paymentMethod
    """)
    List<PaymentMethodSummaryProjection> aggregateSalePaymentsByMethod(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            p.paymentMethod AS paymentMethod,
            COALESCE(SUM(p.amount), 0) AS totalAmount,
            COUNT(p.id) AS paymentCount
        FROM SalePayment p
        JOIN p.sale s
        WHERE p.tenantId = :tenantId
          AND s.tenantId = :tenantId
          AND s.salesperson.id = :salespersonId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR p.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR p.createdAt < :endDate)
        GROUP BY p.paymentMethod
    """)
    List<PaymentMethodSummaryProjection> aggregateSalePaymentsByMethodAndSalesperson(
            @Param("tenantId") String tenantId,
            @Param("salespersonId") Long salespersonId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            p.paymentMethod AS paymentMethod,
            COALESCE(SUM(p.amount), 0) AS totalAmount,
            COUNT(p.id) AS paymentCount
        FROM SalePayment p
        JOIN p.sale s
        WHERE p.tenantId = :tenantId
          AND s.tenantId = :tenantId
          AND s.locationId = :locationId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR p.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR p.createdAt < :endDate)
        GROUP BY p.paymentMethod
    """)
    List<PaymentMethodSummaryProjection> aggregateSalePaymentsByMethodAndLocation(
            @Param("tenantId") String tenantId,
            @Param("locationId") Long locationId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            p.paymentMethod AS paymentMethod,
            COALESCE(SUM(p.amount), 0) AS totalAmount,
            COUNT(p.id) AS paymentCount
        FROM SalePayment p
        JOIN p.sale s
        WHERE p.tenantId = :tenantId
          AND s.tenantId = :tenantId
          AND s.locationId = :locationId
          AND s.salesperson.id = :salespersonId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR p.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR p.createdAt < :endDate)
        GROUP BY p.paymentMethod
    """)
    List<PaymentMethodSummaryProjection> aggregateSalePaymentsByMethodAndSalespersonAndLocation(
            @Param("tenantId") String tenantId,
            @Param("locationId") Long locationId,
            @Param("salespersonId") Long salespersonId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );
}

