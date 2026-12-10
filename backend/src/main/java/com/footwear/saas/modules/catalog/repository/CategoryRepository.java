package com.footwear.saas.modules.catalog.repository;

import com.footwear.saas.modules.catalog.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findAllByTenantIdAndParentIsNullOrderByNameAsc(String tenantId);

    default List<Category> findByTenantIdAndParentIsNullOrderByNameAsc(String tenantId) {
        return findAllByTenantIdAndParentIsNullOrderByNameAsc(tenantId);
    }

    Optional<Category> findByTenantIdAndNameIgnoreCaseAndParentIsNull(String tenantId, String name);

    Optional<Category> findByTenantIdAndNameIgnoreCaseAndParent(String tenantId, String name, Category parent);

    List<Category> findAllByTenantIdAndParentIdOrderByNameAsc(String tenantId, Long parentId);

    List<Category> findAllByTenantIdOrderByNameAsc(String tenantId);

    Optional<Category> findByIdAndTenantId(Long id, String tenantId);

    boolean existsByTenantIdAndCodeIgnoreCase(String tenantId, String code);

    boolean existsByTenantIdAndCodeIgnoreCaseAndIdNot(String tenantId, String code, Long id);

    boolean existsByTenantIdAndNameIgnoreCase(String tenantId, String name);

    boolean existsByTenantIdAndNameIgnoreCaseAndIdNot(String tenantId, String name, Long id);
}

