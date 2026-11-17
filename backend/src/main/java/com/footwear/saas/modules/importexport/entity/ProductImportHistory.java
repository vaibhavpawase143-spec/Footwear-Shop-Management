package com.footwear.saas.modules.importexport.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "product_import_histories", uniqueConstraints = {
        @UniqueConstraint(name = "uk_import_histories_number", columnNames = {"tenant_id", "import_number"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductImportHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @Column(name = "import_number", length = 100, nullable = false)
    private String importNumber;

    @Column(name = "file_name", length = 255, nullable = false)
    private String fileName;

    @Column(name = "imported_by", length = 100, nullable = false)
    private String importedBy;

    @Column(name = "total_products", nullable = false)
    @Builder.Default
    private Integer totalProducts = 0;

    @Column(name = "total_variants", nullable = false)
    @Builder.Default
    private Integer totalVariants = 0;

    @Column(name = "new_products", nullable = false)
    @Builder.Default
    private Integer newProducts = 0;

    @Column(name = "new_variants", nullable = false)
    @Builder.Default
    private Integer newVariants = 0;

    @Column(name = "updated_products", nullable = false)
    @Builder.Default
    private Integer updatedProducts = 0;

    @Column(name = "skipped_records", nullable = false)
    @Builder.Default
    private Integer skippedRecords = 0;

    @Column(name = "failed_records", nullable = false)
    @Builder.Default
    private Integer failedRecords = 0;

    @Column(name = "error_details_json", columnDefinition = "TEXT")
    private String errorDetailsJson;

    @Column(name = "status", length = 30, nullable = false)
    private String status; // SUCCESS, PARTIAL_SUCCESS, FAILED

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
