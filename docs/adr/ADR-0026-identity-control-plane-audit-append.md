# ADR-0026 — Identity control-plane audit append boundary

**Decision status:** APPROVED 2026-12-05 — option A selected: documented
control-plane SQL exception, no new module edge.  
**Capability status:** IMPLEMENTED locally 2026-12-05 at exception scope with contract,
schema-drift and writer-inventory tests. No boundary, schema or grant change.  
**Proposal date:** 2026-12-05.  
**Proposal owner:** Architecture/audit maintainers.  
**Decision authority:** Project owner (N0 foundation security).  
**Governance level:** N0.  
**Source principles:** [Audit Engine](../04-PLATFORM-ENGINES/AUDIT-ENGINE.md) §5 and
§9.6; [Identity and Access](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md);
[ADR-0002](ADR-0002-modular-monolith.md); [ADR-0014](ADR-0014-named-module-exports.md);
[ADR-0025](ADR-0025-bounded-attempt-admission.md).  
**Related evidence:** [Dependency map §2.1](../15-FOUNDATION-9.5/DEPENDENCY-AND-BOUNDARY-MAP.md#21-observed-cross-schema-sql-map-2026-12-05)
and R-025.  
**Approval evidence:** Owner instruction on 2026-12-05 to continue the next autonomous
steps using the recommended decisions. ADR-0026 recommended option B only if a second
declared module edge was explicitly accepted; that acceptance was not given, so the
documented exception A applies.

## 1. Context and problem

Four identity adapters write audit rows directly:

- `JdbcProvisioningAudit` — `identity.operator.provisioned`;
- `JdbcAccountLifecycleAudit` — `identity.account.disabled` / `identity.account.enabled`;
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
operator action and its transaction. Option B remains a future possibility but is not
approved here.

## 3. Options and trade-offs

### Option A — Documented control-plane SQL exception (SELECTED)

Keep the four direct inserts, declare them as an approved exception in the dependency
map, and pin the audit table shape, action codes and metadata with identity-side tests.

Benefits: no second Java edge; no schema migration; the existing atomic behavior is
unchanged. Costs: audit schema knowledge stays duplicated; a future audit column or
validation change must update identity separately; the exception must be reviewed at
each schema version.

### Option B — Narrow named export `audit::control-plane-append` (NOT SELECTED)

`audit` would publish a dedicated package containing only a typed append facade and a
bounded request type (action code, actor/target references, operation ID, schema level
and an allow-listed metadata map). `identity` would declare exactly that dependency and
call the facade on the caller's `Connection`; audit would validate before inserting.

Benefits: removes duplicated SQL and metadata construction; centralises validation;
keeps the identity transaction and fail-closed behavior; mirrors the ADR-0025 precedent.
Costs: one additional named export and one additional Java edge
(`identity -> audit`), both requiring explicit owner approval and architecture-test
updates. The existing audit taxonomy and schema-version-2 metadata would also need a
bounded compatibility contract.

### Option C — Asynchronous or outbox delivery (REJECTED)

Critical audit must commit with the protected change; an asynchronous path would weaken
the atomicity invariant unless a durable outbox contract is first approved, which is out
of scope.

## 4. Decision and reasons

Option A is approved with these constraints:

1. Only the four named identity adapters may insert control-plane audit rows; the
   writer-inventory test fails on any fifth writer.
2. Each adapter keeps its existing action code, schema version and bounded metadata
   shape; provisioning remains version 1 and the three operator flows remain version 2.
3. `JdbcAccountLifecycleAudit` accepts only the two approved lifecycle action codes and
   refuses any other value before opening a statement.
4. Metadata remains limited to operator and subject UUID references, fixed status
   values, revision/session counts and the fixed `bcrypt` scheme marker; no login,
   password, hash, token or free-text value is added. Adapters refuse any status other
   than `active`/`disabled`, a status contradicting the action or repeating the previous
   status, a revision below 1 or a negative session count before opening a statement.
   Tests pin the exact metadata key set for each action.
5. No new Java edge, named export, schema migration or grant is introduced.
6. Contract tests pin the INSERT column list to the V2 `control_plane_records`
   declaration. Any future audit schema change must update these tests and this ADR.

## 5. Security and evidence

Threats: forged action codes, unbounded metadata, credential leakage into audit, and a
silent fifth writer bypassing review. Controls: the two-code allowlist, the existing
database metadata checks, tests that reject credential-shaped values, and the source
scan that fixes the writer set.

Executed locally on 2026-12-05: the new `ControlPlaneAuditContractTest` contributes
ten passing tests covering provisioning, both lifecycle actions, password reset,
operator session revocation, null/malformed field and count refusal, the five-second
query bound, writer inventory, single-insert-per-writer enforcement and the V2
column contract. Formatting passed. No
PostgreSQL instance, main database, production data, deployment or migration was
involved.

## 6. Residual risk and review

The exception duplicates audit table and metadata knowledge inside identity. It is
reviewed whenever `audit.control_plane_records`, its constraints, or the four action
codes change. Runtime ownership/privilege proof remains part of the broader R-025/L08
qualification, not this ADR. Moving to option B requires a new owner decision and is not
authorized by this approval.

## 7. Decision record

- **Decision date:** 2026-12-05.
- **Approver:** Project owner (session instruction to continue with recommended
  decisions; second-edge acceptance absent).
- **Scope approved:** option A only, four direct writers, no new module edge.
- **Evidence:** ten local contract/schema/inventory tests, the 280/8 full local clean
  verify, Spotless and coverage gates.
- **Not authorized:** option B, schema change, grant change, main-database access,
  deployment or suppression of critical audit.
