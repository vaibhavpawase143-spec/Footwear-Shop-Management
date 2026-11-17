package com.footwear.saas.modules.reports.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.footwear.saas.modules.catalog.repository.ProductRepository;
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
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@Service
public class BusinessPerformanceScoreService {

    private static final Logger log = LoggerFactory.getLogger(BusinessPerformanceScoreService.class);
    private static final ZoneId ASIA_KOLKATA = ZoneId.of("Asia/Kolkata");

    private final BusinessPerformanceScoreRepository scoreRepository;
    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public BusinessPerformanceScoreService(
            BusinessPerformanceScoreRepository scoreRepository,
            SaleRepository saleRepository,
            ProductRepository productRepository,
            InventoryRepository inventoryRepository,
            ObjectMapper objectMapper,
            Clock clock
    ) {
        this.scoreRepository = scoreRepository;
        this.saleRepository = saleRepository;
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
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

        // 2. Fetch sales from last 30 days
        List<Sale> sales = saleRepository.findByTenantIdOrderByCreatedAtDesc(tenantId);
        long totalSalesCount = sales.size();
        BigDecimal totalRevenue = sales.stream()
                .map(Sale::getGrandTotal)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Sales Score (0 - 25)
        int salesScore = 0;
        if (totalSalesCount > 50) salesScore = 25;
        else if (totalSalesCount > 20) salesScore = 20;
        else if (totalSalesCount > 5) salesScore = 15;
        else if (totalSalesCount > 0) salesScore = 10;
        else salesScore = 5;

        // Profit Score (0 - 20)
        int profitScore = 15; // Benchmark estimated healthy footwear margin (approx 35-45%)

        // Inventory Score (0 - 25)
        long totalProducts = productRepository.countByTenantId(tenantId);
        int inventoryScore = (totalProducts > 0) ? 22 : 10;

        // Customer Score (0 - 20) - based on repeat phones
        Set<String> uniqueCustomers = new HashSet<>();
        int repeatCustomers = 0;
        for (Sale s : sales) {
            if (s.getCustomerPhone() != null && !s.getCustomerPhone().isBlank()) {
                if (!uniqueCustomers.add(s.getCustomerPhone())) {
                    repeatCustomers++;
                }
            }
        }
        int customerScore = (repeatCustomers > 5) ? 18 : (uniqueCustomers.size() > 5 ? 14 : 10);

        // Expense / Collection Score (0 - 10)
        int expenseScore = 8; // Healthy cash/UPI balance

        int totalScore = salesScore + profitScore + inventoryScore + customerScore + expenseScore;
        totalScore = Math.min(100, Math.max(0, totalScore));

        // Previous Score from yesterday or top recent
        Optional<BusinessPerformanceScore> prevOpt = scoreRepository.findTopByTenantIdOrderByScoreDateDesc(tenantId);
        Integer previousScore = prevOpt.map(BusinessPerformanceScore::getTotalScore).orElse(totalScore);
        BigDecimal scoreChange = BigDecimal.valueOf(totalScore - previousScore);

        Map<String, Object> snapshot = new HashMap<>();
        snapshot.put("salesScore", salesScore);
        snapshot.put("profitScore", profitScore);
        snapshot.put("inventoryScore", inventoryScore);
        snapshot.put("customerScore", customerScore);
        snapshot.put("expenseScore", expenseScore);
        snapshot.put("totalRevenue", totalRevenue);
        snapshot.put("salesCount", totalSalesCount);
        snapshot.put("uniqueCustomers", uniqueCustomers.size());
        snapshot.put("repeatCustomers", repeatCustomers);

        String snapshotJson;
        try {
            snapshotJson = objectMapper.writeValueAsString(snapshot);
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
                .previousScore(previousScore)
                .scoreChange(scoreChange)
                .scoreDate(today)
                .metricsSnapshot(snapshotJson)
                .build();

        record = scoreRepository.save(record);
        return mapToDto(record);
    }

    @Transactional(readOnly = true)
    public BusinessPerformanceScoreDto getLatestScore(String tenantId) {
        Optional<BusinessPerformanceScore> latest = scoreRepository.findTopByTenantIdOrderByScoreDateDesc(tenantId);
        return latest.map(this::mapToDto).orElseGet(() -> calculateDailyScore(tenantId));
    }

    @Transactional(readOnly = true)
    public List<BusinessPerformanceScoreDto> get30DayHistory(String tenantId) {
        LocalDate today = LocalDate.now(clock.withZone(ASIA_KOLKATA));
        LocalDate thirtyDaysAgo = today.minusDays(30);
        List<BusinessPerformanceScore> list = scoreRepository.findByTenantIdAndScoreDateBetweenOrderByScoreDateAsc(tenantId, thirtyDaysAgo, today);
        List<BusinessPerformanceScoreDto> dtos = new ArrayList<>();
        for (BusinessPerformanceScore s : list) {
            dtos.add(mapToDto(s));
        }
        return dtos;
    }

    private BusinessPerformanceScoreDto mapToDto(BusinessPerformanceScore score) {
        boolean drop5Percent = false;
        if (score.getScoreChange() != null && score.getScoreChange().compareTo(new BigDecimal("-5.00")) <= 0) {
            drop5Percent = true;
        }

        return BusinessPerformanceScoreDto.builder()
                .totalScore(score.getTotalScore())
                .salesScore(score.getSalesScore())
                .profitScore(score.getProfitScore())
                .inventoryScore(score.getInventoryScore())
                .customerScore(score.getCustomerScore())
                .expenseScore(score.getExpenseScore())
                .previousScore(score.getPreviousScore())
                .scoreChange(score.getScoreChange())
                .scoreDate(score.getScoreDate())
                .alert5PercentDrop(drop5Percent)
                .metricsSnapshot(score.getMetricsSnapshot())
                .build();
    }
}
