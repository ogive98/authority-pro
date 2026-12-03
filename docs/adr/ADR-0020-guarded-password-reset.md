# ADR-0020 — Guarded operator password reset (G2b extension)

- **Status:** ACCEPTED (owner tranche, 2026-12-03). Password reset is exposed as a
  guarded local operator mode, not as an administrative HTTP API and not through
  email.
- **Decision parameters:**
  - One packaged mode, `reset-local`, replaces any administrative endpoint or
    self-service flow.
  - The mode reads the operator password, the target account's normalized login
    and the new password twice as four bounded stdin lines under the existing
    `LocalDatabase` rules; the two password lines must match exactly.
  - The change runs as `authority_pro_provisioner` in one transaction:
    provisioning guard present, exactly one account resolved by normalized
    login, the credential row locked `FOR UPDATE`, the BCrypt hash rewritten
    with scheme `bcrypt`, `authorization_revision` incremented, all stored
    sessions of that principal deleted, and one `schema_version 2`
    control-plane audit record (`identity.password.reset`) appended.
  - Any missing guard, unknown account, missing credential, hash failure, lost
    update or audit failure rolls back the whole change and exits with
    `PASSWORD_RESET_REFUSED`.
  - The guarded `tools/password-reset.mjs` accepts only the disposable
    `authority_pro_l07_ui_test` database, requires
    `AUTHORITY_PRO_PASSWORD_RESET=execute`, accepts no password flag and reads
    the secret lines from stdin.
  - `V8__identity_password_reset.sql` grants the provisioner only column-level
    `SELECT (user_id)` and `UPDATE (password_hash, scheme, changed_at)` on
    `identity.password_credentials`; reading a stored hash remains denied.
- **Scope:** V8, the mode, the identity application and JDBC adapters, the
  guarded tool and its tests, documentation and the risk register. No email
  delivery, no HTTP route, no permission, no tenant membership change and no
  production deployment.
- **Risk addressed:** R-015 (forgotten credential with no recovery path). The
  operator can restore access without ever reading the stored hash, and every
  prior session of the account is revoked by the same transaction.

## Context

The lifecycle slice (ADR-0019) covered disable and enable, but an operator whose
account was locked out, or whose password had to be rotated after an incident,
had no reviewed recovery path. The owner rejected an email flow for this phase
(no mail infrastructure, no token delivery contract) and an administrative HTTP
route (permission surface not reviewed). The provisioning guard and the
column-level grant pattern already exist, so the reset can reuse the closed
execution shape of `disable-local`/`enable-local`.

## Decision

The owner chose a guarded operator command with the same shape as the lifecycle
modes. Consequences of that shape:

1. No password ever appears in a flag, an environment variable, a log line or
   the evidence file; both secret lines come from stdin and are wiped after use.
2. The two password lines are compared before any database work, so a typo never
   reaches the store.
3. The credential row is locked before hashing, so a concurrent reset or
   credential change fails closed instead of overwriting it.
4. The revision bump invalidates cached authorization derivations and forces
   re-authentication; session deletion and audit share the transaction, so a
   partial revocation cannot be committed.
5. Success prints one bounded line with the new revision and the number of
   revoked sessions; failures print the opaque code only.
6. The provisioner can write the hash columns but can never read
   `password_hash`, so the reset cannot be turned into an offline attack.

## Consequences

- The socle gains a complete, tested credential-recovery mechanism without an
  email provider, a new permission or an administrative web surface.
- Operators still need local access to the packaged artifact and the DPAPI
  provisioner secret; deliberate for the qualification phase.
- The main and production databases remain out of bounds under ADR-0015; only
  disposable databases can be targeted until a later owner decision.
- Self-service reset with email, MFA, invitations, device management and an
  administrative HTTP lifecycle remain absent (T11).
