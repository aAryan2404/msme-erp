package com.msmeerp.erp.persistent.repository;

import com.msmeerp.erp.persistent.entity.Shift;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShiftRepository extends JpaRepository<Shift, UUID> {
}
