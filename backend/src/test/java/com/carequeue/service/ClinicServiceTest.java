package com.carequeue.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.carequeue.dto.request.ClinicUpdateRequest;
import com.carequeue.dto.response.ClinicResponse;
import com.carequeue.entity.Clinic;
import com.carequeue.exception.BadRequestException;
import com.carequeue.mapper.ClinicMapper;
import com.carequeue.repository.ClinicRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;

@ExtendWith(MockitoExtension.class)
class ClinicServiceTest {

    @Mock private ClinicRepository clinicRepository;
    private ClinicService clinicService;

    @BeforeEach
    void setUp() {
        ClinicMapper mapper = new ClinicMapper(new ModelMapper());
        clinicService = new ClinicService(clinicRepository, mapper);
    }

    @Test
    void updateRejectsInvalidTimezone() {
        ClinicUpdateRequest req = new ClinicUpdateRequest(
                "CareQueue", "Address", "9999999999", "clinic@example.com",
                "Mars/Phobos", "{}", 10, 30, 15, 20, true, true, 2, 30
        );
        assertThrows(BadRequestException.class, () -> clinicService.updateSingleton(req));
    }

    @Test
    void getSingletonReturnsClinicResponse() {
        Clinic clinic = new Clinic();
        clinic.setName("CareQueue Outpatient Clinic");
        clinic.setTimezone("Asia/Kolkata");
        when(clinicRepository.findById((short) 1)).thenReturn(Optional.of(clinic));

        ClinicResponse response = clinicService.getSingleton();
        assertEquals("Asia/Kolkata", response.getTimezone());
    }
}
