package com.footwear.saas.modules.maintenance.entity;

import com.footwear.saas.modules.backup.entity.BackupRecord;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "data_cleanup_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DataCleanupLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @Column(name = "cleanup_type", length = 30, nullable = false)
    private String cleanupType; // SMART_DAILY, EXPIRED_DRAFTS, TEMP_EXPORTS, ORPHAN_FILES

    @Column(name = "records_cleaned", nullable = false)
    @Builder.Default
    private Integer recordsCleaned = 0;

    @Column(name = "storage_freed_bytes", nullable = false)
    @Builder.Default
    private Long storageFreedBytes = 0L;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pre_backup_id")
    private BackupRecord preBackup;

    @Column(name = "status", length = 30, nullable = false)
    @Builder.Default
    private String status = "COMPLETED"; // COMPLETED, FAILED

    @Column(name = "details", columnDefinition = "TEXT")
    private String details;

    @Column(name = "initiated_by", length = 100, nullable = false)
    private String initiatedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
