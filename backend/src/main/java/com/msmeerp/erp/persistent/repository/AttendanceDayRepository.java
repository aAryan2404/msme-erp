package com.msmeerp.erp.persistent.repository;

import com.msmeerp.erp.persistent.entity.AttendanceDay;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendanceDayRepository extends JpaRepository<AttendanceDay, UUID> {

    Optional<AttendanceDay> findByEmployeeIdAndWorkDate(UUID employeeId, LocalDate workDate);
}
