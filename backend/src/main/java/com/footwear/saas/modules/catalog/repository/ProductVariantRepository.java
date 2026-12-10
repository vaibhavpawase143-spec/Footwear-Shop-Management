package com.footwear.saas.modules.catalog.repository;

import com.footwear.saas.modules.catalog.entity.ProductVariant;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductVariantRepository extends JpaRepository<ProductVariant, Long> {

    @Query("""
        SELECT pv FROM ProductVariant pv
        JOIN FETCH pv.sizeSystem ss
        LEFT JOIN FETCH pv.size s
        WHERE pv.product.id = :productId AND pv.tenantId = :tenantId
        ORDER BY ss.code ASC, pv.sizeValue ASC, pv.color ASC
    """)
    List<ProductVariant> findAllByProductIdAndTenantId(
            @Param("productId") Long productId,
            @Param("tenantId") String tenantId
    );

    Optional<ProductVariant> findByIdAndTenantId(Long id, String tenantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT pv FROM ProductVariant pv WHERE pv.id = :id AND pv.tenantId = :tenantId")
    Optional<ProductVariant> findByIdAndTenantIdWithLock(@Param("id") Long id, @Param("tenantId") String tenantId);

    java.util.List<ProductVariant> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    default Optional<ProductVariant> findByTenantIdAndSku(String tenantId, String sku) {
        return findByTenantIdAndSkuIgnoreCase(tenantId, sku);
    }

    @Query("""
        SELECT pv FROM ProductVariant pv
        JOIN FETCH pv.product p
        JOIN FETCH p.brand b
        JOIN FETCH pv.sizeSystem ss
        LEFT JOIN FETCH pv.size s
        WHERE pv.id = :id AND pv.tenantId = :tenantId
    """)
    Optional<ProductVariant> findByIdAndTenantIdWithDetails(
            @Param("id") Long id,
            @Param("tenantId") String tenantId
    );

    @Query("""
        SELECT pv FROM ProductVariant pv
        JOIN FETCH pv.product p
        JOIN FETCH p.brand b
        JOIN FETCH pv.sizeSystem ss
        WHERE pv.tenantId = :tenantId
          AND pv.status = 'ACTIVE'
          AND p.status = 'ACTIVE'
          AND (
            LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(p.articleNumber) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(b.name) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(pv.sku) LIKE LOWER(CONCAT('%', :search, '%'))
            OR LOWER(pv.barcode) LIKE LOWER(CONCAT('%', :search, '%'))
          )
        ORDER BY p.name ASC, pv.sizeValue ASC
    """)
    List<ProductVariant> searchActiveVariantsForPos(
            @Param("tenantId") String tenantId,
            @Param("search") String search,
            org.springframework.data.domain.Pageable pageable
    );

    @Query("""
        SELECT pv FROM ProductVariant pv
        JOIN FETCH pv.product p
        JOIN FETCH p.brand b
        JOIN FETCH p.category c
        JOIN FETCH pv.sizeSystem ss
        LEFT JOIN FETCH pv.size s
        WHERE pv.tenantId = :tenantId AND UPPER(pv.sku) = UPPER(:sku)
    """)
    Optional<ProductVariant> findByTenantIdAndSkuIgnoreCase(
            @Param("tenantId") String tenantId,
            @Param("sku") String sku
    );

    @Query("""
        SELECT pv FROM ProductVariant pv
        JOIN FETCH pv.product p
        JOIN FETCH p.brand b
        JOIN FETCH p.category c
        JOIN FETCH pv.sizeSystem ss
        LEFT JOIN FETCH pv.size s
        WHERE pv.tenantId = :tenantId AND UPPER(pv.barcode) = UPPER(:barcode)
    """)
    Optional<ProductVariant> findByTenantIdAndBarcodeIgnoreCase(
            @Param("tenantId") String tenantId,
            @Param("barcode") String barcode
    );

    boolean existsByTenantIdAndSkuIgnoreCase(String tenantId, String sku);

    boolean existsByTenantIdAndBarcodeIgnoreCase(String tenantId, String barcode);

    boolean existsByTenantIdAndSkuIgnoreCaseAndIdNot(String tenantId, String sku, Long id);

    boolean existsByTenantIdAndBarcodeIgnoreCaseAndIdNot(String tenantId, String barcode, Long id);

    boolean existsByTenantIdAndProductIdAndSizeValueIgnoreCaseAndColorIgnoreCase(
            String tenantId, Long productId, String sizeValue, String color
    );

    boolean existsByTenantIdAndProductIdAndSizeValueIgnoreCaseAndColorIgnoreCaseAndIdNot(
            String tenantId, Long productId, String sizeValue, String color, Long id
    );

    long countByTenantId(String tenantId);

    long countByProductIdAndTenantId(Long productId, String tenantId);

    @Query("""
        SELECT pv.product.id, COUNT(pv)
        FROM ProductVariant pv
        WHERE pv.product.id IN :productIds AND pv.tenantId = :tenantId
        GROUP BY pv.product.id
    """)
    List<Object[]> countVariantsByProductIdsAndTenantId(
            @Param("productIds") List<Long> productIds,
            @Param("tenantId") String tenantId
    );

    @Query(value = """
        SELECT 
            (SELECT COUNT(*) FROM inventory WHERE variant_id = :variantId AND tenant_id = :tenantId) +
            (SELECT COUNT(*) FROM stock_movements WHERE variant_id = :variantId AND tenant_id = :tenantId) +
            (SELECT COUNT(*) FROM sale_items WHERE variant_id = :variantId AND tenant_id = :tenantId) +
            (SELECT COUNT(*) FROM return_items WHERE returned_variant_id = :variantId AND tenant_id = :tenantId) +
            (SELECT COUNT(*) FROM exchange_items WHERE replacement_variant_id = :variantId AND tenant_id = :tenantId)
    """, nativeQuery = true)
    long countBusinessDependenciesForVariant(
            @Param("variantId") Long variantId,
            @Param("tenantId") String tenantId
    );

    @Query(value = """
        SELECT 
            (SELECT COUNT(*) FROM inventory i JOIN product_variants pv ON i.variant_id = pv.id WHERE pv.product_id = :productId AND i.tenant_id = :tenantId) +
            (SELECT COUNT(*) FROM stock_movements sm JOIN product_variants pv ON sm.variant_id = pv.id WHERE pv.product_id = :productId AND sm.tenant_id = :tenantId) +
            (SELECT COUNT(*) FROM sale_items si JOIN product_variants pv ON si.variant_id = pv.id WHERE pv.product_id = :productId AND si.tenant_id = :tenantId) +
            (SELECT COUNT(*) FROM return_items ri JOIN product_variants pv ON ri.returned_variant_id = pv.id WHERE pv.product_id = :productId AND ri.tenant_id = :tenantId) +
            (SELECT COUNT(*) FROM exchange_items ei JOIN product_variants pv ON ei.replacement_variant_id = pv.id WHERE pv.product_id = :productId AND ei.tenant_id = :tenantId)
    """, nativeQuery = true)
    long countBusinessDependenciesForProduct(
            @Param("productId") Long productId,
            @Param("tenantId") String tenantId
    );
}

