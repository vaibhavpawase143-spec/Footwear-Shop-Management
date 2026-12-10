package com.footwear.saas.modules.locations.repository;

import com.footwear.saas.modules.locations.entity.StockTransfer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StockTransferRepository extends JpaRepository<StockTransfer, Long> {
    List<StockTransfer> findByTenantIdOrderByCreatedAtDescIdDesc(String tenantId);
    Optional<StockTransfer> findByIdAndTenantId(Long id, String tenantId);
}
