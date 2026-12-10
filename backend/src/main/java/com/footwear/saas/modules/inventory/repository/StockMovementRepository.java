package com.footwear.saas.modules.inventory.repository;

import com.footwear.saas.modules.inventory.entity.StockMovement;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    @Query("""
        SELECT sm FROM StockMovement sm
        JOIN FETCH sm.variant v
        JOIN FETCH v.product p
        JOIN FETCH v.sizeSystem ss
        WHERE sm.tenantId = :tenantId
        ORDER BY sm.createdAt DESC
    """)
    Page<StockMovement> findAllByTenantIdWithDetails(@Param("tenantId") String tenantId, Pageable pageable);

    List<StockMovement> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    List<StockMovement> findByTenantId(String tenantId);

    @Query("""
        SELECT sm FROM StockMovement sm
        JOIN FETCH sm.variant v
        JOIN FETCH v.product p
        JOIN FETCH v.sizeSystem ss
        WHERE sm.tenantId = :tenantId AND sm.variant.id = :variantId
        ORDER BY sm.createdAt DESC
    """)
    List<StockMovement> findAllByTenantIdAndVariantIdWithDetails(
            @Param("tenantId") String tenantId,
            @Param("variantId") Long variantId
    );

    boolean existsByTenantIdAndVariantIdAndMovementType(String tenantId, Long variantId, String movementType);

    boolean existsByTenantIdAndLocationIdAndVariantIdAndMovementType(String tenantId, Long locationId, Long variantId, String movementType);
}

