package com.footwear.saas.modules.gst.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Gstr3bReturnDto {
    private String gstin;
    private String ret_period;

    // 3.1 Details of Outward Supplies and inward supplies liable to reverse charge
    private OutwardSupplies sup_details;

    // 4. Eligible ITC
    private EligibleItc itc_elg;

    // 5. Values of exempt, nil-rated and non-GST inward supplies
    private InwardSupplies inwd_supp;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OutwardSupplies {
        private SupplySummary osup_det; // Outward taxable supplies
        private SupplySummary osup_zero; // Outward taxable supplies (zero rated)
        private SupplySummary osup_nil_exmp; // Other outward supplies (Nil rated, exempted)
        private SupplySummary isup_rev; // Inward supplies (liable to reverse charge)
        private SupplySummary osup_nongst; // Non-GST outward supplies
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SupplySummary {
        private BigDecimal txval;
        private BigDecimal iamt;
        private BigDecimal camt;
        private BigDecimal samt;
        private BigDecimal csamt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EligibleItc {
        private SupplySummary itc_avl; // ITC Available
        private SupplySummary itc_rev; // ITC Reversed
        private SupplySummary itc_net; // Net ITC Available
        private SupplySummary itc_inelg; // Ineligible ITC
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InwardSupplies {
        private BigDecimal inter_sup;
        private BigDecimal intra_sup;
    }
}
