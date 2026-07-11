package com.msmeerp.erp.persistent.repository;

import com.msmeerp.erp.persistent.entity.ShiftAssignment;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShiftAssignmentRepository extends JpaRepository<ShiftAssignment, UUID> {
}
