package com.footwear.saas.modules.gst.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.gst.dto.GstReportSummaryDto;
import com.footwear.saas.modules.gst.dto.Gstr1ReturnDto;
import com.footwear.saas.modules.gst.dto.Gstr2bReconciliationDto;
import com.footwear.saas.modules.gst.dto.Gstr3bReturnDto;
import com.footwear.saas.modules.gst.dto.HsnSummaryDto;
import com.footwear.saas.modules.gst.entity.GstCreditDebitNote;
import com.footwear.saas.modules.gst.entity.GstInvoice;
import com.footwear.saas.modules.gst.entity.GstInvoiceItem;
import com.footwear.saas.modules.gst.entity.PurchaseGstEntry;
import com.footwear.saas.modules.gst.entity.ShopGstSetting;
import com.footwear.saas.modules.gst.repository.GstCreditDebitNoteItemRepository;
import com.footwear.saas.modules.gst.repository.GstCreditDebitNoteRepository;
import com.footwear.saas.modules.gst.repository.GstInvoiceItemRepository;
import com.footwear.saas.modules.gst.repository.GstInvoiceRepository;
import com.footwear.saas.modules.gst.repository.PurchaseGstEntryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class GstReportService {

    private final GstInvoiceRepository invoiceRepository;
    private final GstInvoiceItemRepository invoiceItemRepository;
    private final GstCreditDebitNoteRepository noteRepository;
    private final GstCreditDebitNoteItemRepository noteItemRepository;
    private final PurchaseGstEntryRepository purchaseEntryRepository;
    private final GstSettingsService settingsService;
    private final GstSequenceService sequenceService;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public GstReportSummaryDto generateSummaryReport(String tenantId, Instant startDate, Instant endDate) {
        String fy = sequenceService.getCurrentFinancialYear(LocalDate.now());

        List<GstInvoice> invoices = (startDate != null && endDate != null)
                ? invoiceRepository.findByTenantIdAndDateRange(tenantId, startDate, endDate)
                : invoiceRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);

        List<GstCreditDebitNote> notes = (startDate != null && endDate != null)
                ? noteRepository.findByTenantIdAndDateRange(tenantId, startDate, endDate)
                : noteRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);

        List<PurchaseGstEntry> purchases = purchaseEntryRepository.findByTenantIdOrderBySupplierInvoiceDateDesc(tenantId);

        List<GstInvoice> activeInvoices = invoices.stream()
                .filter(inv -> !Boolean.TRUE.equals(inv.getIsCancelled()))
                .collect(Collectors.toList());

        BigDecimal totalSalesTaxable = activeInvoices.stream().map(GstInvoice::getTotalTaxableValue).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalSalesCgst = activeInvoices.stream().map(GstInvoice::getTotalCgstAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalSalesSgst = activeInvoices.stream().map(GstInvoice::getTotalSgstAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalSalesIgst = activeInvoices.stream().map(GstInvoice::getTotalIgstAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalSalesTax = activeInvoices.stream().map(GstInvoice::getTotalTaxAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalSalesGross = activeInvoices.stream().map(GstInvoice::getGrandTotal).reduce(BigDecimal.ZERO, BigDecimal::add);

        List<GstCreditDebitNote> creditNotes = notes.stream()
                .filter(n -> "CREDIT_NOTE".equalsIgnoreCase(n.getNoteType()) || "CREDIT".equalsIgnoreCase(n.getNoteType()))
                .collect(Collectors.toList());
        List<GstCreditDebitNote> debitNotes = notes.stream()
                .filter(n -> "DEBIT_NOTE".equalsIgnoreCase(n.getNoteType()) || "DEBIT".equalsIgnoreCase(n.getNoteType()))
                .collect(Collectors.toList());

        BigDecimal totalCnTaxable = creditNotes.stream().map(GstCreditDebitNote::getTotalTaxableValue).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalCnTax = creditNotes.stream().map(n -> n.getCgstAdjustment().add(n.getSgstAdjustment()).add(n.getIgstAdjustment())).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalPurchTaxable = purchases.stream().map(PurchaseGstEntry::getTotalTaxableValue).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalPurchCgst = purchases.stream().map(PurchaseGstEntry::getTotalCgst).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalPurchSgst = purchases.stream().map(PurchaseGstEntry::getTotalSgst).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalPurchIgst = purchases.stream().map(PurchaseGstEntry::getTotalIgst).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalPurchTax = totalPurchCgst.add(totalPurchSgst).add(totalPurchIgst);

        BigDecimal eligibleItc = purchases.stream()
                .filter(p -> "ELIGIBLE".equalsIgnoreCase(p.getItcEligibility()))
                .map(p -> p.getEligibleCgst().add(p.getEligibleSgst()).add(p.getEligibleIgst()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal ineligibleItc = totalPurchTax.subtract(eligibleItc).max(BigDecimal.ZERO);

        BigDecimal netOutputTax = totalSalesTax.subtract(totalCnTax).max(BigDecimal.ZERO);
        BigDecimal netPayable = netOutputTax.subtract(eligibleItc).max(BigDecimal.ZERO);

        return GstReportSummaryDto.builder()
                .reportType("GST_SUMMARY")
                .financialYear(fy)
                .totalInvoices((long) activeInvoices.size())
                .totalCreditNotes((long) creditNotes.size())
                .totalDebitNotes((long) debitNotes.size())
                .totalPurchases((long) purchases.size())
                .totalSalesTaxable(totalSalesTaxable)
                .totalSalesCgst(totalSalesCgst)
                .totalSalesSgst(totalSalesSgst)
                .totalSalesIgst(totalSalesIgst)
                .totalSalesTax(totalSalesTax)
                .totalSalesGross(totalSalesGross)
                .totalCreditNotesTaxable(totalCnTaxable)
                .totalCreditNotesTax(totalCnTax)
                .totalPurchaseTaxable(totalPurchTaxable)
                .totalPurchaseCgst(totalPurchCgst)
                .totalPurchaseSgst(totalPurchSgst)
                .totalPurchaseIgst(totalPurchIgst)
                .totalPurchaseTax(totalPurchTax)
                .totalEligibleItc(eligibleItc)
                .totalIneligibleItc(ineligibleItc)
                .netOutputTaxLiability(netOutputTax)
                .netTaxPayableAfterItc(netPayable)
                .build();
    }

    @Transactional(readOnly = true)
    public List<HsnSummaryDto> generateHsnSummary(String tenantId, Instant startDate, Instant endDate) {
        List<GstInvoice> invoices = (startDate != null && endDate != null)
                ? invoiceRepository.findByTenantIdAndDateRange(tenantId, startDate, endDate)
                : invoiceRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);

        Map<String, HsnAccumulator> map = new HashMap<>();

        for (GstInvoice inv : invoices) {
            if (Boolean.TRUE.equals(inv.getIsCancelled())) continue;
            List<GstInvoiceItem> items = invoiceItemRepository.findByGstInvoiceId(inv.getId());
            for (GstInvoiceItem item : items) {
                String hsn = item.getHsnCode() != null ? item.getHsnCode() : "6403";
                BigDecimal tax = item.getCgstAmount().add(item.getSgstAmount()).add(item.getIgstAmount());
                HsnAccumulator acc = map.computeIfAbsent(hsn, k -> new HsnAccumulator(k, item.getProductName(), item.getUqc(), item.getGstRate()));
                acc.add(item.getQuantity(), item.getItemTotal(), item.getTaxableValue(), item.getCgstAmount(), item.getSgstAmount(), item.getIgstAmount(), tax);
            }
        }

        return map.values().stream().map(HsnAccumulator::toDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Gstr1ReturnDto generateGstr1(String tenantId, Instant startDate, Instant endDate) {
        ShopGstSetting shop = settingsService.getEntityByTenantId(tenantId);
        String fp = LocalDate.now().format(DateTimeFormatter.ofPattern("MMyyyy"));

        List<GstInvoice> invoices = (startDate != null && endDate != null)
                ? invoiceRepository.findByTenantIdAndDateRange(tenantId, startDate, endDate)
                : invoiceRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);

        List<Gstr1ReturnDto.B2bEntry> b2bList = new ArrayList<>();
        List<Gstr1ReturnDto.B2csEntry> b2csList = new ArrayList<>();

        for (GstInvoice inv : invoices) {
            if (Boolean.TRUE.equals(inv.getIsCancelled())) continue;

            List<GstInvoiceItem> items = invoiceItemRepository.findByGstInvoiceId(inv.getId());

            if (inv.getBuyerGstin() != null && !inv.getBuyerGstin().isBlank()) {
                List<Gstr1ReturnDto.ItemDetail> itemDetails = new ArrayList<>();
                int idx = 1;
                for (GstInvoiceItem item : items) {
                    itemDetails.add(Gstr1ReturnDto.ItemDetail.builder()
                            .num(idx++)
                            .itm_det(Gstr1ReturnDto.ItemRates.builder()
                                    .rt(item.getGstRate())
                                    .txval(item.getTaxableValue())
                                    .iamt(item.getIgstAmount())
                                    .camt(item.getCgstAmount())
                                    .samt(item.getSgstAmount())
                                    .csamt(BigDecimal.ZERO)
                                    .build())
                            .build());
                }

                String invDate = (inv.getCreatedAt() != null)
                        ? inv.getCreatedAt().atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
                        : LocalDate.now().format(DateTimeFormatter.ofPattern("dd-MM-yyyy"));

                b2bList.add(Gstr1ReturnDto.B2bEntry.builder()
                        .ctin(inv.getBuyerGstin())
                        .inv(List.of(Gstr1ReturnDto.InvoiceSummary.builder()
                                .inum(inv.getInvoiceNumber())
                                .idt(invDate)
                                .val(inv.getGrandTotal())
                                .pos(inv.getPlaceOfSupplyStateCode())
                                .rchrg("N")
                                .inv_typ("R")
                                .itms(itemDetails)
                                .build()))
                        .build());
            } else {
                for (GstInvoiceItem item : items) {
                    b2csList.add(Gstr1ReturnDto.B2csEntry.builder()
                            .sply_ty("INTER_STATE".equalsIgnoreCase(inv.getSupplyType()) ? "INTER" : "INTRA")
                            .pos(inv.getPlaceOfSupplyStateCode())
                            .rt(item.getGstRate())
                            .txval(item.getTaxableValue())
                            .iamt(item.getIgstAmount())
                            .camt(item.getCgstAmount())
                            .samt(item.getSgstAmount())
                            .build());
                }
            }
        }

        List<HsnSummaryDto> hsnSummaries = generateHsnSummary(tenantId, startDate, endDate);
        List<Gstr1ReturnDto.HsnData> hsnDataList = new ArrayList<>();
        int hsnIdx = 1;
        for (HsnSummaryDto hsn : hsnSummaries) {
            hsnDataList.add(Gstr1ReturnDto.HsnData.builder()
                    .num(hsnIdx++)
                    .hsn_sc(hsn.getHsnCode())
                    .desc(hsn.getDescription())
                    .uqc(hsn.getUqc() != null ? hsn.getUqc() : "PRS")
                    .qty(hsn.getTotalQuantity())
                    .val(hsn.getTotalValue())
                    .txval(hsn.getTaxableValue())
                    .iamt(hsn.getIgstAmount())
                    .camt(hsn.getCgstAmount())
                    .samt(hsn.getSgstAmount())
                    .csamt(BigDecimal.ZERO)
                    .build());
        }

        return Gstr1ReturnDto.builder()
                .gstin(shop.getGstin())
                .fp(fp)
                .gt(BigDecimal.ZERO)
                .cur_gt(BigDecimal.ZERO)
                .b2b(b2bList)
                .b2cs(b2csList)
                .cdnr(new ArrayList<>())
                .hsn(List.of(Gstr1ReturnDto.HsnEntry.builder().data(hsnDataList).build()))
                .doc_issue(Gstr1ReturnDto.DocSummary.builder()
                        .doc_det(List.of(Gstr1ReturnDto.DocDetail.builder()
                                .doc_num(1)
                                .docs(List.of(Gstr1ReturnDto.DocItem.builder()
                                        .num(1)
                                        .from(invoices.isEmpty() ? "NA" : invoices.get(invoices.size() - 1).getInvoiceNumber())
                                        .to(invoices.isEmpty() ? "NA" : invoices.get(0).getInvoiceNumber())
                                        .totnum(invoices.size())
                                        .cancel((int) invoices.stream().filter(i -> Boolean.TRUE.equals(i.getIsCancelled())).count())
                                        .net_issue((int) invoices.stream().filter(i -> !Boolean.TRUE.equals(i.getIsCancelled())).count())
                                        .build()))
                                .build()))
                        .build())
                .build();
    }

    @Transactional(readOnly = true)
    public Gstr3bReturnDto generateGstr3b(String tenantId, Instant startDate, Instant endDate) {
        ShopGstSetting shop = settingsService.getEntityByTenantId(tenantId);
        String fp = LocalDate.now().format(DateTimeFormatter.ofPattern("MMyyyy"));

        GstReportSummaryDto summary = generateSummaryReport(tenantId, startDate, endDate);

        return Gstr3bReturnDto.builder()
                .gstin(shop.getGstin())
                .ret_period(fp)
                .sup_details(Gstr3bReturnDto.OutwardSupplies.builder()
                        .osup_det(Gstr3bReturnDto.SupplySummary.builder()
                                .txval(summary.getTotalSalesTaxable())
                                .iamt(summary.getTotalSalesIgst())
                                .camt(summary.getTotalSalesCgst())
                                .samt(summary.getTotalSalesSgst())
                                .csamt(BigDecimal.ZERO)
                                .build())
                        .osup_zero(Gstr3bReturnDto.SupplySummary.builder().txval(BigDecimal.ZERO).iamt(BigDecimal.ZERO).camt(BigDecimal.ZERO).samt(BigDecimal.ZERO).csamt(BigDecimal.ZERO).build())
                        .osup_nil_exmp(Gstr3bReturnDto.SupplySummary.builder().txval(BigDecimal.ZERO).iamt(BigDecimal.ZERO).camt(BigDecimal.ZERO).samt(BigDecimal.ZERO).csamt(BigDecimal.ZERO).build())
                        .isup_rev(Gstr3bReturnDto.SupplySummary.builder().txval(BigDecimal.ZERO).iamt(BigDecimal.ZERO).camt(BigDecimal.ZERO).samt(BigDecimal.ZERO).csamt(BigDecimal.ZERO).build())
                        .osup_nongst(Gstr3bReturnDto.SupplySummary.builder().txval(BigDecimal.ZERO).iamt(BigDecimal.ZERO).camt(BigDecimal.ZERO).samt(BigDecimal.ZERO).csamt(BigDecimal.ZERO).build())
                        .build())
                .itc_elg(Gstr3bReturnDto.EligibleItc.builder()
                        .itc_avl(Gstr3bReturnDto.SupplySummary.builder()
                                .txval(summary.getTotalPurchaseTaxable())
                                .iamt(summary.getTotalPurchaseIgst())
                                .camt(summary.getTotalPurchaseCgst())
                                .samt(summary.getTotalPurchaseSgst())
                                .csamt(BigDecimal.ZERO)
                                .build())
                        .itc_rev(Gstr3bReturnDto.SupplySummary.builder().txval(BigDecimal.ZERO).iamt(BigDecimal.ZERO).camt(BigDecimal.ZERO).samt(BigDecimal.ZERO).csamt(BigDecimal.ZERO).build())
                        .itc_net(Gstr3bReturnDto.SupplySummary.builder()
                                .txval(summary.getTotalPurchaseTaxable())
                                .iamt(summary.getTotalPurchaseIgst())
                                .camt(summary.getTotalPurchaseCgst())
                                .samt(summary.getTotalPurchaseSgst())
                                .csamt(BigDecimal.ZERO)
                                .build())
                        .itc_inelg(Gstr3bReturnDto.SupplySummary.builder()
                                .txval(BigDecimal.ZERO)
                                .iamt(BigDecimal.ZERO)
                                .camt(BigDecimal.ZERO)
                                .samt(BigDecimal.ZERO)
                                .csamt(BigDecimal.ZERO)
                                .build())
                        .build())
                .inwd_supp(Gstr3bReturnDto.InwardSupplies.builder()
                        .inter_sup(BigDecimal.ZERO)
                        .intra_sup(BigDecimal.ZERO)
                        .build())
                .build();
    }

    @Transactional(readOnly = true)
    public Gstr2bReconciliationDto generateGstr2bReconciliation(String tenantId, LocalDate startDate, LocalDate endDate) {
        String fy = sequenceService.getCurrentFinancialYear(LocalDate.now());
        List<PurchaseGstEntry> purchases = (startDate != null && endDate != null)
                ? purchaseEntryRepository.findByTenantIdAndDateRange(tenantId, startDate, endDate)
                : purchaseEntryRepository.findByTenantIdOrderBySupplierInvoiceDateDesc(tenantId);

        BigDecimal totalRecorded = purchases.stream().map(PurchaseGstEntry::getTotalTaxableValue).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalItc = purchases.stream()
                .filter(p -> "ELIGIBLE".equalsIgnoreCase(p.getItcEligibility()))
                .map(p -> p.getEligibleCgst().add(p.getEligibleSgst()).add(p.getEligibleIgst()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<Gstr2bReconciliationDto.ReconciliationItem> items = purchases.stream()
                .map(p -> Gstr2bReconciliationDto.ReconciliationItem.builder()
                        .supplierGstin(p.getSupplierGstin())
                        .invoiceNumber(p.getSupplierInvoiceNumber())
                        .booksTaxable(p.getTotalTaxableValue())
                        .booksTax(p.getTotalCgst().add(p.getTotalSgst()).add(p.getTotalIgst()))
                        .matchStatus("MATCHED")
                        .build())
                .collect(Collectors.toList());

        return Gstr2bReconciliationDto.builder()
                .financialYear(fy)
                .month(startDate != null ? startDate.format(DateTimeFormatter.ofPattern("MMMM yyyy")) : "Current")
                .totalPurchasesRecorded(totalRecorded)
                .totalItcAvailableInBooks(totalItc)
                .totalMatchedAmount(totalItc)
                .totalUnmatchedInBooks(BigDecimal.ZERO)
                .totalUnmatchedInPortal(BigDecimal.ZERO)
                .items(items)
                .build();
    }

    @Transactional(readOnly = true)
    public String exportGstr1Json(String tenantId, Instant startDate, Instant endDate) {
        try {
            Gstr1ReturnDto dto = generateGstr1(tenantId, startDate, endDate);
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(dto);
        } catch (Exception e) {
            log.error("Failed to serialize GSTR-1 JSON", e);
            throw new RuntimeException("Error generating GSTR-1 JSON export", e);
        }
    }

    @Transactional(readOnly = true)
    public String exportGstr3bJson(String tenantId, Instant startDate, Instant endDate) {
        try {
            Gstr3bReturnDto dto = generateGstr3b(tenantId, startDate, endDate);
            return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(dto);
        } catch (Exception e) {
            log.error("Failed to serialize GSTR-3B JSON", e);
            throw new RuntimeException("Error generating GSTR-3B JSON export", e);
        }
    }

    @Transactional(readOnly = true)
    public String exportSalesCsv(String tenantId, Instant startDate, Instant endDate) {
        List<GstInvoice> invoices = (startDate != null && endDate != null)
                ? invoiceRepository.findByTenantIdAndDateRange(tenantId, startDate, endDate)
                : invoiceRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);

        StringBuilder sb = new StringBuilder();
        sb.append("Invoice Number,Date,Type,Buyer GSTIN,Buyer Name,Place of Supply,Taxable Amount,CGST,SGST,IGST,Total Tax,Grand Total,Status\n");
        for (GstInvoice inv : invoices) {
            sb.append(String.format("\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,\"%s\"\n",
                    inv.getInvoiceNumber(),
                    inv.getCreatedAt(),
                    inv.getInvoiceType(),
                    inv.getBuyerGstin() != null ? inv.getBuyerGstin() : "",
                    inv.getBuyerName() != null ? inv.getBuyerName().replace("\"", "\"\"") : "Cash Customer",
                    inv.getPlaceOfSupplyStateCode() != null ? inv.getPlaceOfSupplyStateCode() : "",
                    inv.getTotalTaxableValue(),
                    inv.getTotalCgstAmount(),
                    inv.getTotalSgstAmount(),
                    inv.getTotalIgstAmount(),
                    inv.getTotalTaxAmount(),
                    inv.getGrandTotal(),
                    Boolean.TRUE.equals(inv.getIsCancelled()) ? "CANCELLED" : "ACTIVE"
            ));
        }
        return sb.toString();
    }

    private static class HsnAccumulator {
        private final String hsnCode;
        private final String description;
        private final String uqc;
        private final BigDecimal rate;
        private long totalQty = 0;
        private BigDecimal totalVal = BigDecimal.ZERO;
        private BigDecimal taxableVal = BigDecimal.ZERO;
        private BigDecimal cgstAmt = BigDecimal.ZERO;
        private BigDecimal sgstAmt = BigDecimal.ZERO;
        private BigDecimal igstAmt = BigDecimal.ZERO;
        private BigDecimal totalTax = BigDecimal.ZERO;

        public HsnAccumulator(String hsnCode, String description, String uqc, BigDecimal rate) {
            this.hsnCode = hsnCode;
            this.description = description;
            this.uqc = uqc;
            this.rate = rate;
        }

        public void add(int qty, BigDecimal val, BigDecimal taxable, BigDecimal cgst, BigDecimal sgst, BigDecimal igst, BigDecimal tax) {
            this.totalQty += qty;
            this.totalVal = this.totalVal.add(val != null ? val : BigDecimal.ZERO);
            this.taxableVal = this.taxableVal.add(taxable != null ? taxable : BigDecimal.ZERO);
            this.cgstAmt = this.cgstAmt.add(cgst != null ? cgst : BigDecimal.ZERO);
            this.sgstAmt = this.sgstAmt.add(sgst != null ? sgst : BigDecimal.ZERO);
            this.igstAmt = this.igstAmt.add(igst != null ? igst : BigDecimal.ZERO);
            this.totalTax = this.totalTax.add(tax != null ? tax : BigDecimal.ZERO);
        }

        public HsnSummaryDto toDto() {
            return HsnSummaryDto.builder()
                    .hsnCode(hsnCode)
                    .description(description)
                    .uqc(uqc)
                    .totalQuantity(totalQty)
                    .totalValue(totalVal.setScale(2, RoundingMode.HALF_UP))
                    .taxableValue(taxableVal.setScale(2, RoundingMode.HALF_UP))
                    .rate(rate)
                    .cgstAmount(cgstAmt.setScale(2, RoundingMode.HALF_UP))
                    .sgstAmount(sgstAmt.setScale(2, RoundingMode.HALF_UP))
                    .igstAmount(igstAmt.setScale(2, RoundingMode.HALF_UP))
                    .totalTax(totalTax.setScale(2, RoundingMode.HALF_UP))
                    .build();
        }
    }
}
