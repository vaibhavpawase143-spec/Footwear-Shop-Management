package com.footwear.saas.modules.pos.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.pos.dto.PublicInvoiceDto;
import com.footwear.saas.modules.pos.dto.WhatsAppShareDto;
import com.footwear.saas.modules.pos.service.PosService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/public/invoices")
public class PublicInvoiceController {

    private final PosService posService;

    public PublicInvoiceController(PosService posService) {
        this.posService = posService;
    }

    @GetMapping("/{token}")
    public ResponseEntity<ApiResponse<PublicInvoiceDto>> getPublicInvoice(@PathVariable String token) {
        PublicInvoiceDto invoice = posService.getPublicInvoice(token);
        return ResponseEntity.ok(ApiResponse.ok("Invoice retrieved successfully", invoice));
    }

    @GetMapping("/{token}/pdf")
    public ResponseEntity<byte[]> getPublicInvoicePdf(
            @PathVariable String token,
            @RequestParam(required = false, defaultValue = "bilingual") String lang,
            @RequestParam(required = false, defaultValue = "A4") String format,
            HttpServletRequest request
    ) {
        String baseUrl = getBaseUrl(request);
        byte[] pdf = posService.getPublicInvoicePdf(token, lang, format, baseUrl);
        PublicInvoiceDto invoice = posService.getPublicInvoice(token);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"Invoice-" + invoice.getSaleNumber() + ".pdf\"")
                .body(pdf);
    }

    @GetMapping("/{token}/qr")
    public ResponseEntity<byte[]> getPublicInvoiceQr(
            @PathVariable String token,
            HttpServletRequest request
    ) {
        String baseUrl = getBaseUrl(request);
        byte[] qrBytes = posService.getPublicInvoiceQr(token, baseUrl);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, MediaType.IMAGE_PNG_VALUE)
                .body(qrBytes);
    }

    private String getBaseUrl(HttpServletRequest request) {
        String scheme = request.getScheme();
        String serverName = request.getServerName();
        int serverPort = request.getServerPort();
        if ((scheme.equals("http") && serverPort == 80) || (scheme.equals("https") && serverPort == 443)) {
            return scheme + "://" + serverName;
        }
        return scheme + "://" + serverName + ":" + serverPort;
    }
}
