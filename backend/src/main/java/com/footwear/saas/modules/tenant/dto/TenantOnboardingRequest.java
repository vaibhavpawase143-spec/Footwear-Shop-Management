package com.footwear.saas.modules.tenant.dto;

import com.footwear.saas.modules.auth.validation.ValidPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TenantOnboardingRequest {

    @NotBlank(message = "Shop name is required")
    @Size(min = 2, max = 100, message = "Shop name must be between 2 and 100 characters")
    private String shopName;

    @NotBlank(message = "Subdomain slug is required")
    @Pattern(regexp = "^[a-z0-9-]+$", message = "Subdomain must contain only lowercase letters, numbers, and hyphens")
    @Size(min = 3, max = 64, message = "Subdomain must be between 3 and 64 characters")
    private String subdomain;

    @Size(max = 50, message = "Phone number cannot exceed 50 characters")
    private String phone;

    @Email(message = "Shop email must be a valid email address")
    @Size(max = 255, message = "Shop email cannot exceed 255 characters")
    private String email;

    @Size(max = 255, message = "Address cannot exceed 255 characters")
    private String address;

    @Size(max = 100, message = "City cannot exceed 100 characters")
    private String city;

    @Size(max = 100, message = "State cannot exceed 100 characters")
    private String state;

    @Size(max = 20, message = "Postal code cannot exceed 20 characters")
    private String postalCode;

    @Size(max = 100, message = "Country cannot exceed 100 characters")
    private String country;

    @Builder.Default
    @Size(max = 10, message = "Currency code cannot exceed 10 characters")
    private String currency = "INR";

    @Builder.Default
    @Size(max = 50, message = "Timezone cannot exceed 50 characters")
    private String timezone = "Asia/Kolkata";

    @Pattern(
            regexp = "^$|^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$",
            message = "GSTIN must be a valid 15-character Indian GSTIN (e.g. 27AAAPL1234C1ZV)"
    )
    @Size(max = 15, message = "GSTIN must be 15 characters")
    private String gstin;

    // Owner credentials
    @NotBlank(message = "Owner username is required")
    @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
    private String ownerUsername;

    @NotBlank(message = "Owner email is required")
    @Email(message = "Owner email must be a valid email address")
    @Size(max = 255, message = "Owner email cannot exceed 255 characters")
    private String ownerEmail;

    @NotBlank(message = "Owner password is required")
    @ValidPassword
    private String ownerPassword;

    @Size(max = 100, message = "Owner first name cannot exceed 100 characters")
    private String ownerFirstName;

    @Size(max = 100, message = "Owner last name cannot exceed 100 characters")
    private String ownerLastName;
}

