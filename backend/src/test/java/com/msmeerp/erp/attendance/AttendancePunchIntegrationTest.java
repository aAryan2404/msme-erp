package com.msmeerp.erp.attendance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.msmeerp.erp.AbstractIntegrationTest;
import com.msmeerp.erp.attendance.dto.BiometricPunchRequest;
import com.msmeerp.erp.config.TenantContext;
import com.msmeerp.erp.domain.AttendanceDayStatus;
import com.msmeerp.erp.domain.AttendanceExceptionStatus;
import com.msmeerp.erp.domain.EmploymentType;
import com.msmeerp.erp.domain.PunchType;
import com.msmeerp.erp.persistent.entity.AttendanceDay;
import com.msmeerp.erp.persistent.entity.AttendancePunch;
import com.msmeerp.erp.persistent.entity.BiometricEnrollment;
import com.msmeerp.erp.persistent.entity.Device;
import com.msmeerp.erp.persistent.entity.Employee;
import com.msmeerp.erp.persistent.entity.Plant;
import com.msmeerp.erp.persistent.entity.Tenant;
import com.msmeerp.erp.persistent.repository.AttendanceDayRepository;
import com.msmeerp.erp.persistent.repository.AttendanceExceptionRepository;
import com.msmeerp.erp.persistent.repository.AttendancePunchRepository;
import com.msmeerp.erp.persistent.repository.BiometricEnrollmentRepository;
import com.msmeerp.erp.persistent.repository.DeviceRepository;
import com.msmeerp.erp.persistent.repository.EmployeeRepository;
import com.msmeerp.erp.persistent.repository.PlantRepository;
import com.msmeerp.erp.persistent.repository.TenantRepository;
import com.msmeerp.erp.web.DomainException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;

/**
 * Exercises AttendanceService against a real Postgres (Testcontainers), end
 * to end: two real biometric punches producing a correct AttendanceDay
 * rollup, and the missing-punch-out job actually blocking a subsequent
 * punch-in - the two behaviours AttendanceServiceTest can only assert via
 * mocked repository calls, not prove against real persisted state.
 */
class AttendancePunchIntegrationTest extends AbstractIntegrationTest {

    @Autowired private TenantRepository tenantRepository;
    @Autowired private PlantRepository plantRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private DeviceRepository deviceRepository;
    @Autowired private BiometricEnrollmentRepository biometricEnrollmentRepository;
    @Autowired private AttendanceDayRepository attendanceDayRepository;
    @Autowired private AttendancePunchRepository attendancePunchRepository;
    @Autowired private AttendanceExceptionRepository attendanceExceptionRepository;
    @Autowired private AttendanceService attendanceService;
    @Autowired private MissingPunchOutJob missingPunchOutJob;

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void twoBiometricPunches_produceACorrectAttendanceDayRollup() {
        Tenant tenant = saveTenant();
        Plant plant = savePlant(tenant);
        Employee employee = saveEmployee(tenant, plant);
        Device device = saveDevice(tenant, plant);
        saveActiveBiometricEnrollment(tenant, employee);
        TenantContext.setCurrentTenantId(tenant.getId());

        OffsetDateTime in = OffsetDateTime.now().minusHours(4);
        OffsetDateTime out = OffsetDateTime.now();

        var inResponse =
                attendanceService.recordBiometricPunch(
                        new BiometricPunchRequest(employee.getId(), device.getId(), in, null));
        var outResponse =
                attendanceService.recordBiometricPunch(
                        new BiometricPunchRequest(employee.getId(), device.getId(), out, null));

        assertThat(inResponse.punchType()).isEqualTo(PunchType.IN);
        assertThat(outResponse.punchType()).isEqualTo(PunchType.OUT);

        AttendanceDay day =
                attendanceDayRepository.findByEmployeeIdAndWorkDate(employee.getId(), in.toLocalDate()).orElseThrow();
        assertThat(day.getStatus()).isEqualTo(AttendanceDayStatus.PRESENT);
        assertThat(day.getTotalHours()).isCloseTo(new BigDecimal("4.00"), org.assertj.core.data.Offset.offset(new BigDecimal("0.05")));
    }

    @Test
    void danglingPunchIn_getsFlaggedByTheJob_andThenBlocksTheNextPunchIn() {
        Tenant tenant = saveTenant();
        Plant plant = savePlant(tenant);
        Employee employee = saveEmployee(tenant, plant);
        Device device = saveDevice(tenant, plant);
        saveActiveBiometricEnrollment(tenant, employee);

        // A punch-in from well over the job's 14h dangling threshold ago,
        // with deliberately no matching OUT - simulates a worker who
        // genuinely never punched out.
        AttendancePunch danglingIn = new AttendancePunch();
        danglingIn.setTenantId(tenant.getId());
        danglingIn.setPlant(plant);
        danglingIn.setEmployee(employee);
        danglingIn.setDevice(device);
        danglingIn.setPunchType(PunchType.IN);
        danglingIn.setPunchMethod(com.msmeerp.erp.domain.PunchMethod.BIOMETRIC);
        OffsetDateTime capturedAt = OffsetDateTime.now().minusHours(20);
        danglingIn.setCapturedAt(capturedAt);
        danglingIn.setReceivedAt(capturedAt);
        attendancePunchRepository.save(danglingIn);

        missingPunchOutJob.flagMissingPunchOuts();

        TenantContext.setCurrentTenantId(tenant.getId());
        var openExceptions =
                attendanceExceptionRepository.findByEmployeeIdAndStatus(
                        employee.getId(), AttendanceExceptionStatus.OPEN);
        assertThat(openExceptions).hasSize(1);
        // UTC, not capturedAt.toLocalDate() - matches the deterministic
        // UTC conversion MissingPunchOutJob now uses precisely because a
        // plain .toLocalDate() is not stable across the Postgres
        // timestamptz round-trip this punch just went through.
        assertThat(openExceptions.get(0).getWorkDate())
                .isEqualTo(capturedAt.toInstant().atOffset(java.time.ZoneOffset.UTC).toLocalDate());

        assertThatThrownBy(
                        () ->
                                attendanceService.recordBiometricPunch(
                                        new BiometricPunchRequest(
                                                employee.getId(), device.getId(), OffsetDateTime.now(), null)))
                .isInstanceOf(DomainException.class)
                .satisfies(ex -> assertThat(((DomainException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void runningTheJobTwice_doesNotCreateADuplicateExceptionForTheSameDanglingPunch() {
        Tenant tenant = saveTenant();
        Plant plant = savePlant(tenant);
        Employee employee = saveEmployee(tenant, plant);
        Device device = saveDevice(tenant, plant);

        AttendancePunch danglingIn = new AttendancePunch();
        danglingIn.setTenantId(tenant.getId());
        danglingIn.setPlant(plant);
        danglingIn.setEmployee(employee);
        danglingIn.setDevice(device);
        danglingIn.setPunchType(PunchType.IN);
        danglingIn.setPunchMethod(com.msmeerp.erp.domain.PunchMethod.BIOMETRIC);
        OffsetDateTime capturedAt = OffsetDateTime.now().minusHours(20);
        danglingIn.setCapturedAt(capturedAt);
        danglingIn.setReceivedAt(capturedAt);
        attendancePunchRepository.save(danglingIn);

        missingPunchOutJob.flagMissingPunchOuts();
        missingPunchOutJob.flagMissingPunchOuts();

        TenantContext.setCurrentTenantId(tenant.getId());
        assertThat(
                        attendanceExceptionRepository.findByEmployeeIdAndStatus(
                                employee.getId(), AttendanceExceptionStatus.OPEN))
                .hasSize(1);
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

    private Employee saveEmployee(Tenant tenant, Plant plant) {
        Employee employee = new Employee();
        employee.setTenantId(tenant.getId());
        employee.setPlant(plant);
        employee.setEmployeeCode("EMP-" + UUID.randomUUID());
        employee.setFirstName("Test");
        employee.setEmploymentType(EmploymentType.PERMANENT);
        employee.setStatus("ACTIVE");
        return employeeRepository.save(employee);
    }

    private Device saveDevice(Tenant tenant, Plant plant) {
        Device device = new Device();
        device.setTenantId(tenant.getId());
        device.setPlant(plant);
        device.setDeviceUid("kiosk-" + UUID.randomUUID());
        device.setDeviceType("KIOSK_TABLET");
        device.setStatus("ACTIVE");
        device.setHasBiometricReader(true);
        device.setHasCamera(true);
        return deviceRepository.save(device);
    }

    private void saveActiveBiometricEnrollment(Tenant tenant, Employee employee) {
        BiometricEnrollment enrollment = new BiometricEnrollment();
        enrollment.setTenantId(tenant.getId());
        enrollment.setEmployee(employee);
        enrollment.setTemplateReference("template-ref-" + UUID.randomUUID());
        enrollment.setEnrolledAt(OffsetDateTime.now());
        enrollment.setStatus("ACTIVE");
        biometricEnrollmentRepository.save(enrollment);
    }
}
