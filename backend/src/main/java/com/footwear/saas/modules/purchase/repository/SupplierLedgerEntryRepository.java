package com.footwear.saas.modules.purchase.repository;

import com.footwear.saas.modules.purchase.entity.SupplierLedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SupplierLedgerEntryRepository extends JpaRepository<SupplierLedgerEntry, Long> {
    List<SupplierLedgerEntry> findByTenantIdAndSupplierIdOrderByCreatedAtDesc(String tenantId, Long supplierId);
    List<SupplierLedgerEntry> findByTenantIdAndEntryTypeOrderByCreatedAtDesc(String tenantId, String entryType);
}
