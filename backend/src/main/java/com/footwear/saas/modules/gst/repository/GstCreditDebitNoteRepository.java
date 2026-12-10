package com.footwear.saas.modules.gst.repository;

import com.footwear.saas.modules.gst.entity.GstCreditDebitNote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface GstCreditDebitNoteRepository extends JpaRepository<GstCreditDebitNote, Long> {

    Optional<GstCreditDebitNote> findByIdAndTenantId(Long id, String tenantId);

    Optional<GstCreditDebitNote> findByTenantIdAndNoteNumber(String tenantId, String noteNumber);

    List<GstCreditDebitNote> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    @Query("SELECT n FROM GstCreditDebitNote n WHERE n.tenantId = :tenantId AND n.originalGstInvoice.id = :originalInvoiceId")
    List<GstCreditDebitNote> findByTenantIdAndOriginalInvoiceId(@Param("tenantId") String tenantId, @Param("originalInvoiceId") Long originalInvoiceId);

    @Query("SELECT n FROM GstCreditDebitNote n WHERE n.tenantId = :tenantId AND n.createdAt BETWEEN :startDate AND :endDate ORDER BY n.createdAt DESC")
    List<GstCreditDebitNote> findByTenantIdAndDateRange(
            @Param("tenantId") String tenantId,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate
    );

    @Query("SELECT n FROM GstCreditDebitNote n WHERE n.tenantId = :tenantId AND n.financialYear = :financialYear ORDER BY n.createdAt DESC")
    List<GstCreditDebitNote> findByTenantIdAndFinancialYear(
            @Param("tenantId") String tenantId,
            @Param("financialYear") String financialYear
    );
}
