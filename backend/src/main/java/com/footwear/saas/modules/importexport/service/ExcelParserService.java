package com.footwear.saas.modules.importexport.service;

import com.footwear.saas.modules.catalog.repository.ProductRepository;
import com.footwear.saas.modules.catalog.repository.ProductVariantRepository;
import com.footwear.saas.modules.importexport.dto.ExcelProductRowDto;
import com.footwear.saas.modules.importexport.dto.ExcelVariantRowDto;
import com.footwear.saas.modules.importexport.dto.ImportValidationResultDto;
import org.apache.poi.ss.usermodel.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.math.BigDecimal;
import java.util.*;

@Service
public class ExcelParserService {

    private static final Logger log = LoggerFactory.getLogger(ExcelParserService.class);

    private final ProductRepository productRepository;
    private final ProductVariantRepository variantRepository;

    public ExcelParserService(ProductRepository productRepository, ProductVariantRepository variantRepository) {
        this.productRepository = productRepository;
        this.variantRepository = variantRepository;
    }

    public ImportValidationResultDto parseAndValidate(InputStream inputStream, String tenantId) {
        ImportValidationResultDto result = new ImportValidationResultDto();
        List<ImportValidationResultDto.ValidationErrorDto> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<ExcelProductRowDto> products = new ArrayList<>();
        List<ExcelVariantRowDto> variants = new ArrayList<>();
        Map<String, ExcelProductRowDto> productMap = new LinkedHashMap<>();

        try (Workbook workbook = WorkbookFactory.create(inputStream)) {
            Sheet productSheet = workbook.getSheet("Products");
            if (productSheet == null && workbook.getNumberOfSheets() > 0) {
                productSheet = workbook.getSheetAt(0);
            }
            if (productSheet == null) {
                errors.add(ImportValidationResultDto.ValidationErrorDto.builder()
                        .sheet("General")
                        .rowNum(0)
                        .field("Sheet")
                        .message("Required sheet 'Products' is missing in the Excel file")
                        .build());
                result.setValid(false);
                result.setErrors(errors);
                return result;
            }

            // Parse Products Sheet
            int pLastRowNum = productSheet.getLastRowNum();
            for (int r = 1; r <= pLastRowNum; r++) {
                Row row = productSheet.getRow(r);
                if (row == null || isRowEmpty(row)) continue;

                String articleNo = getCellString(row.getCell(0));
                String name = getCellString(row.getCell(1));
                String brand = getCellString(row.getCell(2));
                String category = getCellString(row.getCell(3));
                String subcategory = getCellString(row.getCell(4));
                String gender = getCellString(row.getCell(5));
                String desc = getCellString(row.getCell(6));

                if (articleNo == null || articleNo.isBlank()) {
                    errors.add(new ImportValidationResultDto.ValidationErrorDto("Products", r + 1, "Article Number", "Article number is required"));
                }
                if (name == null || name.isBlank()) {
                    errors.add(new ImportValidationResultDto.ValidationErrorDto("Products", r + 1, "Product Name", "Product name is required"));
                }
                if (brand == null || brand.isBlank()) {
                    errors.add(new ImportValidationResultDto.ValidationErrorDto("Products", r + 1, "Brand Name", "Brand name is required"));
                }
                if (category == null || category.isBlank()) {
                    errors.add(new ImportValidationResultDto.ValidationErrorDto("Products", r + 1, "Category Name", "Category name is required"));
                }
                if (gender == null || gender.isBlank()) {
                    gender = "UNISEX";
                } else {
                    gender = gender.trim().toUpperCase();
                    if (!Set.of("MEN", "WOMEN", "KIDS", "UNISEX").contains(gender)) {
                        errors.add(new ImportValidationDtoError("Products", r + 1, "Gender", "Gender must be MEN, WOMEN, KIDS, or UNISEX"));
                    }
                }

                if (articleNo != null && !articleNo.isBlank()) {
                    articleNo = articleNo.trim();
                    if (productMap.containsKey(articleNo)) {
                        warnings.add("Duplicate Article Number '" + articleNo + "' in sheet 'Products' at row " + (r + 1) + ". Last one will be used.");
                    }
                    ExcelProductRowDto prodDto = ExcelProductRowDto.builder()
                            .rowNum(r + 1)
                            .articleNumber(articleNo)
                            .name(name != null ? name.trim() : "")
                            .brandName(brand != null ? brand.trim() : "")
                            .categoryName(category != null ? category.trim() : "")
                            .subcategoryName(subcategory != null && !subcategory.isBlank() ? subcategory.trim() : null)
                            .gender(gender)
                            .description(desc != null ? desc.trim() : "")
                            .build();
                    productMap.put(articleNo, prodDto);
                    products.add(prodDto);
                }
            }

            // Parse Variants Sheet
            Sheet variantSheet = workbook.getSheet("Product Variants");
            if (variantSheet == null && workbook.getNumberOfSheets() > 1) {
                variantSheet = workbook.getSheetAt(1);
            }
            if (variantSheet == null) {
                errors.add(new ImportValidationResultDto.ValidationErrorDto("General", 0, "Sheet", "Required sheet 'Product Variants' is missing"));
            } else {
                int vLastRowNum = variantSheet.getLastRowNum();
                Set<String> seenSkusInFile = new HashSet<>();

                for (int r = 1; r <= vLastRowNum; r++) {
                    Row row = variantSheet.getRow(r);
                    if (row == null || isRowEmpty(row)) continue;

                    String articleNo = getCellString(row.getCell(0));
                    String sizeSys = getCellString(row.getCell(1));
                    String sizeVal = getCellString(row.getCell(2));
                    String color = getCellString(row.getCell(3));
                    String sku = getCellString(row.getCell(4));
                    String barcode = getCellString(row.getCell(5));
                    BigDecimal sp = getCellNumeric(row.getCell(6));
                    BigDecimal mrp = getCellNumeric(row.getCell(7));
                    BigDecimal cp = getCellNumeric(row.getCell(8));
                    Integer openingStock = getCellInteger(row.getCell(9));

                    if (articleNo == null || articleNo.isBlank()) {
                        errors.add(new ImportValidationResultDto.ValidationErrorDto("Product Variants", r + 1, "Article Number", "Article number is required"));
                    } else if (!productMap.containsKey(articleNo.trim())) {
                        errors.add(new ImportValidationResultDto.ValidationErrorDto("Product Variants", r + 1, "Article Number", "Article Number '" + articleNo + "' has no matching product in the Products sheet"));
                    }

                    if (sku == null || sku.isBlank()) {
                        errors.add(new ImportValidationResultDto.ValidationErrorDto("Product Variants", r + 1, "SKU", "SKU is required"));
                    } else {
                        sku = sku.trim();
                        if (seenSkusInFile.contains(sku)) {
                            errors.add(new ImportValidationResultDto.ValidationErrorDto("Product Variants", r + 1, "SKU", "Duplicate SKU '" + sku + "' in the upload file"));
                        }
                        seenSkusInFile.add(sku);
                    }

                    if (sizeVal == null || sizeVal.isBlank()) {
                        errors.add(new ImportValidationResultDto.ValidationErrorDto("Product Variants", r + 1, "Size Value", "Size value is required"));
                    }
                    if (color == null || color.isBlank()) {
                        errors.add(new ImportValidationResultDto.ValidationErrorDto("Product Variants", r + 1, "Color", "Color is required"));
                    }
                    if (sp == null || sp.compareTo(BigDecimal.ZERO) < 0) {
                        errors.add(new ImportValidationResultDto.ValidationErrorDto("Product Variants", r + 1, "Selling Price", "Selling price must be >= 0"));
                    }
                    if (mrp == null || mrp.compareTo(BigDecimal.ZERO) < 0) {
                        errors.add(new ImportValidationResultDto.ValidationErrorDto("Product Variants", r + 1, "MRP", "MRP must be >= 0"));
                    }
                    if (sp != null && mrp != null && sp.compareTo(mrp) > 0) {
                        warnings.add("Row " + (r + 1) + ": Selling price (" + sp + ") is greater than MRP (" + mrp + ")");
                    }

                    ExcelVariantRowDto vDto = ExcelVariantRowDto.builder()
                            .rowNum(r + 1)
                            .articleNumber(articleNo != null ? articleNo.trim() : "")
                            .sizeSystemName(sizeSys != null && !sizeSys.isBlank() ? sizeSys.trim().toUpperCase() : "IND")
                            .sizeValue(sizeVal != null ? sizeVal.trim() : "")
                            .color(color != null ? color.trim() : "")
                            .sku(sku != null ? sku : "")
                            .barcode(barcode != null && !barcode.isBlank() ? barcode.trim() : null)
                            .sellingPrice(sp != null ? sp : BigDecimal.ZERO)
                            .mrp(mrp != null ? mrp : BigDecimal.ZERO)
                            .costPrice(cp != null ? cp : BigDecimal.ZERO)
                            .openingStock(openingStock != null && openingStock > 0 ? openingStock : 0)
                            .build();
                    variants.add(vDto);
                }
            }

            // Database Existence Checking (Duplicate Detection)
            int newProductsCount = 0;
            int existingProductsCount = 0;
            for (String artNo : productMap.keySet()) {
                boolean exists = productRepository.findByTenantIdAndArticleNumber(tenantId, artNo).isPresent();
                if (exists) {
                    existingProductsCount++;
                } else {
                    newProductsCount++;
                }
            }

            int newVariantsCount = 0;
            int existingVariantsCount = 0;
            for (ExcelVariantRowDto v : variants) {
                if (v.getSku() != null && !v.getSku().isBlank()) {
                    boolean exists = variantRepository.findByTenantIdAndSku(tenantId, v.getSku()).isPresent();
                    if (exists) {
                        existingVariantsCount++;
                    } else {
                        newVariantsCount++;
                    }
                }
            }

            result.setTotalProducts(productMap.size());
            result.setTotalVariants(variants.size());
            result.setNewProducts(newProductsCount);
            result.setExistingProducts(existingProductsCount);
            result.setNewVariants(newVariantsCount);
            result.setExistingVariants(existingVariantsCount);
            result.setProducts(new ArrayList<>(productMap.values()));
            result.setVariants(variants);
            result.setWarnings(warnings);
            result.setErrors(errors);
            result.setValid(errors.isEmpty());

        } catch (Exception e) {
            log.error("Failed to parse Excel import workbook", e);
            errors.add(new ImportValidationResultDto.ValidationErrorDto("General", 0, "File", "Failed to parse Excel file: " + e.getMessage()));
            result.setValid(false);
            result.setErrors(errors);
        }

        return result;
    }

    private static class ImportValidationDtoError extends ImportValidationResultDto.ValidationErrorDto {
        public ImportValidationDtoError(String sheet, int rowNum, String field, String message) {
            super(sheet, rowNum, field, message);
        }
    }

    private boolean isRowEmpty(Row row) {
        if (row == null) return true;
        for (int c = row.getFirstCellNum(); c < row.getLastCellNum(); c++) {
            Cell cell = row.getCell(c);
            if (cell != null && cell.getCellType() != CellType.BLANK && !getCellString(cell).isBlank()) {
                return false;
            }
        }
        return true;
    }

    private String getCellString(Cell cell) {
        if (cell == null) return "";
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> {
                if (DateUtil.isCellDateFormatted(cell)) {
                    yield cell.getLocalDateTimeCellValue().toString();
                }
                double d = cell.getNumericCellValue();
                if (d == (long) d) {
                    yield String.valueOf((long) d);
                }
                yield String.valueOf(d);
            }
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> {
                try {
                    yield cell.getStringCellValue();
                } catch (Exception e) {
                    yield String.valueOf(cell.getNumericCellValue());
                }
            }
            default -> "";
        };
    }

    private BigDecimal getCellNumeric(Cell cell) {
        if (cell == null) return BigDecimal.ZERO;
        try {
            if (cell.getCellType() == CellType.NUMERIC) {
                return BigDecimal.valueOf(cell.getNumericCellValue());
            } else if (cell.getCellType() == CellType.STRING) {
                String str = cell.getStringCellValue().replaceAll("[^0-9.]", "").trim();
                return str.isEmpty() ? BigDecimal.ZERO : new BigDecimal(str);
            }
        } catch (Exception ignored) {
        }
        return BigDecimal.ZERO;
    }

    private Integer getCellInteger(Cell cell) {
        if (cell == null) return 0;
        try {
            if (cell.getCellType() == CellType.NUMERIC) {
                return (int) cell.getNumericCellValue();
            } else if (cell.getCellType() == CellType.STRING) {
                String str = cell.getStringCellValue().replaceAll("[^0-9]", "").trim();
                return str.isEmpty() ? 0 : Integer.parseInt(str);
            }
        } catch (Exception ignored) {
        }
        return 0;
    }
}
