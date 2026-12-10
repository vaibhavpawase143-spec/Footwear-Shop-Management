package com.footwear.saas.modules.reports.repository;

import com.footwear.saas.modules.reports.entity.ScheduledReport;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface ScheduledReportRepository extends JpaRepository<ScheduledReport, Long> {

    @EntityGraph(attributePaths = {"report"})
    List<ScheduledReport> findByTenantIdOrderByCreatedAtDesc(String tenantId);

    @EntityGraph(attributePaths = {"report"})
    Optional<ScheduledReport> findByIdAndTenantId(Long id, String tenantId);

    List<ScheduledReport> findByIsActiveTrueAndNextRunAtLessThanEqual(Instant cutoffTime);
}
