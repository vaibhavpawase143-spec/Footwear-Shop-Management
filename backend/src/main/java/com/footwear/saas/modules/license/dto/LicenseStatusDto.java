package com.footwear.saas.modules.license.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LicenseStatusDto {
    private String tenantId;
    private String licenseStatus;
    private String planCode;
    private String planName;
    private Instant trialStartedAt;
    private Instant trialExpiresAt;
    private Instant gracePeriodEndsAt;
    private Instant paidActivatedAt;
    private Instant paidExpiresAt;
    private Long remainingDays;
    private boolean inGracePeriod;
    private boolean renewalAllowed;
    private boolean writeOperationsAllowed;
    private Instant serverTime;
}

