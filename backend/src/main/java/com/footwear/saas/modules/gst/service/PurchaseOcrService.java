package com.footwear.saas.modules.gst.service;

import com.footwear.saas.modules.gst.dto.OcrExtractionResultDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
public class PurchaseOcrService {

    private static final Pattern GSTIN_PATTERN =
            Pattern.compile("\\b([0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1})\\b");

    private static final Pattern INVOICE_NO_PATTERN =
            Pattern.compile("(?i)(?:inv(?:oice)?\\s*(?:no\\.?|#|number|num)?\\s*[:=]\\s*)([A-Z0-9/_-]{3,30})");

    private static final Pattern DATE_PATTERN =
            Pattern.compile("\\b(\\d{2}[-/.]\\d{2}[-/.]\\d{4}|\\d{4}[-/.]\\d{2}[-/.]\\d{2})\\b");

    private static final Pattern TOTAL_AMOUNT_PATTERN =
            Pattern.compile("(?i)(?:total\\s*(?:amount)?|grand\\s*total|net\\s*amount|inv(?:oice)?\\s*val(?:ue)?)\\s*[:=]?\\s*(?:₹|rs\\.?)?\\s*([0-9,]+(?:\\.[0-9]{2})?)");

    private static final Pattern TAXABLE_AMOUNT_PATTERN =
            Pattern.compile("(?i)(?:taxable|taxable\\s*val(?:ue)?|subtotal)\\s*[:=]?\\s*(?:₹|rs\\.?)?\\s*([0-9,]+(?:\\.[0-9]{2})?)");

    /**
     * Extracts structured purchase invoice data from raw text extracted by OCR engine.
     */
    public OcrExtractionResultDto parseInvoiceText(String rawText) {
        if (rawText == null || rawText.isBlank()) {
            return OcrExtractionResultDto.builder()
                    .confidenceScore(0.0)
                    .extractedItems(List.of())
                    .build();
        }

        String supplierGstin = null;
        Matcher gstinMatcher = GSTIN_PATTERN.matcher(rawText);
        if (gstinMatcher.find()) {
            supplierGstin = gstinMatcher.group(1);
        }

        String invoiceNumber = null;
        Matcher invMatcher = INVOICE_NO_PATTERN.matcher(rawText);
        if (invMatcher.find()) {
            invoiceNumber = invMatcher.group(1);
        }

        LocalDate invoiceDate = null;
        Matcher dateMatcher = DATE_PATTERN.matcher(rawText);
        if (dateMatcher.find()) {
            invoiceDate = parseDate(dateMatcher.group(1));
        }

        BigDecimal grandTotal = null;
        Matcher totalMatcher = TOTAL_AMOUNT_PATTERN.matcher(rawText);
        if (totalMatcher.find()) {
            grandTotal = parseAmount(totalMatcher.group(1));
        }

        BigDecimal taxableAmount = null;
        Matcher taxableMatcher = TAXABLE_AMOUNT_PATTERN.matcher(rawText);
        if (taxableMatcher.find()) {
            taxableAmount = parseAmount(taxableMatcher.group(1));
        }

        BigDecimal cgst = BigDecimal.ZERO;
        BigDecimal sgst = BigDecimal.ZERO;
        BigDecimal igst = BigDecimal.ZERO;

        if (grandTotal != null && taxableAmount != null && grandTotal.compareTo(taxableAmount) > 0) {
            BigDecimal diff = grandTotal.subtract(taxableAmount);
            // Default assumption: intra-state split
            cgst = diff.divide(BigDecimal.valueOf(2), 2, java.math.RoundingMode.HALF_UP);
            sgst = diff.subtract(cgst);
        }

        int scoreCount = 0;
        if (supplierGstin != null) scoreCount += 35;
        if (invoiceNumber != null) scoreCount += 25;
        if (invoiceDate != null) scoreCount += 20;
        if (grandTotal != null) scoreCount += 20;

        return OcrExtractionResultDto.builder()
                .supplierGstin(supplierGstin)
                .supplierName(supplierGstin != null ? "Supplier (" + supplierGstin + ")" : "Extracted Supplier")
                .supplierInvoiceNumber(invoiceNumber != null ? invoiceNumber : "INV-AUTO-" + System.currentTimeMillis() % 10000)
                .invoiceDate(invoiceDate != null ? invoiceDate : LocalDate.now())
                .taxableAmount(taxableAmount != null ? taxableAmount : BigDecimal.ZERO)
                .cgstAmount(cgst)
                .sgstAmount(sgst)
                .igstAmount(igst)
                .totalAmount(grandTotal != null ? grandTotal : BigDecimal.ZERO)
                .confidenceScore(scoreCount / 100.0)
                .extractedItems(new ArrayList<>())
                .build();
    }

    private LocalDate parseDate(String dateStr) {
        if (dateStr == null) return null;
        String clean = dateStr.replaceAll("[/.]", "-");
        try {
            if (clean.matches("\\d{2}-\\d{2}-\\d{4}")) {
                return LocalDate.parse(clean, DateTimeFormatter.ofPattern("dd-MM-yyyy"));
            } else if (clean.matches("\\d{4}-\\d{2}-\\d{2}")) {
                return LocalDate.parse(clean, DateTimeFormatter.ofPattern("yyyy-MM-dd"));
            }
        } catch (Exception e) {
            log.warn("Failed to parse OCR date: {}", dateStr);
        }
        return LocalDate.now();
    }

    private BigDecimal parseAmount(String amtStr) {
        if (amtStr == null) return BigDecimal.ZERO;
        try {
            String clean = amtStr.replace(",", "").trim();
            return new BigDecimal(clean);
        } catch (Exception e) {
            log.warn("Failed to parse amount: {}", amtStr);
            return BigDecimal.ZERO;
        }
    }
}
