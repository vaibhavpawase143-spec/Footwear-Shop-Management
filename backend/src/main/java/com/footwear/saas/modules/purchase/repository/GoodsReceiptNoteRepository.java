package com.footwear.saas.modules.purchase.repository;

import com.footwear.saas.modules.purchase.entity.GoodsReceiptNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GoodsReceiptNoteRepository extends JpaRepository<GoodsReceiptNote, Long> {
    List<GoodsReceiptNote> findByTenantIdOrderByCreatedAtDesc(String tenantId);
    List<GoodsReceiptNote> findByTenantIdAndLocationIdOrderByCreatedAtDesc(String tenantId, Long locationId);
    Optional<GoodsReceiptNote> findByIdAndTenantId(Long id, String tenantId);
    long countByTenantId(String tenantId);
}
