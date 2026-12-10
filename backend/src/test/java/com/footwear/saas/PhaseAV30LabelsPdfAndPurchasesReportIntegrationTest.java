package com.footwear.saas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.catalog.entity.*;
import com.footwear.saas.modules.catalog.repository.*;
import com.footwear.saas.modules.gst.repository.PurchaseGstEntryRepository;
import com.footwear.saas.modules.locations.dto.LocationDtos.CreateLocationRequest;
import com.footwear.saas.modules.locations.dto.LocationDtos.LocationDto;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.*;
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
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class PhaseAV30LabelsPdfAndPurchasesReportIntegrationTest {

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
    @Autowired private PurchaseGstEntryRepository purchaseGstEntryRepository;

    private String tenantId;
    private String ownerToken;
    private LocationDto loc;
    private ProductVariant variant;
    private String sfx;

    @BeforeEach
    void setup() {
        sfx = UUID.randomUUID().toString().substring(0, 6);
        tenantId = "pa30_" + sfx;
        TenantContext.setTenantId(tenantId);

        tenantRepository.save(Tenant.builder()
                .id(tenantId).name("PhaseA Shop " + sfx).subdomain("pa30-" + sfx).status("ACTIVE").currency("INR").build());

        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));

        User ownerUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("owpa_" + sfx).email("owpa_" + sfx + "@shop.com")
                .firstName("Owner").lastName("PA").passwordHash("pw").isActive(true).roles(Set.of(ownerRole)).build());
        ownerToken = "Bearer " + tokenProvider.generateAccessToken(ownerUser);

        loc = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("MN").name("Main Store").locationType("STORE").build());

        Brand brand = brandRepository.save(Brand.builder().tenantId(tenantId).name("Bata_" + sfx).code("BT" + sfx).isActive(true).build());
        Category cat = categoryRepository.save(Category.builder().tenantId(tenantId).name("Formal_" + sfx).code("FM" + sfx).isActive(true).build());
        FootwearSizeSystem ss = sizeSystemRepository.findAll().stream().findFirst()
                .orElseGet(() -> sizeSystemRepository.save(FootwearSizeSystem.builder().code("UK_" + sfx).name("UK").region("UK").build()));
        Product prod = productRepository.save(Product.builder()
                .tenantId(tenantId).name("Oxford " + sfx).articleNumber("ARTPA-" + sfx).brand(brand).category(cat).gender("MEN").status("ACTIVE").build());
        variant = variantRepository.save(ProductVariant.builder()
                .tenantId(tenantId).product(prod).sizeSystem(ss).sizeValue("9").color("Black")
                .sku("SKUPA-" + sfx).barcode("8901234567" + sfx.substring(0, 3))
                .sellingPrice(new BigDecimal("2499.00")).mrp(new BigDecimal("2999.00")).status("ACTIVE").build());
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("GRN -> Draft GST ITC bridge, PO/GRN/Barcode Label PDFs, and PURCHASES Category Report work end-to-end")
    void grnToGstBridge_pdfs_andPurchasesReport() throws Exception {
        // 1. Create Supplier
        SaveSupplierRequest supReq = SaveSupplierRequest.builder()
                .code("SUPA-" + sfx).name("Apex Footwear").gstin("27AABCA1234F1Z2").build();
        MvcResult supRes = mockMvc.perform(post("/api/v1/purchases/suppliers")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(supReq)))
                .andExpect(status().isCreated()).andReturn();
        Long supplierId = objectMapper.readTree(supRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // 2. Create PO
        CreatePurchaseOrderRequest poReq = CreatePurchaseOrderRequest.builder()
                .supplierId(supplierId).locationId(loc.getId()).status("ORDERED")
                .items(List.of(CreatePurchaseOrderItemRequest.builder()
                        .variantId(variant.getId()).orderedQty(4)
                        .unitCost(new BigDecimal("1200.00")).gstRate(new BigDecimal("12.00")).build()))
                .build();
        MvcResult poRes = mockMvc.perform(post("/api/v1/purchases/orders")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(poReq)))
                .andExpect(status().isCreated()).andReturn();
        Long poId = objectMapper.readTree(poRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // 3. Receive GRN with createDraftGstItc = true
        ReceiveGrnRequest grnReq = ReceiveGrnRequest.builder()
                .purchaseOrderId(poId)
                .supplierInvoiceNumber("SUP-INV-999")
                .createDraftGstItc(true)
                .items(List.of(ReceiveGrnItemRequest.builder()
                        .variantId(variant.getId()).receivedQty(4).build()))
                .build();
        MvcResult grnRes = mockMvc.perform(post("/api/v1/purchases/grns")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(grnReq)))
                .andExpect(status().isCreated()).andReturn();
        JsonNode grnData = objectMapper.readTree(grnRes.getResponse().getContentAsString()).path("data");
        Long grnId = grnData.path("id").asLong();
        assertThat(grnData.path("gstItcEntryId").asLong()).isGreaterThan(0);

        // Verify PurchaseGstEntry created
        assertThat(purchaseGstEntryRepository.findByTenantIdOrderBySupplierInvoiceDateDesc(tenantId)).hasSize(1);

        // 4. Download PO PDF, GRN PDF, GRN Barcode Labels PDF, Catalog Barcode Labels PDF
        String[] pdfEndpoints = {
                "/api/v1/purchases/orders/" + poId + "/pdf",
                "/api/v1/purchases/grns/" + grnId + "/pdf",
                "/api/v1/purchases/grns/" + grnId + "/labels/pdf",
                "/api/v1/catalog/labels/pdf?variantIds=" + variant.getId() + "&copies=2"
        };
        for (String ep : pdfEndpoints) {
            MvcResult pdfRes = mockMvc.perform(get(ep)
                            .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                    .andReturn();
            assertThat(pdfRes.getResponse().getContentAsByteArray()).isNotEmpty();
        }

        // 5. PURCHASES category report & export unblocked
        mockMvc.perform(get("/api/v1/reports/categories/PURCHASES")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.summaryMetrics['Total Purchase Orders']").value(1))
                .andExpect(jsonPath("$.data.summaryMetrics['Total GRNs Received']").value(1));

        MvcResult purExport = mockMvc.perform(get("/api/v1/reports/exports/category/PURCHASES/excel")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(purExport.getResponse().getContentAsByteArray()).isNotEmpty();
    }
}
