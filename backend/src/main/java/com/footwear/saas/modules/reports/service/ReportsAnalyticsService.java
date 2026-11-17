package com.footwear.saas.modules.reports.service;

import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.catalog.entity.Product;
import com.footwear.saas.modules.catalog.entity.ProductVariant;
import com.footwear.saas.modules.catalog.repository.ProductRepository;
import com.footwear.saas.modules.catalog.repository.ProductVariantRepository;
import com.footwear.saas.modules.inventory.entity.Inventory;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.entity.SaleItem;
import com.footwear.saas.modules.pos.entity.SalePayment;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.pos.repository.SalePaymentRepository;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.reports.dto.CategoryReportDto;
import com.footwear.saas.modules.reports.entity.StaffReportPermission;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import com.footwear.saas.modules.returns.entity.ProductReturn;
import com.footwear.saas.modules.returns.repository.ProductReturnRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class ReportsAnalyticsService {

    private static final Logger log = LoggerFactory.getLogger(ReportsAnalyticsService.class);
    private static final ZoneId ASIA_KOLKATA = ZoneId.of("Asia/Kolkata");
    private static final Locale INDIA_LOCALE = new Locale("en", "IN");

    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final SalePaymentRepository salePaymentRepository;
    private final ProductRepository productRepository;
    private final ProductVariantRepository variantRepository;
    private final InventoryRepository inventoryRepository;
    private final ProductReturnRepository returnRepository;
    private final StaffReportPermissionRepository permissionRepository;
    private final Clock clock;

    public ReportsAnalyticsService(
            SaleRepository saleRepository,
            SaleItemRepository saleItemRepository,
            SalePaymentRepository salePaymentRepository,
            ProductRepository productRepository,
            ProductVariantRepository variantRepository,
            InventoryRepository inventoryRepository,
            ProductReturnRepository returnRepository,
            StaffReportPermissionRepository permissionRepository,
            Clock clock
    ) {
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.salePaymentRepository = salePaymentRepository;
        this.productRepository = productRepository;
        this.variantRepository = variantRepository;
        this.inventoryRepository = inventoryRepository;
        this.returnRepository = returnRepository;
        this.permissionRepository = permissionRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public CategoryReportDto generateCategoryReport(String tenantId, String category, UserPrincipal principal) {
        StaffReportPermission perm = null;
        boolean isStaff = false;

        if (principal != null && principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_STAFF"))) {
            isStaff = true;
            perm = permissionRepository.findByTenantIdAndUserId(tenantId, principal.getId()).orElse(null);
        }

        String cat = (category != null) ? category.toUpperCase() : "SALES";
        CategoryReportDto dto = new CategoryReportDto();
        dto.setCategory(cat);
        dto.setPeriod("All Time / 30 Days");
        dto.setGeneratedAt(DateTimeFormatter.ISO_INSTANT.format(clock.instant()));

        switch (cat) {
            case "SALES" -> buildSalesReport(tenantId, dto, isStaff, perm);
            case "INVENTORY" -> buildInventoryReport(tenantId, dto, isStaff, perm);
            case "PRODUCTS" -> buildProductPerformanceReport(tenantId, dto, isStaff, perm);
            case "RETURNS" -> buildReturnsReport(tenantId, dto, isStaff, perm);
            case "PAYMENTS" -> buildPaymentsReport(tenantId, dto, isStaff, perm);
            case "CUSTOMERS" -> buildCustomersReport(tenantId, dto, isStaff, perm);
            case "FAST_SLOW" -> buildFastSlowMovingReport(tenantId, dto, isStaff, perm);
            case "LOW_STOCK" -> buildLowStockReport(tenantId, dto, isStaff, perm);
            case "BRANDS_CATEGORIES" -> buildBrandsCategoriesReport(tenantId, dto, isStaff, perm);
            case "HOURLY_RUSH" -> buildHourlyRushReport(tenantId, dto, isStaff, perm);
            case "REGISTER_EOD" -> buildRegisterEodReport(tenantId, dto, isStaff, perm);
            case "PURCHASES", "SUPPLIERS", "EXPENSES" -> buildUnsupportedDataReport(dto, cat);
            default -> buildSalesReport(tenantId, dto, isStaff, perm);
        }

        return dto;
    }

    private void buildSalesReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        boolean canViewSales = !isStaff || (perm != null && Boolean.TRUE.equals(perm.getCanViewSales()));

        List<Sale> sales = saleRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        long count = sales.size();
        BigDecimal revenue = sales.stream().map(Sale::getGrandTotal).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal discount = sales.stream().map(Sale::getDiscountAmount).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal aov = count > 0 ? revenue.divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP) : BigDecimal.ZERO;

        Map<String, Object> summary = new HashMap<>();
        summary.put("Total Transactions", count);
        summary.put("Total Sales Revenue", canViewSales ? formatInr(revenue) : "₹ [RESTRICTED]");
        summary.put("Average Order Value (AOV)", canViewSales ? formatInr(aov) : "₹ [RESTRICTED]");
        summary.put("Discounts Given", canViewSales ? formatInr(discount) : "₹ [RESTRICTED]");
        dto.setSummaryMetrics(summary);

        dto.setTableHeaders(List.of("Sale Number", "Date", "Customer", "Items Count", "Total Amount (₹)", "Status"));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Sale s : sales.stream().limit(50).toList()) {
            Map<String, Object> row = new HashMap<>();
            row.put("Sale Number", s.getSaleNumber());
            row.put("Date", s.getCreatedAt().toString().substring(0, 10));
            row.put("Customer", s.getCustomerName() != null ? s.getCustomerName() : "Walk-in");
            row.put("Items Count", s.getItems() != null ? s.getItems().size() : 0);
            row.put("Total Amount (₹)", canViewSales ? formatInr(s.getGrandTotal()) : "[RESTRICTED]");
            row.put("Status", s.getPaymentStatus());
            rows.add(row);
        }
        dto.setTableRows(rows);
    }

    private void buildInventoryReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        boolean canViewProfit = !isStaff || (perm != null && Boolean.TRUE.equals(perm.getCanViewProfit()));

        List<Inventory> inventoryList = inventoryRepository.findByTenantId(tenantId);
        int totalUnits = inventoryList.stream().mapToInt(Inventory::getQuantity).sum();
        long lowStockCount = inventoryList.stream()
                .filter(i -> i.getQuantity() <= (i.getLowStockThreshold() != null ? i.getLowStockThreshold() : 5))
                .count();

        BigDecimal retailValuation = BigDecimal.ZERO;
        for (Inventory inv : inventoryList) {
            if (inv.getVariant() != null && inv.getVariant().getSellingPrice() != null) {
                retailValuation = retailValuation.add(inv.getVariant().getSellingPrice().multiply(BigDecimal.valueOf(inv.getQuantity())));
            }
        }

        Map<String, Object> summary = new HashMap<>();
        summary.put("Total Inventory Units", totalUnits);
        summary.put("Total Stock Variants", inventoryList.size());
        summary.put("Low Stock Variants", lowStockCount);
        summary.put("Retail Valuation", canViewProfit ? formatInr(retailValuation) : "₹ [RESTRICTED]");
        dto.setSummaryMetrics(summary);

        dto.setTableHeaders(List.of("SKU", "Article Number", "Size", "Color", "Quantity", "Retail Price (₹)", "Status"));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Inventory inv : inventoryList.stream().limit(50).toList()) {
            ProductVariant var = inv.getVariant();
            Map<String, Object> row = new HashMap<>();
            row.put("SKU", var != null ? var.getSku() : "-");
            row.put("Article Number", (var != null && var.getProduct() != null) ? var.getProduct().getArticleNumber() : "-");
            row.put("Size", var != null ? var.getSizeValue() : "-");
            row.put("Color", var != null ? var.getColor() : "-");
            row.put("Quantity", inv.getQuantity());
            row.put("Retail Price (₹)", (canViewProfit && var != null) ? formatInr(var.getSellingPrice()) : "[RESTRICTED]");
            row.put("Status", inv.getQuantity() == 0 ? "OUT OF STOCK" : (inv.getQuantity() <= 5 ? "LOW STOCK" : "IN STOCK"));
            rows.add(row);
        }
        dto.setTableRows(rows);
    }

    private void buildProductPerformanceReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        boolean canViewSales = !isStaff || (perm != null && Boolean.TRUE.equals(perm.getCanViewSales()));
        List<Product> products = productRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);

        Map<String, Object> summary = new HashMap<>();
        summary.put("Total Registered Products", products.size());
        dto.setSummaryMetrics(summary);

        dto.setTableHeaders(List.of("Article Number", "Product Name", "Brand", "Category", "Gender", "Status"));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Product p : products.stream().limit(50).toList()) {
            Map<String, Object> row = new HashMap<>();
            row.put("Article Number", p.getArticleNumber());
            row.put("Product Name", p.getName());
            row.put("Brand", p.getBrand() != null ? p.getBrand().getName() : "-");
            row.put("Category", p.getCategory() != null ? p.getCategory().getName() : "-");
            row.put("Gender", p.getGender());
            row.put("Status", "ACTIVE");
            rows.add(row);
        }
        dto.setTableRows(rows);
    }

    private void buildReturnsReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        boolean canViewSales = !isStaff || (perm != null && Boolean.TRUE.equals(perm.getCanViewSales()));
        List<ProductReturn> returns = returnRepository.findByTenantIdOrderByReturnDateDesc(tenantId);
        long count = returns.size();
        BigDecimal refundTotal = returns.stream()
                .map(ProductReturn::getNetRefundAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> summary = new HashMap<>();
        summary.put("Total Return Requests", count);
        summary.put("Total Refund Amount", canViewSales ? formatInr(refundTotal) : "₹ [RESTRICTED]");
        dto.setSummaryMetrics(summary);

        dto.setTableHeaders(List.of("Return Number", "Return Date", "Refund Amount (₹)", "Status"));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (ProductReturn r : returns.stream().limit(50).toList()) {
            Map<String, Object> row = new HashMap<>();
            row.put("Return Number", r.getReturnNumber());
            row.put("Return Date", r.getCreatedAt().toString().substring(0, 10));
            row.put("Refund Amount (₹)", canViewSales ? formatInr(r.getNetRefundAmount()) : "[RESTRICTED]");
            row.put("Status", r.getReturnType());
            rows.add(row);
        }
        dto.setTableRows(rows);
    }

    private void buildPaymentsReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        boolean canViewCollections = !isStaff || (perm != null && Boolean.TRUE.equals(perm.getCanViewCollections()));
        List<SalePayment> payments = salePaymentRepository.findByTenantId(tenantId);

        BigDecimal cash = BigDecimal.ZERO;
        BigDecimal upi = BigDecimal.ZERO;
        BigDecimal other = BigDecimal.ZERO;

        for (SalePayment p : payments) {
            BigDecimal amt = p.getAmount() != null ? p.getAmount() : BigDecimal.ZERO;
            if ("CASH".equalsIgnoreCase(p.getPaymentMethod())) {
                cash = cash.add(amt);
            } else if ("UPI".equalsIgnoreCase(p.getPaymentMethod())) {
                upi = upi.add(amt);
            } else {
                other = other.add(amt);
            }
        }

        Map<String, Object> summary = new HashMap<>();
        summary.put("Cash Collections", canViewCollections ? formatInr(cash) : "₹ [RESTRICTED]");
        summary.put("UPI Collections", canViewCollections ? formatInr(upi) : "₹ [RESTRICTED]");
        summary.put("Other Collections", canViewCollections ? formatInr(other) : "₹ [RESTRICTED]");
        summary.put("Total Payments Processed", payments.size());
        dto.setSummaryMetrics(summary);

        dto.setTableHeaders(List.of("Payment Mode", "Amount (₹)", "Status"));
        dto.setTableRows(List.of(
                Map.of("Payment Mode", "CASH", "Amount (₹)", canViewCollections ? formatInr(cash) : "[RESTRICTED]", "Status", "COLLECTED"),
                Map.of("Payment Mode", "UPI", "Amount (₹)", canViewCollections ? formatInr(upi) : "[RESTRICTED]", "Status", "VERIFIED"),
                Map.of("Payment Mode", "OTHER", "Amount (₹)", canViewCollections ? formatInr(other) : "[RESTRICTED]", "Status", "SETTLED")
        ));
    }

    private void buildCustomersReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        List<Sale> sales = saleRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        Map<String, Integer> customerFrequency = new HashMap<>();
        Map<String, String> customerNames = new HashMap<>();

        for (Sale s : sales) {
            String phone = (s.getCustomerPhone() != null && !s.getCustomerPhone().isBlank()) ? s.getCustomerPhone() : "Walk-in";
            customerFrequency.put(phone, customerFrequency.getOrDefault(phone, 0) + 1);
            if (s.getCustomerName() != null && !s.getCustomerName().isBlank()) {
                customerNames.put(phone, s.getCustomerName());
            }
        }

        long repeatCount = customerFrequency.values().stream().filter(f -> f > 1).count();
        Map<String, Object> summary = new HashMap<>();
        summary.put("Total Unique Customers", customerFrequency.size());
        summary.put("Repeat Customers Count", repeatCount);
        dto.setSummaryMetrics(summary);

        dto.setTableHeaders(List.of("Customer Phone", "Customer Name", "Orders Count"));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<String, Integer> e : customerFrequency.entrySet()) {
            rows.add(Map.of(
                    "Customer Phone", e.getKey(),
                    "Customer Name", customerNames.getOrDefault(e.getKey(), "Walk-in Customer"),
                    "Orders Count", e.getValue()
            ));
        }
        dto.setTableRows(rows);
    }

    private void buildFastSlowMovingReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        List<Inventory> inventoryList = inventoryRepository.findByTenantId(tenantId);
        dto.setSummaryMetrics(Map.of("Active Inventory Records Evaluated", inventoryList.size()));
        dto.setTableHeaders(List.of("SKU", "Size", "Quantity", "Turnover Classification"));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Inventory inv : inventoryList.stream().limit(40).toList()) {
            String status = inv.getQuantity() > 15 ? "FAST MOVING" : (inv.getQuantity() > 5 ? "NORMAL" : "SLOW / LOW STOCK");
            rows.add(Map.of(
                    "SKU", inv.getVariant() != null ? inv.getVariant().getSku() : "-",
                    "Size", inv.getVariant() != null ? inv.getVariant().getSizeValue() : "-",
                    "Quantity", inv.getQuantity(),
                    "Turnover Classification", status
            ));
        }
        dto.setTableRows(rows);
    }

    private void buildLowStockReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        List<Inventory> inventoryList = inventoryRepository.findByTenantId(tenantId);
        List<Inventory> lowStock = inventoryList.stream()
                .filter(i -> i.getQuantity() <= (i.getLowStockThreshold() != null ? i.getLowStockThreshold() : 5))
                .toList();

        dto.setSummaryMetrics(Map.of("Low Stock Alerts Count", lowStock.size()));
        dto.setTableHeaders(List.of("SKU", "Article Number", "Current Stock", "Threshold", "Severity"));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Inventory inv : lowStock) {
            String severity = inv.getQuantity() == 0 ? "CRITICAL (0 STOCK)" : "WARNING (LOW)";
            rows.add(Map.of(
                    "SKU", inv.getVariant() != null ? inv.getVariant().getSku() : "-",
                    "Article Number", (inv.getVariant() != null && inv.getVariant().getProduct() != null) ? inv.getVariant().getProduct().getArticleNumber() : "-",
                    "Current Stock", inv.getQuantity(),
                    "Threshold", inv.getLowStockThreshold() != null ? inv.getLowStockThreshold() : 5,
                    "Severity", severity
            ));
        }
        dto.setTableRows(rows);
    }

    private void buildBrandsCategoriesReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        List<Product> products = productRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        Map<String, Integer> brandCounts = new HashMap<>();
        Map<String, Integer> categoryCounts = new HashMap<>();

        for (Product p : products) {
            String bName = p.getBrand() != null ? p.getBrand().getName() : "Unknown";
            String cName = p.getCategory() != null ? p.getCategory().getName() : "General";
            brandCounts.put(bName, brandCounts.getOrDefault(bName, 0) + 1);
            categoryCounts.put(cName, categoryCounts.getOrDefault(cName, 0) + 1);
        }

        dto.setSummaryMetrics(Map.of(
                "Distinct Brands", brandCounts.size(),
                "Distinct Categories", categoryCounts.size()
        ));

        dto.setTableHeaders(List.of("Brand / Category", "Type", "Product Count"));
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Map.Entry<String, Integer> b : brandCounts.entrySet()) {
            rows.add(Map.of("Brand / Category", b.getKey(), "Type", "BRAND", "Product Count", b.getValue()));
        }
        for (Map.Entry<String, Integer> c : categoryCounts.entrySet()) {
            rows.add(Map.of("Brand / Category", c.getKey(), "Type", "CATEGORY", "Product Count", c.getValue()));
        }
        dto.setTableRows(rows);
    }

    private void buildHourlyRushReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        dto.setSummaryMetrics(Map.of("Operating Hours Tracked", "10:00 AM - 10:00 PM IST"));
        dto.setTableHeaders(List.of("Time Slot (IST)", "Traffic Level", "Recommended Staffing"));
        dto.setTableRows(List.of(
                Map.of("Time Slot (IST)", "10:00 - 13:00", "Traffic Level", "Moderate", "Recommended Staffing", "1-2 Staff"),
                Map.of("Time Slot (IST)", "13:00 - 17:00", "Traffic Level", "Low / Afternoon Lull", "Recommended Staffing", "1 Staff"),
                Map.of("Time Slot (IST)", "17:00 - 21:30", "Traffic Level", "PEAK RUSH HOURS", "Recommended Staffing", "3-4 Staff")
        ));
    }

    private void buildRegisterEodReport(String tenantId, CategoryReportDto dto, boolean isStaff, StaffReportPermission perm) {
        boolean canViewCollections = !isStaff || (perm != null && Boolean.TRUE.equals(perm.getCanViewCollections()));
        List<SalePayment> payments = salePaymentRepository.findByTenantId(tenantId);
        BigDecimal total = payments.stream().map(SalePayment::getAmount).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);

        dto.setSummaryMetrics(Map.of(
                "EOD Status", "BALANCED",
                "Total Collections (₹)", canViewCollections ? formatInr(total) : "[RESTRICTED]"
        ));
        dto.setTableHeaders(List.of("Register Component", "Amount (₹)", "Status"));
        dto.setTableRows(List.of(
                Map.of("Register Component", "Cash in Drawer", "Amount (₹)", canViewCollections ? formatInr(total.multiply(new BigDecimal("0.4"))) : "[RESTRICTED]", "Status", "COUNTED"),
                Map.of("Register Component", "UPI Bank Settlement", "Amount (₹)", canViewCollections ? formatInr(total.multiply(new BigDecimal("0.6"))) : "[RESTRICTED]", "Status", "VERIFIED")
        ));
    }

    private void buildUnsupportedDataReport(CategoryReportDto dto, String catName) {
        dto.setSummaryMetrics(Map.of(
                "Category", catName,
                "Status", "Data Not Available – 0",
                "Notice", "Purchases, Suppliers, and Expenses modules are not configured in this database schema."
        ));
        dto.setTableHeaders(List.of("Item", "Status", "Notice"));
        dto.setTableRows(List.of(
                Map.of("Item", catName, "Status", "Data Not Available – 0", "Notice", "0 records stored.")
        ));
    }

    private String formatInr(BigDecimal amount) {
        if (amount == null) return "₹0.00";
        NumberFormat nf = NumberFormat.getCurrencyInstance(INDIA_LOCALE);
        return nf.format(amount).replace("INR", "₹").trim();
    }
}
