package com.footwear.saas.modules.pos.repository;

import com.footwear.saas.modules.pos.entity.SaleItem;
import com.footwear.saas.modules.reports.repository.projection.ArticleContributionProjection;
import com.footwear.saas.modules.reports.repository.projection.BrandContributionProjection;
import com.footwear.saas.modules.reports.repository.projection.BrandSalesProjection;
import com.footwear.saas.modules.reports.repository.projection.CategoryContributionProjection;
import com.footwear.saas.modules.reports.repository.projection.CategorySalesProjection;
import com.footwear.saas.modules.reports.repository.projection.ProductSalesProjection;
import com.footwear.saas.modules.reports.repository.projection.VariantSoldProjection;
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
public interface SaleItemRepository extends JpaRepository<SaleItem, Long> {

    Optional<SaleItem> findByIdAndTenantId(Long id, String tenantId);

    List<SaleItem> findAllBySaleIdAndTenantId(Long saleId, String tenantId);

    List<SaleItem> findByTenantId(String tenantId);

    boolean existsByIdAndTenantId(Long id, String tenantId);

    @Query("""
        SELECT COALESCE(SUM(si.quantity * COALESCE(si.unitCostSnapshot, 0)), 0)
        FROM SaleItem si
        JOIN si.sale s
        WHERE si.tenantId = :tenantId
          AND s.tenantId = :tenantId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt <= :endDate)
    """)
    java.math.BigDecimal sumCogs(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT COALESCE(SUM(si.quantity * COALESCE(si.unitCostSnapshot, 0)), 0)
        FROM SaleItem si
        JOIN si.sale s
        WHERE si.tenantId = :tenantId
          AND s.tenantId = :tenantId
          AND s.locationId = :locationId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt <= :endDate)
    """)
    java.math.BigDecimal sumCogsByLocation(
            @Param("tenantId") String tenantId,
            @Param("locationId") Long locationId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            p.id AS productId,
            p.articleNumber AS articleNumber,
            p.name AS productName,
            COALESCE(b.name, 'No Brand') AS brandName,
            COALESCE(c.name, 'Uncategorized') AS categoryName,
            SUM(si.quantity) AS unitsSold,
            COALESCE(SUM(si.itemTotal), 0) AS grossSalesAmount,
            COUNT(DISTINCT s.id) AS invoiceCount
        FROM SaleItem si
        JOIN si.sale s
        JOIN si.variant v
        JOIN v.product p
        LEFT JOIN p.brand b
        LEFT JOIN p.category c
        WHERE si.tenantId = :tenantId
          AND s.tenantId = :tenantId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt < :endDate)
        GROUP BY p.id, p.articleNumber, p.name, b.name, c.name
        ORDER BY SUM(si.quantity) DESC
    """)
    Page<ProductSalesProjection> aggregateProductSales(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate,
            Pageable pageable
    );

    @Query("""
        SELECT 
            p.id AS productId,
            p.articleNumber AS articleNumber,
            p.name AS productName,
            COALESCE(b.name, 'No Brand') AS brandName,
            COALESCE(c.name, 'Uncategorized') AS categoryName,
            SUM(si.quantity) AS unitsSold,
            COALESCE(SUM(si.itemTotal), 0) AS grossSalesAmount,
            COUNT(DISTINCT s.id) AS invoiceCount
        FROM SaleItem si
        JOIN si.sale s
        JOIN si.variant v
        JOIN v.product p
        LEFT JOIN p.brand b
        LEFT JOIN p.category c
        WHERE si.tenantId = :tenantId
          AND s.tenantId = :tenantId
          AND s.locationId = :locationId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt < :endDate)
        GROUP BY p.id, p.articleNumber, p.name, b.name, c.name
        ORDER BY SUM(si.quantity) DESC
    """)
    Page<ProductSalesProjection> aggregateProductSalesByLocation(
            @Param("tenantId") String tenantId,
            @Param("locationId") Long locationId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate,
            Pageable pageable
    );

    @Query("""
        SELECT 
            COALESCE(c.name, 'Uncategorized') AS categoryName,
            SUM(si.quantity) AS unitsSold,
            COALESCE(SUM(si.itemTotal), 0) AS grossSalesAmount,
            COUNT(DISTINCT s.id) AS invoiceCount
        FROM SaleItem si
        JOIN si.sale s
        JOIN si.variant v
        JOIN v.product p
        LEFT JOIN p.category c
        WHERE si.tenantId = :tenantId
          AND s.tenantId = :tenantId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt < :endDate)
        GROUP BY c.name
        ORDER BY SUM(si.quantity) DESC
    """)
    List<CategorySalesProjection> aggregateCategorySales(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            COALESCE(b.name, 'No Brand') AS brandName,
            SUM(si.quantity) AS unitsSold,
            COALESCE(SUM(si.itemTotal), 0) AS grossSalesAmount,
            COUNT(DISTINCT s.id) AS invoiceCount
        FROM SaleItem si
        JOIN si.sale s
        JOIN si.variant v
        JOIN v.product p
        LEFT JOIN p.brand b
        WHERE si.tenantId = :tenantId
          AND s.tenantId = :tenantId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt < :endDate)
        GROUP BY b.name
        ORDER BY SUM(si.quantity) DESC
    """)
    List<BrandSalesProjection> aggregateBrandSales(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            v.id AS variantId,
            SUM(si.quantity) AS grossUnitsSold
        FROM SaleItem si
        JOIN si.sale s
        JOIN si.variant v
        WHERE si.tenantId = :tenantId
          AND s.tenantId = :tenantId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt < :endDate)
        GROUP BY v.id
    """)
    List<VariantSoldProjection> aggregateSoldUnitsByVariant(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            b.id AS brandId,
            COALESCE(b.name, 'Unbranded') AS brandName,
            SUM(si.quantity) AS unitsSold,
            COALESCE(SUM(si.unitPrice * si.quantity), 0) AS grossSalesAmount,
            COALESCE(SUM(si.discountAmount), 0) AS discountAmount,
            COALESCE(SUM(si.itemTotal), 0) AS netItemSalesAmount,
            COUNT(DISTINCT s.id) AS invoiceCount
        FROM SaleItem si
        JOIN si.sale s
        JOIN si.variant v
        JOIN v.product p
        LEFT JOIN p.brand b
        WHERE si.tenantId = :tenantId
          AND s.tenantId = :tenantId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt < :endDate)
        GROUP BY b.id, b.name
        ORDER BY SUM(si.itemTotal) DESC
    """)
    List<BrandContributionProjection> aggregateBrandContribution(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            b.id AS brandId,
            COALESCE(b.name, 'Unbranded') AS brandName,
            SUM(si.quantity) AS unitsSold,
            COALESCE(SUM(si.unitPrice * si.quantity), 0) AS grossSalesAmount,
            COALESCE(SUM(si.discountAmount), 0) AS discountAmount,
            COALESCE(SUM(si.itemTotal), 0) AS netItemSalesAmount,
            COUNT(DISTINCT s.id) AS invoiceCount
        FROM SaleItem si
        JOIN si.sale s
        JOIN si.variant v
        JOIN v.product p
        LEFT JOIN p.brand b
        WHERE si.tenantId = :tenantId
          AND s.tenantId = :tenantId
          AND s.locationId = :locationId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt < :endDate)
        GROUP BY b.id, b.name
        ORDER BY SUM(si.itemTotal) DESC
    """)
    List<BrandContributionProjection> aggregateBrandContributionByLocation(
            @Param("tenantId") String tenantId,
            @Param("locationId") Long locationId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            c.id AS categoryId,
            COALESCE(c.name, 'General') AS categoryName,
            SUM(si.quantity) AS unitsSold,
            COALESCE(SUM(si.unitPrice * si.quantity), 0) AS grossSalesAmount,
            COALESCE(SUM(si.discountAmount), 0) AS discountAmount,
            COALESCE(SUM(si.itemTotal), 0) AS netItemSalesAmount,
            COUNT(DISTINCT s.id) AS invoiceCount
        FROM SaleItem si
        JOIN si.sale s
        JOIN si.variant v
        JOIN v.product p
        LEFT JOIN p.category c
        WHERE si.tenantId = :tenantId
          AND s.tenantId = :tenantId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt < :endDate)
        GROUP BY c.id, c.name
        ORDER BY SUM(si.itemTotal) DESC
    """)
    List<CategoryContributionProjection> aggregateCategoryContribution(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            c.id AS categoryId,
            COALESCE(c.name, 'General') AS categoryName,
            SUM(si.quantity) AS unitsSold,
            COALESCE(SUM(si.unitPrice * si.quantity), 0) AS grossSalesAmount,
            COALESCE(SUM(si.discountAmount), 0) AS discountAmount,
            COALESCE(SUM(si.itemTotal), 0) AS netItemSalesAmount,
            COUNT(DISTINCT s.id) AS invoiceCount
        FROM SaleItem si
        JOIN si.sale s
        JOIN si.variant v
        JOIN v.product p
        LEFT JOIN p.category c
        WHERE si.tenantId = :tenantId
          AND s.tenantId = :tenantId
          AND s.locationId = :locationId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt < :endDate)
        GROUP BY c.id, c.name
        ORDER BY SUM(si.itemTotal) DESC
    """)
    List<CategoryContributionProjection> aggregateCategoryContributionByLocation(
            @Param("tenantId") String tenantId,
            @Param("locationId") Long locationId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            p.id AS productId,
            p.articleNumber AS articleNumber,
            p.name AS productName,
            b.id AS brandId,
            COALESCE(b.name, 'Unbranded') AS brandName,
            c.id AS categoryId,
            COALESCE(c.name, 'General') AS categoryName,
            SUM(si.quantity) AS unitsSold,
            COALESCE(SUM(si.unitPrice * si.quantity), 0) AS grossSalesAmount,
            COALESCE(SUM(si.discountAmount), 0) AS discountAmount,
            COALESCE(SUM(si.itemTotal), 0) AS netItemSalesAmount,
            COUNT(DISTINCT s.id) AS invoiceCount
        FROM SaleItem si
        JOIN si.sale s
        JOIN si.variant v
        JOIN v.product p
        LEFT JOIN p.brand b
        LEFT JOIN p.category c
        WHERE si.tenantId = :tenantId
          AND s.tenantId = :tenantId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt < :endDate)
        GROUP BY p.id, p.articleNumber, p.name, b.id, b.name, c.id, c.name
        ORDER BY SUM(si.itemTotal) DESC
    """)
    List<ArticleContributionProjection> aggregateArticleContribution(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT 
            p.id AS productId,
            p.articleNumber AS articleNumber,
            p.name AS productName,
            b.id AS brandId,
            COALESCE(b.name, 'Unbranded') AS brandName,
            c.id AS categoryId,
            COALESCE(c.name, 'General') AS categoryName,
            SUM(si.quantity) AS unitsSold,
            COALESCE(SUM(si.unitPrice * si.quantity), 0) AS grossSalesAmount,
            COALESCE(SUM(si.discountAmount), 0) AS discountAmount,
            COALESCE(SUM(si.itemTotal), 0) AS netItemSalesAmount,
            COUNT(DISTINCT s.id) AS invoiceCount
        FROM SaleItem si
        JOIN si.sale s
        JOIN si.variant v
        JOIN v.product p
        LEFT JOIN p.brand b
        LEFT JOIN p.category c
        WHERE si.tenantId = :tenantId
          AND s.tenantId = :tenantId
          AND s.locationId = :locationId
          AND UPPER(COALESCE(s.paymentStatus, '')) != 'CANCELLED'
          AND (cast(:startDate as java.time.Instant) IS NULL OR s.createdAt >= :startDate)
          AND (cast(:endDate as java.time.Instant) IS NULL OR s.createdAt < :endDate)
        GROUP BY p.id, p.articleNumber, p.name, b.id, b.name, c.id, c.name
        ORDER BY SUM(si.itemTotal) DESC
    """)
    List<ArticleContributionProjection> aggregateArticleContributionByLocation(
            @Param("tenantId") String tenantId,
            @Param("locationId") Long locationId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );
}

