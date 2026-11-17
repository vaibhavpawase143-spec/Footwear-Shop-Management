package com.footwear.saas.modules.reports.repository;

import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StaffReportPermissionRepository extends JpaRepository<StaffReportPermission, Long> {

    Optional<StaffReportPermission> findByTenantIdAndUserId(String tenantId, Long userId);

    List<StaffReportPermission> findByTenantId(String tenantId);

    void deleteByTenantIdAndUserId(String tenantId, Long userId);
}
