package com.carequeue.mapper;

import com.carequeue.dto.request.ClinicPatchRequest;
import com.carequeue.dto.request.ClinicUpdateRequest;
import com.carequeue.dto.response.ClinicResponse;
import com.carequeue.entity.Clinic;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ClinicMapper {
    private final ModelMapper modelMapper;

    public ClinicResponse toResponse(Clinic clinic) {
        return modelMapper.map(clinic, ClinicResponse.class);
    }

    public void applyUpdate(ClinicUpdateRequest req, Clinic clinic) {
        clinic.setName(req.name().trim());
        clinic.setAddress(req.address() == null ? null : req.address().trim());
        String normalizedContact = req.contactNumber() == null ? null : req.contactNumber().replaceAll("[\\s\\-()]", "").trim();
        clinic.setContactNumber(normalizedContact == null || normalizedContact.isBlank() ? null : normalizedContact);
        clinic.setEmail(req.email() == null ? null : req.email().trim().toLowerCase());
        clinic.setTimezone(req.timezone().trim());
        clinic.setWorkingHoursJson(req.workingHoursJson().trim());
        clinic.setSlotHoldDurationMinutes(req.slotHoldDurationMinutes());
        clinic.setEarlyCheckInMinutes(req.earlyCheckInMinutes());
        clinic.setLateCheckInGraceMinutes(req.lateCheckInGraceMinutes());
        clinic.setDefaultMaxWalkInsPerDay(req.defaultMaxWalkInsPerDay());
        clinic.setOnlinePaymentEnabled(req.onlinePaymentEnabled());
        clinic.setPayAtClinicEnabled(req.payAtClinicEnabled());
        clinic.setCancellationCutoffHours(req.cancellationCutoffHours());
        clinic.setWalkInAgingThresholdMinutes(req.walkInAgingThresholdMinutes());
    }

    public void applyPatch(ClinicPatchRequest req, Clinic clinic) {
        if (req.name() != null) {
            clinic.setName(req.name().trim());
        }
        if (req.address() != null) {
            clinic.setAddress(req.address().trim());
        }
        if (req.contactNumber() != null) {
            String normalizedContact = req.contactNumber().replaceAll("[\\s\\-()]", "").trim();
            clinic.setContactNumber(normalizedContact.isBlank() ? null : normalizedContact);
        }
        if (req.email() != null) {
            clinic.setEmail(req.email().trim().toLowerCase());
        }
        if (req.timezone() != null) {
            clinic.setTimezone(req.timezone().trim());
        }
        if (req.workingHoursJson() != null) {
            clinic.setWorkingHoursJson(req.workingHoursJson().trim());
        }
        if (req.slotHoldDurationMinutes() != null) {
            clinic.setSlotHoldDurationMinutes(req.slotHoldDurationMinutes());
        }
        if (req.earlyCheckInMinutes() != null) {
            clinic.setEarlyCheckInMinutes(req.earlyCheckInMinutes());
        }
        if (req.lateCheckInGraceMinutes() != null) {
            clinic.setLateCheckInGraceMinutes(req.lateCheckInGraceMinutes());
        }
        if (req.defaultMaxWalkInsPerDay() != null) {
            clinic.setDefaultMaxWalkInsPerDay(req.defaultMaxWalkInsPerDay());
        }
        if (req.onlinePaymentEnabled() != null) {
            clinic.setOnlinePaymentEnabled(req.onlinePaymentEnabled());
        }
        if (req.payAtClinicEnabled() != null) {
            clinic.setPayAtClinicEnabled(req.payAtClinicEnabled());
        }
        if (req.cancellationCutoffHours() != null) {
            clinic.setCancellationCutoffHours(req.cancellationCutoffHours());
        }
        if (req.walkInAgingThresholdMinutes() != null) {
            clinic.setWalkInAgingThresholdMinutes(req.walkInAgingThresholdMinutes());
        }
    }
}
