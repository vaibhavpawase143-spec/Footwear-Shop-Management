package com.footwear.saas.modules.inventory.repository;

import com.footwear.saas.modules.inventory.entity.StockAdjustmentItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface StockAdjustmentItemRepository extends JpaRepository<StockAdjustmentItem, Long> {

    @Query("""
        SELECT sai FROM StockAdjustmentItem sai
        JOIN FETCH sai.variant v
        JOIN FETCH v.product p
        JOIN FETCH v.sizeSystem ss
        WHERE sai.adjustment.id = :adjustmentId AND sai.tenantId = :tenantId
    """)
    List<StockAdjustmentItem> findAllByAdjustmentIdAndTenantIdWithDetails(
            @Param("adjustmentId") Long adjustmentId,
            @Param("tenantId") String tenantId
    );
}

