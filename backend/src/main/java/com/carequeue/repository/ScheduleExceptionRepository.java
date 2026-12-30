package com.carequeue.repository;

import com.carequeue.entity.ScheduleException;
import com.carequeue.entity.ScheduleExceptionType;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ScheduleExceptionRepository extends JpaRepository<ScheduleException, UUID> {

    Optional<ScheduleException> findByIdAndDoctorId(UUID id, UUID doctorId);

    List<ScheduleException> findAllByDoctorIdAndExceptionDate(UUID doctorId, LocalDate exceptionDate);

    @Query("""
            SELECT se FROM ScheduleException se
            WHERE se.doctor.id = :doctorId
              AND (:fromDate IS NULL OR se.exceptionDate >= :fromDate)
              AND (:toDate IS NULL OR se.exceptionDate <= :toDate)
              AND (:exceptionType IS NULL OR se.exceptionType = :exceptionType)
            ORDER BY se.exceptionDate ASC, se.startTime ASC
            """)
    List<ScheduleException> findByFilters(
            @Param("doctorId") UUID doctorId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("exceptionType") ScheduleExceptionType exceptionType
    );
}
