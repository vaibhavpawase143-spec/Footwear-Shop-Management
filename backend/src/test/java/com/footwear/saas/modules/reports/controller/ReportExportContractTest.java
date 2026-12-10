package com.footwear.saas.modules.reports.controller;

import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.reports.export.ReportExportService;
import com.footwear.saas.modules.reports.export.ReportSecurityEvaluator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class ReportExportContractTest {

    private static final String TENANT_ID = "shop-contract-001";
    private static final String EXCEL_CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final String PDF_CONTENT_TYPE = "application/pdf";

    @Mock
    private ReportExportService exportService;

    @Mock
    private ReportSecurityEvaluator securityEvaluator;

    private MockMvc mockMvc;
    private UserPrincipal ownerPrincipal;

    @BeforeEach
    void setUp() {
        ReportExportController controller = new ReportExportController(exportService, securityEvaluator);

        ownerPrincipal = new UserPrincipal(
                1L, TENANT_ID, "owner", "owner@shop.com", "pass", true, true,
                List.of(new SimpleGrantedAuthority("ROLE_SHOP_OWNER"))
        );

        HandlerMethodArgumentResolver principalResolver = new HandlerMethodArgumentResolver() {
            @Override
            public boolean supportsParameter(MethodParameter parameter) {
                return parameter.getParameterType().isAssignableFrom(UserPrincipal.class);
            }

            @Override
            public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                          NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
                return ownerPrincipal;
            }
        };

        this.mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setCustomArgumentResolvers(principalResolver)
                .build();

        when(securityEvaluator.resolveAndRequireTenant(any())).thenReturn(TENANT_ID);
    }

    // =========================================================================
    // 1. ALL 7 MODERN DOMAINS UNDER /api/v1/reports/exports (PLURAL)
    // =========================================================================

    @Test
    @DisplayName("Contract: Verifies all 7 modern export domains under /api/v1/reports/exports (plural)")
    void testExportsPluralContract() throws Exception {
        byte[] mockXlsx = new byte[]{80, 75, 3, 4};
        byte[] mockPdf = "%PDF-1.4".getBytes();

        when(exportService.exportSalesExcel(eq(TENANT_ID), any(), any(), any())).thenReturn(mockXlsx);
        when(exportService.exportSalesPdf(eq(TENANT_ID), any(), any(), any())).thenReturn(mockPdf);
        when(exportService.exportProductsExcel(eq(TENANT_ID), any(), any(), any())).thenReturn(mockXlsx);
        when(exportService.exportProductsPdf(eq(TENANT_ID), any(), any(), any())).thenReturn(mockPdf);
        when(exportService.exportInventoryExcel(eq(TENANT_ID), any())).thenReturn(mockXlsx);
        when(exportService.exportInventoryPdf(eq(TENANT_ID), any())).thenReturn(mockPdf);
        when(exportService.exportUdhariExcel(eq(TENANT_ID), any())).thenReturn(mockXlsx);
        when(exportService.exportUdhariPdf(eq(TENANT_ID), any())).thenReturn(mockPdf);
        when(exportService.exportRegisterEodExcel(eq(TENANT_ID), any(), any(), any())).thenReturn(mockXlsx);
        when(exportService.exportRegisterEodPdf(eq(TENANT_ID), any(), any(), any())).thenReturn(mockPdf);
        when(exportService.exportGstExcel(eq(TENANT_ID), any(), any(), any())).thenReturn(mockXlsx);
        when(exportService.exportGstPdf(eq(TENANT_ID), any(), any(), any())).thenReturn(mockPdf);
        when(exportService.exportCategoryExcel(eq(TENANT_ID), eq("CUSTOMERS"), any())).thenReturn(mockXlsx);
        when(exportService.exportCategoryPdf(eq(TENANT_ID), eq("CUSTOMERS"), any())).thenReturn(mockPdf);

        // 1. Sales
        mockMvc.perform(get("/api/v1/reports/exports/sales/excel"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/exports/sales/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(PDF_CONTENT_TYPE)));

        // 2. Products
        mockMvc.perform(get("/api/v1/reports/exports/products/excel"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/exports/products/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(PDF_CONTENT_TYPE)));

        // 3. Inventory
        mockMvc.perform(get("/api/v1/reports/exports/inventory/excel"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/exports/inventory/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(PDF_CONTENT_TYPE)));

        // 4. Udhari
        mockMvc.perform(get("/api/v1/reports/exports/udhari/excel"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/exports/udhari/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(PDF_CONTENT_TYPE)));

        // 5. Register EOD
        mockMvc.perform(get("/api/v1/reports/exports/register-eod/excel"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/exports/register-eod/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(PDF_CONTENT_TYPE)));

        // 6. GST
        mockMvc.perform(get("/api/v1/reports/exports/gst/excel"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/exports/gst/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(PDF_CONTENT_TYPE)));

        // 7. Customers
        mockMvc.perform(get("/api/v1/reports/exports/customers/excel"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/exports/customers/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(PDF_CONTENT_TYPE)));
    }

    // =========================================================================
    // 2. ALL 7 MODERN DOMAINS UNDER /api/v1/reports/export (SINGULAR)
    // =========================================================================

    @Test
    @DisplayName("Contract: Verifies all 7 modern export domains under /api/v1/reports/export (singular alias)")
    void testExportSingularContract() throws Exception {
        byte[] mockXlsx = new byte[]{80, 75, 3, 4};
        byte[] mockPdf = "%PDF-1.4".getBytes();

        when(exportService.exportSalesExcel(eq(TENANT_ID), any(), any(), any())).thenReturn(mockXlsx);
        when(exportService.exportSalesPdf(eq(TENANT_ID), any(), any(), any())).thenReturn(mockPdf);
        when(exportService.exportProductsExcel(eq(TENANT_ID), any(), any(), any())).thenReturn(mockXlsx);
        when(exportService.exportProductsPdf(eq(TENANT_ID), any(), any(), any())).thenReturn(mockPdf);
        when(exportService.exportInventoryExcel(eq(TENANT_ID), any())).thenReturn(mockXlsx);
        when(exportService.exportInventoryPdf(eq(TENANT_ID), any())).thenReturn(mockPdf);
        when(exportService.exportUdhariExcel(eq(TENANT_ID), any())).thenReturn(mockXlsx);
        when(exportService.exportUdhariPdf(eq(TENANT_ID), any())).thenReturn(mockPdf);
        when(exportService.exportRegisterEodExcel(eq(TENANT_ID), any(), any(), any())).thenReturn(mockXlsx);
        when(exportService.exportRegisterEodPdf(eq(TENANT_ID), any(), any(), any())).thenReturn(mockPdf);
        when(exportService.exportGstExcel(eq(TENANT_ID), any(), any(), any())).thenReturn(mockXlsx);
        when(exportService.exportGstPdf(eq(TENANT_ID), any(), any(), any())).thenReturn(mockPdf);
        when(exportService.exportCategoryExcel(eq(TENANT_ID), eq("CUSTOMERS"), any())).thenReturn(mockXlsx);
        when(exportService.exportCategoryPdf(eq(TENANT_ID), eq("CUSTOMERS"), any())).thenReturn(mockPdf);

        // 1. Sales
        mockMvc.perform(get("/api/v1/reports/export/sales/excel"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/export/sales/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(PDF_CONTENT_TYPE)));

        // 2. Products
        mockMvc.perform(get("/api/v1/reports/export/products/excel"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/export/products/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(PDF_CONTENT_TYPE)));

        // 3. Inventory
        mockMvc.perform(get("/api/v1/reports/export/inventory/excel"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/export/inventory/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(PDF_CONTENT_TYPE)));

        // 4. Udhari
        mockMvc.perform(get("/api/v1/reports/export/udhari/excel"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/export/udhari/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(PDF_CONTENT_TYPE)));

        // 5. Register EOD
        mockMvc.perform(get("/api/v1/reports/export/register-eod/excel"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/export/register-eod/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(PDF_CONTENT_TYPE)));

        // 6. GST
        mockMvc.perform(get("/api/v1/reports/export/gst/excel"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/export/gst/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(PDF_CONTENT_TYPE)));

        // 7. Customers
        mockMvc.perform(get("/api/v1/reports/export/customers/excel"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/export/customers/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(PDF_CONTENT_TYPE)));
    }

    // =========================================================================
    // 3. LEGACY CATEGORY ROUTES (12 CATEGORIES) UNDER BOTH PATHS
    // =========================================================================

    @Test
    @DisplayName("Contract: Verifies legacy category routes under both /exports/category and /export/category")
    void testLegacyCategoryContract() throws Exception {
        byte[] mockXlsx = new byte[]{80, 75, 3, 4};
        byte[] mockPdf = "%PDF-1.4".getBytes();

        when(exportService.exportCategoryExcel(eq(TENANT_ID), eq("SALES"), any())).thenReturn(mockXlsx);
        when(exportService.exportCategoryPdf(eq(TENANT_ID), eq("SALES"), any())).thenReturn(mockPdf);
        when(exportService.exportCategoryExcel(eq(TENANT_ID), eq("PURCHASES"), any())).thenReturn(mockXlsx);
        when(exportService.exportCategoryPdf(eq(TENANT_ID), eq("PURCHASES"), any())).thenReturn(mockPdf);

        // Test plural
        mockMvc.perform(get("/api/v1/reports/exports/category/SALES/excel"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/exports/category/SALES/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(PDF_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/exports/category/PURCHASES/excel"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/exports/category/PURCHASES/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(PDF_CONTENT_TYPE)));

        // Test singular
        mockMvc.perform(get("/api/v1/reports/export/category/SALES/excel"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/export/category/SALES/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(PDF_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/export/category/PURCHASES/excel"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(EXCEL_CONTENT_TYPE)));
        mockMvc.perform(get("/api/v1/reports/export/category/PURCHASES/pdf"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType(PDF_CONTENT_TYPE)));
    }
}
