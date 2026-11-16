package com.footwear.saas.modules.pos.service;

import com.footwear.saas.modules.pos.dto.PublicInvoiceDto;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Service
public class InvoicePdfService {

    private static final Logger log = LoggerFactory.getLogger(InvoicePdfService.class);
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm:ss")
            .withZone(ZoneId.of("Asia/Kolkata"));

    private BaseFont devanagariBaseFont;
    private BaseFont latinBaseFont;

    public InvoicePdfService() {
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
                log.info("Loaded Devanagari font for Marathi & English invoice PDF generation");
            }
        } catch (Exception e) {
            log.warn("Could not load bundled NotoSansDevanagari font, falling back to standard fonts: {}", e.getMessage());
        }

        try {
            latinBaseFont = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
        } catch (Exception e) {
            log.error("Failed to load fallback Latin base font", e);
        }
    }

    public byte[] generateInvoicePdf(PublicInvoiceDto invoice, String publicInvoiceUrl, String lang) {
        boolean useMarathi = "mr".equalsIgnoreCase(lang) || "marathi".equalsIgnoreCase(lang) || "bilingual".equalsIgnoreCase(lang) || lang == null;

        BaseFont primaryFont = (devanagariBaseFont != null) ? devanagariBaseFont : latinBaseFont;

        Font titleFont = new Font(primaryFont, 16, Font.BOLD, new Color(30, 41, 59));
        Font subtitleFont = new Font(primaryFont, 10, Font.NORMAL, new Color(100, 116, 139));
        Font headerFont = new Font(primaryFont, 9, Font.BOLD, new Color(51, 65, 85));
        Font bodyFont = new Font(primaryFont, 8, Font.NORMAL, new Color(51, 65, 85));
        Font bodyBold = new Font(primaryFont, 8, Font.BOLD, new Color(15, 23, 42));
        Font tableHeaderFont = new Font(primaryFont, 8, Font.BOLD, Color.WHITE);
        Font totalFont = new Font(primaryFont, 10, Font.BOLD, new Color(15, 23, 42));

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);

        try {
            PdfWriter writer = PdfWriter.getInstance(document, baos);
            document.open();

            // 1. Header Banner: Store Name & Invoice Title
            PdfPTable headerTable = new PdfPTable(2);
            headerTable.setWidthPercentage(100);
            headerTable.setWidths(new float[]{65f, 35f});

            // Store Details (Left)
            PdfPCell storeCell = new PdfPCell();
            storeCell.setBorder(Rectangle.NO_BORDER);
            storeCell.addElement(new Paragraph(invoice.getStoreName() != null ? invoice.getStoreName().toUpperCase() : "FOOTWEAR SHOP", titleFont));

            if (invoice.getStoreAddress() != null && !invoice.getStoreAddress().isBlank()) {
                storeCell.addElement(new Paragraph(invoice.getStoreAddress(), subtitleFont));
            }
            if (invoice.getStorePhone() != null && !invoice.getStorePhone().isBlank()) {
                storeCell.addElement(new Paragraph("दूरध्वनी / Tel: " + invoice.getStorePhone(), subtitleFont));
            }
            if (invoice.getTaxNumber() != null && !invoice.getTaxNumber().isBlank()) {
                storeCell.addElement(new Paragraph("GSTIN / कर क्र.: " + invoice.getTaxNumber(), bodyBold));
            }
            headerTable.addCell(storeCell);

            // Invoice Title & Meta (Right)
            PdfPCell metaCell = new PdfPCell();
            metaCell.setBorder(Rectangle.NO_BORDER);
            metaCell.setHorizontalAlignment(Element.ALIGN_RIGHT);

            String invoiceTitle = useMarathi ? "कर पावती / TAX INVOICE" : "TAX INVOICE";
            Paragraph titleP = new Paragraph(invoiceTitle, new Font(primaryFont, 14, Font.BOLD, new Color(79, 70, 229)));
            titleP.setAlignment(Element.ALIGN_RIGHT);
            metaCell.addElement(titleP);

            Paragraph invNumP = new Paragraph("पावती क्र. / Inv #: " + invoice.getSaleNumber(), bodyBold);
            invNumP.setAlignment(Element.ALIGN_RIGHT);
            metaCell.addElement(invNumP);

            String dateStr = invoice.getCreatedAt() != null ? DATE_FORMATTER.format(invoice.getCreatedAt()) : "";
            Paragraph dateP = new Paragraph("दिनांक / Date: " + dateStr, bodyFont);
            dateP.setAlignment(Element.ALIGN_RIGHT);
            metaCell.addElement(dateP);

            headerTable.addCell(metaCell);
            document.add(headerTable);

            document.add(new Paragraph(" ")); // Spacer

            // 2. Customer & QR Code Section
            PdfPTable custQrTable = new PdfPTable(2);
            custQrTable.setWidthPercentage(100);
            custQrTable.setWidths(new float[]{70f, 30f});

            PdfPCell custCell = new PdfPCell();
            custCell.setBorder(Rectangle.BOX);
            custCell.setBorderColor(new Color(226, 232, 240));
            custCell.setPadding(8);
            custCell.setBackgroundColor(new Color(248, 250, 252));

            custCell.addElement(new Paragraph(useMarathi ? "ग्राहक तपशील / Customer Details:" : "Customer Details:", headerFont));
            String cName = (invoice.getCustomerName() != null && !invoice.getCustomerName().isBlank()) ? invoice.getCustomerName() : "Walk-in Customer / थेट ग्राहक";
            custCell.addElement(new Paragraph("नाव / Name: " + cName, bodyBold));
            if (invoice.getCustomerPhone() != null && !invoice.getCustomerPhone().isBlank()) {
                custCell.addElement(new Paragraph("मोबाईल / Phone: " + invoice.getCustomerPhone(), bodyFont));
            }
            custQrTable.addCell(custCell);

            // QR Code Cell
            PdfPCell qrCell = new PdfPCell();
            qrCell.setBorder(Rectangle.BOX);
            qrCell.setBorderColor(new Color(226, 232, 240));
            qrCell.setPadding(6);
            qrCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            qrCell.setVerticalAlignment(Element.ALIGN_MIDDLE);

            if (publicInvoiceUrl != null && !publicInvoiceUrl.isBlank()) {
                byte[] qrBytes = generateQrCodeBytes(publicInvoiceUrl, 90, 90);
                if (qrBytes != null) {
                    Image qrImage = Image.getInstance(qrBytes);
                    qrImage.setAlignment(Element.ALIGN_CENTER);
                    qrCell.addElement(qrImage);
                    Paragraph qrLabel = new Paragraph(useMarathi ? "डिजिटल बिलासाठी स्कॅन करा" : "Scan for digital bill", new Font(primaryFont, 6, Font.NORMAL, new Color(100, 116, 139)));
                    qrLabel.setAlignment(Element.ALIGN_CENTER);
                    qrCell.addElement(qrLabel);
                }
            }
            custQrTable.addCell(qrCell);
            document.add(custQrTable);

            document.add(new Paragraph(" ")); // Spacer

            // 3. Line Items Table
            PdfPTable itemsTable = new PdfPTable(7);
            itemsTable.setWidthPercentage(100);
            itemsTable.setWidths(new float[]{8f, 38f, 12f, 10f, 10f, 10f, 12f});

            // Table Headers
            String[] headers = useMarathi ?
                    new String[]{"अ.क्र.\n#", "तपशील / Description", "आकार/रंग\nSize/Color", "नग\nQty", "दर\nRate", "सवलत\nDisc", "एकूण\nTotal"} :
                    new String[]{"#", "Product Description", "Size / Color", "Qty", "Price", "Discount", "Total"};

            Color headerBg = new Color(79, 70, 229); // Indigo 600
            for (String h : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(h, tableHeaderFont));
                cell.setBackgroundColor(headerBg);
                cell.setPadding(5);
                cell.setHorizontalAlignment(Element.ALIGN_CENTER);
                cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
                itemsTable.addCell(cell);
            }

            int index = 1;
            String cur = invoice.getCurrency() != null ? invoice.getCurrency() : "INR";
            String curSymbol = "INR".equals(cur) ? "₹" : "$";

            if (invoice.getItems() != null) {
                for (PublicInvoiceDto.PublicInvoiceItemDto item : invoice.getItems()) {
                    Color rowBg = (index % 2 == 0) ? new Color(248, 250, 252) : Color.WHITE;

                    // #
                    PdfPCell c1 = new PdfPCell(new Phrase(String.valueOf(index++), bodyFont));
                    c1.setHorizontalAlignment(Element.ALIGN_CENTER);
                    c1.setBackgroundColor(rowBg);
                    c1.setPadding(4);
                    itemsTable.addCell(c1);

                    // Description (Product + Brand + SKU)
                    String desc = item.getProductName() + (item.getBrandName() != null ? " (" + item.getBrandName() + ")" : "");
                    if (item.getArticleNumber() != null) desc += "\nArt: " + item.getArticleNumber();
                    PdfPCell c2 = new PdfPCell(new Phrase(desc, bodyFont));
                    c2.setBackgroundColor(rowBg);
                    c2.setPadding(4);
                    itemsTable.addCell(c2);

                    // Size / Color
                    String sc = (item.getSizeValue() != null ? item.getSizeValue() : "") + " / " + (item.getColor() != null ? item.getColor() : "");
                    PdfPCell c3 = new PdfPCell(new Phrase(sc, bodyFont));
                    c3.setHorizontalAlignment(Element.ALIGN_CENTER);
                    c3.setBackgroundColor(rowBg);
                    c3.setPadding(4);
                    itemsTable.addCell(c3);

                    // Qty
                    PdfPCell c4 = new PdfPCell(new Phrase(String.valueOf(item.getQuantity()), bodyFont));
                    c4.setHorizontalAlignment(Element.ALIGN_CENTER);
                    c4.setBackgroundColor(rowBg);
                    c4.setPadding(4);
                    itemsTable.addCell(c4);

                    // Unit Price
                    PdfPCell c5 = new PdfPCell(new Phrase(curSymbol + item.getUnitPrice().setScale(2).toString(), bodyFont));
                    c5.setHorizontalAlignment(Element.ALIGN_RIGHT);
                    c5.setBackgroundColor(rowBg);
                    c5.setPadding(4);
                    itemsTable.addCell(c5);

                    // Discount
                    BigDecimal disc = item.getDiscountAmount() != null ? item.getDiscountAmount() : BigDecimal.ZERO;
                    PdfPCell c6 = new PdfPCell(new Phrase(disc.compareTo(BigDecimal.ZERO) > 0 ? ("-" + curSymbol + disc.setScale(2)) : "-", bodyFont));
                    c6.setHorizontalAlignment(Element.ALIGN_RIGHT);
                    c6.setBackgroundColor(rowBg);
                    c6.setPadding(4);
                    itemsTable.addCell(c6);

                    // Total
                    PdfPCell c7 = new PdfPCell(new Phrase(curSymbol + item.getItemTotal().setScale(2).toString(), bodyBold));
                    c7.setHorizontalAlignment(Element.ALIGN_RIGHT);
                    c7.setBackgroundColor(rowBg);
                    c7.setPadding(4);
                    itemsTable.addCell(c7);
                }
            }
            document.add(itemsTable);

            // 4. Totals and Payment Summary
            PdfPTable summaryTable = new PdfPTable(2);
            summaryTable.setWidthPercentage(100);
            summaryTable.setWidths(new float[]{60f, 40f});

            // Payment modes left cell
            PdfPCell payCell = new PdfPCell();
            payCell.setBorder(Rectangle.NO_BORDER);
            payCell.setPaddingTop(8);
            payCell.addElement(new Paragraph(useMarathi ? "पेमेंट माहिती / Payment Method:" : "Payment Method:", bodyBold));

            if (invoice.getPayments() != null) {
                for (PublicInvoiceDto.PublicPaymentDto p : invoice.getPayments()) {
                    String ref = p.getUpiReference() != null ? " (Ref: " + p.getUpiReference() + ")" : "";
                    payCell.addElement(new Paragraph("• " + p.getPaymentMethod() + ": " + curSymbol + p.getAmount().setScale(2) + ref, bodyFont));
                }
            }
            summaryTable.addCell(payCell);

            // Financial breakdown right cell
            PdfPCell totalsCell = new PdfPCell();
            totalsCell.setBorder(Rectangle.NO_BORDER);
            totalsCell.setPaddingTop(8);

            PdfPTable innerTotals = new PdfPTable(2);
            innerTotals.setWidthPercentage(100);
            innerTotals.setWidths(new float[]{60f, 40f});

            addTotalRow(innerTotals, useMarathi ? "एकूण किंमत / Subtotal:" : "Subtotal:", curSymbol + invoice.getSubtotal().setScale(2), bodyFont);
            if (invoice.getDiscountAmount() != null && invoice.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
                addTotalRow(innerTotals, useMarathi ? "सवलत / Discount:" : "Discount:", "-" + curSymbol + invoice.getDiscountAmount().setScale(2), bodyFont);
            }
            if (invoice.getTaxAmount() != null && invoice.getTaxAmount().compareTo(BigDecimal.ZERO) > 0) {
                addTotalRow(innerTotals, useMarathi ? "जीएसटी / GST / Tax:" : "GST / Tax:", "+" + curSymbol + invoice.getTaxAmount().setScale(2), bodyFont);
            }
            addTotalRow(innerTotals, useMarathi ? "एकूण देय रक्कम / Grand Total:" : "Grand Total:", curSymbol + invoice.getGrandTotal().setScale(2), totalFont);

            totalsCell.addElement(innerTotals);
            summaryTable.addCell(totalsCell);
            document.add(summaryTable);

            // 5. Footer Notes
            document.add(new Paragraph(" "));
            String footerMsg = invoice.getReceiptFooterMessage() != null ? invoice.getReceiptFooterMessage() : "Thank you for shopping with us! No returns after 7 days.";
            Paragraph footerP = new Paragraph(footerMsg, subtitleFont);
            footerP.setAlignment(Element.ALIGN_CENTER);
            document.add(footerP);

            if (invoice.getReceiptHeaderMessage() != null && !invoice.getReceiptHeaderMessage().isBlank()) {
                Paragraph headerMsg = new Paragraph(invoice.getReceiptHeaderMessage(), new Font(primaryFont, 7, Font.ITALIC, new Color(148, 163, 184)));
                headerMsg.setAlignment(Element.ALIGN_CENTER);
                document.add(headerMsg);
            }

            document.close();
            return baos.toByteArray();
        } catch (Exception e) {
            log.error("Error generating invoice PDF for sale {}: {}", invoice.getSaleNumber(), e.getMessage(), e);
            throw new RuntimeException("Failed to generate invoice PDF: " + e.getMessage(), e);
        }
    }

    public byte[] generateQrCodeBytes(String text, int width, int height) {
        try {
            QRCodeWriter qrCodeWriter = new QRCodeWriter();
            BitMatrix bitMatrix = qrCodeWriter.encode(text, BarcodeFormat.QR_CODE, width, height);
            ByteArrayOutputStream pngOutputStream = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(bitMatrix, "PNG", pngOutputStream);
            return pngOutputStream.toByteArray();
        } catch (Exception e) {
            log.error("Failed to generate QR code: {}", e.getMessage());
            return null;
        }
    }

    private void addTotalRow(PdfPTable table, String label, String value, Font font) {
        PdfPCell c1 = new PdfPCell(new Phrase(label, font));
        c1.setBorder(Rectangle.NO_BORDER);
        c1.setPadding(2);
        table.addCell(c1);

        PdfPCell c2 = new PdfPCell(new Phrase(value, font));
        c2.setBorder(Rectangle.NO_BORDER);
        c2.setHorizontalAlignment(Element.ALIGN_RIGHT);
        c2.setPadding(2);
        table.addCell(c2);
    }
}
