package com.carequeue.mapper;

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
}
