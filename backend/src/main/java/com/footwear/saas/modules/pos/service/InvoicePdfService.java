package com.footwear.saas.modules.pos.service;

import com.footwear.saas.modules.billing.dto.BillCustomizationDto;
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
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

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

        // Customization settings
        BillCustomizationDto cust = invoice.getCustomization();
        if (cust == null) {
            cust = createFallbackCustomization();
        }

        Color brandPrimaryColor = parseHexColor(cust.getPrimaryColor(), new Color(79, 70, 229)); // Default Indigo
        int titleFontSize = "LARGE".equalsIgnoreCase(cust.getFontSize()) ? 18 : ("SMALL".equalsIgnoreCase(cust.getFontSize()) ? 14 : 16);
        int bodyFontSize = "LARGE".equalsIgnoreCase(cust.getFontSize()) ? 9 : ("SMALL".equalsIgnoreCase(cust.getFontSize()) ? 7 : 8);

        Font titleFont = new Font(primaryFont, titleFontSize, Font.BOLD, new Color(30, 41, 59));
        Font subtitleFont = new Font(primaryFont, bodyFontSize + 2, Font.NORMAL, new Color(100, 116, 139));
        Font headerFont = new Font(primaryFont, bodyFontSize + 1, Font.BOLD, new Color(51, 65, 85));
        Font bodyFont = new Font(primaryFont, bodyFontSize, Font.NORMAL, new Color(51, 65, 85));
        Font bodyBold = new Font(primaryFont, bodyFontSize, Font.BOLD, new Color(15, 23, 42));
        Font tableHeaderFont = new Font(primaryFont, bodyFontSize, Font.BOLD, Color.WHITE);
        Font totalFont = new Font(primaryFont, bodyFontSize + 2, Font.BOLD, new Color(15, 23, 42));

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 36, 36, 36, 36);

        try {
            PdfWriter writer = PdfWriter.getInstance(document, baos);
            document.open();

            // 1. Logo (if present and configured)
            if (cust.getLogoUrl() != null && !cust.getLogoUrl().isBlank()) {
                Image logoImg = extractImageFromDataUrl(cust.getLogoUrl());
                if (logoImg != null) {
                    float maxWidth = "LARGE".equalsIgnoreCase(cust.getLogoSize()) ? 160f :
                            ("SMALL".equalsIgnoreCase(cust.getLogoSize()) ? 80f : 120f);
                    float maxHeight = "LARGE".equalsIgnoreCase(cust.getLogoSize()) ? 80f :
                            ("SMALL".equalsIgnoreCase(cust.getLogoSize()) ? 40f : 60f);
                    logoImg.scaleToFit(maxWidth, maxHeight);

                    int logoAlignment = "LEFT".equalsIgnoreCase(cust.getLogoPosition()) ? Element.ALIGN_LEFT :
                            ("RIGHT".equalsIgnoreCase(cust.getLogoPosition()) ? Element.ALIGN_RIGHT : Element.ALIGN_CENTER);
                    logoImg.setAlignment(logoAlignment);
                    document.add(logoImg);
                    document.add(new Paragraph(" "));
                }
            }

            // 2. Header Banner: Store Name & Invoice Title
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
            Paragraph titleP = new Paragraph(invoiceTitle, new Font(primaryFont, titleFontSize - 2, Font.BOLD, brandPrimaryColor));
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

            // 3. Customer & Top-Right QR Code Section (if QR in TOP_RIGHT)
            boolean isQrTopRight = "TOP_RIGHT".equalsIgnoreCase(cust.getQrPosition());
            boolean showCustomer = Boolean.TRUE.equals(cust.getShowCustomerDetails());

            if (showCustomer || isQrTopRight) {
                PdfPTable custQrTable = new PdfPTable(isQrTopRight ? 2 : 1);
                custQrTable.setWidthPercentage(100);
                if (isQrTopRight) {
                    custQrTable.setWidths(new float[]{70f, 30f});
                }

                PdfPCell custCell = new PdfPCell();
                custCell.setBorder(Rectangle.BOX);
                custCell.setBorderColor(new Color(226, 232, 240));
                custCell.setPadding(8);
                custCell.setBackgroundColor(new Color(248, 250, 252));

                if (showCustomer) {
                    custCell.addElement(new Paragraph(useMarathi ? "ग्राहक तपशील / Customer Details:" : "Customer Details:", headerFont));
                    String cName = (invoice.getCustomerName() != null && !invoice.getCustomerName().isBlank()) ? invoice.getCustomerName() : "Walk-in Customer / थेट ग्राहक";
                    custCell.addElement(new Paragraph("नाव / Name: " + cName, bodyBold));
                    if (invoice.getCustomerPhone() != null && !invoice.getCustomerPhone().isBlank()) {
                        custCell.addElement(new Paragraph("मोबाईल / Phone: " + invoice.getCustomerPhone(), bodyFont));
                    }
                } else {
                    custCell.addElement(new Paragraph(useMarathi ? "अधिकृत पावती / Official Retail Invoice" : "Official Retail Invoice", bodyBold));
                }
                custQrTable.addCell(custCell);

                if (isQrTopRight) {
                    PdfPCell qrCell = createQrCell(publicInvoiceUrl, cust, primaryFont, useMarathi);
                    custQrTable.addCell(qrCell);
                }
                document.add(custQrTable);
                document.add(new Paragraph(" "));
            }

            // 4. Line Items Table (Dynamic Columns based on field toggles)
            boolean showBrand = Boolean.TRUE.equals(cust.getShowBrand());
            boolean showArticle = Boolean.TRUE.equals(cust.getShowArticleNumber());
            boolean showSku = Boolean.TRUE.equals(cust.getShowSku());
            boolean showSize = Boolean.TRUE.equals(cust.getShowSize());
            boolean showColor = Boolean.TRUE.equals(cust.getShowColor());
            boolean showDiscount = Boolean.TRUE.equals(cust.getShowDiscount());

            PdfPTable itemsTable = new PdfPTable(7);
            itemsTable.setWidthPercentage(100);
            itemsTable.setWidths(new float[]{8f, 38f, 12f, 10f, 10f, 10f, 12f});

            // Table Headers
            String[] headers = useMarathi ?
                    new String[]{"अ.क्र.\n#", "तपशील / Description", "आकार/रंग\nSize/Color", "नग\nQty", "दर\nRate", "सवलत\nDisc", "एकूण\nTotal"} :
                    new String[]{"#", "Product Description", "Size / Color", "Qty", "Price", "Discount", "Total"};

            for (String h : headers) {
                PdfPCell cell = new PdfPCell(new Phrase(h, tableHeaderFont));
                cell.setBackgroundColor(brandPrimaryColor);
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

                    // Description (Product + Brand + Article + SKU)
                    StringBuilder descBuilder = new StringBuilder(item.getProductName());
                    if (showBrand && item.getBrandName() != null && !item.getBrandName().isBlank()) {
                        descBuilder.append(" (").append(item.getBrandName()).append(")");
                    }
                    if (showArticle && item.getArticleNumber() != null && !item.getArticleNumber().isBlank()) {
                        descBuilder.append("\nArt: ").append(item.getArticleNumber());
                    }
                    if (showSku && item.getSku() != null && !item.getSku().isBlank()) {
                        descBuilder.append(" | SKU: ").append(item.getSku());
                    }

                    PdfPCell c2 = new PdfPCell(new Phrase(descBuilder.toString(), bodyFont));
                    c2.setBackgroundColor(rowBg);
                    c2.setPadding(4);
                    itemsTable.addCell(c2);

                    // Size / Color
                    StringBuilder scBuilder = new StringBuilder();
                    if (showSize && item.getSizeValue() != null) scBuilder.append(item.getSizeValue());
                    if (showSize && showColor && item.getSizeValue() != null && item.getColor() != null) scBuilder.append(" / ");
                    if (showColor && item.getColor() != null) scBuilder.append(item.getColor());
                    String sc = scBuilder.length() > 0 ? scBuilder.toString() : "-";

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
                    BigDecimal disc = (showDiscount && item.getDiscountAmount() != null) ? item.getDiscountAmount() : BigDecimal.ZERO;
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

            // 5. Totals and Payment Summary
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
            if (showDiscount && invoice.getDiscountAmount() != null && invoice.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
                addTotalRow(innerTotals, useMarathi ? "सवलत / Discount:" : "Discount:", "-" + curSymbol + invoice.getDiscountAmount().setScale(2), bodyFont);
            }
            if (Boolean.TRUE.equals(cust.getShowTaxBreakdown()) && invoice.getTaxAmount() != null && invoice.getTaxAmount().compareTo(BigDecimal.ZERO) > 0) {
                addTotalRow(innerTotals, useMarathi ? "जीएसटी / GST / Tax:" : "GST / Tax:", "+" + curSymbol + invoice.getTaxAmount().setScale(2), bodyFont);
            }
            addTotalRow(innerTotals, useMarathi ? "एकूण देय रक्कम / Grand Total:" : "Grand Total:", curSymbol + invoice.getGrandTotal().setScale(2), totalFont);

            totalsCell.addElement(innerTotals);
            summaryTable.addCell(totalsCell);
            document.add(summaryTable);

            // 6. QR Code in Bottom Position (if not TOP_RIGHT)
            if (!isQrTopRight && publicInvoiceUrl != null && !publicInvoiceUrl.isBlank()) {
                document.add(new Paragraph(" "));
                PdfPCell bottomQrCell = createQrCell(publicInvoiceUrl, cust, primaryFont, useMarathi);
                PdfPTable bottomQrTable = new PdfPTable(1);
                bottomQrTable.setWidthPercentage(40);
                bottomQrTable.setHorizontalAlignment(
                        "BOTTOM_LEFT".equalsIgnoreCase(cust.getQrPosition()) ? Element.ALIGN_LEFT :
                                ("BOTTOM_RIGHT".equalsIgnoreCase(cust.getQrPosition()) ? Element.ALIGN_RIGHT : Element.ALIGN_CENTER)
                );
                bottomQrTable.addCell(bottomQrCell);
                document.add(bottomQrTable);
            }

            // 7. Footer Notes & Messages
            document.add(new Paragraph(" "));

            // Thank you message
            String thankYou = cust.getThankYouMessage();
            if (thankYou != null && !thankYou.isBlank()) {
                Paragraph tyP = new Paragraph(thankYou, subtitleFont);
                tyP.setAlignment("LEFT".equalsIgnoreCase(cust.getTextAlignment()) ? Element.ALIGN_LEFT : Element.ALIGN_CENTER);
                document.add(tyP);
            }

            // Return & Exchange Policy (if enabled)
            if (Boolean.TRUE.equals(cust.getShowReturnPolicy()) && cust.getReturnPolicyText() != null && !cust.getReturnPolicyText().isBlank()) {
                Paragraph polP = new Paragraph(cust.getReturnPolicyText(), new Font(primaryFont, bodyFontSize, Font.ITALIC, new Color(100, 116, 139)));
                polP.setAlignment("LEFT".equalsIgnoreCase(cust.getTextAlignment()) ? Element.ALIGN_LEFT : Element.ALIGN_CENTER);
                document.add(polP);
            }

            // Custom Footer Message
            if (cust.getFooterMessage() != null && !cust.getFooterMessage().isBlank()) {
                Paragraph footP = new Paragraph(cust.getFooterMessage(), new Font(primaryFont, bodyFontSize - 1, Font.NORMAL, new Color(148, 163, 184)));
                footP.setAlignment("LEFT".equalsIgnoreCase(cust.getTextAlignment()) ? Element.ALIGN_LEFT : Element.ALIGN_CENTER);
                document.add(footP);
            }

            // Header custom note (if set)
            if (cust.getHeaderMessage() != null && !cust.getHeaderMessage().isBlank()) {
                Paragraph headerMsg = new Paragraph(cust.getHeaderMessage(), new Font(primaryFont, bodyFontSize - 1, Font.ITALIC, new Color(148, 163, 184)));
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

    public byte[] generateSampleInvoicePdf(BillCustomizationDto customization, String lang) {
        PublicInvoiceDto sample = PublicInvoiceDto.builder()
                .storeName("SHREE RAM FOOTWEAR & LEATHER MART")
                .storeAddress("Shop #12, MG Road, Shivaji Nagar, Pune, Maharashtra 411005")
                .storePhone("+91 98220 12345")
                .storeEmail("contact@shreeramfootwear.in")
                .taxNumber("27AAAPL1234C1ZV")
                .currency("INR")
                .saleNumber("INV-2026-SAMPLE")
                .createdAt(Instant.now())
                .customerName("Rahul Sharma")
                .customerPhone("+91 98765 43210")
                .subtotal(new BigDecimal("3499.00"))
                .discountAmount(new BigDecimal("350.00"))
                .taxAmount(new BigDecimal("157.45"))
                .grandTotal(new BigDecimal("3306.45"))
                .customization(customization)
                .items(List.of(
                        PublicInvoiceDto.PublicInvoiceItemDto.builder()
                                .productName("Air Cushion Pro Running Shoes")
                                .brandName("Sparx")
                                .articleNumber("SX-RUN-802")
                                .sizeValue("UK 9")
                                .color("Midnight Blue")
                                .sku("SPX-BLU-09")
                                .quantity(1)
                                .unitPrice(new BigDecimal("2199.00"))
                                .discountAmount(new BigDecimal("200.00"))
                                .itemTotal(new BigDecimal("1999.00"))
                                .build(),
                        PublicInvoiceDto.PublicInvoiceItemDto.builder()
                                .productName("Handcrafted Leather Oxford Formal")
                                .brandName("Red Chief")
                                .articleNumber("RC-OXF-401")
                                .sizeValue("UK 8")
                                .color("Tan Brown")
                                .sku("RC-TAN-08")
                                .quantity(1)
                                .unitPrice(new BigDecimal("1300.00"))
                                .discountAmount(new BigDecimal("150.00"))
                                .itemTotal(new BigDecimal("1150.00"))
                                .build()
                ))
                .payments(List.of(
                        PublicInvoiceDto.PublicPaymentDto.builder()
                                .paymentMethod("UPI")
                                .amount(new BigDecimal("3306.45"))
                                .upiReference("UPI/2026/09876543")
                                .createdAt(Instant.now())
                                .build()
                ))
                .build();

        return generateInvoicePdf(sample, "https://footwear.saas/public/invoice/sample-preview-token", lang);
    }

    private PdfPCell createQrCell(String publicInvoiceUrl, BillCustomizationDto cust, BaseFont primaryFont, boolean useMarathi) {
        PdfPCell qrCell = new PdfPCell();
        qrCell.setBorder(Rectangle.BOX);
        qrCell.setBorderColor(new Color(226, 232, 240));
        qrCell.setPadding(6);
        qrCell.setHorizontalAlignment(Element.ALIGN_CENTER);
        qrCell.setVerticalAlignment(Element.ALIGN_MIDDLE);

        if (publicInvoiceUrl != null && !publicInvoiceUrl.isBlank()) {
            int qrPixels = "LARGE".equalsIgnoreCase(cust.getQrSize()) ? 120 :
                    ("SMALL".equalsIgnoreCase(cust.getQrSize()) ? 60 : 90);
            byte[] qrBytes = generateQrCodeBytes(publicInvoiceUrl, qrPixels, qrPixels);
            if (qrBytes != null) {
                try {
                    Image qrImage = Image.getInstance(qrBytes);
                    qrImage.setAlignment(Element.ALIGN_CENTER);
                    qrCell.addElement(qrImage);
                    String label = (cust.getQrCustomText() != null && !cust.getQrCustomText().isBlank())
                            ? cust.getQrCustomText()
                            : (useMarathi ? "डिजिटल बिलासाठी स्कॅन करा" : "Scan for digital bill");
                    Paragraph qrLabel = new Paragraph(label, new Font(primaryFont, 6, Font.NORMAL, new Color(100, 116, 139)));
                    qrLabel.setAlignment(Element.ALIGN_CENTER);
                    qrCell.addElement(qrLabel);
                } catch (Exception e) {
                    log.warn("Failed to attach QR image to cell: {}", e.getMessage());
                }
            }
        }
        return qrCell;
    }

    private Image extractImageFromDataUrl(String dataUrl) {
        if (dataUrl == null || !dataUrl.startsWith("data:image/")) {
            return null;
        }
        try {
            int commaIdx = dataUrl.indexOf(',');
            if (commaIdx > 0) {
                String base64 = dataUrl.substring(commaIdx + 1);
                byte[] decoded = Base64.getDecoder().decode(base64);
                return Image.getInstance(decoded);
            }
        } catch (Exception e) {
            log.warn("Could not decode logo image from data URL: {}", e.getMessage());
        }
        return null;
    }

    private Color parseHexColor(String hex, Color defaultColor) {
        if (hex == null || !hex.startsWith("#")) return defaultColor;
        try {
            return Color.decode(hex);
        } catch (Exception e) {
            return defaultColor;
        }
    }

    private BillCustomizationDto createFallbackCustomization() {
        return BillCustomizationDto.builder()
                .primaryColor("#4F46E5")
                .fontSize("MEDIUM")
                .fontStyle("MODERN")
                .logoPosition("CENTER")
                .logoSize("MEDIUM")
                .qrPosition("TOP_RIGHT")
                .qrSize("MEDIUM")
                .showBrand(true)
                .showArticleNumber(true)
                .showSku(true)
                .showSize(true)
                .showColor(true)
                .showCustomerDetails(true)
                .showTaxBreakdown(true)
                .showMrp(true)
                .showDiscount(true)
                .showReturnPolicy(true)
                .thankYouMessage("आमच्या दुकानाला भेट दिल्याबद्दल धन्यवाद! परत या! / Thank you for shopping with us! Visit again!")
                .returnPolicyText("वस्तू बदलून मिळण्याची मुदत ७ दिवस राहील. मूळ पावती व बॉक्स आवश्यक. / Goods once sold can be exchanged within 7 days with original bill and box.")
                .qrCustomText("डिजिटल बिलासाठी स्कॅन करा / Scan for digital bill")
                .build();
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
