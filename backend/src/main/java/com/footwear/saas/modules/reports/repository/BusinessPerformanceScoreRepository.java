package com.footwear.saas.modules.reports.repository;

import com.footwear.saas.modules.reports.entity.BusinessPerformanceScore;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface BusinessPerformanceScoreRepository extends JpaRepository<BusinessPerformanceScore, Long> {

    Optional<BusinessPerformanceScore> findByTenantIdAndScoreDate(String tenantId, LocalDate scoreDate);

    List<BusinessPerformanceScore> findByTenantIdOrderByScoreDateDesc(String tenantId);

    List<BusinessPerformanceScore> findByTenantIdAndScoreDateBetweenOrderByScoreDateAsc(
            String tenantId, LocalDate startDate, LocalDate endDate
    );

    Optional<BusinessPerformanceScore> findTopByTenantIdOrderByScoreDateDesc(String tenantId);
}
