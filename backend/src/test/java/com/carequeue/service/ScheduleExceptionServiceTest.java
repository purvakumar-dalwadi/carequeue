package com.carequeue.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.carequeue.config.ModelMapperConfig;
import com.carequeue.dto.request.ScheduleExceptionRequest;
import com.carequeue.dto.response.ScheduleExceptionResponse;
import com.carequeue.entity.Doctor;
import com.carequeue.entity.ScheduleException;
import com.carequeue.entity.ScheduleExceptionType;
import com.carequeue.exception.BadRequestException;
import com.carequeue.exception.ScheduleConflictWithBookingsException;
import com.carequeue.repository.DoctorRepository;
import com.carequeue.repository.ScheduleExceptionRepository;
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
class ScheduleExceptionServiceTest {

    @Mock private DoctorRepository doctorRepository;
    @Mock private ScheduleExceptionRepository exceptionRepository;
    @Mock private DoctorBookingConflictChecker conflictChecker;

    private ScheduleExceptionService exceptionService;

    @BeforeEach
    void setUp() {
        exceptionService = new ScheduleExceptionService(
                doctorRepository,
                exceptionRepository,
                conflictChecker,
                new ModelMapperConfig().modelMapper()
        );
    }

    @Test
    void modifiedHoursAndExtraSessionRequireValidTimeWindow() {
        UUID doctorId = UUID.randomUUID();
        Doctor doctor = new Doctor();
        ReflectionTestUtils.setField(doctor, "id", doctorId);
        when(doctorRepository.findById(doctorId)).thenReturn(Optional.of(doctor));

        assertThrows(BadRequestException.class, () -> exceptionService.createException(
                doctorId,
                new ScheduleExceptionRequest(
                        LocalDate.of(2027, 1, 10), null, null, ScheduleExceptionType.MODIFIED_HOURS, "Missing times"
                )
        ));

        assertThrows(BadRequestException.class, () -> exceptionService.createException(
                doctorId,
                new ScheduleExceptionRequest(
                        LocalDate.of(2027, 1, 10),
                        LocalTime.of(14, 0),
                        LocalTime.of(12, 0),
                        ScheduleExceptionType.EXTRA_SESSION,
                        "Reversed times"
                )
        ));
    }

    @Test
    void partialLeaveWithOnlyStartTimeIsRejected() {
        UUID doctorId = UUID.randomUUID();
        Doctor doctor = new Doctor();
        ReflectionTestUtils.setField(doctor, "id", doctorId);
        when(doctorRepository.findById(doctorId)).thenReturn(Optional.of(doctor));

        assertThrows(BadRequestException.class, () -> exceptionService.createException(
                doctorId,
                new ScheduleExceptionRequest(
                        LocalDate.of(2027, 1, 10),
                        LocalTime.of(10, 0),
                        null,
                        ScheduleExceptionType.LEAVE,
                        "Incomplete leave"
                )
        ));
    }

    @Test
    void leaveChecksConflictsAndPropagatesScheduleConflictWithBookings() {
        UUID doctorId = UUID.randomUUID();
        Doctor doctor = new Doctor();
        ReflectionTestUtils.setField(doctor, "id", doctorId);
        when(doctorRepository.findById(doctorId)).thenReturn(Optional.of(doctor));

        LocalDate date = LocalDate.of(2027, 1, 12);
        doThrow(new ScheduleConflictWithBookingsException(
                "Active bookings conflict with leave",
                List.of(new ScheduleConflictWithBookingsException.AffectedBooking(
                        UUID.randomUUID(), date, LocalTime.of(10, 0), LocalTime.of(10, 30), "CONFIRMED"
                ))
        )).when(conflictChecker).ensureNoActiveBookingsForScheduleException(
                doctorId, date, null, null, ScheduleExceptionType.LEAVE
        );

        assertThrows(ScheduleConflictWithBookingsException.class, () -> exceptionService.createException(
                doctorId,
                new ScheduleExceptionRequest(date, null, null, ScheduleExceptionType.LEAVE, "Conference")
        ));
    }

    @Test
    void createExtraSessionMapsDoctorIdAndSkipsConflictCheck() {
        UUID doctorId = UUID.randomUUID();
        Doctor doctor = new Doctor();
        ReflectionTestUtils.setField(doctor, "id", doctorId);
        when(doctorRepository.findById(doctorId)).thenReturn(Optional.of(doctor));
        when(exceptionRepository.save(any(ScheduleException.class))).thenAnswer(inv -> {
            ScheduleException e = inv.getArgument(0);
            ReflectionTestUtils.setField(e, "id", UUID.randomUUID());
            return e;
        });

        ScheduleExceptionResponse response = exceptionService.createException(
                doctorId,
                new ScheduleExceptionRequest(
                        LocalDate.of(2027, 1, 26),
                        LocalTime.of(10, 0),
                        LocalTime.of(12, 0),
                        ScheduleExceptionType.EXTRA_SESSION,
                        "Republic Day clinic"
                )
        );

        assertEquals(doctorId, response.getDoctorId());
        assertEquals(ScheduleExceptionType.EXTRA_SESSION, response.getExceptionType());
        verify(exceptionRepository).save(any(ScheduleException.class));
    }
}
