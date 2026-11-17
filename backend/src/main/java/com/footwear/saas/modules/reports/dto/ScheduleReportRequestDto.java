package com.footwear.saas.modules.reports.dto;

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
public class ScheduleReportRequestDto {

    private Long reportId;

    @NotBlank(message = "Report name is required")
    private String reportName;

    @NotBlank(message = "Frequency is required (DAILY, WEEKLY, MONTHLY)")
    private String frequency;

    @Builder.Default
    private String deliveryTimeIst = "09:00";

    @NotBlank(message = "Recipient email is required")
    @Email(message = "Valid email address is required")
    private String recipientEmail;

    @Builder.Default
    private String exportFormat = "PDF"; // PDF, EXCEL

    @Builder.Default
    private Boolean isActive = true;
}
