package com.footwear.saas.modules.returns.repository;

import com.footwear.saas.modules.returns.entity.ProductReturn;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ProductReturnRepository extends JpaRepository<ProductReturn, Long> {

    Optional<ProductReturn> findByIdAndTenantId(Long id, String tenantId);

    java.util.List<ProductReturn> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    default java.util.List<ProductReturn> findByTenantIdOrderByReturnDateDesc(String tenantId) {
        return findByTenantIdOrderByCreatedAtDesc(tenantId);
    }

    java.util.List<ProductReturn> findByTenantId(String tenantId);

    Optional<ProductReturn> findByTenantIdAndReturnNumber(String tenantId, String returnNumber);

    Optional<ProductReturn> findByTenantIdAndIdempotencyKey(String tenantId, String idempotencyKey);

    Page<ProductReturn> findAllByTenantId(String tenantId, Pageable pageable);

    @Query("""
        SELECT r FROM ProductReturn r
        WHERE r.tenantId = :tenantId
        AND (
            LOWER(r.returnNumber) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(r.originalSaleNumber) LIKE LOWER(CONCAT('%', :query, '%'))
            OR LOWER(r.customerName) LIKE LOWER(CONCAT('%', :query, '%'))
            OR r.customerPhone LIKE CONCAT('%', :query, '%')
        )
    """)
    Page<ProductReturn> searchReturns(
            @Param("tenantId") String tenantId,
            @Param("query") String query,
            Pageable pageable
    );
}

