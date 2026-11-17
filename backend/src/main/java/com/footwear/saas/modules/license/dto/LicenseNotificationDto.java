package com.footwear.saas.modules.license.dto;

import lombok.*;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LicenseNotificationDto {

    private Long id;
    private String tenantId;
    private String type;
    private String channel;
    private String title;
    private String message;
    private String status;
    private Instant sentAt;
    private Instant readAt;
    private Instant createdAt;
}

