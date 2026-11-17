package com.footwear.saas.modules.gst.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "staff_gst_permissions")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StaffGstPermission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "can_create_invoices", nullable = false)
    @Builder.Default
    private Boolean canCreateInvoices = true;

    @Column(name = "can_manage_purchases", nullable = false)
    @Builder.Default
    private Boolean canManagePurchases = false;

    @Column(name = "can_view_reports", nullable = false)
    @Builder.Default
    private Boolean canViewReports = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
