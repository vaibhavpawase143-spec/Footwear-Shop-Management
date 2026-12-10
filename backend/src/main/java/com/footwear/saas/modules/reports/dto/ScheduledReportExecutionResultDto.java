package com.footwear.saas.modules.reports.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScheduledReportExecutionResultDto {

    private Long scheduleId;
    private String reportName;
    private String status;
    private String recipientEmail;
    private String message;
    private Instant executedAt;
}
