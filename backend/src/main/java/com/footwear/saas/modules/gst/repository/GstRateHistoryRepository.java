package com.footwear.saas.modules.gst.repository;

import com.footwear.saas.modules.gst.entity.GstRateHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GstRateHistoryRepository extends JpaRepository<GstRateHistory, Long> {
    List<GstRateHistory> findByTenantIdOrderByCreatedAtDesc(String tenantId);
}
