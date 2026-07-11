package com.msmeerp.erp.persistent.repository;

import com.msmeerp.erp.persistent.entity.Device;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeviceRepository extends JpaRepository<Device, UUID> {
}
