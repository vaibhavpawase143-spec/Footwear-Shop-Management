package com.footwear.saas.modules.gst.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CancelGstInvoiceRequestDto {
    @NotBlank(message = "Cancellation reason is mandatory")
    private String reason;
}
