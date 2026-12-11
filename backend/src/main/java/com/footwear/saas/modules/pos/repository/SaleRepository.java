package com.footwear.saas.modules.pos.repository;

import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.reports.repository.projection.HourlyRushProjection;
import com.footwear.saas.modules.reports.repository.projection.SalesOverviewProjection;
import com.footwear.saas.modules.reports.repository.projection.SalesTrendProjection;
import com.footwear.saas.modules.reports.repository.projection.SalespersonSalesProjection;
import com.footwear.saas.modules.reports.repository.projection.SalespersonUnitsProjection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface SaleRepository extends JpaRepository<Sale, Long> {

    List<Sale> findByTenantId(String tenantId);

    List<Sale> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    Optional<Sale> findByIdAndTenantId(Long id, String tenantId);

    Optional<Sale> findByTenantIdAndSaleNumber(String tenantId, String saleNumber);

    Optional<Sale> findByTenantIdAndIdempotencyKey(String tenantId, String idempotencyKey);

    Optional<Sale> findByPublicAccessToken(String publicAccessToken);

    @Query("""
        SELECT s FROM Sale s
        WHERE s.id = :id AND s.tenantId = :tenantId
    """)
    Optional<Sale> findByIdAndTenantIdWithDetails(@Param("id") Long id, @Param("tenantId") String tenantId);

    @Query("""
        SELECT s FROM Sale s
        WHERE s.tenantId = :tenantId
          AND (:search = '' OR LOWER(s.saleNumber) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(COALESCE(s.customerPhone, '')) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(COALESCE(s.customerName, '')) LIKE LOWER(CONCAT('%', :search, '%')))
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt <= :endDate)
        ORDER BY s.createdAt DESC
    """)
    Page<Sale> searchSales(
            @Param("tenantId") String tenantId,
            @Param("search") String search,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate,
            Pageable pageable
    );

    @Query("""
        SELECT COALESCE(SUM(s.grandTotal), 0) FROM Sale s
        WHERE s.tenantId = :tenantId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt < :endDate)
    """)
    BigDecimal calculateSalesTotalForPeriod(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT COUNT(s) FROM Sale s
        WHERE s.tenantId = :tenantId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt < :endDate)
    """)
    long countSalesForPeriod(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT COALESCE(SUM(p.amount), 0) FROM SalePayment p
        JOIN p.sale s
        WHERE p.tenantId = :tenantId
          AND s.tenantId = :tenantId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND p.paymentMethod = :method
          AND (cast(:startDate as java.time.Instant) IS NULL OR p.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR p.createdAt < :endDate)
    """)
    BigDecimal calculatePaymentTotalByMethod(
            @Param("tenantId") String tenantId,
            @Param("method") String method,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            COUNT(s.id) AS totalInvoices,
            COALESCE(SUM(s.grandTotal), 0) AS grossBillingAmount,
            COALESCE(SUM(s.subtotal - s.discountAmount), 0) AS taxableSalesValue,
            COALESCE(SUM(s.discountAmount), 0) AS discountTotal,
            COALESCE(SUM(s.taxAmount), 0) AS outputTaxTotal,
            COALESCE(SUM(s.paidAmount), 0) AS paidAmountTotal,
            COALESCE(SUM(s.dueAmount), 0) AS dueAmountTotal
        FROM Sale s
        WHERE s.tenantId = :tenantId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt < :endDate)
    """)
    SalesOverviewProjection aggregateSalesOverview(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            COUNT(s.id) AS totalInvoices,
            COALESCE(SUM(s.grandTotal), 0) AS grossBillingAmount,
            COALESCE(SUM(s.subtotal - s.discountAmount), 0) AS taxableSalesValue,
            COALESCE(SUM(s.discountAmount), 0) AS discountTotal,
            COALESCE(SUM(s.taxAmount), 0) AS outputTaxTotal,
            COALESCE(SUM(s.paidAmount), 0) AS paidAmountTotal,
            COALESCE(SUM(s.dueAmount), 0) AS dueAmountTotal
        FROM Sale s
        WHERE s.tenantId = :tenantId
          AND s.locationId = :locationId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt < :endDate)
    """)
    SalesOverviewProjection aggregateSalesOverviewByLocation(
            @Param("tenantId") String tenantId,
            @Param("locationId") Long locationId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query(value = """
        SELECT 
            CAST(EXTRACT(HOUR FROM s.created_at AT TIME ZONE 'Asia/Kolkata') AS INTEGER) AS hourOfDay,
            COUNT(s.id) AS invoiceCount,
            COALESCE(SUM(s.grand_total), 0) AS billingAmount
        FROM sales s
        WHERE s.tenant_id = :tenantId
          AND UPPER(COALESCE(s.payment_status, '')) != 'CANCELLED'
          AND (CAST(:startDate AS TIMESTAMPTZ) IS NULL OR s.created_at >= :startDate)
          AND (CAST(:endDate AS TIMESTAMPTZ) IS NULL OR s.created_at < :endDate)
        GROUP BY EXTRACT(HOUR FROM s.created_at AT TIME ZONE 'Asia/Kolkata')
        ORDER BY hourOfDay ASC
    """, nativeQuery = true)
    List<HourlyRushProjection> aggregateHourlyRush(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query(value = """
        SELECT 
            CAST(EXTRACT(HOUR FROM s.created_at AT TIME ZONE 'Asia/Kolkata') AS INTEGER) AS hourOfDay,
            COUNT(s.id) AS invoiceCount,
            COALESCE(SUM(s.grand_total), 0) AS grossBilling
        FROM sales s
        WHERE s.tenant_id = :tenantId
          AND s.location_id = :locationId
          AND UPPER(COALESCE(s.payment_status, '')) != 'CANCELLED'
          AND (CAST(:startDate AS TIMESTAMPTZ) IS NULL OR s.created_at >= :startDate)
          AND (CAST(:endDate AS TIMESTAMPTZ) IS NULL OR s.created_at < :endDate)
        GROUP BY EXTRACT(HOUR FROM s.created_at AT TIME ZONE 'Asia/Kolkata')
        ORDER BY hourOfDay ASC
    """, nativeQuery = true)
    List<HourlyRushProjection> aggregateHourlyRushByLocation(
            @Param("tenantId") String tenantId,
            @Param("locationId") Long locationId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query(value = """
        SELECT 
            TO_CHAR(s.created_at AT TIME ZONE 'Asia/Kolkata', 'YYYY-MM-DD') AS periodBucket,
            COUNT(s.id) AS invoiceCount,
            COALESCE(SUM(s.grand_total), 0) AS grossBilling,
            COALESCE(SUM(s.paid_amount), 0) AS paidAmount,
            COALESCE(SUM(s.due_amount), 0) AS dueAmount
        FROM sales s
        WHERE s.tenant_id = :tenantId
          AND UPPER(COALESCE(s.payment_status, '')) != 'CANCELLED'
          AND (CAST(:startDate AS TIMESTAMPTZ) IS NULL OR s.created_at >= :startDate)
          AND (CAST(:endDate AS TIMESTAMPTZ) IS NULL OR s.created_at < :endDate)
        GROUP BY TO_CHAR(s.created_at AT TIME ZONE 'Asia/Kolkata', 'YYYY-MM-DD')
        ORDER BY periodBucket ASC
    """, nativeQuery = true)
    List<SalesTrendProjection> aggregateDailyTrend(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query(value = """
        SELECT 
            TO_CHAR(s.created_at AT TIME ZONE 'Asia/Kolkata', 'YYYY-MM-DD') AS periodBucket,
            COUNT(s.id) AS invoiceCount,
            COALESCE(SUM(s.grand_total), 0) AS grossBilling,
            COALESCE(SUM(s.paid_amount), 0) AS paidAmount,
            COALESCE(SUM(s.due_amount), 0) AS dueAmount
        FROM sales s
        WHERE s.tenant_id = :tenantId
          AND s.location_id = :locationId
          AND UPPER(COALESCE(s.payment_status, '')) != 'CANCELLED'
          AND (CAST(:startDate AS TIMESTAMPTZ) IS NULL OR s.created_at >= :startDate)
          AND (CAST(:endDate AS TIMESTAMPTZ) IS NULL OR s.created_at < :endDate)
        GROUP BY TO_CHAR(s.created_at AT TIME ZONE 'Asia/Kolkata', 'YYYY-MM-DD')
        ORDER BY periodBucket ASC
    """, nativeQuery = true)
    List<SalesTrendProjection> aggregateDailyTrendByLocation(
            @Param("tenantId") String tenantId,
            @Param("locationId") Long locationId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            sp.id AS staffId,
            COALESCE(s.salespersonName, 'System / Unassigned') AS staffName,
            COUNT(s.id) AS invoiceCount,
            COALESCE(SUM(s.grandTotal), 0) AS grossBilling,
            COALESCE(SUM(s.subtotal - s.discountAmount), 0) AS taxableSales,
            COALESCE(SUM(s.paidAmount), 0) AS paidAmount,
            COALESCE(SUM(s.dueAmount), 0) AS dueAmount
        FROM Sale s
        LEFT JOIN s.salesperson sp
        WHERE s.tenantId = :tenantId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (:staffId IS NULL OR sp.id = :staffId)
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt < :endDate)
        GROUP BY sp.id, s.salespersonName
        ORDER BY grossBilling DESC
    """)
    List<SalespersonSalesProjection> aggregateSalespersonSales(
            @Param("tenantId") String tenantId,
            @Param("staffId") Long staffId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            sp.id AS staffId,
            COALESCE(SUM(si.quantity), 0) AS unitsSold
        FROM SaleItem si
        JOIN si.sale s
        LEFT JOIN s.salesperson sp
        WHERE s.tenantId = :tenantId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (:staffId IS NULL OR sp.id = :staffId)
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt < :endDate)
        GROUP BY sp.id
    """)
    List<SalespersonUnitsProjection> aggregateSalespersonUnits(
            @Param("tenantId") String tenantId,
            @Param("staffId") Long staffId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    List<Sale> findTop50ByTenantIdOrderByCreatedAtDesc(String tenantId);

    @Query("""
        SELECT s.customerPhone AS customerPhone, MAX(s.customerName) AS customerName, COUNT(s.id) AS orderCount
        FROM Sale s
        WHERE s.tenantId = :tenantId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
        GROUP BY s.customerPhone
    """)
    List<Object[]> aggregateCustomerPhoneFrequencies(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate
    );
}

