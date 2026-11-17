package com.footwear.saas.modules.license.entity;

import com.footwear.saas.modules.tenant.entity.Tenant;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "payment_utr_registry")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentUtrRegistry {

    @Id
    @Column(name = "normalized_utr", length = 100, nullable = false)
    private String normalizedUtr;

    @Column(name = "original_utr", length = 100, nullable = false, updatable = false)
    private String originalUtr;

    @Column(name = "tenant_id", length = 64, nullable = false, updatable = false)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "tenant_id", referencedColumnName = "id", insertable = false, updatable = false)
    private Tenant tenant;

    @Column(name = "payment_request_id")
    private Long paymentRequestId;

    @Column(name = "payment_transaction_id")
    private Long paymentTransactionId;

    @Column(name = "utr_status", length = 30, nullable = false)
    @Builder.Default
    private String utrStatus = "SUBMITTED";

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}

