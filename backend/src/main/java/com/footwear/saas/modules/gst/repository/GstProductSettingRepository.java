package com.footwear.saas.modules.gst.repository;

import com.footwear.saas.modules.gst.entity.GstProductSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GstProductSettingRepository extends JpaRepository<GstProductSetting, Long> {
    Optional<GstProductSetting> findByTenantIdAndProductId(String tenantId, Long productId);
    List<GstProductSetting> findByTenantId(String tenantId);
}
