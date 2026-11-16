package com.footwear.saas.modules.tenant.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateShopProfileRequest {
    @Size(min = 2, max = 100)
    private String name;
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
}

