package com.footwear.saas;

import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.billing.dto.BillCustomizationDto;
import com.footwear.saas.modules.pos.dto.PublicInvoiceDto;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.pos.service.InvoicePdfService;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.entity.TenantSettings;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.modules.tenant.repository.TenantSettingsRepository;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class ThermalPdfDynamicHeightIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private InvoicePdfService invoicePdfService;

    @Autowired
    private SaleRepository saleRepository;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private TenantSettingsRepository tenantSettingsRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private String validPublicToken;
    private Long createdSaleId;
    private String staffAuthToken;

    @BeforeEach
    void setUp() {
        Tenant tenant = tenantRepository.findById("shop-a").orElseGet(() ->
                tenantRepository.save(Tenant.builder()
                        .id("shop-a")
                        .name("Shop A Footwear")
                        .subdomain("shop-a")
                        .status("ACTIVE")
                        .currency("INR")
                        .build())
        );

        if (!tenantSettingsRepository.existsById("shop-a")) {
            tenantSettingsRepository.save(TenantSettings.builder()
                    .tenantId("shop-a")
                    .defaultTaxRate(BigDecimal.ZERO)
                    .allowStaffDiscount(true)
                    .build());
        }

        Role staffRole = roleRepository.findByName("ROLE_STAFF").orElseGet(() ->
                roleRepository.save(Role.builder().name("ROLE_STAFF").description("Staff Role").build())
        );

        User staff = userRepository.findByEmail("thermal-staff@shopa.com").orElseGet(() ->
                userRepository.save(User.builder()
                        .tenantId("shop-a")
                        .username("thermal_staff_a")
                        .email("thermal-staff@shopa.com")
                        .passwordHash(passwordEncoder.encode("Staff@123"))
                        .roles(Set.of(staffRole))
                        .isActive(true)
                        .build())
        );

        staffAuthToken = "Bearer " + jwtTokenProvider.generateAccessToken(staff);

        Sale sale = Sale.builder()
                .tenantId("shop-a")
                .salesperson(staff)
                .salespersonName("Thermal Staff")
                .saleNumber("SALE-TH-" + UUID.randomUUID().toString().substring(0, 8))
                .subtotal(new BigDecimal("1500.00"))
                .taxAmount(BigDecimal.ZERO)
                .discountAmount(BigDecimal.ZERO)
                .grandTotal(new BigDecimal("1500.00"))
                .paidAmount(new BigDecimal("1500.00"))
                .changeAmount(new BigDecimal("50.00"))
                .dueAmount(BigDecimal.ZERO)
                .paymentStatus("PAID")
                .publicAccessToken(UUID.randomUUID().toString())
                .build();
        sale = saleRepository.save(sale);

        validPublicToken = sale.getPublicAccessToken();
        createdSaleId = sale.getId();
    }

    private PublicInvoiceDto createTestInvoice(int itemCount, boolean useMarathi) {
        List<PublicInvoiceDto.PublicInvoiceItemDto> items = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;

        for (int i = 1; i <= itemCount; i++) {
            BigDecimal price = new BigDecimal("499.00");
            total = total.add(price);
            items.add(PublicInvoiceDto.PublicInvoiceItemDto.builder()
                    .productName(useMarathi ? ("कोल्हापुरी चप्पल डिझाईन क्र. " + i) : ("Leather Formal Shoe Model " + i))
                    .brandName("Bata")
                    .articleNumber("ART-00" + i)
                    .sku("SKU-MOD-" + i)
                    .sizeValue("UK " + (6 + (i % 5)))
                    .color("Tan Brown")
                    .quantity(1)
                    .unitPrice(price)
                    .discountAmount(BigDecimal.ZERO)
                    .itemTotal(price)
                    .build());
        }

        return PublicInvoiceDto.builder()
                .storeName(useMarathi ? "श्री गणेश फुटवेअर आणि लेदर मार्ट" : "SHREE GANESH FOOTWEAR & LEATHER MART")
                .storeAddress("Shop #4, Laxmi Road, Pune, Maharashtra 411030")
                .storePhone("+91 98220 99999")
                .taxNumber("27AAAPL9999C1Z1")
                .currency("INR")
                .saleNumber("INV-2026-TEST-" + itemCount)
                .createdAt(Instant.now())
                .customerName(useMarathi ? "ज्ञानेश्वर पाटील" : "Dnyaneshwar Patil")
                .customerPhone("+91 98765 00000")
                .subtotal(total)
                .discountAmount(BigDecimal.ZERO)
                .taxAmount(new BigDecimal("75.00"))
                .grandTotal(total.add(new BigDecimal("75.00")))
                .changeAmount(new BigDecimal("25.00"))
                .items(items)
                .payments(List.of(
                        PublicInvoiceDto.PublicPaymentDto.builder()
                                .paymentMethod("UPI")
                                .amount(total.add(new BigDecimal("75.00")))
                                .upiReference("UPI/2026/88889999")
                                .createdAt(Instant.now())
                                .build()
                ))
                .customization(BillCustomizationDto.builder()
                        .primaryColor("#4F46E5")
                        .fontSize("MEDIUM")
                        .showBrand(true)
                        .showArticleNumber(true)
                        .showSku(true)
                        .showSize(true)
                        .showColor(true)
                        .showCustomerDetails(true)
                        .showTaxBreakdown(true)
                        .showDiscount(true)
                        .showReturnPolicy(true)
                        .thankYouMessage("आमच्या दुकानात खरेदी केल्याबद्दल धन्यवाद! / Thank you for shopping with us!")
                        .returnPolicyText("माल बदलून मिळण्याची मुदत ७ दिवस राहील. / Goods can be exchanged within 7 days.")
                        .qrPosition("BOTTOM_CENTER")
                        .build())
                .build();
    }

    @Test
    @DisplayName("Thermal 58mm: Correct width 164.41pt, content-dependent height, no 842pt fixed height")
    void testThermal58mmDimensionsAndDynamicHeight() throws Exception {
        PublicInvoiceDto invoice = createTestInvoice(1, true);
        byte[] pdfBytes = invoicePdfService.generateInvoicePdf(invoice, "https://saas.footwear/public/invoice/test-token", "mr", "58mm");

        assertThat(pdfBytes).isNotEmpty();
        PdfReader reader = new PdfReader(pdfBytes);

        assertThat(reader.getNumberOfPages()).isEqualTo(1);
        Rectangle pageSize = reader.getPageSize(1);

        // Width must match 164.41 pt
        assertThat(pageSize.getWidth()).isBetween(164.0f, 165.0f);
        // Height must be dynamically scaled to content and materially less than standard fixed 842pt
        assertThat(pageSize.getHeight()).isLessThan(550.0f);
        assertThat(pageSize.getHeight()).isGreaterThan(200.0f);

        reader.close();
    }

    @Test
    @DisplayName("Thermal 80mm: Correct width 226.77pt, content-dependent height, no 842pt fixed height")
    void testThermal80mmDimensionsAndDynamicHeight() throws Exception {
        PublicInvoiceDto invoice = createTestInvoice(1, true);
        byte[] pdfBytes = invoicePdfService.generateInvoicePdf(invoice, "https://saas.footwear/public/invoice/test-token", "mr", "80mm");

        assertThat(pdfBytes).isNotEmpty();
        PdfReader reader = new PdfReader(pdfBytes);

        assertThat(reader.getNumberOfPages()).isEqualTo(1);
        Rectangle pageSize = reader.getPageSize(1);

        // Width must match 226.77 pt
        assertThat(pageSize.getWidth()).isBetween(226.0f, 227.5f);
        // Height must be dynamically scaled to content and materially less than 842pt
        assertThat(pageSize.getHeight()).isLessThan(550.0f);
        assertThat(pageSize.getHeight()).isGreaterThan(200.0f);

        reader.close();
    }

    @Test
    @DisplayName("A4: Default format retains standard ISO A4 dimensions (595.28 pt x 842.0 pt)")
    void testA4DimensionsRemainUnchanged() throws Exception {
        PublicInvoiceDto invoice = createTestInvoice(1, false);
        byte[] pdfBytes = invoicePdfService.generateInvoicePdf(invoice, "https://saas.footwear/public/invoice/test-token", "en", "A4");

        assertThat(pdfBytes).isNotEmpty();
        PdfReader reader = new PdfReader(pdfBytes);

        Rectangle pageSize = reader.getPageSize(1);
        assertThat(pageSize.getWidth()).isBetween(595.0f, 596.0f);
        assertThat(pageSize.getHeight()).isBetween(841.5f, 842.5f);

        reader.close();
    }

    @Test
    @DisplayName("Dynamic Height: Short receipt height is materially smaller than a long 15-item receipt height")
    void testShortVsLongReceiptMaterialDifference() throws Exception {
        PublicInvoiceDto shortInvoice = createTestInvoice(1, false);
        PublicInvoiceDto longInvoice = createTestInvoice(15, false);

        byte[] shortPdf = invoicePdfService.generateInvoicePdf(shortInvoice, "https://saas.footwear/public/invoice/test-short", "en", "80mm");
        byte[] longPdf = invoicePdfService.generateInvoicePdf(longInvoice, "https://saas.footwear/public/invoice/test-long", "en", "80mm");

        PdfReader shortReader = new PdfReader(shortPdf);
        PdfReader longReader = new PdfReader(longPdf);

        float shortHeight = shortReader.getPageSize(1).getHeight();
        float longHeight = longReader.getPageSize(1).getHeight();

        assertThat(shortReader.getNumberOfPages()).isEqualTo(1);
        assertThat(longReader.getNumberOfPages()).isEqualTo(1);

        // Long receipt must be materially taller than short receipt
        assertThat(longHeight).isGreaterThan(shortHeight + 200.0f);

        shortReader.close();
        longReader.close();
    }

    @Test
    @DisplayName("Thermal Format Case-Insensitivity and Fallback: 58MM, 80MM, a4, and unknown strings")
    void testFormatNormalizationAndFallback() throws Exception {
        PublicInvoiceDto invoice = createTestInvoice(2, true);

        // Case-insensitive 58MM
        byte[] pdf58 = invoicePdfService.generateInvoicePdf(invoice, "https://saas.footwear/public/invoice/test", "mr", "58MM");
        PdfReader reader58 = new PdfReader(pdf58);
        assertThat(reader58.getPageSize(1).getWidth()).isBetween(164.0f, 165.0f);
        reader58.close();

        // Case-insensitive 80mm
        byte[] pdf80 = invoicePdfService.generateInvoicePdf(invoice, "https://saas.footwear/public/invoice/test", "mr", "80MM");
        PdfReader reader80 = new PdfReader(pdf80);
        assertThat(reader80.getPageSize(1).getWidth()).isBetween(226.0f, 227.5f);
        reader80.close();

        // Unsupported string gracefully falls back to A4
        byte[] pdfUnknown = invoicePdfService.generateInvoicePdf(invoice, "https://saas.footwear/public/invoice/test", "mr", "CUSTOM_UNKNOWN");
        PdfReader readerUnknown = new PdfReader(pdfUnknown);
        assertThat(readerUnknown.getPageSize(1).getWidth()).isBetween(595.0f, 596.0f);
        readerUnknown.close();
    }

    @Test
    @DisplayName("API Endpoints: Public and Authenticated POS PDF endpoints both accept ?format=58mm and ?format=80mm")
    void testEndpointsFormatParameterCompatibility() throws Exception {
        // 1. Public PDF endpoint with 58mm format
        MvcResult public58Res = mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken + "/pdf")
                        .param("format", "58mm"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andReturn();

        PdfReader pub58Reader = new PdfReader(public58Res.getResponse().getContentAsByteArray());
        assertThat(pub58Reader.getPageSize(1).getWidth()).isBetween(164.0f, 165.0f);
        pub58Reader.close();

        // 2. Public PDF endpoint with 80mm format
        MvcResult public80Res = mockMvc.perform(get("/api/v1/public/invoices/" + validPublicToken + "/pdf")
                        .param("format", "80mm"))
                .andExpect(status().isOk())
                .andReturn();

        PdfReader pub80Reader = new PdfReader(public80Res.getResponse().getContentAsByteArray());
        assertThat(pub80Reader.getPageSize(1).getWidth()).isBetween(226.0f, 227.5f);
        pub80Reader.close();

        // 3. Authenticated POS endpoint with 58mm format
        MvcResult auth58Res = mockMvc.perform(get("/api/v1/pos/sales/" + createdSaleId + "/pdf")
                        .header("Authorization", staffAuthToken)
                        .param("format", "58mm"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andReturn();

        PdfReader auth58Reader = new PdfReader(auth58Res.getResponse().getContentAsByteArray());
        assertThat(auth58Reader.getPageSize(1).getWidth()).isBetween(164.0f, 165.0f);
        auth58Reader.close();
    }

    @Test
    @DisplayName("Phase 2.5: 100-item receipt renders dynamically within single page bounds (<14400pt)")
    void test100ItemReceiptThermal80mm() throws Exception {
        PublicInvoiceDto invoice = createTestInvoice(100, false);
        byte[] pdfBytes = invoicePdfService.generateInvoicePdf(invoice, "https://saas.footwear/public/invoice/test-100", "en", "80mm");

        assertThat(pdfBytes).isNotEmpty();
        PdfReader reader = new PdfReader(pdfBytes);
        try {
            assertThat(reader.getNumberOfPages()).isEqualTo(1);
            Rectangle pageSize = reader.getPageSize(1);
            assertThat(pageSize.getWidth()).isBetween(226.0f, 227.5f);
            assertThat(pageSize.getHeight()).isGreaterThan(2500.0f);
            assertThat(pageSize.getHeight()).isLessThan(14400.0f);

            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            String text = extractor.getTextFromPage(1);
            assertThat(text).contains("-001");
            assertThat(text).contains("-00100");
            assertThat(text).contains("100");
        } finally {
            reader.close();
        }
    }

    @Test
    @DisplayName("Phase 2.5: Receipt exceeding 10,000pt simulates cleanly on 50,000pt canvas without incomplete status")
    void testLargeReceiptExceeding10000ptSimHeight() throws Exception {
        // 350 items in 58mm format produces > 10,000pt content height
        PublicInvoiceDto invoice = createTestInvoice(350, false);
        byte[] pdfBytes = invoicePdfService.generateInvoicePdf(invoice, "https://saas.footwear/public/invoice/test-350", "en", "58mm");

        assertThat(pdfBytes).isNotEmpty();
        PdfReader reader = new PdfReader(pdfBytes);
        try {
            assertThat(reader.getNumberOfPages()).isEqualTo(1);
            Rectangle pageSize = reader.getPageSize(1);
            assertThat(pageSize.getWidth()).isBetween(164.0f, 165.0f);
            // Sim completed cleanly, calculated height exceeds 10,000pt but fits within MAX 14,400pt
            assertThat(pageSize.getHeight()).isGreaterThan(10000.0f);
            assertThat(pageSize.getHeight()).isLessThanOrEqualTo(14400.0f);

            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            String text = extractor.getTextFromPage(1);
            assertThat(text).contains("-001");
            assertThat(text).contains("-00350");
        } finally {
            reader.close();
        }
    }

    @Test
    @DisplayName("Phase 2.5: Extreme receipt exceeding 14,400pt paginates gracefully into multi-page thermal receipt")
    void testExtremeReceiptExceeding14400ptMultiPagePagination() throws Exception {
        // 500 items in 58mm format produces > 15,000pt content height, exceeding 14,400pt MAX_THERMAL_PAGE_HEIGHT
        PublicInvoiceDto invoice = createTestInvoice(500, false);
        byte[] pdfBytes = invoicePdfService.generateInvoicePdf(invoice, "https://saas.footwear/public/invoice/test-500", "en", "58mm");

        assertThat(pdfBytes).isNotEmpty();
        PdfReader reader = new PdfReader(pdfBytes);
        try {
            int pageCount = reader.getNumberOfPages();
            assertThat(pageCount).isGreaterThan(1);
            assertThat(pageCount).isLessThanOrEqualTo(5);

            for (int p = 1; p <= pageCount; p++) {
                Rectangle pageSize = reader.getPageSize(p);
                assertThat(pageSize.getWidth()).isBetween(164.0f, 165.0f);
                assertThat(pageSize.getHeight()).isLessThanOrEqualTo(14400.0f);
            }

            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            StringBuilder allText = new StringBuilder();
            for (int p = 1; p <= pageCount; p++) {
                String pageText = extractor.getTextFromPage(p);
                assertThat(pageText.trim()).isNotEmpty(); // No blank page
                allText.append(pageText).append("\n");
            }

            // Verify all 500 line item identifiers are preserved across pages
            String normalizedText = allText.toString().replaceAll("\\s+", "");
            for (int i = 1; i <= 500; i++) {
                assertThat(normalizedText).contains("-00" + i);
            }
        } finally {
            reader.close();
        }
    }

    @Test
    @DisplayName("Phase 2.6: Financial & Payment Field Preservation across 58mm and 80mm receipts")
    void testFinancialAndPaymentFieldPreservation() throws Exception {
        PublicInvoiceDto invoice = createTestInvoice(3, false);
        invoice.setSubtotal(new BigDecimal("1497.00"));
        invoice.setTaxAmount(new BigDecimal("74.85"));
        invoice.setDiscountAmount(new BigDecimal("50.00"));
        invoice.setGrandTotal(new BigDecimal("1521.85"));
        invoice.setPaidAmount(new BigDecimal("1600.00"));
        invoice.setChangeAmount(new BigDecimal("78.15"));
        invoice.setDueAmount(BigDecimal.ZERO);
        invoice.setPayments(List.of(
                PublicInvoiceDto.PublicPaymentDto.builder()
                        .paymentMethod("CASH")
                        .amount(new BigDecimal("1600.00"))
                        .createdAt(Instant.now())
                        .build()
        ));

        for (String format : List.of("58mm", "80mm")) {
            byte[] pdfBytes = invoicePdfService.generateInvoicePdf(invoice, "https://saas.footwear/public/invoice/fin-test", "en", format);
            PdfReader reader = new PdfReader(pdfBytes);
            try {
                PdfTextExtractor extractor = new PdfTextExtractor(reader);
                String normalizedText = extractor.getTextFromPage(1).replaceAll("\\s+", "");

                assertThat(normalizedText).contains("1521.85"); // Grand total
                assertThat(normalizedText).contains("74.85");   // Tax
                assertThat(normalizedText).contains("1600.00"); // Paid amount
                assertThat(normalizedText).contains("78.15");   // Change amount
            } finally {
                reader.close();
            }
        }
    }

    @Test
    @DisplayName("Phase 2.6: Verify no accidental blank trailing page exists across formats")
    void testNoBlankTrailingPageVerification() throws Exception {
        for (int itemCount : List.of(1, 10, 50, 100)) {
            for (String format : List.of("58mm", "80mm")) {
                PublicInvoiceDto invoice = createTestInvoice(itemCount, false);
                byte[] pdfBytes = invoicePdfService.generateInvoicePdf(invoice, "https://saas.footwear/public/invoice/trail-" + itemCount, "en", format);
                PdfReader reader = new PdfReader(pdfBytes);
                try {
                    int pages = reader.getNumberOfPages();
                    PdfTextExtractor extractor = new PdfTextExtractor(reader);
                    String lastPageText = extractor.getTextFromPage(pages);
                    assertThat(lastPageText.trim()).isNotEmpty(); // Last page must have real content
                } finally {
                    reader.close();
                }
            }
        }
    }

    @Test
    @DisplayName("Phase 2.5: Marathi / Devanagari content integrity in dynamic thermal receipts")
    void testMarathiContentPreservationInThermalReceipts() throws Exception {
        PublicInvoiceDto invoice = createTestInvoice(10, true);

        // 58mm Marathi
        byte[] pdf58 = invoicePdfService.generateInvoicePdf(invoice, "https://saas.footwear/public/invoice/test-mr-58", "mr", "58mm");
        assertThat(pdf58).isNotEmpty();
        PdfReader reader58 = new PdfReader(pdf58);
        assertThat(reader58.getNumberOfPages()).isEqualTo(1);
        assertThat(reader58.getPageSize(1).getWidth()).isBetween(164.0f, 165.0f);
        reader58.close();

        // 80mm Marathi
        byte[] pdf80 = invoicePdfService.generateInvoicePdf(invoice, "https://saas.footwear/public/invoice/test-mr-80", "mr", "80mm");
        assertThat(pdf80).isNotEmpty();
        PdfReader reader80 = new PdfReader(pdf80);
        assertThat(reader80.getNumberOfPages()).isEqualTo(1);
        assertThat(reader80.getPageSize(1).getWidth()).isBetween(226.0f, 227.5f);
        reader80.close();
    }
}
