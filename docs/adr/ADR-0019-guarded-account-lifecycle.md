# ADR-0019 — Guarded operator account lifecycle (G2b)

- **Status:** ACCEPTED (owner decision, 2026-12-03). Disable and enable are
  exposed as guarded local operator modes, not as an administrative HTTP API.
- **Decision parameters:**
  - Two packaged modes, `disable-local` and `enable-local`, replace any
    administrative endpoint.
  - Each mode reads the operator password and the target account's normalized
    login as two bounded stdin lines under the existing `LocalDatabase` rules.
  - The change runs as `authority_pro_provisioner` in one transaction:
    provisioning guard present, exactly one account resolved by normalized
    login, compare-and-set `status`, `authorization_revision` incremented, all
    stored sessions of that principal deleted, and one `schema_version 2`
    control-plane audit record appended.
  - Any missing guard, unknown account, same-status request, lost
    compare-and-set or audit failure rolls back the whole change and exits with
    `LIFECYCLE_REFUSED`.
  - The guarded `tools/identity-lifecycle.mjs` accepts only the disposable
    `authority_pro_l07_ui_test` database and requires
    `AUTHORITY_PRO_IDENTITY_LIFECYCLE=execute`.
  - `V7__identity_account_lifecycle.sql` grants the provisioner only
    column-level identity privileges plus session deletion; table-level reads
    on `identity.users` remain denied.
- **Scope:** V7, the two modes, the identity application and JDBC adapters, the
  guarded tool and its tests, documentation and the risk register. No
  administrative HTTP route, permission, tenant membership change or production
  deployment.
- **Risk addressed:** R-016 (revoked account kept access) — sessions are now
  physically purged at disablement instead of ending at the next profile read.

## Context

Disabling an account already removed its authorization through `status =
'active'` filters, but its stored sessions survived until the next profile
read, and no operator could force either state change. The owner wanted the
first administrative lifecycle slice without opening an HTTP surface whose
permission contract is not reviewed yet. The launcher already carries a
single-use provisioning path with a dedicated non-owner role and atomic audit,
so the same execution shape can serve a closed lifecycle command.

## Decision

The owner chose a guarded operator command. Consequences of that shape:

1. Login is resolved by normalized login; no user identifier is accepted from
   the caller, and no response enumerates accounts.
2. Disablement is a compare-and-set on the expected status; a concurrent change
   fails closed rather than overwriting it.
3. The revision bump invalidates cached authorization derivations.
4. Session deletion and audit are part of the same transaction, so a partial
   revocation cannot be committed.
5. Success prints one bounded line with the new revision and the number of
   revoked sessions; failures print the opaque code only.

## Consequences

- The socle gains a complete, tested enable/disable mechanism without a new
  permission or an administrative web surface.
- Operators still need local access to the packaged artifact and the DPAPI
  provisioner secret; this is deliberate for the qualification phase.
- The main and production databases remain out of bounds under ADR-0015; only
  disposable databases can be targeted until a later owner decision.
- Invitations, password reset, MFA, device management and an administrative
  HTTP lifecycle remain absent (T11).
