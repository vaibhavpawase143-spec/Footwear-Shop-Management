package com.footwear.saas.modules.gst.repository;

import com.footwear.saas.modules.gst.entity.PurchaseGstItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PurchaseGstItemRepository extends JpaRepository<PurchaseGstItem, Long> {
    List<PurchaseGstItem> findByPurchaseEntryId(Long purchaseEntryId);
    List<PurchaseGstItem> findByTenantId(String tenantId);
}
