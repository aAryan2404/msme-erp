package com.msmeerp.erp.persistent.repository;

import com.msmeerp.erp.persistent.entity.Department;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DepartmentRepository extends JpaRepository<Department, UUID> {
}
