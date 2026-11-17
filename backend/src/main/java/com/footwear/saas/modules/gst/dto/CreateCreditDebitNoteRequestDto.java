package com.footwear.saas.modules.gst.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCreditDebitNoteRequestDto {
    @NotNull(message = "Original invoice ID is required")
    private Long originalInvoiceId;

    @NotBlank(message = "Note type is required (CREDIT or DEBIT)")
    private String noteType;

    private Long returnId;

    @NotBlank(message = "Reason is required (e.g. Sales Return, Price Adjustment, Defective Goods)")
    private String reason;

    private List<NoteItemRequest> items;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NoteItemRequest {
        private Long productId;
        private String itemDescription;
        private String hsnCode;
        private Integer quantity;
        private BigDecimal unitPrice;
        private BigDecimal gstRate;
    }
}
