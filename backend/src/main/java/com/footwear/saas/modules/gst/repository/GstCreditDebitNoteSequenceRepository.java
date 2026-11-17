package com.footwear.saas.modules.gst.repository;

import com.footwear.saas.modules.gst.entity.GstCreditDebitNoteSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface GstCreditDebitNoteSequenceRepository extends JpaRepository<GstCreditDebitNoteSequence, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM GstCreditDebitNoteSequence s WHERE s.tenantId = :tenantId AND s.noteType = :noteType AND s.financialYear = :financialYear")
    Optional<GstCreditDebitNoteSequence> findByTenantIdAndTypeAndFyWithLock(
            @Param("tenantId") String tenantId,
            @Param("noteType") String noteType,
            @Param("financialYear") String financialYear
    );

    Optional<GstCreditDebitNoteSequence> findByTenantIdAndNoteTypeAndFinancialYear(String tenantId, String noteType, String financialYear);
}
