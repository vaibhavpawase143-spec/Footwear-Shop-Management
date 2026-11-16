package com.footwear.saas.modules.tenant.repository;

import com.footwear.saas.modules.tenant.entity.TenantSettings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TenantSettingsRepository extends JpaRepository<TenantSettings, String> {
}

