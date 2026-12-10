package com.footwear.saas.modules.inventory.repository;

import com.footwear.saas.modules.inventory.entity.Inventory;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface InventoryRepository extends JpaRepository<Inventory, Long> {

    Optional<Inventory> findByTenantIdAndVariantId(String tenantId, Long variantId);

    Optional<Inventory> findByTenantIdAndLocationIdAndVariantId(String tenantId, Long locationId, Long variantId);

    List<Inventory> findByTenantId(String tenantId);

    List<Inventory> findByTenantIdAndLocationId(String tenantId, Long locationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Inventory i WHERE i.tenantId = :tenantId AND i.variant.id = :variantId")
    Optional<Inventory> findByTenantIdAndVariantIdWithLock(
            @Param("tenantId") String tenantId,
            @Param("variantId") Long variantId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Inventory i WHERE i.tenantId = :tenantId AND i.locationId = :locationId AND i.variant.id = :variantId")
    Optional<Inventory> findByTenantIdAndLocationIdAndVariantIdWithLock(
            @Param("tenantId") String tenantId,
            @Param("locationId") Long locationId,
            @Param("variantId") Long variantId
    );

    @Query("""
        SELECT i FROM Inventory i
        JOIN FETCH i.variant v
        JOIN FETCH v.product p
        JOIN FETCH p.brand b
        JOIN FETCH v.sizeSystem ss
        WHERE i.tenantId = :tenantId
    """)
    Page<Inventory> findAllByTenantIdWithDetails(@Param("tenantId") String tenantId, Pageable pageable);

    @Query("""
        SELECT i FROM Inventory i
        JOIN FETCH i.variant v
        JOIN FETCH v.product p
        JOIN FETCH p.brand b
        JOIN FETCH v.sizeSystem ss
        WHERE i.tenantId = :tenantId AND i.locationId = :locationId
    """)
    Page<Inventory> findAllByTenantIdAndLocationIdWithDetails(
            @Param("tenantId") String tenantId,
            @Param("locationId") Long locationId,
            Pageable pageable
    );

    @Query("""
        SELECT i FROM Inventory i
        JOIN FETCH i.variant v
        JOIN FETCH v.product p
        JOIN FETCH p.brand b
        JOIN FETCH v.sizeSystem ss
        WHERE i.tenantId = :tenantId AND p.id = :productId
        ORDER BY v.sizeValue ASC, v.color ASC
    """)
    List<Inventory> findAllByTenantIdAndProductId(@Param("tenantId") String tenantId, @Param("productId") Long productId);

    @Query("""
        SELECT i FROM Inventory i
        JOIN FETCH i.variant v
        JOIN FETCH v.product p
        JOIN FETCH p.brand b
        JOIN FETCH v.sizeSystem ss
        WHERE i.tenantId = :tenantId 
          AND i.quantity > 0 
          AND i.quantity <= COALESCE(i.lowStockThreshold, :defaultThreshold)
        ORDER BY i.quantity ASC
    """)
    List<Inventory> findLowStock(
            @Param("tenantId") String tenantId,
            @Param("defaultThreshold") int defaultThreshold
    );

    @Query("""
        SELECT i FROM Inventory i
        JOIN FETCH i.variant v
        JOIN FETCH v.product p
        JOIN FETCH p.brand b
        JOIN FETCH v.sizeSystem ss
        WHERE i.tenantId = :tenantId AND i.quantity = 0
        ORDER BY p.name ASC, v.sizeValue ASC
    """)
    List<Inventory> findOutOfStock(@Param("tenantId") String tenantId);

    @Query("""
        SELECT i FROM Inventory i
        JOIN FETCH i.variant v
        JOIN FETCH v.product p
        JOIN FETCH p.brand b
        JOIN FETCH v.sizeSystem ss
        WHERE i.tenantId = :tenantId
          AND i.locationId = :locationId
          AND i.quantity > 0
          AND i.quantity <= COALESCE(i.lowStockThreshold, :defaultThreshold)
        ORDER BY i.quantity ASC
    """)
    List<Inventory> findLowStockByLocation(
            @Param("tenantId") String tenantId,
            @Param("locationId") Long locationId,
            @Param("defaultThreshold") int defaultThreshold
    );

    @Query("""
        SELECT i FROM Inventory i
        JOIN FETCH i.variant v
        JOIN FETCH v.product p
        JOIN FETCH p.brand b
        JOIN FETCH v.sizeSystem ss
        WHERE i.tenantId = :tenantId AND i.locationId = :locationId AND i.quantity = 0
        ORDER BY p.name ASC, v.sizeValue ASC
    """)
    List<Inventory> findOutOfStockByLocation(@Param("tenantId") String tenantId, @Param("locationId") Long locationId);

    long countByTenantId(String tenantId);

    long countByTenantIdAndQuantity(String tenantId, int quantity);

    @Query("SELECT COUNT(i) FROM Inventory i WHERE i.tenantId = :tenantId AND i.quantity > 0 AND i.quantity <= COALESCE(i.lowStockThreshold, :defaultThreshold)")
    long countLowStock(@Param("tenantId") String tenantId, @Param("defaultThreshold") int defaultThreshold);

    @Query("SELECT COALESCE(SUM(i.quantity), 0) FROM Inventory i WHERE i.tenantId = :tenantId")
    long sumTotalStockUnits(@Param("tenantId") String tenantId);

    @Query("SELECT COALESCE(SUM(i.quantity * v.sellingPrice), 0) FROM Inventory i JOIN i.variant v WHERE i.tenantId = :tenantId")
    BigDecimal calculateTotalStockValuation(@Param("tenantId") String tenantId);

    @Query("SELECT COALESCE(SUM(i.quantity * v.mrp), 0) FROM Inventory i JOIN i.variant v WHERE i.tenantId = :tenantId")
    BigDecimal calculateTotalMrpValuation(@Param("tenantId") String tenantId);

    long countByTenantIdAndLocationId(String tenantId, Long locationId);

    long countByTenantIdAndLocationIdAndQuantity(String tenantId, Long locationId, int quantity);

    @Query("SELECT COUNT(i) FROM Inventory i WHERE i.tenantId = :tenantId AND i.locationId = :locationId AND i.quantity > 0 AND i.quantity <= COALESCE(i.lowStockThreshold, :defaultThreshold)")
    long countLowStockByLocation(@Param("tenantId") String tenantId, @Param("locationId") Long locationId, @Param("defaultThreshold") int defaultThreshold);

    @Query("SELECT COALESCE(SUM(i.quantity), 0) FROM Inventory i WHERE i.tenantId = :tenantId AND i.locationId = :locationId")
    long sumTotalStockUnitsByLocation(@Param("tenantId") String tenantId, @Param("locationId") Long locationId);

    @Query("SELECT COALESCE(SUM(i.quantity * v.sellingPrice), 0) FROM Inventory i JOIN i.variant v WHERE i.tenantId = :tenantId AND i.locationId = :locationId")
    BigDecimal calculateTotalStockValuationByLocation(@Param("tenantId") String tenantId, @Param("locationId") Long locationId);

    @Query("SELECT COALESCE(SUM(i.quantity * v.mrp), 0) FROM Inventory i JOIN i.variant v WHERE i.tenantId = :tenantId AND i.locationId = :locationId")
    BigDecimal calculateTotalMrpValuationByLocation(@Param("tenantId") String tenantId, @Param("locationId") Long locationId);

    interface VelocityInventoryProjection {
        Long getVariantId();
        Long getProductId();
        String getSku();
        String getProductName();
        String getArticleNumber();
        String getBrandName();
        String getSizeValue();
        String getColor();
        Integer getQuantity();
        @Query("SELECT COALESCE(SUM(i.quantity), 0) FROM Inventory i WHERE i.tenantId = :tenantId AND i.variant.id = :variantId")
    long sumTotalStockUnitsForVariant(@Param("tenantId") String tenantId, @Param("variantId") Long variantId);

    @Query("SELECT COALESCE(SUM(i.quantity * COALESCE(v.avgUnitCost, 0)), 0) FROM Inventory i JOIN i.variant v WHERE i.tenantId = :tenantId")
    java.math.BigDecimal calculateCostValuation(@Param("tenantId") String tenantId);

    @Query("SELECT COALESCE(SUM(i.quantity * COALESCE(v.avgUnitCost, 0)), 0) FROM Inventory i JOIN i.variant v WHERE i.tenantId = :tenantId AND i.locationId = :locationId")
    java.math.BigDecimal calculateCostValuationByLocation(@Param("tenantId") String tenantId, @Param("locationId") Long locationId);
}

    @Query("""
        SELECT v.id AS variantId, p.id AS productId, v.sku AS sku, p.name AS productName,
               p.articleNumber AS articleNumber, b.name AS brandName, v.sizeValue AS sizeValue,
               v.color AS color, i.quantity AS quantity
        FROM Inventory i
        JOIN i.variant v
        JOIN v.product p
        LEFT JOIN p.brand b
        WHERE i.tenantId = :tenantId
    """)
    List<VelocityInventoryProjection> findVelocityInventoryProjections(@Param("tenantId") String tenantId);
    @Query("SELECT COALESCE(SUM(i.quantity), 0) FROM Inventory i WHERE i.tenantId = :tenantId AND i.variant.id = :variantId")
    long sumTotalStockUnitsForVariant(@Param("tenantId") String tenantId, @Param("variantId") Long variantId);

    @Query("SELECT COALESCE(SUM(i.quantity * COALESCE(v.avgUnitCost, 0)), 0) FROM Inventory i JOIN i.variant v WHERE i.tenantId = :tenantId")
    java.math.BigDecimal calculateCostValuation(@Param("tenantId") String tenantId);

    @Query("SELECT COALESCE(SUM(i.quantity * COALESCE(v.avgUnitCost, 0)), 0) FROM Inventory i JOIN i.variant v WHERE i.tenantId = :tenantId AND i.locationId = :locationId")
    java.math.BigDecimal calculateCostValuationByLocation(@Param("tenantId") String tenantId, @Param("locationId") Long locationId);
}

