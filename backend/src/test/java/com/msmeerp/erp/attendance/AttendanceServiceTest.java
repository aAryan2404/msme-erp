package com.msmeerp.erp.attendance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.msmeerp.erp.attendance.dto.BiometricPunchRequest;
import com.msmeerp.erp.attendance.dto.PinPunchRequest;
import com.msmeerp.erp.attendance.dto.PunchResponse;
import com.msmeerp.erp.domain.AttendanceExceptionStatus;
import com.msmeerp.erp.domain.PunchType;
import com.msmeerp.erp.persistent.entity.AttendanceDay;
import com.msmeerp.erp.persistent.entity.AttendanceException;
import com.msmeerp.erp.persistent.entity.AttendancePunch;
import com.msmeerp.erp.persistent.entity.Device;
import com.msmeerp.erp.persistent.entity.Employee;
import com.msmeerp.erp.persistent.entity.Plant;
import com.msmeerp.erp.persistent.repository.AppUserRepository;
import com.msmeerp.erp.persistent.repository.AttendanceDayRepository;
import com.msmeerp.erp.persistent.repository.AttendanceExceptionRepository;
import com.msmeerp.erp.persistent.repository.AttendancePunchRepository;
import com.msmeerp.erp.persistent.repository.BiometricEnrollmentRepository;
import com.msmeerp.erp.persistent.repository.DeviceRepository;
import com.msmeerp.erp.persistent.repository.EmployeeRepository;
import com.msmeerp.erp.persistent.repository.PinAttemptRepository;
import com.msmeerp.erp.persistent.repository.QrPunchTokenRepository;
import com.msmeerp.erp.web.DomainException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Focused on the rules that live in AttendanceService itself (IN/OUT
 * toggling, PIN lockout, the exception-blocks-next-IN policy) - the actual
 * cross-tenant/DB-constraint behaviour is Testcontainers territory, not
 * this class. AttendanceDayRollupCalculator is used for real (not mocked)
 * since it's pure logic with no dependencies of its own - see
 * AttendanceDayRollupCalculatorTest for its exhaustive coverage.
 */
@ExtendWith(MockitoExtension.class)
class AttendanceServiceTest {

    @Mock private EmployeeRepository employeeRepository;
    @Mock private AppUserRepository appUserRepository;
    @Mock private DeviceRepository deviceRepository;
    @Mock private BiometricEnrollmentRepository biometricEnrollmentRepository;
    @Mock private QrPunchTokenRepository qrPunchTokenRepository;
    @Mock private AttendancePunchRepository attendancePunchRepository;
    @Mock private AttendanceDayRepository attendanceDayRepository;
    @Mock private AttendanceExceptionRepository attendanceExceptionRepository;
    @Mock private PinAttemptRepository pinAttemptRepository;
    @Mock private PasswordEncoder passwordEncoder;

    private AttendanceService attendanceService;

    private UUID employeeId;
    private UUID deviceId;
    private Employee employee;
    private Device device;

    @BeforeEach
    void setUp() {
        attendanceService =
                new AttendanceService(
                        employeeRepository,
                        appUserRepository,
                        deviceRepository,
                        biometricEnrollmentRepository,
                        qrPunchTokenRepository,
                        attendancePunchRepository,
                        attendanceDayRepository,
                        attendanceExceptionRepository,
                        pinAttemptRepository,
                        new AttendanceDayRollupCalculator(),
                        passwordEncoder);

        UUID tenantId = UUID.randomUUID();
        employeeId = UUID.randomUUID();
        deviceId = UUID.randomUUID();

        Plant plant = new Plant();
        plant.setId(UUID.randomUUID());
        plant.setTenantId(tenantId);

        employee = new Employee();
        employee.setId(employeeId);
        employee.setTenantId(tenantId);
        employee.setPlant(plant);

        device = new Device();
        device.setId(deviceId);
        device.setTenantId(tenantId);
        device.setStatus("ACTIVE");
        device.setHasBiometricReader(true);
        device.setHasCamera(true);
    }

    /** Shared by the two tests that actually get far enough to persist something. */
    private void stubSuccessfulSaves() {
        when(attendancePunchRepository.save(any(AttendancePunch.class)))
                .thenAnswer(
                        invocation -> {
                            AttendancePunch punch = invocation.getArgument(0);
                            if (punch.getId() == null) {
                                punch.setId(UUID.randomUUID());
                            }
                            return punch;
                        });
        when(attendanceDayRepository.save(any(AttendanceDay.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void recordBiometricPunch_firstPunchOfDay_isIn() {
        stubSuccessfulSaves();
        when(employeeRepository.findById(employeeId)).thenReturn(Optional.of(employee));
        when(deviceRepository.findById(deviceId)).thenReturn(Optional.of(device));
        when(biometricEnrollmentRepository.existsByEmployeeIdAndStatus(employeeId, "ACTIVE")).thenReturn(true);
        when(attendanceExceptionRepository.findByEmployeeIdAndStatus(employeeId, AttendanceExceptionStatus.OPEN))
                .thenReturn(List.of());
        // No prior punches today, for both the toggle-decision query and
        // the rollup-recompute query that runs after the punch is saved.
        when(attendancePunchRepository.findByEmployeeIdAndCapturedAtBetweenOrderByCapturedAtAsc(
                        eq(employeeId), any(), any()))
                .thenReturn(List.of());
        when(attendanceDayRepository.findByEmployeeIdAndWorkDate(eq(employeeId), any())).thenReturn(Optional.empty());

        OffsetDateTime capturedAt = OffsetDateTime.of(2026, 1, 15, 9, 0, 0, 0, ZoneOffset.UTC);
        PunchResponse response =
                attendanceService.recordBiometricPunch(
                        new BiometricPunchRequest(employeeId, deviceId, capturedAt, null));

        assertThat(response.punchType()).isEqualTo(PunchType.IN);
    }

    @Test
    void recordBiometricPunch_secondPunchOfDay_isOutAndRollsUpFourHours() {
        stubSuccessfulSaves();
        when(employeeRepository.findById(employeeId)).thenReturn(Optional.of(employee));
        when(deviceRepository.findById(deviceId)).thenReturn(Optional.of(device));
        when(biometricEnrollmentRepository.existsByEmployeeIdAndStatus(employeeId, "ACTIVE")).thenReturn(true);
        // No stub for attendanceExceptionRepository.findByEmployeeIdAndStatus
        // here - the block-check only runs for an IN, and this punch
        // resolves to OUT, so it's never called for this test.
        when(attendanceDayRepository.findByEmployeeIdAndWorkDate(eq(employeeId), any())).thenReturn(Optional.empty());

        AttendancePunch morningIn = new AttendancePunch();
        morningIn.setPunchType(PunchType.IN);
        morningIn.setCapturedAt(OffsetDateTime.of(2026, 1, 15, 9, 0, 0, 0, ZoneOffset.UTC));

        OffsetDateTime outAt = OffsetDateTime.of(2026, 1, 15, 13, 0, 0, 0, ZoneOffset.UTC);

        // First call (toggle decision, before the new punch is saved) sees
        // only the morning IN. Second call (rollup recompute, after save)
        // sees both punches - Mockito's consecutive-stub form models that.
        when(attendancePunchRepository.findByEmployeeIdAndCapturedAtBetweenOrderByCapturedAtAsc(
                        eq(employeeId), any(), any()))
                .thenReturn(List.of(morningIn))
                .thenAnswer(
                        invocation -> {
                            AttendancePunch out = new AttendancePunch();
                            out.setPunchType(PunchType.OUT);
                            out.setCapturedAt(outAt);
                            return List.of(morningIn, out);
                        });

        PunchResponse response =
                attendanceService.recordBiometricPunch(
                        new BiometricPunchRequest(employeeId, deviceId, outAt, null));

        assertThat(response.punchType()).isEqualTo(PunchType.OUT);

        ArgumentCaptor<AttendanceDay> dayCaptor = ArgumentCaptor.forClass(AttendanceDay.class);
        verify(attendanceDayRepository).save(dayCaptor.capture());
        assertThat(dayCaptor.getValue().getTotalHours()).isEqualByComparingTo(new BigDecimal("4.00"));
        assertThat(dayCaptor.getValue().getLastOut()).isEqualTo(outAt);
    }

    @Test
    void recordBiometricPunch_rejectsWhenDeviceHasNoBiometricReader() {
        device.setHasBiometricReader(false);
        when(employeeRepository.findById(employeeId)).thenReturn(Optional.of(employee));
        when(deviceRepository.findById(deviceId)).thenReturn(Optional.of(device));

        assertThatThrownBy(
                        () ->
                                attendanceService.recordBiometricPunch(
                                        new BiometricPunchRequest(employeeId, deviceId, OffsetDateTime.now(), null)))
                .isInstanceOf(DomainException.class)
                .satisfies(ex -> assertThat(((DomainException) ex).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        verify(attendancePunchRepository, never()).save(any());
    }

    @Test
    void recordBiometricPunch_rejectsWithNoActiveBiometricEnrollment() {
        when(employeeRepository.findById(employeeId)).thenReturn(Optional.of(employee));
        when(deviceRepository.findById(deviceId)).thenReturn(Optional.of(device));
        when(biometricEnrollmentRepository.existsByEmployeeIdAndStatus(employeeId, "ACTIVE")).thenReturn(false);

        assertThatThrownBy(
                        () ->
                                attendanceService.recordBiometricPunch(
                                        new BiometricPunchRequest(employeeId, deviceId, OffsetDateTime.now(), null)))
                .isInstanceOf(DomainException.class);

        verify(attendancePunchRepository, never()).save(any());
    }

    @Test
    void recordBiometricPunch_blockedByOpenAttendanceException() {
        when(employeeRepository.findById(employeeId)).thenReturn(Optional.of(employee));
        when(deviceRepository.findById(deviceId)).thenReturn(Optional.of(device));
        when(biometricEnrollmentRepository.existsByEmployeeIdAndStatus(employeeId, "ACTIVE")).thenReturn(true);
        // No punches yet today -> the toggle decision resolves to IN, which
        // is exactly the case the open-exception block applies to.
        when(attendancePunchRepository.findByEmployeeIdAndCapturedAtBetweenOrderByCapturedAtAsc(
                        eq(employeeId), any(), any()))
                .thenReturn(List.of());
        when(attendanceExceptionRepository.findByEmployeeIdAndStatus(employeeId, AttendanceExceptionStatus.OPEN))
                .thenReturn(List.of(new AttendanceException()));

        assertThatThrownBy(
                        () ->
                                attendanceService.recordBiometricPunch(
                                        new BiometricPunchRequest(employeeId, deviceId, OffsetDateTime.now(), null)))
                .isInstanceOf(DomainException.class)
                .satisfies(ex -> assertThat(((DomainException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));

        verify(attendancePunchRepository, never()).save(any());
    }

    @Test
    void recordPinPunch_locksOutAfterThreeRecentFailedAttempts() {
        when(employeeRepository.findById(employeeId)).thenReturn(Optional.of(employee));
        when(deviceRepository.findById(deviceId)).thenReturn(Optional.of(device));
        when(pinAttemptRepository.countByEmployeeIdAndSucceededFalseAndAttemptedAtAfter(eq(employeeId), any()))
                .thenReturn(3L);

        assertThatThrownBy(
                        () ->
                                attendanceService.recordPinPunch(
                                        new PinPunchRequest(
                                                employeeId, deviceId, "1234", OffsetDateTime.now(), "photo.jpg", null)))
                .isInstanceOf(DomainException.class)
                .satisfies(ex -> assertThat(((DomainException) ex).getStatus()).isEqualTo(HttpStatus.LOCKED));

        // The lockout gate short-circuits before ever checking the PIN -
        // proving a locked-out caller can't even probe whether a guessed
        // PIN would have been correct.
        verify(passwordEncoder, never()).matches(anyString(), anyString());
        verify(pinAttemptRepository, never()).save(any());
    }

    @Test
    void recordPinPunch_incorrectPin_recordsFailedAttemptAndRejects() {
        employee.setPinHash("bcrypt-hash");
        when(employeeRepository.findById(employeeId)).thenReturn(Optional.of(employee));
        when(deviceRepository.findById(deviceId)).thenReturn(Optional.of(device));
        when(pinAttemptRepository.countByEmployeeIdAndSucceededFalseAndAttemptedAtAfter(eq(employeeId), any()))
                .thenReturn(0L);
        when(passwordEncoder.matches("0000", "bcrypt-hash")).thenReturn(false);

        assertThatThrownBy(
                        () ->
                                attendanceService.recordPinPunch(
                                        new PinPunchRequest(
                                                employeeId, deviceId, "0000", OffsetDateTime.now(), "photo.jpg", null)))
                .isInstanceOf(DomainException.class)
                .satisfies(ex -> assertThat(((DomainException) ex).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));

        verify(pinAttemptRepository)
                .save(argThat((com.msmeerp.erp.persistent.entity.PinAttempt attempt) -> !attempt.isSucceeded()));
        verify(attendancePunchRepository, never()).save(any());
    }
}
