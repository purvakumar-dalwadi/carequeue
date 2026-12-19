package com.carequeue.controller;

import com.carequeue.dto.request.ClinicUpdateRequest;
import com.carequeue.dto.response.ClinicResponse;
import com.carequeue.service.ClinicService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/clinic")
@RequiredArgsConstructor
public class ClinicController {
    private final ClinicService clinicService;

    @GetMapping
    public ResponseEntity<ClinicResponse> getClinic() {
        return ResponseEntity.ok(clinicService.getSingleton());
    }

    @PutMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ClinicResponse> updateClinic(@Valid @RequestBody ClinicUpdateRequest request) {
        return ResponseEntity.ok(clinicService.updateSingleton(request));
    }
}
