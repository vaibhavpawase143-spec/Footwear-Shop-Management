package com.footwear.saas.modules.maintenance.repository;

import com.footwear.saas.modules.maintenance.entity.DataCleanupLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DataCleanupLogRepository extends JpaRepository<DataCleanupLog, Long> {

    List<DataCleanupLog> findByTenantIdOrderByCreatedAtDesc(String tenantId);
}
