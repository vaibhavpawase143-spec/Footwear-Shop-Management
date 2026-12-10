package com.footwear.saas.modules.gst.service;

import com.footwear.saas.modules.gst.dto.CreatePurchaseGstRequestDto;
import com.footwear.saas.modules.gst.dto.PurchaseGstEntryDto;
import com.footwear.saas.modules.gst.dto.PurchaseGstItemDto;
import com.footwear.saas.modules.gst.entity.GstAuditLog;
import com.footwear.saas.modules.gst.entity.PurchaseGstEntry;
import com.footwear.saas.modules.gst.entity.PurchaseGstItem;
import com.footwear.saas.modules.gst.entity.ShopGstSetting;
import com.footwear.saas.modules.gst.repository.GstAuditLogRepository;
import com.footwear.saas.modules.gst.repository.PurchaseGstEntryRepository;
import com.footwear.saas.modules.gst.repository.PurchaseGstItemRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PurchaseGstService {

    private final PurchaseGstEntryRepository purchaseEntryRepository;
    private final PurchaseGstItemRepository purchaseItemRepository;
    private final GstSettingsService settingsService;
    private final GstSequenceService sequenceService;
    private final GstAuditLogRepository auditLogRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.footwear.saas.modules.reports.cache.ReportCacheInvalidator reportCacheInvalidator;

    @Transactional
    public PurchaseGstEntryDto createPurchaseEntry(String tenantId, CreatePurchaseGstRequestDto request, String performedBy) {
        ShopGstSetting shopSetting = settingsService.getEntityByTenantId(tenantId);
        String regType = shopSetting.getRegistrationType() != null ? shopSetting.getRegistrationType() : "UNREGISTERED";
        String shopState = shopSetting.getStateCode() != null ? shopSetting.getStateCode() : "27";

        LocalDate invDate = request.getInvoiceDate() != null ? request.getInvoiceDate() : LocalDate.now();

        String supplierState = request.getSupplierStateCode();
        if ((supplierState == null || supplierState.isBlank()) && request.getSupplierGstin() != null && request.getSupplierGstin().length() >= 2) {
            supplierState = request.getSupplierGstin().substring(0, 2);
        }
        if (supplierState == null || supplierState.isBlank()) {
            supplierState = "27";
        }
        boolean isInterState = !supplierState.equalsIgnoreCase(shopState);

        String itcEligibility;
        String ineligibilityReason = null;
        if ("REGULAR".equalsIgnoreCase(regType)) {
            itcEligibility = "ELIGIBLE";
        } else if ("COMPOSITION".equalsIgnoreCase(regType)) {
            itcEligibility = "INELIGIBLE_COMPOSITION_UNREGISTERED";
            ineligibilityReason = "INELIGIBLE_COMPOSITION_UNREGISTERED: Composition dealers cannot claim Input Tax Credit";
        } else {
            itcEligibility = "INELIGIBLE_COMPOSITION_UNREGISTERED";
            ineligibilityReason = "INELIGIBLE_COMPOSITION_UNREGISTERED: Unregistered businesses cannot claim Input Tax Credit";
        }

        BigDecimal totalTaxable = BigDecimal.ZERO;
        BigDecimal totalCgst = BigDecimal.ZERO;
        BigDecimal totalSgst = BigDecimal.ZERO;
        BigDecimal totalIgst = BigDecimal.ZERO;
        BigDecimal grandTotal = BigDecimal.ZERO;

        List<PurchaseGstItem> items = new ArrayList<>();

        if (request.getItems() != null) {
            for (CreatePurchaseGstRequestDto.PurchaseItemRequest itemReq : request.getItems()) {
                int qty = itemReq.getQuantity() != null && itemReq.getQuantity() > 0 ? itemReq.getQuantity() : 1;
                BigDecimal unitPrice = itemReq.getUnitPrice() != null ? itemReq.getUnitPrice() : BigDecimal.ZERO;
                BigDecimal taxable = itemReq.getTaxableAmount() != null
                        ? itemReq.getTaxableAmount()
                        : unitPrice.multiply(BigDecimal.valueOf(qty)).setScale(2, RoundingMode.HALF_UP);

                BigDecimal rate = itemReq.getGstRate() != null ? itemReq.getGstRate() : BigDecimal.ZERO;

                BigDecimal cgst = itemReq.getCgstAmount() != null ? itemReq.getCgstAmount() : BigDecimal.ZERO;
                BigDecimal sgst = itemReq.getSgstAmount() != null ? itemReq.getSgstAmount() : BigDecimal.ZERO;
                BigDecimal igst = itemReq.getIgstAmount() != null ? itemReq.getIgstAmount() : BigDecimal.ZERO;

                if (cgst.compareTo(BigDecimal.ZERO) == 0 && sgst.compareTo(BigDecimal.ZERO) == 0 && igst.compareTo(BigDecimal.ZERO) == 0 && rate.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal calculatedTax = taxable.multiply(rate).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
                    if (isInterState) {
                        igst = calculatedTax;
                    } else {
                        cgst = calculatedTax.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
                        sgst = calculatedTax.subtract(cgst);
                    }
                }

                BigDecimal lineTax = cgst.add(sgst).add(igst);
                BigDecimal lineTotal = taxable.add(lineTax);

                totalTaxable = totalTaxable.add(taxable);
                totalCgst = totalCgst.add(cgst);
                totalSgst = totalSgst.add(sgst);
                totalIgst = totalIgst.add(igst);
                grandTotal = grandTotal.add(lineTotal);

                items.add(PurchaseGstItem.builder()
                        .tenantId(tenantId)
                        .itemDescription(itemReq.getItemDescription() != null ? itemReq.getItemDescription() : "Item")
                        .hsnCode(itemReq.getHsnCode() != null ? itemReq.getHsnCode() : "6403")
                        .quantity(qty)
                        .taxableValue(taxable)
                        .gstRate(rate)
                        .cgstAmount(cgst)
                        .sgstAmount(sgst)
                        .igstAmount(igst)
                        .totalItemAmount(lineTotal)
                        .build());
            }
        }

        boolean eligible = "ELIGIBLE".equals(itcEligibility);

        PurchaseGstEntry entry = PurchaseGstEntry.builder()
                .tenantId(tenantId)
                .purchaseNumber("PUR-" + System.currentTimeMillis() % 1000000)
                .supplierGstin(request.getSupplierGstin())
                .supplierName(request.getSupplierName())
                .supplierStateCode(supplierState)
                .supplierInvoiceNumber(request.getSupplierInvoiceNumber())
                .supplierInvoiceDate(invDate)
                .placeOfSupplyStateCode(request.getPlaceOfSupply() != null ? request.getPlaceOfSupply() : shopState)
                .supplyType(isInterState ? "INTER_STATE" : "INTRA_STATE")
                .totalTaxableValue(totalTaxable)
                .totalCgst(totalCgst)
                .totalSgst(totalSgst)
                .totalIgst(totalIgst)
                .totalInvoiceAmount(grandTotal)
                .itcEligibility(itcEligibility)
                .eligibleCgst(eligible ? totalCgst : BigDecimal.ZERO)
                .eligibleSgst(eligible ? totalSgst : BigDecimal.ZERO)
                .eligibleIgst(eligible ? totalIgst : BigDecimal.ZERO)
                .uploadedInvoiceDocumentUrl(request.getInvoiceAttachmentUrl())
                .isVerifiedByOwner(true)
                .verifiedBy(performedBy)
                .verifiedAt(Instant.now())
                .status("CONFIRMED")
                .notes(ineligibilityReason)
                .build();

        PurchaseGstEntry saved = purchaseEntryRepository.save(entry);

        for (PurchaseGstItem item : items) {
            item.setPurchaseEntry(saved);
            purchaseItemRepository.save(item);
        }

        auditLogRepository.save(GstAuditLog.builder()
                .tenantId(tenantId)
                .entityType("PURCHASE_GST_ENTRY")
                .entityId(saved.getId() != null ? saved.getId().toString() : "0")
                .actionType("PURCHASE_CONFIRMED")
                .performedBy(performedBy)
                .detailsJson("Created purchase GST entry from supplier " + saved.getSupplierName() + ", Inv #" + saved.getSupplierInvoiceNumber() + ", ITC: " + itcEligibility)
                .build());

        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    tenantId,
                    com.footwear.saas.modules.reports.cache.CacheDomain.GST
            );
        }
        return toDto(saved, items);
    }

    @Transactional
    public PurchaseGstEntryDto verifyPurchase(String tenantId, Long entryId, String performedBy) {
        PurchaseGstEntry entry = purchaseEntryRepository.findById(entryId)
                .orElseThrow(() -> new IllegalArgumentException("Purchase entry not found: " + entryId));

        if (!entry.getTenantId().equals(tenantId)) {
            throw new IllegalArgumentException("Tenant mismatch for purchase entry: " + entryId);
        }

        entry.setIsVerifiedByOwner(true);
        entry.setVerifiedBy(performedBy);
        entry.setVerifiedAt(Instant.now());
        entry.setStatus("CONFIRMED");
        PurchaseGstEntry saved = purchaseEntryRepository.save(entry);

        auditLogRepository.save(GstAuditLog.builder()
                .tenantId(tenantId)
                .entityType("PURCHASE_GST_ENTRY")
                .entityId(saved.getId() != null ? saved.getId().toString() : "0")
                .actionType("PURCHASE_CONFIRMED")
                .performedBy(performedBy)
                .detailsJson("Verified purchase GST entry " + saved.getSupplierInvoiceNumber())
                .build());

        List<PurchaseGstItem> items = purchaseItemRepository.findByPurchaseEntryId(entryId);
        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    tenantId,
                    com.footwear.saas.modules.reports.cache.CacheDomain.GST
            );
        }
        return toDto(saved, items);
    }

    @Transactional(readOnly = true)
    public List<PurchaseGstEntryDto> getPurchases(String tenantId, LocalDate startDate, LocalDate endDate) {
        List<PurchaseGstEntry> entries;
        if (startDate != null && endDate != null) {
            entries = purchaseEntryRepository.findByTenantIdAndDateRange(tenantId, startDate, endDate);
        } else {
            entries = purchaseEntryRepository.findByTenantIdOrderBySupplierInvoiceDateDesc(tenantId);
        }

        return entries.stream()
                .map(p -> toDto(p, purchaseItemRepository.findByPurchaseEntryId(p.getId())))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Optional<PurchaseGstEntryDto> getPurchaseById(String tenantId, Long entryId) {
        return purchaseEntryRepository.findById(entryId)
                .filter(p -> p.getTenantId().equals(tenantId))
                .map(p -> toDto(p, purchaseItemRepository.findByPurchaseEntryId(p.getId())));
    }

    private PurchaseGstEntryDto toDto(PurchaseGstEntry entry, List<PurchaseGstItem> items) {
        List<PurchaseGstItemDto> itemDtos = items != null ? items.stream()
                .map(this::toItemDto)
                .collect(Collectors.toList()) : List.of();

        BigDecimal taxTotal = entry.getTotalCgst().add(entry.getTotalSgst()).add(entry.getTotalIgst());

        return PurchaseGstEntryDto.builder()
                .purchaseEntryId(entry.getId())
                .tenantId(entry.getTenantId())
                .supplierGstin(entry.getSupplierGstin())
                .supplierName(entry.getSupplierName())
                .supplierStateCode(entry.getSupplierStateCode())
                .supplierInvoiceNumber(entry.getSupplierInvoiceNumber())
                .invoiceDate(entry.getSupplierInvoiceDate())
                .placeOfSupply(entry.getPlaceOfSupplyStateCode())
                .isInterState("INTER_STATE".equalsIgnoreCase(entry.getSupplyType()))
                .totalTaxableAmount(entry.getTotalTaxableValue())
                .totalCgstAmount(entry.getTotalCgst())
                .totalSgstAmount(entry.getTotalSgst())
                .totalIgstAmount(entry.getTotalIgst())
                .totalTaxAmount(taxTotal)
                .grandTotal(entry.getTotalInvoiceAmount())
                .itcEligibility(entry.getItcEligibility())
                .ineligibilityReason(entry.getNotes())
                .invoiceAttachmentUrl(entry.getUploadedInvoiceDocumentUrl())
                .ocrExtracted(entry.getOcrExtractedJson() != null)
                .verifiedByOwner(entry.getIsVerifiedByOwner())
                .createdAt(entry.getCreatedAt())
                .items(itemDtos)
                .build();
    }

    private PurchaseGstItemDto toItemDto(PurchaseGstItem item) {
        BigDecimal unitPrice = item.getQuantity() > 0
                ? item.getTaxableValue().divide(BigDecimal.valueOf(item.getQuantity()), 2, java.math.RoundingMode.HALF_UP)
                : item.getTaxableValue();
        return PurchaseGstItemDto.builder()
                .itemId(item.getId())
                .purchaseEntryId(item.getPurchaseEntry() != null ? item.getPurchaseEntry().getId() : null)
                .itemDescription(item.getItemDescription())
                .hsnCode(item.getHsnCode())
                .quantity(item.getQuantity())
                .unitPrice(unitPrice)
                .taxableAmount(item.getTaxableValue())
                .gstRate(item.getGstRate())
                .cgstAmount(item.getCgstAmount())
                .sgstAmount(item.getSgstAmount())
                .igstAmount(item.getIgstAmount())
                .totalTaxAmount(item.getCgstAmount().add(item.getSgstAmount()).add(item.getIgstAmount()))
                .netTotal(item.getTotalItemAmount())
                .build();
    }
}
