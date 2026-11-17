package com.footwear.saas.modules.license.service;

import com.footwear.saas.common.exception.BusinessRuleViolationException;
import com.footwear.saas.common.exception.ResourceNotFoundException;
import com.footwear.saas.modules.license.dto.CreateIncidentRequestDto;
import com.footwear.saas.modules.license.dto.IncidentResponseDto;
import com.footwear.saas.modules.license.dto.ResolveIncidentRequestDto;
import com.footwear.saas.modules.license.entity.CriticalIncident;
import com.footwear.saas.modules.license.entity.IncidentEvidence;
import com.footwear.saas.modules.license.entity.LicenseAction;
import com.footwear.saas.modules.license.entity.LicenseAuditLog;
import com.footwear.saas.modules.license.repository.CriticalIncidentRepository;
import com.footwear.saas.modules.license.repository.IncidentEvidenceRepository;
import com.footwear.saas.modules.license.repository.LicenseAuditLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class CriticalIncidentService {

    private static final Logger log = LoggerFactory.getLogger(CriticalIncidentService.class);
    private static final String EVIDENCE_DIR = "uploads/incident-evidences";
    public static final long MAX_FILE_SIZE = 10 * 1024 * 1024; // 10 MB
    public static final int MAX_FILES_PER_INCIDENT = 10;
    public static final long MAX_TOTAL_SIZE_PER_INCIDENT = 100 * 1024 * 1024; // 100 MB

    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "application/pdf",
            "text/plain",
            "image/png",
            "image/jpeg"
    );

    private final CriticalIncidentRepository incidentRepository;
    private final IncidentEvidenceRepository evidenceRepository;
    private final LicenseAuditLogRepository auditLogRepository;
    private final LicenseNotificationService notificationService;
    private final Clock clock;

    public CriticalIncidentService(
            CriticalIncidentRepository incidentRepository,
            IncidentEvidenceRepository evidenceRepository,
            LicenseAuditLogRepository auditLogRepository,
            LicenseNotificationService notificationService,
            Clock clock
    ) {
        this.incidentRepository = incidentRepository;
        this.evidenceRepository = evidenceRepository;
        this.auditLogRepository = auditLogRepository;
        this.notificationService = notificationService;
        this.clock = clock;
    }

    /**
     * Reports a new critical incident with SLA deadline computation.
     */
    @Transactional
    public IncidentResponseDto reportIncident(CreateIncidentRequestDto dto, String reporterUsername) {
        Instant now = clock.instant();
        String code = "INC-" + (System.currentTimeMillis() % 1000000);

        Instant slaDeadline = switch (dto.getSeverity().toUpperCase()) {
            case "P1" -> now.plus(4, ChronoUnit.HOURS);
            case "P2" -> now.plus(8, ChronoUnit.HOURS);
            case "P3" -> now.plus(48, ChronoUnit.HOURS);
            case "P4" -> now.plus(120, ChronoUnit.HOURS);
            default -> now.plus(24, ChronoUnit.HOURS);
        };

        CriticalIncident incident = CriticalIncident.builder()
                .incidentCode(code)
                .severity(dto.getSeverity().toUpperCase())
                .title(dto.getTitle())
                .description(dto.getDescription())
                .status("OPEN")
                .affectedTenants(dto.getAffectedTenants())
                .reportedBy(reporterUsername)
                .slaDeadline(slaDeadline)
                .reportedAt(now)
                .build();

        incident = incidentRepository.save(incident);

        auditLogRepository.save(LicenseAuditLog.builder()
                .tenantId("platform")
                .action(LicenseAction.INCIDENT_REPORTED)
                .performedBy(reporterUsername)
                .details(String.format("Critical Incident [%s] reported: %s (Severity: %s, SLA: %s)",
                        code, dto.getTitle(), dto.getSeverity(), slaDeadline))
                .build());

        // Notify Super Admin
        notificationService.createDashboardNotification(
                "platform",
                "CRITICAL_INCIDENT",
                "New Incident: " + code + " [" + dto.getSeverity() + "]",
                dto.getTitle() + " - SLA Deadline: " + slaDeadline
        );

        log.warn("Reported critical incident {} [{}] by {}", code, dto.getSeverity(), reporterUsername);
        return mapToDto(incident);
    }

    /**
     * Uploads an incident evidence file with MIME and SHA-256 verification.
     */
    @Transactional
    public IncidentResponseDto uploadEvidence(Long incidentId, MultipartFile file, String username) {
        CriticalIncident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found: " + incidentId));

        if (file == null || file.isEmpty()) {
            throw new BusinessRuleViolationException("File must not be empty.");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BusinessRuleViolationException("File exceeds maximum allowed size (10 MB).");
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_MIME_TYPES.contains(contentType.toLowerCase())) {
            throw new BusinessRuleViolationException("Invalid file format. Allowed formats: PDF, TXT, PNG, JPG.");
        }

        long fileCount = evidenceRepository.countByIncidentId(incidentId);
        if (fileCount >= MAX_FILES_PER_INCIDENT) {
            throw new BusinessRuleViolationException("Maximum 10 evidence files allowed per incident.");
        }

        try {
            byte[] bytes = file.getBytes();
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            String checksumSha256 = HexFormat.of().formatHex(md.digest(bytes));

            Path dir = Paths.get(EVIDENCE_DIR);
            Files.createDirectories(dir);
            String safeFilename = UUID.randomUUID() + "_" + file.getOriginalFilename().replaceAll("[^a-zA-Z0-9._-]", "_");
            Path targetPath = dir.resolve(safeFilename);
            Files.write(targetPath, bytes);

            IncidentEvidence evidence = IncidentEvidence.builder()
                    .incidentId(incident.getId())
                    .fileName(file.getOriginalFilename())
                    .filePath(targetPath.toString())
                    .fileSizeBytes(file.getSize())
                    .contentType(contentType)
                    .checksumSha256(checksumSha256)
                    .uploadedBy(username)
                    .build();

            evidenceRepository.save(evidence);
            log.info("Evidence uploaded for incident {}: {}", incident.getIncidentCode(), file.getOriginalFilename());

            return mapToDto(incidentRepository.findById(incidentId).orElseThrow());
        } catch (Exception e) {
            throw new BusinessRuleViolationException("Failed to upload evidence file: " + e.getMessage());
        }
    }

    /**
     * Submits resolution report (Technical Admin).
     */
    @Transactional
    public IncidentResponseDto submitResolution(Long incidentId, ResolveIncidentRequestDto dto, String username) {
        CriticalIncident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found: " + incidentId));

        incident.setRootCauseAnalysis(dto.getRootCauseAnalysis());
        incident.setSolution(dto.getSolution());
        incident.setTechnicalChanges(dto.getTechnicalChanges());
        incident.setTestingEvidence(dto.getTestingEvidence());
        incident.setRollbackDetails(dto.getRollbackDetails());
        incident.setResolvedBy(username);
        incident.setStatus("IN_PROGRESS"); // Pending Super Admin approval
        incident = incidentRepository.save(incident);

        log.info("Resolution submitted for incident {} by {}", incident.getIncidentCode(), username);
        return mapToDto(incident);
    }

    /**
     * Approves resolution (Super Admin only) -> transitions to RESOLVED.
     */
    @Transactional
    public IncidentResponseDto approveResolution(Long incidentId, String adminUsername) {
        CriticalIncident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found: " + incidentId));

        Instant now = clock.instant();
        incident.setStatus("RESOLVED");
        incident.setResolvedAt(now);
        incident.setResolutionApprovedBy(adminUsername);
        incident = incidentRepository.save(incident);

        auditLogRepository.save(LicenseAuditLog.builder()
                .tenantId("platform")
                .action(LicenseAction.INCIDENT_RESOLVED)
                .performedBy(adminUsername)
                .details("Incident " + incident.getIncidentCode() + " resolution approved by Super Admin. Status: RESOLVED.")
                .build());

        log.info("Incident {} approved and marked RESOLVED by {}", incident.getIncidentCode(), adminUsername);
        return mapToDto(incident);
    }

    /**
     * Rejects resolution (Super Admin only) -> transitions back to IN_PROGRESS.
     */
    @Transactional
    public IncidentResponseDto rejectResolution(Long incidentId, String reason, String adminUsername) {
        if (reason == null || reason.trim().isBlank()) {
            throw new BusinessRuleViolationException("Rejection reason is mandatory.");
        }

        CriticalIncident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new ResourceNotFoundException("Incident not found: " + incidentId));

        incident.setStatus("IN_PROGRESS");
        incident = incidentRepository.save(incident);

        log.warn("Resolution for incident {} rejected by {}. Reason: {}", incident.getIncidentCode(), adminUsername, reason);
        return mapToDto(incident);
    }

    /**
     * Automatic SLA escalation scheduler running every 5 minutes.
     */
    @Scheduled(fixedRate = 300000)
    @Transactional
    public void checkSlaBreaches() {
        Instant now = clock.instant();
        List<CriticalIncident> breaches = incidentRepository.findByStatusNotAndSlaDeadlineBefore("RESOLVED", now);

        for (CriticalIncident inc : breaches) {
            if (!"SLA_BREACHED".equals(inc.getStatus())) {
                inc.setStatus("SLA_BREACHED");
                inc.setEscalatedAt(now);
                incidentRepository.save(inc);

                notificationService.createDashboardNotification(
                        "platform",
                        "SLA_BREACH",
                        "CRITICAL: Incident SLA Breached - " + inc.getIncidentCode(),
                        String.format("Incident %s (Severity: %s) has breached its SLA deadline (%s). Immediate action required.",
                                inc.getIncidentCode(), inc.getSeverity(), inc.getSlaDeadline())
                );

                log.error("SLA Breached for incident {}! Severity: {}", inc.getIncidentCode(), inc.getSeverity());
            }
        }
    }

    @Transactional(readOnly = true)
    public List<IncidentResponseDto> listIncidents() {
        return incidentRepository.findAllByOrderByReportedAtDesc().stream()
                .map(this::mapToDto)
                .toList();
    }

    private IncidentResponseDto mapToDto(CriticalIncident inc) {
        List<IncidentEvidence> evidences = evidenceRepository.findByIncidentId(inc.getId());
        List<IncidentResponseDto.EvidenceDetailDto> evidenceDtos = evidences.stream()
                .map(e -> IncidentResponseDto.EvidenceDetailDto.builder()
                        .id(e.getId())
                        .fileName(e.getFileName())
                        .fileSizeBytes(e.getFileSizeBytes())
                        .contentType(e.getContentType())
                        .checksumSha256(e.getChecksumSha256())
                        .uploadedBy(e.getUploadedBy())
                        .uploadedAt(e.getUploadedAt())
                        .build())
                .toList();

        return IncidentResponseDto.builder()
                .id(inc.getId())
                .incidentCode(inc.getIncidentCode())
                .severity(inc.getSeverity())
                .title(inc.getTitle())
                .description(inc.getDescription())
                .status(inc.getStatus())
                .affectedTenants(inc.getAffectedTenants())
                .rootCauseAnalysis(inc.getRootCauseAnalysis())
                .solution(inc.getSolution())
                .technicalChanges(inc.getTechnicalChanges())
                .testingEvidence(inc.getTestingEvidence())
                .rollbackDetails(inc.getRollbackDetails())
                .reportedBy(inc.getReportedBy())
                .assignedTo(inc.getAssignedTo())
                .resolvedBy(inc.getResolvedBy())
                .resolutionApprovedBy(inc.getResolutionApprovedBy())
                .slaDeadline(inc.getSlaDeadline())
                .escalatedAt(inc.getEscalatedAt())
                .reportedAt(inc.getReportedAt())
                .resolvedAt(inc.getResolvedAt())
                .evidences(evidenceDtos)
                .build();
    }
}

