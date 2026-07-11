# MSME ERP

A generic, multi-tenant ERP kernel. Corrugated box manufacturing is the first
configured vertical (attendance/HR is the first module); the schema and
kernel (tenant, plant, RBAC, device registry) are designed to be reused for
other MSME verticals later without a rewrite.

This README is operational only - "how do I run this locally." Feature docs
and architecture notes are written up at the end of each build phase, not
continuously, so they land when there's something stable to describe.

## Prerequisites

- **Java 21** (JDK, Temurin recommended)
- **Maven** (or use the repo's own `mvn` if you don't have one globally)
- **Node.js 20+ LTS** and **pnpm 9+** (`corepack enable && corepack prepare pnpm@9 --activate`)
- **Rancher Desktop**, with the **`dockerd (moby)`** container engine selected
  in Preferences → Container Engine (not `containerd`). The backend's test
  suite uses Testcontainers, which needs a standard Docker-API-compatible
  socket - `containerd` alone will not work here.

## Backend

```bash
cd /home/aj/Desktop/aditriproj/msme-erp

# 1. start local Postgres (only needed for `spring-boot:run` - the test
#    suite starts its own throwaway Postgres via Testcontainers)
docker-compose up -d

# 2. run the app
cd backend
mvn spring-boot:run
```

- API docs (Swagger UI): http://localhost:8080/docs
- Run the full test suite + coverage check: `mvn verify` (from `backend/`)
- Local Postgres default credentials: db `msme_erp`, user/password `msme_erp` (see `docker-compose.yml`)

## Frontend

Two apps in a pnpm workspace: `apps/admin` (admin/HR dashboard, laptop/phone)
and `apps/kiosk` (shop-floor attendance kiosk, tablet). A shared
`packages/api-client` package will hold the typed API client generated from
the backend's OpenAPI spec once there are real endpoints to generate against.

```bash
pnpm install

pnpm dev:admin   # http://localhost:5173
pnpm dev:kiosk   # http://localhost:5174 (Vite will pick the next free port)
```

Both are scaffolded but not yet wired to the backend beyond a dev proxy for
`/api` → `http://localhost:8080`.

## What exists right now

- **Backend**: multi-tenant kernel schema (tenant/plant/employee incl. the
  permanent-vs-contract profile split/RBAC/device registry) as Flyway
  migrations, tenant isolation enforced via a Hibernate filter, JWT-based
  auth, and the attendance/HR schema (shifts, punches, exceptions, leave).
  Business logic for actually recording a punch, computing `attendance_day`
  rollups, and the anomaly/notification rules is **not built yet** - only
  the schema and the auth/tenant kernel exist so far.
- **Frontend**: both apps are empty shells proving the build/PWA/AntD wiring
  works. No screens, no API calls yet. PWA manifests exist but have no icon
  assets yet, so "Add to Home Screen" won't work until real icons are added.
