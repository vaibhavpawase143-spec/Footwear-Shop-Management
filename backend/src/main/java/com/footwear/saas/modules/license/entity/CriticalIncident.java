package com.footwear.saas.modules.license.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "critical_incidents")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CriticalIncident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "incident_code", length = 50, nullable = false, unique = true)
    private String incidentCode;

    @Column(name = "severity", length = 10, nullable = false)
    private String severity; // P1, P2, P3, P4

    @Column(name = "title", length = 255, nullable = false)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT", nullable = false)
    private String description;

    @Column(name = "status", length = 20, nullable = false)
    @Builder.Default
    private String status = "OPEN"; // OPEN, IN_PROGRESS, RESOLVED, SLA_BREACHED

    @Column(name = "affected_tenants", columnDefinition = "TEXT")
    private String affectedTenants;

    @Column(name = "root_cause_analysis", columnDefinition = "TEXT")
    private String rootCauseAnalysis;

    @Column(name = "solution", columnDefinition = "TEXT")
    private String solution;

    @Column(name = "technical_changes", columnDefinition = "TEXT")
    private String technicalChanges;

    @Column(name = "testing_evidence", columnDefinition = "TEXT")
    private String testingEvidence;

    @Column(name = "rollback_details", columnDefinition = "TEXT")
    private String rollbackDetails;

    @Column(name = "reported_by", length = 100, nullable = false)
    private String reportedBy;

    @Column(name = "assigned_to", length = 100)
    private String assignedTo;

    @Column(name = "resolved_by", length = 100)
    private String resolvedBy;

    @Column(name = "resolution_approved_by", length = 100)
    private String resolutionApprovedBy;

    @Column(name = "sla_deadline", nullable = false)
    private Instant slaDeadline;

    @Column(name = "escalated_at")
    private Instant escalatedAt;

    @Column(name = "reported_at", nullable = false)
    @Builder.Default
    private Instant reportedAt = Instant.now();

    @Column(name = "resolved_at")
    private Instant resolvedAt;

    @OneToMany(mappedBy = "incident", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<IncidentEvidence> evidences = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}

