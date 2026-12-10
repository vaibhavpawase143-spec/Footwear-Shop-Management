package com.footwear.saas.modules.backup.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "backup_restore_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BackupRestoreLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "backup_id", nullable = false)
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
    private BackupRecord backup;

    @Column(name = "restore_mode", length = 20, nullable = false)
    private String restoreMode; // REPLACE, ADD

    @Column(name = "selected_categories", columnDefinition = "TEXT", nullable = false)
    private String selectedCategories;

    @Column(name = "status", length = 30, nullable = false)
    @Builder.Default
    private String status = "PENDING"; // PENDING, PROCESSING, COMPLETED, FAILED, ROLLED_BACK

    @Column(name = "progress_percent", nullable = false)
    @Builder.Default
    private Integer progressPercent = 0;

    @Column(name = "records_restored", nullable = false)
    @Builder.Default
    private Integer recordsRestored = 0;

    @Column(name = "is_test_restore", nullable = false)
    @Builder.Default
    private Boolean isTestRestore = false;

    @Column(name = "initiated_by", length = 100, nullable = false)
    private String initiatedBy;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "completed_at")
    private Instant completedAt;
}
