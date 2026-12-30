package com.carequeue.repository;

import com.carequeue.entity.ClinicHoliday;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClinicHolidayRepository extends JpaRepository<ClinicHoliday, UUID> {
    boolean existsByHolidayDate(LocalDate holidayDate);

    List<ClinicHoliday> findAllByOrderByHolidayDateAsc();
}
