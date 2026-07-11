package com.msmeerp.erp.persistent.repository;

import com.msmeerp.erp.persistent.entity.Plant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlantRepository extends JpaRepository<Plant, UUID> {
}
