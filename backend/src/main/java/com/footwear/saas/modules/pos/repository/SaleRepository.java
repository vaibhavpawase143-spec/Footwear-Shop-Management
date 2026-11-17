package com.footwear.saas.modules.pos.repository;

import com.footwear.saas.modules.pos.entity.Sale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface SaleRepository extends JpaRepository<Sale, Long> {

    List<Sale> findByTenantId(String tenantId);

    List<Sale> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    Optional<Sale> findByIdAndTenantId(Long id, String tenantId);

    Optional<Sale> findByTenantIdAndSaleNumber(String tenantId, String saleNumber);

    Optional<Sale> findByTenantIdAndIdempotencyKey(String tenantId, String idempotencyKey);

    Optional<Sale> findByPublicAccessToken(String publicAccessToken);

    @Query("""
        SELECT s FROM Sale s
        WHERE s.id = :id AND s.tenantId = :tenantId
    """)
    Optional<Sale> findByIdAndTenantIdWithDetails(@Param("id") Long id, @Param("tenantId") String tenantId);

    @Query("""
        SELECT s FROM Sale s
        WHERE s.tenantId = :tenantId
          AND (:search IS NULL OR LOWER(s.saleNumber) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(s.customerPhone) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(s.customerName) LIKE LOWER(CONCAT('%', :search, '%')))
          AND (:startDate IS NULL OR s.createdAt >= :startDate)
          AND (:endDate IS NULL OR s.createdAt <= :endDate)
        ORDER BY s.createdAt DESC
    """)
    Page<Sale> searchSales(
            @Param("tenantId") String tenantId,
            @Param("search") String search,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate,
            Pageable pageable
    );

    @Query("""
        SELECT COALESCE(SUM(s.grandTotal), 0) FROM Sale s
        WHERE s.tenantId = :tenantId AND s.createdAt >= :startDate AND s.createdAt <= :endDate
    """)
    BigDecimal calculateSalesTotalForPeriod(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT COUNT(s) FROM Sale s
        WHERE s.tenantId = :tenantId AND s.createdAt >= :startDate AND s.createdAt <= :endDate
    """)
    long countSalesForPeriod(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("""
        SELECT COALESCE(SUM(p.amount), 0) FROM SalePayment p
        WHERE p.tenantId = :tenantId AND p.paymentMethod = :method
          AND p.createdAt >= :startDate AND p.createdAt <= :endDate
    """)
    BigDecimal calculatePaymentTotalByMethod(
            @Param("tenantId") String tenantId,
            @Param("method") String method,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );
}

