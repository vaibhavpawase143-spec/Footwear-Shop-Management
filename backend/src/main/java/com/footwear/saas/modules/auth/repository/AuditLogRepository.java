package com.footwear.saas.modules.auth.repository;

import com.footwear.saas.modules.auth.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    List<AuditLog> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    Page<AuditLog> findByTenantId(String tenantId, Pageable pageable);

    List<AuditLog> findByUserIdOrderByCreatedAtDesc(Long userId);
}
