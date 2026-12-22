# Performance guidance arbitration — Authority Pro

**Decision status:** APPROVED 2026-12-22 as a bounded technical arbitration
delegated by the owner ("suite logique , et pour les contrediction prends la
meilleur decision pour la performance du projet"). Approval provenance is the
owner instruction; no stable URL exists. This record decides only the
performance-guidance items below. It does not amend approved architecture,
security, audit or tenancy/RLS decisions and authorizes no implementation,
dependency, schema, migration, manifest, container, database or deployment
action.
**Delivery status:** DOCUMENTATION ONLY. Code and migrations cited below are
pre-existing evidence at revision `bf4b0c8`; no runtime or configuration change
was made.
**Document validation status:** local documentation validation green after this
record was added (0 errors); validation is local only.

## 1. Purpose

An external guide dated 2026-12-22 ("GUIDE PERFORMANCE — ÉCOSYSTÈME AUTHORITY",
scope authority-pro and authority-control-center; not stored in this repository)
recommended performance practices for Authority Pro. This record compares those
recommendations with the verified state at `bf4b0c8` and decides each
contradiction in favour of the project's performance, security and approved
boundaries. The Authority Control Center is a separate repository and is out of
scope here.

## 2. Verified baseline at `bf4b0c8`

- State: L02, bounded closed L03, L04–L07 locally implemented; main database at
  V1 only; no business module, no main-database V2–V10 migration, no release or
  hosted deployment (root `README.md`).
- Approved session model: cookie + Spring Session JDBC + CSRF; 30 minutes idle,
  8 hours absolute, 3 concurrent sessions; critical-change/audit atomicity.
- Stack: Spring Boot 4.1.4, Java 21, Angular 22.3.2, PostgreSQL 16.16-alpine
  pinned by digest, root engines `>=24.24.0 <25`.
- Frontend: every route loads through `loadComponent` (`frontend/src/app/app.routes.ts`),
  every `@for` uses `track`, signals drive state, `zone.js` is not a dependency
  and no polyfill is configured.
- Database: tenant-leading primary keys in V1; `audit.tenant_records` indexed by
  `(tenant_id, occurred_at DESC, record_id DESC)` plus a partial unique
  operation index in V2; Spring Session and login throttle indexes in V4 and V6;
  transaction-local `set_config('app.tenant_id', ..., true)` in
  `TenantTransactions`; JDBC `PreparedStatement` and `JdbcClient`; explicit
  projections in `JdbcAuditStore`; `statement_timeout=5000` and
  `lock_timeout=3000`; Hikari runtime pool maximum 2, provisioner 1, migration 2.
- Security: the CSRF cookie is deliberately not `HttpOnly` so the SPA can echo
  `X-XSRF-TOKEN`; the session cookie is `HttpOnly`, `SameSite=Lax`, and `Secure`
  in the production profile.
- Observability: liveness and readiness groups are separate; readiness stays
  constrained by the closed runtime modes; `health` and `prometheus` are the
  exposed actuator endpoints on loopback.

## 3. Decisions on contradictory recommendations

| Ref | Guide recommendation | Decision | Rationale and evidence | Revisit condition |
|---|---|---|---|---|
| R1 | Stateless JWT sessions with a short denylist instead of server-side sessions | **REJECTED** | Contradicts the owner-approved cookie/JDBC plus CSRF model with session inventory, three-session cap, targeted and global revocation and atomic audit; a JWT plus denylist would add a second revocation mechanism | Only a new owner decision reopening the session model; not a performance tweak |
| R2 | CSRF token in an `HttpOnly` cookie | **REJECTED (factual error)** | The SPA must read the CSRF cookie to echo `X-XSRF-TOKEN`; the CSRF cookie is intentionally not `HttpOnly`, while the session cookie is `HttpOnly` and `SameSite=Lax` | None |
| R3 | Asynchronous audit queue, `@Async` executor and batch inserts | **REJECTED** | Critical-change/audit atomicity is approved and implemented: `JdbcAuditStore.appendCritical` writes inside the caller's transaction without opening a connection; an asynchronous queue would also introduce a second durable mechanism while ADR-0006 is unresolved, which is prohibited | Reopening atomicity and ADR-0006 by explicit owner decision |
| R4 | Monthly partitioning of the audit table | **DEFERRED / NOT AUTHORIZED** | Requires a new schema migration; the main database stays at V1 under ADR-0015; no audit volume exists to justify restructuring | Explicit migration and retention decision once real volume exists |
| R5 | Lazy loading of modules and isolated classloaders per module | **REJECTED for classloaders; ALREADY SATISFIED for module structure** | Five closed Modulith roots and compiled first-party contracts; dynamic classloaders are prohibited by ADR-0008 and would alter the frozen manifest 0.1.0; module descriptors are compiled and static | None while ADR-0008 and the frozen manifest stand |
| R6 | Dedicated Hikari pool for Spring Session | **DEFERRED** | A single runtime pool of 2 connections is used; the approved server budget is 20 connections, runtime 5; splitting the pool would fragment a deliberately bounded budget without measured contention | Measured pool wait or contention under the approved load protocol, then an explicit connection-budget decision |
| R7 | Virtual threads enabled by default | **NOT ACTIVE; DEFERRED** | Virtual threads are not a default activation; they require the opt-in `spring.threads.virtual.enabled=true`. With a 2-connection pool the database remains the limiter, and no database-backed load is measured | Approved load measurement and an explicit configuration decision |
| R8 | `spring.main.lazy-initialization=true` with warm-up before readiness | **REJECTED** | Eager startup keeps fail-fast semantics; warm-up would add synthetic HTTP calls to closed modes and change readiness semantics; no startup-time problem is measured | Explicit decision on readiness and warm-up with a measured startup problem |
| R9 | Caffeine L1 plus Redis L2 cache, null caching, Bloom filter, tenant-prefixed keys | **DEFERRED; TENANT-PREFIX RULE RETAINED FOR ANY FUTURE CACHE** | No business read model exists; new dependencies and Redis infrastructure require an explicit decision; caching authorization or session state without immediate invalidation would be unsafe. Any future cache must be tenant-prefixed, TTL-bounded and invalidated on write and revocation | First measured read model and an explicit dependency or infrastructure decision |
| R10 | PgBouncer in front of PostgreSQL | **REJECTED for the current topology** | One dedicated local PostgreSQL container, runtime pool of 2, server connection budget 20, no multi-instance deployment | Multi-instance or hosted topology decision |
| R11 | Composite `(tenant_id, ...)` indexes on every multi-tenant table | **ALREADY SATISFIED on existing tables; MEASURE-FIRST thereafter** | Tenant-leading primary keys in V1, tenant-leading audit index and partial operation index in V2, session and throttle indexes in V4 and V6; no business tables exist. New indexes require a migration and measured queries | First business module and `EXPLAIN ANALYZE` evidence |
| R12 | `-XX:+UseContainerSupport`, `-Xms=-Xmx`, jlink and `LazyConnectionDataSourceProxy` | **NO ACTION NOW** | `UseContainerSupport` is default since Java 10; heap flags and jlink are launcher and packaging choices for a deployment that does not exist; lazy connection acquisition has nothing to prove with a 2-connection local pool | Hosted deployment and packaging decision with measurements |
| R13 | `@defer`, virtual scrolling, route preloading, HTTP ETag cache for referentials | **DEFERRED** | Lazy routes, `track` and signals with zoneless operation are already in place; there is no heavy screen, no referential endpoint and no list above 100 rows | First real heavy screen or referential endpoint with measured bundle and UI cost |
| R14 | Brotli compression, CDN and reverse proxy | **DEFERRED** | No hosted deployment or reverse proxy exists; the production HTTP profile is already bounded by HTTP boundary tests | Deployment architecture decision |
| R15 | Warm-up in `ApplicationRunner` with synthetic calls before readiness `UP` | **REJECTED** | Same reasoning as R8: it adds synthetic HTTP calls and new readiness behaviour in closed modes; readiness must stay truthful to available capabilities | Explicit decision on readiness indicators and a measured cold-start problem |

## 4. Retained performance practices

These items are retained as future review rules, not as a work programme:

- Measure before optimizing: any change requires a measured problem under an
  approved load protocol and must keep isolation, atomicity and revocation
  semantics identical.
- Multi-tenant queries keep tenant-leading predicates and explicit projections;
  new indexes come only from measured queries and a separately approved
  migration.
- Database transactions stay short and bounded by the existing statement and
  lock timeouts.
- Spring Session JDBC stays the single session mechanism; session lifetimes
  remain 30 minutes idle, 8 hours absolute and 3 concurrent sessions.
- Audit stays synchronous and atomic with the critical change.
- Angular keeps lazy routes, `track`, signals and zoneless operation; deferred
  views, virtual scroll and HTTP caching are added only on real heavy surfaces.
- Any future cache is tenant-prefixed, TTL-bounded and invalidated on write and
  revocation; no cache may bypass authorization or session revocation.
- Frontend bundle budgets remain the existing initial 500 kB warning and 1 MB
  error, and component style 4 kB warning and 8 kB error.

## 5. Explicit non-actions

This record changes no code, configuration, dependency, schema, migration,
manifest, packaged catalogue resource, HTTP surface, health indicator,
container, credential or deployment. The main database remains at V1; L04–L06
remain qualified only on isolated databases; no release or hosted deployment is
claimed; manifest 0.1.0 and its schema checksum remain unchanged.

## 6. Re-evaluation gates

Any move from a deferred decision requires a separate explicit owner decision
with evidence: an approved disposable load fixture following the performance
baseline protocol (`15-FOUNDATION-9.5/phase-10/00-PERFORMANCE-BASELINE.md`),
measurements and a failure-mode and security review. Deployment-time items
remain under the production-readiness prerequisites of that baseline. No SLO or
capacity claim follows from this record.

## 7. Related documents

- `15-FOUNDATION-9.5/phase-10/00-PERFORMANCE-BASELINE.md`
- `00-GOVERNANCE/DECISION-MANAGEMENT.md`
- `adr/ADR-0006-outbox.md`, `adr/ADR-0008-plugin-runtime.md`, `adr/ADR-0015-main-database-level.md`
- `15-FOUNDATION-9.5/CURRENT-STATE.md`
- `README.md`
