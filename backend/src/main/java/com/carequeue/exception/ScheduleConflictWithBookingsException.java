package com.carequeue.exception;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import lombok.Getter;

/**
 * Raised when a schedule, exception, holiday, or doctor deactivation change conflicts with active bookings.
 * Maps to HTTP 409 SCHEDULE_CONFLICT_WITH_BOOKINGS (SRS Appendix A).
 */
@Getter
public class ScheduleConflictWithBookingsException extends RuntimeException {

    public record AffectedBooking(
            UUID appointmentId,
            LocalDate appointmentDate,
            LocalTime startTime,
            LocalTime endTime,
            String status
    ) {}

    private final List<AffectedBooking> affectedBookings;

    public ScheduleConflictWithBookingsException(String message, List<AffectedBooking> affectedBookings) {
        super(message);
        this.affectedBookings = affectedBookings == null ? List.of() : List.copyOf(affectedBookings);
    }
}
