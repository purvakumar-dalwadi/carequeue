package com.carequeue.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.carequeue.config.ModelMapperConfig;
import com.carequeue.dto.request.SpecialtyRequest;
import com.carequeue.dto.response.SpecialtyResponse;
import com.carequeue.entity.Specialty;
import com.carequeue.exception.ConflictException;
import com.carequeue.repository.DoctorRepository;
import com.carequeue.repository.SpecialtyRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class SpecialtyServiceTest {

    @Mock private SpecialtyRepository specialtyRepository;
    @Mock private DoctorRepository doctorRepository;

    private SpecialtyService specialtyService;

    @BeforeEach
    void setUp() {
        specialtyService = new SpecialtyService(
                specialtyRepository,
                doctorRepository,
                new ModelMapperConfig().modelMapper()
        );
    }

    @Test
    void createMapsTrimmedNameAndRejectsDuplicates() {
        when(specialtyRepository.existsByNameIgnoreCase("Cardiology")).thenReturn(false);
        when(specialtyRepository.save(any(Specialty.class))).thenAnswer(inv -> {
            Specialty s = inv.getArgument(0);
            ReflectionTestUtils.setField(s, "id", UUID.randomUUID());
            return s;
        });

        SpecialtyResponse created = specialtyService.create(new SpecialtyRequest("  Cardiology  ", " Heart care "));
        assertEquals("Cardiology", created.getName());
        assertEquals("Heart care", created.getDescription());

        when(specialtyRepository.existsByNameIgnoreCase("Cardiology")).thenReturn(true);
        assertThrows(ConflictException.class, () -> specialtyService.create(new SpecialtyRequest("Cardiology", null)));
    }

    @Test
    void deleteRejectsWhenReferencedByDoctors() {
        UUID id = UUID.randomUUID();
        Specialty specialty = new Specialty();
        ReflectionTestUtils.setField(specialty, "id", id);
        specialty.setName("Pediatrics");

        when(specialtyRepository.findById(id)).thenReturn(Optional.of(specialty));
        when(doctorRepository.existsBySpecialtyId(id)).thenReturn(true);

        assertThrows(ConflictException.class, () -> specialtyService.delete(id));
    }

    @Test
    void deleteRemovesUnreferencedSpecialty() {
        UUID id = UUID.randomUUID();
        Specialty specialty = new Specialty();
        ReflectionTestUtils.setField(specialty, "id", id);
        when(specialtyRepository.findById(id)).thenReturn(Optional.of(specialty));
        when(doctorRepository.existsBySpecialtyId(id)).thenReturn(false);

        specialtyService.delete(id);
        verify(specialtyRepository).delete(specialty);
    }
}
