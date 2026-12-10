package com.footwear.saas.modules.locations.repository;

import com.footwear.saas.modules.locations.entity.Location;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LocationRepository extends JpaRepository<Location, Long> {
    List<Location> findByTenantIdOrderByIsDefaultDescIdAsc(String tenantId);
    List<Location> findByTenantIdAndIsActiveTrueOrderByIsDefaultDescIdAsc(String tenantId);
    Optional<Location> findByIdAndTenantId(Long id, String tenantId);
    Optional<Location> findByTenantIdAndIsDefaultTrue(String tenantId);
    boolean existsByTenantIdAndCodeIgnoreCase(String tenantId, String code);
}
