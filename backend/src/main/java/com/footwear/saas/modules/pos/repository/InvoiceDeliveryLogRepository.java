package com.footwear.saas.modules.pos.repository;

import com.footwear.saas.modules.pos.entity.InvoiceDeliveryLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InvoiceDeliveryLogRepository extends JpaRepository<InvoiceDeliveryLog, Long> {

    List<InvoiceDeliveryLog> findByTenantIdAndSaleIdOrderByCreatedAtDesc(String tenantId, Long saleId);

    Page<InvoiceDeliveryLog> findByTenantIdOrderByCreatedAtDesc(String tenantId, Pageable pageable);
}
