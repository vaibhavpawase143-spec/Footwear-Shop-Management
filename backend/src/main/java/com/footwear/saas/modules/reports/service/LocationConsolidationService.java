package com.footwear.saas.modules.reports.service;

import com.footwear.saas.modules.locations.service.LocationService;
import com.footwear.saas.modules.reports.dto.LocationConsolidationDto;
import com.footwear.saas.modules.reports.dto.LocationConsolidationDto.LocationConsolidationRowDto;
import com.footwear.saas.modules.reports.repository.LocationConsolidationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

@Service
public class LocationConsolidationService {

    public static final ZoneId ASIA_KOLKATA = ZoneId.of("Asia/Kolkata");

    private final LocationConsolidationRepository repository;
    private final LocationService locationService;
    private final Clock clock;

    public LocationConsolidationService(
            LocationConsolidationRepository repository,
            LocationService locationService,
            Clock clock
    ) {
        this.repository = repository;
        this.locationService = locationService;
        this.clock = clock;
    }

    @Transactional
    public LocationConsolidationDto generateConsolidation(
            String tenantId,
            Instant startDate,
            Instant endDate,
            Long filterLocationId
    ) {
        // Ensure default location exists for legacy/fresh tenants
        locationService.resolveDefaultStore(tenantId);

        LocalDate today = LocalDate.now(clock.withZone(ASIA_KOLKATA));
        Instant start = startDate != null ? startDate : today.minusDays(29).atStartOfDay(ASIA_KOLKATA).toInstant();
        Instant end = endDate != null ? endDate : today.plusDays(1).atStartOfDay(ASIA_KOLKATA).toInstant();

        List<LocationConsolidationRowDto> rows = repository.aggregateByLocation(tenantId, start, end, filterLocationId);

        long totalLocStock = 0L;
        long totalInTransit = 0L;
        BigDecimal totalStockVal = BigDecimal.ZERO;
        long totalInvoices = 0L;
        long totalUnitsSold = 0L;
        BigDecimal totalGross = BigDecimal.ZERO;
        BigDecimal totalNet = BigDecimal.ZERO;
        BigDecimal totalCollections = BigDecimal.ZERO;
        BigDecimal totalReturns = BigDecimal.ZERO;

        for (LocationConsolidationRowDto r : rows) {
            totalLocStock += r.getStockUnits();
            totalInTransit += r.getInTransitOutUnits();
            totalStockVal = totalStockVal.add(r.getStockRetailValuation());
            totalInvoices += r.getInvoiceCount();
            totalUnitsSold += r.getUnitsSold();
            totalGross = totalGross.add(r.getGrossBilling());
            totalNet = totalNet.add(r.getNetBilling());
            totalCollections = totalCollections.add(r.getCollections());
            totalReturns = totalReturns.add(r.getReturnsRefund());
        }

        return LocationConsolidationDto.builder()
                .tenantId(tenantId)
                .startDate(start)
                .endDate(end)
                .totalLocationStockUnits(totalLocStock)
                .totalInTransitUnits(totalInTransit)
                .totalConservedTenantStockUnits(totalLocStock + totalInTransit)
                .totalStockRetailValuation(totalStockVal)
                .totalInvoices(totalInvoices)
                .totalUnitsSold(totalUnitsSold)
                .totalGrossBilling(totalGross)
                .totalNetBilling(totalNet)
                .totalCollections(totalCollections)
                .totalReturnsRefund(totalReturns)
                .locations(rows)
                .build();
    }
}
