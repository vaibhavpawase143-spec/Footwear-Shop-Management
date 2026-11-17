package com.footwear.saas.modules.gst.repository;

import com.footwear.saas.modules.gst.entity.GstAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GstAuditLogRepository extends JpaRepository<GstAuditLog, Long> {
    List<GstAuditLog> findByTenantIdOrderByCreatedAtDesc(String tenantId);
    List<GstAuditLog> findByTenantIdAndEntityTypeOrderByCreatedAtDesc(String tenantId, String entityType);
}
