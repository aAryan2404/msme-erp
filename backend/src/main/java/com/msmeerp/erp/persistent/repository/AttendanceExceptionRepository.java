package com.msmeerp.erp.persistent.repository;

import com.msmeerp.erp.domain.AttendanceExceptionStatus;
import com.msmeerp.erp.persistent.entity.AttendanceException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AttendanceExceptionRepository extends JpaRepository<AttendanceException, UUID> {

    // Used before accepting a new IN punch - a non-empty result here means
    // the employee is blocked (confirmed policy: an OPEN exception blocks
    // the next punch-IN until a supervisor/employee resolves it).
    List<AttendanceException> findByEmployeeIdAndStatus(UUID employeeId, AttendanceExceptionStatus status);

    boolean existsByEmployeeIdAndWorkDateAndStatus(
            UUID employeeId, LocalDate workDate, AttendanceExceptionStatus status);
}
