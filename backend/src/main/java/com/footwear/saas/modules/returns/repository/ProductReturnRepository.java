package com.footwear.saas.modules.returns.repository;

import com.footwear.saas.modules.reports.repository.projection.ReturnSummaryProjection;
import com.footwear.saas.modules.reports.repository.projection.SalespersonOriginReturnsProjection;
import com.footwear.saas.modules.reports.repository.projection.SalespersonOriginReturnUnitsProjection;
import com.footwear.saas.modules.reports.repository.projection.StaffReturnWorkloadProjection;
import com.footwear.saas.modules.returns.entity.ProductReturn;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

@Repository
public interface ProductReturnRepository extends JpaRepository<ProductReturn, Long> {

    Optional<ProductReturn> findByIdAndTenantId(Long id, String tenantId);

    java.util.List<ProductReturn> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    default java.util.List<ProductReturn> findByTenantIdOrderByReturnDateDesc(String tenantId) {
        return findByTenantIdOrderByCreatedAtDesc(tenantId);
    }

    java.util.List<ProductReturn> findByTenantId(String tenantId);

    Optional<ProductReturn> findByTenantIdAndReturnNumber(String tenantId, String returnNumber);

    Optional<ProductReturn> findByTenantIdAndIdempotencyKey(String tenantId, String idempotencyKey);

    Page<ProductReturn> findAllByTenantId(String tenantId, Pageable pageable);

    @Query("""
        SELECT r FROM ProductReturn r
        WHERE r.tenantId = :tenantId
        AND (
            LOWER(r.returnNumber) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(r.originalSaleNumber) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(r.customerName) LIKE LOWER(CONCAT('%', :query, '%'))
            OR r.customerPhone LIKE CONCAT('%', :query, '%')
        )
    """)
    Page<ProductReturn> searchReturns(
            @Param("tenantId") String tenantId,
            @Param("query") String query,
            Pageable pageable
    );

    @Query("""
        SELECT 
            COUNT(r.id) AS returnCount,
            COALESCE(SUM(r.totalReturnAmount), 0) AS totalReturnAmount,
            COALESCE(SUM(r.netRefundAmount), 0) AS netRefundAmount,
            COALESCE(SUM(r.additionalPaymentAmount), 0) AS additionalPaymentAmount
        FROM ProductReturn r
        WHERE r.tenantId = :tenantId
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
    """)
    ReturnSummaryProjection aggregateReturnSummary(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT COALESCE(SUM(r.netRefundAmount), 0)
        FROM ProductReturn r
        WHERE r.tenantId = :tenantId
          AND r.refundPaymentMethod = :method
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
    """)
    BigDecimal sumRefundsByMethod(
            @Param("tenantId") String tenantId,
            @Param("method") String method,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT COALESCE(SUM(r.additionalPaymentAmount), 0)
        FROM ProductReturn r
        WHERE r.tenantId = :tenantId
          AND r.additionalPaymentMethod = :method
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
    """)
    BigDecimal sumExchangeAdditionsByMethod(
            @Param("tenantId") String tenantId,
            @Param("method") String method,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            COUNT(r.id) AS returnCount,
            COALESCE(SUM(r.totalReturnAmount), 0) AS totalReturnAmount,
            COALESCE(SUM(r.netRefundAmount), 0) AS netRefundAmount,
            COALESCE(SUM(r.additionalPaymentAmount), 0) AS additionalPaymentAmount
        FROM ProductReturn r
        WHERE r.tenantId = :tenantId
          AND r.processedBy.id = :processedById
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
    """)
    ReturnSummaryProjection aggregateReturnSummaryByProcessedBy(
            @Param("tenantId") String tenantId,
            @Param("processedById") Long processedById,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT COALESCE(SUM(r.netRefundAmount), 0)
        FROM ProductReturn r
        WHERE r.tenantId = :tenantId
          AND r.refundPaymentMethod = :method
          AND r.processedBy.id = :processedById
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
    """)
    BigDecimal sumRefundsByMethodAndProcessedBy(
            @Param("tenantId") String tenantId,
            @Param("method") String method,
            @Param("processedById") Long processedById,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT COALESCE(SUM(r.additionalPaymentAmount), 0)
        FROM ProductReturn r
        WHERE r.tenantId = :tenantId
          AND r.additionalPaymentMethod = :method
          AND r.processedBy.id = :processedById
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
    """)
    BigDecimal sumExchangeAdditionsByMethodAndProcessedBy(
            @Param("tenantId") String tenantId,
            @Param("method") String method,
            @Param("processedById") Long processedById,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            COUNT(r.id) AS returnCount,
            COALESCE(SUM(r.totalReturnAmount), 0) AS totalReturnAmount,
            COALESCE(SUM(r.netRefundAmount), 0) AS netRefundAmount,
            COALESCE(SUM(r.additionalPaymentAmount), 0) AS additionalPaymentAmount
        FROM ProductReturn r
        WHERE r.tenantId = :tenantId
          AND r.processedLocationId = :locationId
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
    """)
    ReturnSummaryProjection aggregateReturnSummaryByLocation(
            @Param("tenantId") String tenantId,
            @Param("locationId") Long locationId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT COALESCE(SUM(r.netRefundAmount), 0)
        FROM ProductReturn r
        WHERE r.tenantId = :tenantId
          AND r.processedLocationId = :locationId
          AND r.refundPaymentMethod = :method
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
    """)
    BigDecimal sumRefundsByMethodAndLocation(
            @Param("tenantId") String tenantId,
            @Param("locationId") Long locationId,
            @Param("method") String method,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT COALESCE(SUM(r.additionalPaymentAmount), 0)
        FROM ProductReturn r
        WHERE r.tenantId = :tenantId
          AND r.processedLocationId = :locationId
          AND r.additionalPaymentMethod = :method
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
    """)
    BigDecimal sumExchangeAdditionsByMethodAndLocation(
            @Param("tenantId") String tenantId,
            @Param("locationId") Long locationId,
            @Param("method") String method,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            COUNT(r.id) AS returnCount,
            COALESCE(SUM(r.totalReturnAmount), 0) AS totalReturnAmount,
            COALESCE(SUM(r.netRefundAmount), 0) AS netRefundAmount,
            COALESCE(SUM(r.additionalPaymentAmount), 0) AS additionalPaymentAmount
        FROM ProductReturn r
        WHERE r.tenantId = :tenantId
          AND r.processedLocationId = :locationId
          AND r.processedBy.id = :processedById
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
    """)
    ReturnSummaryProjection aggregateReturnSummaryByProcessedByAndLocation(
            @Param("tenantId") String tenantId,
            @Param("locationId") Long locationId,
            @Param("processedById") Long processedById,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT COALESCE(SUM(r.netRefundAmount), 0)
        FROM ProductReturn r
        WHERE r.tenantId = :tenantId
          AND r.processedLocationId = :locationId
          AND r.refundPaymentMethod = :method
          AND r.processedBy.id = :processedById
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
    """)
    BigDecimal sumRefundsByMethodAndProcessedByAndLocation(
            @Param("tenantId") String tenantId,
            @Param("locationId") Long locationId,
            @Param("method") String method,
            @Param("processedById") Long processedById,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT COALESCE(SUM(r.additionalPaymentAmount), 0)
        FROM ProductReturn r
        WHERE r.tenantId = :tenantId
          AND r.processedLocationId = :locationId
          AND r.additionalPaymentMethod = :method
          AND r.processedBy.id = :processedById
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
    """)
    BigDecimal sumExchangeAdditionsByMethodAndProcessedByAndLocation(
            @Param("tenantId") String tenantId,
            @Param("locationId") Long locationId,
            @Param("method") String method,
            @Param("processedById") Long processedById,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            sp.id AS staffId,
            COUNT(r.id) AS returnCount,
            COALESCE(SUM(r.netRefundAmount), 0) AS netRefundAmount,
            COALESCE(SUM(r.totalReturnAmount), 0) AS totalReturnAmount
        FROM ProductReturn r
        JOIN r.sale s
        LEFT JOIN s.salesperson sp
        WHERE r.tenantId = :tenantId
          AND (:staffId IS NULL OR sp.id = :staffId)
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt < :endDate)
        GROUP BY sp.id
    """)
    java.util.List<SalespersonOriginReturnsProjection> aggregateSalesOriginReturns(
            @Param("tenantId") String tenantId,
            @Param("staffId") Long staffId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            sp.id AS staffId,
            COALESCE(SUM(ri.quantity), 0) AS returnedUnits
        FROM ReturnItem ri
        JOIN ri.productReturn r
        JOIN r.sale s
        LEFT JOIN s.salesperson sp
        WHERE r.tenantId = :tenantId
          AND (:staffId IS NULL OR sp.id = :staffId)
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt < :endDate)
        GROUP BY sp.id
    """)
    java.util.List<SalespersonOriginReturnUnitsProjection> aggregateSalesOriginReturnUnits(
            @Param("tenantId") String tenantId,
            @Param("staffId") Long staffId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            pb.id AS processedById,
            r.processedByName AS processedByName,
            COUNT(r.id) AS processedCount,
            COALESCE(SUM(r.netRefundAmount), 0) AS netRefundAmount,
            COALESCE(SUM(r.additionalPaymentAmount), 0) AS additionalPaymentAmount
        FROM ProductReturn r
        LEFT JOIN r.processedBy pb
        WHERE r.tenantId = :tenantId
          AND (:processedById IS NULL OR pb.id = :processedById)
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
        GROUP BY pb.id, r.processedByName
        ORDER BY processedCount DESC
    """)
    java.util.List<StaffReturnWorkloadProjection> aggregateStaffReturnWorkload(
            @Param("tenantId") String tenantId,
            @Param("processedById") Long processedById,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );
}

