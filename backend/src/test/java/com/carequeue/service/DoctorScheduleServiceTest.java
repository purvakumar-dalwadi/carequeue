package com.carequeue.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.carequeue.config.ModelMapperConfig;
import com.carequeue.dto.request.DoctorScheduleRequest;
import com.carequeue.dto.request.ScheduleBreakRequest;
import com.carequeue.dto.response.DoctorScheduleResponse;
import com.carequeue.entity.Doctor;
import com.carequeue.entity.DoctorSchedule;
import com.carequeue.entity.DoctorScheduleBreak;
import com.carequeue.exception.BadRequestException;
import com.carequeue.exception.ConflictException;
import com.carequeue.repository.DoctorRepository;
import com.carequeue.repository.DoctorScheduleBreakRepository;
import com.carequeue.repository.DoctorScheduleRepository;
import java.time.LocalDate;
import java.time.LocalTime;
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
class DoctorScheduleServiceTest {

    @Mock private DoctorRepository doctorRepository;
    @Mock private DoctorScheduleRepository scheduleRepository;
    @Mock private DoctorScheduleBreakRepository breakRepository;
    @Mock private DoctorBookingConflictChecker bookingConflictChecker;

    private DoctorScheduleService scheduleService;

    @BeforeEach
    void setUp() {
        scheduleService = new DoctorScheduleService(
                doctorRepository,
                scheduleRepository,
                breakRepository,
                bookingConflictChecker,
                new ModelMapperConfig().modelMapper()
        );
    }

    @Test
    void createScheduleRejectsOverlappingActiveSchedule() {
        UUID doctorId = UUID.randomUUID();
        Doctor doctor = new Doctor();
        ReflectionTestUtils.setField(doctor, "id", doctorId);

        DoctorSchedule existing = new DoctorSchedule();
        ReflectionTestUtils.setField(existing, "id", UUID.randomUUID());
        existing.setDoctor(doctor);
        existing.setDayOfWeek((short) 1);
        existing.setStartTime(LocalTime.of(9, 0));
        existing.setEndTime(LocalTime.of(13, 0));
        existing.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        existing.setEffectiveUntil(null);
        existing.setActive(true);

        when(doctorRepository.findById(doctorId)).thenReturn(Optional.of(doctor));
        when(scheduleRepository.findAllByDoctorIdAndDayOfWeekAndActiveTrue(doctorId, (short) 1))
                .thenReturn(List.of(existing));

        assertThrows(ConflictException.class, () -> scheduleService.createSchedule(
                doctorId,
                new DoctorScheduleRequest(
                        (short) 1,
                        LocalTime.of(12, 0),
                        LocalTime.of(16, 0),
                        LocalDate.of(2026, 6, 1),
                        null,
                        true,
                        null
                )
        ));
    }

    @Test
    void addBreakRejectsOutOfWindowAndOverlappingBreaks() {
        UUID doctorId = UUID.randomUUID();
        UUID scheduleId = UUID.randomUUID();
        Doctor doctor = new Doctor();
        ReflectionTestUtils.setField(doctor, "id", doctorId);

        DoctorScheduleBreak existingBreak = new DoctorScheduleBreak();
        ReflectionTestUtils.setField(existingBreak, "id", UUID.randomUUID());
        existingBreak.setBreakStartTime(LocalTime.of(11, 0));
        existingBreak.setBreakEndTime(LocalTime.of(11, 30));

        DoctorSchedule schedule = new DoctorSchedule();
        ReflectionTestUtils.setField(schedule, "id", scheduleId);
        schedule.setDoctor(doctor);
        schedule.setStartTime(LocalTime.of(9, 0));
        schedule.setEndTime(LocalTime.of(17, 0));
        schedule.setBreaks(List.of(existingBreak));

        when(scheduleRepository.findByIdAndDoctorId(scheduleId, doctorId)).thenReturn(Optional.of(schedule));

        // Outside schedule window
        assertThrows(BadRequestException.class, () -> scheduleService.addBreak(
                doctorId, scheduleId,
                new ScheduleBreakRequest(LocalTime.of(8, 30), LocalTime.of(9, 15), "Early")
        ));

        // Overlaps existing 11:00-11:30 break
        assertThrows(ConflictException.class, () -> scheduleService.addBreak(
                doctorId, scheduleId,
                new ScheduleBreakRequest(LocalTime.of(11, 15), LocalTime.of(11, 45), "Overlap")
        ));
    }

    @Test
    void createScheduleWithValidBreaksSucceeds() {
        UUID doctorId = UUID.randomUUID();
        Doctor doctor = new Doctor();
        ReflectionTestUtils.setField(doctor, "id", doctorId);

        when(doctorRepository.findById(doctorId)).thenReturn(Optional.of(doctor));
        when(scheduleRepository.findAllByDoctorIdAndDayOfWeekAndActiveTrue(doctorId, (short) 2))
                .thenReturn(List.of());
        when(scheduleRepository.save(any(DoctorSchedule.class))).thenAnswer(inv -> {
            DoctorSchedule s = inv.getArgument(0);
            ReflectionTestUtils.setField(s, "id", UUID.randomUUID());
            return s;
        });

        DoctorScheduleResponse response = scheduleService.createSchedule(
                doctorId,
                new DoctorScheduleRequest(
                        (short) 2,
                        LocalTime.of(9, 0),
                        LocalTime.of(17, 0),
                        LocalDate.of(2026, 1, 1),
                        LocalDate.of(2026, 12, 31),
                        true,
                        List.of(new ScheduleBreakRequest(LocalTime.of(13, 0), LocalTime.of(14, 0), "Lunch"))
                )
        );

        assertEquals(doctorId, response.getDoctorId());
        assertEquals(1, response.getBreaks().size());
        assertEquals("Lunch", response.getBreaks().get(0).getLabel());
    }
}
