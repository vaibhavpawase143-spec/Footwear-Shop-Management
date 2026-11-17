package com.footwear.saas.modules.pos.repository;

import com.footwear.saas.modules.pos.entity.SaleItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SaleItemRepository extends JpaRepository<SaleItem, Long> {

    List<SaleItem> findAllBySaleIdAndTenantId(Long saleId, String tenantId);

    List<SaleItem> findByTenantId(String tenantId);
}

