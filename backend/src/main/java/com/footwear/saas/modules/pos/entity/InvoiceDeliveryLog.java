package com.footwear.saas.modules.pos.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Table(name = "invoice_delivery_logs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InvoiceDeliveryLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id", nullable = false)
    private Sale sale;

    @Column(name = "channel", length = 30, nullable = false)
    private String channel; // 'WHATSAPP_LINK', 'QR_SCAN', 'PDF_DOWNLOAD'

    @Column(name = "recipient_phone", length = 50)
    private String recipientPhone;

    @Column(name = "initiated_by", length = 100, nullable = false)
    private String initiatedBy;

    @Column(name = "status", length = 30, nullable = false)
    @Builder.Default
    private String status = "INITIATED";

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
