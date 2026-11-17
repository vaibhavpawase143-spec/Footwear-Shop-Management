package com.footwear.saas.modules.gst.repository;

import com.footwear.saas.modules.gst.entity.StaffGstPermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface StaffGstPermissionRepository extends JpaRepository<StaffGstPermission, Long> {
    Optional<StaffGstPermission> findByTenantIdAndUserId(String tenantId, Long userId);
}
