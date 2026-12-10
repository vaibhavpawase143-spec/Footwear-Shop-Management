package com.footwear.saas.config;

import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
import com.footwear.saas.modules.auth.security.UserPrincipal;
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
import com.footwear.saas.modules.expense.service.ExpenseService;
import com.footwear.saas.modules.license.service.LicenseService;
import com.footwear.saas.modules.locations.dto.LocationDtos.CreateLocationRequest;
import com.footwear.saas.modules.locations.dto.LocationDtos.LocationDto;
import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.pos.dto.CartItemRequest;
import com.footwear.saas.modules.pos.dto.CheckoutRequest;
import com.footwear.saas.modules.pos.dto.PaymentRequest;
import com.footwear.saas.modules.pos.service.PosService;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.CreatePurchaseOrderItemRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.CreatePurchaseOrderRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.PurchaseOrderDto;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.ReceiveGrnItemRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.ReceiveGrnRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.SaveSupplierRequest;
import com.footwear.saas.modules.purchase.dto.PurchaseDtos.SupplierDto;
import com.footwear.saas.modules.purchase.service.GrnService;
import com.footwear.saas.modules.purchase.service.PurchaseOrderService;
import com.footwear.saas.modules.purchase.service.SupplierService;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.multitenancy.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Isolated demo data seeder for local showcases / manual QA.
 * Strictly gated behind @Profile("seed") so it never executes in test or prod profiles.
 */
@Slf4j
@Component
@Profile("seed")
@RequiredArgsConstructor
public class DemoDataSeeder implements CommandLineRunner {

    public static final String DEMO_TENANT = "demo_footwear";

    private final TenantRepository tenantRepository;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final LocationService locationService;
    private final BrandRepository brandRepository;
    private final CategoryRepository categoryRepository;
    private final FootwearSizeSystemRepository sizeSystemRepository;
    private final ProductRepository productRepository;
    private final ProductVariantRepository variantRepository;
    private final SupplierService supplierService;
    private final PurchaseOrderService purchaseOrderService;
    private final GrnService grnService;
    private final ExpenseService expenseService;
    private final PosService posService;
    private final LicenseService licenseService;

    @Override
    @Transactional
    public void run(String... args) {
        if (tenantRepository.existsById(DEMO_TENANT)) {
            log.info("Demo tenant '{}' already exists; skipping DemoDataSeeder.", DEMO_TENANT);
            return;
        }

        log.info("Seeding demo tenant '{}'...", DEMO_TENANT);
        TenantContext.setTenantId(DEMO_TENANT);
        try {
            Tenant savedTenant = tenantRepository.save(Tenant.builder()
                    .id(DEMO_TENANT)
                    .name("Demo Footwear Emporium")
                    .subdomain("demo-footwear")
                    .status("ACTIVE")
                    .currency("INR")
                    .build());
            licenseService.initializeTrial(savedTenant, Instant.now());

            Role ownerRole = roleRepository.findByName("ROLE_SHOP_OWNER")
                    .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_SHOP_OWNER").build()));

            User ownerUser = userRepository.save(User.builder()
                    .tenantId(DEMO_TENANT)
                    .username("demo_owner")
                    .email("owner@demo-footwear.local")
                    .firstName("Demo")
                    .lastName("Owner")
                    .passwordHash(passwordEncoder.encode("Demo@1234"))
                    .isActive(true)
                    .emailVerified(true)
                    .roles(Set.of(ownerRole))
                    .build());
            UserPrincipal ownerPrincipal = UserPrincipal.create(ownerUser);

            LocationDto mainStore = locationService.createLocation(DEMO_TENANT, CreateLocationRequest.builder()
                    .code("MAIN")
                    .name("Flagship Store")
                    .locationType("STORE")
                    .build());
            locationService.createLocation(DEMO_TENANT, CreateLocationRequest.builder()
                    .code("GDN")
                    .name("Central Godown")
                    .locationType("WAREHOUSE")
                    .build());

            Brand nike = brandRepository.save(Brand.builder()
                    .tenantId(DEMO_TENANT).name("Nike").code("NIKE-DEMO").isActive(true).build());
            Brand bata = brandRepository.save(Brand.builder()
                    .tenantId(DEMO_TENANT).name("Bata").code("BATA-DEMO").isActive(true).build());
            Brand campus = brandRepository.save(Brand.builder()
                    .tenantId(DEMO_TENANT).name("Campus").code("CAMPUS-DEMO").isActive(true).build());
            Brand paragon = brandRepository.save(Brand.builder()
                    .tenantId(DEMO_TENANT).name("Paragon").code("PARAGON-DEMO").isActive(true).build());

            Category sports = categoryRepository.save(Category.builder()
                    .tenantId(DEMO_TENANT).name("Sports").code("SPT-DEMO").isActive(true).build());
            Category formal = categoryRepository.save(Category.builder()
                    .tenantId(DEMO_TENANT).name("Formal").code("FRM-DEMO").isActive(true).build());
            Category womenCat = categoryRepository.save(Category.builder()
                    .tenantId(DEMO_TENANT).name("Women").code("WMN-DEMO").isActive(true).build());
            Category kidsCat = categoryRepository.save(Category.builder()
                    .tenantId(DEMO_TENANT).name("Kids").code("KDS-DEMO").isActive(true).build());
            Category sandalsCat = categoryRepository.save(Category.builder()
                    .tenantId(DEMO_TENANT).name("Sandals & Slippers").code("SND-DEMO").isActive(true).build());

            FootwearSizeSystem ukSizes = sizeSystemRepository.findAll().stream().findFirst()
                    .orElseGet(() -> sizeSystemRepository.save(
                            FootwearSizeSystem.builder().code("UK").name("UK / India Sizes").region("IN").build()));

            Product pegasus = productRepository.save(Product.builder()
                    .tenantId(DEMO_TENANT)
                    .name("Air Pegasus Runner")
                    .articleNumber("DEMO-PEG-01")
                    .description("HSN 6404 · Men Sports Running Shoe")
                    .brand(nike)
                    .category(sports)
                    .gender("MEN")
                    .status("ACTIVE")
                    .build());
            Product loafer = productRepository.save(Product.builder()
                    .tenantId(DEMO_TENANT)
                    .name("Classic Comfort Loafer")
                    .articleNumber("DEMO-LOF-02")
                    .description("HSN 6403 · Men Formal Leather Loafer")
                    .brand(bata)
                    .category(formal)
                    .gender("MEN")
                    .status("ACTIVE")
                    .build());
            Product womenWalk = productRepository.save(Product.builder()
                    .tenantId(DEMO_TENANT)
                    .name("Campus Women Walk Pro")
                    .articleNumber("DEMO-WLP-03")
                    .description("HSN 6404 · Women Cushioned Walking Sneaker")
                    .brand(campus)
                    .category(womenCat)
                    .gender("WOMEN")
                    .status("ACTIVE")
                    .build());
            Product kidsSandal = productRepository.save(Product.builder()
                    .tenantId(DEMO_TENANT)
                    .name("Paragon Kids Velcro Sandal")
                    .articleNumber("DEMO-KDS-04")
                    .description("HSN 6402 · Kids Everyday Sandal")
                    .brand(paragon)
                    .category(kidsCat)
                    .gender("KIDS")
                    .status("ACTIVE")
                    .build());
            Product slipper = productRepository.save(Product.builder()
                    .tenantId(DEMO_TENANT)
                    .name("Paragon Ortho Comfort Slipper")
                    .articleNumber("DEMO-SLP-05")
                    .description("HSN 6405 · Unisex Daily Slipper")
                    .brand(paragon)
                    .category(sandalsCat)
                    .gender("UNISEX")
                    .status("ACTIVE")
                    .build());

            ProductVariant pegVar = variantRepository.save(ProductVariant.builder()
                    .tenantId(DEMO_TENANT)
                    .product(pegasus)
                    .sizeSystem(ukSizes)
                    .sizeValue("9")
                    .color("Black")
                    .sku("DEMO-PEG-9-BLK")
                    .barcode("890100000001")
                    .sellingPrice(new BigDecimal("3499.00"))
                    .mrp(new BigDecimal("3999.00"))
                    .status("ACTIVE")
                    .build());

            ProductVariant lofVar = variantRepository.save(ProductVariant.builder()
                    .tenantId(DEMO_TENANT)
                    .product(loafer)
                    .sizeSystem(ukSizes)
                    .sizeValue("8")
                    .color("Tan")
                    .sku("DEMO-LOF-8-TAN")
                    .barcode("890100000002")
                    .sellingPrice(new BigDecimal("1999.00"))
                    .mrp(new BigDecimal("2299.00"))
                    .status("ACTIVE")
                    .build());

            ProductVariant womenVar = variantRepository.save(ProductVariant.builder()
                    .tenantId(DEMO_TENANT)
                    .product(womenWalk)
                    .sizeSystem(ukSizes)
                    .sizeValue("6")
                    .color("Rose Pink")
                    .sku("DEMO-WLP-6-PNK")
                    .barcode("890100000003")
                    .sellingPrice(new BigDecimal("1499.00"))
                    .mrp(new BigDecimal("1799.00"))
                    .status("ACTIVE")
                    .build());

            ProductVariant kidsVar = variantRepository.save(ProductVariant.builder()
                    .tenantId(DEMO_TENANT)
                    .product(kidsSandal)
                    .sizeSystem(ukSizes)
                    .sizeValue("4")
                    .color("Navy Blue")
                    .sku("DEMO-KDS-4-NVY")
                    .barcode("890100000004")
                    .sellingPrice(new BigDecimal("599.00"))
                    .mrp(new BigDecimal("699.00"))
                    .status("ACTIVE")
                    .build());

            ProductVariant slipperVar = variantRepository.save(ProductVariant.builder()
                    .tenantId(DEMO_TENANT)
                    .product(slipper)
                    .sizeSystem(ukSizes)
                    .sizeValue("7")
                    .color("Brown")
                    .sku("DEMO-SLP-7-BRN")
                    .barcode("890100000005")
                    .sellingPrice(new BigDecimal("399.00"))
                    .mrp(new BigDecimal("499.00"))
                    .status("ACTIVE")
                    .build());

            SupplierDto supplier = supplierService.createSupplier(DEMO_TENANT, SaveSupplierRequest.builder()
                    .code("SUP-DEMO-01")
                    .name("Metro Footwear Distributors")
                    .contactPerson("Rajesh Sharma")
                    .phone("9876543210")
                    .build());

            PurchaseOrderDto po = purchaseOrderService.createOrder(DEMO_TENANT, ownerUser.getUsername(),
                    CreatePurchaseOrderRequest.builder()
                            .supplierId(supplier.getId())
                            .locationId(mainStore.getId())
                            .status("ORDERED")
                            .orderDate(LocalDate.now())
                            .notes("Demo initial stock PO")
                            .items(List.of(
                                    CreatePurchaseOrderItemRequest.builder()
                                            .variantId(pegVar.getId())
                                            .orderedQty(12)
                                            .unitCost(new BigDecimal("2100.00"))
                                            .gstRate(new BigDecimal("12.00"))
                                            .build(),
                                    CreatePurchaseOrderItemRequest.builder()
                                            .variantId(lofVar.getId())
                                            .orderedQty(10)
                                            .unitCost(new BigDecimal("1150.00"))
                                            .gstRate(new BigDecimal("12.00"))
                                            .build(),
                                    CreatePurchaseOrderItemRequest.builder()
                                            .variantId(womenVar.getId())
                                            .orderedQty(15)
                                            .unitCost(new BigDecimal("820.00"))
                                            .gstRate(new BigDecimal("12.00"))
                                            .build(),
                                    CreatePurchaseOrderItemRequest.builder()
                                            .variantId(kidsVar.getId())
                                            .orderedQty(20)
                                            .unitCost(new BigDecimal("310.00"))
                                            .gstRate(new BigDecimal("5.00"))
                                            .build(),
                                    CreatePurchaseOrderItemRequest.builder()
                                            .variantId(slipperVar.getId())
                                            .orderedQty(25)
                                            .unitCost(new BigDecimal("190.00"))
                                            .gstRate(new BigDecimal("5.00"))
                                            .build()))
                            .build());

            grnService.receiveGrn(DEMO_TENANT, ownerUser.getUsername(),
                    ReceiveGrnRequest.builder()
                            .purchaseOrderId(po.getId())
                            .supplierId(supplier.getId())
                            .locationId(mainStore.getId())
                            .supplierInvoiceNumber("DEMO-INV-001")
                            .notes("Demo GRN receipt")
                            .items(List.of(
                                    ReceiveGrnItemRequest.builder()
                                            .poItemId(po.getItems().get(0).getId())
                                            .variantId(pegVar.getId())
                                            .receivedQty(12)
                                            .unitCost(new BigDecimal("2100.00"))
                                            .build(),
                                    ReceiveGrnItemRequest.builder()
                                            .poItemId(po.getItems().get(1).getId())
                                            .variantId(lofVar.getId())
                                            .receivedQty(10)
                                            .unitCost(new BigDecimal("1150.00"))
                                            .build(),
                                    ReceiveGrnItemRequest.builder()
                                            .poItemId(po.getItems().get(2).getId())
                                            .variantId(womenVar.getId())
                                            .receivedQty(15)
                                            .unitCost(new BigDecimal("820.00"))
                                            .build(),
                                    ReceiveGrnItemRequest.builder()
                                            .poItemId(po.getItems().get(3).getId())
                                            .variantId(kidsVar.getId())
                                            .receivedQty(20)
                                            .unitCost(new BigDecimal("310.00"))
                                            .build(),
                                    ReceiveGrnItemRequest.builder()
                                            .poItemId(po.getItems().get(4).getId())
                                            .variantId(slipperVar.getId())
                                            .receivedQty(25)
                                            .unitCost(new BigDecimal("190.00"))
                                            .build()))
                            .build());

            expenseService.createExpense(DEMO_TENANT, ownerPrincipal, CreateExpenseRequest.builder()
                    .locationId(mainStore.getId())
                    .category("RENT")
                    .amount(new BigDecimal("15000.00"))
                    .description("Monthly shop rent (Demo)")
                    .build());
            expenseService.createExpense(DEMO_TENANT, ownerPrincipal, CreateExpenseRequest.builder()
                    .locationId(mainStore.getId())
                    .category("UTILITIES")
                    .amount(new BigDecimal("2850.00"))
                    .description("Showroom electricity bill (Demo)")
                    .build());

            // 1. Cash Sale
            CheckoutRequest cashSale = new CheckoutRequest();
            cashSale.setLocationId(mainStore.getId());
            CartItemRequest saleItem = new CartItemRequest();
            saleItem.setVariantId(pegVar.getId());
            saleItem.setQuantity(1);
            cashSale.setItems(List.of(saleItem));
            PaymentRequest cashPay = new PaymentRequest();
            cashPay.setPaymentMethod("CASH");
            cashPay.setAmount(new BigDecimal("4000.00"));
            cashSale.setPayments(List.of(cashPay));
            posService.checkout(cashSale, ownerUser.getId(), ownerUser.getUsername(), null);

            // 2. UPI Sale
            CheckoutRequest upiSale = new CheckoutRequest();
            upiSale.setLocationId(mainStore.getId());
            upiSale.setCustomerName("Sneha Kulkarni");
            upiSale.setCustomerPhone("9822011223");
            CartItemRequest upiItem = new CartItemRequest();
            upiItem.setVariantId(womenVar.getId());
            upiItem.setQuantity(1);
            upiSale.setItems(List.of(upiItem));
            PaymentRequest upiPay = new PaymentRequest();
            upiPay.setPaymentMethod("UPI");
            upiPay.setAmount(new BigDecimal("1573.95"));
            upiPay.setUpiReference("UTR4321098765");
            upiSale.setPayments(List.of(upiPay));
            posService.checkout(upiSale, ownerUser.getId(), ownerUser.getUsername(), null);

            // 3. Credit / Udhaar Sale (Customer Khata balance example)
            CheckoutRequest creditSale = new CheckoutRequest();
            creditSale.setLocationId(mainStore.getId());
            creditSale.setCustomerName("Ramesh Patil");
            creditSale.setCustomerPhone("9876543210");
            creditSale.setAllowCredit(true);
            creditSale.setNotes("Party GSTIN: 27AABCU9603R1ZM | Udhaar balance");
            CartItemRequest creditItem = new CartItemRequest();
            creditItem.setVariantId(lofVar.getId());
            creditItem.setQuantity(1);
            creditSale.setItems(List.of(creditItem));
            PaymentRequest advancePay = new PaymentRequest();
            advancePay.setPaymentMethod("CASH");
            advancePay.setAmount(new BigDecimal("500.00"));
            creditSale.setPayments(List.of(advancePay));
            posService.checkout(creditSale, ownerUser.getId(), ownerUser.getUsername(), null);
            log.info("Demo tenant '{}' seeded successfully.", DEMO_TENANT);
        } finally {
            TenantContext.clear();
        }
    }
}
