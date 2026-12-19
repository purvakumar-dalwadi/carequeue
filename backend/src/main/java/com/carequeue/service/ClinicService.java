package com.carequeue.service;

import com.carequeue.dto.request.ClinicUpdateRequest;
import com.carequeue.dto.response.ClinicResponse;
import com.carequeue.entity.Clinic;
import com.carequeue.exception.BadRequestException;
import com.carequeue.exception.ResourceNotFoundException;
import com.carequeue.mapper.ClinicMapper;
import com.carequeue.repository.ClinicRepository;
import java.time.ZoneId;
import java.time.zone.ZoneRulesException;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ClinicService {
    private final ClinicRepository clinicRepository;
    private final ClinicMapper clinicMapper;

    @Transactional(readOnly = true)
    public ClinicResponse getSingleton() {
        Clinic clinic = clinicRepository.findById((short) 1)
                .orElseThrow(() -> new ResourceNotFoundException("Singleton clinic configuration not found"));
        return clinicMapper.toResponse(clinic);
    }

    @Transactional
    public ClinicResponse updateSingleton(ClinicUpdateRequest req) {
        try {
            ZoneId.of(req.timezone().trim());
        } catch (ZoneRulesException ex) {
            throw new BadRequestException(
                    "Invalid IANA timezone",
                    Map.of("timezone", "Must be a valid IANA timezone (e.g., Asia/Kolkata)")
            );
        }

        if (req.walkInAgingThresholdMinutes() < 5 || req.walkInAgingThresholdMinutes() > 240) {
            throw new BadRequestException(
                    "Walk-in aging threshold out of bounds",
                    Map.of("walkInAgingThresholdMinutes", "Must be between 5 and 240 minutes")
            );
        }

        Clinic clinic = clinicRepository.findById((short) 1)
                .orElseThrow(() -> new ResourceNotFoundException("Singleton clinic configuration not found"));

        clinicMapper.applyUpdate(req, clinic);
        Clinic saved = clinicRepository.save(clinic);
        return clinicMapper.toResponse(saved);
    }
}
