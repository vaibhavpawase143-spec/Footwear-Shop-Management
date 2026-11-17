package com.footwear.saas.modules.backup.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "backup_records", uniqueConstraints = {
        @UniqueConstraint(name = "uk_backup_records_tenant_number", columnNames = {"tenant_id", "backup_number"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BackupRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @Column(name = "backup_number", length = 100, nullable = false)
    private String backupNumber;

    @Column(name = "backup_type", length = 30, nullable = false)
    private String backupType; // FULL, SELECTIVE, AUTO_DAILY, PRE_RESET

    @Column(name = "data_categories", columnDefinition = "TEXT", nullable = false)
    private String dataCategories; // Comma or JSON array e.g. ["PRODUCTS", "SALES", "INVENTORY"]

    @Column(name = "file_name", length = 255, nullable = false)
    private String fileName;

    @Column(name = "file_size_bytes", nullable = false)
    private Long fileSizeBytes;

    @Column(name = "storage_provider", length = 50, nullable = false)
    @Builder.Default
    private String storageProvider = "GOOGLE_DRIVE";

    @Column(name = "google_drive_file_id", length = 255)
    private String googleDriveFileId;

    @Column(name = "encryption_algorithm", length = 50, nullable = false)
    @Builder.Default
    private String encryptionAlgorithm = "AES-256-GCM";

    @Column(name = "checksum_sha256", length = 64, nullable = false)
    private String checksumSha256;

    @Column(name = "status", length = 30, nullable = false)
    @Builder.Default
    private String status = "COMPLETED"; // PENDING, COMPLETED, FAILED

    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private Integer retryCount = 0;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "download_token", length = 100)
    private String downloadToken;

    @Column(name = "token_expires_at")
    private Instant tokenExpiresAt;

    @Column(name = "is_cloud", nullable = false)
    @Builder.Default
    private Boolean isCloud = true;

    @Column(name = "is_test_restore_passed", nullable = false)
    @Builder.Default
    private Boolean isTestRestorePassed = false;

    @Column(name = "created_by", length = 100, nullable = false)
    private String createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
