package com.carequeue.service;

import com.carequeue.dto.request.ScheduleExceptionRequest;
import com.carequeue.dto.response.ScheduleExceptionResponse;
import com.carequeue.entity.Doctor;
import com.carequeue.entity.ScheduleException;
import com.carequeue.entity.ScheduleExceptionType;
import com.carequeue.exception.BadRequestException;
import com.carequeue.exception.ResourceNotFoundException;
import com.carequeue.repository.DoctorRepository;
import com.carequeue.repository.ScheduleExceptionRepository;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages doctor schedule exceptions (LEAVE, MODIFIED_HOURS, EXTRA_SESSION) with booking-conflict guards.
 */
@Service
@RequiredArgsConstructor
public class ScheduleExceptionService {

    private final DoctorRepository doctorRepository;
    private final ScheduleExceptionRepository exceptionRepository;
    private final DoctorBookingConflictChecker bookingConflictChecker;
    private final ModelMapper modelMapper;

    @Transactional(readOnly = true)
    public List<ScheduleExceptionResponse> listByDoctor(
            UUID doctorId,
            LocalDate fromDate,
            LocalDate toDate,
            ScheduleExceptionType exceptionType
    ) {
        if (!doctorRepository.existsById(doctorId)) {
            throw new ResourceNotFoundException("Doctor not found");
        }
        return exceptionRepository.findByFilters(doctorId, fromDate, toDate, exceptionType).stream()
                .map(e -> modelMapper.map(e, ScheduleExceptionResponse.class))
                .toList();
    }

    @Transactional
    public ScheduleExceptionResponse createException(UUID doctorId, ScheduleExceptionRequest req) {
        Doctor doctor = doctorRepository.findById(doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
        validateExceptionWindow(req.exceptionType(), req.startTime(), req.endTime());
        checkConflictsIfRequired(doctorId, req);

        ScheduleException entity = new ScheduleException();
        entity.setDoctor(doctor);
        entity.setExceptionDate(req.exceptionDate());
        entity.setStartTime(req.startTime());
        entity.setEndTime(req.endTime());
        entity.setExceptionType(req.exceptionType());
        entity.setReason(req.reason() == null ? null : req.reason().trim());

        return modelMapper.map(exceptionRepository.save(entity), ScheduleExceptionResponse.class);
    }

    @Transactional
    public ScheduleExceptionResponse updateException(UUID doctorId, UUID exceptionId, ScheduleExceptionRequest req) {
        ScheduleException entity = exceptionRepository.findByIdAndDoctorId(exceptionId, doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule exception not found"));
        validateExceptionWindow(req.exceptionType(), req.startTime(), req.endTime());
        checkConflictsIfRequired(doctorId, req);

        entity.setExceptionDate(req.exceptionDate());
        entity.setStartTime(req.startTime());
        entity.setEndTime(req.endTime());
        entity.setExceptionType(req.exceptionType());
        entity.setReason(req.reason() == null ? null : req.reason().trim());

        return modelMapper.map(exceptionRepository.save(entity), ScheduleExceptionResponse.class);
    }

    @Transactional
    public void deleteException(UUID doctorId, UUID exceptionId) {
        ScheduleException entity = exceptionRepository.findByIdAndDoctorId(exceptionId, doctorId)
                .orElseThrow(() -> new ResourceNotFoundException("Schedule exception not found"));
        exceptionRepository.delete(entity);
    }

    private void checkConflictsIfRequired(UUID doctorId, ScheduleExceptionRequest req) {
        if (req.exceptionType() == ScheduleExceptionType.LEAVE
                || req.exceptionType() == ScheduleExceptionType.MODIFIED_HOURS) {
            bookingConflictChecker.ensureNoActiveBookingsForScheduleException(
                    doctorId,
                    req.exceptionDate(),
                    req.startTime(),
                    req.endTime(),
                    req.exceptionType()
            );
        }
    }

    private void validateExceptionWindow(
            ScheduleExceptionType type,
            LocalTime startTime,
            LocalTime endTime
    ) {
        boolean hasStart = startTime != null;
        boolean hasEnd = endTime != null;

        if (type == ScheduleExceptionType.MODIFIED_HOURS || type == ScheduleExceptionType.EXTRA_SESSION) {
            if (!hasStart || !hasEnd) {
                throw new BadRequestException(
                        "startTime and endTime are required for " + type,
                        Map.of("startTime", "Both startTime and endTime must be provided")
                );
            }
            if (!endTime.isAfter(startTime)) {
                throw new BadRequestException(
                        "Exception endTime must be after startTime",
                        Map.of("endTime", "End time must be strictly after start time")
                );
            }
            return;
        }

        // LEAVE: either full-day (both null) or partial-day (both non-null with endTime > startTime)
        if (hasStart != hasEnd) {
            throw new BadRequestException(
                    "Provide both startTime and endTime for partial-day leave, or omit both for full-day leave",
                    Map.of("startTime", "Incomplete leave time window")
            );
        }
        if (hasStart && !endTime.isAfter(startTime)) {
            throw new BadRequestException(
                    "Leave endTime must be after startTime",
                    Map.of("endTime", "End time must be strictly after start time")
            );
        }
    }
}
