package com.footwear.saas.modules.gst.repository;

import com.footwear.saas.modules.gst.entity.ShopGstSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ShopGstSettingRepository extends JpaRepository<ShopGstSetting, Long> {
    Optional<ShopGstSetting> findByTenantId(String tenantId);
    boolean existsByTenantIdAndIsGstEnabledTrue(String tenantId);
}
