package com.footwear.saas.modules.importexport.service;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

@Service
public class ExcelTemplateService {

    private static final Logger log = LoggerFactory.getLogger(ExcelTemplateService.class);

    private static final String[] PRODUCT_HEADERS = {
            "Article Number *",
            "Product Name *",
            "Brand Name *",
            "Category Name *",
            "Subcategory Name",
            "Gender * (MEN / WOMEN / KIDS / UNISEX)",
            "Description"
    };

    private static final String[] VARIANT_HEADERS = {
            "Article Number *",
            "Size System * (IND / UK / US / EU)",
            "Size Value * (e.g. 7, 8, 9, 10)",
            "Color * (e.g. Black, Brown, White)",
            "SKU * (Unique Identifier)",
            "Barcode",
            "Selling Price * (₹)",
            "MRP * (₹)",
            "Cost Price (₹)",
            "Initial Opening Stock (New Items Only)"
    };

    public byte[] generateProductImportTemplate() {
        try (Workbook workbook = new XSSFWorkbook()) {
            CellStyle headerStyle = createHeaderStyle(workbook);
            CellStyle instructionStyle = createInstructionStyle(workbook);
            CellStyle numberStyle = workbook.createCellStyle();
            DataFormat dataFormat = workbook.createDataFormat();
            numberStyle.setDataFormat(dataFormat.getFormat("#,##0.00"));

            // 1. Sheet 1: Products
            Sheet productSheet = workbook.createSheet("Products");
            Row prodHeaderRow = productSheet.createRow(0);
            for (int i = 0; i < PRODUCT_HEADERS.length; i++) {
                Cell cell = prodHeaderRow.createCell(i);
                cell.setCellValue(PRODUCT_HEADERS[i]);
                cell.setCellStyle(headerStyle);
            }

            // Sample product row 1
            Row pRow1 = productSheet.createRow(1);
            pRow1.createCell(0).setCellValue("ART-SP-001");
            pRow1.createCell(1).setCellValue("Aero Running Shoes");
            pRow1.createCell(2).setCellValue("Nike");
            pRow1.createCell(3).setCellValue("Footwear");
            pRow1.createCell(4).setCellValue("Sports");
            pRow1.createCell(5).setCellValue("MEN");
            pRow1.createCell(6).setCellValue("Lightweight breathable mesh daily running footwear");

            // Sample product row 2
            Row pRow2 = productSheet.createRow(2);
            pRow2.createCell(0).setCellValue("ART-FL-002");
            pRow2.createCell(1).setCellValue("Classic Leather Loafers");
            pRow2.createCell(2).setCellValue("Bata");
            pRow2.createCell(3).setCellValue("Footwear");
            pRow2.createCell(4).setCellValue("Formal");
            pRow2.createCell(5).setCellValue("MEN");
            pRow2.createCell(6).setCellValue("Genuine leather slip-on office formal shoes");

            for (int i = 0; i < PRODUCT_HEADERS.length; i++) {
                productSheet.autoSizeColumn(i);
            }

            // 2. Sheet 2: Product Variants
            Sheet variantSheet = workbook.createSheet("Product Variants");
            Row varHeaderRow = variantSheet.createRow(0);
            for (int i = 0; i < VARIANT_HEADERS.length; i++) {
                Cell cell = varHeaderRow.createCell(i);
                cell.setCellValue(VARIANT_HEADERS[i]);
                cell.setCellStyle(headerStyle);
            }

            // Sample variant row 1
            Row vRow1 = variantSheet.createRow(1);
            vRow1.createCell(0).setCellValue("ART-SP-001");
            vRow1.createCell(1).setCellValue("IND");
            vRow1.createCell(2).setCellValue("8");
            vRow1.createCell(3).setCellValue("Black");
            vRow1.createCell(4).setCellValue("NIKE-AERO-BLK-8");
            vRow1.createCell(5).setCellValue("8901234500011");
            vRow1.createCell(6).setCellValue(2499.00);
            vRow1.createCell(7).setCellValue(2999.00);
            vRow1.createCell(8).setCellValue(1500.00);
            vRow1.createCell(9).setCellValue(15);

            // Sample variant row 2
            Row vRow2 = variantSheet.createRow(2);
            vRow2.createCell(0).setCellValue("ART-SP-001");
            vRow2.createCell(1).setCellValue("IND");
            vRow2.createCell(2).setCellValue("9");
            vRow2.createCell(3).setCellValue("Black");
            vRow2.createCell(4).setCellValue("NIKE-AERO-BLK-9");
            vRow2.createCell(5).setCellValue("8901234500028");
            vRow2.createCell(6).setCellValue(2499.00);
            vRow2.createCell(7).setCellValue(2999.00);
            vRow2.createCell(8).setCellValue(1500.00);
            vRow2.createCell(9).setCellValue(20);

            // Sample variant row 3
            Row vRow3 = variantSheet.createRow(3);
            vRow3.createCell(0).setCellValue("ART-FL-002");
            vRow3.createCell(1).setCellValue("IND");
            vRow3.createCell(2).setCellValue("8");
            vRow3.createCell(3).setCellValue("Tan Brown");
            vRow3.createCell(4).setCellValue("BATA-LOAF-BRN-8");
            vRow3.createCell(5).setCellValue("8901234500035");
            vRow3.createCell(6).setCellValue(1899.00);
            vRow3.createCell(7).setCellValue(2299.00);
            vRow3.createCell(8).setCellValue(1100.00);
            vRow3.createCell(9).setCellValue(10);

            for (int i = 0; i < VARIANT_HEADERS.length; i++) {
                variantSheet.autoSizeColumn(i);
            }

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            workbook.write(outputStream);
            return outputStream.toByteArray();
        } catch (IOException e) {
            log.error("Failed to generate Excel product import template", e);
            throw new RuntimeException("Could not generate Excel template", e);
        }
    }

    private CellStyle createHeaderStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.WHITE.getIndex());
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.ROYAL_BLUE.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.LEFT);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        return style;
    }

    private CellStyle createInstructionStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setItalic(true);
        font.setColor(IndexedColors.GREY_50_PERCENT.getIndex());
        style.setFont(font);
        return style;
    }
}
