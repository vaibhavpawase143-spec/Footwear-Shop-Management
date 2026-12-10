package com.footwear.saas.modules.returns.repository;

import com.footwear.saas.modules.reports.repository.projection.ArticleReturnProjection;
import com.footwear.saas.modules.reports.repository.projection.BrandReturnProjection;
import com.footwear.saas.modules.reports.repository.projection.CategoryReturnProjection;
import com.footwear.saas.modules.reports.repository.projection.VariantReturnedProjection;
import com.footwear.saas.modules.returns.entity.ReturnItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface ReturnItemRepository extends JpaRepository<ReturnItem, Long> {

    @Query("SELECT COALESCE(SUM(ri.quantity), 0) FROM ReturnItem ri WHERE ri.tenantId = :tenantId AND ri.saleItem.id = :saleItemId")
    Integer sumReturnedQuantityBySaleItemId(@Param("tenantId") String tenantId, @Param("saleItemId") Long saleItemId);

    List<ReturnItem> findAllByProductReturnId(Long returnId);

    List<ReturnItem> findByTenantId(String tenantId);

    @Query("""
        SELECT 
            ri.returnedVariant.id AS variantId,
            SUM(ri.quantity) AS unitsReturned
        FROM ReturnItem ri
        JOIN ri.productReturn r
        WHERE ri.tenantId = :tenantId
          AND r.tenantId = :tenantId
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
        GROUP BY ri.returnedVariant.id
    """)
    List<VariantReturnedProjection> aggregateReturnedUnitsByVariant(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            b.id AS brandId,
            COALESCE(b.name, 'Unbranded') AS brandName,
            SUM(ri.quantity) AS unitsReturned,
            COALESCE(SUM(ri.totalRefundAmount), 0) AS refundAmount
        FROM ReturnItem ri
        JOIN ri.productReturn r
        JOIN ri.returnedVariant v
        JOIN v.product p
        LEFT JOIN p.brand b
        WHERE ri.tenantId = :tenantId
          AND r.tenantId = :tenantId
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
        GROUP BY b.id, b.name
    """)
    List<BrandReturnProjection> aggregateBrandReturns(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            c.id AS categoryId,
            COALESCE(c.name, 'General') AS categoryName,
            SUM(ri.quantity) AS unitsReturned,
            COALESCE(SUM(ri.totalRefundAmount), 0) AS refundAmount
        FROM ReturnItem ri
        JOIN ri.productReturn r
        JOIN ri.returnedVariant v
        JOIN v.product p
        LEFT JOIN p.category c
        WHERE ri.tenantId = :tenantId
          AND r.tenantId = :tenantId
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
        GROUP BY c.id, c.name
    """)
    List<CategoryReturnProjection> aggregateCategoryReturns(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            p.id AS productId,
            SUM(ri.quantity) AS unitsReturned,
            COALESCE(SUM(ri.totalRefundAmount), 0) AS refundAmount
        FROM ReturnItem ri
        JOIN ri.productReturn r
        JOIN ri.returnedVariant v
        JOIN v.product p
        WHERE ri.tenantId = :tenantId
          AND r.tenantId = :tenantId
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
        GROUP BY p.id
    """)
    List<ArticleReturnProjection> aggregateArticleReturns(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );
}

