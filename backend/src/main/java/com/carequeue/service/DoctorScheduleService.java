package com.carequeue.service;

import com.carequeue.dto.request.DoctorScheduleRequest;
import com.carequeue.dto.request.ScheduleBreakRequest;
import com.carequeue.dto.response.DoctorScheduleResponse;
import com.carequeue.dto.response.ScheduleBreakResponse;
import com.carequeue.entity.Doctor;
import com.carequeue.entity.DoctorSchedule;
import com.carequeue.entity.DoctorScheduleBreak;
import com.carequeue.exception.BadRequestException;
import com.carequeue.exception.ConflictException;
import com.carequeue.exception.ResourceNotFoundException;
import com.carequeue.repository.DoctorRepository;
import com.carequeue.repository.DoctorScheduleBreakRepository;
import com.carequeue.repository.DoctorScheduleRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages recurring weekly doctor schedules and nested break windows.
 */
@Service
@RequiredArgsConstructor
public class DoctorScheduleService {

    private final DoctorRepository doctorRepository;
    private final DoctorScheduleRepository scheduleRepository;
    private final DoctorScheduleBreakRepository breakRepository;
    private final DoctorBookingConflictChecker bookingConflictChecker;
    private final ModelMapper modelMapper;

    @Transactional(readOnly = true)
    public List<DoctorScheduleResponse> listByDoctor(UUID doctorId) {
        ensureDoctorExists(doctorId);
        return scheduleRepository.findAllByDoctorIdOrderByDayOfWeekAscStartTimeAsc(doctorId).stream()
                .map(s -> modelMapper.map(s, DoctorScheduleResponse.class))
                .toList();
    }

    @Transactional
    public DoctorScheduleResponse createSchedule(UUID doctorId, DoctorScheduleRequest req) {
        Doctor doctor = findDoctorOrThrow(doctorId);
        boolean active = req.active() == null || req.active();
        validateScheduleWindow(req.startTime(), req.endTime(), req.effectiveFrom(), req.effectiveUntil());

        if (active) {
            ensureNoOverlappingActiveSchedule(doctorId, null, req.dayOfWeek(), req.startTime(), req.endTime(),
                    req.effectiveFrom(), req.effectiveUntil());
        }

        DoctorSchedule schedule = new DoctorSchedule();
        schedule.setDoctor(doctor);
        schedule.setDayOfWeek(req.dayOfWeek());
        schedule.setStartTime(req.startTime());
        schedule.setEndTime(req.endTime());
        schedule.setEffectiveFrom(req.effectiveFrom());
        schedule.setEffectiveUntil(req.effectiveUntil());
        schedule.setActive(active);

        if (req.breaks() != null && !req.breaks().isEmpty()) {
            List<DoctorScheduleBreak> builtBreaks = new ArrayList<>();
            for (ScheduleBreakRequest br : req.breaks()) {
                validateBreakWithinSchedule(br.breakStartTime(), br.breakEndTime(), req.startTime(), req.endTime());
                ensureNoOverlappingBreak(builtBreaks, null, br.breakStartTime(), br.breakEndTime());
                DoctorScheduleBreak entity = new DoctorScheduleBreak();
                entity.setSchedule(schedule);
                entity.setBreakStartTime(br.breakStartTime());
                entity.setBreakEndTime(br.breakEndTime());
                entity.setLabel(br.label() == null ? null : br.label().trim());
                builtBreaks.add(entity);
            }
            schedule.setBreaks(builtBreaks);
        }

        return modelMapper.map(scheduleRepository.save(schedule), DoctorScheduleResponse.class);
    }

    @Transactional
    public DoctorScheduleResponse updateSchedule(UUID doctorId, UUID scheduleId, DoctorScheduleRequest req) {
        DoctorSchedule schedule = findScheduleOrThrow(doctorId, scheduleId);
        boolean active = req.active() == null ? Boolean.TRUE.equals(schedule.getActive()) : req.active();
        validateScheduleWindow(req.startTime(), req.endTime(), req.effectiveFrom(), req.effectiveUntil());

        if (active) {
            ensureNoOverlappingActiveSchedule(doctorId, scheduleId, req.dayOfWeek(), req.startTime(), req.endTime(),
                    req.effectiveFrom(), req.effectiveUntil());
        }
        bookingConflictChecker.ensureNoActiveBookingsForScheduleChange(
                doctorId,
                schedule.getDayOfWeek(),
                schedule.getStartTime(),
                schedule.getEndTime(),
                schedule.getEffectiveFrom(),
                schedule.getEffectiveUntil()
        );

        if (req.breaks() == null) {
            for (DoctorScheduleBreak existingBreak : schedule.getBreaks()) {
                validateBreakWithinSchedule(
                        existingBreak.getBreakStartTime(),
                        existingBreak.getBreakEndTime(),
                        req.startTime(),
                        req.endTime()
                );
            }
        } else {
            List<DoctorScheduleBreak> replacementBreaks = new ArrayList<>();
            for (ScheduleBreakRequest br : req.breaks()) {
                validateBreakWithinSchedule(br.breakStartTime(), br.breakEndTime(), req.startTime(), req.endTime());
                ensureNoOverlappingBreak(replacementBreaks, null, br.breakStartTime(), br.breakEndTime());
                DoctorScheduleBreak entity = new DoctorScheduleBreak();
                entity.setSchedule(schedule);
                entity.setBreakStartTime(br.breakStartTime());
                entity.setBreakEndTime(br.breakEndTime());
                entity.setLabel(br.label() == null ? null : br.label().trim());
                replacementBreaks.add(entity);
            }
            schedule.getBreaks().clear();
            schedule.getBreaks().addAll(replacementBreaks);
        }

        schedule.setDayOfWeek(req.dayOfWeek());
        schedule.setStartTime(req.startTime());
        schedule.setEndTime(req.endTime());
        schedule.setEffectiveFrom(req.effectiveFrom());
        schedule.setEffectiveUntil(req.effectiveUntil());
        schedule.setActive(active);

        return modelMapper.map(scheduleRepository.save(schedule), DoctorScheduleResponse.class);
    }

    @Transactional
    public void deleteSchedule(UUID doctorId, UUID scheduleId) {
        DoctorSchedule schedule = findScheduleOrThrow(doctorId, scheduleId);
        bookingConflictChecker.ensureNoActiveBookingsForScheduleChange(
                doctorId,
                schedule.getDayOfWeek(),
                schedule.getStartTime(),
                schedule.getEndTime(),
                schedule.getEffectiveFrom(),
                schedule.getEffectiveUntil()
        );
        scheduleRepository.delete(schedule);
    }

    @Transactional
    public ScheduleBreakResponse addBreak(UUID doctorId, UUID scheduleId, ScheduleBreakRequest req) {
        DoctorSchedule schedule = findScheduleOrThrow(doctorId, scheduleId);
        validateBreakWithinSchedule(req.breakStartTime(), req.breakEndTime(), schedule.getStartTime(), schedule.getEndTime());
        ensureNoOverlappingBreak(schedule.getBreaks(), null, req.breakStartTime(), req.breakEndTime());

        DoctorScheduleBreak br = new DoctorScheduleBreak();
        br.setSchedule(schedule);
        br.setBreakStartTime(req.breakStartTime());
        br.setBreakEndTime(req.breakEndTime());
        br.setLabel(req.label() == null ? null : req.label().trim());

        DoctorScheduleBreak saved = breakRepository.save(br);
        return modelMapper.map(saved, ScheduleBreakResponse.class);
    }

    @Transactional
    public ScheduleBreakResponse updateBreak(UUID doctorId, UUID scheduleId, UUID breakId, ScheduleBreakRequest req) {
        DoctorSchedule schedule = findScheduleOrThrow(doctorId, scheduleId);
        DoctorScheduleBreak br = breakRepository.findByIdAndScheduleIdAndScheduleDoctorId(breakId, scheduleId, doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule break not found"));

        validateBreakWithinSchedule(req.breakStartTime(), req.breakEndTime(), schedule.getStartTime(), schedule.getEndTime());
        ensureNoOverlappingBreak(schedule.getBreaks(), breakId, req.breakStartTime(), req.breakEndTime());

        br.setBreakStartTime(req.breakStartTime());
        br.setBreakEndTime(req.breakEndTime());
        br.setLabel(req.label() == null ? null : req.label().trim());

        return modelMapper.map(breakRepository.save(br), ScheduleBreakResponse.class);
    }

    @Transactional
    public void deleteBreak(UUID doctorId, UUID scheduleId, UUID breakId) {
        DoctorSchedule schedule = findScheduleOrThrow(doctorId, scheduleId);
        DoctorScheduleBreak br = breakRepository.findByIdAndScheduleIdAndScheduleDoctorId(breakId, scheduleId, doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule break not found"));
        schedule.getBreaks().remove(br);
        breakRepository.delete(br);
    }

    private void ensureDoctorExists(UUID doctorId) {
        if (!doctorRepository.existsById(doctorId)) {
            throw new ResourceNotFoundException("Doctor not found");
        }
    }

    private Doctor findDoctorOrThrow(UUID doctorId) {
        return doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
    }

    private DoctorSchedule findScheduleOrThrow(UUID doctorId, UUID scheduleId) {
        return scheduleRepository.findByIdAndDoctorId(scheduleId, doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor schedule not found"));
    }

    private void validateScheduleWindow(
            LocalTime startTime,
            LocalTime endTime,
            LocalDate effectiveFrom,
            LocalDate effectiveUntil
    ) {
        if (!endTime.isAfter(startTime)) {
            throw new BadRequestException(
                    "Schedule end time must be after start time",
                    Map.of("endTime", "End time must be strictly after start time")
            );
        }
        if (effectiveUntil != null && effectiveUntil.isBefore(effectiveFrom)) {
            throw new BadRequestException(
                    "Effective until date must be on or after effective from date",
                    Map.of("effectiveUntil", "Must be on or after effectiveFrom")
            );
        }
    }

    private void ensureNoOverlappingActiveSchedule(
            UUID doctorId,
            UUID excludeScheduleId,
            Short dayOfWeek,
            LocalTime startTime,
            LocalTime endTime,
            LocalDate effectiveFrom,
            LocalDate effectiveUntil
    ) {
        List<DoctorSchedule> existing = scheduleRepository.findAllByDoctorIdAndDayOfWeekAndActiveTrue(doctorId, dayOfWeek);
        for (DoctorSchedule candidate : existing) {
            if (excludeScheduleId != null && candidate.getId().equals(excludeScheduleId)) {
                continue;
            }
            if (datesOverlap(effectiveFrom, effectiveUntil, candidate.getEffectiveFrom(), candidate.getEffectiveUntil())
                    && timesOverlap(startTime, endTime, candidate.getStartTime(), candidate.getEndTime())) {
                throw new ConflictException(
                        "Schedule overlaps with an existing active schedule",
                        Map.of("dayOfWeek", "Overlapping active schedule exists for this weekday and effective range")
                );
            }
        }
    }

    private void validateBreakWithinSchedule(
            LocalTime breakStart,
            LocalTime breakEnd,
            LocalTime scheduleStart,
            LocalTime scheduleEnd
    ) {
        if (!breakEnd.isAfter(breakStart)) {
            throw new BadRequestException(
                    "Break end time must be after break start time",
                    Map.of("breakEndTime", "Break end time must be strictly after break start time")
            );
        }
        if (breakStart.isBefore(scheduleStart) || breakEnd.isAfter(scheduleEnd)) {
            throw new BadRequestException(
                    "Break window must lie within the schedule window",
                    Map.of("breakStartTime", "Break must be within [" + scheduleStart + ", " + scheduleEnd + "]")
            );
        }
    }

    private void ensureNoOverlappingBreak(
            List<DoctorScheduleBreak> existingBreaks,
            UUID excludeBreakId,
            LocalTime breakStart,
            LocalTime breakEnd
    ) {
        for (DoctorScheduleBreak existing : existingBreaks) {
            if (excludeBreakId != null && excludeBreakId.equals(existing.getId())) {
                continue;
            }
            if (timesOverlap(breakStart, breakEnd, existing.getBreakStartTime(), existing.getBreakEndTime())) {
                throw new ConflictException(
                        "Break window overlaps with an existing break",
                        Map.of("breakStartTime", "Break overlaps with another break in this schedule")
                );
            }
        }
    }

    private boolean datesOverlap(LocalDate fromA, LocalDate untilA, LocalDate fromB, LocalDate untilB) {
        boolean aEndsBeforeB = untilA != null && untilA.isBefore(fromB);
        boolean bEndsBeforeA = untilB != null && untilB.isBefore(fromA);
        return !aEndsBeforeB && !bEndsBeforeA;
    }

    private boolean timesOverlap(LocalTime startA, LocalTime endA, LocalTime startB, LocalTime endB) {
        return startA.isBefore(endB) && startB.isBefore(endA);
    }
}
