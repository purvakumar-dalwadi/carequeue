package com.carequeue.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DoctorResponse {
    private UUID id;
    private UUID userId;
    private String fullName;
    private String email;
    private UUID specialtyId;
    private String specialtyName;
    private String qualification;
    private Integer consultationDurationMinutes;
    private BigDecimal consultationFee;
    private Integer defaultDailyWalkInLimit;
    private Boolean active;
    private Instant createdAt;
}
