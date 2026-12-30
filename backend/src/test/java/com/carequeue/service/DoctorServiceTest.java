package com.carequeue.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.carequeue.common.ClockProvider;
import com.carequeue.config.ModelMapperConfig;
import com.carequeue.dto.request.DoctorCreateRequest;
import com.carequeue.dto.request.DoctorStatusRequest;
import com.carequeue.dto.response.DoctorResponse;
import com.carequeue.entity.Doctor;
import com.carequeue.entity.Role;
import com.carequeue.entity.RoleName;
import com.carequeue.entity.Specialty;
import com.carequeue.entity.User;
import com.carequeue.exception.BadRequestException;
import com.carequeue.exception.ConflictException;
import com.carequeue.repository.DoctorRepository;
import com.carequeue.repository.SpecialtyRepository;
import com.carequeue.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class DoctorServiceTest {

    @Mock private DoctorRepository doctorRepository;
    @Mock private UserRepository userRepository;
    @Mock private SpecialtyRepository specialtyRepository;
    @Mock private DoctorBookingConflictChecker conflictChecker;

    private DoctorService doctorService;

    @BeforeEach
    void setUp() {
        doctorService = new DoctorService(
                doctorRepository,
                userRepository,
                specialtyRepository,
                conflictChecker,
                new ModelMapperConfig().modelMapper(),
                new ClockProvider(Clock.fixed(Instant.parse("2026-12-30T08:00:00Z"), ZoneOffset.UTC))
        );
    }

    @Test
    void createAppliesDefaultsAndMapsNestedUserAndSpecialtyFields() {
        UUID userId = UUID.randomUUID();
        UUID specialtyId = UUID.randomUUID();

        Role doctorRole = new Role();
        doctorRole.setName(RoleName.DOCTOR);

        User user = new User();
        ReflectionTestUtils.setField(user, "id", userId);
        user.setFullName("Dr. Kabir Shah");
        user.setEmail("kabir@carequeue.local");
        user.setRoles(Set.of(doctorRole));

        Specialty specialty = new Specialty();
        ReflectionTestUtils.setField(specialty, "id", specialtyId);
        specialty.setName("General Medicine");

        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(doctorRepository.existsByUserId(userId)).thenReturn(false);
        when(specialtyRepository.findById(specialtyId)).thenReturn(Optional.of(specialty));
        when(doctorRepository.save(any(Doctor.class))).thenAnswer(inv -> {
            Doctor d = inv.getArgument(0);
            ReflectionTestUtils.setField(d, "id", UUID.randomUUID());
            return d;
        });

        DoctorResponse created = doctorService.create(
                new DoctorCreateRequest(userId, specialtyId, "MBBS, MD", null, null, null)
        );

        assertEquals(userId, created.getUserId());
        assertEquals("Dr. Kabir Shah", created.getFullName());
        assertEquals("kabir@carequeue.local", created.getEmail());
        assertEquals(specialtyId, created.getSpecialtyId());
        assertEquals("General Medicine", created.getSpecialtyName());
        assertEquals(15, created.getConsultationDurationMinutes());
        assertEquals(BigDecimal.ZERO, created.getConsultationFee());
        assertEquals(20, created.getDefaultDailyWalkInLimit());
    }

    @Test
    void createRejectsUserWithoutDoctorRoleOrDuplicateDoctorProfile() {
        UUID userId = UUID.randomUUID();
        UUID specialtyId = UUID.randomUUID();

        Role patientRole = new Role();
        patientRole.setName(RoleName.PATIENT);
        User patientUser = new User();
        ReflectionTestUtils.setField(patientUser, "id", userId);
        patientUser.setRoles(Set.of(patientRole));

        when(userRepository.findById(userId)).thenReturn(Optional.of(patientUser));
        assertThrows(BadRequestException.class, () -> doctorService.create(
                new DoctorCreateRequest(userId, specialtyId, "MBBS", 15, BigDecimal.TEN, 10)
        ));

        Role doctorRole = new Role();
        doctorRole.setName(RoleName.DOCTOR);
        patientUser.setRoles(Set.of(doctorRole));
        when(doctorRepository.existsByUserId(userId)).thenReturn(true);
        assertThrows(ConflictException.class, () -> doctorService.create(
                new DoctorCreateRequest(userId, specialtyId, "MBBS", 15, BigDecimal.TEN, 10)
        ));
    }

    @Test
    void deactivateInvokesBookingConflictChecker() {
        UUID doctorId = UUID.randomUUID();
        Doctor doctor = new Doctor();
        ReflectionTestUtils.setField(doctor, "id", doctorId);
        User u = new User();
        ReflectionTestUtils.setField(u, "id", UUID.randomUUID());
        u.setFullName("Dr. Meera");
        u.setEmail("meera@carequeue.local");
        Specialty s = new Specialty();
        ReflectionTestUtils.setField(s, "id", UUID.randomUUID());
        s.setName("ENT");
        doctor.setUser(u);
        doctor.setSpecialty(s);
        doctor.setActive(true);

        when(doctorRepository.findById(doctorId)).thenReturn(Optional.of(doctor));
        when(doctorRepository.save(any(Doctor.class))).thenAnswer(inv -> inv.getArgument(0));

        DoctorResponse updated = doctorService.updateStatus(doctorId, new DoctorStatusRequest(false));
        assertFalse(updated.getActive());
        verify(conflictChecker).ensureNoActiveBookingsForDeactivation(doctorId);
    }
}
