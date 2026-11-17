package com.footwear.saas.modules.catalog.repository;

import com.footwear.saas.modules.catalog.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long>, JpaSpecificationExecutor<Product> {

    Optional<Product> findByIdAndTenantId(Long id, String tenantId);

    java.util.List<Product> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    Optional<Product> findByTenantIdAndArticleNumber(String tenantId, String articleNumber);

    @Query("""
        SELECT p FROM Product p
        JOIN FETCH p.brand b
        JOIN FETCH p.category c
        LEFT JOIN FETCH p.subcategory sc
        WHERE p.id = :id AND p.tenantId = :tenantId
    """)
    Optional<Product> findByIdAndTenantIdWithAssociations(@Param("id") Long id, @Param("tenantId") String tenantId);

    boolean existsByTenantIdAndArticleNumberIgnoreCase(String tenantId, String articleNumber);

    boolean existsByTenantIdAndArticleNumberIgnoreCaseAndIdNot(String tenantId, String articleNumber, Long id);

    long countByTenantId(String tenantId);
}

