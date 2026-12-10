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
import com.footwear.saas.modules.catalog.repository.BrandRepository;
import com.footwear.saas.modules.catalog.repository.CategoryRepository;
import com.footwear.saas.modules.catalog.repository.FootwearSizeSystemRepository;
import com.footwear.saas.modules.catalog.repository.ProductRepository;
import com.footwear.saas.modules.catalog.repository.ProductVariantRepository;
import com.footwear.saas.modules.expense.dto.ExpenseDtos.CreateExpenseRequest;
import com.footwear.saas.modules.locations.dto.LocationDtos.CreateLocationRequest;
import com.footwear.saas.modules.locations.dto.LocationDtos.LocationDto;
import com.footwear.saas.modules.locations.dto.LocationDtos.StaffLocationPermissionDto;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.pos.dto.CartItemRequest;
import com.footwear.saas.modules.pos.dto.CheckoutRequest;
import com.footwear.saas.modules.pos.dto.PaymentRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.ReceiveGrnItemRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.ReceiveGrnRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.RecordSupplierPaymentRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.SaveSupplierRequest;
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.multitenancy.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class PhaseDV32EscPosZplAndAgingIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JwtTokenProvider tokenProvider;
    @Autowired private TenantRepository tenantRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private BrandRepository brandRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private FootwearSizeSystemRepository sizeSystemRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private ProductVariantRepository variantRepository;
    @Autowired private LocationService locationService;
    @Autowired private StaffReportPermissionRepository staffReportPermissionRepository;

    private String tenantId;
    private String ownerToken;
    private String staffToken;
    private User staffUser;
    private LocationDto locA;
    private LocationDto locB;
    private ProductVariant variant;
    private String sfx;

    @BeforeEach
    void setup() {
        sfx = UUID.randomUUID().toString().substring(0, 6);
        tenantId = "pd32_" + sfx;
        TenantContext.setTenantId(tenantId);

        tenantRepository.save(Tenant.builder()
                .id(tenantId).name("PhaseD Shop " + sfx).subdomain("pd32-" + sfx).status("ACTIVE").currency("INR").build());

        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));
        Role staffRole = roleRepository.findByName("ROLE_STAFF")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_STAFF").build()));

        User ownerUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("owpd_" + sfx).email("owpd_" + sfx + "@shop.com")
                .firstName("Owner").lastName("PD").passwordHash("pw").isActive(true).roles(Set.of(ownerRole)).build());
        staffUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("stpd_" + sfx).email("stpd_" + sfx + "@shop.com")
                .firstName("Staff").lastName("PD").passwordHash("pw").isActive(true).roles(Set.of(staffRole)).build());

        ownerToken = "Bearer " + tokenProvider.generateAccessToken(ownerUser);
        staffToken = "Bearer " + tokenProvider.generateAccessToken(staffUser);

        locA = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("LA").name("Store A").locationType("STORE").build());
        locB = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("LB").name("Store B").locationType("STORE").build());

        locationService.saveStaffLocationPermission(tenantId, StaffLocationPermissionDto.builder()
                .userId(staffUser.getId()).locationId(locB.getId()).build());

        Brand brand = brandRepository.save(Brand.builder().tenantId(tenantId).name("Reebok_" + sfx).code("RB" + sfx).isActive(true).build());
        Category cat = categoryRepository.save(Category.builder().tenantId(tenantId).name("Casual_" + sfx).code("CS" + sfx).isActive(true).build());
        FootwearSizeSystem ss = sizeSystemRepository.findAll().stream().findFirst()
                .orElseGet(() -> sizeSystemRepository.save(FootwearSizeSystem.builder().code("UK_" + sfx).name("UK").region("UK").build()));
        Product prod = productRepository.save(Product.builder()
                .tenantId(tenantId).name("Classic Leather " + sfx).articleNumber("ARTPD-" + sfx).brand(brand).category(cat).gender("UNISEX").status("ACTIVE").build());
        variant = variantRepository.save(ProductVariant.builder()
                .tenantId(tenantId).product(prod).sizeSystem(ss).sizeValue("8").color("White")
                .sku("SKUPD-" + sfx).barcode("89012345" + sfx)
                .sellingPrice(new BigDecimal("2000.00")).mrp(new BigDecimal("2500.00")).status("ACTIVE").build());
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("ESC/POS receipt, ZPL barcode labels, Supplier Payable Aging, and Expense Category Breakdown work end-to-end")
    void escPos_zpl_payableAging_and_expenseBreakdown() throws Exception {
        // 1. Create Supplier + GRN (5 units @ 1000 = 5000) + Partial Payment (1500 -> open payable = 3500)
        SaveSupplierRequest supReq = SaveSupplierRequest.builder().code("SUPD-" + sfx).name("Sole Partners").build();
        MvcResult supRes = mockMvc.perform(post("/api/v1/purchases/suppliers")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(supReq)))
                .andExpect(status().isCreated()).andReturn();
        Long supplierId = objectMapper.readTree(supRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        ReceiveGrnRequest grnReq = ReceiveGrnRequest.builder()
                .supplierId(supplierId).locationId(locA.getId())
                .items(List.of(ReceiveGrnItemRequest.builder().variantId(variant.getId()).receivedQty(5).unitCost(new BigDecimal("1000.00")).build()))
                .build();
        MvcResult grnRes = mockMvc.perform(post("/api/v1/purchases/grns")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(grnReq)))
                .andExpect(status().isCreated()).andReturn();
        Long grnId = objectMapper.readTree(grnRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        RecordSupplierPaymentRequest payReq = RecordSupplierPaymentRequest.builder()
                .supplierId(supplierId).locationId(locA.getId())
                .amount(new BigDecimal("1500.00")).paymentMethod("UPI").build();
        mockMvc.perform(post("/api/v1/purchases/payments")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(payReq)))
                .andExpect(status().isCreated());

        // 2. ZPL Labels (Catalog + GRN)
        MvcResult zplCatRes = mockMvc.perform(get("/api/v1/catalog/labels/zpl")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .param("variantIds", String.valueOf(variant.getId()))
                        .param("copies", "2"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andReturn();
        String zplCat = zplCatRes.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(zplCat).contains("^XA").contains("^BCN").contains(variant.getBarcode()).contains("^XZ");

        MvcResult zplGrnRes = mockMvc.perform(get("/api/v1/purchases/grns/" + grnId + "/labels/zpl")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andReturn();
        assertThat(zplGrnRes.getResponse().getContentAsString(StandardCharsets.UTF_8)).contains("^XA").contains("^XZ");

        // 3. POS Checkout + ESC/POS Receipt (58mm & 80mm)
        CheckoutRequest checkout = new CheckoutRequest();
        checkout.setLocationId(locA.getId());
        CartItemRequest item = new CartItemRequest();
        item.setVariantId(variant.getId());
        item.setQuantity(1);
        checkout.setItems(List.of(item));
        PaymentRequest pay = new PaymentRequest();
        pay.setPaymentMethod("CASH");
        pay.setAmount(new BigDecimal("2000.00"));
        checkout.setPayments(List.of(pay));

        MvcResult saleRes = mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(checkout)))
                .andExpect(status().isCreated()).andReturn();
        Long saleId = objectMapper.readTree(saleRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        MvcResult escPos58 = mockMvc.perform(get("/api/v1/pos/sales/" + saleId + "/escpos")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .param("width", "58"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")))
                .andReturn();
        String escText = escPos58.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(escText).startsWith("\u001B@").contains("GRAND TOTAL:").contains("2000.00");

        // 4. Supplier Payable Aging (3500 in 0-30d bucket)
        mockMvc.perform(get("/api/v1/reports/purchases/payable-aging")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalPayable").value(3500.0))
                .andExpect(jsonPath("$.data.total0To30").value(3500.0))
                .andExpect(jsonPath("$.data.suppliers[0].supplierName").value("Sole Partners"));

        // Staff without canViewPurchases -> 403
        mockMvc.perform(get("/api/v1/reports/purchases/payable-aging")
                        .header("Authorization", staffToken).header("X-Tenant-ID", tenantId))
                .andExpect(status().isForbidden());

        // 5. Store Expenses & Expense Category Breakdown (RENT=600, UTILITIES=400 at locA)
        mockMvc.perform(post("/api/v1/expenses")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(CreateExpenseRequest.builder()
                                .locationId(locA.getId()).category("RENT").amount(new BigDecimal("600.00")).description("Monthly rent").build())))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/v1/expenses")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(CreateExpenseRequest.builder()
                                .locationId(locA.getId()).category("UTILITIES").amount(new BigDecimal("400.00")).description("Power bill").build())))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/reports/expenses/category-breakdown")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locA.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpenses").value(1000.0))
                .andExpect(jsonPath("$.data.categories[0].category").value("RENT"))
                .andExpect(jsonPath("$.data.categories[0].sharePercent").value(60.0));

        // Staff restricted to locB gets 403 when querying locA expenses breakdown
        staffReportPermissionRepository.save(StaffReportPermission.builder()
                .tenantId(tenantId).userId(staffUser.getId()).canViewExpenses(true).build());
        mockMvc.perform(get("/api/v1/reports/expenses/category-breakdown")
                        .header("Authorization", staffToken).header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locA.getId())))
                .andExpect(status().isForbidden());
    }
}
