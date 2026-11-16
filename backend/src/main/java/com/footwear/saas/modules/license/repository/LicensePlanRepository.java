package com.footwear.saas.modules.license.repository;

import com.footwear.saas.modules.license.entity.LicensePlan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LicensePlanRepository extends JpaRepository<LicensePlan, Long> {

    Optional<LicensePlan> findByPlanCode(String planCode);

    List<LicensePlan> findByIsActiveTrue();

    boolean existsByPlanCode(String planCode);
}

