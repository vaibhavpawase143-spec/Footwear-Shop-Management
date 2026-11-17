package com.footwear.saas.modules.gst.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.auth.security.UserPrincipal;
import com.footwear.saas.modules.gst.dto.CreateCreditDebitNoteRequestDto;
import com.footwear.saas.modules.gst.dto.GstCreditDebitNoteDto;
import com.footwear.saas.modules.gst.service.GstCreditDebitNoteService;
import com.footwear.saas.multitenancy.TenantContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

@RestController
@RequestMapping("/api/v1/gst/notes")
@RequiredArgsConstructor
public class GstCreditDebitNoteController {

    private final GstCreditDebitNoteService noteService;

    @PostMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<GstCreditDebitNoteDto>> createNote(
            @Valid @RequestBody CreateCreditDebitNoteRequestDto request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        String performedBy = resolveUsername(principal);
        GstCreditDebitNoteDto created = noteService.createNote(tenantId, request, performedBy);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Credit/Debit Note generated successfully", created));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<GstCreditDebitNoteDto>>> getNotes(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        List<GstCreditDebitNoteDto> list = noteService.getNotes(
                tenantId,
                startDate != null ? startDate.atStartOfDay().toInstant(ZoneOffset.UTC) : null,
                endDate != null ? endDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC) : null
        );
        return ResponseEntity.ok(ApiResponse.ok("Credit/Debit Notes retrieved successfully", list));
    }

    @GetMapping("/{noteId}")
    @PreAuthorize("hasAnyRole('SHOP_OWNER', 'STAFF', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<GstCreditDebitNoteDto>> getNoteById(
            @PathVariable Long noteId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        String tenantId = resolveTenantId(principal);
        return noteService.getNoteById(tenantId, noteId)
                .map(note -> ResponseEntity.ok(ApiResponse.ok("Note retrieved", note)))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiResponse.error("Credit/Debit Note not found")));
    }

    private String resolveTenantId(UserPrincipal principal) {
        if (principal != null && principal.getTenantId() != null) {
            return principal.getTenantId();
        }
        String ctx = TenantContext.getTenantId();
        if (ctx != null && !ctx.isBlank()) {
            return ctx;
        }
        throw new IllegalStateException("Tenant ID not found in security context");
    }

    private String resolveUsername(UserPrincipal principal) {
        if (principal != null && principal.getUsername() != null) {
            return principal.getUsername();
        }
        return "SYSTEM";
    }
}
