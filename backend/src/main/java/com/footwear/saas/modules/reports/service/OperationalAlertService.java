package com.footwear.saas.modules.reports.service;

import com.footwear.saas.modules.reports.dto.CustomerUdhariSummaryDto;
import com.footwear.saas.modules.reports.dto.InventorySummaryDto;
import com.footwear.saas.modules.reports.dto.OperationalAlertDto;
import com.footwear.saas.modules.reports.dto.ProductVelocityDto;
import com.footwear.saas.modules.reports.dto.SalesOverviewDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Service
public class OperationalAlertService {

    public static final ZoneId ASIA_KOLKATA = ZoneId.of("Asia/Kolkata");

    private final ReportsAnalyticsService analyticsService;
    private final Clock clock;

    public OperationalAlertService(ReportsAnalyticsService analyticsService, Clock clock) {
        this.analyticsService = analyticsService;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<OperationalAlertDto> generateAlerts(String tenantId) {
        return generateAlerts(tenantId, null);
    }

    @Transactional(readOnly = true)
    public List<OperationalAlertDto> generateAlerts(String tenantId, Long locationId) {
        Instant now = clock.instant();
        LocalDate today = LocalDate.now(clock.withZone(ASIA_KOLKATA));
        String generatedAt = now.toString();

        List<OperationalAlertDto> alerts = new ArrayList<>();

        Instant todayStart = today.atStartOfDay(ASIA_KOLKATA).toInstant();
        Instant trailing7Start = today.minusDays(7).atStartOfDay(ASIA_KOLKATA).toInstant();
        Instant thirtyDaysStart = today.minusDays(29).atStartOfDay(ASIA_KOLKATA).toInstant();

        // 1. Revenue drop vs trailing 7-day daily average
        SalesOverviewDto todayOverview = fetchSalesOverview(tenantId, todayStart, now, locationId);
        SalesOverviewDto trailing7Overview = fetchSalesOverview(tenantId, trailing7Start, todayStart, locationId);
        BigDecimal trailingNet = nz(trailing7Overview.getNetBillingValue());
        if (trailingNet.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal dailyAvg = trailingNet.divide(BigDecimal.valueOf(7), 2, RoundingMode.HALF_UP);
            BigDecimal todayNet = nz(todayOverview.getNetBillingValue());
            BigDecimal halfAvg = dailyAvg.multiply(new BigDecimal("0.50"));
            if (todayNet.compareTo(halfAvg) < 0) {
                alerts.add(OperationalAlertDto.builder()
                        .id("REVENUE_DROP")
                        .category("SALES")
                        .severity("WARNING")
                        .titleEn("Daily Revenue Below 7-Day Average")
                        .titleMr("दैनिक उत्पन्न ७ दिवसांच्या सरासरीपेक्षा कमी")
                        .messageEn("Today's net billing (₹" + todayNet + ") is below 50% of the trailing 7-day daily average (₹" + dailyAvg + ").")
                        .messageMr("आजची निव्वळ विक्री (₹" + todayNet + ") मागील ७ दिवसांच्या सरासरीच्या (₹" + dailyAvg + ") ५०% पेक्षा कमी आहे.")
                        .metricValue("₹" + todayNet)
                        .thresholdValue("₹" + halfAvg.setScale(2, RoundingMode.HALF_UP))
                        .generatedAt(generatedAt)
                        .build());
            }
        }

        // 2. Return-rate spike (30-day window)
        SalesOverviewDto thirtyDayOverview = fetchSalesOverview(tenantId, thirtyDaysStart, now, locationId);
        BigDecimal gross30 = nz(thirtyDayOverview.getGrossBillingAmount());
        BigDecimal refunds30 = nz(thirtyDayOverview.getTotalRefunds());
        if (gross30.compareTo(BigDecimal.ZERO) > 0 && refunds30.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal refundRatePct = refunds30.multiply(BigDecimal.valueOf(100))
                    .divide(gross30, 2, RoundingMode.HALF_UP);
            if (refundRatePct.compareTo(new BigDecimal("10.00")) > 0) {
                boolean isCritical = refundRatePct.compareTo(new BigDecimal("20.00")) > 0;
                alerts.add(OperationalAlertDto.builder()
                        .id("RETURN_RATE_SPIKE")
                        .category("RETURNS")
                        .severity(isCritical ? "CRITICAL" : "WARNING")
                        .titleEn("Elevated 30-Day Return Rate")
                        .titleMr("३० दिवसांचा परतावा दर जास्त")
                        .messageEn("30-day refund rate is " + refundRatePct + "% of gross billing (threshold: 10%).")
                        .messageMr("मागील ३० दिवसांतील परतावा दर एकूण विक्रीच्या " + refundRatePct + "% आहे (मर्यादा: १०%).")
                        .metricValue(refundRatePct + "%")
                        .thresholdValue("10.00%")
                        .generatedAt(generatedAt)
                        .build());
            }
        }

        // 3. Critical low-stock velocity (30-day window: days-of-cover < 7 or stock == 0 with recent demand)
        long outOfStockWithDemand = 0;
        long lowCoverCount = 0;
        if (locationId != null) {
            InventorySummaryDto locInv = analyticsService.generateInventorySummary(tenantId, locationId);
            if (locInv != null) {
                outOfStockWithDemand = locInv.getOutOfStockVariantsCount() != null ? locInv.getOutOfStockVariantsCount() : 0L;
                lowCoverCount = locInv.getLowStockVariantsCount() != null ? locInv.getLowStockVariantsCount() : 0L;
            }
        } else {
            List<ProductVelocityDto> velocityList = analyticsService.generateProductVelocity(tenantId, thirtyDaysStart, now);
            for (ProductVelocityDto v : velocityList) {
                long moved = v.getNetUnitsMoved() != null ? v.getNetUnitsMoved() : 0L;
                int stock = v.getCurrentStockQuantity() != null ? v.getCurrentStockQuantity() : 0;
                if (moved <= 0) continue;
                if (stock <= 0) {
                    outOfStockWithDemand++;
                } else {
                    double dailyRate = moved / 30.0;
                    double daysOfCover = stock / dailyRate;
                    if (daysOfCover < 7.0) {
                        lowCoverCount++;
                    }
                }
            }
        }
        if (outOfStockWithDemand > 0 || lowCoverCount > 0) {
            boolean isCritical = outOfStockWithDemand > 0;
            alerts.add(OperationalAlertDto.builder()
                    .id("CRITICAL_LOW_STOCK")
                    .category("INVENTORY")
                    .severity(isCritical ? "CRITICAL" : "WARNING")
                    .titleEn("Low-Stock Velocity Risk")
                    .titleMr("कमी साठा आणि जलद विक्री धोका")
                    .messageEn(outOfStockWithDemand + " active SKUs are out of stock and " + lowCoverCount + " SKUs have < 7 days of cover.")
                    .messageMr(outOfStockWithDemand + " सक्रिय उत्पादने संपली आहेत आणि " + lowCoverCount + " उत्पादनांचा साठा ७ दिवसांपेक्षा कमी आहे.")
                    .metricValue(outOfStockWithDemand + " OOS / " + lowCoverCount + " <7d")
                    .thresholdValue("< 7 days cover")
                    .generatedAt(generatedAt)
                    .build());
        }

        // 4. Overdue Udhari aging concentration (> 30 days overdue)
        CustomerUdhariSummaryDto udhari = analyticsService.generateCustomerUdhariSummary(tenantId);
        BigDecimal totalOutstanding = nz(udhari.getTotalOutstandingBalance());
        BigDecimal over90 = nz(udhari.getAgingOver90Days());
        BigDecimal overdue30Plus = nz(udhari.getAging31To60Days())
                .add(nz(udhari.getAging61To90Days()))
                .add(over90);
        if (totalOutstanding.compareTo(BigDecimal.ZERO) > 0 && overdue30Plus.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal overdueShare = overdue30Plus.multiply(BigDecimal.valueOf(100))
                    .divide(totalOutstanding, 2, RoundingMode.HALF_UP);
            if (over90.compareTo(BigDecimal.ZERO) > 0 || overdueShare.compareTo(new BigDecimal("40.00")) >= 0) {
                alerts.add(OperationalAlertDto.builder()
                        .id("UDHARI_OVERDUE_CONCENTRATION")
                        .category("UDHARI")
                        .severity(over90.compareTo(BigDecimal.ZERO) > 0 ? "CRITICAL" : "WARNING")
                        .titleEn("Overdue Udhari Concentration (>30 Days)")
                        .titleMr("३० दिवसांपेक्षा जास्त थकीत उधारी")
                        .messageEn("₹" + overdue30Plus + " (" + overdueShare + "% of total Udhari) is overdue > 30 days.")
                        .messageMr("₹" + overdue30Plus + " (एकूण उधारीच्या " + overdueShare + "%) रक्कम ३० दिवसांपेक्षा जास्त थकीत आहे.")
                        .metricValue(overdueShare + "%")
                        .thresholdValue("40.00% / >90d")
                        .generatedAt(generatedAt)
                        .build());
            }
        }

        if (alerts.isEmpty()) {
            alerts.add(OperationalAlertDto.builder()
                    .id("ALL_METRICS_NOMINAL")
                    .category("SYSTEM")
                    .severity("INFO")
                    .titleEn("All Operational Metrics Nominal")
                    .titleMr("सर्व व्यावसायिक निर्देशक सामान्य आहेत")
                    .messageEn("No revenue drops, return spikes, critical low-stock risks, or >30d Udhari concentrations detected.")
                    .messageMr("कोणतीही विक्री घट, परतावा वाढ, तातडीचा साठा धोका किंवा थकीत उधारी आढळली नाही.")
                    .metricValue("OK")
                    .thresholdValue("Nominal")
                    .generatedAt(generatedAt)
                    .build());
        }

        return alerts;
    }

    private SalesOverviewDto fetchSalesOverview(String tenantId, Instant start, Instant end, Long locationId) {
        return locationId != null
                ? analyticsService.generateSalesOverview(tenantId, start, end, locationId)
                : analyticsService.generateSalesOverview(tenantId, start, end);
    }

    private BigDecimal nz(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }
}
