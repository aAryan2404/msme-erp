package com.msmeerp.erp.persistent.repository;

import com.msmeerp.erp.persistent.entity.AuditLog;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {
}
