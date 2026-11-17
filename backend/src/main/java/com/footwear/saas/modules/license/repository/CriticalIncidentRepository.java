package com.footwear.saas.modules.license.repository;

import com.footwear.saas.modules.license.entity.CriticalIncident;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface CriticalIncidentRepository extends JpaRepository<CriticalIncident, Long> {

    Optional<CriticalIncident> findByIncidentCode(String incidentCode);

    List<CriticalIncident> findByStatusOrderByReportedAtDesc(String status);

    List<CriticalIncident> findByStatusNotAndSlaDeadlineBefore(String status, Instant deadline);

    List<CriticalIncident> findAllByOrderByReportedAtDesc();
}

