package com.footwear.saas.modules.gst.repository;

import com.footwear.saas.modules.gst.entity.GstCategorySetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GstCategorySettingRepository extends JpaRepository<GstCategorySetting, Long> {
    Optional<GstCategorySetting> findByTenantIdAndCategoryId(String tenantId, Long categoryId);
    List<GstCategorySetting> findByTenantId(String tenantId);
}
