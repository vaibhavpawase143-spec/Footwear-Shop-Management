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
import com.footwear.saas.modules.locations.dto.LocationDtos.CreateLocationRequest;
import com.footwear.saas.modules.locations.dto.LocationDtos.CreateStockTransferItemRequest;
import com.footwear.saas.modules.locations.dto.LocationDtos.CreateStockTransferRequest;
import com.footwear.saas.modules.locations.dto.LocationDtos.LocationDto;
import com.footwear.saas.modules.locations.dto.LocationDtos.StaffLocationPermissionDto;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.pos.dto.CartItemRequest;
import com.footwear.saas.modules.pos.dto.CheckoutRequest;
import com.footwear.saas.modules.pos.dto.PaymentRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.CreatePurchaseOrderItemRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.CreatePurchaseOrderRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.CreatePurchaseReturnItemRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.CreatePurchaseReturnRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.ReceiveGrnItemRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.ReceiveGrnRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.RecordSupplierPaymentRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.SaveSupplierRequest;
import com.footwear.saas.modules.reports.dto.CustomReportQueryDto;
import com.footwear.saas.modules.reports.dto.ScheduleReportRequestDto;
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import com.footwear.saas.modules.returns.dto.ProcessReturnRequest;
import com.footwear.saas.modules.returns.dto.ReturnItemRequest;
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
import java.time.LocalDate;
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
public class FullEndToEndJourneyIntegrationTest {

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
        tenantId = "e2e_" + sfx;
        TenantContext.setTenantId(tenantId);

        tenantRepository.save(Tenant.builder()
                .id(tenantId).name("E2E Footwear " + sfx).subdomain("e2e-" + sfx).status("ACTIVE").currency("INR").build());

        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));
        Role staffRole = roleRepository.findByName("ROLE_STAFF")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_STAFF").build()));

        User ownerUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("owe2e_" + sfx).email("owe2e_" + sfx + "@shop.com")
                .firstName("Owner").lastName("E2E").passwordHash("pw").isActive(true).roles(Set.of(ownerRole)).build());
        staffUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("ste2e_" + sfx).email("ste2e_" + sfx + "@shop.com")
                .firstName("Staff").lastName("E2E").passwordHash("pw").isActive(true).roles(Set.of(staffRole)).build());

        ownerToken = "Bearer " + tokenProvider.generateAccessToken(ownerUser);
        staffToken = "Bearer " + tokenProvider.generateAccessToken(staffUser);

        locA = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("LA").name("Flagship Store").locationType("STORE").build());
        locB = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("LB").name("Godown B").locationType("WAREHOUSE").build());

        locationService.saveStaffLocationPermission(tenantId, StaffLocationPermissionDto.builder()
                .userId(staffUser.getId()).locationId(locB.getId()).build());

        Brand brand = brandRepository.save(Brand.builder().tenantId(tenantId).name("Nike_" + sfx).code("NK" + sfx).isActive(true).build());
        Category cat = categoryRepository.save(Category.builder().tenantId(tenantId).name("Running_" + sfx).code("RN" + sfx).isActive(true).build());
        FootwearSizeSystem ss = sizeSystemRepository.findAll().stream().findFirst()
                .orElseGet(() -> sizeSystemRepository.save(FootwearSizeSystem.builder().code("UK_" + sfx).name("UK").region("UK").build()));
        Product prod = productRepository.save(Product.builder()
                .tenantId(tenantId).name("Air Zoom " + sfx).articleNumber("ARTE2E-" + sfx).brand(brand).category(cat).gender("UNISEX").status("ACTIVE").build());
        variant = variantRepository.save(ProductVariant.builder()
                .tenantId(tenantId).product(prod).sizeSystem(ss).sizeValue("9").color("Black")
                .sku("SKUE2E-" + sfx).barcode("890999" + sfx)
                .sellingPrice(new BigDecimal("2000.00")).mrp(new BigDecimal("2400.00")).status("ACTIVE").build());
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("Full End-to-End Footwear Retail SaaS Journey (Auth/RBAC -> Purchase/GRN/Return -> Transfer -> POS/Share/Return -> Expenses/GST/Reports)")
    void fullEndToEndRetailJourney() throws Exception {
        // E2E-01: StaffLocationPermission & Report RBAC
        staffReportPermissionRepository.save(StaffReportPermission.builder()
                .tenantId(tenantId).userId(staffUser.getId())
                .canViewSales(true).canViewPurchases(true).canViewExpenses(true).canExport(false).build());
        mockMvc.perform(get("/api/v1/reports/sales/overview")
                        .header("Authorization", staffToken).header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locA.getId())))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/reports/sales/overview")
                        .header("Authorization", staffToken).header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locB.getId())))
                .andExpect(status().isOk());

        // E2E-03: Supplier -> PO -> GRN (+ draft GST ITC) -> Payment -> Purchase Return -> PDFs & ZPL
        MvcResult supRes = mockMvc.perform(post("/api/v1/purchases/suppliers")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(SaveSupplierRequest.builder()
                                .code("SUPE2E-" + sfx).name("Metro Distributors").gstin("27AABCM1234F1Z5").build())))
                .andExpect(status().isCreated()).andReturn();
        Long supplierId = objectMapper.readTree(supRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        MvcResult poRes = mockMvc.perform(post("/api/v1/purchases/orders")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(CreatePurchaseOrderRequest.builder()
                                .supplierId(supplierId).locationId(locA.getId()).status("ORDERED").orderDate(LocalDate.now())
                                .items(List.of(CreatePurchaseOrderItemRequest.builder()
                                        .variantId(variant.getId()).orderedQty(10).unitCost(new BigDecimal("1000.00"))
                                        .gstRate(new BigDecimal("12.00")).build()))
                                .build())))
                .andExpect(status().isCreated()).andReturn();
        JsonNode poNode = objectMapper.readTree(poRes.getResponse().getContentAsString()).path("data");
        Long poId = poNode.path("id").asLong();
        Long poItemId = poNode.path("items").get(0).path("id").asLong();

        MvcResult grnRes = mockMvc.perform(post("/api/v1/purchases/grns")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ReceiveGrnRequest.builder()
                                .purchaseOrderId(poId).supplierId(supplierId).locationId(locA.getId())
                                .supplierInvoiceNumber("E2E-INV-01").createDraftGstItc(true)
                                .items(List.of(ReceiveGrnItemRequest.builder()
                                        .poItemId(poItemId).variantId(variant.getId()).receivedQty(10).unitCost(new BigDecimal("1000.00")).build()))
                                .build())))
                .andExpect(status().isCreated()).andReturn();
        Long grnId = objectMapper.readTree(grnRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/purchases/payments")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(RecordSupplierPaymentRequest.builder()
                                .supplierId(supplierId).locationId(locA.getId())
                                .amount(new BigDecimal("3000.00")).paymentMethod("BANK_TRANSFER").transactionReference("UTR-E2E-1").build())))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/purchases/returns")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(CreatePurchaseReturnRequest.builder()
                                .supplierId(supplierId).locationId(locA.getId()).reason("Box damaged")
                                .items(List.of(CreatePurchaseReturnItemRequest.builder()
                                        .variantId(variant.getId()).returnQty(2).unitCost(new BigDecimal("1000.00")).build()))
                                .build())))
                .andExpect(status().isCreated()); // Stock at locA = 8, Payable = 10000 - 3000 - 2000 = 5000

        mockMvc.perform(get("/api/v1/purchases/orders/" + poId + "/pdf")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/purchases/grns/" + grnId + "/pdf")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/catalog/labels/zpl")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .param("variantIds", String.valueOf(variant.getId())))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")));

        // E2E-02: Inter-location transfer locA -> locB (2 units -> locA=6, locB=2)
        mockMvc.perform(post("/api/v1/locations/transfers")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(CreateStockTransferRequest.builder()
                                .sourceLocationId(locA.getId()).destinationLocationId(locB.getId())
                                .items(List.of(CreateStockTransferItemRequest.builder()
                                        .variantId(variant.getId()).quantity(2).build()))
                                .notes("Rebalance").build())))
                .andExpect(status().isOk());

        // E2E-04: POS Checkout (2 units @ 2000 = 4000), ESC/POS, WhatsApp/SMS share, Public Invoice, Customer Return (1 unit)
        CheckoutRequest checkout = new CheckoutRequest();
        checkout.setLocationId(locA.getId());
        checkout.setCustomerName("Amit Patil");
        checkout.setCustomerPhone("9876543210");
        CartItemRequest saleItem = new CartItemRequest();
        saleItem.setVariantId(variant.getId());
        saleItem.setQuantity(2);
        checkout.setItems(List.of(saleItem));
        PaymentRequest cashPay = new PaymentRequest();
        cashPay.setPaymentMethod("CASH");
        cashPay.setAmount(new BigDecimal("2500.00"));
        PaymentRequest upiPay = new PaymentRequest();
        upiPay.setPaymentMethod("UPI");
        upiPay.setAmount(new BigDecimal("1500.00"));
        checkout.setPayments(List.of(cashPay, upiPay));

        MvcResult saleRes = mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(checkout)))
                .andExpect(status().isCreated()).andReturn();
        JsonNode saleNode = objectMapper.readTree(saleRes.getResponse().getContentAsString()).path("data");
        Long saleId = saleNode.path("id").asLong();
        Long saleItemId = saleNode.path("items").get(0).path("id").asLong();
        String publicToken = saleNode.path("publicAccessToken").asText();

        mockMvc.perform(get("/api/v1/pos/sales/" + saleId + "/escpos")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId).param("width", "80"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/pos/sales/" + saleId + "/share/whatsapp")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.invoiceUrl").value(containsString("/?invoice=" + publicToken)));
        mockMvc.perform(post("/api/v1/pos/sales/" + saleId + "/share/sms")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.smsUrl").value(containsString("sms:+919876543210")));
        mockMvc.perform(get("/api/v1/public/invoices/" + publicToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.grandTotal").value(4000.0));

        // Customer Return 1 unit
        ProcessReturnRequest retReq = new ProcessReturnRequest();
        retReq.setSaleId(saleId);
        retReq.setReason("Size tight");
        retReq.setRefundPaymentMethod("CASH");
        retReq.setProcessedLocationId(locA.getId());
        ReturnItemRequest retItem = new ReturnItemRequest();
        retItem.setSaleItemId(saleItemId);
        retItem.setQuantity(1);
        retItem.setItemCondition("RESALABLE");
        retReq.setItems(List.of(retItem));
        mockMvc.perform(post("/api/v1/returns")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(retReq)))
                .andExpect(status().isCreated());

        // E2E-05: Store Expense, Payable Aging, Expense Breakdown, Custom/Scheduled Reports, Exports
        mockMvc.perform(post("/api/v1/expenses")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(CreateExpenseRequest.builder()
                                .locationId(locA.getId()).category("RENT").amount(new BigDecimal("500.00")).description("Shop rent").build())))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/v1/reports/purchases/payable-aging")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalPayable").value(5000.0));

        mockMvc.perform(get("/api/v1/reports/expenses/category-breakdown")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .param("locationId", String.valueOf(locA.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpenses").value(500.0));

        CustomReportQueryDto customReq = new CustomReportQueryDto();
        customReq.setDimensions(List.of("PAYMENT_MODE"));
        customReq.setMetrics(List.of("COLLECTIONS", "INVOICE_COUNT"));
        mockMvc.perform(post("/api/v1/reports/custom/run")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(customReq)))
                .andExpect(status().isOk());

        ScheduleReportRequestDto schedReq = new ScheduleReportRequestDto();
        schedReq.setReportName("E2E Daily Sales");
        schedReq.setFrequency("DAILY");
        schedReq.setDeliveryTimeIst("21:00");
        schedReq.setRecipientEmail("owner@e2e.test");
        schedReq.setExportFormat("PDF");
        mockMvc.perform(post("/api/v1/reports/scheduled")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(schedReq)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/reports/exports/sales/excel")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", containsString("no-store")));
    }
}
