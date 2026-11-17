package com.footwear.saas.modules.returns.repository;

import com.footwear.saas.modules.returns.entity.ReturnItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReturnItemRepository extends JpaRepository<ReturnItem, Long> {

    @Query("SELECT COALESCE(SUM(ri.quantity), 0) FROM ReturnItem ri WHERE ri.tenantId = :tenantId AND ri.saleItem.id = :saleItemId")
    Integer sumReturnedQuantityBySaleItemId(@Param("tenantId") String tenantId, @Param("saleItemId") Long saleItemId);

    List<ReturnItem> findAllByProductReturnId(Long returnId);

    List<ReturnItem> findByTenantId(String tenantId);
}

