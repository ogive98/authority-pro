# ADR-0022 — Maintenance tenant enumeration for audit retention (V9)

- **Status:** ACCEPTED (owner tranche, 2026-12-03). Implements the dedicated
  maintenance policy anticipated by [ADR-0018](ADR-0018-audit-retention.md).
- **Decision parameters:**
  - `authority_pro_migrator` receives `USAGE` on schema `tenancy`, column
    `SELECT (tenant_id)` on `tenancy.tenants`, and one permissive `SELECT`
    policy named `maintenance_tenant_enumeration` on that table.
  - The tenant label (`name`) is not granted, and no other tenancy relation is
    readable by the maintenance identity.
  - No grant is added on any audit table; every count and purge still runs under
    `SET LOCAL ROLE authority_pro_owner`, with the forced tenant context for
    `audit.tenant_records`.
  - An activated run appends one `audit.retention.executed` control-plane record
    (`schema_version 2`, service actor, target `retention`, metadata
    `policyRevision`, `windowStart`, `windowEnd`, `removedCount`) through the
    owner role. A dry run writes no database record.
  - Retention remains disabled by default and refuses the main database.
- **Scope:** migration `V9__audit_retention_tenant_enumeration.sql`,
  `tools/audit-retention.mjs`, its tool tests, the CI migration job and
  qualification, documentation and the risk register. No API, scheduler or
  main-database change.

## Context

ADR-0018 decided a 90-day window and a guarded purge tool that walks
`audit.tenant_records` one tenant at a time, because forced row security needs an
`app.tenant_id` context even for maintenance. It also recorded that a dedicated
maintenance policy would be required before the main database could ever be
purged.

The tool shipped without ever being executed. On 2026-12-03 the guarded dry run
on the disposable `authority_pro_l07_ui_test` database failed before counting
anything: `authority_pro_migrator` had no `USAGE` on schema `tenancy`, so tenant
enumeration was impossible. A second defect surfaced after fixing that path:
counts of the unscoped tables ran as the migrator, which holds no audit grant,
instead of switching to the owner role.

## Decision

V9 grants the maintenance identity the minimum needed to enumerate tenant
identifiers. A policy is unavoidable because `tenancy.tenants` forces row
security for every role, including the owner. The policy is permissive and
applies only to `authority_pro_migrator`; the column grant keeps the tenant label
unreadable. The tool now counts unscoped tables under the owner role, records the
number of enumerated tenants in its evidence, and rejects any identifier that is
not a canonical UUID.

CI creates the migrator role so V9 applies identically on the disposable
database, and `CiMigrationQualification` asserts the closed shape of the grant
and the policy alongside the existing V1–V8 checks.

## Consequences

- Retention can now execute end to end on a qualification database: a dry run
  enumerated one tenant and observed 1/1/1 eligible rows across
  `tenant_records`, `control_plane_records` and `security_attempts`; the
  activated run deleted exactly 1/1/1 and a repeat dry run observed 0/0/0.
  Rows newer than the window were preserved.
- A later activated run removed 1/1/1 again and appended one
  `audit.retention.executed` record with target `retention`, service actor,
  `schema_version 2`, the run identifier as target and operation, and exactly
  `policyRevision`, `windowStart`, `windowEnd` and `removedCount` metadata.
- The owner role remains the only identity that reads or deletes audit rows.
- `tenancy.tenants` stays protected by forced row security; the maintenance
  identity sees identifiers only.
- Rows whose `tenant_id` no longer exists in `tenancy.tenants` remain invisible
  to the per-tenant loop. This was superseded on 2026-12-03 by
  [ADR-0023](ADR-0023-audit-orphan-tenant-enumeration.md) (V10), which enumerates
  audit tenants and purges orphan rows under the same window; a seeded orphan
  set proved the state reachable and the purge effective.
- Activation, main-database scope, metadata redaction and tamper evidence remain
  open under R-008.
- Dated note — 2026-12-23 (documentation only, no decision changed here):
  activation and main-database scope are governed by the owner-delegated U-04
  decision of 2026-12-23 (option A, keep the bounded state: the guarded
  one-shot tool stays delivered disabled, scheduling and broader activation are
  deferred, the main database is refused) and the ADR-0018 addendum of the same
  date; ADR-0024 slice B (anchored audit tamper evidence) was executed
  2026-12-12 on a disposable database while slices C, A and D stay deferred;
  metadata redaction and the remaining R-008 items remain open.
