package com.carequeue.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record ClinicHolidayRequest(
        @NotNull(message = "Holiday date is required")
        LocalDate holidayDate,

        @NotBlank(message = "Holiday description is required")
        @Size(max = 200, message = "Holiday description must be at most 200 characters")
        String description
) {}
