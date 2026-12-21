package com.carequeue.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ClinicUpdateRequest(
        @NotBlank(message = "Clinic name is required")
        @Size(max = 150, message = "Clinic name must be at most 150 characters")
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

        @NotBlank(message = "Timezone is required")
        @Size(max = 64, message = "Timezone must be at most 64 characters")
        String timezone,

        @NotBlank(message = "Working hours JSON is required")
        String workingHoursJson,

        @NotNull(message = "Slot hold duration is required")
        @Min(value = 1, message = "Slot hold duration must be at least 1 minute")
        @Max(value = 120, message = "Slot hold duration must be at most 120 minutes")
        Integer slotHoldDurationMinutes,

        @NotNull(message = "Early check-in window is required")
        @Min(value = 0, message = "Early check-in minutes cannot be negative")
        @Max(value = 240, message = "Early check-in minutes must be at most 240")
        Integer earlyCheckInMinutes,

        @NotNull(message = "Late check-in grace is required")
        @Min(value = 0, message = "Late check-in grace cannot be negative")
        @Max(value = 240, message = "Late check-in grace must be at most 240")
        Integer lateCheckInGraceMinutes,

        @NotNull(message = "Default max walk-ins per day is required")
        @Min(value = 0, message = "Default max walk-ins cannot be negative")
        @Max(value = 500, message = "Default max walk-ins must be at most 500")
        Integer defaultMaxWalkInsPerDay,

        @NotNull(message = "Online payment flag is required")
        Boolean onlinePaymentEnabled,

        @NotNull(message = "Pay-at-clinic flag is required")
        Boolean payAtClinicEnabled,

        @NotNull(message = "Cancellation cutoff hours is required")
        @Min(value = 0, message = "Cancellation cutoff hours cannot be negative")
        @Max(value = 168, message = "Cancellation cutoff hours must be at most 168")
        Integer cancellationCutoffHours,

        @NotNull(message = "Walk-in aging threshold is required")
        @Min(value = 5, message = "Walk-in aging threshold must be at least 5 minutes")
        @Max(value = 240, message = "Walk-in aging threshold must be at most 240 minutes")
        Integer walkInAgingThresholdMinutes
) {}
