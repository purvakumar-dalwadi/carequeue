package com.carequeue.repository;

import com.carequeue.entity.Specialty;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpecialtyRepository extends JpaRepository<Specialty, UUID> {
    boolean existsByNameIgnoreCase(String name);

    Optional<Specialty> findByNameIgnoreCase(String name);

    List<Specialty> findAllByOrderByNameAsc();
}
