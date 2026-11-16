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
public class TenantProfileResponse {
    private String id;
    private String name;
    private String subdomain;
    private String status;
    private String phone;
    private String email;
    private String address;
    private String city;
    private String state;
    private String postalCode;
    private String country;
    private String currency;
    private String timezone;
    private String logoUrl;
    private String businessRegistrationNo;
    private String taxNumber;
    private Instant createdAt;
    private Instant updatedAt;
    private long totalStaff;
}

