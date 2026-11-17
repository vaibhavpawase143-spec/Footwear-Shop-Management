package com.footwear.saas.modules.gst.repository;

import com.footwear.saas.modules.gst.entity.PurchaseGstEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface PurchaseGstEntryRepository extends JpaRepository<PurchaseGstEntry, Long> {

    List<PurchaseGstEntry> findByTenantIdOrderBySupplierInvoiceDateDesc(String tenantId);

    Optional<PurchaseGstEntry> findByTenantIdAndSupplierGstinAndSupplierInvoiceNumber(
            String tenantId, String supplierGstin, String supplierInvoiceNumber
    );

    @Query("SELECT p FROM PurchaseGstEntry p WHERE p.tenantId = :tenantId AND p.supplierInvoiceDate BETWEEN :startDate AND :endDate ORDER BY p.supplierInvoiceDate DESC")
    List<PurchaseGstEntry> findByTenantIdAndDateRange(
            @Param("tenantId") String tenantId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Query("SELECT p FROM PurchaseGstEntry p WHERE p.tenantId = :tenantId AND p.itcEligibility = 'ELIGIBLE' AND p.supplierInvoiceDate BETWEEN :startDate AND :endDate")
    List<PurchaseGstEntry> findEligibleItcEntries(
            @Param("tenantId") String tenantId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );
}
