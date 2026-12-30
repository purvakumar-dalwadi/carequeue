package com.carequeue.dto.response;

import java.time.LocalTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ScheduleBreakResponse {
    private UUID id;
    private LocalTime breakStartTime;
    private LocalTime breakEndTime;
    private String label;
}
