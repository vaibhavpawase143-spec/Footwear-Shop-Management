package com.footwear.saas.modules.tenant.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaffInvitationResponse {
    private Long id;
    private String tenantId;
    private String email;
    private String roleName;
    private String invitationToken; // raw token returned only upon invitation creation
    private String status;
    private Instant expiresAt;
    private Instant createdAt;
    private Instant acceptedAt;
}

