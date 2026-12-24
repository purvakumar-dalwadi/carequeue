package com.carequeue.controller;

import com.carequeue.dto.request.ClinicPatchRequest;
import com.carequeue.dto.request.ClinicUpdateRequest;
import com.carequeue.dto.response.ClinicResponse;
import com.carequeue.service.ClinicService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/clinic")
@RequiredArgsConstructor
@Tag(name = "Clinic Configuration", description = "Singleton clinic configuration read and admin update endpoints")
public class ClinicController {
    private final ClinicService clinicService;

    @GetMapping
    @Operation(summary = "Get singleton clinic configuration")
    public ResponseEntity<ClinicResponse> getClinic() {
        return ResponseEntity.ok(clinicService.getSingleton());
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Full update of singleton clinic configuration (ADMIN only)")
    public ResponseEntity<ClinicResponse> updateClinic(@Valid @RequestBody ClinicUpdateRequest request) {
        return ResponseEntity.ok(clinicService.updateSingleton(request));
    }

    @PatchMapping
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Partial update of singleton clinic configuration (ADMIN only)")
    public ResponseEntity<ClinicResponse> patchClinic(@Valid @RequestBody ClinicPatchRequest request) {
        return ResponseEntity.ok(clinicService.patchSingleton(request));
    }
}
