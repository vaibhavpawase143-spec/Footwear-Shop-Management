package com.footwear.saas.modules.gst.repository;

import com.footwear.saas.modules.gst.entity.ShopGstHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ShopGstHistoryRepository extends JpaRepository<ShopGstHistory, Long> {
    List<ShopGstHistory> findByTenantIdOrderByCreatedAtDesc(String tenantId);
}
