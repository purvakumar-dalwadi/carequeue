package com.carequeue.repository;

import com.carequeue.entity.DoctorScheduleBreak;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DoctorScheduleBreakRepository extends JpaRepository<DoctorScheduleBreak, UUID> {
    Optional<DoctorScheduleBreak> findByIdAndScheduleIdAndScheduleDoctorId(UUID id, UUID scheduleId, UUID doctorId);
}
