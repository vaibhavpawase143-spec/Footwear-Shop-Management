package com.footwear.saas.modules.gst.service;

import com.footwear.saas.modules.gst.entity.GstCreditDebitNoteSequence;
import com.footwear.saas.modules.gst.entity.GstInvoiceSequence;
import com.footwear.saas.modules.gst.repository.GstCreditDebitNoteSequenceRepository;
import com.footwear.saas.modules.gst.repository.GstInvoiceSequenceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Slf4j
@Service
@RequiredArgsConstructor
public class GstSequenceService {

    private final GstInvoiceSequenceRepository invoiceSequenceRepository;
    private final GstCreditDebitNoteSequenceRepository noteSequenceRepository;

    public String getCurrentFinancialYear(LocalDate date) {
        if (date == null) {
            date = LocalDate.now();
        }
        int year = date.getYear();
        int month = date.getMonthValue();

        int startYear;
        int endYearShort;

        if (month >= 4) {
            startYear = year;
            endYearShort = (year + 1) % 100;
        } else {
            startYear = year - 1;
            endYearShort = year % 100;
        }

        return String.format("%d-%02d", startYear, endYearShort);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public String generateNextInvoiceNumber(String tenantId, String invoiceType, LocalDate date) {
        String fy = getCurrentFinancialYear(date);
        String prefix = getPrefixForInvoiceType(invoiceType);

        GstInvoiceSequence sequence = invoiceSequenceRepository
                .findByTenantIdAndTypeAndFyWithLock(tenantId, invoiceType, fy)
                .orElseGet(() -> GstInvoiceSequence.builder()
                        .tenantId(tenantId)
                        .financialYear(fy)
                        .invoiceType(invoiceType)
                        .prefix(prefix)
                        .lastNumber(0L)
                        .build());

        long nextVal = (sequence.getLastNumber() != null ? sequence.getLastNumber() : 0L) + 1L;
        sequence.setLastNumber(nextVal);
        invoiceSequenceRepository.saveAndFlush(sequence);

        return String.format("%s/%s/%04d", prefix, fy, nextVal);
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public String generateNextNoteNumber(String tenantId, String noteType, LocalDate date) {
        String fy = getCurrentFinancialYear(date);
        String prefix = "CREDIT_NOTE".equalsIgnoreCase(noteType) || "CREDIT".equalsIgnoreCase(noteType) ? "CN" : "DN";
        String normalizedType = "CREDIT".equalsIgnoreCase(noteType) ? "CREDIT_NOTE" : ("DEBIT".equalsIgnoreCase(noteType) ? "DEBIT_NOTE" : noteType);

        GstCreditDebitNoteSequence sequence = noteSequenceRepository
                .findByTenantIdAndTypeAndFyWithLock(tenantId, normalizedType, fy)
                .orElseGet(() -> GstCreditDebitNoteSequence.builder()
                        .tenantId(tenantId)
                        .financialYear(fy)
                        .noteType(normalizedType)
                        .prefix(prefix)
                        .lastNumber(0L)
                        .build());

        long nextVal = (sequence.getLastNumber() != null ? sequence.getLastNumber() : 0L) + 1L;
        sequence.setLastNumber(nextVal);
        noteSequenceRepository.saveAndFlush(sequence);

        return String.format("%s/%s/%04d", prefix, fy, nextVal);
    }

    private String getPrefixForInvoiceType(String invoiceType) {
        if ("BILL_OF_SUPPLY".equalsIgnoreCase(invoiceType)) {
            return "BOS";
        } else if ("NON_GST_INVOICE".equalsIgnoreCase(invoiceType)) {
            return "NGI";
        }
        return "TAX";
    }
}
