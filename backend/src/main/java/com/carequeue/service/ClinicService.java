package com.carequeue.service;

import com.carequeue.dto.request.ClinicPatchRequest;
import com.carequeue.dto.request.ClinicUpdateRequest;
import com.carequeue.dto.response.ClinicResponse;
import com.carequeue.entity.Clinic;
import com.carequeue.exception.BadRequestException;
import com.carequeue.exception.ResourceNotFoundException;
import com.carequeue.mapper.ClinicMapper;
import com.carequeue.repository.ClinicRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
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
    private final EntityManager entityManager;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public ClinicResponse getSingleton() {
        Clinic clinic = clinicRepository.findById((short) 1)
                .orElseThrow(() -> new ResourceNotFoundException("Singleton clinic configuration not found"));
        return clinicMapper.toResponse(clinic);
    }

    @Transactional
    public ClinicResponse updateSingleton(ClinicUpdateRequest req) {
        validateTimezone(req.timezone());
        validateWorkingHoursJson(req.workingHoursJson());
        validateAgingThreshold(req.walkInAgingThresholdMinutes());

        Clinic clinic = clinicRepository.findById((short) 1)
                .orElseThrow(() -> new ResourceNotFoundException("Singleton clinic configuration not found"));

        clinicMapper.applyUpdate(req, clinic);
        Clinic saved = clinicRepository.save(clinic);
        return clinicMapper.toResponse(saved);
    }

    @Transactional
    public ClinicResponse patchSingleton(ClinicPatchRequest req) {
        if (req.name() != null && req.name().isBlank()) {
            throw new BadRequestException("Clinic name cannot be blank", Map.of("name", "Clinic name cannot be blank"));
        }
        if (req.timezone() != null) {
            validateTimezone(req.timezone());
        }
        if (req.workingHoursJson() != null) {
            validateWorkingHoursJson(req.workingHoursJson());
        }
        if (req.walkInAgingThresholdMinutes() != null) {
            validateAgingThreshold(req.walkInAgingThresholdMinutes());
        }

        Clinic clinic = clinicRepository.findById((short) 1)
                .orElseThrow(() -> new ResourceNotFoundException("Singleton clinic configuration not found"));

        // Documented detached-to-persistent reattachment path via EntityManager.merge(...)
        entityManager.detach(clinic);
        clinicMapper.applyPatch(req, clinic);
        Clinic merged = entityManager.merge(clinic);
        entityManager.flush();
        return clinicMapper.toResponse(merged);
    }

    private void validateTimezone(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            throw new BadRequestException(
                    "Invalid IANA timezone",
                    Map.of("timezone", "Must be a valid IANA timezone (e.g., Asia/Kolkata)")
            );
        }
        try {
            ZoneId.of(timezone.trim());
        } catch (ZoneRulesException ex) {
            throw new BadRequestException(
                    "Invalid IANA timezone",
                    Map.of("timezone", "Must be a valid IANA timezone (e.g., Asia/Kolkata)")
            );
        }
    }

    private void validateWorkingHoursJson(String workingHoursJson) {
        if (workingHoursJson == null || workingHoursJson.isBlank()) {
            throw new BadRequestException(
                    "Working hours JSON cannot be blank",
                    Map.of("workingHoursJson", "Must be valid JSON")
            );
        }
        try {
            objectMapper.readTree(workingHoursJson.trim());
        } catch (JsonProcessingException ex) {
            throw new BadRequestException(
                    "Invalid working hours JSON",
                    Map.of("workingHoursJson", "Must be valid JSON")
            );
        }
    }

    private void validateAgingThreshold(int minutes) {
        if (minutes < 5 || minutes > 240) {
            throw new BadRequestException(
                    "Walk-in aging threshold out of bounds",
                    Map.of("walkInAgingThresholdMinutes", "Must be between 5 and 240 minutes")
            );
        }
    }
}
