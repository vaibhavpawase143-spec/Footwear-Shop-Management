package com.footwear.saas.modules.purchase.service;

import com.footwear.saas.common.exception.ResourceNotFoundException;
import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.catalog.repository.ProductVariantRepository;
import com.footwear.saas.modules.locations.dto.LocationDtos.LocationDto;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.purchase.entity.*;
import com.footwear.saas.modules.purchase.repository.GoodsReceiptNoteRepository;
import com.footwear.saas.modules.purchase.repository.PurchaseOrderRepository;
import com.footwear.saas.modules.purchase.repository.SupplierRepository;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.*;
import java.util.List;

@Service
public class PurchasePdfService {

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final GoodsReceiptNoteRepository grnRepository;
    private final SupplierRepository supplierRepository;
    private final ProductVariantRepository variantRepository;
    private final LocationService locationService;
    private final TenantRepository tenantRepository;

    public PurchasePdfService(
            PurchaseOrderRepository purchaseOrderRepository,
            GoodsReceiptNoteRepository grnRepository,
            SupplierRepository supplierRepository,
            ProductVariantRepository variantRepository,
            LocationService locationService,
            TenantRepository tenantRepository
    ) {
        this.purchaseOrderRepository = purchaseOrderRepository;
        this.grnRepository = grnRepository;
        this.supplierRepository = supplierRepository;
        this.variantRepository = variantRepository;
        this.locationService = locationService;
        this.tenantRepository = tenantRepository;
    }

    @Transactional(readOnly = true)
    public byte[] generatePurchaseOrderPdf(String tenantId, Long poId) {
        PurchaseOrder po = purchaseOrderRepository.findByIdAndTenantId(poId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Purchase order not found: " + poId));
        locationService.resolveLocationId(tenantId, po.getLocationId());

        String shopName = tenantRepository.findById(tenantId).map(Tenant::getName).orElse("Footwear Shop");
        Supplier supplier = supplierRepository.findByIdAndTenantId(po.getSupplierId(), tenantId).orElse(null);
        String locName = resolveLocationName(tenantId, po.getLocationId());
        Map<Long, ProductVariant> variantMap = loadVariants(po.getItems().stream().map(PurchaseOrderItem::getVariantId).toList());

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            addTitleBlock(doc, shopName, "PURCHASE ORDER", po.getPoNumber());
            addMetaParagraph(doc,
                    "Supplier: " + (supplier != null ? supplier.getName() + " (" + supplier.getCode() + ")" : "#" + po.getSupplierId())
                            + (supplier != null && supplier.getGstin() != null ? " | GSTIN: " + supplier.getGstin() : "") + "\n"
                            + "Location: " + locName + " | Status: " + po.getStatus() + " | Order Date: " + po.getOrderDate()
                            + (po.getExpectedDate() != null ? " | Expected: " + po.getExpectedDate() : ""));

            PdfPTable table = new PdfPTable(new float[]{1.6f, 2.8f, 1f, 1.2f, 1f, 1.4f});
            table.setWidthPercentage(100);
            for (String h : List.of("SKU", "Product", "Qty", "Unit Cost", "GST %", "Line Total")) {
                table.addCell(headerCell(h));
            }
            for (PurchaseOrderItem item : po.getItems()) {
                ProductVariant v = variantMap.get(item.getVariantId());
                table.addCell(dataCell(v != null ? v.getSku() : String.valueOf(item.getVariantId()), Element.ALIGN_LEFT));
                table.addCell(dataCell(variantLabel(v), Element.ALIGN_LEFT));
                table.addCell(dataCell(String.valueOf(item.getOrderedQty()), Element.ALIGN_RIGHT));
                table.addCell(dataCell(fmt(item.getUnitCost()), Element.ALIGN_RIGHT));
                table.addCell(dataCell(fmt(item.getGstRate()) + "%", Element.ALIGN_RIGHT));
                table.addCell(dataCell(fmt(item.getLineTotal()), Element.ALIGN_RIGHT));
            }
            doc.add(table);

            Paragraph totals = new Paragraph(
                    "\nSubtotal: INR " + fmt(po.getSubtotalAmount())
                            + "   |   Tax: INR " + fmt(po.getTaxAmount())
                            + "   |   Grand Total: INR " + fmt(po.getTotalAmount()),
                    FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10));
            totals.setAlignment(Element.ALIGN_RIGHT);
            doc.add(totals);

            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate Purchase Order PDF", e);
        }
    }

    @Transactional(readOnly = true)
    public byte[] generateGrnPdf(String tenantId, Long grnId) {
        GoodsReceiptNote grn = grnRepository.findByIdAndTenantId(grnId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("GRN not found: " + grnId));
        locationService.resolveLocationId(tenantId, grn.getLocationId());

        String shopName = tenantRepository.findById(tenantId).map(Tenant::getName).orElse("Footwear Shop");
        Supplier supplier = supplierRepository.findByIdAndTenantId(grn.getSupplierId(), tenantId).orElse(null);
        String locName = resolveLocationName(tenantId, grn.getLocationId());
        Map<Long, ProductVariant> variantMap = loadVariants(grn.getItems().stream().map(GrnItem::getVariantId).toList());

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            addTitleBlock(doc, shopName, "GOODS RECEIPT NOTE (GRN)", grn.getGrnNumber());
            addMetaParagraph(doc,
                    "Supplier: " + (supplier != null ? supplier.getName() : "#" + grn.getSupplierId())
                            + (grn.getSupplierInvoiceNumber() != null ? " | Supplier Inv: " + grn.getSupplierInvoiceNumber() : "") + "\n"
                            + "Location: " + locName + " | Received Date: " + grn.getReceivedDate()
                            + " | Received By: " + grn.getReceivedBy());

            PdfPTable table = new PdfPTable(new float[]{1.8f, 3.2f, 1.1f, 1.4f, 1.5f});
            table.setWidthPercentage(100);
            for (String h : List.of("SKU", "Product", "Qty", "Unit Cost", "Line Total")) {
                table.addCell(headerCell(h));
            }
            for (GrnItem item : grn.getItems()) {
                ProductVariant v = variantMap.get(item.getVariantId());
                table.addCell(dataCell(v != null ? v.getSku() : String.valueOf(item.getVariantId()), Element.ALIGN_LEFT));
                table.addCell(dataCell(variantLabel(v), Element.ALIGN_LEFT));
                table.addCell(dataCell(String.valueOf(item.getReceivedQty()), Element.ALIGN_RIGHT));
                table.addCell(dataCell(fmt(item.getUnitCost()), Element.ALIGN_RIGHT));
                table.addCell(dataCell(fmt(item.getLineTotal()), Element.ALIGN_RIGHT));
            }
            doc.add(table);

            Paragraph totals = new Paragraph("\nTotal Received Value: INR " + fmt(grn.getTotalAmount()),
                    FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10));
            totals.setAlignment(Element.ALIGN_RIGHT);
            doc.add(totals);

            doc.close();
            return baos.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate GRN PDF", e);
        }
    }

    @Transactional(readOnly = true)
    public byte[] generateGrnLabelsPdf(String tenantId, Long grnId) {
        return renderStickerSheet(tenantId, expandGrnVariantIds(tenantId, grnId));
    }

    @Transactional(readOnly = true)
    public byte[] generateVariantLabelsPdf(String tenantId, List<Long> variantIds, int copies) {
        return renderStickerSheet(tenantId, expandVariantIds(variantIds, copies));
    }

    @Transactional(readOnly = true)
    public byte[] generateGrnLabelsZpl(String tenantId, Long grnId) {
        return renderZplLabels(tenantId, expandGrnVariantIds(tenantId, grnId));
    }

    @Transactional(readOnly = true)
    public byte[] generateVariantLabelsZpl(String tenantId, List<Long> variantIds, int copies) {
        return renderZplLabels(tenantId, expandVariantIds(variantIds, copies));
    }

    private List<Long> expandGrnVariantIds(String tenantId, Long grnId) {
        GoodsReceiptNote grn = grnRepository.findByIdAndTenantId(grnId, tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("GRN not found: " + grnId));
        locationService.resolveLocationId(tenantId, grn.getLocationId());

        List<Long> expandedVariantIds = new ArrayList<>();
        for (GrnItem item : grn.getItems()) {
            int qty = Math.min(item.getReceivedQty() != null ? item.getReceivedQty() : 1, 100);
            for (int i = 0; i < qty; i++) {
                expandedVariantIds.add(item.getVariantId());
            }
        }
        return expandedVariantIds;
    }

    private List<Long> expandVariantIds(List<Long> variantIds, int copies) {
        if (variantIds == null || variantIds.isEmpty()) {
            throw new IllegalArgumentException("At least one variantId is required");
        }
        int safeCopies = Math.max(1, Math.min(copies, 50));
        List<Long> expanded = new ArrayList<>();
        for (Long vid : variantIds) {
            for (int i = 0; i < safeCopies; i++) {
                expanded.add(vid);
            }
        }
        return expanded;
    }

    private byte[] renderZplLabels(String tenantId, List<Long> variantIds) {
        String shopName = tenantRepository.findById(tenantId).map(Tenant::getName).orElse("Footwear Shop");
        Map<Long, ProductVariant> variantMap = loadVariants(variantIds);

        StringBuilder zpl = new StringBuilder();
        for (Long vid : variantIds) {
            ProductVariant v = variantMap.get(vid);
            if (v == null || !tenantId.equals(v.getTenantId())) {
                continue;
            }
            String title = (v.getProduct() != null ? v.getProduct().getName() : "Footwear")
                    + " | Size " + v.getSizeValue()
                    + (v.getColor() != null ? " | " + v.getColor() : "");
            String mrp = "MRP: INR " + fmt(v.getMrp() != null ? v.getMrp() : v.getSellingPrice());
            String codeVal = (v.getBarcode() != null && !v.getBarcode().isBlank()) ? v.getBarcode() : v.getSku();

            zpl.append("^XA\n")
               .append("^FO30,20^A0N,22,22^FD").append(sanitizeZpl(shopName)).append("^FS\n")
               .append("^FO30,48^A0N,20,20^FD").append(sanitizeZpl(title)).append("^FS\n")
               .append("^FO30,74^A0N,22,22^FD").append(sanitizeZpl(mrp)).append("^FS\n")
               .append("^BY2,2,60^FO30,104^BCN,60,Y,N,N^FD").append(sanitizeZpl(codeVal)).append("^FS\n")
               .append("^XZ\n");
        }
        return zpl.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    private String sanitizeZpl(String text) {
        if (text == null) return "";
        return text.replace("^", " ").replace("~", " ");
    }

    private byte[] renderStickerSheet(String tenantId, List<Long> variantIds) {
        String shopName = tenantRepository.findById(tenantId).map(Tenant::getName).orElse("Footwear Shop");
        Map<Long, ProductVariant> variantMap = loadVariants(variantIds);

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 24, 24, 24, 24);
            PdfWriter writer = PdfWriter.getInstance(doc, baos);
            doc.open();

            PdfPTable grid = new PdfPTable(3);
            grid.setWidthPercentage(100);
            PdfContentByte cb = writer.getDirectContent();

            int count = 0;
            for (Long vid : variantIds) {
                ProductVariant v = variantMap.get(vid);
                if (v == null || !tenantId.equals(v.getTenantId())) {
                    continue;
                }
                PdfPCell cell = new PdfPCell();
                cell.setPadding(8);
                cell.setBorderColor(new Color(203, 213, 225));

                Paragraph header = new Paragraph(shopName, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7));
                Paragraph title = new Paragraph(
                        (v.getProduct() != null ? v.getProduct().getName() : "Footwear")
                                + " | Size " + v.getSizeValue()
                                + (v.getColor() != null ? " | " + v.getColor() : ""),
                        FontFactory.getFont(FontFactory.HELVETICA, 8));
                Paragraph mrp = new Paragraph("MRP: INR " + fmt(v.getMrp() != null ? v.getMrp() : v.getSellingPrice()),
                        FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9));

                cell.addElement(header);
                cell.addElement(title);
                cell.addElement(mrp);

                String codeVal = (v.getBarcode() != null && !v.getBarcode().isBlank()) ? v.getBarcode() : v.getSku();
                Barcode128 barcode128 = new Barcode128();
                barcode128.setCode(codeVal);
                barcode128.setBarHeight(24f);
                barcode128.setFont(null);
                Image barcodeImg = barcode128.createImageWithBarcode(cb, Color.BLACK, Color.BLACK);
                barcodeImg.scaleToFit(140, 28);
                cell.addElement(barcodeImg);

                Paragraph skuP = new Paragraph(v.getSku() + " / " + codeVal, FontFactory.getFont(FontFactory.COURIER, 7));
                cell.addElement(skuP);

                grid.addCell(cell);
                count++;
            }

            if (count == 0) {
                throw new ResourceNotFoundException("No valid variants found for label printing");
            }
            while (count % 3 != 0) {
                PdfPCell empty = new PdfPCell(new Phrase(""));
                empty.setBorder(Rectangle.NO_BORDER);
                grid.addCell(empty);
                count++;
            }

            doc.add(grid);
            doc.close();
            return baos.toByteArray();
        } catch (ResourceNotFoundException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate barcode label PDF", e);
        }
    }

    private void addTitleBlock(Document doc, String shopName, String docTitle, String refNo) throws DocumentException {
        Paragraph title = new Paragraph(shopName + " — " + docTitle, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14));
        Paragraph sub = new Paragraph("Document #: " + refNo, FontFactory.getFont(FontFactory.COURIER_BOLD, 10));
        sub.setSpacingAfter(8);
        doc.add(title);
        doc.add(sub);
    }

    private void addMetaParagraph(Document doc, String text) throws DocumentException {
        Paragraph p = new Paragraph(text, FontFactory.getFont(FontFactory.HELVETICA, 9));
        p.setSpacingAfter(10);
        doc.add(p);
    }

    private PdfPCell headerCell(String text) {
        PdfPCell c = new PdfPCell(new Phrase(text, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE)));
        c.setBackgroundColor(new Color(30, 41, 59));
        c.setPadding(6);
        return c;
    }

    private PdfPCell dataCell(String text, int align) {
        PdfPCell c = new PdfPCell(new Phrase(text != null ? text : "", FontFactory.getFont(FontFactory.HELVETICA, 9)));
        c.setHorizontalAlignment(align);
        c.setPadding(5);
        return c;
    }

    private Map<Long, ProductVariant> loadVariants(Collection<Long> ids) {
        Map<Long, ProductVariant> map = new HashMap<>();
        if (ids != null && !ids.isEmpty()) {
            variantRepository.findAllById(ids).forEach(v -> map.put(v.getId(), v));
        }
        return map;
    }

    private String resolveLocationName(String tenantId, Long locationId) {
        for (LocationDto loc : locationService.listLocations(tenantId)) {
            if (loc.getId().equals(locationId)) {
                return loc.getName();
            }
        }
        return "Location #" + locationId;
    }

    private String variantLabel(ProductVariant v) {
        if (v == null) return "Variant";
        String name = v.getProduct() != null ? v.getProduct().getName() : "Footwear";
        return name + " (Size " + v.getSizeValue() + ", " + v.getColor() + ")";
    }

    private String fmt(BigDecimal v) {
        return v != null ? v.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString() : "0.00";
    }
}
