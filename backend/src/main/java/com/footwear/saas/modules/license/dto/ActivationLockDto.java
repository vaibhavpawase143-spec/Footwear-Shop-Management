package com.footwear.saas.modules.license.dto;

import lombok.*;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActivationLockDto {

    private Long id;
    private String shopName;
    private String tenantId;
    private String lockedIp;
    private Integer failedAttempts;
    private Instant lockStartTime;
    private Instant unlockTime;
    private Boolean isActive;
    private String unlockedBy;
    private String unlockReason;
}

