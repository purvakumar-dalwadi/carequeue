package com.carequeue.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalTime;

public record ScheduleBreakRequest(
        @NotNull(message = "Break start time is required")
        LocalTime breakStartTime,

        @NotNull(message = "Break end time is required")
        LocalTime breakEndTime,

        @Size(max = 80, message = "Break label must be at most 80 characters")
        String label
) {}
