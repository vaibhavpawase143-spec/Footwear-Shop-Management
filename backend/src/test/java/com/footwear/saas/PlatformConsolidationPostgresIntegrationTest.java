package com.footwear.saas;

import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.catalog.entity.*;
import com.footwear.saas.modules.catalog.repository.*;
import com.footwear.saas.modules.customer.entity.Customer;
import com.footwear.saas.modules.customer.repository.CustomerRepository;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.entity.SaleItem;
import com.footwear.saas.modules.pos.entity.SalePayment;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.pos.repository.SalePaymentRepository;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class PlatformConsolidationPostgresIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtTokenProvider tokenProvider;
    @Autowired private TenantRepository tenantRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private BrandRepository brandRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private FootwearSizeSystemRepository sizeSystemRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private ProductVariantRepository productVariantRepository;
    @Autowired private InventoryRepository inventoryRepository;
    @Autowired private SaleRepository saleRepository;
    @Autowired private SaleItemRepository saleItemRepository;
    @Autowired private SalePaymentRepository salePaymentRepository;
    @Autowired private CustomerRepository customerRepository;
    @Autowired private EntityManager entityManager;

    private String t1;
    private String t2;
    private String tSuspended;
    private String superAdminToken;
    private String ownerToken;
    private String staffToken;

    @BeforeEach
    void setUp() {
        String sfx = UUID.randomUUID().toString().substring(0, 6);
        t1 = "plat-t1-" + sfx;
        t2 = "plat-t2-" + sfx;
        tSuspended = "plat-susp-" + sfx;

        tenantRepository.save(Tenant.builder().id(t1).name("Platform Store One").subdomain("p1-" + sfx).status("ACTIVE").currency("INR").build());
        tenantRepository.save(Tenant.builder().id(t2).name("Platform Store Two").subdomain("p2-" + sfx).status("ACTIVE").currency("INR").build());
        tenantRepository.save(Tenant.builder().id(tSuspended).name("Suspended Store").subdomain("ps-" + sfx).status("SUSPENDED").currency("INR").build());

        Role adminRole = roleRepository.findByName("ROLE_SUPER_ADMIN").orElseGet(() ->
                roleRepository.save(Role.builder().name("ROLE_SUPER_ADMIN").description("Super Admin").build()));
        Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER").orElseGet(() ->
                roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").description("Shop Owner").build()));
        Role staffRole = roleRepository.findByName("ROLE_STAFF").orElseGet(() ->
                roleRepository.save(Role.builder().name("ROLE_STAFF").description("Staff").build()));

        User superAdmin = userRepository.save(User.builder()
                .tenantId(t1).username("sa_" + sfx).email("sa_" + sfx + "@sys.com")
                .firstName("Super").lastName("Admin").passwordHash("pw").isActive(true).roles(Set.of(adminRole)).build());
        User owner = userRepository.save(User.builder()
                .tenantId(t1).username("ow_" + sfx).email("ow_" + sfx + "@t1.com")
                .firstName("Shop").lastName("Owner").passwordHash("pw").isActive(true).roles(Set.of(ownerRole)).build());
        User staff = userRepository.save(User.builder()
                .tenantId(t1).username("st_" + sfx).email("st_" + sfx + "@t1.com")
                .firstName("Shop").lastName("Staff").passwordHash("pw").isActive(true).roles(Set.of(staffRole)).build());

        superAdminToken = "Bearer " + tokenProvider.generateAccessToken(superAdmin);
        ownerToken = "Bearer " + tokenProvider.generateAccessToken(owner);
        staffToken = "Bearer " + tokenProvider.generateAccessToken(staff);

        FootwearSizeSystem sizeSys = sizeSystemRepository.findAll().stream().findFirst().orElseGet(() ->
                sizeSystemRepository.save(FootwearSizeSystem.builder().name("UK").code("UK").region("UK").build()));

        seedTenantSale(t1, owner, sizeSys, "B1-" + sfx, "C1-" + sfx, "SKU1-" + sfx, new BigDecimal("2000.00"), 2);
        seedTenantSale(t2, owner, sizeSys, "B2-" + sfx, "C2-" + sfx, "SKU2-" + sfx, new BigDecimal("3000.00"), 1);
        seedTenantSale(tSuspended, owner, sizeSys, "B3-" + sfx, "C3-" + sfx, "SKU3-" + sfx, new BigDecimal("9999.00"), 1);

        entityManager.flush();
    }

    private void seedTenantSale(String tid, User staff, FootwearSizeSystem sizeSys, String bCode, String cCode, String sku, BigDecimal price, int qty) {
        Brand b = brandRepository.save(Brand.builder().tenantId(tid).name("Brand " + bCode).code(bCode).isActive(true).build());
        Category c = categoryRepository.save(Category.builder().tenantId(tid).name("Cat " + cCode).code(cCode).isActive(true).build());
        Product p = productRepository.save(Product.builder().tenantId(tid).name("Shoe " + sku).articleNumber("ART-" + sku).brand(b).category(c).gender("UNISEX").status("ACTIVE").build());
        ProductVariant v = productVariantRepository.save(ProductVariant.builder().tenantId(tid).product(p).sizeSystem(sizeSys).sizeValue("UK 8").color("Black").sku(sku).sellingPrice(price).mrp(price).status("ACTIVE").build());
        inventoryRepository.save(Inventory.builder().tenantId(tid).variant(v).quantity(10).lowStockThreshold(2).build());

        BigDecimal total = price.multiply(BigDecimal.valueOf(qty));
        Sale s = saleRepository.save(Sale.builder()
                .tenantId(tid).saleNumber("INV-" + sku).publicAccessToken(UUID.randomUUID().toString())
                .salesperson(staff).salespersonName("Shop Staff")
                .subtotal(total).discountAmount(BigDecimal.ZERO).taxRate(BigDecimal.ZERO).taxAmount(BigDecimal.ZERO)
                .grandTotal(total).paidAmount(total).dueAmount(BigDecimal.ZERO).paymentStatus("COMPLETED").build());
        saleItemRepository.save(SaleItem.builder()
                .tenantId(tid).sale(s).variant(v).productName(p.getName()).articleNumber(p.getArticleNumber())
                .brandName(b.getName()).sizeSystem("UK").sizeValue("UK 8").color("Black").sku(sku)
                .unitPrice(price).mrp(price).quantity(qty).discountAmount(BigDecimal.ZERO).itemTotal(total).build());
        salePaymentRepository.save(SalePayment.builder().tenantId(tid).sale(s).paymentMethod("CASH").amount(total).build());

        customerRepository.save(Customer.builder().tenantId(tid).name("Cust " + tid).phone("999" + sku.substring(sku.length() - 6)).currentBalance(new BigDecimal("250.00")).build());
    }

    @Test
    @DisplayName("API & PG: SUPER_ADMIN gets consolidated multi-tenant metrics without double-counting or suspended tenants")
    void testSuperAdmin_PlatformConsolidation_SuccessAndFiltering() throws Exception {
        mockMvc.perform(get("/api/v1/reports/platform/consolidation")
                        .header("Authorization", superAdminToken)
                        .param("tenantIds", t1 + "," + t2 + "," + tSuspended)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.matchedTenants").value(2)) // tSuspended excluded
                .andExpect(jsonPath("$.data.totalInvoices").value(2))
                .andExpect(jsonPath("$.data.totalUnitsSold").value(3))
                .andExpect(jsonPath("$.data.totalNetBilling").value(7000.0)) // 2000*2 + 3000*1 = 7000
                .andExpect(jsonPath("$.data.totalOutstandingUdhari").value(500.0)) // 250 + 250
                .andExpect(jsonPath("$.data.totalStockUnits").value(20))
                .andExpect(jsonPath("$.data.unsupportedDataGaps[0]").value("INTRA_TENANT_BRANCHES_NOT_MODELED_IN_V28"))
                .andExpect(jsonPath("$.data.unsupportedDataGaps[1]").value("WAREHOUSE_TRANSFERS_NOT_MODELED_IN_V28"));
    }

    @Test
    @DisplayName("Security: SHOP_OWNER and STAFF are strictly rejected with 403 Forbidden")
    void testPlatformConsolidation_RejectsOwnerAndStaff() throws Exception {
        mockMvc.perform(get("/api/v1/reports/platform/consolidation")
                        .header("Authorization", ownerToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/reports/platform/consolidation")
                        .header("Authorization", staffToken)
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());
    }
}
