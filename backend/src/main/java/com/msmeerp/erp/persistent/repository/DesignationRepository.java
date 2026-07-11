package com.msmeerp.erp.persistent.repository;

import com.msmeerp.erp.persistent.entity.Designation;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DesignationRepository extends JpaRepository<Designation, UUID> {
}
