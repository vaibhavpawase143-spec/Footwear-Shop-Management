package com.footwear.saas.modules.reports.service;

import com.footwear.saas.modules.reports.dto.PlatformConsolidationDto;
import com.footwear.saas.modules.reports.dto.TenantConsolidationRowDto;
import com.footwear.saas.modules.reports.repository.PlatformConsolidationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class PlatformConsolidationService {

    public static final ZoneId ASIA_KOLKATA = ZoneId.of("Asia/Kolkata");
    public static final int MAX_PAGE_SIZE = 200;
    public static final List<String> V28_UNSUPPORTED_DATA_GAPS = List.of(
            "INTRA_TENANT_BRANCHES_NOT_MODELED_IN_V28",
            "WAREHOUSE_TRANSFERS_NOT_MODELED_IN_V28"
    );

    private final PlatformConsolidationRepository consolidationRepository;
    private final Clock clock;

    public PlatformConsolidationService(PlatformConsolidationRepository consolidationRepository, Clock clock) {
        this.consolidationRepository = consolidationRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PlatformConsolidationDto generatePlatformConsolidation(
            Instant startDate,
            Instant endDate,
            List<String> tenantIds,
            String sortBy,
            String sortDirection,
            int page,
            int size
    ) {
        Instant[] bounds = resolveBoundaries(startDate, endDate);
        Instant start = bounds[0];
        Instant end = bounds[1];

        List<String> normalizedTenantIds = normalizeTenantIds(tenantIds);

        int totalActiveTenants = consolidationRepository.countAllActiveTenants();
        List<TenantConsolidationRowDto> allRows = consolidationRepository.aggregateAcrossActiveTenants(
                normalizedTenantIds, start, end
        );

        long totalInvoices = 0L;
        long totalUnitsSold = 0L;
        BigDecimal totalGross = BigDecimal.ZERO;
        BigDecimal totalDiscounts = BigDecimal.ZERO;
        BigDecimal totalNet = BigDecimal.ZERO;
        BigDecimal totalCollections = BigDecimal.ZERO;
        BigDecimal totalReturns = BigDecimal.ZERO;
        BigDecimal totalUdhari = BigDecimal.ZERO;
        long totalStockUnits = 0L;
        BigDecimal totalStockVal = BigDecimal.ZERO;

        for (TenantConsolidationRowDto r : allRows) {
            totalInvoices += r.getInvoiceCount();
            totalUnitsSold += r.getUnitsSold();
            totalGross = totalGross.add(r.getGrossBilling());
            totalDiscounts = totalDiscounts.add(r.getDiscounts());
            totalNet = totalNet.add(r.getNetBilling());
            totalCollections = totalCollections.add(r.getCollections());
            totalReturns = totalReturns.add(r.getReturnsRefund());
            totalUdhari = totalUdhari.add(r.getOutstandingUdhari());
            totalStockUnits += r.getStockUnits();
            totalStockVal = totalStockVal.add(r.getStockRetailValuation());
        }

        sortRows(allRows, sortBy, sortDirection);

        int safePage = Math.max(0, page);
        int safeSize = Math.min(MAX_PAGE_SIZE, Math.max(1, size));
        int totalElements = allRows.size();
        int totalPages = totalElements > 0 ? (int) Math.ceil((double) totalElements / safeSize) : 1;
        int fromIdx = Math.min(safePage * safeSize, totalElements);
        int toIdx = Math.min(fromIdx + safeSize, totalElements);
        List<TenantConsolidationRowDto> paged = fromIdx < toIdx ? allRows.subList(fromIdx, toIdx) : Collections.emptyList();

        return PlatformConsolidationDto.builder()
                .startDate(start)
                .endDate(end)
                .totalActiveTenants(totalActiveTenants)
                .matchedTenants(totalElements)
                .totalInvoices(totalInvoices)
                .totalUnitsSold(totalUnitsSold)
                .totalGrossBilling(totalGross)
                .totalDiscounts(totalDiscounts)
                .totalNetBilling(totalNet)
                .totalCollections(totalCollections)
                .totalReturnsRefund(totalReturns)
                .totalOutstandingUdhari(totalUdhari)
                .totalStockUnits(totalStockUnits)
                .totalStockRetailValuation(totalStockVal)
                .tenants(paged)
                .page(safePage)
                .size(safeSize)
                .totalElements(totalElements)
                .totalPages(totalPages)
                .unsupportedDataGaps(V28_UNSUPPORTED_DATA_GAPS)
                .generatedAt(DateTimeFormatter.ISO_INSTANT.format(clock.instant()))
                .build();
    }

    public Instant[] resolveBoundaries(Instant startDate, Instant endDate) {
        if (startDate != null && endDate != null) {
            if (startDate.isAfter(endDate)) {
                throw new IllegalArgumentException("startDate cannot be after endDate");
            }
            return new Instant[]{startDate, endDate};
        }
        LocalDate todayIst = clock.instant().atZone(ASIA_KOLKATA).toLocalDate();
        Instant defaultStart = todayIst.minusDays(29).atStartOfDay(ASIA_KOLKATA).toInstant();
        Instant defaultEnd = todayIst.plusDays(1).atStartOfDay(ASIA_KOLKATA).toInstant();
        return new Instant[]{
                startDate != null ? startDate : defaultStart,
                endDate != null ? endDate : defaultEnd
        };
    }

    private List<String> normalizeTenantIds(List<String> raw) {
        if (raw == null || raw.isEmpty()) {
            return Collections.emptyList();
        }
        return raw.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .distinct()
                .sorted()
                .toList();
    }

    private void sortRows(List<TenantConsolidationRowDto> rows, String sortBy, String sortDirection) {
        if (sortBy == null || sortBy.isBlank()) {
            sortBy = "netBilling";
        }
        boolean desc = !"ASC".equalsIgnoreCase(sortDirection);

        Comparator<TenantConsolidationRowDto> cmp = switch (sortBy.trim()) {
            case "tenantName" -> Comparator.comparing(TenantConsolidationRowDto::getTenantName, String.CASE_INSENSITIVE_ORDER);
            case "invoiceCount" -> Comparator.comparingLong(TenantConsolidationRowDto::getInvoiceCount);
            case "unitsSold" -> Comparator.comparingLong(TenantConsolidationRowDto::getUnitsSold);
            case "grossBilling" -> Comparator.comparing(TenantConsolidationRowDto::getGrossBilling);
            case "collections" -> Comparator.comparing(TenantConsolidationRowDto::getCollections);
            case "outstandingUdhari" -> Comparator.comparing(TenantConsolidationRowDto::getOutstandingUdhari);
            case "stockRetailValuation" -> Comparator.comparing(TenantConsolidationRowDto::getStockRetailValuation);
            default -> Comparator.comparing(TenantConsolidationRowDto::getNetBilling);
        };
        rows.sort(desc ? cmp.reversed() : cmp);
    }
}
