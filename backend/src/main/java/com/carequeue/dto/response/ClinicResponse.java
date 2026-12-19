package com.carequeue.dto.response;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ClinicResponse {
    private Short id;
    private String name;
    private String address;
    private String contactNumber;
    private String email;
    private String timezone;
    private String workingHoursJson;
    private Integer slotHoldDurationMinutes;
    private Integer earlyCheckInMinutes;
    private Integer lateCheckInGraceMinutes;
    private Integer defaultMaxWalkInsPerDay;
    private Boolean onlinePaymentEnabled;
    private Boolean payAtClinicEnabled;
    private Integer cancellationCutoffHours;
    private Integer walkInAgingThresholdMinutes;
    private Instant updatedAt;
}
