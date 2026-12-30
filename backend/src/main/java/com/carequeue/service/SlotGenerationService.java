package com.carequeue.service;

import com.carequeue.common.ClockProvider;
import com.carequeue.dto.response.AvailableSlotsResponse;
import com.carequeue.dto.response.AvailableSlotsResponse.SlotItem;
import com.carequeue.entity.Clinic;
import com.carequeue.entity.Doctor;
import com.carequeue.entity.DoctorSchedule;
import com.carequeue.entity.DoctorScheduleBreak;
import com.carequeue.entity.ScheduleException;
import com.carequeue.entity.ScheduleExceptionType;
import com.carequeue.exception.ResourceNotFoundException;
import com.carequeue.repository.ClinicHolidayRepository;
import com.carequeue.repository.ClinicRepository;
import com.carequeue.repository.DoctorRepository;
import com.carequeue.repository.DoctorScheduleRepository;
import com.carequeue.repository.ScheduleExceptionRepository;
import com.carequeue.service.DoctorBookingConflictChecker.TimeWindow;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dynamically calculates bookable time slots for a doctor on a given date in the clinic's IANA timezone.
 */
@Service
@RequiredArgsConstructor
public class SlotGenerationService {

    private static final String DEFAULT_TIMEZONE = "Asia/Kolkata";
    private static final int DEFAULT_DURATION_MINUTES = 15;

    private final DoctorRepository doctorRepository;
    private final ClinicRepository clinicRepository;
    private final DoctorScheduleRepository scheduleRepository;
    private final ScheduleExceptionRepository exceptionRepository;
    private final ClinicHolidayRepository holidayRepository;
    private final DoctorBookingConflictChecker bookingConflictChecker;
    private final ClockProvider clockProvider;

    @Transactional(readOnly = true)
    public AvailableSlotsResponse getAvailableSlots(UUID doctorId, LocalDate date) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));

        String timezoneId = clinicRepository.findById((short) 1)
                .map(Clinic::getTimezone)
                .filter(tz -> tz != null && !tz.isBlank())
                .orElse(DEFAULT_TIMEZONE);
        ZoneId clinicZone = ZoneId.of(timezoneId);

        int durationMinutes = doctor.getConsultationDurationMinutes() != null
                ? doctor.getConsultationDurationMinutes()
                : DEFAULT_DURATION_MINUTES;

        LocalDate today = clockProvider.today(clinicZone);
        LocalTime nowTime = clockProvider.instant().atZone(clinicZone).toLocalTime();

        boolean isHoliday = holidayRepository.existsByHolidayDate(date);
        List<ScheduleException> exceptions = exceptionRepository.findAllByDoctorIdAndExceptionDate(doctorId, date);

        List<TimeWindow> modifiedWindows = new ArrayList<>();
        List<TimeWindow> extraWindows = new ArrayList<>();
        List<TimeWindow> leaveWindows = new ArrayList<>();
        boolean fullDayLeave = false;

        for (ScheduleException ex : exceptions) {
            if (ex.getExceptionType() == ScheduleExceptionType.MODIFIED_HOURS
                    && ex.getStartTime() != null && ex.getEndTime() != null) {
                modifiedWindows.add(new TimeWindow(ex.getStartTime(), ex.getEndTime()));
            } else if (ex.getExceptionType() == ScheduleExceptionType.EXTRA_SESSION
                    && ex.getStartTime() != null && ex.getEndTime() != null) {
                extraWindows.add(new TimeWindow(ex.getStartTime(), ex.getEndTime()));
            } else if (ex.getExceptionType() == ScheduleExceptionType.LEAVE) {
                if (ex.getStartTime() == null || ex.getEndTime() == null) {
                    fullDayLeave = true;
                } else {
                    leaveWindows.add(new TimeWindow(ex.getStartTime(), ex.getEndTime()));
                }
            }
        }

        if (!Boolean.TRUE.equals(doctor.getActive()) || fullDayLeave || date.isBefore(today)) {
            return new AvailableSlotsResponse(
                    doctorId,
                    date,
                    timezoneId,
                    durationMinutes,
                    isHoliday,
                    fullDayLeave,
                    List.of()
            );
        }

        List<TimeWindow> workingWindows = new ArrayList<>();
        if (!isHoliday) {
            if (!modifiedWindows.isEmpty()) {
                workingWindows.addAll(modifiedWindows);
            } else {
                short dayOfWeek = (short) date.getDayOfWeek().getValue();
                List<DoctorSchedule> schedules = scheduleRepository
                        .findAllByDoctorIdAndDayOfWeekAndActiveTrue(doctorId, dayOfWeek).stream()
                        .filter(s -> !s.getEffectiveFrom().isAfter(date)
                                && (s.getEffectiveUntil() == null || !s.getEffectiveUntil().isBefore(date)))
                        .toList();

                for (DoctorSchedule schedule : schedules) {
                    List<TimeWindow> base = List.of(new TimeWindow(schedule.getStartTime(), schedule.getEndTime()));
                    List<TimeWindow> breaks = schedule.getBreaks().stream()
                            .map(b -> new TimeWindow(b.getBreakStartTime(), b.getBreakEndTime()))
                            .toList();
                    workingWindows.addAll(subtractWindows(base, breaks));
                }
            }
        }

        // EXTRA_SESSION overrides holidays and adds extra working capacity
        workingWindows.addAll(extraWindows);
        workingWindows = mergeWindows(workingWindows);

        if (!leaveWindows.isEmpty()) {
            workingWindows = subtractWindows(workingWindows, leaveWindows);
        }

        List<TimeWindow> bookedWindows = bookingConflictChecker.findBookedWindows(doctorId, date);
        if (!bookedWindows.isEmpty()) {
            workingWindows = subtractWindows(workingWindows, bookedWindows);
        }

        List<SlotItem> slots = sliceIntoSlots(workingWindows, durationMinutes, date, today, nowTime);
        return new AvailableSlotsResponse(
                doctorId,
                date,
                timezoneId,
                durationMinutes,
                isHoliday,
                false,
                slots
        );
    }

    private List<TimeWindow> mergeWindows(List<TimeWindow> windows) {
        if (windows.size() <= 1) {
            return new ArrayList<>(windows);
        }
        List<TimeWindow> sorted = new ArrayList<>(windows);
        sorted.sort(Comparator.comparing(TimeWindow::startTime).thenComparing(TimeWindow::endTime));

        List<TimeWindow> merged = new ArrayList<>();
        TimeWindow current = sorted.get(0);
        for (int i = 1; i < sorted.size(); i++) {
            TimeWindow next = sorted.get(i);
            if (!next.startTime().isAfter(current.endTime())) {
                LocalTime newEnd = next.endTime().isAfter(current.endTime()) ? next.endTime() : current.endTime();
                current = new TimeWindow(current.startTime(), newEnd);
            } else {
                merged.add(current);
                current = next;
            }
        }
        merged.add(current);
        return merged;
    }

    private List<TimeWindow> subtractWindows(List<TimeWindow> base, List<TimeWindow> removals) {
        List<TimeWindow> current = new ArrayList<>(base);
        for (TimeWindow removal : removals) {
            List<TimeWindow> next = new ArrayList<>();
            for (TimeWindow window : current) {
                boolean overlaps = window.startTime().isBefore(removal.endTime())
                        && removal.startTime().isBefore(window.endTime());
                if (!overlaps) {
                    next.add(window);
                    continue;
                }
                if (window.startTime().isBefore(removal.startTime())) {
                    next.add(new TimeWindow(window.startTime(), removal.startTime()));
                }
                if (removal.endTime().isBefore(window.endTime())) {
                    next.add(new TimeWindow(removal.endTime(), window.endTime()));
                }
            }
            current = next;
        }
        current.sort(Comparator.comparing(TimeWindow::startTime));
        return current;
    }

    private List<SlotItem> sliceIntoSlots(
            List<TimeWindow> windows,
            int durationMinutes,
            LocalDate date,
            LocalDate today,
            LocalTime nowTime
    ) {
        List<SlotItem> slots = new ArrayList<>();
        boolean isToday = date.equals(today);

        for (TimeWindow window : windows) {
            LocalTime cursor = window.startTime();
            while (!cursor.plusMinutes(durationMinutes).isAfter(window.endTime())) {
                LocalTime slotEnd = cursor.plusMinutes(durationMinutes);
                if (!isToday || !cursor.isBefore(nowTime)) {
                    slots.add(new SlotItem(cursor, slotEnd));
                }
                cursor = slotEnd;
            }
        }
        return slots;
    }
}
