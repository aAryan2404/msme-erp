# @msme-erp/api-client

Intentionally empty right now.

The plan (agreed in project design discussions, see the backend's `springdoc-openapi`
setup) is to generate this package's types and client functions directly from the
backend's OpenAPI spec, so the frontend and backend contracts can never silently drift:

```bash
# once the backend exposes real endpoints beyond auth:
pnpm --filter @msme-erp/api-client generate
```

Do not hand-write request/response types here once generation is wired up - hand-written
types are exactly the kind of drift this package exists to avoid. Until then, `apps/admin`
and `apps/kiosk` should talk to the backend directly with a thin fetch wrapper rather than
inventing types this package will later overwrite.
