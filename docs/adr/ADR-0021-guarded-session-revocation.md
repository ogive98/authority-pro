# ADR-0021 — Guarded operator global session revocation (G2b extension)

- **Status:** ACCEPTED (owner tranche, 2026-12-03). Global session revocation is
  exposed as a guarded local operator mode, not as an administrative HTTP API.
- **Decision parameters:**
  - One packaged mode, `revoke-sessions-local`, replaces any administrative
    endpoint or cross-account browser action.
  - The mode reads the operator password and the target account's normalized
    login as two bounded stdin lines under the existing `LocalDatabase` rules.
  - The purge runs as `authority_pro_provisioner` in one transaction: the
    provisioning guard must identify an operator, exactly one account is
    resolved by normalized login, every row of `identity.spring_session` for
    that principal is deleted, and one `schema_version 2` control-plane audit
    record (`identity.sessions.revoked_all`) is appended.
  - Any missing guard, unknown account, purge failure or audit failure rolls
    back the whole change and exits with `SESSIONS_REVOKE_REFUSED`.
  - Success prints one bounded line (`SESSIONS_REVOKED sessions=<n>`); a zero
    count is a valid, audited outcome for an account without stored sessions.
  - The guarded `tools/operator-sessions.mjs` accepts only the disposable
    `authority_pro_l07_ui_test` database, requires
    `AUTHORITY_PRO_SESSIONS_REVOKE=execute` and writes non-secret evidence.
  - No migration is added: V7 already grants `SELECT (principal_name)` and
    `DELETE` on the two Spring Session tables to the provisioner.
- **Scope:** the mode, the identity application service, the audit adapter, a
  reused lifecycle store, the guarded tool and its tests, documentation and the
  risk register. No HTTP route, no permission, no account-status change, no
  revision bump and no production deployment.
- **Taxonomy:** `identity.sessions.revoked_all` was pre-approved as
  tenant-or-control-plane family. Platform identities carry no `tenant_id`, so
  operator-issued revocations are written to `audit.control_plane_records` with
  target `subject`, `target_id` equal to the account UUID, and exactly
  `operatorRef`, `subjectRef` and `sessionsRevoked` metadata.

## Context

The lifecycle modes (ADR-0019) and password reset (ADR-0020) already purge the
sessions of the target account as part of their own transaction. What remained
missing is a way to end all sessions of an account without changing its status
or credential — for example after a shared workstation incident or a suspected
cookie theft, where the password and enablement must stay intact. The
self-service `revoke-others` route only covers the caller's own account through
an authenticated browser session.

## Decision

The owner chose a guarded operator command with the same closed shape as the
lifecycle modes. Consequences of that shape:

1. The operation is idempotent and auditable: it deletes sessions only and
   records the exact count, so an operator can repeat it safely.
2. No account status or authorization revision changes, so the revocation cannot
   grant or remove any permission; it only forces re-authentication.
3. The audit row and the session deletion share one transaction, so a partial
   purge cannot be committed while the record succeeds.
4. The account is resolved by normalized login before any deletion, so a guessed
   login cannot silently purge another account's sessions.
5. No new database privilege is required; the purge reuses the V7 grants and the
   audit insert path already exercised by disable/enable/reset.

## Consequences

- The socle closes the G2 administrative session slice without a new migration,
  permission, HTTP surface or tenant-scoped record.
- Tenant self-service bulk revocation remains absent; the pre-approved tenant
  family row stays reserved for that future producer.
- Operators still need local access to the packaged artifact and the DPAPI
  provisioner secret; deliberate for the qualification phase.
- The main and production databases remain out of bounds under ADR-0015.
