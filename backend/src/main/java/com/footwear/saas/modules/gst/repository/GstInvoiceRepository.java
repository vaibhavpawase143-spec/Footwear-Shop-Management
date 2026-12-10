package com.footwear.saas.modules.gst.repository;

import com.footwear.saas.modules.gst.entity.GstInvoice;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface GstInvoiceRepository extends JpaRepository<GstInvoice, Long> {

    Optional<GstInvoice> findByIdAndTenantId(Long id, String tenantId);
    Optional<GstInvoice> findByTenantIdAndInvoiceNumber(String tenantId, String invoiceNumber);
    Optional<GstInvoice> findByTenantIdAndSaleId(String tenantId, Long saleId);

    List<GstInvoice> findByTenantIdOrderByCreatedAtDesc(String tenantId);
    Page<GstInvoice> findByTenantIdOrderByCreatedAtDesc(String tenantId, Pageable pageable);

    @Query("SELECT i FROM GstInvoice i WHERE i.tenantId = :tenantId AND i.createdAt BETWEEN :startDate AND :endDate ORDER BY i.createdAt DESC")
    List<GstInvoice> findByTenantIdAndDateRange(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("SELECT i FROM GstInvoice i WHERE i.tenantId = :tenantId AND i.financialYear = :financialYear ORDER BY i.createdAt DESC")
    List<GstInvoice> findByTenantIdAndFinancialYear(
            @Param("tenantId") String tenantId,
            @Param("financialYear") String financialYear
    );
}
