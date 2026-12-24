package com.carequeue.dto.request;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Partial update request for the singleton clinic configuration (Gap G2).
 * Only non-null fields are validated and merged.
 */
public record ClinicPatchRequest(
        @JsonAlias("clinicName")
        @Size(min = 1, max = 150, message = "Clinic name must be between 1 and 150 characters")
        String name,

        @Size(max = 500, message = "Address must be at most 500 characters")
        String address,

        @Pattern(
                regexp = "^\\+?[1-9][0-9]{6,14}$",
                message = "Contact number must be a valid international or local number (7-15 digits)"
        )
        @Size(max = 30, message = "Contact number must be at most 30 characters")
        String contactNumber,

        @Email(message = "Email must be valid")
        @Size(max = 255, message = "Email must be at most 255 characters")
        String email,

        @Size(min = 1, max = 64, message = "Timezone must be between 1 and 64 characters")
        String timezone,

        String workingHoursJson,

        @Min(value = 1, message = "Slot hold duration must be at least 1 minute")
        @Max(value = 120, message = "Slot hold duration must be at most 120 minutes")
        Integer slotHoldDurationMinutes,

        @Min(value = 0, message = "Early check-in minutes cannot be negative")
        @Max(value = 240, message = "Early check-in minutes must be at most 240")
        Integer earlyCheckInMinutes,

        @Min(value = 0, message = "Late check-in grace cannot be negative")
        @Max(value = 240, message = "Late check-in grace must be at most 240")
        Integer lateCheckInGraceMinutes,

        @Min(value = 0, message = "Default max walk-ins cannot be negative")
        @Max(value = 500, message = "Default max walk-ins must be at most 500")
        Integer defaultMaxWalkInsPerDay,

        Boolean onlinePaymentEnabled,

        Boolean payAtClinicEnabled,

        @Min(value = 0, message = "Cancellation cutoff hours cannot be negative")
        @Max(value = 168, message = "Cancellation cutoff hours must be at most 168")
        Integer cancellationCutoffHours,

        @Min(value = 5, message = "Walk-in aging threshold must be at least 5 minutes")
        @Max(value = 240, message = "Walk-in aging threshold must be at most 240 minutes")
        Integer walkInAgingThresholdMinutes
) {}
