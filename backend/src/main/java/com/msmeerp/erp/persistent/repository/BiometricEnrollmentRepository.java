package com.msmeerp.erp.persistent.repository;

import com.msmeerp.erp.persistent.entity.BiometricEnrollment;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BiometricEnrollmentRepository extends JpaRepository<BiometricEnrollment, UUID> {

    boolean existsByEmployeeIdAndStatus(UUID employeeId, String status);
}
