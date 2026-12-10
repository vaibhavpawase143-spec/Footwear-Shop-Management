package com.footwear.saas.modules.gst.service;

import com.footwear.saas.modules.gst.dto.CreateCreditDebitNoteRequestDto;
import com.footwear.saas.modules.gst.dto.GstCreditDebitNoteDto;
import com.footwear.saas.modules.gst.dto.GstCreditDebitNoteItemDto;
import com.footwear.saas.modules.gst.entity.GstAuditLog;
import com.footwear.saas.modules.gst.entity.GstCreditDebitNote;
import com.footwear.saas.modules.gst.entity.GstCreditDebitNoteItem;
import com.footwear.saas.modules.gst.entity.GstInvoice;
import com.footwear.saas.modules.gst.repository.GstAuditLogRepository;
import com.footwear.saas.modules.gst.repository.GstCreditDebitNoteItemRepository;
import com.footwear.saas.modules.gst.repository.GstCreditDebitNoteRepository;
import com.footwear.saas.modules.gst.repository.GstInvoiceRepository;
import com.footwear.saas.modules.returns.entity.ProductReturn;
import com.footwear.saas.modules.returns.repository.ProductReturnRepository;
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
public class GstCreditDebitNoteService {

    private final GstCreditDebitNoteRepository noteRepository;
    private final GstCreditDebitNoteItemRepository noteItemRepository;
    private final GstInvoiceRepository invoiceRepository;
    private final ProductReturnRepository returnRepository;
    private final GstSequenceService sequenceService;
    private final GstAuditLogRepository auditLogRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.footwear.saas.modules.reports.cache.ReportCacheInvalidator reportCacheInvalidator;

    @Transactional
    public GstCreditDebitNoteDto createNote(String tenantId, CreateCreditDebitNoteRequestDto request, String performedBy) {
        GstInvoice originalInvoice = invoiceRepository.findByIdAndTenantId(request.getOriginalInvoiceId(), tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Original invoice not found: " + request.getOriginalInvoiceId()));

        LocalDate issueDate = LocalDate.now();
        String rawType = request.getNoteType().trim().toUpperCase();
        String noteType = "CREDIT".equals(rawType) ? "CREDIT_NOTE" : ("DEBIT".equals(rawType) ? "DEBIT_NOTE" : rawType);

        String noteNumber = sequenceService.generateNextNoteNumber(tenantId, noteType, issueDate);
        String financialYear = sequenceService.getCurrentFinancialYear(issueDate);

        BigDecimal totalTaxable = BigDecimal.ZERO;
        BigDecimal totalCgst = BigDecimal.ZERO;
        BigDecimal totalSgst = BigDecimal.ZERO;
        BigDecimal totalIgst = BigDecimal.ZERO;
        BigDecimal grandTotal = BigDecimal.ZERO;

        boolean isInterState = "INTER_STATE".equalsIgnoreCase(originalInvoice.getSupplyType());

        ProductReturn ret = null;
        if (request.getReturnId() != null) {
            ret = returnRepository.findByIdAndTenantId(request.getReturnId(), tenantId)
                    .orElseThrow(() -> new IllegalArgumentException("Return not found for this shop: " + request.getReturnId()));
        }

        List<GstCreditDebitNoteItem> noteItems = new ArrayList<>();

        if (request.getItems() != null) {
            for (CreateCreditDebitNoteRequestDto.NoteItemRequest itemReq : request.getItems()) {
                int qty = itemReq.getQuantity() != null && itemReq.getQuantity() > 0 ? itemReq.getQuantity() : 1;
                BigDecimal unitPrice = itemReq.getUnitPrice() != null ? itemReq.getUnitPrice() : BigDecimal.ZERO;
                BigDecimal rate = itemReq.getGstRate() != null ? itemReq.getGstRate() : BigDecimal.ZERO;

                BigDecimal taxable = unitPrice.multiply(BigDecimal.valueOf(qty)).setScale(2, RoundingMode.HALF_UP);
                BigDecimal itemTax = taxable.multiply(rate).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
                BigDecimal lineTotal = taxable.add(itemTax);

                BigDecimal cgst = BigDecimal.ZERO;
                BigDecimal sgst = BigDecimal.ZERO;
                BigDecimal igst = BigDecimal.ZERO;

                if (itemTax.compareTo(BigDecimal.ZERO) > 0) {
                    if (isInterState) {
                        igst = itemTax;
                    } else {
                        cgst = itemTax.divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
                        sgst = itemTax.subtract(cgst);
                    }
                }

                totalTaxable = totalTaxable.add(taxable);
                totalCgst = totalCgst.add(cgst);
                totalSgst = totalSgst.add(sgst);
                totalIgst = totalIgst.add(igst);
                grandTotal = grandTotal.add(lineTotal);

                noteItems.add(GstCreditDebitNoteItem.builder()
                        .tenantId(tenantId)
                        .productName(itemReq.getItemDescription() != null ? itemReq.getItemDescription() : "Item")
                        .hsnCode(itemReq.getHsnCode() != null ? itemReq.getHsnCode() : "6403")
                        .quantity(qty)
                        .taxableValue(taxable)
                        .gstRate(rate)
                        .cgstAmount(cgst)
                        .sgstAmount(sgst)
                        .igstAmount(igst)
                        .totalItemAdjustment(lineTotal)
                        .build());
            }
        }

        GstCreditDebitNote note = GstCreditDebitNote.builder()
                .tenantId(tenantId)
                .noteType(noteType)
                .noteNumber(noteNumber)
                .financialYear(financialYear)
                .originalGstInvoice(originalInvoice)
                .originalInvoiceNumber(originalInvoice.getInvoiceNumber())
                .originalInvoiceDate(originalInvoice.getCreatedAt() != null ? originalInvoice.getCreatedAt() : Instant.now())
                .productReturn(ret)
                .reason(request.getReason())
                .buyerName(originalInvoice.getBuyerName())
                .buyerGstin(originalInvoice.getBuyerGstin())
                .placeOfSupplyStateCode(originalInvoice.getPlaceOfSupplyStateCode())
                .supplyType(originalInvoice.getSupplyType())
                .totalTaxableValue(totalTaxable)
                .cgstAdjustment(totalCgst)
                .sgstAdjustment(totalSgst)
                .igstAdjustment(totalIgst)
                .totalAdjustmentAmount(grandTotal)
                .issuedBy(performedBy)
                .build();

        GstCreditDebitNote savedNote = noteRepository.save(note);

        for (GstCreditDebitNoteItem item : noteItems) {
            item.setNote(savedNote);
            noteItemRepository.save(item);
        }

        auditLogRepository.save(GstAuditLog.builder()
                .tenantId(tenantId)
                .entityType("CREDIT_DEBIT_NOTE")
                .entityId(savedNote.getId() != null ? savedNote.getId().toString() : "0")
                .actionType("CREDIT_NOTE_ISSUED")
                .performedBy(performedBy)
                .detailsJson("Created " + noteType + " " + noteNumber + " for original invoice " + originalInvoice.getInvoiceNumber())
                .build());

        if (reportCacheInvalidator != null) {
            reportCacheInvalidator.invalidateAfterCommit(
                    tenantId,
                    com.footwear.saas.modules.reports.cache.CacheDomain.GST
            );
        }
        return toDto(savedNote, noteItems);
    }

    @Transactional(readOnly = true)
    public List<GstCreditDebitNoteDto> getNotes(String tenantId, Instant startDate, Instant endDate) {
        List<GstCreditDebitNote> notes;
        if (startDate != null && endDate != null) {
            notes = noteRepository.findByTenantIdAndDateRange(tenantId, startDate, endDate);
        } else {
            notes = noteRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        }

        return notes.stream()
                .map(n -> toDto(n, noteItemRepository.findByNoteId(n.getId())))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Optional<GstCreditDebitNoteDto> getNoteById(String tenantId, Long noteId) {
        return noteRepository.findByIdAndTenantId(noteId, tenantId)
                .map(n -> toDto(n, noteItemRepository.findByNoteIdAndTenantId(n.getId(), tenantId)));
    }

    private GstCreditDebitNoteDto toDto(GstCreditDebitNote note, List<GstCreditDebitNoteItem> items) {
        List<GstCreditDebitNoteItemDto> itemDtos = items != null ? items.stream()
                .map(this::toItemDto)
                .collect(Collectors.toList()) : List.of();

        BigDecimal taxTotal = note.getCgstAdjustment().add(note.getSgstAdjustment()).add(note.getIgstAdjustment());

        return GstCreditDebitNoteDto.builder()
                .noteId(note.getId())
                .tenantId(note.getTenantId())
                .noteType(note.getNoteType())
                .noteNumber(note.getNoteNumber())
                .financialYear(note.getFinancialYear())
                .originalInvoiceId(note.getOriginalGstInvoice() != null ? note.getOriginalGstInvoice().getId() : null)
                .originalInvoiceNumber(note.getOriginalInvoiceNumber())
                .reason(note.getReason())
                .buyerGstin(note.getBuyerGstin())
                .buyerLegalName(note.getBuyerName())
                .placeOfSupply(note.getPlaceOfSupplyStateCode())
                .isInterState("INTER_STATE".equalsIgnoreCase(note.getSupplyType()))
                .totalTaxableAmount(note.getTotalTaxableValue())
                .totalCgstAmount(note.getCgstAdjustment())
                .totalSgstAmount(note.getSgstAdjustment())
                .totalIgstAmount(note.getIgstAdjustment())
                .totalTaxAmount(taxTotal)
                .grandTotal(note.getTotalAdjustmentAmount())
                .noteStatus("ISSUED")
                .createdAt(note.getCreatedAt())
                .items(itemDtos)
                .build();
    }

    private GstCreditDebitNoteItemDto toItemDto(GstCreditDebitNoteItem item) {
        BigDecimal unitPrice = item.getQuantity() > 0
                ? item.getTaxableValue().divide(BigDecimal.valueOf(item.getQuantity()), 2, java.math.RoundingMode.HALF_UP)
                : item.getTaxableValue();
        return GstCreditDebitNoteItemDto.builder()
                .itemId(item.getId())
                .noteId(item.getNote() != null ? item.getNote().getId() : null)
                .productId(null)
                .itemDescription(item.getProductName())
                .hsnCode(item.getHsnCode())
                .quantity(item.getQuantity())
                .unitPrice(unitPrice)
                .taxableAmount(item.getTaxableValue())
                .gstRate(item.getGstRate())
                .cgstAmount(item.getCgstAmount())
                .sgstAmount(item.getSgstAmount())
                .igstAmount(item.getIgstAmount())
                .totalTaxAmount(item.getCgstAmount().add(item.getSgstAmount()).add(item.getIgstAmount()))
                .netTotal(item.getTotalItemAdjustment())
                .build();
    }
}
