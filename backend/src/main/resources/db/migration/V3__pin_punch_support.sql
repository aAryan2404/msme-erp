-- Small, scoped addition needed to actually implement PIN-punch
-- rate-limiting/lockout (agreed design: after ~3 failed attempts in a short
-- window, lock that employee's PIN-punch ability temporarily). Neither
-- V1 nor V2 had anywhere to store a PIN or attempt history.

-- Nullable: PIN is an opt-in kiosk-punch credential, not every employee
-- necessarily has one set (e.g. a permanent employee who always punches by
-- biometric may never set a PIN). Hashed with the same PasswordEncoder bean
-- as app_user.password_hash - never stored or logged in plaintext.
alter table employee add column pin_hash varchar(255);

-- One row per PIN punch attempt (success or failure) - this is what
-- AttendanceService checks ("N failures in the last window = locked") and
-- doubles as a security-relevant audit trail, which a single mutable
-- "failedAttempts" counter on employee would not give us.
create table pin_attempt (
    id           uuid primary key default gen_random_uuid(),
    tenant_id    uuid not null references tenant(id),
    employee_id  uuid not null references employee(id),
    device_id    uuid not null references device(id),
    succeeded    boolean not null,
    attempted_at timestamptz not null default now()
);
create index idx_pin_attempt_tenant on pin_attempt (tenant_id);
create index idx_pin_attempt_employee_time on pin_attempt (employee_id, attempted_at);
