package com.footwear.saas.modules.pos.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SmsShareDto {
    private String smsUrl;
    private String recipientPhone;
    private String invoiceUrl;
    private String messageText;
    private String deliveryStatus; // 'LINK_GENERATED'
}
