package com.carequeue.dto.response;

import java.time.LocalDate;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ClinicHolidayResponse {
    private UUID id;
    private LocalDate holidayDate;
    private String description;
}
