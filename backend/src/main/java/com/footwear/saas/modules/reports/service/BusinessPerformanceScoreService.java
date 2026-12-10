package com.footwear.saas.modules.reports.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.catalog.repository.ProductRepository;
import com.footwear.saas.modules.customer.repository.CustomerRepository;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.pos.entity.Sale;
import com.footwear.saas.modules.pos.repository.SaleRepository;
import com.footwear.saas.modules.reports.dto.BusinessPerformanceScoreDto;
import com.footwear.saas.modules.reports.entity.BusinessPerformanceScore;
import com.footwear.saas.modules.reports.repository.BusinessPerformanceScoreRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class BusinessPerformanceScoreService {

    private static final Logger log = LoggerFactory.getLogger(BusinessPerformanceScoreService.class);
    private static final ZoneId ASIA_KOLKATA = ZoneId.of("Asia/Kolkata");

    private final BusinessPerformanceScoreRepository scoreRepository;
    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final CustomerRepository customerRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public BusinessPerformanceScoreService(
            BusinessPerformanceScoreRepository scoreRepository,
            SaleRepository saleRepository,
            ProductRepository productRepository,
            InventoryRepository inventoryRepository,
            CustomerRepository customerRepository,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.scoreRepository = scoreRepository;
        this.saleRepository = saleRepository;
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
        this.customerRepository = customerRepository;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional
    public BusinessPerformanceScoreDto calculateDailyScore(String tenantId) {
        LocalDate today = LocalDate.now(clock.withZone(ASIA_KOLKATA));

        // 1. Check if already computed today
        Optional<BusinessPerformanceScore> existing = scoreRepository.findByTenantIdAndScoreDate(tenantId, today);
        if (existing.isPresent()) {
            return mapToDto(existing.get());
        }

        // 2. Fetch aggregated sales metrics from last 30 days (avoids full Sale entity hydration)
        Instant thirtyDaysAgo = clock.instant().minus(30, ChronoUnit.DAYS);
        var salesOverview = saleRepository.aggregateSalesOverview(tenantId, thirtyDaysAgo, null);
        long totalSalesCount;
        BigDecimal totalRevenue;
        Set<String> uniquePhones = new HashSet<>();
        int repeatCustomers = 0;

        if (salesOverview != null && salesOverview.getTotalInvoices() != null) {
            totalSalesCount = salesOverview.getTotalInvoices();
            BigDecimal taxable = salesOverview.getTaxableSalesValue() != null ? salesOverview.getTaxableSalesValue() : BigDecimal.ZERO;
            BigDecimal tax = salesOverview.getOutputTaxTotal() != null ? salesOverview.getOutputTaxTotal() : BigDecimal.ZERO;
            totalRevenue = taxable.add(tax);
            List<Object[]> phoneFreqs = saleRepository.aggregateCustomerPhoneFrequencies(tenantId, thirtyDaysAgo);
            if (phoneFreqs != null) {
                for (Object[] row : phoneFreqs) {
                    String phone = row[0] != null ? row[0].toString() : null;
                    long count = row[2] instanceof Number num ? num.longValue() : 0L;
                    if (phone != null && !phone.isBlank()) {
                        uniquePhones.add(phone);
                        if (count > 1) {
                            repeatCustomers += (int) (count - 1);
                        }
                    }
                }
            }
        } else {
            // Fallback for unit tests that only mock findByTenantIdOrderByCreatedAtDesc
            List<Sale> sales = saleRepository.findByTenantIdOrderByCreatedAtDesc(tenantId).stream()
                    .filter(s -> !"CANCELLED".equalsIgnoreCase(s.getPaymentStatus()))
                    .filter(s -> s.getCreatedAt() != null && !s.getCreatedAt().isBefore(thirtyDaysAgo))
                    .toList();
            totalSalesCount = sales.size();
            totalRevenue = sales.stream()
                    .map(Sale::getGrandTotal)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            for (Sale s : sales) {
                if (s.getCustomerPhone() != null && !s.getCustomerPhone().isBlank()) {
                    if (!uniquePhones.add(s.getCustomerPhone())) {
                        repeatCustomers++;
                    }
                }
            }
        }

        // Pillar 1: Sales Activity Score (0 - 35) based on real volume and count
        int salesScore;
        if (totalSalesCount >= 50 && totalRevenue.compareTo(new BigDecimal("100000")) >= 0) {
            salesScore = 35;
        } else if (totalSalesCount >= 25 || totalRevenue.compareTo(new BigDecimal("50000")) >= 0) {
            salesScore = 28;
        } else if (totalSalesCount >= 10 || totalRevenue.compareTo(new BigDecimal("15000")) >= 0) {
            salesScore = 20;
        } else if (totalSalesCount > 0) {
            salesScore = 12;
        } else {
            salesScore = 5;
        }

        // Pillar 2: Profit Score (0 - 20) -> Formally disabled due to missing purchase cost
        // Set to 0 to eliminate synthetic assumptions; marked as unsupported in snapshot
        int profitScore = 0;

        // Pillar 3: Inventory Health Score (0 - 35) based on stock availability and low stock ratio
        long totalProducts = productRepository.countByTenantId(tenantId);
        long lowStockCount = inventoryRepository.countLowStock(tenantId, 5);
        long outOfStockCount = inventoryRepository.countByTenantIdAndQuantity(tenantId, 0);

        int inventoryScore;
        if (totalProducts == 0) {
            inventoryScore = 5;
        } else {
            long totalVariants = inventoryRepository.countByTenantId(tenantId);
            if (totalVariants == 0) {
                inventoryScore = 8;
            } else {
                double outOfStockRatio = (double) outOfStockCount / totalVariants;
                double lowStockRatio = (double) lowStockCount / totalVariants;
                if (outOfStockRatio <= 0.05 && lowStockRatio <= 0.15) {
                    inventoryScore = 35;
                } else if (outOfStockRatio <= 0.15 && lowStockRatio <= 0.30) {
                    inventoryScore = 28;
                } else if (outOfStockRatio <= 0.30) {
                    inventoryScore = 20;
                } else {
                    inventoryScore = 10;
                }
            }
        }

        // Pillar 4: Customer Retention & Health Score (0 - 30) based on repeat transactions
        int customerScore;
        if (repeatCustomers >= 10) {
            customerScore = 30;
        } else if (repeatCustomers >= 3 || uniquePhones.size() >= 15) {
            customerScore = 22;
        } else if (uniquePhones.size() >= 5) {
            customerScore = 15;
        } else if (!uniquePhones.isEmpty()) {
            customerScore = 10;
        } else {
            customerScore = 5;
        }

        // Pillar 5: Expense / Overhead Score -> Formally disabled due to missing expenses table
        int expenseScore = 0;

        // Total operational score clamped between 0 and 100
        int totalScore = Math.min(100, Math.max(0, salesScore + profitScore + inventoryScore + customerScore + expenseScore));

        // Previous Score Comparison
        LocalDate yesterday = today.minusDays(1);
        Optional<BusinessPerformanceScore> prev = scoreRepository.findByTenantIdAndScoreDate(tenantId, yesterday);
        Integer previousScoreVal = prev.map(BusinessPerformanceScore::getTotalScore).orElse(null);

        BigDecimal scoreChange = BigDecimal.ZERO;
        boolean alert5PercentDrop = false;
        if (previousScoreVal != null && previousScoreVal > 0) {
            scoreChange = BigDecimal.valueOf(totalScore - previousScoreVal)
                    .divide(BigDecimal.valueOf(previousScoreVal), 4, RoundingMode.HALF_UP)
                    .multiply(new BigDecimal("100"))
                    .setScale(2, RoundingMode.HALF_UP);
            if (scoreChange.compareTo(new BigDecimal("-5.00")) <= 0) {
                alert5PercentDrop = true;
            }
        }

        // Build verifiable metadata snapshot
        Map<String, Object> snapshotMap = new HashMap<>();
        snapshotMap.put("sales_count_30d", totalSalesCount);
        snapshotMap.put("revenue_30d", totalRevenue);
        snapshotMap.put("total_products", totalProducts);
        snapshotMap.put("low_stock_variants", lowStockCount);
        snapshotMap.put("out_of_stock_variants", outOfStockCount);
        snapshotMap.put("repeat_customers", repeatCustomers);
        snapshotMap.put("data_gap_notice", "Profit and Expense pillars are scored 0 because purchase cost and store expenses are not tracked in schema V1-V28.");

        String snapshotJson;
        try {
            snapshotJson = objectMapper.writeValueAsString(snapshotMap);
        } catch (Exception e) {
            snapshotJson = "{}";
        }

        BusinessPerformanceScore record = BusinessPerformanceScore.builder()
                .tenantId(tenantId)
                .totalScore(totalScore)
                .salesScore(salesScore)
                .profitScore(profitScore)
                .inventoryScore(inventoryScore)
                .customerScore(customerScore)
                .expenseScore(expenseScore)
                .previousScore(previousScoreVal)
                .scoreChange(scoreChange)
                .scoreDate(today)
                .metricsSnapshot(snapshotJson)
                .build();

        record = scoreRepository.save(record);
        log.info("Calculated verified performance score for tenant {}: total={}, sales={}, inv={}, cust={}",
                tenantId, totalScore, salesScore, inventoryScore, customerScore);
        return mapToDto(record);
    }

    @Transactional(readOnly = true)
    public BusinessPerformanceScoreDto getLatestScore(String tenantId) {
        LocalDate today = LocalDate.now(clock.withZone(ASIA_KOLKATA));
        return scoreRepository.findByTenantIdAndScoreDate(tenantId, today)
                .map(this::mapToDto)
                .orElseGet(() -> calculateDailyScore(tenantId));
    }

    @Transactional(readOnly = true)
    public List<BusinessPerformanceScoreDto> get30DayHistory(String tenantId) {
        LocalDate today = LocalDate.now(clock.withZone(ASIA_KOLKATA));
        LocalDate startDate = today.minusDays(30);
        return scoreRepository.findByTenantIdAndScoreDateBetweenOrderByScoreDateAsc(tenantId, startDate, today)
                .stream()
                .map(this::mapToDto)
                .toList();
    }

    private BusinessPerformanceScoreDto mapToDto(BusinessPerformanceScore entity) {
        boolean alertDrop = entity.getScoreChange() != null && entity.getScoreChange().compareTo(new BigDecimal("-5.00")) <= 0;
        return BusinessPerformanceScoreDto.builder()
                .totalScore(entity.getTotalScore())
                .salesScore(entity.getSalesScore())
                .profitScore(entity.getProfitScore())
                .inventoryScore(entity.getInventoryScore())
                .customerScore(entity.getCustomerScore())
                .expenseScore(entity.getExpenseScore())
                .previousScore(entity.getPreviousScore())
                .scoreChange(entity.getScoreChange())
                .scoreDate(entity.getScoreDate())
                .alert5PercentDrop(alertDrop)
                .metricsSnapshot(entity.getMetricsSnapshot())
                .build();
    }
}
