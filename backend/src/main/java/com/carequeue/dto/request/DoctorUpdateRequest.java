package com.carequeue.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

public record DoctorUpdateRequest(
        @NotNull(message = "Specialty ID is required")
        UUID specialtyId,

        @Size(max = 150, message = "Qualification must be at most 150 characters")
        String qualification,

        @NotNull(message = "Consultation duration is required")
        @Min(value = 5, message = "Consultation duration must be at least 5 minutes")
        @Max(value = 120, message = "Consultation duration must be at most 120 minutes")
        Integer consultationDurationMinutes,

        @NotNull(message = "Consultation fee is required")
        @DecimalMin(value = "0.00", message = "Consultation fee cannot be negative")
        BigDecimal consultationFee,

        @NotNull(message = "Default daily walk-in limit is required")
        @Min(value = 0, message = "Default daily walk-in limit cannot be negative")
        Integer defaultDailyWalkInLimit
) {}
