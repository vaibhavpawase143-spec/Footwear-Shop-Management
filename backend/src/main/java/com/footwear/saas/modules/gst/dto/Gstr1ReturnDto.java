package com.footwear.saas.modules.gst.dto;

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
public class Gstr1ReturnDto {
    private String gstin;
    private String fp; // Return period e.g. "042026"
    private BigDecimal gt; // Gross turnover
    private BigDecimal cur_gt;

    private List<B2bEntry> b2b; // Business to Business invoices
    private List<B2csEntry> b2cs; // Business to Consumer small
    private List<CdnrEntry> cdnr; // Credit/Debit notes registered
    private List<HsnEntry> hsn; // HSN wise summary
    private DocSummary doc_issue; // Document summary

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class B2bEntry {
        private String ctin; // Customer GSTIN
        private List<InvoiceSummary> inv;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InvoiceSummary {
        private String inum;
        private String idt;
        private BigDecimal val;
        private String pos;
        private String rchrg;
        private String inv_typ;
        private List<ItemDetail> itms;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItemDetail {
        private Integer num;
        private ItemRates itm_det;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItemRates {
        private BigDecimal rt;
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
    public static class B2csEntry {
        private String sply_ty; // INTRA / INTER
        private String pos;
        private BigDecimal rt;
        private BigDecimal txval;
        private BigDecimal iamt;
        private BigDecimal camt;
        private BigDecimal samt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CdnrEntry {
        private String ctin;
        private List<CdnDetail> nt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CdnDetail {
        private String nt_num;
        private String nt_dt;
        private String ntty; // C or D
        private String inum;
        private String idt;
        private BigDecimal val;
        private List<ItemDetail> itms;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HsnEntry {
        private List<HsnData> data;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HsnData {
        private Integer num;
        private String hsn_sc;
        private String desc;
        private String uqc;
        private Long qty;
        private BigDecimal val;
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
    public static class DocSummary {
        private List<DocDetail> doc_det;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DocDetail {
        private Integer doc_num;
        private List<DocItem> docs;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DocItem {
        private Integer num;
        private String from;
        private String to;
        private Integer totnum;
        private Integer cancel;
        private Integer net_issue;
    }
}
