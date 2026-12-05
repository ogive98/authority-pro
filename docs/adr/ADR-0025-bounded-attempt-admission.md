# ADR-0025 — Bounded security-attempt admission for access denials

**Decision status:** APPROVED 2026-12-05 — the owner selected option A.  
**Capability status:** IMPLEMENTED locally 2026-12-05 with unit, architecture, manifest
and packaged-test evidence. Isolated JDBC denial/store-outage qualification is NOT
EXECUTED.  
**Proposal date:** 2026-12-05.  
**Proposal owner:** Architecture/audit maintainers.  
**Decision authority:** Project owner (N0 foundation security).  
**Governance level:** N0.  
**Source principles:** [Audit Engine](../04-PLATFORM-ENGINES/AUDIT-ENGINE.md) §5 and
§9.6; decision D5 approved 2026-11-21; [Identity and Access](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md)
§3 and §7; [ADR-0002](ADR-0002-modular-monolith.md); [ADR-0014](ADR-0014-named-module-exports.md).  
**Related decisions:** D5 thresholds remain unchanged. ADR-0002/ADR-0014 established
the empty Java graph; this decision creates exactly one approved edge,
`access -> audit::attempt-admission`, and leaves every other edge forbidden.  
**Dependencies:** Existing V2 `audit.security_attempts`, `FailedAttemptLimiter`,
`JdbcInventoryAccessPolicy`, `JdbcAuditAccessPolicy`. V6 login throttling is a distinct
control and is not modified.  
**Approval evidence:** Owner selected "OPTION A" in the working session on 2026-12-05,
including the synchronous-admission recommendation and the first declared module edge.

## 1. Context and problem

`JdbcInventoryAccessPolicy` and `JdbcAuditAccessPolicy` insert an
`authorization_denied` row into `audit.security_attempts` for every refusal. The
approved D5 contract bounds this stream at 20 records per minute per source class,
600 per minute globally and a 2,000-record queue, with visible suppression counters.
The domain `FailedAttemptLimiter` implements those bounds but has no production caller.
The access policies therefore write an unbounded, attacker-influenced number of rows,
and no suppression evidence is produced on the real denial paths (R-022/H04).

The direct SQL write already couples `access` to `audit`'s schema. The Java modules are
declared `CLOSED` with `allowedDependencies = {}`, so `access` cannot import the
existing limiter without a formal boundary change. This is the structural choice the
owner must make; duplicating logic or hiding the dependency would make the problem
less visible, not smaller.

## 2. Scope, non-scope and ownership

In scope: admission and recording of `authorization_denied` attempts from the two
existing access policies, preserving the caller's database transaction and the
fail-closed denial behavior.

Out of scope: login throttling (V6, durable and shared), successful logins, critical
audit records, self-service or operator session revocation audit, retention,
schema changes, new tables, new aggregate jobs, HTTP endpoints and multi-instance
coordination. `audit` remains the owner of `security_attempts`; `access` remains the
owner of the authorization decision.

## 3. Options and trade-offs

### Option A — Narrow named export `audit::attempt-admission` (recommended)

`audit` publishes a dedicated package as a named interface containing only an
`AttemptAdmission` facade and its bounded request/decision types. `access` declares
exactly that dependency and calls the facade inside its existing transaction.

Benefits: reuses the approved limiter and thresholds; removes direct denial SQL from
`access` over time; makes the edge explicit and testable; keeps audit's other internals
private. Costs: first intermodule Java edge in a currently zero-edge architecture;
requires an architecture-rule and manifest change, a broader proof that no other edge
appears, and careful contract design because a JDBC `Connection` crosses the boundary.

### Option B — Database-side admission in `access`, no Java edge

Each policy counts recent rows for the source class and globally before inserting, and
skips insertion above the thresholds. No module dependency is added.

Benefits: no boundary change; counts are shared by every instance through the database.
Costs: does not reuse `FailedAttemptLimiter`; adds read-before-write cost and a race that
can overshoot under concurrency unless serialized; the approved 2,000 queue has no
meaning on this synchronous path; per-instance suppression counters still need a metric.
It risks a second admission mechanism, which the foundation is meant to avoid.

### Option C — Duplicate the limiter in `access`

Copy the domain limiter into the access module and use it locally.

Benefits: no boundary change and no SQL counting. Costs: two authoritative
implementations of one approved control, divergent fixes and tests, and a misleading
appearance of compliance. Rejected.

### Option D — Defer; keep direct inserts

Benefits: no change. Costs: the confirmed unbounded-write and missing-suppression defect
remains. Acceptable only with an explicit owner risk acceptance, which this proposal
does not assume.

## 4. Proposed decision and reasons

Adopt **Option A**, with these contract constraints:

1. New package `com.authoritypro.platform.audit.admission`, declared
   `@NamedInterface("attempt-admission")`.
2. Public facade `AttemptAdmission` with one operation that accepts the caller's
   `java.sql.Connection`, a validated `sourceClass`, a bounded `AdmissionReason`
   (`AUTHORIZATION_DENIED` initially) and a correlation identifier. It returns
   `ADMITTED` or `SUPPRESSED`; a store failure raises a bounded admission exception.
3. The adapter uses `FailedAttemptLimiter` in a synchronous admission mode that applies
   the same per-source and global windows but does not retain an undrained queue entry.
   The existing `offer`/`drain` API remains available for a future asynchronous
   consumer; the approved 2,000 queue bound is not removed.
4. `access` declares only `audit::attempt-admission` as an allowed dependency and
   removes its direct `INSERT INTO audit.security_attempts` statements.
5. The existing access transaction and fail-closed behavior are preserved: a refused
   request stays denied whether admission is suppressed, recorded or fails.
6. Thresholds remain 20/source/minute, 600/global/minute and 2,000 queue capacity.
   No critical audit record is ever suppressed by this path.

The owner must explicitly confirm point 3: synchronous admission enforces the approved
frequency bounds without using the queue on the request path. If the owner requires
queue-based asynchronous recording, a drainer/worker contract must be designed
separately and this option cannot be implemented as described.

Measurable disqualifiers: any second Java edge; suppression of critical audit; a
policy path that records without admission; an admission failure that grants access;
or a design that requires a schema migration outside a separately approved decision.

## 5. Interfaces, contracts and data impact

The named export contains only the facade and its bounded types. It does not export
`AuditStore`, repositories, SQL, the generic limiter or other audit internals. The
facade accepts a `Connection` because the denial row must share the caller's transaction;
the connection remains owned and closed by `access`, and no pool or tenant context is
retained. The facade enforces the source-class pattern and reason enum; correlation data
is a UUID and no user, tenant, IP address, token or request body is accepted.

`access.json` declares a dependency on `audit` version `0.1.0`. No capability list
becomes nonempty. `audit.security_attempts` and its V2 privileges are unchanged; no
migration is required. Absorbing this path in `audit` also removes one concrete
cross-schema write from the H07 inventory, while other SQL couplings remain.

## 6. Security and privacy review

Threats: denial floods intended to exhaust storage or logging; forged source labels;
attempts to use admission failure to obtain access; correlation identifiers carrying
sensitive data. Controls: bounded source-class grammar and enum-only reason; strict
per-source/global windows; suppression without a database row; fail-closed store
failure; UUID-only correlation; no free-text metadata; no critical-audit suppression;
no tenant data or platform bypass. Suppression counters are aggregate counts, not
actor identifiers. A suppressed denial still returns the ordinary non-enumerating
denial; the caller learns nothing about the limiter state.

Residual risk: the limiter is in-process, so the 600/minute global bound is per
instance, not cluster-wide. Multi-instance coordination is outside this proposal and
must be stated honestly in any later implementation claim. The V6 login throttle is
unrelated and remains durable.

## 7. Failure, recovery and operational consequences

A failure to record an admitted attempt rolls back the caller's transaction and the
policy throws its existing store-unavailable outcome; the request is denied. A
suppressed attempt produces no row and no error. The facade does not retry, recurse
into audit or log payloads. No schema, backup or restore change follows. If the edge is
missing or misdeclared, architecture verification fails before runtime. Rollback of the
change restores direct SQL inserts and the current defect; it is not data-destructive.

## 8. Observability

Expose the approved suppression counters as read-only aggregate values and, if adopted,
bounded Micrometer gauges/counters with the source class as the only label. Required
signals: admitted attempts, suppressed attempts per source and total, admission-store
failures. Never label by user, tenant, correlation ID or raw request data. No
unauthenticated endpoint is introduced. The existing observability probes remain the
pattern until an approved metric surface is extended.

## 9. Tests, acceptance criteria and evidence

Executed locally on 2026-12-05: **257 backend unit/architecture/contract tests and 8
packaged integration tests**, with coverage and Spotless checks passing.

1. Architecture: `PlatformArchitectureTest` now requires exactly one graph edge,
   `access -> audit` through `com.authoritypro.platform.audit.admission`, exactly one
   explicit named interface (`attempt-admission`), and empty declarations on the other
   four roots. `BoundaryRules` rejects every other cross-root or private import.
   Positive/negative fixtures keep the original undeclared-edge, cycle and private-import
   failures.
2. Limiter: synchronous `admit` applies 20/source/minute, the 600 global bound and
   window rollover without growing the queue; suppression counters stay visible.
   `offer`/`drain` and the 2,000 capacity remain for a future asynchronous consumer.
3. Facade: admitted attempts are recorded on the caller's connection; suppressed
   attempts write nothing; store failure raises `AUDIT_ADMISSION_FAILED`; null
   connection/reason and malformed source classes are refused before any write.
4. Policies: both access policies call the facade inside their existing transaction;
   an admission exception is caught by the existing fail-closed path. The isolated
   qualification scripts now construct the facade, but **were not executed here**;
   real repeated-denial and store-outage proof remains part of the isolated L08
   qualification.
5. Manifest/catalogue: `access.json` declares `audit` 0.1.0;
   `ModuleCatalogueTest` pins that single dependency while capability lists stay empty.
6. No main database, production deployment, real customer data or schema migration was
   involved.

## 10. Migration, rollout and reversal

No database migration. The change is source and descriptor only, delivered with
architecture tests before policy wiring. If rejected, the zero-edge baseline and direct
SQL inserts remain; H04/R-022 stay open. If approved and later rolled back, the policies
return to direct inserts and the named export is removed together with its dependency;
no data is rewritten. This ADR does not authorize an implementation, commit, deployment
or runtime database action.

## 11. Decision and approval record

- **Decision date:** 2026-12-05.
- **Approver:** Project owner (session instruction "OPTION A").
- **Scope approved:** option A, synchronous admission, exactly one declared edge
  `access -> audit::attempt-admission`; all other edges stay forbidden.
- **Implementation evidence:** local 257 + 8 backend tests, architecture graph
  assertion, manifest/catalogue pin and Spotless/coverage gates on 2026-12-05.
- **Conditions and residual limits:** the limiter remains in-process, so the 600/minute
  bound is per instance; isolated JDBC denial/store-outage qualification and L08 remain
  pending. Login throttling and self-service revocation audit are separate gaps.
- **Not authorized by this record:** schema change, main-database access, deployment,
  further module edges or suppression of critical audit.

## Related documents

- [Audit Engine](../04-PLATFORM-ENGINES/AUDIT-ENGINE.md)
- [Identity and Access](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md)
- [Module Runtime](../03-CORE/MODULE-RUNTIME.md)
- [Foundation 9.5 adapted plan](../15-FOUNDATION-9.5/FOUNDATION-9.5-ADAPTED-PLAN.md)
- [Open risks and unknowns](../15-FOUNDATION-9.5/OPEN-RISKS-AND-UNKNOWNs.md)