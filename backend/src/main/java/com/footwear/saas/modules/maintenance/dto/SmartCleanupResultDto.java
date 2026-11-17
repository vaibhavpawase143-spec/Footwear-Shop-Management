package com.footwear.saas.modules.maintenance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SmartCleanupResultDto {
    private String cleanupType;
    private int recordsCleaned;
    private long storageFreedBytes;
    private String details;
    private Long preBackupId;
    private String status;
    private Instant timestamp;
}
