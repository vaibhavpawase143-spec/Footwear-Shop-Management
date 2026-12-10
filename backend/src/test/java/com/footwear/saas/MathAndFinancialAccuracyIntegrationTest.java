package com.footwear.saas;

import com.fasterxml.jackson.databind.JsonNode;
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
import com.footwear.saas.modules.gst.dto.GstCalculationItemRequestDto;
import com.footwear.saas.modules.gst.dto.GstCalculationResultDto;
import com.footwear.saas.modules.gst.dto.UpdateGstSettingRequestDto;
import com.footwear.saas.modules.gst.service.GstCalculationService;
import com.footwear.saas.modules.gst.service.GstSettingsService;
import com.footwear.saas.modules.inventory.dto.OpeningStockRequest;
import com.footwear.saas.modules.inventory.dto.StockAdjustmentItemRequest;
import com.footwear.saas.modules.inventory.dto.StockAdjustmentRequest;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.locations.dto.LocationDtos.CreateLocationRequest;
import com.footwear.saas.modules.locations.dto.LocationDtos.CreateStockTransferItemRequest;
import com.footwear.saas.modules.locations.dto.LocationDtos.CreateStockTransferRequest;
import com.footwear.saas.modules.locations.dto.LocationDtos.LocationDto;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.pos.dto.CartItemRequest;
import com.footwear.saas.modules.pos.dto.CheckoutRequest;
import com.footwear.saas.modules.pos.dto.PaymentRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.CreatePurchaseReturnItemRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.CreatePurchaseReturnRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.ReceiveGrnItemRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.ReceiveGrnRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.RecordSupplierPaymentRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.SaveSupplierRequest;
import com.footwear.saas.modules.reports.dto.SalesOverviewDto;
import com.footwear.saas.modules.reports.service.ReportsAnalyticsService;
import com.footwear.saas.modules.returns.dto.ExchangeReplacementRequest;
import com.footwear.saas.modules.returns.dto.ProcessExchangeRequest;
import com.footwear.saas.modules.returns.dto.ProcessReturnRequest;
import com.footwear.saas.modules.returns.dto.ReturnItemRequest;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.entity.TenantSettings;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.modules.tenant.repository.TenantSettingsRepository;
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
public class MathAndFinancialAccuracyIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JwtTokenProvider tokenProvider;
    @Autowired private TenantRepository tenantRepository;
    @Autowired private TenantSettingsRepository tenantSettingsRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private BrandRepository brandRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private FootwearSizeSystemRepository sizeSystemRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private ProductVariantRepository variantRepository;
    @Autowired private LocationService locationService;
    @Autowired private InventoryRepository inventoryRepository;
    @Autowired private GstSettingsService gstSettingsService;
    @Autowired private GstCalculationService gstCalculationService;
    @Autowired private ReportsAnalyticsService reportsAnalyticsService;

    private String tenantId;
    private String ownerToken;
    private LocationDto locA;
    private LocationDto locB;
    private ProductVariant variantA;
    private ProductVariant variantB;
    private String sfx;

    @BeforeEach
    void setup() {
        sfx = UUID.randomUUID().toString().substring(0, 6);
        tenantId = "math_" + sfx;
        TenantContext.setTenantId(tenantId);

        tenantRepository.save(Tenant.builder()
                .id(tenantId).name("Math Footwear " + sfx).subdomain("math-" + sfx).status("ACTIVE").currency("INR").build());
        tenantSettingsRepository.save(TenantSettings.builder()
                .tenantId(tenantId)
                .defaultTaxRate(new BigDecimal("12.00"))
                .allowStaffDiscount(true)
                .maxDiscountPercentage(new BigDecimal("50.00"))
                .build());

        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));
        User ownerUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("owm_" + sfx).email("owm_" + sfx + "@shop.com")
                .firstName("Owner").lastName("Math").passwordHash("pw").isActive(true).roles(Set.of(ownerRole)).build());
        ownerToken = "Bearer " + tokenProvider.generateAccessToken(ownerUser);

        locA = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("LA").name("Main Store").locationType("STORE").build());
        locB = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("LB").name("Godown").locationType("WAREHOUSE").build());

        Brand brand = brandRepository.save(Brand.builder().tenantId(tenantId).name("Bata_" + sfx).code("BT" + sfx).isActive(true).build());
        Category cat = categoryRepository.save(Category.builder().tenantId(tenantId).name("Formal_" + sfx).code("FM" + sfx).isActive(true).build());
        FootwearSizeSystem ss = sizeSystemRepository.findAll().stream().findFirst()
                .orElseGet(() -> sizeSystemRepository.save(FootwearSizeSystem.builder().code("UK_" + sfx).name("UK").region("UK").build()));
        Product prod = productRepository.save(Product.builder()
                .tenantId(tenantId).name("Derby " + sfx).articleNumber("ARTM-" + sfx).brand(brand).category(cat).gender("MEN").status("ACTIVE").build());
        variantA = variantRepository.save(ProductVariant.builder()
                .tenantId(tenantId).product(prod).sizeSystem(ss).sizeValue("8").color("Black")
                .sku("SKUMA-" + sfx).barcode("BCMA-" + sfx)
                .sellingPrice(new BigDecimal("999.00")).mrp(new BigDecimal("1200.00")).status("ACTIVE").build());
        variantB = variantRepository.save(ProductVariant.builder()
                .tenantId(tenantId).product(prod).sizeSystem(ss).sizeValue("9").color("Brown")
                .sku("SKUMB-" + sfx).barcode("BCMB-" + sfx)
                .sellingPrice(new BigDecimal("1299.00")).mrp(new BigDecimal("1500.00")).status("ACTIVE").build());
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("1 & 2: Stock conservation across Opening/GRN/Sale/Returns/Adjustment/Transfer and Weighted-Average Unit Cost")
    void stockConservation_and_weightedAverageCost() throws Exception {
        // Opening stock: 3 units at locA (avgUnitCost = 0 initially)
        OpeningStockRequest openReq = OpeningStockRequest.builder()
                .locationId(locA.getId()).variantId(variantA.getId()).quantity(3).build();
        mockMvc.perform(post("/api/v1/inventory/opening-stock")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(openReq)))
                .andExpect(status().isCreated());

        // Supplier + GRN #1: 3 units @ 400.00 -> existing=3 (avg=0) => (0*3 + 400*3)/6 = 200.00
        MvcResult supRes = mockMvc.perform(post("/api/v1/purchases/suppliers")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(SaveSupplierRequest.builder()
                                .code("SUPM-" + sfx).name("Math Vendor").build())))
                .andExpect(status().isCreated()).andReturn();
        Long supplierId = objectMapper.readTree(supRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/purchases/grns")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ReceiveGrnRequest.builder()
                                .supplierId(supplierId).locationId(locA.getId())
                                .items(List.of(ReceiveGrnItemRequest.builder()
                                        .variantId(variantA.getId()).receivedQty(3).unitCost(new BigDecimal("400.00")).build()))
                                .build())))
                .andExpect(status().isCreated());
        assertThat(variantRepository.findById(variantA.getId()).orElseThrow().getAvgUnitCost())
                .isEqualByComparingTo("200.00");

        // GRN #2: 4 units @ 550.55 -> existing=6 (avg=200.00) => (1200.00 + 2202.20)/10 = 340.22
        mockMvc.perform(post("/api/v1/purchases/grns")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ReceiveGrnRequest.builder()
                                .supplierId(supplierId).locationId(locA.getId())
                                .items(List.of(ReceiveGrnItemRequest.builder()
                                        .variantId(variantA.getId()).receivedQty(4).unitCost(new BigDecimal("550.55")).build()))
                                .build())))
                .andExpect(status().isCreated());
        assertThat(variantRepository.findById(variantA.getId()).orElseThrow().getAvgUnitCost())
                .isEqualByComparingTo("340.22");
        // Total stock at locA = 3 + 3 + 4 = 10

        // Purchase Return 1 unit -> locA = 9
        mockMvc.perform(post("/api/v1/purchases/returns")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(CreatePurchaseReturnRequest.builder()
                                .supplierId(supplierId).locationId(locA.getId()).reason("Scuff")
                                .items(List.of(CreatePurchaseReturnItemRequest.builder()
                                        .variantId(variantA.getId()).returnQty(1).unitCost(new BigDecimal("550.55")).build()))
                                .build())))
                .andExpect(status().isCreated());

        // Stock Adjustment (physical count 9 -> 11, delta +2) -> locA = 11
        StockAdjustmentRequest adjReq = StockAdjustmentRequest.builder()
                .locationId(locA.getId()).adjustmentType("PHYSICAL_COUNT").reason("Audit")
                .items(List.of(StockAdjustmentItemRequest.builder()
                        .variantId(variantA.getId()).physicalQuantity(11).build()))
                .build();
        mockMvc.perform(post("/api/v1/inventory/adjustments")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(adjReq)))
                .andExpect(status().is2xxSuccessful());

        // Inter-location Transfer: 3 units locA -> locB (dispatch + receive) => locA=8, locB=3
        MvcResult txRes = mockMvc.perform(post("/api/v1/locations/transfers")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(CreateStockTransferRequest.builder()
                                .sourceLocationId(locA.getId()).destinationLocationId(locB.getId())
                                .items(List.of(CreateStockTransferItemRequest.builder()
                                        .variantId(variantA.getId()).quantity(3).build()))
                                .build())))
                .andExpect(status().isOk()).andReturn();
        Long txId = objectMapper.readTree(txRes.getResponse().getContentAsString()).path("data").path("id").asLong();
        mockMvc.perform(post("/api/v1/locations/transfers/" + txId + "/dispatch")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/locations/transfers/" + txId + "/receive")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk());

        Inventory invA = inventoryRepository.findByTenantIdAndLocationIdAndVariantId(tenantId, locA.getId(), variantA.getId()).orElseThrow();
        Inventory invB = inventoryRepository.findByTenantIdAndLocationIdAndVariantId(tenantId, locB.getId(), variantA.getId()).orElseThrow();
        assertThat(invA.getQuantity()).isEqualTo(8);
        assertThat(invB.getQuantity()).isEqualTo(3);
    }

    @Test
    @DisplayName("3: GST Intra-State 50/50 split (odd paise), Inter-State IGST, Inclusive vs Exclusive, and POS Checkout Rounding")
    void gstAndPosCheckoutMath() throws Exception {
        // Seed GST Settings (State 27 Maharashtra, REGULAR, EXCLUSIVE)
        gstSettingsService.updateSettings(
                tenantId,
                UpdateGstSettingRequestDto.builder()
                        .gstRegistrationType("REGULAR")
                        .gstin("27AABCM1234F1Z5")
                        .legalBusinessName("Math Footwear")
                        .defaultCalculationMode("EXCLUSIVE")
                        .build(),
                "owm_" + sfx
        );

        // Odd-paise test: 100.25 * 12% = 12.03 -> CGST 6.02, SGST 6.01 (sum = 12.03)
        GstCalculationResultDto intraRes = gstCalculationService.calculateInvoiceGst(
                tenantId,
                "27",
                List.of(GstCalculationItemRequestDto.builder()
                        .productId(variantA.getProduct().getId())
                        .categoryId(variantA.getProduct().getCategory().getId())
                        .productName("Odd Paise Shoe")
                        .quantity(1)
                        .unitPrice(new BigDecimal("100.25"))
                        .build())
        );
        assertThat(intraRes.getTotalTaxableAmount()).isEqualByComparingTo("100.25");
        assertThat(intraRes.getTotalTaxAmount()).isEqualByComparingTo("12.03");
        assertThat(intraRes.getTotalCgstAmount()).isEqualByComparingTo("6.02");
        assertThat(intraRes.getTotalSgstAmount()).isEqualByComparingTo("6.01");
        assertThat(intraRes.getTotalIgstAmount()).isEqualByComparingTo("0.00");
        assertThat(intraRes.getGrandTotal()).isEqualByComparingTo("112.28");

        // Inter-State (State 29 Karnataka) + Inclusive mode: 112.00 @ 12% => taxable=100.00, IGST=12.00
        GstCalculationResultDto interRes = gstCalculationService.calculateInvoiceGst(
                tenantId,
                "29",
                List.of(GstCalculationItemRequestDto.builder()
                        .productId(variantA.getProduct().getId())
                        .categoryId(variantA.getProduct().getCategory().getId())
                        .productName("Interstate Shoe")
                        .quantity(1)
                        .unitPrice(new BigDecimal("112.00"))
                        .calculationModeOverride("INCLUSIVE")
                        .build())
        );
        assertThat(interRes.getTotalTaxableAmount()).isEqualByComparingTo("100.00");
        assertThat(interRes.getTotalIgstAmount()).isEqualByComparingTo("12.00");
        assertThat(interRes.getGrandTotal()).isEqualByComparingTo("112.00");

        // POS Checkout: 2 * 999.00 = 1998.00, 10% discount = 199.80 -> taxable = 1798.20, 12% tax = 215.78 -> grand = 2013.98
        mockMvc.perform(post("/api/v1/inventory/opening-stock")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(OpeningStockRequest.builder()
                                .locationId(locA.getId()).variantId(variantA.getId()).quantity(5).build())))
                .andExpect(status().isCreated());

        CheckoutRequest checkout = new CheckoutRequest();
        checkout.setLocationId(locA.getId());
        checkout.setDiscountPercentage(new BigDecimal("10.00"));
        CartItemRequest item = new CartItemRequest();
        item.setVariantId(variantA.getId());
        item.setQuantity(2);
        checkout.setItems(List.of(item));
        // Split payment: UPI 1000.00 + CASH 1020.00 = 2020.00 -> change = 6.02
        PaymentRequest upi = new PaymentRequest();
        upi.setPaymentMethod("UPI");
        upi.setAmount(new BigDecimal("1000.00"));
        PaymentRequest cash = new PaymentRequest();
        cash.setPaymentMethod("CASH");
        cash.setAmount(new BigDecimal("1020.00"));
        checkout.setPayments(List.of(upi, cash));

        mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(checkout)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.subtotal").value(1998.0))
                .andExpect(jsonPath("$.data.discountAmount").value(199.8))
                .andExpect(jsonPath("$.data.taxAmount").value(215.78))
                .andExpect(jsonPath("$.data.grandTotal").value(2013.98))
                .andExpect(jsonPath("$.data.paidAmount").value(2013.98))
                .andExpect(jsonPath("$.data.changeAmount").value(6.02));
    }

    @Test
    @DisplayName("4 & 5: COGS Snapshot, Gross/Net Profit, Partial Return, Exchange Balance Difference, and Supplier Payable Aging")
    void cogsProfit_returnsExchanges_and_payableAging() throws Exception {
        // 1. GRN: 4 units variantA @ 400.00 (payable = 1600.00), 2 units variantB @ 600.00 (payable = 2800.00)
        MvcResult supRes = mockMvc.perform(post("/api/v1/purchases/suppliers")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(SaveSupplierRequest.builder()
                                .code("SUPP2-" + sfx).name("Profit Vendor").build())))
                .andExpect(status().isCreated()).andReturn();
        Long supplierId = objectMapper.readTree(supRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/purchases/grns")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ReceiveGrnRequest.builder()
                                .supplierId(supplierId).locationId(locA.getId())
                                .items(List.of(
                                        ReceiveGrnItemRequest.builder().variantId(variantA.getId()).receivedQty(4).unitCost(new BigDecimal("400.00")).build(),
                                        ReceiveGrnItemRequest.builder().variantId(variantB.getId()).receivedQty(2).unitCost(new BigDecimal("600.00")).build()))
                                .build())))
                .andExpect(status().isCreated());

        // Pay 800.00 -> open payable = 2800 - 800 = 2000.00
        mockMvc.perform(post("/api/v1/purchases/payments")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(RecordSupplierPaymentRequest.builder()
                                .supplierId(supplierId).locationId(locA.getId())
                                .amount(new BigDecimal("800.00")).paymentMethod("CASH").build())))
                .andExpect(status().isCreated());

        // 2. POS Sale: 2 units variantA @ 999.00 -> subtotal = 1998.00, 12% tax = 239.76, grandTotal = 2237.76, COGS = 2*400 = 800.00
        CheckoutRequest checkout = new CheckoutRequest();
        checkout.setLocationId(locA.getId());
        CartItemRequest saleItem = new CartItemRequest();
        saleItem.setVariantId(variantA.getId());
        saleItem.setQuantity(2);
        checkout.setItems(List.of(saleItem));
        PaymentRequest pay = new PaymentRequest();
        pay.setPaymentMethod("CASH");
        pay.setAmount(new BigDecimal("2237.76"));
        checkout.setPayments(List.of(pay));

        MvcResult saleRes = mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(checkout)))
                .andExpect(status().isCreated()).andReturn();
        JsonNode saleNode = objectMapper.readTree(saleRes.getResponse().getContentAsString()).path("data");
        Long saleId = saleNode.path("id").asLong();
        Long saleItemId = saleNode.path("items").get(0).path("id").asLong();

        // 3. Subsequent GRN at higher cost (1000.00) must NOT change historical unit_cost_snapshot (800.00)
        mockMvc.perform(post("/api/v1/purchases/grns")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ReceiveGrnRequest.builder()
                                .supplierId(supplierId).locationId(locA.getId())
                                .items(List.of(ReceiveGrnItemRequest.builder()
                                        .variantId(variantA.getId()).receivedQty(2).unitCost(new BigDecimal("1000.00")).build()))
                                .build())))
                .andExpect(status().isCreated()); // payable += 2000 -> total payable = 4000.00

        // 4. Store Expense: 250.00 at locA
        mockMvc.perform(post("/api/v1/expenses")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(CreateExpenseRequest.builder()
                                .locationId(locA.getId()).category("RENT").amount(new BigDecimal("250.00")).description("Rent").build())))
                .andExpect(status().isCreated());

        // Verify COGS & Profit: netBilling=2237.76, outputTax=239.76, COGS=800.00 => grossProfit=1198.00, netProfit=1198.00-250.00=948.00
        SalesOverviewDto overview = reportsAnalyticsService.generateSalesOverview(
                tenantId, Instant.now().minus(1, ChronoUnit.HOURS), Instant.now().plus(1, ChronoUnit.HOURS), locA.getId());
        assertThat(overview.getTotalCogs()).isEqualByComparingTo("800.00");
        assertThat(overview.getGrossProfit()).isEqualByComparingTo("1198.00");
        assertThat(overview.getTotalExpenses()).isEqualByComparingTo("250.00");
        assertThat(overview.getNetProfit()).isEqualByComparingTo("948.00");

        // 5. Partial Return (1 unit variantA -> refund = 999.00) + Exchange (1 unit variantA=999.00 -> variantB=1299.00 => diff = +300.00)
        ProcessReturnRequest retReq = ProcessReturnRequest.builder()
                .saleId(saleId).processedLocationId(locA.getId())
                .refundPaymentMethod("CASH").reason("Too big")
                .items(List.of(ReturnItemRequest.builder().saleItemId(saleItemId).quantity(1).itemCondition("RESALABLE").build()))
                .build();
        mockMvc.perform(post("/api/v1/returns")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(retReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.netRefundAmount").value(999.0));

        ProcessExchangeRequest excReq = ProcessExchangeRequest.builder()
                .saleId(saleId).processedLocationId(locA.getId())
                .reason("Upgrade to brown").additionalPaymentMethod("UPI")
                .returnItems(List.of(ReturnItemRequest.builder().saleItemId(saleItemId).quantity(1).itemCondition("RESALABLE").build()))
                .replacementItems(List.of(ExchangeReplacementRequest.builder().variantId(variantB.getId()).quantity(1).build()))
                .build();
        mockMvc.perform(post("/api/v1/returns/exchange")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(excReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.additionalPaymentAmount").value(300.0));

        // 6. Supplier Payable Aging: 4000.00 in 0-30d bucket
        mockMvc.perform(get("/api/v1/reports/purchases/payable-aging")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalPayable").value(4000.0))
                .andExpect(jsonPath("$.data.total0To30").value(4000.0));
    }
}
