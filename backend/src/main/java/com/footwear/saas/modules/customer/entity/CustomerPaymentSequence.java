package com.footwear.saas.modules.customer.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "customer_payment_sequences")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CustomerPaymentSequence {

    @Id
    @Column(name = "tenant_id", length = 64, nullable = false)
    private String tenantId;

    @Column(name = "last_number", nullable = false)
    @Builder.Default
    private Long lastNumber = 0L;

    @Column(name = "prefix", length = 20, nullable = false)
    @Builder.Default
    private String prefix = "RCT";
}

