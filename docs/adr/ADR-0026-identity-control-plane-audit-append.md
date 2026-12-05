# ADR-0026 — Identity control-plane audit append boundary

**Decision status:** PROPOSED 2026-12-05 — no option selected, no boundary changed.  
**Capability status:** OBSERVED coupling only. `identity` writes
`audit.control_plane_records` directly from four adapters today; the audit append
contract is not used.  
**Proposal owner:** Architecture/audit maintainers.  
**Decision authority:** Project owner (N0 foundation security).  
**Governance level:** N0.  
**Source principles:** [Audit Engine](../04-PLATFORM-ENGINES/AUDIT-ENGINE.md) §5 and
§9.6; [Identity and Access](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md);
[ADR-0002](ADR-0002-modular-monolith.md); [ADR-0014](ADR-0014-named-module-exports.md);
[ADR-0025](ADR-0025-bounded-attempt-admission.md).  
**Related evidence:** [Dependency map §2.1](../15-FOUNDATION-9.5/DEPENDENCY-AND-BOUNDARY-MAP.md#21-observed-cross-schema-sql-map-2026-12-05)
and R-025.

## 1. Context and problem

Four identity adapters write audit rows directly:

- `JdbcProvisioningAudit` — `identity.operator.provisioned`;
- `JdbcAccountLifecycleAudit` — account disable/enable actions;
- `JdbcPasswordResetAudit` — `identity.password.reset`;
- `JdbcSessionRevocationAudit` — `identity.sessions.revoked_all`.

Each executes `INSERT INTO audit.control_plane_records` inside the identity
transaction, with a version-1 or version-2 schema level and hand-built JSON metadata.
The writes are atomic with the protected identity change, which is the required
security property. They also duplicate audit's table, column, action-code and metadata
knowledge, bypass its append validation, and are invisible to the Java module graph.
H07 recorded this as the largest remaining SQL coupling.

## 2. Scope and non-scope

In scope: how `identity` delivers these four control-plane audit records.

Out of scope: login-success audit, self-service session revocation audit, tenant-family
audit, retention, schema changes, new tables, email flows and any HTTP administrative
surface. `audit` remains the owner of its records; `identity` remains the owner of the
operator action and its transaction.

## 3. Options and trade-offs

### Option A — Documented control-plane SQL exception (no new edge)

Keep the four direct inserts, declare them as an approved exception in the dependency
map, and pin the audit table shape, action codes and metadata with identity-side tests.

Benefits: no second Java edge; no schema migration; the existing atomic behavior is
unchanged. Costs: audit schema knowledge stays duplicated; a future audit column or
validation change must update identity separately; the exception must be reviewed at
each schema version.

### Option B — Narrow named export `audit::control-plane-append` (recommended if a second edge is acceptable)

`audit` publishes a dedicated package containing only a typed append facade and a
bounded request type (action code, actor/target references, operation ID, schema level
and an allow-listed metadata map). `identity` declares exactly that dependency and calls
the facade on the caller's `Connection`; audit validates the action code, schema level
and metadata before inserting.

Benefits: removes duplicated SQL and metadata construction; centralises validation;
keeps the identity transaction and fail-closed behavior; mirrors the approved ADR-0025
precedent. Costs: one additional named export and one additional Java edge
(`identity -> audit`), both requiring explicit owner approval and architecture-test
updates.

### Option C — Asynchronous or outbox delivery

Not recommended for this slice. Critical audit must commit with the protected change;
an asynchronous path would weaken the atomicity invariant unless a durable outbox
contract is first approved, which is out of scope.

## 4. Proposal

Recommend Option B only if the owner accepts a second declared module edge; otherwise
adopt Option A as an explicit, tested exception. Either choice needs no database
migration.

Required decisions: the owner selects A or B; for B, the exact exported package,
request fields and action-code allow-list; for A, the review cadence tying identity
tests to the audit schema version.

## 5. Consequences and required evidence

- No schema migration and no data rewrite in either option.
- Architecture test must assert the exact graph: one edge under A, two under B.
- Contract tests must refuse malformed action codes, unbounded or sensitive metadata,
  wrong schema levels and null references.
- An isolated JDBC run must prove atomic rollback when the audit append fails, with the
  identity change rolled back too.
- No implementation, boundary change or ADR approval is granted by this proposal.

## 6. Decision record

Proposed 2026-12-05. Awaiting the owner's choice between Option A and Option B. No code,
grant, migration or module declaration was changed by this document.
