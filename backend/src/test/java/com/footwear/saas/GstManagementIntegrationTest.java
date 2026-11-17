package com.footwear.saas;

import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.gst.dto.*;
import com.footwear.saas.modules.gst.entity.*;
import com.footwear.saas.modules.gst.repository.*;
import com.footwear.saas.modules.gst.service.*;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.multitenancy.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
public class GstManagementIntegrationTest {

    @Autowired
    private GstSettingsService settingsService;

    @Autowired
    private GstRateManagementService rateManagementService;

    @Autowired
    private GstCalculationService calculationService;

    @Autowired
    private GstSequenceService sequenceService;

    @Autowired
    private GstInvoiceService invoiceService;

    @Autowired
    private GstCreditDebitNoteService creditDebitNoteService;

    @Autowired
    private PurchaseGstService purchaseGstService;

    @Autowired
    private PurchaseOcrService purchaseOcrService;

    @Autowired
    private GstReportService reportService;

    @Autowired
    private ShopGstHistoryRepository historyRepository;

    @Autowired
    private GstAuditLogRepository auditLogRepository;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private UserRepository userRepository;

    private String tenantId;
    private String username;

    @BeforeEach
    void setUp() {
        tenantId = "tenant-" + UUID.randomUUID();
        username = "owner_test";

        Tenant tenant = Tenant.builder()
                .id(tenantId)
                .name("Apex Shoes Store")
                .subdomain("apex-" + UUID.randomUUID())
                .status("ACTIVE")
                .build();
        tenantRepository.save(tenant);

        TenantContext.setTenantId(tenantId);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("1. Shop GST Settings: Validation, State Code Derivation and Transition History")
    void testShopGstSettingsValidationAndStateCodeDerivation() {
        ShopGstSettingDto initial = settingsService.getSettings(tenantId);
        assertThat(initial.getGstRegistrationType()).isEqualTo("UNREGISTERED");

        assertThatThrownBy(() -> settingsService.updateSettings(
                tenantId,
                UpdateGstSettingRequestDto.builder()
                        .gstRegistrationType("REGULAR")
                        .gstin("INVALID_GSTIN")
                        .build(),
                username
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid GSTIN format");

        String validGstin = "27ABCDE1234F1Z5";
        ShopGstSettingDto updated = settingsService.updateSettings(
                tenantId,
                UpdateGstSettingRequestDto.builder()
                        .gstRegistrationType("REGULAR")
                        .gstin(validGstin)
                        .legalBusinessName("Apex Footwear Pvt Ltd")
                        .tradeName("Apex Shoes")
                        .registeredAddress("Shop 4, MG Road, Pune, Maharashtra")
                        .defaultCalculationMode("EXCLUSIVE")
                        .isEnabled(true)
                        .build(),
                username
        );

        assertThat(updated.getGstRegistrationType()).isEqualTo("REGULAR");
        assertThat(updated.getGstin()).isEqualTo(validGstin);
        assertThat(updated.getStateCode()).isEqualTo("27");
        assertThat(updated.getStateName()).isEqualTo("Maharashtra");

        List<ShopGstHistory> historyList = historyRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        assertThat(historyList).isNotEmpty();
        assertThat(historyList.get(0).getNewRegistrationType()).isEqualTo("REGULAR");
    }

    @Test
    @DisplayName("2. GST Rate Hierarchy: Custom Rates, Category Defaults, and Product Overrides")
    void testGstRateHierarchyAndCustomRate() {
        List<GstRateDto> rates = rateManagementService.getAvailableRates(tenantId);
        assertThat(rates).extracting(GstRateDto::getRatePercentage)
                .contains(new BigDecimal("0.00"), new BigDecimal("5.00"), new BigDecimal("12.00"), new BigDecimal("18.00"), new BigDecimal("28.00"));

        GstRateDto customRate = rateManagementService.createCustomRate(
                tenantId,
                CreateCustomRateDto.builder()
                        .ratePercentage(new BigDecimal("6.50"))
                        .displayName("6.5% Footwear Special")
                        .build(),
                username
        );
        assertThat(customRate.getRatePercentage()).isEqualByComparingTo("6.50");

        Long categoryId = 991L;
        Long productId = 881L;

        BigDecimal defaultCategoryRate = rateManagementService.resolveEffectiveRate(tenantId, null, categoryId);
        String defaultCategoryHsn = rateManagementService.resolveEffectiveHsn(tenantId, null, categoryId);
        assertThat(defaultCategoryRate).isEqualByComparingTo("12.00");
        assertThat(defaultCategoryHsn).isEqualTo("6403");

        BigDecimal effectiveProductRate = rateManagementService.resolveEffectiveRate(tenantId, productId, categoryId);
        assertThat(effectiveProductRate).isEqualByComparingTo("12.00");
    }

    @Test
    @DisplayName("3. GST Calculation Engine: Intra-State, Inter-State, Pre-GST Discount, Inclusive & Exclusive")
    void testGstCalculationEngineIntraAndInterStateInclusiveExclusive() {
        settingsService.updateSettings(
                tenantId,
                UpdateGstSettingRequestDto.builder()
                        .gstRegistrationType("REGULAR")
                        .gstin("27ABCDE1234F1Z5")
                        .legalBusinessName("Apex Footwear")
                        .defaultCalculationMode("EXCLUSIVE")
                        .build(),
                username
        );

        Long productId = 101L;
        Long categoryId = 201L;

        GstCalculationResultDto intraResult = calculationService.calculateInvoiceGst(
                tenantId,
                "27",
                List.of(GstCalculationItemRequestDto.builder()
                        .productId(productId)
                        .categoryId(categoryId)
                        .productName("Leather Oxford Shoes")
                        .quantity(2)
                        .unitPrice(new BigDecimal("1000.00"))
                        .discountAmount(new BigDecimal("200.00"))
                        .calculationModeOverride("EXCLUSIVE")
                        .build())
        );

        assertThat(intraResult.getIsInterState()).isFalse();
        assertThat(intraResult.getTotalTaxableAmount()).isEqualByComparingTo("1800.00");
        assertThat(intraResult.getTotalCgstAmount()).isEqualByComparingTo("108.00");
        assertThat(intraResult.getTotalSgstAmount()).isEqualByComparingTo("108.00");
        assertThat(intraResult.getTotalIgstAmount()).isEqualByComparingTo("0.00");
        assertThat(intraResult.getTotalTaxAmount()).isEqualByComparingTo("216.00");
        assertThat(intraResult.getGrandTotal()).isEqualByComparingTo("2016.00");

        GstCalculationResultDto interResult = calculationService.calculateInvoiceGst(
                tenantId,
                "24",
                List.of(GstCalculationItemRequestDto.builder()
                        .productId(productId)
                        .categoryId(categoryId)
                        .productName("Sports Running Shoes")
                        .quantity(1)
                        .unitPrice(new BigDecimal("1120.00"))
                        .discountAmount(BigDecimal.ZERO)
                        .calculationModeOverride("INCLUSIVE")
                        .build())
        );

        assertThat(interResult.getIsInterState()).isTrue();
        assertThat(interResult.getTotalTaxableAmount()).isEqualByComparingTo("1000.00");
        assertThat(interResult.getTotalIgstAmount()).isEqualByComparingTo("120.00");
        assertThat(interResult.getTotalCgstAmount()).isEqualByComparingTo("0.00");
        assertThat(interResult.getTotalSgstAmount()).isEqualByComparingTo("0.00");
        assertThat(interResult.getGrandTotal()).isEqualByComparingTo("1120.00");
    }

    @Test
    @DisplayName("4. Invoice Management: Gapless FY Numbering, Cancellation Without Number Reuse")
    void testInvoiceNumberingGaplessFYSequenceAndNoReuseOnCancel() {
        settingsService.updateSettings(
                tenantId,
                UpdateGstSettingRequestDto.builder()
                        .gstRegistrationType("REGULAR")
                        .gstin("27ABCDE1234F1Z5")
                        .build(),
                username
        );

        GstInvoiceDto inv1 = invoiceService.createInvoice(
                tenantId,
                CreateGstInvoiceRequestDto.builder()
                        .buyerLegalName("Customer One")
                        .buyerStateCode("27")
                        .items(List.of(GstCalculationItemRequestDto.builder()
                                .quantity(1)
                                .unitPrice(new BigDecimal("500.00"))
                                .build()))
                        .build(),
                username
        );
        assertThat(inv1.getInvoiceNumber()).contains("/0001");
        assertThat(inv1.getInvoiceStatus()).isEqualTo("ACTIVE");

        GstInvoiceDto cancelled = invoiceService.cancelInvoice(
                tenantId,
                inv1.getInvoiceId(),
                CancelGstInvoiceRequestDto.builder().reason("Customer cancelled order").build(),
                username
        );
        assertThat(cancelled.getInvoiceStatus()).isEqualTo("CANCELLED");
        assertThat(cancelled.getCancellationReason()).isEqualTo("Customer cancelled order");

        GstInvoiceDto inv2 = invoiceService.createInvoice(
                tenantId,
                CreateGstInvoiceRequestDto.builder()
                        .buyerLegalName("Customer Two")
                        .buyerStateCode("27")
                        .items(List.of(GstCalculationItemRequestDto.builder()
                                .quantity(1)
                                .unitPrice(new BigDecimal("700.00"))
                                .build()))
                        .build(),
                username
        );
        assertThat(inv2.getInvoiceNumber()).contains("/0002");
        assertThat(inv2.getInvoiceNumber()).isNotEqualTo(inv1.getInvoiceNumber());
    }

    @Test
    @DisplayName("5. Credit/Debit Notes: Sequence Generation and Output Tax Reversal")
    void testCreditDebitNoteTaxReversal() {
        settingsService.updateSettings(
                tenantId,
                UpdateGstSettingRequestDto.builder()
                        .gstRegistrationType("REGULAR")
                        .gstin("27ABCDE1234F1Z5")
                        .build(),
                username
        );

        GstInvoiceDto originalInv = invoiceService.createInvoice(
                tenantId,
                CreateGstInvoiceRequestDto.builder()
                        .buyerLegalName("Wholesale Buyer")
                        .buyerStateCode("27")
                        .items(List.of(GstCalculationItemRequestDto.builder()
                                .quantity(10)
                                .unitPrice(new BigDecimal("1000.00"))
                                .build()))
                        .build(),
                username
        );

        GstCreditDebitNoteDto cn = creditDebitNoteService.createNote(
                tenantId,
                CreateCreditDebitNoteRequestDto.builder()
                        .originalInvoiceId(originalInv.getInvoiceId())
                        .noteType("CREDIT")
                        .reason("Damaged goods returned")
                        .items(List.of(CreateCreditDebitNoteRequestDto.NoteItemRequest.builder()
                                .itemDescription("Returned Shoes")
                                .hsnCode("6403")
                                .quantity(2)
                                .unitPrice(new BigDecimal("1000.00"))
                                .gstRate(new BigDecimal("12.00"))
                                .build()))
                        .build(),
                username
        );

        assertThat(cn.getNoteNumber()).contains("CN/");
        assertThat(cn.getNoteNumber()).contains("/0001");
        assertThat(cn.getTotalTaxableAmount()).isEqualByComparingTo("2000.00");
        assertThat(cn.getTotalTaxAmount()).isEqualByComparingTo("240.00");
        assertThat(cn.getTotalCgstAmount()).isEqualByComparingTo("120.00");
        assertThat(cn.getTotalSgstAmount()).isEqualByComparingTo("120.00");
        assertThat(cn.getGrandTotal()).isEqualByComparingTo("2240.00");
    }

    @Test
    @DisplayName("6. Input Tax Credit (ITC) Rules: Regular Eligible, Composition/Unregistered Ineligible")
    void testInputTaxCreditStrictEligibilityRule() {
        settingsService.updateSettings(
                tenantId,
                UpdateGstSettingRequestDto.builder()
                        .gstRegistrationType("REGULAR")
                        .gstin("27ABCDE1234F1Z5")
                        .build(),
                username
        );

        PurchaseGstEntryDto regularPurchase = purchaseGstService.createPurchaseEntry(
                tenantId,
                CreatePurchaseGstRequestDto.builder()
                        .supplierGstin("27ZZZZZ9999Z1Z1")
                        .supplierName("National Sole Suppliers")
                        .supplierInvoiceNumber("SUP-001")
                        .invoiceDate(LocalDate.now())
                        .items(List.of(CreatePurchaseGstRequestDto.PurchaseItemRequest.builder()
                                .itemDescription("Rubber Outsoles")
                                .hsnCode("6406")
                                .quantity(100)
                                .unitPrice(new BigDecimal("100.00"))
                                .gstRate(new BigDecimal("18.00"))
                                .build()))
                        .build(),
                username
        );
        assertThat(regularPurchase.getItcEligibility()).isEqualTo("ELIGIBLE");

        String compTenant = "tenant-comp-" + UUID.randomUUID();
        Tenant compTenantEntity = Tenant.builder()
                .id(compTenant)
                .name("Composition Store")
                .subdomain("comp-" + UUID.randomUUID())
                .status("ACTIVE")
                .build();
        tenantRepository.save(compTenantEntity);

        TenantContext.setTenantId(compTenant);
        settingsService.updateSettings(
                compTenant,
                UpdateGstSettingRequestDto.builder()
                        .gstRegistrationType("COMPOSITION")
                        .gstin("27CCCCC1111C1Z1")
                        .build(),
                username
        );

        PurchaseGstEntryDto compPurchase = purchaseGstService.createPurchaseEntry(
                compTenant,
                CreatePurchaseGstRequestDto.builder()
                        .supplierGstin("27ZZZZZ9999Z1Z1")
                        .supplierName("National Sole Suppliers")
                        .supplierInvoiceNumber("SUP-002")
                        .invoiceDate(LocalDate.now())
                        .items(List.of(CreatePurchaseGstRequestDto.PurchaseItemRequest.builder()
                                .itemDescription("Shoe Laces")
                                .hsnCode("6406")
                                .quantity(50)
                                .unitPrice(new BigDecimal("50.00"))
                                .gstRate(new BigDecimal("12.00"))
                                .build()))
                        .build(),
                username
        );
        assertThat(compPurchase.getItcEligibility()).isEqualTo("INELIGIBLE_COMPOSITION_UNREGISTERED");
        assertThat(compPurchase.getIneligibilityReason()).contains("INELIGIBLE_COMPOSITION_UNREGISTERED");
    }

    @Test
    @DisplayName("7. Purchase OCR Heuristic Parsing: Extracts GSTIN, Invoice No, Date, Amounts")
    void testPurchaseOcrHeuristicParsing() {
        String sampleInvoiceOcr = """
                TAX INVOICE
                SUPPLIER: RELIANCE FOOTWEAR SUPPLIERS
                GSTIN: 27AABCR1234M1Z8
                Invoice No: INV/2026/9821
                Date: 15-05-2026
                Place of Supply: 27 Maharashtra
                
                Item: Polyurethane Soles HSN 6406
                Qty: 50 PRS @ 200.00
                Taxable Value: 10000.00
                CGST 9%: 900.00
                SGST 9%: 900.00
                Total Amount: 11800.00
                """;

        OcrExtractionResultDto ocrResult = purchaseOcrService.parseInvoiceText(sampleInvoiceOcr);
        assertThat(ocrResult.getSupplierGstin()).isEqualTo("27AABCR1234M1Z8");
        assertThat(ocrResult.getSupplierInvoiceNumber()).isEqualTo("INV/2026/9821");
        assertThat(ocrResult.getInvoiceDate()).isEqualTo(LocalDate.of(2026, 5, 15));
        assertThat(ocrResult.getTotalAmount()).isEqualByComparingTo("11800.00");
        assertThat(ocrResult.getConfidenceScore()).isGreaterThan(0.7);
    }

    @Test
    @DisplayName("8. GST Reports & Offline JSON Exports: Summary, HSN, GSTR-1, GSTR-3B")
    void testGstReportsAndGstrOfflineJsonExport() {
        settingsService.updateSettings(
                tenantId,
                UpdateGstSettingRequestDto.builder()
                        .gstRegistrationType("REGULAR")
                        .gstin("27ABCDE1234F1Z5")
                        .legalBusinessName("Apex Shoes")
                        .build(),
                username
        );

        invoiceService.createInvoice(
                tenantId,
                CreateGstInvoiceRequestDto.builder()
                        .buyerGstin("27BBBBB2222B1Z2")
                        .buyerLegalName("Retail Partner Store")
                        .buyerStateCode("27")
                        .items(List.of(GstCalculationItemRequestDto.builder()
                                .productName("Formal Derby Shoes")
                                .quantity(5)
                                .unitPrice(new BigDecimal("2000.00"))
                                .build()))
                        .build(),
                username
        );

        GstReportSummaryDto summary = reportService.generateSummaryReport(tenantId, null, null);
        assertThat(summary.getTotalInvoices()).isGreaterThanOrEqualTo(1L);
        assertThat(summary.getTotalSalesTaxable()).isEqualByComparingTo("10000.00");

        List<HsnSummaryDto> hsnList = reportService.generateHsnSummary(tenantId, null, null);
        assertThat(hsnList).isNotEmpty();
        assertThat(hsnList.get(0).getHsnCode()).isEqualTo("6403");

        String gstr1Json = reportService.exportGstr1Json(tenantId, null, null);
        assertThat(gstr1Json).contains("27ABCDE1234F1Z5");
        assertThat(gstr1Json).contains("b2b");
        assertThat(gstr1Json).contains("hsn");

        String gstr3bJson = reportService.exportGstr3bJson(tenantId, null, null);
        assertThat(gstr3bJson).contains("27ABCDE1234F1Z5");
        assertThat(gstr3bJson).contains("sup_details");
        assertThat(gstr3bJson).contains("itc_elg");

        String csv = reportService.exportSalesCsv(tenantId, null, null);
        assertThat(csv).contains("Invoice Number,Date,Type");
        assertThat(csv).contains("Retail Partner Store");
    }

    @Test
    @DisplayName("9. Staff GST Permissions: Invoicing, Purchases, Reports Access Control")
    void testStaffGstPermissions() {
        User staffUser = User.builder()
                .tenantId(tenantId)
                .username("staff_" + UUID.randomUUID())
                .email("staff_" + UUID.randomUUID() + "@example.com")
                .passwordHash("hashed")
                .isActive(true)
                .build();
        staffUser = userRepository.save(staffUser);
        Long staffId = staffUser.getId();

        StaffGstPermissionDto defaultPerm = settingsService.getStaffPermission(tenantId, staffId);
        assertThat(defaultPerm.getCanCreateInvoices()).isTrue();
        assertThat(defaultPerm.getCanManagePurchases()).isFalse();
        assertThat(defaultPerm.getCanViewReports()).isFalse();

        StaffGstPermissionDto updatedPerm = settingsService.updateStaffPermission(
                tenantId,
                staffId,
                StaffGstPermissionDto.builder()
                        .canCreateInvoices(true)
                        .canManagePurchases(true)
                        .canViewReports(true)
                        .build(),
                username
        );

        assertThat(updatedPerm.getCanManagePurchases()).isTrue();
        assertThat(updatedPerm.getCanViewReports()).isTrue();

        List<GstAuditLog> auditLogs = auditLogRepository.findByTenantIdAndEntityTypeOrderByCreatedAtDesc(tenantId, "STAFF_GST_PERMISSION");
        assertThat(auditLogs).isNotEmpty();
    }
}
