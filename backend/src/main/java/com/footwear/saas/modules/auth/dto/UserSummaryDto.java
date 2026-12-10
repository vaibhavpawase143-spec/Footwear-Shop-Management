package com.footwear.saas.modules.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserSummaryDto {
    private Long id;
    private String tenantId;
    private String username;
    private String email;
    private String firstName;
    private String lastName;
    @Builder.Default
    private Boolean isActive = true;
    private Boolean emailVerified;
    private Set<String> roles;
}
