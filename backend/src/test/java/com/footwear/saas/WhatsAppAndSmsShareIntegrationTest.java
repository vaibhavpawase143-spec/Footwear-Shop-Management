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
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.locations.dto.LocationDtos.CreateLocationRequest;
import com.footwear.saas.modules.locations.dto.LocationDtos.LocationDto;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.pos.dto.CartItemRequest;
import com.footwear.saas.modules.pos.dto.CheckoutRequest;
import com.footwear.saas.modules.pos.dto.PaymentRequest;
import com.footwear.saas.modules.pos.repository.InvoiceDeliveryLogRepository;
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

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class WhatsAppAndSmsShareIntegrationTest {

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
    @Autowired private InventoryRepository inventoryRepository;
    @Autowired private InvoiceDeliveryLogRepository deliveryLogRepository;

    private String tenantId;
    private String ownerToken;
    private Long saleId;
    private Long saleWithoutPhoneId;

    @BeforeEach
    void setup() throws Exception {
        String sfx = UUID.randomUUID().toString().substring(0, 6);
        tenantId = "share_" + sfx;
        TenantContext.setTenantId(tenantId);

        tenantRepository.save(Tenant.builder()
                .id(tenantId).name("Share Shop " + sfx).subdomain("sh-" + sfx).status("ACTIVE").currency("INR").build());

        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));
        User ownerUser = userRepository.save(User.builder()
                .tenantId(tenantId).username("owsh_" + sfx).email("owsh_" + sfx + "@shop.com")
                .firstName("Owner").lastName("SH").passwordHash("pw").isActive(true).roles(Set.of(ownerRole)).build());
        ownerToken = "Bearer " + tokenProvider.generateAccessToken(ownerUser);

        LocationDto loc = locationService.createLocation(tenantId, CreateLocationRequest.builder()
                .code("M1").name("Main").locationType("STORE").build());

        Brand brand = brandRepository.save(Brand.builder().tenantId(tenantId).name("B_" + sfx).code("B" + sfx).isActive(true).build());
        Category cat = categoryRepository.save(Category.builder().tenantId(tenantId).name("C_" + sfx).code("C" + sfx).isActive(true).build());
        FootwearSizeSystem ss = sizeSystemRepository.findAll().stream().findFirst()
                .orElseGet(() -> sizeSystemRepository.save(FootwearSizeSystem.builder().code("UK_" + sfx).name("UK").region("UK").build()));
        Product prod = productRepository.save(Product.builder()
                .tenantId(tenantId).name("Shoe " + sfx).articleNumber("ART_" + sfx).brand(brand).category(cat).gender("UNISEX").status("ACTIVE").build());
        ProductVariant variant = variantRepository.save(ProductVariant.builder()
                .tenantId(tenantId).product(prod).sizeSystem(ss).sizeValue("9").color("Black")
                .sku("SKU_" + sfx).barcode("BC_" + sfx).sellingPrice(new BigDecimal("1000.00")).mrp(new BigDecimal("1200.00")).status("ACTIVE").build());

        inventoryRepository.save(Inventory.builder()
                .tenantId(tenantId).locationId(loc.getId()).variant(variant).quantity(10).build());

        saleId = createSale(loc.getId(), variant.getId(), "9876543210");
        saleWithoutPhoneId = createSale(loc.getId(), variant.getId(), null);
    }

    private Long createSale(Long locationId, Long variantId, String phone) throws Exception {
        CheckoutRequest req = new CheckoutRequest();
        req.setLocationId(locationId);
        req.setCustomerName("Ravi");
        req.setCustomerPhone(phone);
        CartItemRequest item = new CartItemRequest();
        item.setVariantId(variantId);
        item.setQuantity(1);
        req.setItems(List.of(item));
        PaymentRequest pay = new PaymentRequest();
        pay.setPaymentMethod("CASH");
        pay.setAmount(new BigDecimal("1000.00"));
        req.setPayments(List.of(pay));

        MvcResult res = mockMvc.perform(post("/api/v1/pos/checkout")
                        .header("Authorization", ownerToken).header("X-Tenant-ID", tenantId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated()).andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).path("data").path("id").asLong();
    }

    @AfterEach
    void cleanup() {
        TenantContext.clear();
    }

    @Test
    @DisplayName("Generates WhatsApp & SMS share links with SPA ?invoice= URL without violating V7 delivery channel check")
    void generatesWhatsAppAndSmsShareLinks() throws Exception {
        mockMvc.perform(post("/api/v1/pos/sales/" + saleId + "/share/whatsapp")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recipientPhone").value("919876543210"))
                .andExpect(jsonPath("$.data.invoiceUrl").value(containsString("http://localhost:5173/?invoice=")))
                .andExpect(jsonPath("$.data.whatsappUrl").value(containsString("https://wa.me/919876543210")));

        mockMvc.perform(post("/api/v1/pos/sales/" + saleId + "/share/sms")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId)
                        .header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recipientPhone").value("919876543210"))
                .andExpect(jsonPath("$.data.invoiceUrl").value(containsString("http://localhost:5173/?invoice=")))
                .andExpect(jsonPath("$.data.smsUrl").value(containsString("sms:+919876543210?body=")));

        mockMvc.perform(post("/api/v1/pos/sales/" + saleWithoutPhoneId + "/share/sms")
                        .header("Authorization", ownerToken)
                        .header("X-Tenant-ID", tenantId))
                .andExpect(status().is4xxClientError());
    }
}
