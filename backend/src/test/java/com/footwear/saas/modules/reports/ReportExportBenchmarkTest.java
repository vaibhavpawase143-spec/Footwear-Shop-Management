package com.footwear.saas.modules.reports;

import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.gst.service.GstReportService;
import com.footwear.saas.modules.inventory.repository.InventoryRepository;
import com.footwear.saas.modules.pos.repository.SaleItemRepository;
import com.footwear.saas.modules.reports.dto.ProductSalesDto;
import com.footwear.saas.modules.reports.export.ReportExcelExporter;
import com.footwear.saas.modules.reports.export.ReportExportService;
import com.footwear.saas.modules.reports.export.ReportPdfExporter;
import com.footwear.saas.modules.reports.export.ReportSecurityEvaluator;
import com.footwear.saas.modules.reports.repository.StaffReportPermissionRepository;
import com.footwear.saas.modules.reports.service.ReportsAnalyticsService;
import com.footwear.saas.modules.tenant.entity.Tenant;
import com.footwear.saas.modules.tenant.repository.TenantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportExportBenchmarkTest {

    private static final Logger log = LoggerFactory.getLogger(ReportExportBenchmarkTest.class);
    private static final String TENANT_ID = "shop-scale-test";

    @Mock
    private ReportsAnalyticsService analyticsService;

    @Mock
    private GstReportService gstReportService;

    @Mock
    private TenantRepository tenantRepository;

    @Mock
    private SaleItemRepository saleItemRepository;

    @Mock
    private InventoryRepository inventoryRepository;

    @Mock
    private StaffReportPermissionRepository permissionRepository;

    private ReportExportService exportService;
    private UserPrincipal ownerPrincipal;

    @BeforeEach
    void setUp() {
        ReportExcelExporter excelExporter = new ReportExcelExporter();
        ReportPdfExporter pdfExporter = new ReportPdfExporter();
        ReportSecurityEvaluator securityEvaluator = new ReportSecurityEvaluator(permissionRepository);

        exportService = new ReportExportService(
                analyticsService,
                gstReportService,
                tenantRepository,
                saleItemRepository,
                inventoryRepository,
                excelExporter,
                pdfExporter,
                securityEvaluator
        );

        ownerPrincipal = new UserPrincipal(
                1L, TENANT_ID, "owner", "owner@shop.com", "pass", true, true,
                List.of(new SimpleGrantedAuthority("ROLE_SHOP_OWNER"))
        );

        Tenant tenant = new Tenant();
        tenant.setId(TENANT_ID);
        tenant.setName("Scale Test Shop");
        when(tenantRepository.findById(TENANT_ID)).thenReturn(Optional.of(tenant));
    }

    @Test
    @DisplayName("Scale Benchmark: Measures heap memory and duration for large dataset export (5,000 items)")
    void testLargeExportBenchmark_5000Rows() {
        int rowCount = 5000;
        List<ProductSalesDto> productList = new ArrayList<>(rowCount);
        for (int i = 1; i <= rowCount; i++) {
            productList.add(ProductSalesDto.builder()
                    .productId((long) i)
                    .articleNumber("ART-" + String.format("%05d", i))
                    .productName("Shoe Model " + i)
                    .brandName("Brand " + (i % 20))
                    .categoryName("Category " + (i % 10))
                    .unitsSold((long) (10 + (i % 50)))
                    .grossSalesAmount(new BigDecimal(1200 + (i % 1000)))
                    .invoiceCount((long) (5 + (i % 20)))
                    .build());
        }

        when(analyticsService.generateProductSales(eq(TENANT_ID), any(), any(), any()))
                .thenReturn(new PageImpl<>(productList));

        // Trigger garbage collection to establish baseline heap
        System.gc();
        Runtime runtime = Runtime.getRuntime();
        long memBefore = runtime.totalMemory() - runtime.freeMemory();
        long startNs = System.nanoTime();

        byte[] xlsxBytes = exportService.exportProductsExcel(TENANT_ID, null, null, ownerPrincipal);

        long durationMs = (System.nanoTime() - startNs) / 1_000_000;
        long memAfter = runtime.totalMemory() - runtime.freeMemory();
        long deltaMemMb = Math.max(0, (memAfter - memBefore) / (1024 * 1024));

        log.info("5,000-Row Excel Benchmark -> Size: {} KB, Time: {} ms, Delta Heap: ~{} MB",
                xlsxBytes.length / 1024, durationMs, deltaMemMb);

        assertThat(xlsxBytes).isNotEmpty();
        assertThat(xlsxBytes.length).isGreaterThan(100_000); // Greater than 100 KB
        // Execution for 5000 rows under instrumentation should complete within 30 seconds
        assertThat(durationMs).isLessThan(30_000);
    }
}
