package com.msmeerp.erp.attendance;

import com.msmeerp.erp.attendance.dto.BiometricPunchRequest;
import com.msmeerp.erp.attendance.dto.ExceptionResolutionRequest;
import com.msmeerp.erp.attendance.dto.PinPunchRequest;
import com.msmeerp.erp.attendance.dto.PunchResponse;
import com.msmeerp.erp.attendance.dto.QrPunchRedeemRequest;
import com.msmeerp.erp.attendance.dto.QrTokenRequest;
import com.msmeerp.erp.attendance.dto.QrTokenResponse;
import com.msmeerp.erp.domain.AttendanceExceptionStatus;
import com.msmeerp.erp.domain.PunchMethod;
import com.msmeerp.erp.domain.PunchReason;
import com.msmeerp.erp.domain.PunchType;
import com.msmeerp.erp.persistent.entity.AttendanceDay;
import com.msmeerp.erp.persistent.entity.AttendanceException;
import com.msmeerp.erp.persistent.entity.AttendancePunch;
import com.msmeerp.erp.persistent.entity.Device;
import com.msmeerp.erp.persistent.entity.Employee;
import com.msmeerp.erp.persistent.entity.PinAttempt;
import com.msmeerp.erp.persistent.entity.QrPunchToken;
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
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The one place all three punch tiers (BIOMETRIC/QR/PIN) converge: resolve
 * employee + device, auto-determine IN vs OUT from the employee's last
 * punch that day, reject a new IN if an unresolved AttendanceException
 * blocks them, persist the raw punch, then recompute that day's
 * AttendanceDay rollup. Every public method here ends up calling
 * {@link #finishPunch} - that's deliberate, it's the one path all the
 * shared rules (toggle logic, exception block, rollup recompute) run
 * through regardless of which tier accepted the punch.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AttendanceService {

    // 3 failures within 15 minutes locks PIN-punch for that employee - see
    // recordPinPunch. Matches the design agreed for the weakest punch tier.
    private static final int PIN_MAX_FAILED_ATTEMPTS = 3;
    private static final Duration PIN_LOCKOUT_WINDOW = Duration.ofMinutes(15);

    // ~30-45s single-use QR window (see QrPunchToken's javadoc for why).
    private static final Duration QR_TOKEN_TTL = Duration.ofSeconds(40);

    private final EmployeeRepository employeeRepository;
    private final AppUserRepository appUserRepository;
    private final DeviceRepository deviceRepository;
    private final BiometricEnrollmentRepository biometricEnrollmentRepository;
    private final QrPunchTokenRepository qrPunchTokenRepository;
    private final AttendancePunchRepository attendancePunchRepository;
    private final AttendanceDayRepository attendanceDayRepository;
    private final AttendanceExceptionRepository attendanceExceptionRepository;
    private final PinAttemptRepository pinAttemptRepository;
    private final AttendanceDayRollupCalculator rollupCalculator;
    private final PasswordEncoder passwordEncoder;

    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public PunchResponse recordBiometricPunch(BiometricPunchRequest request) {
        Employee employee = requireEmployee(request.employeeId());
        Device device = requireActiveDevice(request.deviceId());
        if (!device.isHasBiometricReader()) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Device has no biometric reader registered");
        }
        // Integrity check only - the actual fingerprint match already
        // happened on the device against its locally cached templates
        // (see BiometricEnrollment's javadoc). This just guards against a
        // device bug reporting an employeeId that was never enrolled.
        if (!biometricEnrollmentRepository.existsByEmployeeIdAndStatus(employee.getId(), "ACTIVE")) {
            throw new DomainException(
                    HttpStatus.BAD_REQUEST, "Employee has no active biometric enrollment");
        }

        AttendancePunch punch = new AttendancePunch();
        punch.setMatchScore(request.matchScore());
        return finishPunch(employee, device, PunchMethod.BIOMETRIC, request.capturedAt(), null, punch);
    }

    @Transactional
    public QrTokenResponse generateQrToken(QrTokenRequest request) {
        Employee employee = requireEmployee(request.employeeId());

        OffsetDateTime now = OffsetDateTime.now();
        QrPunchToken qrToken = new QrPunchToken();
        qrToken.setTenantId(employee.getTenantId());
        qrToken.setEmployee(employee);
        qrToken.setToken(generateOpaqueToken());
        qrToken.setIssuedAt(now);
        qrToken.setExpiresAt(now.plus(QR_TOKEN_TTL));
        qrToken = qrPunchTokenRepository.save(qrToken);

        return new QrTokenResponse(qrToken.getToken(), qrToken.getExpiresAt());
    }

    @Transactional
    public PunchResponse redeemQrPunch(QrPunchRedeemRequest request) {
        QrPunchToken qrToken =
                qrPunchTokenRepository
                        .findByToken(request.token())
                        .orElseThrow(() -> new DomainException(HttpStatus.BAD_REQUEST, "Invalid QR token"));
        if (qrToken.getUsedAt() != null) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "QR token already used");
        }
        if (qrToken.getExpiresAt().isBefore(OffsetDateTime.now())) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "QR token expired - generate a new one");
        }
        // Marking used BEFORE recording the punch (not after) closes the
        // race where two near-simultaneous redemption requests for the same
        // token could both pass the usedAt==null check above.
        qrToken.setUsedAt(OffsetDateTime.now());
        qrPunchTokenRepository.save(qrToken);

        Employee employee = qrToken.getEmployee();
        Device device = requireActiveDevice(request.deviceId());
        if (!device.isHasCamera()) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Device has no camera to scan a QR code");
        }

        return finishPunch(employee, device, PunchMethod.QR, request.capturedAt(), null, new AttendancePunch());
    }

    @Transactional
    public PunchResponse recordPinPunch(PinPunchRequest request) {
        Employee employee = requireEmployee(request.employeeId());
        Device device = requireActiveDevice(request.deviceId());
        if (!device.isHasCamera()) {
            throw new DomainException(
                    HttpStatus.BAD_REQUEST, "Device has no camera - PIN punches require a photo");
        }

        OffsetDateTime lockoutWindowStart = OffsetDateTime.now().minus(PIN_LOCKOUT_WINDOW);
        long recentFailures =
                pinAttemptRepository.countByEmployeeIdAndSucceededFalseAndAttemptedAtAfter(
                        employee.getId(), lockoutWindowStart);
        if (recentFailures >= PIN_MAX_FAILED_ATTEMPTS) {
            // Deliberately does NOT log another pin_attempt row here - the
            // lockout window is anchored to real verification attempts
            // only, so repeatedly hitting a locked-out endpoint can't keep
            // extending the lockout indefinitely.
            throw new DomainException(
                    HttpStatus.LOCKED,
                    "PIN punch is temporarily locked for this employee after repeated failed attempts");
        }

        if (employee.getPinHash() == null) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Employee has no PIN set");
        }
        boolean matches = passwordEncoder.matches(request.pin(), employee.getPinHash());

        PinAttempt attempt = new PinAttempt();
        attempt.setTenantId(employee.getTenantId());
        attempt.setEmployee(employee);
        attempt.setDevice(device);
        attempt.setSucceeded(matches);
        attempt.setAttemptedAt(OffsetDateTime.now());
        pinAttemptRepository.save(attempt);

        if (!matches) {
            log.warn("PIN punch rejected: incorrect PIN employeeId={} deviceId={}", employee.getId(), device.getId());
            throw new DomainException(HttpStatus.UNAUTHORIZED, "Incorrect PIN");
        }

        AttendancePunch punch = new AttendancePunch();
        punch.setPhotoUrl(request.photoUrl());
        return finishPunch(employee, device, PunchMethod.PIN, request.capturedAt(), request.reason(), punch);
    }

    /**
     * Deliberately does NOT create an AttendancePunch row - attendance_punch
     * is a raw kiosk-device event log (device_id is NOT NULL on it for
     * exactly that reason), and a supervisor's manual correction from the
     * admin portal isn't a device event. Instead this directly patches the
     * AttendanceDay this exception's dangling IN belongs to: adds the
     * duration from that IN to the supervisor-confirmed actual-out-time
     * onto whatever totalHours the real punches already accounted for.
     */
    @Transactional
    public void resolveException(UUID exceptionId, UUID resolvedByUserId, ExceptionResolutionRequest request) {
        AttendanceException exception =
                attendanceExceptionRepository
                        .findById(exceptionId)
                        .orElseThrow(
                                () -> new DomainException(HttpStatus.NOT_FOUND, "Attendance exception not found"));
        if (exception.getStatus() == AttendanceExceptionStatus.RESOLVED) {
            throw new DomainException(HttpStatus.BAD_REQUEST, "Attendance exception is already resolved");
        }

        Employee employee = exception.getEmployee();
        LocalDate workDate = exception.getWorkDate();

        OffsetDateTime windowStart = workDate.atStartOfDay(java.time.ZoneOffset.UTC).toOffsetDateTime();
        OffsetDateTime windowEnd = windowStart.plusDays(1);
        List<AttendancePunch> punches =
                attendancePunchRepository.findByEmployeeIdAndCapturedAtBetweenOrderByCapturedAtAsc(
                        employee.getId(), windowStart, windowEnd);
        if (punches.isEmpty() || punches.get(punches.size() - 1).getPunchType() != PunchType.IN) {
            throw new DomainException(
                    HttpStatus.CONFLICT, "No dangling punch-in found for this exception's work date");
        }
        AttendancePunch danglingIn = punches.get(punches.size() - 1);
        if (!request.actualOutTime().isAfter(danglingIn.getCapturedAt())) {
            throw new DomainException(
                    HttpStatus.BAD_REQUEST, "Actual out time must be after the dangling punch-in's time");
        }

        AttendanceDayRollupCalculator.Rollup rollup = rollupCalculator.compute(punches);
        Duration correction = Duration.between(danglingIn.getCapturedAt(), request.actualOutTime());
        BigDecimal correctedTotal =
                rollup.totalHours()
                        .add(BigDecimal.valueOf(correction.toSeconds())
                                .divide(BigDecimal.valueOf(3600), 2, java.math.RoundingMode.HALF_UP));

        AttendanceDay day =
                attendanceDayRepository
                        .findByEmployeeIdAndWorkDate(employee.getId(), workDate)
                        .orElseThrow(
                                () ->
                                        new DomainException(
                                                HttpStatus.CONFLICT,
                                                "No attendance day record exists for this exception's work date"));
        day.setLastOut(request.actualOutTime());
        day.setTotalHours(correctedTotal);
        day.setStatus(com.msmeerp.erp.domain.AttendanceDayStatus.PRESENT);
        attendanceDayRepository.save(day);

        exception.setStatus(AttendanceExceptionStatus.RESOLVED);
        exception.setResolvedAt(OffsetDateTime.now());
        exception.setResolvedBy(appUserRepository.getReferenceById(resolvedByUserId));
        exception.setResolutionNote(request.resolutionNote());
        attendanceExceptionRepository.save(exception);
    }

    private PunchResponse finishPunch(
            Employee employee,
            Device device,
            PunchMethod method,
            OffsetDateTime capturedAt,
            PunchReason reason,
            AttendancePunch punch) {
        LocalDate workDate = resolveWorkDate(capturedAt);
        PunchType type = determineNextPunchType(employee.getId(), workDate);

        // Only IN is ever blocked - policy is "the employee cannot start a
        // new shift until the last one's missing punch-out is resolved",
        // not "they can never punch again". Resolution itself happens
        // exclusively through resolveException (admin/supervisor action on
        // AttendanceDay directly), never implicitly via a later OUT punch -
        // see resolveException's javadoc for why.
        if (type == PunchType.IN) {
            List<AttendanceException> openExceptions =
                    attendanceExceptionRepository.findByEmployeeIdAndStatus(
                            employee.getId(), AttendanceExceptionStatus.OPEN);
            if (!openExceptions.isEmpty()) {
                throw new DomainException(
                        HttpStatus.CONFLICT,
                        "Employee has an unresolved missing punch-out exception and cannot punch in until it is resolved");
            }
        }

        punch.setTenantId(employee.getTenantId());
        punch.setPlant(employee.getPlant());
        punch.setEmployee(employee);
        punch.setDevice(device);
        punch.setPunchType(type);
        punch.setPunchMethod(method);
        if (type == PunchType.OUT) {
            punch.setPunchReason(reason);
        }
        punch.setCapturedAt(capturedAt);
        punch.setReceivedAt(OffsetDateTime.now());
        punch = attendancePunchRepository.save(punch);

        recomputeAttendanceDay(employee, workDate);

        return new PunchResponse(
                punch.getId(), employee.getId(), punch.getPunchType(), punch.getPunchMethod(), punch.getCapturedAt(), workDate);
    }

    private void recomputeAttendanceDay(Employee employee, LocalDate workDate) {
        OffsetDateTime windowStart = workDate.atStartOfDay(java.time.ZoneOffset.UTC).toOffsetDateTime();
        OffsetDateTime windowEnd = windowStart.plusDays(1);
        List<AttendancePunch> punches =
                attendancePunchRepository.findByEmployeeIdAndCapturedAtBetweenOrderByCapturedAtAsc(
                        employee.getId(), windowStart, windowEnd);

        AttendanceDayRollupCalculator.Rollup rollup = rollupCalculator.compute(punches);

        AttendanceDay day =
                attendanceDayRepository
                        .findByEmployeeIdAndWorkDate(employee.getId(), workDate)
                        .orElseGet(
                                () -> {
                                    AttendanceDay created = new AttendanceDay();
                                    created.setTenantId(employee.getTenantId());
                                    created.setPlant(employee.getPlant());
                                    created.setEmployee(employee);
                                    created.setWorkDate(workDate);
                                    return created;
                                });
        day.setFirstIn(rollup.firstIn());
        day.setLastOut(rollup.lastOut());
        day.setTotalHours(rollup.totalHours());
        day.setStatus(rollup.status());
        attendanceDayRepository.save(day);
    }

    private PunchType determineNextPunchType(UUID employeeId, LocalDate workDate) {
        OffsetDateTime windowStart = workDate.atStartOfDay(java.time.ZoneOffset.UTC).toOffsetDateTime();
        OffsetDateTime windowEnd = windowStart.plusDays(1);
        List<AttendancePunch> punchesToday =
                attendancePunchRepository.findByEmployeeIdAndCapturedAtBetweenOrderByCapturedAtAsc(
                        employeeId, windowStart, windowEnd);
        if (punchesToday.isEmpty()) {
            return PunchType.IN;
        }
        AttendancePunch last = punchesToday.get(punchesToday.size() - 1);
        return last.getPunchType() == PunchType.IN ? PunchType.OUT : PunchType.IN;
    }

    /**
     * work_date is resolved from the punch's own captured_at date, NOT from
     * a shift lookup - deliberately simple for this pass. A night shift
     * that starts before midnight and ends after it will therefore have its
     * OUT punch land on the calendar day after its IN punch, splitting one
     * shift across two AttendanceDay rows, which is wrong. Fixing this
     * properly means resolving the employee's active ShiftAssignment and
     * anchoring work_date to the shift's start date - flagged here as a
     * known gap for whenever that resolution gets wired in, not silently
     * left unmentioned.
     */
    private LocalDate resolveWorkDate(OffsetDateTime capturedAt) {
        // Explicit UTC conversion, not a plain .toLocalDate() - see
        // MissingPunchOutJob's identical conversion for why: an
        // OffsetDateTime's own embedded offset is not stable across a
        // Postgres timestamptz round-trip, so a plain .toLocalDate() here
        // (using whatever offset capturedAt happened to arrive with, e.g.
        // a kiosk's local IST offset) could disagree with what
        // MissingPunchOutJob computes later for the exact same punch after
        // it's been reloaded from the DB. Both call sites must resolve to
        // the same calendar date for the same instant.
        return capturedAt.toInstant().atOffset(java.time.ZoneOffset.UTC).toLocalDate();
    }

    private Employee requireEmployee(UUID employeeId) {
        return employeeRepository
                .findById(employeeId)
                .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Employee not found"));
    }

    private Device requireActiveDevice(UUID deviceId) {
        Device device =
                deviceRepository
                        .findById(deviceId)
                        .orElseThrow(() -> new DomainException(HttpStatus.NOT_FOUND, "Device not found"));
        if (!"ACTIVE".equals(device.getStatus())) {
            throw new DomainException(HttpStatus.FORBIDDEN, "Device is not active");
        }
        return device;
    }

    /**
     * A random opaque token looked up against qr_punch_token, not a signed
     * JWT - there's no offline verification need (the kiosk always calls
     * back to this service to redeem it), so unguessability from
     * SecureRandom is sufficient and avoids a second signing key to manage.
     */
    private String generateOpaqueToken() {
        byte[] bytes = new byte[24];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
