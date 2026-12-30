package com.carequeue.dto.response;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

public record AvailableSlotsResponse(
        UUID doctorId,
        LocalDate date,
        String timezone,
        int consultationDurationMinutes,
        boolean holiday,
        boolean onLeave,
        List<SlotItem> slots
) {
    public record SlotItem(LocalTime startTime, LocalTime endTime) {}
}
