package com.footwear.saas.modules.license.repository;

import com.footwear.saas.modules.license.entity.IncidentEvidence;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IncidentEvidenceRepository extends JpaRepository<IncidentEvidence, Long> {

    List<IncidentEvidence> findByIncidentId(Long incidentId);

    long countByIncidentId(Long incidentId);
}

