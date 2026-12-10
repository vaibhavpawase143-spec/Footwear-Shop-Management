package com.footwear.saas;

import com.footwear.saas.modules.auth.entity.Role;
import com.footwear.saas.modules.auth.entity.User;
import com.footwear.saas.modules.auth.repository.RoleRepository;
import com.footwear.saas.modules.auth.repository.UserRepository;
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
import com.footwear.saas.modules.customer.dto.*;
import com.footwear.saas.modules.customer.entity.Customer;
import com.footwear.saas.modules.customer.entity.CustomerLedgerEntry;
import com.footwear.saas.modules.customer.repository.CustomerLedgerEntryRepository;
import com.footwear.saas.modules.customer.repository.CustomerPaymentRepository;
import com.footwear.saas.modules.customer.repository.CustomerRepository;
import com.footwear.saas.modules.customer.service.CustomerLedgerService;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.inventory.repository.StockMovementRepository;
import com.footwear.saas.modules.pos.dto.CartItemRequest;
import com.footwear.saas.modules.pos.dto.CheckoutRequest;
import com.footwear.saas.modules.pos.dto.PaymentRequest;
import com.footwear.saas.modules.pos.dto.SaleDto;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.pos.repository.SalePaymentRepository;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.pos.service.PosService;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import com.footwear.saas.multitenancy.TenantContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
public class Phase3UdhariCreditSalesIntegrationTest {

    private String TENANT_A;
    private String TENANT_B;
    private static final String CASHIER_USERNAME = "cashier_ramesh";

    @Autowired
    private PosService posService;

    @Autowired
    private CustomerLedgerService customerLedgerService;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private CustomerLedgerEntryRepository ledgerEntryRepository;

    @Autowired
    private CustomerPaymentRepository customerPaymentRepository;

    @Autowired
    private SaleRepository saleRepository;

    @Autowired
    private SaleItemRepository saleItemRepository;

    @Autowired
    private SalePaymentRepository salePaymentRepository;

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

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
    private StockMovementRepository stockMovementRepository;

    private User testCashier;
    private ProductVariant testVariant;
    private FootwearSizeSystem sizeSystem;

    @BeforeEach
    void setUp() {
        TENANT_A = "shop-udhari-a-" + UUID.randomUUID().toString().substring(0, 8);
        TENANT_B = "shop-udhari-b-" + UUID.randomUUID().toString().substring(0, 8);

        tenantRepository.save(Tenant.builder()
                .id(TENANT_A)
                .name("Shree Ganesha Footwear")
                .subdomain("shree-" + UUID.randomUUID().toString().substring(0, 8))
                .status("ACTIVE")
                .build());

        tenantRepository.save(Tenant.builder()
                .id(TENANT_B)
                .name("Competitor Footwear")
                .subdomain("comp-" + UUID.randomUUID().toString().substring(0, 8))
                .status("ACTIVE")
                .build());

        Role staffRole = roleRepository.findByName("ROLE_STAFF")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_STAFF").build()));

        testCashier = userRepository.save(User.builder()
                .tenantId(TENANT_A)
                .username(CASHIER_USERNAME)
                .email("ramesh@shreeganesha.com")
                .passwordHash(passwordEncoder.encode("Password@123"))
                .roles(Set.of(staffRole))
                .isActive(true)
                .build());

        sizeSystem = sizeSystemRepository.findByCodeIgnoreCase("EU").orElse(null);

        // Catalog & Inventory for Tenant A
        Brand brand = brandRepository.save(Brand.builder()
                .tenantId(TENANT_A)
                .name("Paragon Footwear")
                .code("PARAGON-" + UUID.randomUUID().toString().substring(0, 6))
                .build());

        Category category = categoryRepository.save(Category.builder()
                .tenantId(TENANT_A)
                .name("Formal Shoes")
                .code("FORMAL-" + UUID.randomUUID().toString().substring(0, 6))
                .build());

        Product product = productRepository.save(Product.builder()
                .tenantId(TENANT_A)
                .name("Paragon Maxima Formal")
                .articleNumber("PG-MAX-01")
                .brand(brand)
                .category(category)
                .build());

        testVariant = variantRepository.save(ProductVariant.builder()
                .tenantId(TENANT_A)
                .product(product)
                .sku("PG-MAX-BLK-42")
                .barcode("8904445556667")
                .sizeSystem(sizeSystem)
                .sizeValue("42")
                .color("Black")
                .mrp(BigDecimal.valueOf(1999))
                .sellingPrice(BigDecimal.valueOf(1500))
                .build());

        inventoryRepository.save(Inventory.builder()
                .tenantId(TENANT_A)
                .variant(testVariant)
                .quantity(100)
                .lowStockThreshold(5)
                .build());

        TenantContext.setTenantId(TENANT_A);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        cleanData(TENANT_A);
        cleanData(TENANT_B);
        try { if (TENANT_A != null) tenantRepository.deleteById(TENANT_A); } catch (Exception ignored) {}
        try { if (TENANT_B != null) tenantRepository.deleteById(TENANT_B); } catch (Exception ignored) {}
    }

    private void cleanData(String tId) {
        try {
            ledgerEntryRepository.deleteAll(ledgerEntryRepository.findByTenantIdOrderByCreatedAtDesc(tId));
            customerPaymentRepository.deleteAll(customerPaymentRepository.findByTenantIdOrderByCreatedAtDesc(tId));
            salePaymentRepository.deleteAll(salePaymentRepository.findByTenantId(tId));
            saleItemRepository.deleteAll(saleItemRepository.findByTenantId(tId));
            saleRepository.deleteAll(saleRepository.findByTenantIdOrderByCreatedAtDesc(tId));
            customerRepository.deleteAll(customerRepository.findByTenantIdAndIsActiveTrueOrderByNameAsc(tId));
            stockMovementRepository.deleteAll(stockMovementRepository.findByTenantIdOrderByCreatedAtDesc(tId));
            inventoryRepository.deleteAll(inventoryRepository.findByTenantId(tId));
            variantRepository.deleteAll(variantRepository.findByTenantIdOrderByCreatedAtDesc(tId));
            productRepository.deleteAll(productRepository.findByTenantIdOrderByCreatedAtDesc(tId));
            categoryRepository.deleteAll(categoryRepository.findByTenantIdAndParentIsNullOrderByNameAsc(tId));
            brandRepository.deleteAll(brandRepository.findByTenantIdOrderByNameAsc(tId));
            userRepository.deleteAll(userRepository.findAll().stream().filter(u -> tId.equals(u.getTenantId())).toList());
        } catch (Exception ignored) {}
    }

    @Test
    @DisplayName("Verify Full Credit Sale (100% Udhari) Updates Customer Balance & Ledger")
    void testFullCreditSaleCreatesCustomerAndDebitLedger() {
        // Customer takes 2 pairs on 100% credit: 2 * 1500 = 3000 INR
        CheckoutRequest request = CheckoutRequest.builder()
                .items(List.of(CartItemRequest.builder()
                        .variantId(testVariant.getId())
                        .quantity(2)
                        .build()))
                .customerName("Suresh Patil")
                .customerPhone("9822012345")
                .allowCredit(true)
                .dueDate(LocalDate.now().plusDays(15))
                .notes("Regular customer, will pay after salary")
                .build();

        SaleDto saleDto = posService.checkout(request, testCashier.getId(), CASHIER_USERNAME, new MockHttpServletRequest());

        // Assert Sale Status & Financials
        assertThat(saleDto).isNotNull();
        assertThat(saleDto.getGrandTotal()).isEqualByComparingTo(BigDecimal.valueOf(3000));
        assertThat(saleDto.getPaidAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(saleDto.getDueAmount()).isEqualByComparingTo(BigDecimal.valueOf(3000));
        assertThat(saleDto.getPaymentStatus()).isEqualTo("UNPAID");
        assertThat(saleDto.getCustomerId()).isNotNull();

        // Assert Customer Entity Balance
        Customer customer = customerRepository.findByTenantIdAndPhone(TENANT_A, "9822012345").orElseThrow();
        assertThat(customer.getName()).isEqualTo("Suresh Patil");
        assertThat(customer.getCurrentBalance()).isEqualByComparingTo(BigDecimal.valueOf(3000));

        // Assert Customer Ledger Entry (DEBIT)
        List<CustomerLedgerEntry> entries = ledgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtDesc(TENANT_A, customer.getId());
        assertThat(entries).hasSize(1);
        CustomerLedgerEntry debitEntry = entries.get(0);
        assertThat(debitEntry.getEntryType()).isEqualTo("DEBIT");
        assertThat(debitEntry.getAmount()).isEqualByComparingTo(BigDecimal.valueOf(3000));
        assertThat(debitEntry.getBalanceBefore()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(debitEntry.getBalanceAfter()).isEqualByComparingTo(BigDecimal.valueOf(3000));
        assertThat(debitEntry.getReferenceNumber()).isEqualTo(saleDto.getSaleNumber());
    }

    @Test
    @DisplayName("Verify Partial Payment Sale Correctly Divides Paid vs Due Amounts in Ledger")
    void testPartialPaymentSaleWithUpfrontCash() {
        // 2 pairs = 3000 INR. Customer pays 1000 Cash upfront, 2000 on credit
        CheckoutRequest request = CheckoutRequest.builder()
                .items(List.of(CartItemRequest.builder()
                        .variantId(testVariant.getId())
                        .quantity(2)
                        .build()))
                .payments(List.of(PaymentRequest.builder()
                        .paymentMethod("CASH")
                        .amount(BigDecimal.valueOf(1000))
                        .build()))
                .customerName("Anil Deshmukh")
                .customerPhone("9833012345")
                .allowCredit(true)
                .dueDate(LocalDate.now().plusDays(7))
                .build();

        SaleDto saleDto = posService.checkout(request, testCashier.getId(), CASHIER_USERNAME, new MockHttpServletRequest());

        // Assert Sale Financials
        assertThat(saleDto.getGrandTotal()).isEqualByComparingTo(BigDecimal.valueOf(3000));
        assertThat(saleDto.getPaidAmount()).isEqualByComparingTo(BigDecimal.valueOf(1000));
        assertThat(saleDto.getDueAmount()).isEqualByComparingTo(BigDecimal.valueOf(2000));
        assertThat(saleDto.getPaymentStatus()).isEqualTo("PARTIALLY_PAID");

        // Assert Customer Balance
        Customer customer = customerRepository.findByTenantIdAndPhone(TENANT_A, "9833012345").orElseThrow();
        assertThat(customer.getCurrentBalance()).isEqualByComparingTo(BigDecimal.valueOf(2000));

        // Assert Ledger Entry for the 2000 Due
        List<CustomerLedgerEntry> entries = ledgerEntryRepository.findByTenantIdAndCustomerIdOrderByCreatedAtDesc(TENANT_A, customer.getId());
        assertThat(entries).hasSize(1);
        assertThat(entries.get(0).getAmount()).isEqualByComparingTo(BigDecimal.valueOf(2000));
        assertThat(entries.get(0).getBalanceAfter()).isEqualByComparingTo(BigDecimal.valueOf(2000));
    }

    @Test
    @DisplayName("Verify Complete Lifecycle: Credit Sale -> Partial Settlement -> Zero Balance")
    void testCustomerCreditSaleAndPaymentCollectionLifecycle() {
        // 1. Initial Credit Purchase of 3000 INR
        CheckoutRequest saleReq = CheckoutRequest.builder()
                .items(List.of(CartItemRequest.builder()
                        .variantId(testVariant.getId())
                        .quantity(2)
                        .build()))
                .customerName("Vijay Kadam")
                .customerPhone("9844012345")
                .allowCredit(true)
                .build();
        posService.checkout(saleReq, testCashier.getId(), CASHIER_USERNAME, new MockHttpServletRequest());

        Customer customer = customerRepository.findByTenantIdAndPhone(TENANT_A, "9844012345").orElseThrow();
        assertThat(customer.getCurrentBalance()).isEqualByComparingTo(BigDecimal.valueOf(3000));

        // 2. Customer comes after 3 days and pays 2000 INR via UPI
        CollectPaymentRequest pay1 = CollectPaymentRequest.builder()
                .customerId(customer.getId())
                .amount(BigDecimal.valueOf(2000))
                .paymentMethod("UPI")
                .transactionReference("UPI-AXIS-99881122")
                .notes("Part payment via GPay")
                .build();

        CustomerPaymentReceiptDto receipt1 = customerLedgerService.collectPayment(TENANT_A, CASHIER_USERNAME, pay1);
        assertThat(receipt1.getReceiptNumber()).startsWith("RCT-");
        assertThat(receipt1.getPreviousBalance()).isEqualByComparingTo(BigDecimal.valueOf(3000));
        assertThat(receipt1.getRemainingBalance()).isEqualByComparingTo(BigDecimal.valueOf(1000));

        // Verify Customer balance updated to 1000
        Customer updatedCustomer = customerRepository.findById(customer.getId()).orElseThrow();
        assertThat(updatedCustomer.getCurrentBalance()).isEqualByComparingTo(BigDecimal.valueOf(1000));

        // 3. Customer pays remaining 1000 INR in Cash
        CollectPaymentRequest pay2 = CollectPaymentRequest.builder()
                .customerId(customer.getId())
                .amount(BigDecimal.valueOf(1000))
                .paymentMethod("CASH")
                .notes("Final settlement")
                .build();

        CustomerPaymentReceiptDto receipt2 = customerLedgerService.collectPayment(TENANT_A, CASHIER_USERNAME, pay2);
        assertThat(receipt2.getRemainingBalance()).isEqualByComparingTo(BigDecimal.ZERO);

        // Verify balance is completely cleared (0 INR)
        Customer finalCustomer = customerRepository.findById(customer.getId()).orElseThrow();
        assertThat(finalCustomer.getCurrentBalance()).isEqualByComparingTo(BigDecimal.ZERO);

        // 4. Verify Full Customer Passbook / Ledger History
        Page<CustomerLedgerEntryDto> ledger = customerLedgerService.getCustomerLedger(TENANT_A, customer.getId(), PageRequest.of(0, 10));
        assertThat(ledger.getContent()).hasSize(3);

        // Chronological order from newest to oldest:
        // Index 0: CREDIT 1000, balanceAfter = 0
        // Index 1: CREDIT 2000, balanceAfter = 1000
        // Index 2: DEBIT 3000, balanceAfter = 3000
        assertThat(ledger.getContent().get(0).getEntryType()).isEqualTo("CREDIT");
        assertThat(ledger.getContent().get(0).getAmount()).isEqualByComparingTo(BigDecimal.valueOf(1000));
        assertThat(ledger.getContent().get(0).getBalanceAfter()).isEqualByComparingTo(BigDecimal.ZERO);

        assertThat(ledger.getContent().get(1).getEntryType()).isEqualTo("CREDIT");
        assertThat(ledger.getContent().get(1).getAmount()).isEqualByComparingTo(BigDecimal.valueOf(2000));
        assertThat(ledger.getContent().get(1).getBalanceAfter()).isEqualByComparingTo(BigDecimal.valueOf(1000));

        assertThat(ledger.getContent().get(2).getEntryType()).isEqualTo("DEBIT");
        assertThat(ledger.getContent().get(2).getAmount()).isEqualByComparingTo(BigDecimal.valueOf(3000));
        assertThat(ledger.getContent().get(2).getBalanceAfter()).isEqualByComparingTo(BigDecimal.valueOf(3000));
    }

    @Test
    @DisplayName("Verify Outstanding Balance Summary Dashboard Aggregation")
    void testOutstandingBalanceSummaryAggregation() {
        // Customer 1: 3000 due
        posService.checkout(CheckoutRequest.builder()
                .items(List.of(CartItemRequest.builder().variantId(testVariant.getId()).quantity(2).build()))
                .customerName("Debtor One")
                .customerPhone("9811111111")
                .allowCredit(true)
                .build(), testCashier.getId(), CASHIER_USERNAME, new MockHttpServletRequest());

        // Customer 2: 1500 due
        posService.checkout(CheckoutRequest.builder()
                .items(List.of(CartItemRequest.builder().variantId(testVariant.getId()).quantity(1).build()))
                .customerName("Debtor Two")
                .customerPhone("9822222222")
                .allowCredit(true)
                .build(), testCashier.getId(), CASHIER_USERNAME, new MockHttpServletRequest());

        // Customer 3: 0 due (Paid in Cash fully)
        posService.checkout(CheckoutRequest.builder()
                .items(List.of(CartItemRequest.builder().variantId(testVariant.getId()).quantity(1).build()))
                .payments(List.of(PaymentRequest.builder().paymentMethod("CASH").amount(BigDecimal.valueOf(1500)).build()))
                .customerName("Clean Payer")
                .customerPhone("9833333333")
                .build(), testCashier.getId(), CASHIER_USERNAME, new MockHttpServletRequest());

        // Call summary
        CustomerOutstandingSummaryDto summary = customerLedgerService.getOutstandingSummary(TENANT_A);
        assertThat(summary).isNotNull();
        assertThat(summary.getCustomersWithOutstanding()).isEqualTo(2);
        assertThat(summary.getTotalOutstandingBalance()).isEqualByComparingTo(BigDecimal.valueOf(4500));
        assertThat(summary.getTopDebtors()).hasSize(2);
        assertThat(summary.getTopDebtors().get(0).getName()).isEqualTo("Debtor One");
        assertThat(summary.getTopDebtors().get(0).getCurrentBalance()).isEqualByComparingTo(BigDecimal.valueOf(3000));
    }

    @Test
    @DisplayName("Verify Cross-Tenant Isolation: Tenant B Cannot View or Collect for Tenant A Customer")
    void testCrossTenantIsolationOnCustomerLedger() {
        // Create Customer in Tenant A
        Customer customerA = customerRepository.save(Customer.builder()
                .tenantId(TENANT_A)
                .name("Tenant A Customer")
                .phone("9999900001")
                .currentBalance(BigDecimal.valueOf(1000))
                .build());

        // Attempting to collect payment under Tenant B context must fail with ResourceNotFoundException
        CollectPaymentRequest crossTenantCollect = CollectPaymentRequest.builder()
                .customerId(customerA.getId())
                .amount(BigDecimal.valueOf(500))
                .paymentMethod("CASH")
                .build();

        assertThatThrownBy(() -> customerLedgerService.collectPayment(TENANT_B, "hacker_user", crossTenantCollect))
                .isInstanceOf(com.footwear.saas.common.exception.ResourceNotFoundException.class)
                .hasMessageContaining("Customer not found with id");

        // Attempting to view ledger under Tenant B context must fail
        assertThatThrownBy(() -> customerLedgerService.getCustomerLedger(TENANT_B, customerA.getId(), PageRequest.of(0, 10)))
                .isInstanceOf(com.footwear.saas.common.exception.ResourceNotFoundException.class)
                .hasMessageContaining("Customer not found");
    }
}

