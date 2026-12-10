package com.footwear.saas.modules.purchase.repository;

import com.footwear.saas.modules.purchase.entity.GrnItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GrnItemRepository extends JpaRepository<GrnItem, Long> {
}
