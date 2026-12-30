package com.carequeue.service;

import com.carequeue.dto.request.ClinicHolidayRequest;
import com.carequeue.dto.response.ClinicHolidayResponse;
import com.carequeue.entity.ClinicHoliday;
import com.carequeue.exception.ConflictException;
import com.carequeue.exception.ResourceNotFoundException;
import com.carequeue.repository.ClinicHolidayRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages clinic-wide holiday closures.
 */
@Service
@RequiredArgsConstructor
public class ClinicHolidayService {

    private final ClinicHolidayRepository clinicHolidayRepository;
    private final DoctorBookingConflictChecker bookingConflictChecker;
    private final ModelMapper modelMapper;

    @Transactional(readOnly = true)
    public List<ClinicHolidayResponse> listAll() {
        return clinicHolidayRepository.findAllByOrderByHolidayDateAsc().stream()
                .map(h -> modelMapper.map(h, ClinicHolidayResponse.class))
                .toList();
    }

    @Transactional
    public ClinicHolidayResponse create(ClinicHolidayRequest req) {
        if (clinicHolidayRepository.existsByHolidayDate(req.holidayDate())) {
            throw new ConflictException(
                    "Clinic holiday already exists for date",
                    Map.of("holidayDate", "A holiday is already configured for " + req.holidayDate())
            );
        }
        bookingConflictChecker.ensureNoActiveBookingsForClinicHoliday(req.holidayDate());

        ClinicHoliday holiday = new ClinicHoliday();
        holiday.setHolidayDate(req.holidayDate());
        holiday.setDescription(req.description().trim());
        ClinicHoliday saved = clinicHolidayRepository.save(holiday);
        return modelMapper.map(saved, ClinicHolidayResponse.class);
    }

    @Transactional
    public void delete(UUID id) {
        ClinicHoliday holiday = clinicHolidayRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Clinic holiday not found"));
        clinicHolidayRepository.delete(holiday);
    }
}
