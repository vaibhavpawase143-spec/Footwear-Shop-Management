package com.footwear.saas.modules.billing.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LogoUploadResponse {
    private String logoUrl;
    private String fileName;
    private long fileSize;
    private String contentType;
}

