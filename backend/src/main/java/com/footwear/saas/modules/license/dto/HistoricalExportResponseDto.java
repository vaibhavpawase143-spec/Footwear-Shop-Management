package com.footwear.saas.modules.license.dto;

import lombok.*;

import java.time.Instant;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HistoricalExportResponseDto {

    private Long id;
    private String tenantId;
    private String shopName;
    private String exportCategory;
    private String fileFormat;
    private LocalDate startDate;
    private LocalDate endDate;
    private String downloadToken;
    private Instant tokenExpiresAt;
    private String status;
    private Long fileSizeBytes;
    private Integer recordCount;
    private String checksumSha256;
    private String errorMessage;
    private Instant createdAt;
}

