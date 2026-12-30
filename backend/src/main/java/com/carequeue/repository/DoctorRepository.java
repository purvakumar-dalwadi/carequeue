package com.carequeue.repository;

import com.carequeue.entity.Doctor;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DoctorRepository extends JpaRepository<Doctor, UUID> {
    boolean existsByUserId(UUID userId);

    boolean existsBySpecialtyId(UUID specialtyId);

    @Query("""
            SELECT d FROM Doctor d
            JOIN d.user u
            JOIN d.specialty s
            WHERE (:specialtyId IS NULL OR s.id = :specialtyId)
              AND (:active IS NULL OR d.active = :active)
              AND (:search IS NULL OR LOWER(u.fullName) LIKE :search OR LOWER(s.name) LIKE :search)
            ORDER BY u.fullName ASC
            """)
    List<Doctor> findByFilters(
            @Param("specialtyId") UUID specialtyId,
            @Param("active") Boolean active,
            @Param("search") String search
    );
}
