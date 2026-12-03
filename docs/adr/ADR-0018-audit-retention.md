# ADR-0018 — Audit retention window and guarded purge tool (T6)

- **Status:** ACCEPTED (owner decision, 2026-12-02). Retention is fixed at 90
  days; the purge tool ships disabled and acts only on disposable qualification
  databases until a separate activation decision.
- **Decision parameters:**
  - Audit records older than 90 days are eligible for deletion.
  - The mechanism is a guarded one-shot tool, not a scheduled job and not an
    application startup task.
  - A run without `--execute` only counts eligible rows (read-only dry run).
  - `--execute` additionally requires `AUTHORITY_PRO_AUDIT_RETENTION=execute`.
  - Eligible targets are the qualification databases only
    (`authority_pro_l04_audit_test`, `authority_pro_l05_identity_test`,
    `authority_pro_l06_inventory_test`, `authority_pro_l07_ui_test`). The main
    database `authority_pro` is refused by name.
- **Scope:** `tools/audit-retention.mjs`, its refusal tests, documentation and
  the risk register. No migration, no API, no scheduler, no change to the main
  database.
- **Risk addressed:** R-008 (audit retention unproven) and U-04 (retention
  policy unknown). Redaction and tamper evidence remain open under R-008.

## Context

The audit engine keeps three tables: RLS-forced `audit.tenant_records`,
`audit.control_plane_records` and `audit.security_attempts`. No retention
mechanism existed, so the tables grow without bound and the policy was an open
owner decision (U-04). Deleting audit rows is destructive, so it must not be
reachable by an accidental script or by a normal application request.

## Decision

The owner chose a 90-day window and a guarded tool that is delivered disabled.
The tool:

1. Accepts only `--database <qualification database>` and the optional
   `--execute` flag.
2. Refuses every other database name, including the main database, before
   contacting Docker.
3. Without activation, computes counts of rows with
   `occurred_at < now() - interval '90 days'` and writes non-secret evidence to
   `tmp/audit-retention/`.
4. With activation, connects as `authority_pro_migrator`, switches to
   `authority_pro_owner`, and purges per table:
   - `tenant_records` one known tenant at a time, because forced row security
     requires an `app.tenant_id` and `app.user_id` context even for maintenance;
   - the two unscoped tables globally.
5. Uses `RETURNING` counts and a 120-second statement timeout so a deletion
   cannot run unbounded.

## Consequences

- Retention is now defined, testable and auditable by count.
- Nothing is deleted automatically; activation stays an explicit owner action.
- Rows whose tenant no longer exists in `tenancy.tenants` are not reachable by
  this per-tenant loop. [ADR-0022](ADR-0022-maintenance-tenant-enumeration.md)
  adds the dedicated maintenance policy for tenant enumeration and
  [ADR-0023](ADR-0023-audit-orphan-tenant-enumeration.md) adds audit tenant
  enumeration, closing the orphan gap under V10; the main-database restriction
  remains.
- Redaction of sensitive metadata and tamper evidence are separate R-008 items
  and are not solved by this ADR.
