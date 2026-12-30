package com.carequeue.dto.response;

import com.carequeue.entity.ScheduleExceptionType;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ScheduleExceptionResponse {
    private UUID id;
    private UUID doctorId;
    private LocalDate exceptionDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private ScheduleExceptionType exceptionType;
    private String reason;
}
