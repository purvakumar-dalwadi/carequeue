package com.carequeue.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.carequeue.common.ClockProvider;
import com.carequeue.dto.response.AvailableSlotsResponse;
import com.carequeue.entity.Clinic;
import com.carequeue.entity.Doctor;
import com.carequeue.entity.DoctorSchedule;
import com.carequeue.entity.DoctorScheduleBreak;
import com.carequeue.entity.ScheduleException;
import com.carequeue.entity.ScheduleExceptionType;
import com.carequeue.repository.ClinicHolidayRepository;
import com.carequeue.repository.ClinicRepository;
import com.carequeue.repository.DoctorRepository;
import com.carequeue.repository.DoctorScheduleRepository;
import com.carequeue.repository.ScheduleExceptionRepository;
import com.carequeue.service.DoctorBookingConflictChecker.TimeWindow;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class SlotGenerationServiceTest {

    @Mock private DoctorRepository doctorRepository;
    @Mock private ClinicRepository clinicRepository;
    @Mock private DoctorScheduleRepository scheduleRepository;
    @Mock private ScheduleExceptionRepository exceptionRepository;
    @Mock private ClinicHolidayRepository holidayRepository;
    @Mock private DoctorBookingConflictChecker conflictChecker;

    private SlotGenerationService slotService;
    private UUID doctorId;
    private Doctor doctor;

    @BeforeEach
    void setUp() {
        // Fixed clock: 2027-01-04 03:00 UTC = 2027-01-04 08:30 IST (Asia/Kolkata)
        ClockProvider clockProvider = new ClockProvider(Clock.fixed(Instant.parse("2027-01-04T03:00:00Z"), ZoneOffset.UTC));
        slotService = new SlotGenerationService(
                doctorRepository,
                clinicRepository,
                scheduleRepository,
                exceptionRepository,
                holidayRepository,
                conflictChecker,
                clockProvider
        );

        doctorId = UUID.randomUUID();
        doctor = new Doctor();
        ReflectionTestUtils.setField(doctor, "id", doctorId);
        doctor.setActive(true);
        doctor.setConsultationDurationMinutes(30);

        Clinic clinic = new Clinic();
        clinic.setId((short) 1);
        clinic.setTimezone("Asia/Kolkata");

        when(doctorRepository.findById(doctorId)).thenReturn(Optional.of(doctor));
        when(clinicRepository.findById((short) 1)).thenReturn(Optional.of(clinic));
    }

    @Test
    void subtractsBreaksPartialLeaveAndBookedWindows() {
        LocalDate date = LocalDate.of(2027, 1, 11); // Monday (day 1)

        DoctorScheduleBreak lunch = new DoctorScheduleBreak();
        lunch.setBreakStartTime(LocalTime.of(10, 0));
        lunch.setBreakEndTime(LocalTime.of(10, 30));

        DoctorSchedule schedule = new DoctorSchedule();
        schedule.setDayOfWeek((short) 1);
        schedule.setStartTime(LocalTime.of(9, 0));
        schedule.setEndTime(LocalTime.of(12, 0));
        schedule.setEffectiveFrom(LocalDate.of(2027, 1, 1));
        schedule.setActive(true);
        schedule.setBreaks(List.of(lunch));

        ScheduleException partialLeave = new ScheduleException();
        partialLeave.setExceptionType(ScheduleExceptionType.LEAVE);
        partialLeave.setStartTime(LocalTime.of(11, 30));
        partialLeave.setEndTime(LocalTime.of(12, 0));

        when(holidayRepository.existsByHolidayDate(date)).thenReturn(false);
        when(scheduleRepository.findAllByDoctorIdAndDayOfWeekAndActiveTrue(doctorId, (short) 1))
                .thenReturn(List.of(schedule));
        when(exceptionRepository.findAllByDoctorIdAndExceptionDate(doctorId, date))
                .thenReturn(List.of(partialLeave));
        when(conflictChecker.findBookedWindows(doctorId, date))
                .thenReturn(List.of(new TimeWindow(LocalTime.of(9, 30), LocalTime.of(10, 0))));

        AvailableSlotsResponse res = slotService.getAvailableSlots(doctorId, date);
        assertFalse(res.holiday());
        assertFalse(res.onLeave());
        assertEquals(3, res.slots().size());
        assertEquals(LocalTime.of(9, 0), res.slots().get(0).startTime());
        assertEquals(LocalTime.of(10, 30), res.slots().get(1).startTime());
        assertEquals(LocalTime.of(11, 0), res.slots().get(2).startTime());
    }

    @Test
    void holidayBlocksNormalSlotsUnlessOverriddenByExtraSession() {
        LocalDate holiday = LocalDate.of(2027, 1, 26);

        ScheduleException extraSession = new ScheduleException();
        extraSession.setExceptionType(ScheduleExceptionType.EXTRA_SESSION);
        extraSession.setStartTime(LocalTime.of(10, 0));
        extraSession.setEndTime(LocalTime.of(11, 0));

        when(holidayRepository.existsByHolidayDate(holiday)).thenReturn(true);
        when(exceptionRepository.findAllByDoctorIdAndExceptionDate(doctorId, holiday))
                .thenReturn(List.of(extraSession));
        when(conflictChecker.findBookedWindows(doctorId, holiday)).thenReturn(List.of());

        AvailableSlotsResponse res = slotService.getAvailableSlots(doctorId, holiday);
        assertTrue(res.holiday());
        assertEquals(2, res.slots().size());
        assertEquals(LocalTime.of(10, 0), res.slots().get(0).startTime());
        assertEquals(LocalTime.of(10, 30), res.slots().get(1).startTime());
    }

    @Test
    void fullDayLeaveReturnsEmptySlots() {
        LocalDate date = LocalDate.of(2027, 1, 12);
        ScheduleException fullLeave = new ScheduleException();
        fullLeave.setExceptionType(ScheduleExceptionType.LEAVE);

        when(holidayRepository.existsByHolidayDate(date)).thenReturn(false);
        when(exceptionRepository.findAllByDoctorIdAndExceptionDate(doctorId, date))
                .thenReturn(List.of(fullLeave));

        AvailableSlotsResponse res = slotService.getAvailableSlots(doctorId, date);
        assertTrue(res.onLeave());
        assertTrue(res.slots().isEmpty());
    }
}
