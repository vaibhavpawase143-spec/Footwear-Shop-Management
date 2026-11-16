package com.footwear.saas.modules.returns.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "return_sequences")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ReturnSequence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tenant_id", length = 64, nullable = false, unique = true)
    private String tenantId;

    @Column(name = "last_number", nullable = false)
    @Builder.Default
    private Long lastNumber = 0L;

    @Column(name = "prefix", length = 20, nullable = false)
    @Builder.Default
    private String prefix = "RET";

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;
}

