package com.carequeue.service;

import com.carequeue.dto.request.SpecialtyRequest;
import com.carequeue.dto.response.SpecialtyResponse;
import com.carequeue.entity.Specialty;
import com.carequeue.exception.ConflictException;
import com.carequeue.exception.ResourceNotFoundException;
import com.carequeue.repository.DoctorRepository;
import com.carequeue.repository.SpecialtyRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Manages medical specialties.
 */
@Service
@RequiredArgsConstructor
public class SpecialtyService {

    private final SpecialtyRepository specialtyRepository;
    private final DoctorRepository doctorRepository;
    private final ModelMapper modelMapper;

    @Transactional(readOnly = true)
    public List<SpecialtyResponse> listAll() {
        return specialtyRepository.findAllByOrderByNameAsc().stream()
                .map(s -> modelMapper.map(s, SpecialtyResponse.class))
                .toList();
    }

    @Transactional
    public SpecialtyResponse create(SpecialtyRequest req) {
        String normalizedName = req.name().trim();
        if (specialtyRepository.existsByNameIgnoreCase(normalizedName)) {
            throw new ConflictException(
                    "Specialty already exists",
                    Map.of("name", "Specialty name must be unique")
            );
        }

        Specialty specialty = new Specialty();
        specialty.setName(normalizedName);
        specialty.setDescription(req.description() == null ? null : req.description().trim());
        return modelMapper.map(specialtyRepository.save(specialty), SpecialtyResponse.class);
    }

    @Transactional
    public SpecialtyResponse update(UUID id, SpecialtyRequest req) {
        Specialty specialty = specialtyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Specialty not found"));

        String normalizedName = req.name().trim();
        specialtyRepository.findByNameIgnoreCase(normalizedName)
                .filter(existing -> !existing.getId().equals(id))
                .ifPresent(existing -> {
                    throw new ConflictException(
                            "Specialty already exists",
                            Map.of("name", "Specialty name must be unique")
                    );
                });

        specialty.setName(normalizedName);
        specialty.setDescription(req.description() == null ? null : req.description().trim());
        return modelMapper.map(specialtyRepository.save(specialty), SpecialtyResponse.class);
    }

    @Transactional
    public void delete(UUID id) {
        Specialty specialty = specialtyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Specialty not found"));
        if (doctorRepository.existsBySpecialtyId(id)) {
            throw new ConflictException(
                    "Specialty is referenced by existing doctors",
                    Map.of("specialtyId", "Reassign or remove doctors before deleting this specialty")
            );
        }
        specialtyRepository.delete(specialty);
    }
}
