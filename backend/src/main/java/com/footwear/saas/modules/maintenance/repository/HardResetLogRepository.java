package com.footwear.saas.modules.maintenance.repository;

import com.footwear.saas.modules.maintenance.entity.HardResetLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface HardResetLogRepository extends JpaRepository<HardResetLog, Long> {

    List<HardResetLog> findByTenantIdOrderByCreatedAtDesc(String tenantId);
}
