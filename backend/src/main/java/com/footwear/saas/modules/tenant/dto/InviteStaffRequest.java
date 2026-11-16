package com.footwear.saas.modules.tenant.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InviteStaffRequest {

    @NotBlank(message = "Staff email is required")
    @Email(message = "Must be a valid email address")
    private String email;

    @Builder.Default
    private String roleName = "ROLE_STAFF"; // ROLE_STAFF or ROLE_SHOP_OWNER
}

