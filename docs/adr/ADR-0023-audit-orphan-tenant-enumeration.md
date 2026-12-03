# ADR-0023 — Orphan-tenant enumeration for audit retention (V10)

- **Status:** ACCEPTED (owner tranche, 2026-12-03). Closes the orphan-row gap
  recorded by [ADR-0018](ADR-0018-audit-retention.md) and
  [ADR-0022](ADR-0022-maintenance-tenant-enumeration.md).
- **Decision parameters:**
  - `authority_pro_migrator` receives `USAGE` on schema `audit`, column
    `SELECT (tenant_id)` on `audit.tenant_records`, and one permissive `SELECT`
    policy named `maintenance_audit_tenant_enumeration` on that table.
  - No other audit column (not `action_code`, not any metadata) is granted, and
    no table-level `SELECT` is granted.
  - The tenant set is the union of `tenancy.tenants.tenant_id` and
    `audit.tenant_records.tenant_id`. The orphan set is
    `audit.tenant_records.tenant_id EXCEPT tenancy.tenants.tenant_id`.
  - Every count and purge in `audit.tenant_records` still runs under
    `SET LOCAL ROLE authority_pro_owner` with the forced `app.tenant_id` and
    `app.user_id` context; the mastership policy adds no read path for row data.
  - An activated run includes the orphan tenants in the same 90-day window,
    records `orphanTenants` in the evidence, and keeps the existing
    `audit.retention.executed` record shape.
  - Retention remains disabled by default and refuses the main database.
- **Scope:** migration `V10__audit_orphan_tenant_enumeration.sql`,
  `tools/audit-retention.mjs`, its tool tests, the schema guards
  (`LocalDatabase`, `CiMigrationQualification`), the CI migration job and
  qualification, documentation and the risk register. No API, scheduler or
  main-database change.

## Context

ADR-0018 walks `audit.tenant_records` one known tenant at a time because forced
row security requires an `app.tenant_id` context. ADR-0022 added the maintenance
grant needed to enumerate `tenancy.tenants`, which let retention run end to end
on a qualification database. Both ADRs recorded the same residual: rows whose
`tenant_id` no longer exists in `tenancy.tenants` are never visited, so they
survive every run. They claimed the state was unreachable because no tenant
deletion path exists.

Two seeded orphan rows on `authority_pro_l07_ui_test` (one 100 days old, one
1 day old) reproduced the gap: the V9 dry run counted `orphans=2` but observed
only the scoped tables, and the V9 purge could not see either row. The state is
therefore reachable in practice, even without a tenant deletion API, through
restore, manual SQL or future tenant lifecycle features.

## Decision

V10 grants the maintenance identity the minimum needed to enumerate audit tenant
identifiers. As for `tenancy.tenants`, a policy is unavoidable because
`audit.tenant_records` forces row security for every role, including the owner.
The policy is permissive and applies only to `authority_pro_migrator`; the
column grant keeps every data column unreadable. The tool builds the tenant set
as a `UNION` and the orphan set as an `EXCEPT`, then runs the existing per-tenant
loop over that set under the owner role. The evidence JSON and the run summary
gain `orphans`, and an activated run over an orphan tenant commits a normal
`audit.retention.executed` record with the owner role.

CI creates the migrator role so V10 applies identically on the disposable
database, and `CiMigrationQualification`, `LocalDatabase` and the L05–L07
qualification paths assert the closed shape of the new grant and policy while
remaining valid at earlier migration levels.

## Consequences

- Orphan-tenant rows are now eligible for the same 90-day window as scoped rows.
- Verified on the disposable `authority_pro_l07_ui_test` database on
  2026-12-03: the dry run reported `tenants=3 orphans=2 observed=2/0/0`; the
  activated run deleted exactly `2/0/0` and appended record
  `6d7271de-f76c-45f5-9614-3a50419e3eb9` with `removedCount: 2`. The recent
  orphan row was preserved, and repeats observed and deleted `0/0/0`
  (record `109f5757-f5f3-497a-8ad5-47186abc857a`).
- The owner role remains the only identity that reads or deletes audit rows; the
  maintenance identity sees identifiers only.
- Any future tenant deletion no longer leaves permanent audit residue, provided
  retention runs after V10; the prior "run retention first" instruction is now a
  recoverable condition rather than an irreversible leak.
- Activation on a main database, metadata redaction and tamper evidence remain
  open under R-008.

## Related

- [ADR-0018 — Audit retention](ADR-0018-audit-retention.md)
- [ADR-0022 — Maintenance tenant enumeration](ADR-0022-maintenance-tenant-enumeration.md)
- [Audit engine](../04-PLATFORM-ENGINES/AUDIT-ENGINE.md)
