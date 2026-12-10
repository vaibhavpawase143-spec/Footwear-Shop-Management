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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportExportControllerTest {

    private static final String TENANT_ID = "shop-001";
    private static final String EXCEL_CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final String PDF_CONTENT_TYPE = "application/pdf";

    @Mock
    private ReportExportService exportService;

    @Mock
    private ReportSecurityEvaluator securityEvaluator;

    private ReportExportController controller;
    private UserPrincipal principal;

    @BeforeEach
    void setUp() {
        controller = new ReportExportController(exportService, securityEvaluator);
        principal = new UserPrincipal(
                1L, TENANT_ID, "owner", "owner@shop.com", "pass", true, true,
                List.of(new SimpleGrantedAuthority("ROLE_SHOP_OWNER"))
        );
        when(securityEvaluator.resolveAndRequireTenant(any())).thenReturn(TENANT_ID);
    }

    @Test
    @DisplayName("GET /sales/excel returns 200, correct MIME type and Content-Disposition")
    void testExportSalesExcel() {
        byte[] mockBytes = new byte[]{80, 75, 3, 4}; // PK\x03\x04
        when(exportService.exportSalesExcel(eq(TENANT_ID), any(), any(), eq(principal))).thenReturn(mockBytes);

        ResponseEntity<byte[]> response = controller.exportSalesExcel(Instant.now(), Instant.now(), principal);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType().toString()).isEqualTo(EXCEL_CONTENT_TYPE);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).contains("attachment; filename=\"sales_report_");
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).endsWith(".xlsx\"");
        assertThat(response.getBody()).isEqualTo(mockBytes);
    }

    @Test
    @DisplayName("GET /sales/pdf returns 200, PDF MIME type and Content-Disposition")
    void testExportSalesPdf() {
        byte[] mockBytes = "%PDF-1.4".getBytes();
        when(exportService.exportSalesPdf(eq(TENANT_ID), any(), any(), eq(principal))).thenReturn(mockBytes);

        ResponseEntity<byte[]> response = controller.exportSalesPdf(null, null, principal);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType().toString()).isEqualTo(PDF_CONTENT_TYPE);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).contains("attachment; filename=\"sales_report_");
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).endsWith(".pdf\"");
        assertThat(response.getBody()).isEqualTo(mockBytes);
    }

    @Test
    @DisplayName("GET /inventory/excel returns 200 and XLSX content")
    void testExportInventoryExcel() {
        byte[] mockBytes = new byte[]{80, 75, 3, 4};
        when(exportService.exportInventoryExcel(eq(TENANT_ID), eq(principal))).thenReturn(mockBytes);

        ResponseEntity<byte[]> response = controller.exportInventoryExcel(principal);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType().toString()).isEqualTo(EXCEL_CONTENT_TYPE);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).contains("inventory_summary_");
        assertThat(response.getBody()).isEqualTo(mockBytes);
    }

    @Test
    @DisplayName("GET /udhari/pdf returns 200 and PDF content")
    void testExportUdhariPdf() {
        byte[] mockBytes = "%PDF-1.4".getBytes();
        when(exportService.exportUdhariPdf(eq(TENANT_ID), eq(principal))).thenReturn(mockBytes);

        ResponseEntity<byte[]> response = controller.exportUdhariPdf(principal);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType().toString()).isEqualTo(PDF_CONTENT_TYPE);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).contains("customer_udhari_aging_");
        assertThat(response.getBody()).isEqualTo(mockBytes);
    }

    @Test
    @DisplayName("GET /register-eod/excel returns 200 and XLSX content")
    void testExportRegisterEodExcel() {
        byte[] mockBytes = new byte[]{80, 75, 3, 4};
        when(exportService.exportRegisterEodExcel(eq(TENANT_ID), any(), any(), eq(principal))).thenReturn(mockBytes);

        ResponseEntity<byte[]> response = controller.exportRegisterEodExcel(null, null, principal);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType().toString()).isEqualTo(EXCEL_CONTENT_TYPE);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).contains("register_eod_");
        assertThat(response.getBody()).isEqualTo(mockBytes);
    }

    @Test
    @DisplayName("GET /gst/pdf returns 200 and PDF content")
    void testExportGstPdf() {
        byte[] mockBytes = "%PDF-1.4".getBytes();
        when(exportService.exportGstPdf(eq(TENANT_ID), any(), any(), eq(principal))).thenReturn(mockBytes);

        ResponseEntity<byte[]> response = controller.exportGstPdf(null, null, principal);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType().toString()).isEqualTo(PDF_CONTENT_TYPE);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).contains("gst_statutory_summary_");
        assertThat(response.getBody()).isEqualTo(mockBytes);
    }

    @Test
    @DisplayName("GET /category/{category}/excel returns 200 and category file name")
    void testExportCategoryExcel() {
        byte[] mockBytes = new byte[]{80, 75, 3, 4};
        when(exportService.exportCategoryExcel(eq(TENANT_ID), eq("RETURNS"), eq(principal))).thenReturn(mockBytes);

        ResponseEntity<byte[]> response = controller.exportCategoryExcel("RETURNS", principal);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION)).contains("report_returns_");
        assertThat(response.getBody()).isEqualTo(mockBytes);
    }
}
