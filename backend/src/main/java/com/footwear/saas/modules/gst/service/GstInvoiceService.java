package com.footwear.saas.modules.gst.service;

import com.footwear.saas.modules.gst.dto.*;
import com.footwear.saas.modules.gst.entity.GstAuditLog;
import com.footwear.saas.modules.gst.entity.GstInvoice;
import com.footwear.saas.modules.gst.entity.GstInvoiceItem;
import com.footwear.saas.modules.gst.entity.ShopGstSetting;
import com.footwear.saas.modules.gst.repository.GstAuditLogRepository;
import com.footwear.saas.modules.gst.repository.GstInvoiceItemRepository;
import com.footwear.saas.modules.gst.repository.GstInvoiceRepository;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class GstInvoiceService {

    private final GstInvoiceRepository invoiceRepository;
    private final GstInvoiceItemRepository invoiceItemRepository;
    private final SaleRepository saleRepository;
    private final GstSequenceService sequenceService;
    private final GstCalculationService calculationService;
    private final GstSettingsService settingsService;
    private final GstAuditLogRepository auditLogRepository;

    @Transactional
    public GstInvoiceDto createInvoice(String tenantId, CreateGstInvoiceRequestDto request, String performedBy) {
        ShopGstSetting shopSetting = settingsService.getEntityByTenantId(tenantId);
        LocalDate invoiceDate = LocalDate.now();

        GstCalculationResultDto calcResult = calculationService.calculateInvoiceGst(
                tenantId,
                request.getBuyerStateCode(),
                request.getItems()
        );

        String invoiceType = calcResult.getInvoiceType();
        String invoiceNumber = sequenceService.generateNextInvoiceNumber(tenantId, invoiceType, invoiceDate);
        String financialYear = sequenceService.getCurrentFinancialYear(invoiceDate);

        String verificationQr = String.format("INV:%s|GSTIN:%s|DT:%s|VAL:%.2f|TAX:%.2f",
                invoiceNumber,
                shopSetting.getGstin() != null ? shopSetting.getGstin() : "NA",
                invoiceDate,
                calcResult.getGrandTotal(),
                calcResult.getTotalTaxAmount());

        String upiQr = String.format("upi://pay?pa=%s&pn=%s&am=%.2f&cu=INR&tn=Invoice%%20%s",
                shopSetting.getGstin() != null ? shopSetting.getGstin() + "@upi" : "merchant@upi",
                shopSetting.getTradeName() != null ? shopSetting.getTradeName().replace(" ", "%20") : "FootwearShop",
                calcResult.getGrandTotal(),
                invoiceNumber);

        Sale sale = null;
        if (request.getSaleId() != null) {
            sale = saleRepository.findById(request.getSaleId()).orElse(null);
        }

        GstInvoice invoice = GstInvoice.builder()
                .tenantId(tenantId)
                .sale(sale)
                .invoiceNumber(invoiceNumber)
                .invoiceType(invoiceType)
                .financialYear(financialYear)
                .sellerGstin(shopSetting.getGstin())
                .sellerLegalName(shopSetting.getLegalBusinessName())
                .sellerStateCode(shopSetting.getStateCode() != null ? shopSetting.getStateCode() : "27")
                .sellerStateName(shopSetting.getStateName() != null ? shopSetting.getStateName() : "Maharashtra")
                .buyerName(request.getBuyerLegalName())
                .buyerGstin(request.getBuyerGstin())
                .placeOfSupplyStateCode(calcResult.getPlaceOfSupply())
                .placeOfSupplyStateName(calcResult.getPlaceOfSupply())
                .supplyType(Boolean.TRUE.equals(calcResult.getIsInterState()) ? "INTER_STATE" : "INTRA_STATE")
                .taxCalculationMode(shopSetting.getTaxCalculationMode() != null ? shopSetting.getTaxCalculationMode() : "EXCLUSIVE")
                .totalTaxableValue(calcResult.getTotalTaxableAmount())
                .totalCgstAmount(calcResult.getTotalCgstAmount())
                .totalSgstAmount(calcResult.getTotalSgstAmount())
                .totalIgstAmount(calcResult.getTotalIgstAmount())
                .totalTaxAmount(calcResult.getTotalTaxAmount())
                .roundOffAmount(BigDecimal.ZERO)
                .grandTotal(calcResult.getGrandTotal())
                .verificationQrData(verificationQr)
                .upiPaymentQrData(upiQr)
                .isCancelled(false)
                .build();

        GstInvoice savedInvoice = invoiceRepository.save(invoice);

        List<GstInvoiceItem> invoiceItems = new ArrayList<>();
        if (calcResult.getItems() != null) {
            for (GstCalculationResultDto.ItemCalculation itemCalc : calcResult.getItems()) {
                GstInvoiceItem item = GstInvoiceItem.builder()
                        .tenantId(tenantId)
                        .gstInvoice(savedInvoice)
                        .productName(itemCalc.getProductName() != null ? itemCalc.getProductName() : "Product")
                        .articleNumber("ART-" + (itemCalc.getProductId() != null ? itemCalc.getProductId() : "001"))
                        .hsnCode(itemCalc.getHsnCode())
                        .quantity(itemCalc.getQuantity())
                        .uqc("PRS")
                        .unitPrice(itemCalc.getUnitPrice())
                        .mrp(itemCalc.getUnitPrice())
                        .discountAmount(itemCalc.getDiscountAmount())
                        .taxableValue(itemCalc.getTaxableValue())
                        .gstRate(itemCalc.getRatePercentage())
                        .cgstRate(itemCalc.getCgstRate())
                        .cgstAmount(itemCalc.getCgstAmount())
                        .sgstRate(itemCalc.getSgstRate())
                        .sgstAmount(itemCalc.getSgstAmount())
                        .igstRate(itemCalc.getIgstRate())
                        .igstAmount(itemCalc.getIgstAmount())
                        .itemTotal(itemCalc.getLineTotal())
                        .build();
                invoiceItems.add(invoiceItemRepository.save(item));
            }
        }

        auditLogRepository.save(GstAuditLog.builder()
                .tenantId(tenantId)
                .entityType("GST_INVOICE")
                .entityId(savedInvoice.getId() != null ? savedInvoice.getId().toString() : "0")
                .actionType("INVOICE_GENERATED")
                .performedBy(performedBy)
                .detailsJson("Created GST invoice " + invoiceNumber + " of type " + invoiceType)
                .build());

        return toDto(savedInvoice, invoiceItems);
    }

    @Transactional
    public GstInvoiceDto cancelInvoice(String tenantId, Long invoiceId, CancelGstInvoiceRequestDto cancelReq, String performedBy) {
        GstInvoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new IllegalArgumentException("GST Invoice not found: " + invoiceId));

        if (!invoice.getTenantId().equals(tenantId)) {
            throw new IllegalArgumentException("Tenant mismatch for invoice: " + invoiceId);
        }

        if (Boolean.TRUE.equals(invoice.getIsCancelled())) {
            throw new IllegalStateException("Invoice " + invoice.getInvoiceNumber() + " is already cancelled");
        }

        invoice.setIsCancelled(true);
        invoice.setCancellationReason(cancelReq.getReason());
        invoice.setCancelledAt(Instant.now());

        GstInvoice updated = invoiceRepository.save(invoice);

        auditLogRepository.save(GstAuditLog.builder()
                .tenantId(tenantId)
                .entityType("GST_INVOICE")
                .entityId(updated.getId() != null ? updated.getId().toString() : "0")
                .actionType("INVOICE_CANCELLED")
                .performedBy(performedBy)
                .detailsJson("Cancelled GST invoice " + updated.getInvoiceNumber() + ". Reason: " + cancelReq.getReason())
                .build());

        List<GstInvoiceItem> items = invoiceItemRepository.findByGstInvoiceId(invoiceId);
        return toDto(updated, items);
    }

    @Transactional(readOnly = true)
    public Optional<GstInvoiceDto> getInvoiceById(String tenantId, Long invoiceId) {
        return invoiceRepository.findById(invoiceId)
                .filter(inv -> inv.getTenantId().equals(tenantId))
                .map(inv -> toDto(inv, invoiceItemRepository.findByGstInvoiceId(inv.getId())));
    }

    @Transactional(readOnly = true)
    public Optional<GstInvoiceDto> getInvoiceBySaleId(String tenantId, Long saleId) {
        return invoiceRepository.findByTenantIdAndSaleId(tenantId, saleId)
                .map(inv -> toDto(inv, invoiceItemRepository.findByGstInvoiceId(inv.getId())));
    }

    @Transactional(readOnly = true)
    public List<GstInvoiceDto> getInvoices(String tenantId, Instant startDate, Instant endDate) {
        List<GstInvoice> invoices;
        if (startDate != null && endDate != null) {
            invoices = invoiceRepository.findByTenantIdAndDateRange(tenantId, startDate, endDate);
        } else {
            invoices = invoiceRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        }

        return invoices.stream()
                .map(inv -> toDto(inv, invoiceItemRepository.findByGstInvoiceId(inv.getId())))
                .collect(Collectors.toList());
    }

    private GstInvoiceDto toDto(GstInvoice inv, List<GstInvoiceItem> items) {
        List<GstInvoiceItemDto> itemDtos = items != null ? items.stream()
                .map(this::toItemDto)
                .collect(Collectors.toList()) : List.of();

        return GstInvoiceDto.builder()
                .invoiceId(inv.getId())
                .tenantId(inv.getTenantId())
                .saleId(inv.getSale() != null ? inv.getSale().getId() : null)
                .invoiceNumber(inv.getInvoiceNumber())
                .invoiceType(inv.getInvoiceType())
                .financialYear(inv.getFinancialYear())
                .supplierGstin(inv.getSellerGstin())
                .supplierLegalName(inv.getSellerLegalName())
                .supplierStateCode(inv.getSellerStateCode())
                .supplierStateName(inv.getSellerStateName())
                .buyerGstin(inv.getBuyerGstin())
                .buyerLegalName(inv.getBuyerName())
                .buyerPhone(inv.getBuyerPhone())
                .placeOfSupply(inv.getPlaceOfSupplyStateCode())
                .isInterState("INTER_STATE".equalsIgnoreCase(inv.getSupplyType()))
                .totalTaxableAmount(inv.getTotalTaxableValue())
                .totalCgstAmount(inv.getTotalCgstAmount())
                .totalSgstAmount(inv.getTotalSgstAmount())
                .totalIgstAmount(inv.getTotalIgstAmount())
                .totalTaxAmount(inv.getTotalTaxAmount())
                .totalDiscountAmount(BigDecimal.ZERO)
                .roundingAdjustment(inv.getRoundOffAmount())
                .grandTotal(inv.getGrandTotal())
                .invoiceStatus(Boolean.TRUE.equals(inv.getIsCancelled()) ? "CANCELLED" : "ACTIVE")
                .cancellationReason(inv.getCancellationReason())
                .cancelledAt(inv.getCancelledAt())
                .verificationQrData(inv.getVerificationQrData())
                .upiPaymentQrData(inv.getUpiPaymentQrData())
                .createdAt(inv.getCreatedAt())
                .items(itemDtos)
                .build();
    }

    private GstInvoiceItemDto toItemDto(GstInvoiceItem item) {
        return GstInvoiceItemDto.builder()
                .itemId(item.getId())
                .invoiceId(item.getGstInvoice() != null ? item.getGstInvoice().getId() : null)
                .productId(null)
                .itemDescription(item.getProductName())
                .hsnCode(item.getHsnCode())
                .quantity(item.getQuantity())
                .unitOfMeasurement(item.getUqc())
                .unitPrice(item.getUnitPrice())
                .grossAmount(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .discountAmount(item.getDiscountAmount())
                .taxableAmount(item.getTaxableValue())
                .gstRate(item.getGstRate())
                .cgstRate(item.getCgstRate())
                .cgstAmount(item.getCgstAmount())
                .sgstRate(item.getSgstRate())
                .sgstAmount(item.getSgstAmount())
                .igstRate(item.getIgstRate())
                .igstAmount(item.getIgstAmount())
                .totalTaxAmount(item.getCgstAmount().add(item.getSgstAmount()).add(item.getIgstAmount()))
                .netTotal(item.getItemTotal())
                .build();
    }
}
