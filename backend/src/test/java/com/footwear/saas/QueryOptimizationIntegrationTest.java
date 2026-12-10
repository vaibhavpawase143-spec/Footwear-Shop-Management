package com.footwear.saas;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.JwtTokenProvider;
import com.footwear.saas.modules.catalog.dto.ProductDto;
import com.footwear.saas.modules.catalog.dto.ProductFilterCriteria;
import com.footwear.saas.modules.catalog.entity.*;
import com.footwear.saas.modules.catalog.repository.*;
import com.footwear.saas.modules.catalog.service.ProductService;
import com.footwear.saas.modules.pos.dto.SaleDto;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.entity.SaleItem;
import com.footwear.saas.modules.pos.entity.SalePayment;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.pos.service.PosService;
import com.footwear.saas.modules.returns.dto.ReturnResponseDto;
import com.footwear.saas.modules.returns.entity.ProductReturn;
import com.footwear.saas.modules.returns.entity.ReturnItem;
import com.footwear.saas.modules.returns.repository.ProductReturnRepository;
import com.footwear.saas.modules.returns.service.ReturnService;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.multitenancy.TenantContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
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
public class QueryOptimizationIntegrationTest {

        @Autowired
        private MockMvc mockMvc;

        @Autowired
        private ObjectMapper objectMapper;

        @Autowired
        private ProductService productService;

        @Autowired
        private PosService posService;

        @Autowired
        private ReturnService returnService;

        @Autowired
        private ProductRepository productRepository;

        @Autowired
        private ProductVariantRepository variantRepository;

        @Autowired
        private BrandRepository brandRepository;

        @Autowired
        private CategoryRepository categoryRepository;

        @Autowired
        private FootwearSizeSystemRepository sizeSystemRepository;

        @Autowired
        private SaleRepository saleRepository;

        @Autowired
        private ProductReturnRepository returnRepository;

        @Autowired
        private UserRepository userRepository;

        @Autowired
        private RoleRepository roleRepository;

        @Autowired
        private TenantRepository tenantRepository;

        @Autowired
        private JwtTokenProvider jwtTokenProvider;

        @Autowired
        private PasswordEncoder passwordEncoder;

        private final String TENANT_A = "opt-tenant-a";
        private final String TENANT_B = "opt-tenant-b";

        @BeforeEach
        void setUp() {
                // Ensure tenants exist
                ensureTenant(TENANT_A, "Optimization Shop A");
                ensureTenant(TENANT_B, "Optimization Shop B");
        }

        private void ensureTenant(String tenantId, String name) {
                if (!tenantRepository.existsById(tenantId)) {
                        tenantRepository.save(Tenant.builder()
                                        .id(tenantId)
                                        .name(name)
                                        .subdomain(tenantId)
                                        .status("ACTIVE")
                                        .currency("INR")
                                        .build());
                }
        }

        @Test
        @DisplayName("Product search: verifies entity graph eager loading of brand/category and bulk variant counts")
        @Transactional
        void testProductSearchOptimizationAndVariantCount() {
                TenantContext.setTenantId(TENANT_A);

                Brand brand = brandRepository.save(Brand.builder()
                                .tenantId(TENANT_A)
                                .name("OptBrand-" + UUID.randomUUID())
                                .code("OB-" + UUID.randomUUID().toString().substring(0, 5))
                                .build());

                Category cat = categoryRepository.save(Category.builder()
                                .tenantId(TENANT_A)
                                .name("OptCat-" + UUID.randomUUID())
                                .code("OC-" + UUID.randomUUID().toString().substring(0, 5))
                                .build());

                Category subcat = categoryRepository.save(Category.builder()
                                .tenantId(TENANT_A)
                                .name("OptSubCat-" + UUID.randomUUID())
                                .code("OSC-" + UUID.randomUUID().toString().substring(0, 5))
                                .parent(cat)
                                .build());

                FootwearSizeSystem ss = sizeSystemRepository.findAll().stream().findFirst()
                                .orElseGet(() -> sizeSystemRepository.save(
                                                FootwearSizeSystem.builder().code("UK").name("UK Sizing").build()));

                // Create 3 products: 2 with variants, 1 without
                Product p1 = productRepository.save(Product.builder()
                                .tenantId(TENANT_A)
                                .name("Shoe One")
                                .articleNumber("ART-OPT-01-" + UUID.randomUUID())
                                .brand(brand)
                                .category(cat)
                                .subcategory(subcat)
                                .gender("MEN")
                                .status("ACTIVE")
                                .build());

                Product p2 = productRepository.save(Product.builder()
                                .tenantId(TENANT_A)
                                .name("Shoe Two")
                                .articleNumber("ART-OPT-02-" + UUID.randomUUID())
                                .brand(brand)
                                .category(cat)
                                .subcategory(null) // test null subcategory
                                .gender("WOMEN")
                                .status("ACTIVE")
                                .build());

                // Attach variants
                variantRepository.save(ProductVariant.builder()
                                .tenantId(TENANT_A)
                                .product(p1)
                                .sizeSystem(ss)
                                .sizeValue("8")
                                .color("Black")
                                .sku("SKU-OPT-1A-" + UUID.randomUUID())
                                .sellingPrice(new BigDecimal("1200.00"))
                                .mrp(new BigDecimal("1500.00"))
                                .status("ACTIVE")
                                .build());

                variantRepository.save(ProductVariant.builder()
                                .tenantId(TENANT_A)
                                .product(p1)
                                .sizeSystem(ss)
                                .sizeValue("9")
                                .color("Brown")
                                .sku("SKU-OPT-1B-" + UUID.randomUUID())
                                .sellingPrice(new BigDecimal("1200.00"))
                                .mrp(new BigDecimal("1500.00"))
                                .status("ACTIVE")
                                .build());

                // Perform search
                ProductFilterCriteria criteria = ProductFilterCriteria.builder()
                                .keyword("Shoe")
                                .build();

                Page<ProductDto> results = productService.searchProducts(criteria,
                                PageRequest.of(0, 10, Sort.by("name").ascending()));

                assertThat(results.getContent()).isNotEmpty();
                ProductDto foundP1 = results.getContent().stream().filter(p -> p.getId().equals(p1.getId())).findFirst()
                                .orElse(null);
                assertThat(foundP1).isNotNull();
                assertThat(foundP1.getBrandName()).isEqualTo(brand.getName());
                assertThat(foundP1.getCategoryName()).isEqualTo(cat.getName());
                assertThat(foundP1.getSubcategoryName()).isEqualTo(subcat.getName());
                assertThat(foundP1.getVariantCount()).isEqualTo(2);

                ProductDto foundP2 = results.getContent().stream().filter(p -> p.getId().equals(p2.getId())).findFirst()
                                .orElse(null);
                assertThat(foundP2).isNotNull();
                assertThat(foundP2.getSubcategoryName()).isNull();
                assertThat(foundP2.getVariantCount()).isEqualTo(0);

                TenantContext.clear();
        }

        @Test
        @DisplayName("POS sales search: verifies batch fetching of items and payments without MultipleBagFetch or Cartesian product")
        @Transactional
        void testPosSalesSearchBatchFetching() {
                TenantContext.setTenantId(TENANT_A);

                Role staffRole = roleRepository.findByName("ROLE_STAFF")
                                .orElseGet(() -> roleRepository
                                                .save(Role.builder().name("ROLE_STAFF").description("Staff").build()));

                User salesperson = userRepository.save(User.builder()
                                .tenantId(TENANT_A)
                                .username("pos_cashier_" + UUID.randomUUID())
                                .email("pos_cashier_" + UUID.randomUUID() + "@test.com")
                                .passwordHash(passwordEncoder.encode("Password@123"))
                                .isActive(true)
                                .roles(Set.of(staffRole))
                                .build());

                Brand brand = brandRepository.save(Brand.builder().tenantId(TENANT_A).name("Pos Brand " + UUID.randomUUID()).code("PB" + UUID.randomUUID().toString().substring(0, 4)).build());
                Category cat = categoryRepository.save(Category.builder().tenantId(TENANT_A).name("Pos Cat " + UUID.randomUUID()).code("PC" + UUID.randomUUID().toString().substring(0, 4)).build());
                Product product = productRepository.save(Product.builder().tenantId(TENANT_A).brand(brand).category(cat).name("Pos Product").articleNumber("ART-POS-" + UUID.randomUUID()).gender("UNISEX").status("ACTIVE").build());
                FootwearSizeSystem sizeSys = sizeSystemRepository.findByCodeIgnoreCase("UK").orElseGet(() ->
                                sizeSystemRepository.save(FootwearSizeSystem.builder().code("UK").name("UK").region("UK").build()));
                ProductVariant variant = variantRepository.save(ProductVariant.builder()
                                .tenantId(TENANT_A).product(product).sizeSystem(sizeSys).sizeValue("8").color("Black").sku("SKU-POS-" + UUID.randomUUID())
                                .sellingPrice(new BigDecimal("1000.00")).mrp(new BigDecimal("1200.00")).status("ACTIVE").build());

                // Create 2 sales with multiple items and payments
                for (int i = 1; i <= 2; i++) {
                        Sale sale = Sale.builder()
                                        .tenantId(TENANT_A)
                                        .saleNumber("SALE-BATCH-" + i + "-" + UUID.randomUUID())
                                        .publicAccessToken(UUID.randomUUID().toString())
                                        .salesperson(salesperson)
                                        .salespersonName(salesperson.getUsername())
                                        .customerName("Customer " + i)
                                        .customerPhone("987654321" + i)
                                        .subtotal(new BigDecimal("2000.00"))
                                        .taxAmount(new BigDecimal("240.00"))
                                        .discountAmount(BigDecimal.ZERO)
                                        .grandTotal(new BigDecimal("2240.00"))
                                        .paymentStatus("COMPLETED")
                                        .build();

                        SaleItem item1 = SaleItem.builder()
                                        .sale(sale)
                                        .tenantId(TENANT_A)
                                        .variant(variant)
                                        .productName("Shoe Alpha")
                                        .articleNumber("ART-A")
                                        .sizeSystem("UK")
                                        .sizeValue("8")
                                        .color("Black")
                                        .sku("SKU-SALE-ITEM-1-" + UUID.randomUUID())
                                        .unitPrice(new BigDecimal("1000.00"))
                                        .mrp(new BigDecimal("1200.00"))
                                        .quantity(1)
                                        .itemTotal(new BigDecimal("1000.00"))
                                        .build();

                        SaleItem item2 = SaleItem.builder()
                                        .sale(sale)
                                        .tenantId(TENANT_A)
                                        .variant(variant)
                                        .productName("Shoe Beta")
                                        .articleNumber("ART-B")
                                        .sizeSystem("UK")
                                        .sizeValue("9")
                                        .color("White")
                                        .sku("SKU-SALE-ITEM-2-" + UUID.randomUUID())
                                        .unitPrice(new BigDecimal("1000.00"))
                                        .mrp(new BigDecimal("1200.00"))
                                        .quantity(1)
                                        .itemTotal(new BigDecimal("1000.00"))
                                        .build();

                        SalePayment payment1 = SalePayment.builder()
                                        .sale(sale)
                                        .tenantId(TENANT_A)
                                        .paymentMethod("CASH")
                                        .amount(new BigDecimal("1120.00"))
                                        .build();

                        SalePayment payment2 = SalePayment.builder()
                                        .sale(sale)
                                        .tenantId(TENANT_A)
                                        .paymentMethod("UPI")
                                        .amount(new BigDecimal("1120.00"))
                                        .upiReference("UPI-BATCH-" + i)
                                        .build();

                        sale.setItems(new ArrayList<>(List.of(item1, item2)));
                        sale.setPayments(new ArrayList<>(List.of(payment1, payment2)));

                        saleRepository.save(sale);
                }

                Page<SaleDto> page = posService.searchSales("SALE-BATCH", null, null, PageRequest.of(0, 10));

                assertThat(page.getContent()).hasSizeGreaterThanOrEqualTo(2);
                for (SaleDto dto : page.getContent()) {
                        assertThat(dto.getItems()).hasSize(2);
                        assertThat(dto.getPayments()).hasSize(2);
                        assertThat(dto.getGrandTotal()).isEqualByComparingTo(new BigDecimal("2240.00"));
                }

                TenantContext.clear();
        }

        @Test
        @DisplayName("User and role lazy loading: entity graph explicitly fetches roles during authentication")
        @Transactional
        void testUserRoleLazyFetchingAndAuthFlow() {
                Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                                .orElseGet(() -> roleRepository.save(
                                                Role.builder().name("ROLE_SHOP_OWNER").description("Owner").build()));

                String username = "lazy_user_" + UUID.randomUUID();
                User user = userRepository.save(User.builder()
                                .tenantId(TENANT_A)
                                .username(username)
                                .email(username + "@test.com")
                                .passwordHash(passwordEncoder.encode("Password@123"))
                                .isActive(true)
                                .roles(Set.of(ownerRole))
                                .build());

                // 1. Fetch via UserRepository with entity graph
                User loaded = userRepository.findByTenantIdAndUsername(TENANT_A, username).orElse(null);
                assertThat(loaded).isNotNull();
                assertThat(loaded.getRoles()).hasSize(1);
                assertThat(loaded.getRoles().iterator().next().getName()).isEqualTo("ROLE_SHOP_OWNER");

                // 2. JWT token generation from loaded user
                String token = jwtTokenProvider.generateAccessToken(loaded);
                assertThat(token).isNotBlank();
                assertThat(jwtTokenProvider.validateToken(token)).isTrue();
                assertThat(jwtTokenProvider.getRolesFromToken(token)).contains("ROLE_SHOP_OWNER");
        }

        @Test
        @DisplayName("Multi-tenant security: Tenant A cannot access Tenant B products or sales")
        @Transactional
        void testMultiTenantQueryIsolation() {
                // Setup Product in Tenant B
                TenantContext.setTenantId(TENANT_B);
                Brand brandB = brandRepository.save(Brand.builder()
                                .tenantId(TENANT_B)
                                .name("TenantBBrand-" + UUID.randomUUID())
                                .code("TB-" + UUID.randomUUID().toString().substring(0, 5))
                                .build());

                Category catB = categoryRepository.save(Category.builder()
                                .tenantId(TENANT_B)
                                .name("TenantBCat-" + UUID.randomUUID())
                                .code("TC-" + UUID.randomUUID().toString().substring(0, 5))
                                .build());

                Product productB = productRepository.save(Product.builder()
                                .tenantId(TENANT_B)
                                .name("Secret Shoe B")
                                .articleNumber("ART-B-" + UUID.randomUUID())
                                .brand(brandB)
                                .category(catB)
                                .gender("UNISEX")
                                .status("ACTIVE")
                                .build());

                // Switch context to Tenant A
                TenantContext.setTenantId(TENANT_A);

                ProductFilterCriteria criteria = ProductFilterCriteria.builder()
                                .keyword("Secret Shoe B")
                                .build();

                Page<ProductDto> results = productService.searchProducts(criteria, PageRequest.of(0, 10));
                assertThat(results.getContent()).isEmpty();

                // Direct fetch rejection
                assertThat(productRepository.findByIdAndTenantId(productB.getId(), TENANT_A)).isEmpty();

                TenantContext.clear();
        }
}