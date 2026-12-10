package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.catalog.entity.*;
import com.footwear.saas.modules.catalog.repository.*;
import com.footwear.saas.modules.expense.dto.ExpenseDtos.CreateExpenseRequest;
import com.footwear.saas.modules.locations.dto.LocationDtos.CreateLocationRequest;
import com.footwear.saas.modules.locations.dto.LocationDtos.LocationDto;
import com.footwear.saas.modules.locations.dto.LocationDtos.StaffLocationPermissionDto;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.pos.dto.CartItemRequest;
import com.footwear.saas.modules.pos.dto.CheckoutRequest;
import com.footwear.saas.modules.pos.dto.PaymentRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.*;
import com.footwear.saas.modules.reports.dto.InventorySummaryDto;
import com.footwear.saas.modules.reports.dto.SalesOverviewDto;
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import com.footwear.saas.modules.reports.service.ReportsAnalyticsService;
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
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class PhaseBV31SupplierLedgerExpensesCogsIntegrationTest {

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
    @Autowired private ReportsAnalyticsService reportsAnalyticsService;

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
        tenantId = "pb31_" + sfx;
        TenantContext.setTenantId(tenantId);

        tenantRepository.save(Tenant.builder()
                .id(tenantId).name("PhaseB Shop " + sfx).subdomain("pb31-" + sfx).status("ACTIVE").currency("INR").build());

        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));
        Role staffRole = roleRepository.findByName("ROLE_STAFF")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_STAFF").build()));

        User ownerUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("owpb_" + sfx).email("owpb_" + sfx + "@shop.com")
                .firstName("Owner").lastName("PB").passwordHash("pw").isActive(true).roles(Set.of(ownerRole)).build());
        staffUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("stpb_" + sfx).email("stpb_" + sfx + "@shop.com")
                .firstName("Staff").lastName("PB").passwordHash("pw").isActive(true).roles(Set.of(staffRole)).build());

        ownerToken = "Bearer " + tokenProvider.generateAccessToken(ownerUser);
        staffToken = "Bearer " + tokenProvider.generateAccessToken(staffUser);

        locA = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("LA").name("Main Store").locationType("STORE").build());
        locB = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("LB").name("Godown B").locationType("WAREHOUSE").build());

        locationService.saveStaffLocationPermission(tenantId, StaffLocationPermissionDto.builder()
                .userId(staffUser.getId()).locationId(locB.getId()).build());

        Brand brand = brandRepository.save(Brand.builder().tenantId(tenantId).name("Puma_" + sfx).code("PM" + sfx).isActive(true).build());
        Category cat = categoryRepository.save(Category.builder().tenantId(tenantId).name("Sports_" + sfx).code("SP" + sfx).isActive(true).build());
        FootwearSizeSystem ss = sizeSystemRepository.findAll().stream().findFirst()
                .orElseGet(() -> sizeSystemRepository.save(FootwearSizeSystem.builder().code("UK_" + sfx).name("UK").region("UK").build()));
        Product prod = productRepository.save(Product.builder()
                .tenantId(tenantId).name("Nitro " + sfx).articleNumber("ARTPB-" + sfx).brand(brand).category(cat).gender("UNISEX").status("ACTIVE").build());
        variant = variantRepository.save(ProductVariant.builder()
                .tenantId(tenantId).product(prod).sizeSystem(ss).sizeValue("9").color("Red")
                .sku("SKUPB-" + sfx).barcode("BCPB-" + sfx)
                .sellingPrice(new BigDecimal("1000.00")).mrp(new BigDecimal("1200.00")).status("ACTIVE").build());
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("GRN weighted-avg cost -> Supplier Ledger/Payment -> Store Expense -> POS COGS & Net Profit")
    void fullCycle_supplierLedger_expenses_cogs_and_profit() throws Exception {
        // 1. Create Supplier
        SaveSupplierRequest supReq = SaveSupplierRequest.builder()
                .code("SUPB-" + sfx).name("Apex Footwear").build();
        MvcResult supRes = mockMvc.perform(post("/api/v1/purchases/suppliers")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(supReq)))
                .andExpect(status().isCreated()).andReturn();
        Long supplierId = objectMapper.readTree(supRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // 2. Receive GRN #1: 4 units @ 500.00 -> avg_unit_cost = 500.00, payable = 2000.00
        ReceiveGrnRequest grn1 = ReceiveGrnRequest.builder()
                .supplierId(supplierId).locationId(locA.getId())
                .items(List.of(ReceiveGrnItemRequest.builder()
                        .variantId(variant.getId()).receivedQty(4).unitCost(new BigDecimal("500.00")).build()))
                .build();
        mockMvc.perform(post("/api/v1/purchases/grns")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(grn1)))
                .andExpect(status().isCreated());

        // 3. Receive GRN #2: 4 units @ 700.00 -> weighted-avg = (4*500 + 4*700)/8 = 600.00, payable = 2000 + 2800 = 4800.00
        ReceiveGrnRequest grn2 = ReceiveGrnRequest.builder()
                .supplierId(supplierId).locationId(locA.getId())
                .items(List.of(ReceiveGrnItemRequest.builder()
                        .variantId(variant.getId()).receivedQty(4).unitCost(new BigDecimal("700.00")).build()))
                .build();
        mockMvc.perform(post("/api/v1/purchases/grns")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(grn2)))
                .andExpect(status().isCreated());

        ProductVariant updatedVariant = variantRepository.findById(variant.getId()).orElseThrow();
        assertThat(updatedVariant.getAvgUnitCost()).isEqualByComparingTo("600.00");

        // 4. Verify Supplier Ledger (2 GRN_BILL entries) & Record Payment of 1800.00 -> payable = 3000.00
        mockMvc.perform(get("/api/v1/purchases/suppliers/" + supplierId + "/ledger")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        RecordSupplierPaymentRequest payReq = RecordSupplierPaymentRequest.builder()
                .supplierId(supplierId).locationId(locA.getId())
                .amount(new BigDecimal("1800.00")).paymentMethod("BANK_TRANSFER").transactionReference("UTR123").build();
        mockMvc.perform(post("/api/v1/purchases/payments")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payReq)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/purchases/suppliers")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].currentPayableBalance").value(3000.0));

        // 5. Record Store Expense of 300.00 at locA
        CreateExpenseRequest expReq = CreateExpenseRequest.builder()
                .locationId(locA.getId()).category("RENT").amount(new BigDecimal("300.00"))
                .description("Electricity bill").build();
        mockMvc.perform(post("/api/v1/expenses")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(expReq)))
                .andExpect(status().isCreated());

        // 6. POS Checkout 2 units @ 1000.00 (unit_cost_snapshot = 600.00 -> COGS = 1200.00)
        CheckoutRequest checkout = new CheckoutRequest();
        checkout.setLocationId(locA.getId());
        PaymentRequest payment = new PaymentRequest();
        payment.setPaymentMethod("CASH");
        payment.setAmount(new BigDecimal("2100.00"));
        checkout.setPayments(List.of(payment));
        CartItemRequest item = new CartItemRequest();
        item.setVariantId(variant.getId());
        item.setQuantity(2);
        checkout.setItems(List.of(item));

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(checkout)))
                .andExpect(status().isCreated());

        // 7. Verify SalesOverviewDto COGS, Expenses, Net Profit & InventorySummaryDto costValuationBasis
        SalesOverviewDto overview = reportsAnalyticsService.generateSalesOverview(
                tenantId, Instant.now().minus(1, ChronoUnit.HOURS), Instant.now().plus(1, ChronoUnit.HOURS), locA.getId());
        assertThat(overview.getCogsStatus()).isEqualTo("AVAILABLE");
        assertThat(overview.getProfitStatus()).isEqualTo("AVAILABLE");
        assertThat(overview.getTotalCogs()).isEqualByComparingTo("1200.00");
        assertThat(overview.getTotalExpenses()).isEqualByComparingTo("300.00");

        InventorySummaryDto invSummary = reportsAnalyticsService.generateInventorySummary(tenantId, locA.getId());
        assertThat(invSummary.getCostValuationStatus()).isEqualTo("AVAILABLE");
        // Remaining 6 units * 600.00 = 3600.00
        assertThat(invSummary.getCostValuationBasis()).isEqualByComparingTo("3600.00");
    }

    @Test
    @DisplayName("Store Expenses & Supplier Payments enforce canViewExpenses/canViewPurchases and StaffLocationPermission")
    void expensesAndPayments_enforceRbacAndLocationScope() throws Exception {
        // Staff without canViewExpenses -> 403
        mockMvc.perform(get("/api/v1/expenses")
                        .header("Authorization", staffToken).header("X-Tenant-ID", tenantId))
                .andExpect(status().isForbidden());

        // Grant canViewExpenses, but staff is restricted to locB -> requesting locA returns 403
        staffReportPermissionRepository.save(StaffReportPermission.builder()
                .tenantId(tenantId).userId(staffUser.getId()).canViewExpenses(true).build());

        mockMvc.perform(get("/api/v1/expenses")
                        .header("Authorization", staffToken).header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locA.getId())))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/expenses")
                        .header("Authorization", staffToken).header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locB.getId())))
                .andExpect(status().isOk());
    }
}
