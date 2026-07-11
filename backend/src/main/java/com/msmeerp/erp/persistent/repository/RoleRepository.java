package com.msmeerp.erp.persistent.repository;

import com.msmeerp.erp.persistent.entity.Role;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, UUID> {
}
