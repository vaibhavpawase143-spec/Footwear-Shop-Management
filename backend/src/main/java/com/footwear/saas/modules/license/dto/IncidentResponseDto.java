package com.footwear.saas.modules.license.dto;

import lombok.*;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IncidentResponseDto {

    private Long id;
    private String incidentCode;
    private String severity;
    private String title;
    private String description;
    private String status;
    private String affectedTenants;
    private String rootCauseAnalysis;
    private String solution;
    private String technicalChanges;
    private String testingEvidence;
    private String rollbackDetails;
    private String reportedBy;
    private String assignedTo;
    private String resolvedBy;
    private String resolutionApprovedBy;
    private Instant slaDeadline;
    private Instant escalatedAt;
    private Instant reportedAt;
    private Instant resolvedAt;
    private List<EvidenceDetailDto> evidences;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EvidenceDetailDto {
        private Long id;
        private String fileName;
        private Long fileSizeBytes;
        private String contentType;
        private String checksumSha256;
        private String uploadedBy;
        private Instant uploadedAt;
    }
}

