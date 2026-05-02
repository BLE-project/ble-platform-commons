# terrio-platform-commons

Shared Quarkus library that extracts cross-cutting concerns repeated across the Terrio backend fleet (9 microservices). Sprint gamma deliverable, version `0.1.0-SNAPSHOT`.

## Why

Pre-Sprint-gamma the fleet had 3+ divergent error envelopes, 4+ pagination shapes, and 5 different `parseTenantId` helpers. This library defines one canonical version of each, so the next bug fix is N=1 instead of N=fleet.

## Scope

| Package | Class | Responsibility |
|---|---|---|
| `com.ble.commons.api` | `ApiError` | canonical `{ error: { code, message, details, trace_id } }` record |
| `com.ble.commons.api` | `GlobalExceptionMapper` | UnauthorizedException / ForbiddenException / ConstraintViolationException / WebApplicationException / Exception → `ApiError` |
| `com.ble.commons.api` | `PagedResponse<T>` / `@Paged` | canonical `{ items, page, size, total, total_pages }` envelope |
| `com.ble.commons.tracing` | `CorrelationIdFilter` | mints + echoes `X-Request-Id`; emits `X-Response-Time` |
| `com.ble.commons.tracing` | `PropagatingClientHeadersFactory` | `Authorization` + `X-Tenant-Id` + `X-Request-Id` auto-forward on `@RegisterRestClient` |
| `com.ble.commons.tenant` | `TenantContext` / `TenantContextFilter` | `X-Tenant-Id` header → request-scoped bean; configurable enforcement prefix and exempt paths |
| `com.ble.commons.tenant` | `RlsTenantBinder` | binds `app.current_tenant` Postgres GUC for RLS; replaces 4 duplicates |
| `com.ble.commons.tenant` | `@TenantBound` + `TenantBoundInterceptor` | auto-invokes `RlsTenantBinder.bind(...)` on annotated services — closes ADR-008 cleanup item |
| `com.ble.commons.observability` | `SloMetrics` | abstract base wiring canonical Micrometer counters / latency timer |

## Out of scope (intentionally)

- Auth-specific concerns — these stay in `ble-auth-common` (JWT claims, BleSecurityContext, RBAC, audit logger).
- Domain-specific DTOs — stay in service repos.
- AsyncAPI / OpenAPI specs — stay in `terrio-platform-spec`.

## Adding it to a service

```xml
<dependency>
  <groupId>com.ble</groupId>
  <artifactId>terrio-platform-commons</artifactId>
  <version>0.1.0-SNAPSHOT</version>
</dependency>
```

Plus, in `application.properties`:

```properties
quarkus.index-dependency.commons.group-id=com.ble
quarkus.index-dependency.commons.artifact-id=terrio-platform-commons

# Optional: tune tenant enforcement (defaults shown)
ble.commons.tenant.enforce-prefix=v1/
ble.commons.tenant.exempt-paths=
```

Then delete the per-service duplicates of `ApiError`, `GlobalExceptionMapper`, `RlsTenantBinder`, `TenantContext`, `TenantContextFilter`, `CorrelationIdFilter`, and any inline `parseTenantId(...)` helpers. See `INTEGRATION.md` for the per-service migration runbook.

## Versioning policy

- `0.1.x` — Sprint gamma alpha, breaking changes allowed.
- `0.2.x` — after the 9-service migration completes (Sprint delta), API stabilizes.
- `1.0.0` — once `ble-auth-common` is folded in or formally separated.

## See also

- ADR-008 multi-tenant Postgres sharding — `terrio-platform-docs/01_architecture/ADR-008-multi-tenant-postgres-sharding.md`
- Sprint gamma handoff — `terrio-platform-docs/06_operations/sprint-handoffs/sprint-gamma-2026-05-02.md`
