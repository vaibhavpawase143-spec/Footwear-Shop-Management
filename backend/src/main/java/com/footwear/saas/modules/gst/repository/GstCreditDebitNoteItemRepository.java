package com.footwear.saas.modules.gst.repository;

import com.footwear.saas.modules.gst.entity.GstCreditDebitNoteItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GstCreditDebitNoteItemRepository extends JpaRepository<GstCreditDebitNoteItem, Long> {
    List<GstCreditDebitNoteItem> findByNoteId(Long noteId);
    List<GstCreditDebitNoteItem> findByNoteIdAndTenantId(Long noteId, String tenantId);
    List<GstCreditDebitNoteItem> findByTenantId(String tenantId);
}
