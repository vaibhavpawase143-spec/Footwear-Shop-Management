package com.footwear.saas.modules.pos.repository;

import com.footwear.saas.modules.pos.entity.SalePayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SalePaymentRepository extends JpaRepository<SalePayment, Long> {

    List<SalePayment> findAllBySaleIdAndTenantId(Long saleId, String tenantId);

    List<SalePayment> findByTenantId(String tenantId);
}

