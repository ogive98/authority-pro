# Dependency and Boundary Map

**Decision status:** N/A — read-only audit output.
**Delivery status:** PHASE 0 OUTPUT describing the current build, not a target design.
**Document validation status:** DRAFT — awaiting Gate G0 owner approval.
**Factual alignment:** 2026-12-05; observed boundaries and delivery following the
approved ADR-0025 edge only.

**Dated update — 2026-12-22:** the observations below are the dated 2026-12-05
baseline and are not rewritten. Pins and delivery since then: Spring Boot 4.1.4,
Spring Modulith 2.1.3, Angular 22.3.2, Node.js engines `>=24.24.0 <25` with local
Node 24.24.0 / npm 11.21.3, and the dedicated `authority-pro-postgres` container
re-created on `postgres:16.16-alpine` pinned by digest (server version `160016`);
the main database stays at V1. Details are recorded in
`docs/15-FOUNDATION-9.5/CURRENT-STATE.md` section 5.

## 1. Runtime topology (observed)

```mermaid
flowchart LR
  B[Browser] -->|HTTP 127.0.0.1:4200 dev| A[Angular 22.3.0]
  A -->|/api/v1 proxy| S[Spring Boot 4.1.2 :8080]
  S -->|JDBC, restricted runtime role| P[(PostgreSQL 16.15 :5434)]
  S -->|sessions and audit| P
  S -->|CSRF cookie, session cookie| B
```

One Spring Boot process, one Angular build, one dedicated PostgreSQL instance. No
Redis, Kafka, broker, container orchestrator or cloud dependency is present. Sessions
are stored in PostgreSQL through spring-session-jdbc; CSRF uses a readable cookie plus
request header.

## 2. Backend module boundaries

As of 2026-12-05, the Java Modulith contract has five `CLOSED` roots and exactly one
approved edge: `access -> audit::attempt-admission`, decided by
[ADR-0025](../adr/ADR-0025-bounded-attempt-admission.md). Audit publishes the
`com.authoritypro.platform.audit.admission` package as its only named interface; all
other inter-root dependencies remain forbidden and unexported.

| Root | Owns | Migrations |
|---|---|---|
| `tenancy` | tenants, companies, sites, memberships | V1 |
| `audit` | tenant records, control-plane records, security attempts and retention enumeration | V2, V9, V10 |
| `identity` | users, credentials, session store, provisioning, durable login throttle, account lifecycle and password reset | V3, V4, V6, V7, V8 |
| `access` | roles, role permissions, membership roles, scoped grants | V3, V5 |
| `runtime` | compiled component descriptors, protected technical inventory and runtime validation | consumes the V5 inventory permission; no inventory schema |

Inventory is a technical Runtime capability, not stock management or a sixth root.
Support packages outside the roots include `persistence`, `openapi` (test scope)
and `launch` (startup refusal and packaged boundary); `runtime` is not support
outside the module graph.

Enforcement: `PlatformArchitectureTest` asserts exact root names, `CLOSED` module type,
`access` declaring only `audit::attempt-admission`, the other roots declaring no
dependencies, exactly one named interface and one graph edge, no other cross-root
bytecode edges, private package ownership and inward layer direction. Adding any further
inter-module edge requires an approved ADR and a deliberate test change.

This is a Java/bytecode boundary, not proof of SQL ownership isolation. Composition-root
wiring and JDBC adapters still couple contexts through cross-schema SQL. H07 mapped
every schema-qualified access in backend source on 2026-12-05; the map below is
inspection evidence (E2), not a delivered ownership guarantee.

### 2.1 Observed cross-schema SQL map (2026-12-05)

| Caller | Adapter or path | Target tables | Direction | Purpose and current guard |
|---|---|---|---|---|
| `access` | `JdbcAuthorizationCatalog.activeMembershipRevision`, `assignments` | `tenancy.memberships`, `identity.users` | read | Active membership/revision for grant resolution; runtime `SELECT` plus RLS |
| `access` | `JdbcScopedGrantResolver.companyExists`, `JdbcScopedAccessReader.companyName` | `tenancy.companies` | read | Company existence and label for the selected scope |
| `access` | `JdbcScopedAccessReader.tenantName` | `tenancy.memberships`, `tenancy.tenants`, `identity.users` | read | Tenant label only after an active membership is found |
| `access` | `JdbcAuditAccessPolicy`, `JdbcInventoryAccessPolicy` via `AttemptAdmission` | `audit.security_attempts` | write | Approved `audit::attempt-admission` export, same caller transaction (ADR-0025); the only Java edge |
| `identity` | `JdbcIdentityGateway.read` | `tenancy.memberships`, `tenancy.tenants`, `tenancy.companies`, `access.membership_roles` | read | Own profile memberships, companies and roles; HTTP selector never trusted |
| `identity` | `JdbcProvisioningAudit`, `JdbcAccountLifecycleAudit`, `JdbcPasswordResetAudit`, `JdbcSessionRevocationAudit` | `audit.control_plane_records` | write | Operator control-plane audit; direct `INSERT` in the caller transaction, no export and no Java edge |
| `audit` | `JdbcAuditStore.requireMembership` | `tenancy.memberships` | read | Verify the actor membership before a tenant-family append |
| `runtime` | `LocalDatabase` startup/qualification validators | `access.roles`, `access.role_permissions`; privilege probes over `identity` and `access` | read | Schema, seed and grant expectations; not business data |
| maintenance | V9/V10 grants and `tools/audit-retention.mjs` | `tenancy.tenants` (`tenant_id` only) and audit tables | read/purge | Owner-gated qualification retention through the migrator role |
| maintenance | `tools/backup-run.mjs` | All application schemas via `pg_dump` | read | Guarded backup of a disposable or approved source |

Decision points, none of them repaired by this map:

1. `identity -> audit.control_plane_records` is the largest gap: four dedicated
   adapters duplicate audit table and metadata knowledge, while audit's validated append
   contract is bypassed. [ADR-0026](../adr/ADR-0026-identity-control-plane-audit-append.md)
   approves the documented control-plane exception: the four writers remain, pinned by
   an action-code allowlist, contract/schema-drift/writer-inventory tests and no new
   edge. A second export remains future owner work.
2. The read couplings (`access`/`identity` to tenancy and identity tables, `audit` to
   membership) are owner-data projections under runtime grants and RLS, not published
   read contracts. They can remain reviewed SQL projections or move behind exports; no
   boundary change is proposed by this document.
3. Runtime validation reads check schema and grants, not business records. Maintenance
   tools run under separate roles and explicit activation, never as the serving path.

The runtime role's `SELECT` grants and RLS constrain these queries but do not establish
exclusive module ownership. No machine-checked ownership map exists yet, and adding one
requires review.

## 3. HTTP surface

| Route | Method | Owner | Notes |
|---|---|---|---|
| `/api/v1/auth/csrf` | GET | identity | Anonymous, emits CSRF token |
| `/api/v1/auth/login` | POST | identity | 204/401/429 |
| `/api/v1/auth/logout` | POST | identity | Authenticated |
| `/api/v1/auth/sessions` | GET | identity | Authenticated; opaque references and timestamps only |
| `/api/v1/auth/sessions/revoke` | POST | identity | Authenticated; revokes one owned session by reference |
| `/api/v1/auth/sessions/revoke-others` | POST | identity | Authenticated; revokes other sessions |
| `/api/v1/auth/me` | GET | identity | Profile and memberships |
| `/api/v1/access/bootstrap` | GET | access | `X-Authority-Tenant` required, `X-Authority-Company` optional; site scope rejected. Invalid scope 400, unauthorized scope 403, unauthenticated 401; not 422 |
| `/api/v1/platform/inventory` | GET | runtime | Protected technical inventory; requires `platform.inventory.read` |
| `/api/v1/audit/tenant-records` | GET | audit | Cursor paging, permissioned |
| `/actuator/health/liveness` | GET | runtime | Only probe exposed |
| `/actuator/health/readiness` | GET | runtime | 503 until the nucleus is complete |

Errors follow a bounded problem model with `no-store` and `nosniff` headers.

## 4. Data ownership and migration chain

| Migration | Owner | Main database |
|---|---|---|
| V1 `tenancy_foundation.sql` | tenancy | Applied; four empty technical tables |
| V2 `audit_foundation.sql` | audit | Not applied |
| V3 `identity_access_foundation.sql` | identity/access | Not applied |
| V4 `session_store_and_provisioning.sql` | identity | Not applied |
| V5 `platform_inventory_permission.sql` | access | Not applied |
| V6 `login_throttle_store.sql` | identity | Not applied |
| V7 `identity_account_lifecycle.sql` | identity | Not applied |
| V8 `identity_password_reset.sql` | identity | Not applied |
| V9 `audit_retention_tenant_enumeration.sql` | audit (maintenance access to tenancy identifiers) | Not applied |
| V10 `audit_orphan_tenant_enumeration.sql` | audit | Not applied |

As of 2026-12-04, V1–V10 exist in source; the main database remains unchanged at V1.
The later chain serves bounded isolated qualification, not permission to migrate main.
This gap is risk X-01 in the [open risks](OPEN-RISKS-AND-UNKNOWNs.md). Data-capable
modes require the later schema and refuse main V1. X-01 is decided
([ADR-0015](../adr/ADR-0015-main-database-level.md), option B): the main database stays
at V1 and those modes refuse it. The restore drill that triggers a revisit passed on
2026-11-30; the [X-01 revisit brief](X-01-REVISIT-BRIEF.md) maps the preconditions and
options, and only an owner decision can reopen the level.

Database roles: `authority_pro_owner` (migration target via `SET ROLE`),
`authority_pro_migrator` (no runtime use), `authority_pro_runtime` (no DDL),
`authority_pro_provisioner`, `authority_pro_operator` (bootstrap only).

## 5. Frontend boundaries

| Area | Responsibility |
|---|---|
| `core/auth` | session state, login/logout, route guards |
| `core/scope` | tenant/company selection, scope headers, late-response protection |
| `core/inventory`, `core/audit` | typed API clients |
| `core/i18n` | FR/EN/IT/AR catalogues, locale direction |
| `core/preferences` | theme, density, language persistence |
| `features/*` | shell, login, tenants, overview, inventory, audit, preferences, not-found |

The frontend consumes the HTTP surface above through a dev proxy. No generated OpenAPI
client exists; request and response shapes are hand-typed and covered by unit tests.

## 6. External dependencies

| Dependency | Version / pin | Verification |
|---|---|---|
| Java | Temurin 21.0.13+9 portable | Wrapper and checksum |
| Maven | 3.9.16, SHA-256 pinned | Wrapper |
| Spring Boot | 4.1.2 | Maven build |
| PostgreSQL | 16.15, image digest pinned | Environment tooling |
| Node.js | 24 (engines `>=24 <25`) | `package.json` |
| npm | 11.17.0 (frontend `packageManager`) | `frontend/package.json` |
| Angular | 22.3.0 | `frontend/package.json` |
| GitHub Actions | `checkout`, `setup-node` and `setup-java` all pinned by immutable SHA | `foundation.yml`, observed 2026-12-04 |

The current workflow defines five jobs: documentation, frontend, backend, migrations
and security. This definition is distinct from the historical two-job baseline and
from evidence of an individual remote run.

## 7. Boundary risks

- The single approved Java edge protects bytecode boundaries, not composition or SQL
  dependencies. The 2026-12-05 map records ten caller/target paths; any further named
  export or edge remains separately approval-gated.
- `identity` still writes `audit.control_plane_records` directly from four adapters.
  [ADR-0026](../adr/ADR-0026-identity-control-plane-audit-append.md) approves this as a
  documented exception under option A: no new module edge or named export, the writer
  inventory and action-code/status allowlists are pinned by tests, and option B (an
  `audit::control-plane-append` export) remains future owner work.
- Cross-schema SQL is observed despite the narrow Java graph. Grants constrain database
  access but do not establish exclusive module ownership; a machine-checked ownership
  map remains a proposal.
- The frontend has no generated contract types, so API drift is caught only by unit
  tests with fixtures.

## Related documents

- [Target architecture](../02-ARCHITECTURE/TARGET-ARCHITECTURE.md)
- [API architecture](../02-ARCHITECTURE/API-ARCHITECTURE.md)
- [Database architecture](../02-ARCHITECTURE/DATABASE-ARCHITECTURE.md)
- [Baseline file inventory](BASELINE-FILE-INVENTORY.md)
