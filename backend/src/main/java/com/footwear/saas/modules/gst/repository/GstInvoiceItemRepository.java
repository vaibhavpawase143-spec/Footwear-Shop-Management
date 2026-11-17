package com.footwear.saas.modules.gst.repository;

import com.footwear.saas.modules.gst.entity.GstInvoiceItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface GstInvoiceItemRepository extends JpaRepository<GstInvoiceItem, Long> {
    List<GstInvoiceItem> findByGstInvoiceId(Long gstInvoiceId);
    List<GstInvoiceItem> findByTenantId(String tenantId);
}
