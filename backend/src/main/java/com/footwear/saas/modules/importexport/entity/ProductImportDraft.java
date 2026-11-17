package com.footwear.saas.modules.importexport.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "product_import_drafts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductImportDraft {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @Column(name = "draft_name", length = 150, nullable = false)
    private String draftName;

    @Column(name = "file_name", length = 255, nullable = false)
    private String fileName;

    @Column(name = "file_size_bytes", nullable = false)
    private Long fileSizeBytes;

    @Column(name = "data_json", columnDefinition = "TEXT", nullable = false)
    private String dataJson;

    @Column(name = "duplicate_decisions_json", columnDefinition = "TEXT")
    private String duplicateDecisionsJson;

    @Column(name = "status", length = 30, nullable = false)
    @Builder.Default
    private String status = "DRAFT"; // DRAFT, VALIDATED, COMMITTED, EXPIRED

    @Column(name = "current_editor_username", length = 100)
    private String currentEditorUsername;

    @Column(name = "lock_acquired_at")
    private Instant lockAcquiredAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "recovery_until", nullable = false)
    private Instant recoveryUntil;

    @Column(name = "created_by", length = 100, nullable = false)
    private String createdBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
