package com.footwear.saas.modules.returns.repository;

import com.footwear.saas.modules.reports.repository.projection.BrandExchangeProjection;
import com.footwear.saas.modules.reports.repository.projection.CategoryExchangeProjection;
import com.footwear.saas.modules.reports.repository.projection.VariantExchangedProjection;
import com.footwear.saas.modules.returns.entity.ExchangeItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface ExchangeItemRepository extends JpaRepository<ExchangeItem, Long> {

    List<ExchangeItem> findAllByProductReturnId(Long returnId);

    List<ExchangeItem> findByTenantId(String tenantId);

    @Query("""
        SELECT 
            ei.replacementVariant.id AS variantId,
            SUM(ei.quantity) AS unitsExchangedIn
        FROM ExchangeItem ei
        JOIN ei.productReturn r
        WHERE ei.tenantId = :tenantId
          AND r.tenantId = :tenantId
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
        GROUP BY ei.replacementVariant.id
    """)
    List<VariantExchangedProjection> aggregateExchangedUnitsByVariant(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            b.id AS brandId,
            COALESCE(b.name, 'Unbranded') AS brandName,
            SUM(ei.quantity) AS replacementUnits,
            COALESCE(SUM(ei.totalPrice), 0) AS replacementValue
        FROM ExchangeItem ei
        JOIN ei.productReturn r
        JOIN ei.replacementVariant v
        JOIN v.product p
        LEFT JOIN p.brand b
        WHERE ei.tenantId = :tenantId
          AND r.tenantId = :tenantId
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
        GROUP BY b.id, b.name
    """)
    List<BrandExchangeProjection> aggregateBrandExchanges(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            c.id AS categoryId,
            COALESCE(c.name, 'General') AS categoryName,
            SUM(ei.quantity) AS replacementUnits,
            COALESCE(SUM(ei.totalPrice), 0) AS replacementValue
        FROM ExchangeItem ei
        JOIN ei.productReturn r
        JOIN ei.replacementVariant v
        JOIN v.product p
        LEFT JOIN p.category c
        WHERE ei.tenantId = :tenantId
          AND r.tenantId = :tenantId
          AND (cast(:startDate as java.time.Instant) IS NULL OR r.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR r.createdAt < :endDate)
        GROUP BY c.id, c.name
    """)
    List<CategoryExchangeProjection> aggregateCategoryExchanges(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );
}

