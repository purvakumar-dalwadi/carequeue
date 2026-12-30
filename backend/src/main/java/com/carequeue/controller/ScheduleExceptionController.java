package com.carequeue.controller;

import com.carequeue.dto.request.ScheduleExceptionRequest;
import com.carequeue.dto.response.ScheduleExceptionResponse;
import com.carequeue.entity.ScheduleExceptionType;
import com.carequeue.service.ScheduleExceptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/doctors/{doctorId}/schedule-exceptions")
@RequiredArgsConstructor
@Tag(name = "Schedule Exceptions", description = "Doctor schedule exceptions (LEAVE, MODIFIED_HOURS, EXTRA_SESSION)")
@SecurityRequirement(name = "bearerAuth")
public class ScheduleExceptionController {

    private final ScheduleExceptionService exceptionService;

    @GetMapping
    @Operation(summary = "List schedule exceptions for a doctor with optional date range and type filters")
    public ResponseEntity<List<ScheduleExceptionResponse>> listExceptions(
            @PathVariable UUID doctorId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) ScheduleExceptionType exceptionType
    ) {
        return ResponseEntity.ok(exceptionService.listByDoctor(doctorId, fromDate, toDate, exceptionType));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Create a schedule exception for a doctor (ADMIN only)")
    public ResponseEntity<ScheduleExceptionResponse> createException(
            @PathVariable UUID doctorId,
            @Valid @RequestBody ScheduleExceptionRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(exceptionService.createException(doctorId, request));
    }

    @PutMapping("/{exceptionId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update a schedule exception (ADMIN only)")
    public ResponseEntity<ScheduleExceptionResponse> updateException(
            @PathVariable UUID doctorId,
            @PathVariable UUID exceptionId,
            @Valid @RequestBody ScheduleExceptionRequest request
    ) {
        return ResponseEntity.ok(exceptionService.updateException(doctorId, exceptionId, request));
    }

    @DeleteMapping("/{exceptionId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Delete a schedule exception (ADMIN only)")
    public ResponseEntity<Void> deleteException(
            @PathVariable UUID doctorId,
            @PathVariable UUID exceptionId
    ) {
        exceptionService.deleteException(doctorId, exceptionId);
        return ResponseEntity.noContent().build();
    }
}
