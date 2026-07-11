package com.msmeerp.erp.persistent;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.msmeerp.erp.AbstractIntegrationTest;
import com.msmeerp.erp.persistent.entity.AppUser;
import com.msmeerp.erp.persistent.entity.AuditLog;
import com.msmeerp.erp.persistent.entity.Device;
import com.msmeerp.erp.persistent.entity.Plant;
import com.msmeerp.erp.persistent.entity.Tenant;
import com.msmeerp.erp.persistent.repository.AppUserRepository;
import com.msmeerp.erp.persistent.repository.AuditLogRepository;
import com.msmeerp.erp.persistent.repository.DeviceRepository;
import com.msmeerp.erp.persistent.repository.PlantRepository;
import com.msmeerp.erp.persistent.repository.TenantRepository;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Device is the kiosk-provisioning entity; AuditLog is the one entity in
 * the kernel with jsonb columns (before_json/after_json, mapped via
 * @JdbcTypeCode(SqlTypes.JSON)) - that mapping is worth verifying against
 * real Postgres, not just trusted, since it's the trickiest part of that
 * entity's schema mapping.
 */
class DeviceAndAuditLogIntegrationTest extends AbstractIntegrationTest {

    @Autowired private TenantRepository tenantRepository;
    @Autowired private PlantRepository plantRepository;
    @Autowired private DeviceRepository deviceRepository;
    @Autowired private AppUserRepository appUserRepository;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void device_roundTripsFlagsAndDefaults() {
        Tenant tenant = saveTenant();
        Plant plant = savePlant(tenant);

        Device device = new Device();
        device.setTenantId(tenant.getId());
        device.setPlant(plant);
        device.setDeviceUid("KIOSK-001");
        device.setDeviceType("KIOSK_TABLET");
        device.setHasBiometricReader(true);
        Device saved = deviceRepository.save(device);

        Device reloaded = deviceRepository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getDeviceUid()).isEqualTo("KIOSK-001");
        assertThat(reloaded.isHasBiometricReader()).isTrue();
        assertThat(reloaded.isHasCamera()).isTrue();
        assertThat(reloaded.getStatus()).isEqualTo("ACTIVE");
        assertThat(reloaded.getPlant().getId()).isEqualTo(plant.getId());
    }

    @Test
    void auditLog_roundTripsJsonbBeforeAndAfterSnapshots() throws Exception {
        Tenant tenant = saveTenant();
        Plant plant = savePlant(tenant);
        AppUser actor = saveAppUser(tenant);
        Device device = saveDevice(tenant, plant);

        AuditLog auditLog = new AuditLog();
        auditLog.setTenantId(tenant.getId());
        auditLog.setActorUser(actor);
        auditLog.setAction("EMPLOYEE_STATUS_CHANGED");
        auditLog.setEntityType("Employee");
        auditLog.setEntityId(UUID.randomUUID());
        auditLog.setBeforeJson("{\"status\":\"ACTIVE\"}");
        auditLog.setAfterJson("{\"status\":\"INACTIVE\"}");
        auditLog.setSourceDevice(device);
        AuditLog saved = auditLogRepository.save(auditLog);

        AuditLog reloaded = auditLogRepository.findById(saved.getId()).orElseThrow();

        assertThat(reloaded.getOccurredAt()).isNotNull();
        assertThat(reloaded.getActorUser().getId()).isEqualTo(actor.getId());
        assertThat(reloaded.getSourceDevice().getId()).isEqualTo(device.getId());
        // Compared as parsed JSON, not raw strings - Postgres's jsonb
        // column reformats whitespace on storage, so an exact string
        // match would be a false negative here, not a real bug.
        assertThat(readJson(reloaded.getBeforeJson())).isEqualTo(Map.of("status", "ACTIVE"));
        assertThat(readJson(reloaded.getAfterJson())).isEqualTo(Map.of("status", "INACTIVE"));
    }

    private Map<?, ?> readJson(String json) throws Exception {
        return objectMapper.readValue(json, Map.class);
    }

    private Tenant saveTenant() {
        Tenant tenant = new Tenant();
        String slug = "tenant-" + UUID.randomUUID();
        tenant.setName(slug);
        tenant.setSlug(slug);
        tenant.setStatus("ACTIVE");
        tenant.setPlan("TRIAL");
        return tenantRepository.save(tenant);
    }

    private Plant savePlant(Tenant tenant) {
        Plant plant = new Plant();
        plant.setTenantId(tenant.getId());
        plant.setCode("MAIN");
        plant.setName("Main Plant");
        return plantRepository.save(plant);
    }

    private AppUser saveAppUser(Tenant tenant) {
        AppUser user = new AppUser();
        user.setTenantId(tenant.getId());
        user.setUsername("actor-" + UUID.randomUUID());
        user.setPasswordHash("bcrypt-hash");
        user.setStatus("ACTIVE");
        return appUserRepository.save(user);
    }

    private Device saveDevice(Tenant tenant, Plant plant) {
        Device device = new Device();
        device.setTenantId(tenant.getId());
        device.setPlant(plant);
        device.setDeviceUid("KIOSK-" + UUID.randomUUID());
        device.setDeviceType("KIOSK_TABLET");
        return deviceRepository.save(device);
    }
}
