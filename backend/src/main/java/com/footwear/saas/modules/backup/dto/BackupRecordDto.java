package com.footwear.saas.modules.backup.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BackupRecordDto {
    private Long id;
    private String backupNumber;
    private String backupType;
    private List<String> dataCategories;
    private String fileName;
    private Long fileSizeBytes;
    private String storageProvider;
    private String encryptionAlgorithm;
    private String checksumSha256;
    private String status;
    private Integer retryCount;
    private String errorMessage;
    private Boolean isCloud;
    private Boolean isTestRestorePassed;
    private String createdBy;
    private Instant createdAt;
    private String downloadUrl;
    private Instant tokenExpiresAt;
}
