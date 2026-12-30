package com.carequeue.controller;

import com.carequeue.dto.response.AvailableSlotsResponse;
import com.carequeue.service.SlotGenerationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/doctors/{doctorId}/slots")
@RequiredArgsConstructor
@Tag(name = "Doctor Slots", description = "Dynamic slot availability calculation in clinic timezone")
public class DoctorSlotController {

    private final SlotGenerationService slotGenerationService;

    @GetMapping
    @Operation(summary = "Get available consultation slots for a doctor on a given date (Public / Authenticated)")
    public ResponseEntity<AvailableSlotsResponse> getAvailableSlots(
            @PathVariable UUID doctorId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ResponseEntity.ok(slotGenerationService.getAvailableSlots(doctorId, date));
    }
}
