package com.footwear.saas.modules.catalog.repository;

import com.footwear.saas.modules.catalog.entity.Brand;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface BrandRepository extends JpaRepository<Brand, Long> {

    List<Brand> findAllByTenantIdAndIsActiveTrueOrderByNameAsc(String tenantId);

    List<Brand> findByTenantIdOrderByNameAsc(String tenantId);

    Optional<Brand> findByTenantIdAndNameIgnoreCase(String tenantId, String name);

    Page<Brand> findAllByTenantIdOrderByNameAsc(String tenantId, Pageable pageable);

    Optional<Brand> findByIdAndTenantId(Long id, String tenantId);

    boolean existsByTenantIdAndNameIgnoreCase(String tenantId, String name);

    boolean existsByTenantIdAndCodeIgnoreCase(String tenantId, String code);

    boolean existsByTenantIdAndNameIgnoreCaseAndIdNot(String tenantId, String name, Long id);

    boolean existsByTenantIdAndCodeIgnoreCaseAndIdNot(String tenantId, String code, Long id);

    @Transactional
    void deleteAllByTenantId(String tenantId);
}
