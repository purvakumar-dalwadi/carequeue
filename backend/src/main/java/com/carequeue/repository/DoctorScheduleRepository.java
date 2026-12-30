package com.carequeue.repository;

import com.carequeue.entity.DoctorSchedule;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DoctorScheduleRepository extends JpaRepository<DoctorSchedule, UUID> {
    List<DoctorSchedule> findAllByDoctorIdOrderByDayOfWeekAscStartTimeAsc(UUID doctorId);

    Optional<DoctorSchedule> findByIdAndDoctorId(UUID id, UUID doctorId);

    List<DoctorSchedule> findAllByDoctorIdAndDayOfWeekAndActiveTrue(UUID doctorId, Short dayOfWeek);
}
