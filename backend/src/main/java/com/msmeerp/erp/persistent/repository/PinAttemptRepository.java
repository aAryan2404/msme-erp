package com.msmeerp.erp.persistent.repository;

import com.msmeerp.erp.persistent.entity.PinAttempt;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PinAttemptRepository extends JpaRepository<PinAttempt, UUID> {

    long countByEmployeeIdAndSucceededFalseAndAttemptedAtAfter(UUID employeeId, OffsetDateTime since);
}
