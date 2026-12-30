package com.carequeue.controller;

import com.carequeue.dto.request.DoctorScheduleRequest;
import com.carequeue.dto.request.ScheduleBreakRequest;
import com.carequeue.dto.response.DoctorScheduleResponse;
import com.carequeue.dto.response.ScheduleBreakResponse;
import com.carequeue.service.DoctorScheduleService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/doctors/{doctorId}/schedules")
@RequiredArgsConstructor
@Tag(name = "Doctor Schedules", description = "Recurring weekly doctor schedules and nested break windows")
@SecurityRequirement(name = "bearerAuth")
public class DoctorScheduleController {

    private final DoctorScheduleService scheduleService;

    @GetMapping
    @Operation(summary = "List recurring weekly schedules for a doctor (Authenticated)")
    public ResponseEntity<List<DoctorScheduleResponse>> listSchedules(@PathVariable UUID doctorId) {
        return ResponseEntity.ok(scheduleService.listByDoctor(doctorId));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Create a recurring weekly schedule for a doctor (ADMIN only)")
    public ResponseEntity<DoctorScheduleResponse> createSchedule(
            @PathVariable UUID doctorId,
            @Valid @RequestBody DoctorScheduleRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(scheduleService.createSchedule(doctorId, request));
    }

    @PutMapping("/{scheduleId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update a recurring weekly schedule (ADMIN only)")
    public ResponseEntity<DoctorScheduleResponse> updateSchedule(
            @PathVariable UUID doctorId,
            @PathVariable UUID scheduleId,
            @Valid @RequestBody DoctorScheduleRequest request
    ) {
        return ResponseEntity.ok(scheduleService.updateSchedule(doctorId, scheduleId, request));
    }

    @DeleteMapping("/{scheduleId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Delete a recurring weekly schedule (ADMIN only)")
    public ResponseEntity<Void> deleteSchedule(
            @PathVariable UUID doctorId,
            @PathVariable UUID scheduleId
    ) {
        scheduleService.deleteSchedule(doctorId, scheduleId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{scheduleId}/breaks")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Add a break window to a schedule (ADMIN only)")
    public ResponseEntity<ScheduleBreakResponse> addBreak(
            @PathVariable UUID doctorId,
            @PathVariable UUID scheduleId,
            @Valid @RequestBody ScheduleBreakRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(scheduleService.addBreak(doctorId, scheduleId, request));
    }

    @PutMapping("/{scheduleId}/breaks/{breakId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update a break window on a schedule (ADMIN only)")
    public ResponseEntity<ScheduleBreakResponse> updateBreak(
            @PathVariable UUID doctorId,
            @PathVariable UUID scheduleId,
            @PathVariable UUID breakId,
            @Valid @RequestBody ScheduleBreakRequest request
    ) {
        return ResponseEntity.ok(scheduleService.updateBreak(doctorId, scheduleId, breakId, request));
    }

    @DeleteMapping("/{scheduleId}/breaks/{breakId}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Delete a break window from a schedule (ADMIN only)")
    public ResponseEntity<Void> deleteBreak(
            @PathVariable UUID doctorId,
            @PathVariable UUID scheduleId,
            @PathVariable UUID breakId
    ) {
        scheduleService.deleteBreak(doctorId, scheduleId, breakId);
        return ResponseEntity.noContent().build();
    }
}
