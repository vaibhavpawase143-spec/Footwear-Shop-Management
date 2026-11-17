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
public class HardResetResultDto {
    private String status;
    private String preResetBackupNumber;
    private String deletedSummary;
    private boolean wizardReady;
    private Instant timestamp;
}
