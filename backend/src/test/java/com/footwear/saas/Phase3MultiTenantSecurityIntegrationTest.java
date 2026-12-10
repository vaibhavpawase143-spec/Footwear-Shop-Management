package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.catalog.entity.Brand;
import com.footwear.saas.modules.catalog.entity.Category;
import com.footwear.saas.modules.catalog.entity.FootwearSizeSystem;
import com.footwear.saas.modules.catalog.entity.Product;
import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.catalog.repository.*;
import com.footwear.saas.modules.gst.dto.CreateCreditDebitNoteRequestDto;
import com.footwear.saas.modules.gst.dto.CreateGstInvoiceRequestDto;
import com.footwear.saas.modules.gst.dto.GstCalculationItemRequestDto;
import com.footwear.saas.modules.gst.dto.GstInvoiceDto;
import com.footwear.saas.modules.gst.dto.UpdateGstSettingRequestDto;
import com.footwear.saas.modules.gst.entity.GstCreditDebitNote;
import com.footwear.saas.modules.gst.entity.GstInvoice;
import com.footwear.saas.modules.gst.repository.GstCreditDebitNoteItemRepository;
import com.footwear.saas.modules.gst.repository.GstCreditDebitNoteRepository;
import com.footwear.saas.modules.gst.repository.GstInvoiceRepository;
import com.footwear.saas.modules.gst.service.GstCreditDebitNoteService;
import com.footwear.saas.modules.gst.service.GstInvoiceService;
import com.footwear.saas.modules.gst.service.GstSettingsService;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.entity.SaleItem;
import com.footwear.saas.modules.pos.entity.SalePayment;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.pos.repository.SalePaymentRepository;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.returns.dto.ExchangeReplacementRequest;
import com.footwear.saas.modules.returns.dto.ProcessExchangeRequest;
import com.footwear.saas.modules.returns.dto.ProcessReturnRequest;
import com.footwear.saas.modules.returns.dto.ReturnItemRequest;
import com.footwear.saas.modules.returns.entity.ProductReturn;
import com.footwear.saas.modules.returns.repository.ProductReturnRepository;
import com.footwear.saas.modules.returns.repository.ReturnItemRepository;
import com.footwear.saas.modules.tenant.dto.InviteStaffRequest;
import com.footwear.saas.modules.tenant.entity.StaffInvitation;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.StaffInvitationRepository;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.modules.tenant.service.StaffManagementService;
import com.footwear.saas.multitenancy.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class Phase3MultiTenantSecurityIntegrationTest {

        @Autowired
        private MockMvc mockMvc;

        @Autowired
        private ObjectMapper objectMapper;

        @Autowired
        private TenantRepository tenantRepository;

        @Autowired
        private UserRepository userRepository;

        @Autowired
        private RoleRepository roleRepository;

        @Autowired
        private PasswordEncoder passwordEncoder;

        @Autowired
        private JwtTokenProvider jwtTokenProvider;

        @Autowired
        private StaffInvitationRepository staffInvitationRepository;

        @Autowired
        private BrandRepository brandRepository;

        @Autowired
        private CategoryRepository categoryRepository;

        @Autowired
        private ProductRepository productRepository;

        @Autowired
        private ProductVariantRepository variantRepository;

        @Autowired
        private FootwearSizeSystemRepository sizeSystemRepository;

        @Autowired
        private InventoryRepository inventoryRepository;

        @Autowired
        private SaleRepository saleRepository;

        @Autowired
        private SaleItemRepository saleItemRepository;

        @Autowired
        private SalePaymentRepository salePaymentRepository;

        @Autowired
        private ProductReturnRepository returnRepository;

        @Autowired
        private ReturnItemRepository returnItemRepository;

        @Autowired
        private GstInvoiceRepository gstInvoiceRepository;

        @Autowired
        private GstCreditDebitNoteRepository noteRepository;

        @Autowired
        private GstCreditDebitNoteItemRepository noteItemRepository;

        @Autowired
        private GstInvoiceService gstInvoiceService;

        @Autowired
        private GstSettingsService gstSettingsService;

        @Autowired
        private GstCreditDebitNoteService gstCreditDebitNoteService;

        @Autowired
        private StaffManagementService staffManagementService;

        private static final String TENANT_A = "p3-sec-a";
        private static final String TENANT_B = "p3-sec-b";

        private User ownerA;
        private User staffA;
        private User ownerB;
        private User staffB;
        private User superAdmin;

        private String ownerAToken;
        private String staffAToken;
        private String ownerBToken;
        private String staffBToken;
        private String superAdminToken;

        private Sale saleA;
        private SaleItem saleItemA;
        private ProductVariant variantA;

        private Sale saleB;
        private SaleItem saleItemB;
        private ProductVariant variantB;

        private GstInvoice invoiceA;
        private GstInvoice invoiceB;

        private GstCreditDebitNote noteA;
        private GstCreditDebitNote noteB;

        private ProductReturn returnA;
        private ProductReturn returnB;

        private StaffInvitation invitationB;

        @BeforeEach
        void setUp() {
                cleanTenantData(TENANT_A);
                cleanTenantData(TENANT_B);

                // Setup Tenants
                Tenant tA = tenantRepository.findById(TENANT_A).orElseGet(() -> tenantRepository.save(Tenant.builder()
                                .id(TENANT_A)
                                .name("Phase 3 Shop A")
                                .subdomain(TENANT_A)
                                .status("ACTIVE")
                                .taxNumber("27AAACA1234A1Z1")
                                .currency("INR")
                                .build()));

                Tenant tB = tenantRepository.findById(TENANT_B).orElseGet(() -> tenantRepository.save(Tenant.builder()
                                .id(TENANT_B)
                                .name("Phase 3 Shop B")
                                .subdomain(TENANT_B)
                                .status("ACTIVE")
                                .taxNumber("27AAACB5678B1Z2")
                                .currency("INR")
                                .build()));

                tenantRepository.findById("platform").orElseGet(() -> tenantRepository.save(Tenant.builder()
                                .id("platform")
                                .name("Platform Corp")
                                .subdomain("platform")
                                .status("ACTIVE")
                                .build()));

                Role roleOwner = roleRepository.findByName("ROLE_SHOP_OWNER")
                                .orElseGet(() -> roleRepository.save(
                                                Role.builder().name("ROLE_SHOP_OWNER").description("Owner").build()));
                Role roleStaff = roleRepository.findByName("ROLE_STAFF")
                                .orElseGet(() -> roleRepository
                                                .save(Role.builder().name("ROLE_STAFF").description("Staff").build()));
                Role roleAdmin = roleRepository.findByName("ROLE_SUPER_ADMIN")
                                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SUPER_ADMIN")
                                                .description("Super Admin").build()));

                // Setup Users
                ownerA = userRepository.findByTenantIdAndUsername(TENANT_A, "p3_owner_a")
                                .orElseGet(() -> User.builder()
                                                .tenantId(TENANT_A)
                                                .username("p3_owner_a")
                                                .email("p3_owner_a@sec.com")
                                                .passwordHash(passwordEncoder.encode("Pass123!"))
                                                .roles(Set.of(roleOwner))
                                                .isActive(true)
                                                .emailVerified(true)
                                                .build());
                ownerA.setEmailVerified(true);
                ownerA = userRepository.save(ownerA);
                ownerAToken = jwtTokenProvider.generateAccessToken(ownerA);

                staffA = userRepository.findByTenantIdAndUsername(TENANT_A, "p3_staff_a")
                                .orElseGet(() -> User.builder()
                                                .tenantId(TENANT_A)
                                                .username("p3_staff_a")
                                                .email("p3_staff_a@sec.com")
                                                .passwordHash(passwordEncoder.encode("Pass123!"))
                                                .roles(Set.of(roleStaff))
                                                .isActive(true)
                                                .emailVerified(true)
                                                .build());
                staffA.setEmailVerified(true);
                staffA = userRepository.save(staffA);
                staffAToken = jwtTokenProvider.generateAccessToken(staffA);

                ownerB = userRepository.findByTenantIdAndUsername(TENANT_B, "p3_owner_b")
                                .orElseGet(() -> User.builder()
                                                .tenantId(TENANT_B)
                                                .username("p3_owner_b")
                                                .email("p3_owner_b@sec.com")
                                                .passwordHash(passwordEncoder.encode("Pass123!"))
                                                .roles(Set.of(roleOwner))
                                                .isActive(true)
                                                .emailVerified(true)
                                                .build());
                ownerB.setEmailVerified(true);
                ownerB = userRepository.save(ownerB);
                ownerBToken = jwtTokenProvider.generateAccessToken(ownerB);

                staffB = userRepository.findByTenantIdAndUsername(TENANT_B, "p3_staff_b")
                                .orElseGet(() -> User.builder()
                                                .tenantId(TENANT_B)
                                                .username("p3_staff_b")
                                                .email("p3_staff_b@sec.com")
                                                .passwordHash(passwordEncoder.encode("Pass123!"))
                                                .roles(Set.of(roleStaff))
                                                .isActive(true)
                                                .emailVerified(true)
                                                .build());
                staffB.setEmailVerified(true);
                staffB = userRepository.save(staffB);
                staffBToken = jwtTokenProvider.generateAccessToken(staffB);

                superAdmin = userRepository.findByUsername("p3_super_admin")
                                .orElseGet(() -> User.builder()
                                                .tenantId("platform")
                                                .username("p3_super_admin")
                                                .email("p3_super@sec.com")
                                                .passwordHash(passwordEncoder.encode("Pass123!"))
                                                .roles(Set.of(roleAdmin))
                                                .isActive(true)
                                                .emailVerified(true)
                                                .build());
                superAdmin.setEmailVerified(true);
                superAdmin = userRepository.save(superAdmin);
                superAdminToken = jwtTokenProvider.generateAccessToken(superAdmin);

                // Footwear size system
                FootwearSizeSystem sizeSys = sizeSystemRepository.findByCodeIgnoreCase("EU")
                                .orElseGet(() -> sizeSystemRepository.save(FootwearSizeSystem.builder().code("EU")
                                                .name("European").region("Europe").build()));

                // Catalog Tenant A
                Brand brandA = brandRepository
                                .save(Brand.builder().tenantId(TENANT_A).name("Brand A").code("BRA").build());
                Category catA = categoryRepository
                                .save(Category.builder().tenantId(TENANT_A).name("Cat A").code("CTA").build());
                Product prodA = productRepository.save(Product.builder()
                                .tenantId(TENANT_A).brand(brandA).category(catA).name("Shoe A").articleNumber("ART-A")
                                .gender("UNISEX").status("ACTIVE").build());
                variantA = variantRepository.save(ProductVariant.builder()
                                .tenantId(TENANT_A).product(prodA).sizeSystem(sizeSys).sizeValue("42").color("Black")
                                .sku("SKU-P3-A")
                                .sellingPrice(new BigDecimal("100.00")).mrp(new BigDecimal("120.00")).status("ACTIVE")
                                .build());
                inventoryRepository.save(Inventory.builder().tenantId(TENANT_A).variant(variantA).quantity(20).build());

                // Catalog Tenant B
                Brand brandB = brandRepository
                                .save(Brand.builder().tenantId(TENANT_B).name("Brand B").code("BRB").build());
                Category catB = categoryRepository
                                .save(Category.builder().tenantId(TENANT_B).name("Cat B").code("CTB").build());
                Product prodB = productRepository.save(Product.builder()
                                .tenantId(TENANT_B).brand(brandB).category(catB).name("Shoe B").articleNumber("ART-B")
                                .gender("UNISEX").status("ACTIVE").build());
                variantB = variantRepository.save(ProductVariant.builder()
                                .tenantId(TENANT_B).product(prodB).sizeSystem(sizeSys).sizeValue("42").color("Blue")
                                .sku("SKU-P3-B")
                                .sellingPrice(new BigDecimal("150.00")).mrp(new BigDecimal("180.00")).status("ACTIVE")
                                .build());
                inventoryRepository.save(Inventory.builder().tenantId(TENANT_B).variant(variantB).quantity(20).build());

                // Sale A
                saleA = saleRepository.save(Sale.builder()
                                .tenantId(TENANT_A)
                                .saleNumber("SALE-A-" + UUID.randomUUID().toString().substring(0, 8))
                                .publicAccessToken(UUID.randomUUID().toString())
                                .salesperson(staffA)
                                .salespersonName("Staff A")
                                .customerName("Cust A")
                                .customerPhone("+91-9111111111")
                                .subtotal(new BigDecimal("100.00"))
                                .taxRate(BigDecimal.ZERO)
                                .taxAmount(BigDecimal.ZERO)
                                .discountPercentage(BigDecimal.ZERO)
                                .discountAmount(BigDecimal.ZERO)
                                .grandTotal(new BigDecimal("100.00"))
                                .paymentStatus("COMPLETED")
                                .build());

                saleItemA = saleItemRepository.save(SaleItem.builder()
                                .sale(saleA)
                                .tenantId(TENANT_A)
                                .variant(variantA)
                                .productName("Shoe A")
                                .articleNumber("ART-A")
                                .brandName("Brand A")
                                .sizeSystem("EU")
                                .sizeValue("42")
                                .color("Black")
                                .sku("SKU-P3-A")
                                .quantity(1)
                                .unitPrice(new BigDecimal("100.00"))
                                .mrp(new BigDecimal("120.00"))
                                .discountAmount(BigDecimal.ZERO)
                                .itemTotal(new BigDecimal("100.00"))
                                .build());

                salePaymentRepository.save(SalePayment.builder()
                                .sale(saleA)
                                .tenantId(TENANT_A)
                                .paymentMethod("CASH")
                                .amount(new BigDecimal("100.00"))
                                .status("COMPLETED")
                                .build());

                // Sale B
                saleB = saleRepository.save(Sale.builder()
                                .tenantId(TENANT_B)
                                .saleNumber("SALE-B-" + UUID.randomUUID().toString().substring(0, 8))
                                .publicAccessToken(UUID.randomUUID().toString())
                                .salesperson(staffB)
                                .salespersonName("Staff B")
                                .customerName("Cust B")
                                .customerPhone("+91-9222222222")
                                .subtotal(new BigDecimal("150.00"))
                                .taxRate(BigDecimal.ZERO)
                                .taxAmount(BigDecimal.ZERO)
                                .discountPercentage(BigDecimal.ZERO)
                                .discountAmount(BigDecimal.ZERO)
                                .grandTotal(new BigDecimal("150.00"))
                                .paymentStatus("COMPLETED")
                                .build());

                saleItemB = saleItemRepository.save(SaleItem.builder()
                                .sale(saleB)
                                .tenantId(TENANT_B)
                                .variant(variantB)
                                .productName("Shoe B")
                                .articleNumber("ART-B")
                                .brandName("Brand B")
                                .sizeSystem("EU")
                                .sizeValue("42")
                                .color("Blue")
                                .sku("SKU-P3-B")
                                .quantity(1)
                                .unitPrice(new BigDecimal("150.00"))
                                .mrp(new BigDecimal("180.00"))
                                .discountAmount(BigDecimal.ZERO)
                                .itemTotal(new BigDecimal("150.00"))
                                .build());

                salePaymentRepository.save(SalePayment.builder()
                                .sale(saleB)
                                .tenantId(TENANT_B)
                                .paymentMethod("CASH")
                                .amount(new BigDecimal("150.00"))
                                .status("COMPLETED")
                                .build());

                // Return A & Return B records
                returnA = returnRepository.save(ProductReturn.builder()
                                .tenantId(TENANT_A)
                                .returnNumber("RET-A-" + UUID.randomUUID().toString().substring(0, 6))
                                .returnType("RETURN")
                                .sale(saleA)
                                .originalSaleNumber(saleA.getSaleNumber())
                                .processedBy(staffA)
                                .processedByName("Staff A")
                                .customerName("Cust A")
                                .totalReturnAmount(new BigDecimal("100.00"))
                                .netRefundAmount(new BigDecimal("100.00"))
                                .refundPaymentMethod("CASH")
                                .reason("Defective")
                                .build());

                returnB = returnRepository.save(ProductReturn.builder()
                                .tenantId(TENANT_B)
                                .returnNumber("RET-B-" + UUID.randomUUID().toString().substring(0, 6))
                                .returnType("RETURN")
                                .sale(saleB)
                                .originalSaleNumber(saleB.getSaleNumber())
                                .processedBy(staffB)
                                .processedByName("Staff B")
                                .customerName("Cust B")
                                .totalReturnAmount(new BigDecimal("150.00"))
                                .netRefundAmount(new BigDecimal("150.00"))
                                .refundPaymentMethod("CASH")
                                .reason("Fit issue")
                                .build());

                // GST Invoices
                invoiceA = gstInvoiceRepository.save(GstInvoice.builder()
                                .tenantId(TENANT_A)
                                .invoiceNumber("INV-A-" + UUID.randomUUID().toString().substring(0, 6))
                                .invoiceType("TAX_INVOICE")
                                .financialYear("2026-27")
                                .buyerName("Buyer A")
                                .buyerGstin("27AAACA1234A1Z1")
                                .placeOfSupplyStateCode("27")
                                .supplyType("INTRA_STATE")
                                .isCancelled(false)
                                .totalTaxableValue(new BigDecimal("1000.00"))
                                .totalCgstAmount(new BigDecimal("60.00"))
                                .totalSgstAmount(new BigDecimal("60.00"))
                                .totalIgstAmount(BigDecimal.ZERO)
                                .totalTaxAmount(new BigDecimal("120.00"))
                                .grandTotal(new BigDecimal("1120.00"))
                                .build());

                invoiceB = gstInvoiceRepository.save(GstInvoice.builder()
                                .tenantId(TENANT_B)
                                .invoiceNumber("INV-B-" + UUID.randomUUID().toString().substring(0, 6))
                                .invoiceType("TAX_INVOICE")
                                .financialYear("2026-27")
                                .buyerName("Buyer B")
                                .buyerGstin("27AAACB5678B1Z2")
                                .placeOfSupplyStateCode("27")
                                .supplyType("INTRA_STATE")
                                .isCancelled(false)
                                .totalTaxableValue(new BigDecimal("2000.00"))
                                .totalCgstAmount(new BigDecimal("120.00"))
                                .totalSgstAmount(new BigDecimal("120.00"))
                                .totalIgstAmount(BigDecimal.ZERO)
                                .totalTaxAmount(new BigDecimal("240.00"))
                                .grandTotal(new BigDecimal("2240.00"))
                                .build());

                // GST Credit Notes
                noteA = noteRepository.save(GstCreditDebitNote.builder()
                                .tenantId(TENANT_A)
                                .noteType("CREDIT_NOTE")
                                .noteNumber("CN-A-" + UUID.randomUUID().toString().substring(0, 6))
                                .financialYear("2026-27")
                                .originalGstInvoice(invoiceA)
                                .originalInvoiceNumber(invoiceA.getInvoiceNumber())
                                .originalInvoiceDate(Instant.now())
                                .reason("Sales return")
                                .buyerName("Buyer A")
                                .totalTaxableValue(new BigDecimal("100.00"))
                                .cgstAdjustment(new BigDecimal("6.00"))
                                .sgstAdjustment(new BigDecimal("6.00"))
                                .igstAdjustment(BigDecimal.ZERO)
                                .totalAdjustmentAmount(new BigDecimal("112.00"))
                                .issuedBy("owner_a")
                                .build());

                noteB = noteRepository.save(GstCreditDebitNote.builder()
                                .tenantId(TENANT_B)
                                .noteType("CREDIT_NOTE")
                                .noteNumber("CN-B-" + UUID.randomUUID().toString().substring(0, 6))
                                .financialYear("2026-27")
                                .originalGstInvoice(invoiceB)
                                .originalInvoiceNumber(invoiceB.getInvoiceNumber())
                                .originalInvoiceDate(Instant.now())
                                .reason("Sales return")
                                .buyerName("Buyer B")
                                .totalTaxableValue(new BigDecimal("200.00"))
                                .cgstAdjustment(new BigDecimal("12.00"))
                                .sgstAdjustment(new BigDecimal("12.00"))
                                .igstAdjustment(BigDecimal.ZERO)
                                .totalAdjustmentAmount(new BigDecimal("224.00"))
                                .issuedBy("owner_b")
                                .build());

                // Staff invitation in Tenant B
                invitationB = staffInvitationRepository.save(StaffInvitation.builder()
                                .tenantId(TENANT_B)
                                .email("invite_b@sec.com")
                                .roleName("ROLE_STAFF")
                                .invitationTokenHash(UUID.randomUUID().toString())
                                .invitedByUserId(ownerB.getId())
                                .status("PENDING")
                                .expiresAt(Instant.now().plusSeconds(86400))
                                .build());
        }

        @AfterEach
        void tearDown() {
                cleanTenantData(TENANT_A);
                cleanTenantData(TENANT_B);
        }

        private void cleanTenantData(String tId) {
                try {
                        noteItemRepository.deleteAll(noteItemRepository.findByTenantId(tId));
                        noteRepository.deleteAll(noteRepository.findByTenantIdOrderByCreatedAtDesc(tId));
                        gstInvoiceRepository.deleteAll(gstInvoiceRepository.findByTenantIdOrderByCreatedAtDesc(tId));
                        returnItemRepository.deleteAll(returnItemRepository.findByTenantId(tId));
                        returnRepository.deleteAll(returnRepository.findByTenantIdOrderByReturnDateDesc(tId));
                        salePaymentRepository.deleteAll(salePaymentRepository.findByTenantId(tId));
                        saleItemRepository.deleteAll(saleItemRepository.findByTenantId(tId));
                        saleRepository.deleteAll(saleRepository.findByTenantIdOrderByCreatedAtDesc(tId));
                        inventoryRepository.deleteAll(inventoryRepository.findByTenantId(tId));
                        variantRepository.deleteAll(variantRepository.findByTenantIdOrderByCreatedAtDesc(tId));
                        productRepository.deleteAll(productRepository.findByTenantIdOrderByCreatedAtDesc(tId));
                        categoryRepository.deleteAll(categoryRepository.findByTenantIdAndParentIsNullOrderByNameAsc(tId));
                        brandRepository.deleteAll(brandRepository.findByTenantIdOrderByNameAsc(tId));
                        staffInvitationRepository.deleteAll(staffInvitationRepository.findByTenantIdOrderByCreatedAtDesc(tId));
                } catch (Exception ignored) {
                }
        }

        // =========================================================================
        // 1. RETURN SERVICE SECURITY TESTS
        // =========================================================================

        @Test
        @DisplayName("Return Security: Tenant A checks return eligibility on its own sale (Allowed - 200 OK)")
        void testTenantA_AccessOwnSaleReturnEligibility_Allowed() throws Exception {
                mockMvc.perform(get("/api/v1/returns/eligibility/" + saleA.getId())
                                .header("Authorization", "Bearer " + staffAToken)
                                .header("X-Tenant-ID", TENANT_A))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.saleId").value(saleA.getId()));
        }

        @Test
        @DisplayName("Return Security: Tenant A attempts to check eligibility on Tenant B's sale (Rejected - 404 Not Found)")
        void testTenantA_AccessTenantBSaleReturnEligibility_Rejected() throws Exception {
                mockMvc.perform(get("/api/v1/returns/eligibility/" + saleB.getId())
                                .header("Authorization", "Bearer " + staffAToken)
                                .header("X-Tenant-ID", TENANT_A))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.message").value("Sale not found with ID: " + saleB.getId()));
        }

        @Test
        @DisplayName("Return Security: Tenant A attempts to process return using Tenant B's saleId (Rejected - 404 Not Found)")
        void testTenantA_ReturnTenantBSale_Rejected() throws Exception {
                ProcessReturnRequest request = ProcessReturnRequest.builder()
                                .saleId(saleB.getId()) // Cross-tenant reference
                                .items(List.of(ReturnItemRequest.builder()
                                                .saleItemId(saleItemB.getId())
                                                .quantity(1)
                                                .itemCondition("RESALABLE")
                                                .build()))
                                .refundPaymentMethod("CASH")
                                .reason("Cross-tenant return attempt")
                                .build();

                mockMvc.perform(post("/api/v1/returns")
                                .header("Authorization", "Bearer " + staffAToken)
                                .header("X-Tenant-ID", TENANT_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.message").value("Original sale not found: " + saleB.getId()));
        }

        @Test
        @DisplayName("Return Security: Tenant A attempts to return Tenant B's saleItemId on Tenant A sale (Rejected - 404 Not Found)")
        void testTenantA_ReturnTenantBVariantItem_Rejected() throws Exception {
                ProcessReturnRequest request = ProcessReturnRequest.builder()
                                .saleId(saleA.getId()) // Tenant A sale
                                .items(List.of(ReturnItemRequest.builder()
                                                .saleItemId(saleItemB.getId()) // Tenant B item
                                                .quantity(1)
                                                .itemCondition("RESALABLE")
                                                .build()))
                                .refundPaymentMethod("CASH")
                                .reason("Cross-tenant sale item attack")
                                .build();

                mockMvc.perform(post("/api/v1/returns")
                                .header("Authorization", "Bearer " + staffAToken)
                                .header("X-Tenant-ID", TENANT_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.message").value("Sale item not found: " + saleItemB.getId()));
        }

        @Test
        @DisplayName("Return Security: Tenant A attempts to exchange with Tenant B's replacement variant (Rejected - 404 Not Found)")
        void testTenantA_ExchangeTenantBReplacementVariant_Rejected() throws Exception {
                ProcessExchangeRequest request = ProcessExchangeRequest.builder()
                                .saleId(saleA.getId())
                                .returnItems(List.of(ReturnItemRequest.builder()
                                                .saleItemId(saleItemA.getId())
                                                .quantity(1)
                                                .itemCondition("RESALABLE")
                                                .build()))
                                .replacementItems(List.of(ExchangeReplacementRequest.builder()
                                                .variantId(variantB.getId()) // Tenant B variant
                                                .quantity(1)
                                                .build()))
                                .additionalPaymentMethod("CASH")
                                .reason("Cross-tenant exchange attack")
                                .build();

                mockMvc.perform(post("/api/v1/returns/exchange")
                                .header("Authorization", "Bearer " + staffAToken)
                                .header("X-Tenant-ID", TENANT_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.message")
                                                .value("Replacement product variant not found: " + variantB.getId()));
        }

        @Test
        @DisplayName("Return Security: Tenant A attempts to view Tenant B's return by ID (Rejected - 404 Not Found)")
        void testTenantA_AccessTenantBReturnById_Rejected() throws Exception {
                mockMvc.perform(get("/api/v1/returns/" + returnB.getId())
                                .header("Authorization", "Bearer " + staffAToken)
                                .header("X-Tenant-ID", TENANT_A))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.message").value("Return not found: " + returnB.getId()));
        }

        @Test
        @DisplayName("Return Security: Tenant A attempts to view Tenant B's return receipt (Rejected - 404 Not Found)")
        void testTenantA_AccessTenantBReturnReceipt_Rejected() throws Exception {
                mockMvc.perform(get("/api/v1/returns/" + returnB.getId() + "/receipt")
                                .header("Authorization", "Bearer " + staffAToken)
                                .header("X-Tenant-ID", TENANT_A))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.message").value("Return not found: " + returnB.getId()));
        }

        @Test
        @DisplayName("Return Security: Forged or non-existent sale ID rejected safely (404 Not Found)")
        void testReturn_ForgedSaleId_Rejected() throws Exception {
                mockMvc.perform(get("/api/v1/returns/eligibility/999999999")
                                .header("Authorization", "Bearer " + staffAToken)
                                .header("X-Tenant-ID", TENANT_A))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.success").value(false));
        }

        // =========================================================================
        // 2. GST CREDIT / DEBIT NOTE SECURITY TESTS
        // =========================================================================

        @Test
        @DisplayName("GST Security: Tenant A accesses its own credit note (Allowed - 200 OK)")
        void testTenantA_AccessOwnCreditNote_Allowed() throws Exception {
                mockMvc.perform(get("/api/v1/gst/notes/" + noteA.getId())
                                .header("Authorization", "Bearer " + ownerAToken)
                                .header("X-Tenant-ID", TENANT_A))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.noteId").value(noteA.getId()))
                                .andExpect(jsonPath("$.data.tenantId").value(TENANT_A));
        }

        @Test
        @DisplayName("GST Security: Tenant A attempts to access Tenant B's credit note (Rejected - 404 Not Found)")
        void testTenantA_AccessTenantBCreditNote_Rejected() throws Exception {
                mockMvc.perform(get("/api/v1/gst/notes/" + noteB.getId())
                                .header("Authorization", "Bearer " + ownerAToken)
                                .header("X-Tenant-ID", TENANT_A))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.success").value(false));
        }

        @Test
        @DisplayName("GST Security: Tenant A attempts to create Credit Note against Tenant B's invoice (Rejected - 400 Bad Request)")
        void testTenantA_CreateCreditNoteAgainstTenantBInvoice_Rejected() throws Exception {
                CreateCreditDebitNoteRequestDto request = CreateCreditDebitNoteRequestDto.builder()
                                .originalInvoiceId(invoiceB.getId()) // Cross-tenant invoice
                                .noteType("CREDIT")
                                .reason("Cross-tenant note attempt")
                                .items(List.of(CreateCreditDebitNoteRequestDto.NoteItemRequest.builder()
                                                .itemDescription("Item")
                                                .quantity(1)
                                                .unitPrice(new BigDecimal("100.00"))
                                                .gstRate(new BigDecimal("12.00"))
                                                .build()))
                                .build();

                mockMvc.perform(post("/api/v1/gst/notes")
                                .header("Authorization", "Bearer " + ownerAToken)
                                .header("X-Tenant-ID", TENANT_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.message")
                                                .value("Original invoice not found: " + invoiceB.getId()));
        }

        @Test
        @DisplayName("GST Security: Tenant A attempts to create Debit Note against Tenant B's invoice (Rejected - 400 Bad Request)")
        void testTenantA_CreateDebitNoteAgainstTenantBInvoice_Rejected() throws Exception {
                CreateCreditDebitNoteRequestDto request = CreateCreditDebitNoteRequestDto.builder()
                                .originalInvoiceId(invoiceB.getId()) // Cross-tenant invoice
                                .noteType("DEBIT")
                                .reason("Cross-tenant debit note attempt")
                                .items(List.of(CreateCreditDebitNoteRequestDto.NoteItemRequest.builder()
                                                .itemDescription("Price Revision")
                                                .quantity(1)
                                                .unitPrice(new BigDecimal("50.00"))
                                                .gstRate(new BigDecimal("12.00"))
                                                .build()))
                                .build();

                mockMvc.perform(post("/api/v1/gst/notes")
                                .header("Authorization", "Bearer " + ownerAToken)
                                .header("X-Tenant-ID", TENANT_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.message")
                                                .value("Original invoice not found: " + invoiceB.getId()));
        }

        @Test
        @DisplayName("GST Security: Tenant A attempts to attach Tenant B's return record to Credit Note (Rejected - 400 Bad Request)")
        void testTenantA_AttachTenantBReturnToCreditNote_Rejected() throws Exception {
                CreateCreditDebitNoteRequestDto request = CreateCreditDebitNoteRequestDto.builder()
                                .originalInvoiceId(invoiceA.getId()) // Tenant A invoice
                                .returnId(returnB.getId()) // Cross-tenant return
                                .noteType("CREDIT")
                                .reason("Sales Return with cross-tenant return record")
                                .items(List.of(CreateCreditDebitNoteRequestDto.NoteItemRequest.builder()
                                                .itemDescription("Item")
                                                .quantity(1)
                                                .unitPrice(new BigDecimal("100.00"))
                                                .gstRate(new BigDecimal("12.00"))
                                                .build()))
                                .build();

                mockMvc.perform(post("/api/v1/gst/notes")
                                .header("Authorization", "Bearer " + ownerAToken)
                                .header("X-Tenant-ID", TENANT_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.message")
                                                .value("Return not found for this shop: " + returnB.getId()));
        }

        @Test
        @DisplayName("GST Security: Forged or non-existent invoice ID rejected safely (400 Bad Request)")
        void testGstNote_ForgedInvoiceId_Rejected() throws Exception {
                CreateCreditDebitNoteRequestDto request = CreateCreditDebitNoteRequestDto.builder()
                                .originalInvoiceId(999999999L)
                                .noteType("CREDIT")
                                .reason("Forged test")
                                .items(List.of(CreateCreditDebitNoteRequestDto.NoteItemRequest.builder()
                                                .itemDescription("Item")
                                                .quantity(1)
                                                .unitPrice(new BigDecimal("10.00"))
                                                .build()))
                                .build();

                mockMvc.perform(post("/api/v1/gst/notes")
                                .header("Authorization", "Bearer " + ownerAToken)
                                .header("X-Tenant-ID", TENANT_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request)))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.message").value("Original invoice not found: 999999999"));
        }

        // =========================================================================
        // 3. STAFF MANAGEMENT SECURITY TESTS
        // =========================================================================

        @Test
        @DisplayName("Staff Security: Tenant A owner views its own staff list (Allowed - 200 OK)")
        void testTenantA_ViewOwnStaff_Allowed() throws Exception {
                mockMvc.perform(get("/api/v1/tenant/staff")
                                .header("Authorization", "Bearer " + ownerAToken)
                                .header("X-Tenant-ID", TENANT_A))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data").isArray());
        }

        @Test
        @DisplayName("Staff Security: Tenant A owner attempts to lookup Tenant B staff by ID (Rejected - 404 Not Found)")
        void testTenantA_AccessTenantBStaffById_Rejected() throws Exception {
                mockMvc.perform(get("/api/v1/tenant/staff/" + staffB.getId())
                                .header("Authorization", "Bearer " + ownerAToken)
                                .header("X-Tenant-ID", TENANT_A))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.message").value("Staff member not found: " + staffB.getId()));
        }

        @Test
        @DisplayName("Staff Security: Tenant A owner attempts to toggle Tenant B staff status (Rejected - 404 Not Found)")
        void testTenantA_ToggleTenantBStaffStatus_Rejected() throws Exception {
                mockMvc.perform(patch("/api/v1/tenant/staff/" + staffB.getId() + "/status")
                                .header("Authorization", "Bearer " + ownerAToken)
                                .header("X-Tenant-ID", TENANT_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("active", false))))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.message").value("User not found: " + staffB.getId()));
        }

        @Test
        @DisplayName("Staff Security: Tenant A owner attempts to assign role to Tenant B staff (Rejected - 404 Not Found)")
        void testTenantA_AssignRoleToTenantBStaff_Rejected() throws Exception {
                mockMvc.perform(put("/api/v1/tenant/staff/" + staffB.getId() + "/role")
                                .header("Authorization", "Bearer " + ownerAToken)
                                .header("X-Tenant-ID", TENANT_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("roleName", "ROLE_SHOP_OWNER"))))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.message").value("Staff member not found: " + staffB.getId()));
        }

        @Test
        @DisplayName("Staff Security: Tenant A owner attempts to revoke Tenant B staff invitation (Rejected - 404 Not Found)")
        void testTenantA_RevokeTenantBInvitation_Rejected() throws Exception {
                mockMvc.perform(delete("/api/v1/tenant/staff/invitations/" + invitationB.getId())
                                .header("Authorization", "Bearer " + ownerAToken)
                                .header("X-Tenant-ID", TENANT_A))
                                .andExpect(status().isNotFound())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.message").value("Invitation not found: " + invitationB.getId()));
        }

        @Test
        @DisplayName("Staff Security: Regular Staff cannot access Staff Management endpoints (403 Forbidden)")
        void testStaff_CannotAccessStaffManagementEndpoints_Forbidden() throws Exception {
                mockMvc.perform(get("/api/v1/tenant/staff")
                                .header("Authorization", "Bearer " + staffAToken)
                                .header("X-Tenant-ID", TENANT_A))
                                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Staff Security: Regular Staff cannot elevate their own permissions (403 Forbidden)")
        void testStaff_CannotElevateOwnPrivileges_Forbidden() throws Exception {
                mockMvc.perform(put("/api/v1/tenant/staff/" + staffA.getId() + "/role")
                                .header("Authorization", "Bearer " + staffAToken)
                                .header("X-Tenant-ID", TENANT_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("roleName", "ROLE_SUPER_ADMIN"))))
                                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Staff Security: Shop Owner cannot assign ROLE_SUPER_ADMIN (Rejected - 400 Bad Request)")
        void testOwner_CannotAssignSuperAdminRole_Rejected() throws Exception {
                mockMvc.perform(put("/api/v1/tenant/staff/" + staffA.getId() + "/role")
                                .header("Authorization", "Bearer " + ownerAToken)
                                .header("X-Tenant-ID", TENANT_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("roleName", "ROLE_SUPER_ADMIN"))))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.message")
                                                .value("ROLE_SUPER_ADMIN cannot be assigned at tenant level"));
        }

        @Test
        @DisplayName("Staff Security: User cannot modify their own role (Rejected - 400 Bad Request)")
        void testUser_CannotModifyOwnRole_Rejected() throws Exception {
                mockMvc.perform(put("/api/v1/tenant/staff/" + ownerA.getId() + "/role")
                                .header("Authorization", "Bearer " + ownerAToken)
                                .header("X-Tenant-ID", TENANT_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("roleName", "ROLE_STAFF"))))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.message").value("Users cannot modify their own role"));
        }

        @Test
        @DisplayName("Staff Security: User cannot deactivate their own account (Rejected - 400 Bad Request)")
        void testUser_CannotDeactivateOwnAccount_Rejected() throws Exception {
                mockMvc.perform(patch("/api/v1/tenant/staff/" + ownerA.getId() + "/status")
                                .header("Authorization", "Bearer " + ownerAToken)
                                .header("X-Tenant-ID", TENANT_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("active", false))))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.success").value(false))
                                .andExpect(jsonPath("$.message").value("You cannot deactivate your own account"));
        }

        // =========================================================================
        // 4. SUPER ADMIN & AUTHORIZATION REGRESSION TESTS
        // =========================================================================

        @Test
        @DisplayName("Super Admin: Can access Tenant A and Tenant B staff management with X-Tenant-ID")
        void testSuperAdmin_CanAccessTenantsStaff() throws Exception {
                mockMvc.perform(get("/api/v1/tenant/staff")
                                .header("Authorization", "Bearer " + superAdminToken)
                                .header("X-Tenant-ID", TENANT_A))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true));

                mockMvc.perform(get("/api/v1/tenant/staff")
                                .header("Authorization", "Bearer " + superAdminToken)
                                .header("X-Tenant-ID", TENANT_B))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true));
        }
}