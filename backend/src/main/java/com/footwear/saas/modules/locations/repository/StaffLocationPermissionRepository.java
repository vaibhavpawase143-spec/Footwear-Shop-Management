package com.footwear.saas.modules.locations.repository;

import com.footwear.saas.modules.locations.entity.StaffLocationPermission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StaffLocationPermissionRepository extends JpaRepository<StaffLocationPermission, Long> {
    List<StaffLocationPermission> findByTenantId(String tenantId);
    List<StaffLocationPermission> findByTenantIdAndUserId(String tenantId, Long userId);
    Optional<StaffLocationPermission> findByTenantIdAndUserIdAndLocationId(String tenantId, Long userId, Long locationId);
    void deleteByTenantIdAndUserId(String tenantId, Long userId);
}
