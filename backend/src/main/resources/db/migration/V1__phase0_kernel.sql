-- Phase 0: platform kernel.
--
-- Everything here is either the tenant root itself, or scoped to a tenant
-- via a tenant_id column. tenant_id is deliberately NOT NULL and indexed
-- first on every scoped table - that's what the application-level Hibernate
-- tenant filter (see TenantAwareEntity) relies on to guarantee one tenant
-- can never see another tenant's rows.

create extension if not exists pgcrypto;

-- ---------------------------------------------------------------------
-- Tenant / Plant
-- ---------------------------------------------------------------------

-- The root of isolation. NOT tenant-scoped itself - everything else hangs
-- off this.
create table tenant (
    id          uuid primary key default gen_random_uuid(),
    name        varchar(200) not null,
    slug        varchar(100) not null unique,
    status      varchar(20)  not null default 'ACTIVE',
    plan        varchar(50)  not null default 'TRIAL',
    created_at  timestamptz  not null default now(),
    updated_at  timestamptz  not null default now()
);

-- One row per physical factory/location belonging to a tenant. lat/long is
-- the plant's own registered coordinate, used only for the occasional
-- device-integrity check (comparing a kiosk's live GPS against this), not
-- for per-punch geofencing - see Device.registered_lat/lng below for why
-- punches themselves don't carry live GPS.
create table plant (
    id              uuid primary key default gen_random_uuid(),
    tenant_id       uuid not null references tenant(id),
    code            varchar(30)  not null,
    name            varchar(200) not null,
    address         text,
    timezone        varchar(50)  not null default 'Asia/Kolkata',
    latitude        numeric(9,6),
    longitude       numeric(9,6),
    status          varchar(20)  not null default 'ACTIVE',
    created_at      timestamptz  not null default now(),
    updated_at      timestamptz  not null default now(),
    unique (tenant_id, code)
);
create index idx_plant_tenant on plant (tenant_id);

-- Nullable plant_id: a department can be tenant-wide (e.g. Finance at HQ)
-- or scoped to one plant (e.g. Production at the Delhi plant).
create table department (
    id          uuid primary key default gen_random_uuid(),
    tenant_id   uuid not null references tenant(id),
    plant_id    uuid references plant(id),
    name        varchar(150) not null,
    created_at  timestamptz not null default now()
);
create index idx_department_tenant on department (tenant_id);

create table designation (
    id          uuid primary key default gen_random_uuid(),
    tenant_id   uuid not null references tenant(id),
    name        varchar(150) not null,
    created_at  timestamptz not null default now()
);
create index idx_designation_tenant on designation (tenant_id);

-- ---------------------------------------------------------------------
-- Employee identity + profile split
--
-- `employee` is the ONE identity spine the attendance/kiosk/RBAC/
-- notification kernel resolves a person against, regardless of whether
-- they're permanent staff or a daily-wage worker. Employment-type-specific
-- detail lives in the two profile tables below it, not on this table -
-- that's what keeps this table lean and keeps the attendance kernel from
-- ever needing to know or care which employment type a person is.
-- ---------------------------------------------------------------------

create table employee (
    id                  uuid primary key default gen_random_uuid(),
    tenant_id           uuid not null references tenant(id),
    plant_id            uuid not null references plant(id),
    employee_code       varchar(50) not null,
    first_name          varchar(100) not null,
    last_name           varchar(100),
    phone               varchar(20),
    email               varchar(200),
    date_of_birth       date,
    photo_url           text,
    -- PERMANENT / CONTRACT / DAILY_WAGE / APPRENTICE
    employment_type     varchar(20) not null,
    status              varchar(20) not null default 'ACTIVE',
    created_at          timestamptz not null default now(),
    updated_at          timestamptz not null default now(),
    -- employee_code is unique across the WHOLE tenant (all plants), not
    -- just within one plant - locked in explicitly after discussion, so a
    -- worker's code never collides even if they transfer between plants.
    unique (tenant_id, employee_code)
);
create index idx_employee_tenant on employee (tenant_id);
create index idx_employee_plant on employee (plant_id);

-- 1:1 with employee, only present for employment_type = PERMANENT.
create table employee_profile_permanent (
    employee_id     uuid primary key references employee(id),
    tenant_id       uuid not null references tenant(id),
    designation_id  uuid references designation(id),
    department_id   uuid references department(id),
    date_of_joining date,
    pf_number       varchar(50),
    esi_number      varchar(50),
    bank_account_no varchar(50),
    bank_ifsc       varchar(20),
    created_at      timestamptz not null default now(),
    updated_at      timestamptz not null default now()
);
create index idx_emp_profile_permanent_tenant on employee_profile_permanent (tenant_id);

-- 1:1 with employee, only present for employment_type in (CONTRACT,
-- DAILY_WAGE). contractor_name/license_ref are placeholders for the
-- Contract Labour (Regulation & Abolition) Act compliance register -
-- deliberately not a full LaborContractor entity graph yet, per user's
-- call to keep this a lean tweak rather than a parallel subsystem.
create table employee_profile_contract (
    employee_id         uuid primary key references employee(id),
    tenant_id            uuid not null references tenant(id),
    daily_rate            numeric(10,2),
    contractor_name        varchar(200),
    work_order_period_start date,
    work_order_period_end   date,
    license_ref           varchar(100),
    created_at            timestamptz not null default now(),
    updated_at            timestamptz not null default now()
);
create index idx_emp_profile_contract_tenant on employee_profile_contract (tenant_id);

-- ---------------------------------------------------------------------
-- Login identity, separate from Employee - a Tenant Admin or an external
-- accountant can be a User without being an Employee.
-- ---------------------------------------------------------------------

create table app_user (
    id              uuid primary key default gen_random_uuid(),
    tenant_id       uuid not null references tenant(id),
    employee_id     uuid references employee(id),
    username        varchar(150) not null,
    phone           varchar(20),
    email           varchar(200),
    password_hash   varchar(255) not null,
    status          varchar(20) not null default 'ACTIVE',
    last_login_at   timestamptz,
    created_at      timestamptz not null default now(),
    updated_at      timestamptz not null default now(),
    unique (tenant_id, username)
);
create index idx_app_user_tenant on app_user (tenant_id);

-- ---------------------------------------------------------------------
-- RBAC
-- ---------------------------------------------------------------------

create table role (
    id          uuid primary key default gen_random_uuid(),
    tenant_id   uuid not null references tenant(id),
    name        varchar(100) not null,
    description text,
    created_at  timestamptz not null default now(),
    unique (tenant_id, name)
);
create index idx_role_tenant on role (tenant_id);

-- Permissions are a fixed, tenant-agnostic catalogue shipped by the
-- platform (e.g. HR.ATTENDANCE.VIEW) - not created per-tenant.
create table permission (
    id          uuid primary key default gen_random_uuid(),
    code        varchar(150) not null unique,
    module      varchar(50) not null,
    description text
);

create table role_permission (
    role_id       uuid not null references role(id),
    permission_id uuid not null references permission(id),
    primary key (role_id, permission_id)
);

-- plant_id NULLABLE is what makes RBAC plant-aware: null = tenant-wide role
-- assignment (e.g. Tenant Admin), a set value = scoped to that one plant
-- (e.g. "Plant Manager - Delhi" can't see Gurgaon's data).
create table user_role (
    id          uuid primary key default gen_random_uuid(),
    tenant_id   uuid not null references tenant(id),
    user_id     uuid not null references app_user(id),
    role_id     uuid not null references role(id),
    plant_id    uuid references plant(id),
    created_at  timestamptz not null default now()
);
create index idx_user_role_tenant on user_role (tenant_id);
create index idx_user_role_user on user_role (user_id);

-- ---------------------------------------------------------------------
-- Device (kiosk provisioning)
--
-- A kiosk must be registered here before it can submit punches - this is
-- what makes a stolen/cloned device revocable (flip status) instead of any
-- tablet being implicitly trusted. registered_lat/lng is set once at
-- provisioning and only changed by an explicit admin action (audit-logged)
-- when a kiosk is physically relocated - punches themselves do not carry
-- live per-punch GPS, since a mounted kiosk doesn't move between punches.
-- ---------------------------------------------------------------------

create table device (
    id                  uuid primary key default gen_random_uuid(),
    tenant_id           uuid not null references tenant(id),
    plant_id            uuid not null references plant(id),
    device_uid          varchar(200) not null,
    -- KIOSK_TABLET / MOBILE
    device_type         varchar(20) not null,
    location_label      varchar(150),
    registered_lat       numeric(9,6),
    registered_lng       numeric(9,6),
    has_biometric_reader boolean not null default false,
    has_camera           boolean not null default true,
    status              varchar(20) not null default 'ACTIVE',
    last_seen_at        timestamptz,
    created_at          timestamptz not null default now(),
    updated_at          timestamptz not null default now(),
    unique (tenant_id, device_uid)
);
create index idx_device_tenant on device (tenant_id);
create index idx_device_plant on device (plant_id);

-- ---------------------------------------------------------------------
-- Audit log - append-only, used across every future module, not just HR.
-- ---------------------------------------------------------------------

create table audit_log (
    id              uuid primary key default gen_random_uuid(),
    tenant_id       uuid not null references tenant(id),
    actor_user_id   uuid references app_user(id),
    action          varchar(100) not null,
    entity_type     varchar(100) not null,
    entity_id       uuid,
    before_json     jsonb,
    after_json      jsonb,
    source_device_id uuid references device(id),
    occurred_at     timestamptz not null default now()
);
create index idx_audit_log_tenant on audit_log (tenant_id);
create index idx_audit_log_entity on audit_log (tenant_id, entity_type, entity_id);
