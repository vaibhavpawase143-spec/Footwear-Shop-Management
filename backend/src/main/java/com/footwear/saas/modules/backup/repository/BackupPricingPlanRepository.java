package com.footwear.saas.modules.backup.repository;

import com.footwear.saas.modules.backup.entity.BackupPricingPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BackupPricingPlanRepository extends JpaRepository<BackupPricingPlan, Long> {

    Optional<BackupPricingPlan> findByPlanCode(String planCode);

    List<BackupPricingPlan> findByIsActiveTrueOrderByPriceInrAsc();
}
