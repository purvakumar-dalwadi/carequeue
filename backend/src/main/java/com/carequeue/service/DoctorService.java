package com.carequeue.service;

import com.carequeue.common.ClockProvider;
import com.carequeue.dto.request.DoctorCreateRequest;
import com.carequeue.dto.request.DoctorStatusRequest;
import com.carequeue.dto.request.DoctorUpdateRequest;
import com.carequeue.dto.response.DoctorResponse;
import com.carequeue.entity.Doctor;
import com.carequeue.entity.RoleName;
import com.carequeue.entity.Specialty;
import com.carequeue.entity.User;
import com.carequeue.exception.BadRequestException;
import com.carequeue.exception.ConflictException;
import com.carequeue.exception.ResourceNotFoundException;
import com.carequeue.repository.DoctorRepository;
import com.carequeue.repository.SpecialtyRepository;
import com.carequeue.repository.UserRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages doctor profiles linked 1:1 to DOCTOR user accounts and specialties.
 */
@Service
@RequiredArgsConstructor
public class DoctorService {

    private static final int DEFAULT_DURATION_MINUTES = 15;
    private static final int DEFAULT_DAILY_WALK_IN_LIMIT = 20;

    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;
    private final SpecialtyRepository specialtyRepository;
    private final DoctorBookingConflictChecker bookingConflictChecker;
    private final ModelMapper modelMapper;
    private final ClockProvider clockProvider;

    @Transactional(readOnly = true)
    public List<DoctorResponse> listDoctors(UUID specialtyId, Boolean active, String search) {
        String normalizedSearch = (search == null || search.isBlank())
                ? null
                : "%" + search.trim().toLowerCase() + "%";
        return doctorRepository.findByFilters(specialtyId, active, normalizedSearch).stream()
                .map(d -> modelMapper.map(d, DoctorResponse.class))
                .toList();
    }

    @Transactional(readOnly = true)
    public DoctorResponse getById(UUID id) {
        Doctor doctor = findDoctorOrThrow(id);
        return modelMapper.map(doctor, DoctorResponse.class);
    }

    @Transactional
    public DoctorResponse create(DoctorCreateRequest req) {
        User user = userRepository.findById(req.userId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        boolean hasDoctorRole = user.getRoles().stream().anyMatch(r -> r.getName() == RoleName.DOCTOR);
        if (!hasDoctorRole) {
            throw new BadRequestException(
                    "User does not have the DOCTOR role",
                    Map.of("userId", "Linked user account must carry the DOCTOR role")
            );
        }
        if (doctorRepository.existsByUserId(user.getId())) {
            throw new ConflictException(
                    "Doctor profile already exists for user",
                    Map.of("userId", "A doctor profile is already linked to this user")
            );
        }

        Specialty specialty = specialtyRepository.findById(req.specialtyId())
                .orElseThrow(() -> new ResourceNotFoundException("Specialty not found"));

        Doctor doctor = new Doctor();
        doctor.setUser(user);
        doctor.setSpecialty(specialty);
        doctor.setQualification(req.qualification() == null ? null : req.qualification().trim());
        doctor.setConsultationDurationMinutes(
                req.consultationDurationMinutes() != null ? req.consultationDurationMinutes() : DEFAULT_DURATION_MINUTES
        );
        doctor.setConsultationFee(req.consultationFee() != null ? req.consultationFee() : BigDecimal.ZERO);
        doctor.setDefaultDailyWalkInLimit(
                req.defaultDailyWalkInLimit() != null ? req.defaultDailyWalkInLimit() : DEFAULT_DAILY_WALK_IN_LIMIT
        );
        doctor.setActive(true);
        doctor.setCreatedAt(clockProvider.instant());

        return modelMapper.map(doctorRepository.save(doctor), DoctorResponse.class);
    }

    @Transactional
    public DoctorResponse update(UUID id, DoctorUpdateRequest req) {
        Doctor doctor = findDoctorOrThrow(id);
        Specialty specialty = specialtyRepository.findById(req.specialtyId())
                .orElseThrow(() -> new ResourceNotFoundException("Specialty not found"));

        doctor.setSpecialty(specialty);
        doctor.setQualification(req.qualification() == null ? null : req.qualification().trim());
        doctor.setConsultationDurationMinutes(req.consultationDurationMinutes());
        doctor.setConsultationFee(req.consultationFee());
        doctor.setDefaultDailyWalkInLimit(req.defaultDailyWalkInLimit());

        return modelMapper.map(doctorRepository.save(doctor), DoctorResponse.class);
    }

    @Transactional
    public DoctorResponse updateStatus(UUID id, DoctorStatusRequest req) {
        Doctor doctor = findDoctorOrThrow(id);
        if (Boolean.TRUE.equals(doctor.getActive()) && Boolean.FALSE.equals(req.active())) {
            bookingConflictChecker.ensureNoActiveBookingsForDeactivation(id);
        }
        doctor.setActive(req.active());
        return modelMapper.map(doctorRepository.save(doctor), DoctorResponse.class);
    }

    private Doctor findDoctorOrThrow(UUID id) {
        return doctorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
    }
}
