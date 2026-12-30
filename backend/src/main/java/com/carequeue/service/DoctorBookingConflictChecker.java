package com.carequeue.service;

import com.carequeue.entity.ScheduleExceptionType;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Port for checking active appointment conflicts and reading booked windows.
 * Sprint 2 Week 4 uses a no-op default until Sprint 3 appointments (V3) land.
 */
public interface DoctorBookingConflictChecker {

    record TimeWindow(LocalTime startTime, LocalTime endTime) {}

    void ensureNoActiveBookingsForDeactivation(UUID doctorId);

    default void ensureNoActiveBookingsForScheduleException(
            UUID doctorId,
            LocalDate exceptionDate,
            LocalTime startTime,
            LocalTime endTime,
            ScheduleExceptionType exceptionType
    ) {}

    default void ensureNoActiveBookingsForScheduleChange(
            UUID doctorId,
            Short dayOfWeek,
            LocalTime oldStartTime,
            LocalTime oldEndTime,
            LocalDate effectiveFrom,
            LocalDate effectiveUntil
    ) {}

    default void ensureNoActiveBookingsForClinicHoliday(LocalDate holidayDate) {}

    default List<TimeWindow> findBookedWindows(UUID doctorId, LocalDate date) {
        return List.of();
    }
}
