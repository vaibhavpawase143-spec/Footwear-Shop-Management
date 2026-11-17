package com.footwear.saas.modules.returns.repository;

import com.footwear.saas.modules.returns.entity.ExchangeItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ExchangeItemRepository extends JpaRepository<ExchangeItem, Long> {

    List<ExchangeItem> findAllByProductReturnId(Long returnId);

    List<ExchangeItem> findByTenantId(String tenantId);
}

