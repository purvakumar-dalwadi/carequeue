package com.carequeue.controller;

import com.carequeue.dto.request.ClinicHolidayRequest;
import com.carequeue.dto.response.ClinicHolidayResponse;
import com.carequeue.service.ClinicHolidayService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/clinic/holidays")
@RequiredArgsConstructor
@Tag(name = "Clinic Holidays", description = "Clinic-wide holiday calendar read and admin management")
public class ClinicHolidayController {

    private final ClinicHolidayService clinicHolidayService;

    @GetMapping
    @Operation(summary = "List all clinic holidays")
    public ResponseEntity<List<ClinicHolidayResponse>> listHolidays() {
        return ResponseEntity.ok(clinicHolidayService.listAll());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Create a clinic holiday (ADMIN only)")
    public ResponseEntity<ClinicHolidayResponse> createHoliday(@Valid @RequestBody ClinicHolidayRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(clinicHolidayService.create(request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @SecurityRequirement(name = "bearerAuth")
    @Operation(summary = "Delete a clinic holiday (ADMIN only)")
    public ResponseEntity<Void> deleteHoliday(@PathVariable UUID id) {
        clinicHolidayService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
