package com.footwear.saas.modules.license.controller;

import com.footwear.saas.common.response.ApiResponse;
import com.footwear.saas.modules.license.dto.CreateIncidentRequestDto;
import com.footwear.saas.modules.license.dto.IncidentResponseDto;
import com.footwear.saas.modules.license.dto.ResolveIncidentRequestDto;
import com.footwear.saas.modules.license.dto.SuspendLicenseRequestDto;
import com.footwear.saas.modules.license.service.CriticalIncidentService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/incidents")
@PreAuthorize("hasRole('SUPER_ADMIN')")
public class SuperAdminIncidentController {

    private final CriticalIncidentService incidentService;

    public SuperAdminIncidentController(CriticalIncidentService incidentService) {
        this.incidentService = incidentService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<IncidentResponseDto>>> listIncidents() {
        List<IncidentResponseDto> list = incidentService.listIncidents();
        return ResponseEntity.ok(ApiResponse.ok(list));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<IncidentResponseDto>> reportIncident(
            @Valid @RequestBody CreateIncidentRequestDto dto,
            Authentication authentication
    ) {
        String username = authentication != null ? authentication.getName() : "SUPER_ADMIN";
        IncidentResponseDto res = incidentService.reportIncident(dto, username);
        return ResponseEntity.ok(ApiResponse.ok(res));
    }

    @PostMapping(value = "/{id}/evidence", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<IncidentResponseDto>> uploadEvidence(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            Authentication authentication
    ) {
        String username = authentication != null ? authentication.getName() : "SUPER_ADMIN";
        IncidentResponseDto res = incidentService.uploadEvidence(id, file, username);
        return ResponseEntity.ok(ApiResponse.ok(res));
    }

    @PostMapping("/{id}/resolve")
    public ResponseEntity<ApiResponse<IncidentResponseDto>> submitResolution(
            @PathVariable Long id,
            @Valid @RequestBody ResolveIncidentRequestDto dto,
            Authentication authentication
    ) {
        String username = authentication != null ? authentication.getName() : "SUPER_ADMIN";
        IncidentResponseDto res = incidentService.submitResolution(id, dto, username);
        return ResponseEntity.ok(ApiResponse.ok(res));
    }

    @PostMapping("/{id}/approve")
    public ResponseEntity<ApiResponse<IncidentResponseDto>> approveResolution(
            @PathVariable Long id,
            Authentication authentication
    ) {
        String username = authentication != null ? authentication.getName() : "SUPER_ADMIN";
        IncidentResponseDto res = incidentService.approveResolution(id, username);
        return ResponseEntity.ok(ApiResponse.ok(res));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<IncidentResponseDto>> rejectResolution(
            @PathVariable Long id,
            @Valid @RequestBody SuspendLicenseRequestDto dto,
            Authentication authentication
    ) {
        String username = authentication != null ? authentication.getName() : "SUPER_ADMIN";
        IncidentResponseDto res = incidentService.rejectResolution(id, dto.getReason(), username);
        return ResponseEntity.ok(ApiResponse.ok(res));
    }
}

