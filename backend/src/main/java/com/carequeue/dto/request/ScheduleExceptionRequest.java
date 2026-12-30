package com.carequeue.dto.request;

import com.carequeue.entity.ScheduleExceptionType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalTime;

public record ScheduleExceptionRequest(
        @NotNull(message = "Exception date is required")
        LocalDate exceptionDate,

        LocalTime startTime,

        LocalTime endTime,

        @NotNull(message = "Exception type is required")
        ScheduleExceptionType exceptionType,

        @Size(max = 500, message = "Reason must be at most 500 characters")
        String reason
) {}
