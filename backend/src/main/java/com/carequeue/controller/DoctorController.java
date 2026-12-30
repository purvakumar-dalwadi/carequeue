package com.carequeue.controller;

import com.carequeue.dto.request.DoctorCreateRequest;
import com.carequeue.dto.request.DoctorStatusRequest;
import com.carequeue.dto.request.DoctorUpdateRequest;
import com.carequeue.dto.response.DoctorResponse;
import com.carequeue.service.DoctorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/doctors")
@RequiredArgsConstructor
@Tag(name = "Doctors", description = "Doctor directory and admin profile management")
public class DoctorController {

    private final DoctorService doctorService;

    @GetMapping
    @Operation(summary = "List/search doctors with optional specialtyId, active, and search filters")
    public ResponseEntity<List<DoctorResponse>> listDoctors(
            @RequestParam(required = false) UUID specialtyId,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String search
    ) {
        return ResponseEntity.ok(doctorService.listDoctors(specialtyId, active, search));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get doctor profile by ID")
    public ResponseEntity<DoctorResponse> getDoctor(@PathVariable UUID id) {
        return ResponseEntity.ok(doctorService.getById(id));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Create a doctor profile linked to a DOCTOR user account (ADMIN only)")
    public ResponseEntity<DoctorResponse> createDoctor(@Valid @RequestBody DoctorCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(doctorService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Update doctor profile (ADMIN only)")
    public ResponseEntity<DoctorResponse> updateDoctor(
            @PathVariable UUID id,
            @Valid @RequestBody DoctorUpdateRequest request
    ) {
        return ResponseEntity.ok(doctorService.update(id, request));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Activate or deactivate a doctor profile (ADMIN only)")
    public ResponseEntity<DoctorResponse> updateDoctorStatus(
            @PathVariable UUID id,
            @Valid @RequestBody DoctorStatusRequest request
    ) {
        return ResponseEntity.ok(doctorService.updateStatus(id, request));
    }
}
