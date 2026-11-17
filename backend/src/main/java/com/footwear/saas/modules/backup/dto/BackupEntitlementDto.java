package com.footwear.saas.modules.backup.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BackupEntitlementDto {
    private String status; // NOT_PURCHASED, PAYMENT_PENDING, APPROVED, ACTIVE, EXPIRED, SUSPENDED, TRIAL
    private String planCode;
    private String planName;
    private Long storageLimitBytes;
    private Long storageUsedBytes;
    private Integer freeRestoresRemaining;
    private Instant expiresAt;
    private boolean canBackup;
    private boolean canRestore;
    private String lastPaymentStatus;
}
