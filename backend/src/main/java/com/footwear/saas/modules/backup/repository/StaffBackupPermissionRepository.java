package com.footwear.saas.modules.backup.repository;

import com.footwear.saas.modules.backup.entity.StaffBackupPermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StaffBackupPermissionRepository extends JpaRepository<StaffBackupPermission, Long> {

    Optional<StaffBackupPermission> findByTenantIdAndUserId(String tenantId, Long userId);

    List<StaffBackupPermission> findByTenantId(String tenantId);

    void deleteByTenantIdAndUserId(String tenantId, Long userId);
}
