package com.footwear.saas.modules.reports.export;

import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.InputStream;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * Enterprise PDF Report Layout Engine for Module 8.
 * Provides consistent branding, Devanagari (Marathi) + Latin typography,
 * repeating headers, multi-page layout, summary KPI callouts, and clean table formatting.
 */
@Component
public class ReportPdfExporter {

    private static final Logger log = LoggerFactory.getLogger(ReportPdfExporter.class);
    private static final ZoneId ASIA_KOLKATA = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm:ss")
            .withZone(ASIA_KOLKATA);

    private BaseFont devanagariBaseFont;
    private BaseFont latinBaseFont;

    public ReportPdfExporter() {
        initFonts();
    }

    private void initFonts() {
        try {
            InputStream is = getClass().getResourceAsStream("/fonts/NotoSansDevanagari-Regular.ttf");
            if (is != null) {
                byte[] fontBytes = is.readAllBytes();
                devanagariBaseFont = BaseFont.createFont(
                        "NotoSansDevanagari-Regular.ttf",
                        BaseFont.IDENTITY_H,
                        BaseFont.EMBEDDED,
                        true,
                        fontBytes,
                        null
                );
                log.info("ReportPdfExporter: Loaded NotoSansDevanagari font successfully.");
            }
        } catch (Exception e) {
            log.warn("ReportPdfExporter: Could not load Devanagari font, falling back to Latin Helvetica: {}", e.getMessage());
        }

        try {
            latinBaseFont = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
        } catch (Exception e) {
            log.error("ReportPdfExporter: Failed to load fallback Latin base font", e);
        }
    }

    public BaseFont getBaseFont() {
        return devanagariBaseFont != null ? devanagariBaseFont : latinBaseFont;
    }

    public BaseFont getLatinBaseFont() {
        return latinBaseFont != null ? latinBaseFont : devanagariBaseFont;
    }

    public Font getFont(float size, int style, Color color) {
        return new Font(getBaseFont(), size, style, color);
    }

    public Font getDevanagariFont(float size, int style, Color color) {
        return new Font(getBaseFont(), size, style, color);
    }

    public Font getLatinFont(float size, int style, Color color) {
        return new Font(getLatinBaseFont(), size, style, color);
    }

    /**
     * Builds a Phrase supporting dual-script rendering: Devanagari glyphs use NotoSansDevanagari
     * and Latin ASCII glyphs use Helvetica, ensuring zero missing glyphs in mixed Marathi/English text.
     */
    public Phrase createPhrase(String text, float size, int style, Color color) {
        if (text == null || text.isEmpty()) {
            return new Phrase("", getLatinFont(size, style, color));
        }
        if (devanagariBaseFont == null) {
            return new Phrase(text, getLatinFont(size, style, color));
        }

        boolean hasDevanagari = false;
        boolean hasLatin = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ((c >= '\u0900' && c <= '\u097F') || c == '\u20B9') {
                hasDevanagari = true;
            } else if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')) {
                hasLatin = true;
            }
        }

        if (!hasDevanagari) {
            return new Phrase(text, getLatinFont(size, style, color));
        }
        if (!hasLatin) {
            return new Phrase(text, getDevanagariFont(size, style, color));
        }

        // Mixed text: segment into Chunks by script
        Phrase phrase = new Phrase();
        StringBuilder sb = new StringBuilder();
        boolean currentDev = (text.charAt(0) >= '\u0900' && text.charAt(0) <= '\u097F') || text.charAt(0) == '\u20B9';

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            boolean isDev = (c >= '\u0900' && c <= '\u097F') || c == '\u20B9';
            boolean isLat = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z');

            if (!isDev && !isLat) {
                sb.append(c);
            } else if (isDev == currentDev) {
                sb.append(c);
            } else {
                if (sb.length() > 0) {
                    Font f = currentDev ? getDevanagariFont(size, style, color) : getLatinFont(size, style, color);
                    phrase.add(new Chunk(sb.toString(), f));
                    sb.setLength(0);
                }
                currentDev = isDev;
                sb.append(c);
            }
        }
        if (sb.length() > 0) {
            Font f = currentDev ? getDevanagariFont(size, style, color) : getLatinFont(size, style, color);
            phrase.add(new Chunk(sb.toString(), f));
        }
        return phrase;
    }

    public static class PdfHeaderFooter extends PdfPageEventHelper {
        private final String shopName;
        private final String reportTitle;
        private final ReportPdfExporter pdfExporter;

        public PdfHeaderFooter(String shopName, String reportTitle, BaseFont baseFont) {
            this(shopName, reportTitle, (ReportPdfExporter) null);
        }

        public PdfHeaderFooter(String shopName, String reportTitle, ReportPdfExporter pdfExporter) {
            this.shopName = shopName != null ? shopName : "Footwear Shop Management";
            this.reportTitle = reportTitle;
            this.pdfExporter = pdfExporter;
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            PdfContentByte cb = writer.getDirectContent();

            // Header (on pages > 1)
            if (writer.getPageNumber() > 1) {
                String headerStr = shopName + " — " + reportTitle;
                Phrase headerPhrase = (pdfExporter != null)
                        ? pdfExporter.createPhrase(headerStr, 8, Font.NORMAL, new Color(100, 116, 139))
                        : new Phrase(headerStr, new Font(Font.HELVETICA, 8, Font.NORMAL, new Color(100, 116, 139)));

                ColumnText.showTextAligned(
                        cb, Element.ALIGN_LEFT,
                        headerPhrase,
                        document.left(), document.top() + 15, 0
                );
            }

            // Footer (all pages)
            String footerText = String.format("Page %d | Generated: %s IST | Footwear Shop Management SaaS",
                    writer.getPageNumber(),
                    DATE_TIME_FORMATTER.format(Instant.now()));

            Phrase footerPhrase = (pdfExporter != null)
                    ? pdfExporter.createPhrase(footerText, 8, Font.NORMAL, new Color(100, 116, 139))
                    : new Phrase(footerText, new Font(Font.HELVETICA, 8, Font.NORMAL, new Color(100, 116, 139)));

            ColumnText.showTextAligned(
                    cb, Element.ALIGN_CENTER,
                    footerPhrase,
                    (document.left() + document.right()) / 2, document.bottom() - 15, 0
            );
        }
    }

    public void addReportTitle(Document doc, String shopName, String reportTitle, String period, String notice) throws DocumentException {
        // Shop Name
        Paragraph pShop = new Paragraph();
        pShop.add(createPhrase(shopName != null ? shopName : "Footwear Shop Management", 16, Font.BOLD, new Color(30, 58, 138)));
        pShop.setSpacingAfter(2f);
        doc.add(pShop);

        // Report Title
        Paragraph pTitle = new Paragraph();
        pTitle.add(createPhrase(reportTitle, 13, Font.BOLD, new Color(15, 23, 42)));
        pTitle.setSpacingAfter(4f);
        doc.add(pTitle);

        // Period & Metadata
        String meta = "Period: " + (period != null ? period : "All Time") +
                "  |  Generated At: " + DATE_TIME_FORMATTER.format(Instant.now()) + " IST";
        Paragraph pMeta = new Paragraph();
        pMeta.add(createPhrase(meta, 9, Font.NORMAL, new Color(71, 85, 105)));
        pMeta.setSpacingAfter(10f);
        doc.add(pMeta);

        // Notice Banner
        if (notice != null && !notice.isBlank()) {
            PdfPTable noticeTable = new PdfPTable(1);
            noticeTable.setWidthPercentage(100f);
            noticeTable.setSpacingAfter(10f);

            PdfPCell cell = new PdfPCell(createPhrase("Notice: " + notice, 8, Font.ITALIC, new Color(185, 28, 28)));
            cell.setBackgroundColor(new Color(254, 242, 242));
            cell.setBorderColor(new Color(252, 165, 165));
            cell.setPadding(6f);
            noticeTable.addCell(cell);
            doc.add(noticeTable);
        }
    }

    public void addSummaryMetrics(Document doc, Map<String, String> metrics) throws DocumentException {
        if (metrics == null || metrics.isEmpty()) return;

        int cols = Math.min(metrics.size(), 4);
        PdfPTable table = new PdfPTable(cols);
        table.setWidthPercentage(100f);
        table.setSpacingAfter(12f);

        for (Map.Entry<String, String> entry : metrics.entrySet()) {
            PdfPCell cell = new PdfPCell();
            cell.setBackgroundColor(new Color(241, 245, 249));
            cell.setBorderColor(new Color(203, 213, 225));
            cell.setPadding(6f);

            Paragraph pLabel = new Paragraph();
            pLabel.add(createPhrase(entry.getKey().toUpperCase(), 7, Font.BOLD, new Color(100, 116, 139)));

            Paragraph pVal = new Paragraph();
            pVal.add(createPhrase(entry.getValue(), 11, Font.BOLD, new Color(15, 23, 42)));

            cell.addElement(pLabel);
            cell.addElement(pVal);

            table.addCell(cell);
        }

        int rem = metrics.size() % cols;
        if (rem != 0) {
            for (int i = 0; i < cols - rem; i++) {
                PdfPCell empty = new PdfPCell();
                empty.setBorder(Rectangle.NO_BORDER);
                table.addCell(empty);
            }
        }

        doc.add(table);
    }

    public PdfPCell createHeaderCell(String text) {
        PdfPCell cell = new PdfPCell(createPhrase(text != null ? text : "", 9, Font.BOLD, Color.WHITE));
        cell.setBackgroundColor(new Color(37, 99, 235)); // Indigo
        cell.setBorderColor(new Color(30, 64, 175));
        cell.setPadding(5f);
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return cell;
    }

    public PdfPCell createDataCell(String text, int alignment, boolean isEvenRow) {
        PdfPCell cell = new PdfPCell(createPhrase(text != null ? text : "-", 8, Font.NORMAL, new Color(30, 41, 59)));
        cell.setBackgroundColor(isEvenRow ? new Color(248, 250, 252) : Color.WHITE);
        cell.setBorderColor(new Color(226, 232, 240));
        cell.setPadding(4.5f);
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return cell;
    }

    public PdfPCell createTotalCell(String text, int alignment) {
        PdfPCell cell = new PdfPCell(createPhrase(text != null ? text : "-", 8, Font.BOLD, new Color(15, 23, 42)));
        cell.setBackgroundColor(new Color(241, 245, 249));
        cell.setBorderColor(new Color(148, 163, 184));
        cell.setPadding(5f);
        cell.setHorizontalAlignment(alignment);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return cell;
    }
}
