package com.footwear.saas.modules.license.repository;

import com.footwear.saas.modules.license.entity.PlatformPaymentConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PlatformPaymentConfigRepository extends JpaRepository<PlatformPaymentConfig, Long> {

    Optional<PlatformPaymentConfig> findFirstByIsActiveTrueOrderByIdDesc();
}

