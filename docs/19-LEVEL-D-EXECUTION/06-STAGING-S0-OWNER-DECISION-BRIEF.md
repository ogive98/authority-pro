# Staging S0 — owner decision dossier for hosted staging (prepared, not signed)

**Decision status:** PREPARATION ONLY — no owner decision is recorded by this
document. Gate S0 (staging authorization) stays NOT MET until a dated owner
decision answers every field of §3 and the outcome is recorded in this dossier
and in [CURRENT-STATE.md](../15-FOUNDATION-9.5/CURRENT-STATE.md). Nothing in
§5–§7 of the
[OIDC staging qualification runbook](05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md)
may be executed on the strength of this dossier alone.

**Delivery status:** Prepared on 2026-12-30 as documentation only under the
owner go of 2026-12-30. No staging host, DNS record, TLS certificate, Control
Center OIDC client, secret, key, backup, database or container was created,
installed, started, rotated or contacted for it. No Authority Pro or Control
Center source, configuration or runbook procedure was changed. Production
deployment remains NOT APPROVED,
[ADR-0015](../adr/ADR-0015-main-database-level.md) option B stays in force
(`authority_pro` stays at V1, `authority_cc` stays untouched), hosted staging
execution stays NOT EXECUTED, gates S0–S5 and hardening gate G2 stay NOT MET,
and `AUTHORITY_PRO_MODE=production` still fails closed with `MODE_INVALID`.
Commit `4916368` was pushed to `origin main` on 2026-12-30 and Foundation run
`52729350347` at `4916368` passed all five jobs on 2026-12-30 (confirmed with
`gh run watch --exit-status`; remote documentation 0 errors with 136 documents,
1849 links, 12 diagrams and 435/435 tooling tests).

**How to use this dossier:** Part A (§2) records the staging contracts already
fixed by the OIDC staging qualification runbook, the deploy secret-handling
contract and the ADRs; the owner confirms them and does not need to restate
them. Part B (§3) lists the choices and values only the owner can provide;
every field is `Pending — owner`. Part C (§4) is the sign-off block that turns
S0 into MET when completed, dated and recorded.

## 1. Scope and guardrails

- **Staging only:** dedicated staging environment, explicitly not production
  and not the production host; no production or customer data; no network,
  storage or credential path to `authority_pro`, `authority_cc`, production
  databases or production secret stores.
- **Preparation is not acceptance:** local S1/S2 implementation and tests, the
  local-only `authority_pro_staging` bootstrap, the local packaged staging
  smoke and the prepared hosted staging DB bootstrap template with fake-tool
  tests are not staging qualification evidence.
- **No secret material** in the repository, environment variables,
  command-line arguments, logs, URLs, browser storage, screenshots or
  evidence; secrets stay in the approved staging secret store or root/service
  owned credential files and are never echoed.
- **No gate is closed by preparation:** this dossier authorizes no host,
  DNS, TLS, secret, key, client, database, container or production action.
  S3–S5 remain NOT MET until their own evidence is recorded.

## 2. Part A — contracts already fixed (owner confirms, no new choice)

| Area | Fixed contract | Source |
|---|---|---|
| Scope and guardrails | Dedicated staging only, never production or the production host; no weakening of TLS, HSTS, CSP, cookies or proxy trust; stop conditions in runbook §8 | [OIDC staging runbook](05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md) §1, §8 |
| Topology | Two separate public HTTPS staging origins (Control Center and Authority Pro), each behind its own TLS-terminating reverse proxy on a dedicated staging host; loopback-only backends; TLS 1.2/1.3; HTTP port 80 returning `301`; NTP-synchronized clocks; no route to production databases or secret stores; explicit proxy forwarded headers and exact proxy trust | [OIDC staging runbook](05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md) §4.1 |
| Authority Pro staging launcher | `AUTHORITY_PRO_MODE=staging` requires `AUTHORITY_PRO_DB_HOST=127.0.0.1` exactly, an explicit decimal `AUTHORITY_PRO_DB_PORT` in 1–65535, an absolute `AUTHORITY_PRO_RUNTIME_PASSWORD_FILE`, an HTTPS `AUTHORITY_PRO_PUBLIC_URL`, a non-empty exact `AUTHORITY_PRO_TRUSTED_PROXIES` allow-list and a valid `AUTHORITY_PRO_WORKER_ID`; fixed database `authority_pro_staging`; `AUTHORITY_PRO_DATABASE` and environment secrets refused; `AUTHORITY_PRO_MODE=production` fails closed with `MODE_INVALID`. Consequence: under the current launcher a hosted staging PostgreSQL must be reachable on `127.0.0.1` of the Authority Pro staging host; a remote database would require a separate authorized S1 increment | [OIDC staging runbook](05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md) §4.2, [ADR-0037](../adr/ADR-0037-identity-oidc-federation.md) |
| Authority Pro OIDC settings | The eight allowlisted `AUTHORITY_PRO_OIDC_*` keys are all-or-none; exactly one secret source, `AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE` in staging; issuer origin only (`https://<cc-staging-host>`); discovery under `{issuer}/control/v1/oidc/.well-known/openid-configuration`; redirect URI `https://<ap-staging-host>/api/v1/auth/oidc/callback`; origin-only web origin; audience `authority-control-center`; edition `pro`; invalid or partial settings refuse startup with `OIDC_CONFIGURATION_INVALID` without echo | [OIDC staging runbook](05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md) §4.2 |
| Authority Pro HTTP profile | `__Host-authority_pro_session` (`Secure`, `HttpOnly`, `SameSite=Lax`, `Path=/`, no `Domain`) and Secure CSRF cookie; HSTS `max-age=15768000` without `includeSubDomains`/`preload` only behind the allow-listed proxy; build-specific CSP script hash without `script-src 'unsafe-inline'`; `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`, restrictive `Permissions-Policy`; proxy denies `/actuator`, dotfiles, source maps, `.env`, `.sql` and `.log` paths | [OIDC staging runbook](05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md) §4.2, [ADR-0013](../adr/ADR-0013-production-http-profile.md) |
| Control Center staging settings | `CC_ENV=production`, `CC_COOKIE_SECURE=true`, `CC_FORWARD_HEADERS_STRATEGY=native`, `CC_PORTAL_PUBLIC_URL=https://<cc-staging-host>`, `CC_OIDC_ISSUER` equal to Authority Pro's issuer, `CC_OIDC_AUDIENCE=authority-control-center`, `CC_SECRET_REQUIRE_OPAQUE=true`, three distinct 32-byte opaque `file:` secrets (`CC_MFA_ENCRYPTION_KEY`, `CC_MFA_CHALLENGE_SECRET`, `CC_SIGNING_MASTER_KEY`), dedicated staging database with non-superuser app role owning no tables and no audit mutation grants, production rate limit `10` per `PT60S` unless an owner-approved bounded staging exception is recorded, TLS/CSP/HSTS/cookie hardening; `ProductionSafety` must accept the configuration; portal `cc_portal_session` (`Secure`, `HttpOnly`, `SameSite=Lax`, `Path=/`) and operator `cc_session` (`Secure`, `HttpOnly`, `SameSite=Strict`, `Path=/`) | [OIDC staging runbook](05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md) §4.3 |
| Secret and credential-file contract | No secret in repository, environment, command-line arguments, logs or evidence; source files under `/etc/authority-pro/secrets/` root-owned mode `0600`, exposed read-only (`0400`) to the service user, TLS private key at the root-owned `0600` `/etc/authority-pro/tls/privkey.pem` convention, separate per-role database secrets, backup passphrases off-host; credential files are absolute, regular, non-symlink, bounded UTF-8, no echoed value or path | [deploy/README.md](../../deploy/README.md) secret-handling contract, [OIDC staging runbook](05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md) §4.2 |
| Synthetic fixtures | Synthetic staging data only; active linked portal/local account pair, unlinked portal account, disabled/locked local account, optional conflict/ambiguous fixture and optional portal MFA; staging `ADMIN` with password and TOTP, second distinct `ADMIN` if double control applies; no reused production passwords or TOTP secrets | [OIDC staging runbook](05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md) §4.4 |
| Registration and execution checklists | Client created through the operator API (`clientType: CONFIDENTIAL`, edition `pro`, exact HTTPS callback, four scopes `openid profile email offline_access`, one-time secret captured directly into the approved store); pre-flight, discovery/JWKS, browser journeys, audit and hygiene checks | [OIDC staging runbook](05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md) §5, §6 |
| Evidence hygiene | Non-secret evidence only outside the repository or in an ignored staging directory with restrictive permissions; secret-aware scan reporting only `FOUND`/`NOT FOUND`; raw staging evidence never committed; redacted summary only after secret scan and owner review | [OIDC staging runbook](05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md) §6.4 |
| Key rotation drill | Staging only, after S0–S5 and the active journey pass; pre-drill staging backups and restore path; Ed25519 signing-key rotation and signing master-key rotation checks, optional MFA key rotations and optional client-secret replacement; audit chain checks; never production | [OIDC staging runbook](05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md) §7 |
| Stop, rollback and teardown | Stop conditions include any secret exposure, any production contact, TLS/HSTS/CSP/cookie/proxy-trust failure, OIDC discovery or availability failure, audit failure, key loss or any unmet gate; rollback and end-of-run teardown disable/revoke clients, stop services, remove temporary credentials and certificates, destroy or seal staging data and archive non-secret evidence | [OIDC staging runbook](05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md) §8 |

## 3. Part B — owner-provided choices and values (all pending)

Every subsection below must be answered by the owner before S0 can be recorded
as MET. Only non-secret values (hostnames, paths, role names, retention
periods, dates) are recorded here; secret values are never written into this
dossier, the repository, chat, tickets or evidence.

### B1 — Hosts and domains

- FQDN of the Control Center staging origin (`https://<cc-staging-host>`).
- FQDN of the Authority Pro staging origin (`https://<ap-staging-host>`).
- Hosting provider, location and IP addresses; whether two distinct hosts or
  one shared dedicated staging host.
- DNS zone and record ownership; who creates and updates the records.
- Explicit confirmation that neither host is, routes to, or shares storage,
  network or credentials with the production host.
- Authorized execution window (UTC).

**Owner value:** Pending — owner.

### B2 — TLS and DNS/TLS operations

- Certificate authority or ACME source; SAN list matching B1.
- Non-secret certificate and private-key paths on the staging host (same
  root-only `0600` convention as Part A).
- Renewal mechanism and owner; TLS 1.2/1.3 only; HTTP port 80 to HTTPS `301`.
- NTP source and who records the observed UTC offset before the run.

**Owner value:** Pending — owner.

### B3 — Staging PostgreSQL target

- Database host and confirmation of the current launcher loopback constraint
  (`127.0.0.1` on the Authority Pro staging host), with PostgreSQL version
  (deploy template targets 16.16), or an explicit decision to authorize a
  separate S1 increment for a remote database (not implemented).
- Instance ownership and port(s) for the Authority Pro and Control Center
  staging databases.
- Database names: fixed `authority_pro_staging` for Authority Pro; staging
  Control Center database name chosen by the owner.
- Roles (runtime, migrator, provisioner, backup) and least-privilege rules
  (non-superuser app role owning no tables; no audit mutation grants on
  `cc_audit_event`).
- Staging backup/PITR scope required before the run and before the rotation
  drill, off-host staging backup location, restore path record; distinct from
  production archives.
- Confirmation that no staging database has a path to `authority_pro` or
  `authority_cc`.

**Owner value:** Pending — owner.

### B4 — Secret storage and credential-file paths

- Named secret custodian/owner (S5) and approved secret store.
- Absolute non-secret paths on the staging host for:
  `AUTHORITY_PRO_RUNTIME_PASSWORD_FILE`;
  `AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE` (populated only after client
  registration); TLS certificate and private key; Control Center opaque
  `file:` references for `CC_MFA_ENCRYPTION_KEY`, `CC_MFA_CHALLENGE_SECRET`,
  `CC_SIGNING_MASTER_KEY` (three distinct 32-byte values) plus any
  `*_PREVIOUS` transition file; Control Center database credentials; synthetic
  `ADMIN` password and TOTP secret delivery channel; backup passphrase/escrow.
- Confirmation that all credential files follow the Part A contract
  (absolute, regular, non-symlink, bounded UTF-8, root/service owned,
  `0600`/`0400`, no value or path echo).
- Who generates each secret and when (generation only after the dated S0
  decision, in a separate authorized step; never in this dossier).
- Rotation owner and interval for staging credentials.

**Owner value:** Pending — owner.

### B5 — Synthetic accounts and fixtures

- Staging email domain used for synthetic portal and local accounts.
- Active linked fixture (local tenant, roles, user identity); unlinked
  fixture; locked/disabled fixture; optional conflict/ambiguous fixture;
  portal MFA enabled or not.
- Staging `ADMIN` operator identity(ies) and TOTP delivery; whether a second
  distinct `ADMIN` is provided if double control applies to key rotation.
- Confirmation that only synthetic data is used, with no production or
  customer rows and no production password or TOTP reuse.

**Owner value:** Pending — owner.

### B6 — Evidence location and retention

- Location of raw non-secret staging evidence (outside the repository, or a
  dedicated ignored staging directory) and its permissions.
- Retention period, archive location and disposal date.
- Named owner reviewer for the redacted summary and for the secret-aware
  `FOUND`/`NOT FOUND` scan.
- Confirmation that raw evidence is never committed and cookie values,
  tokens and secrets are never captured.

**Owner value:** Pending — owner.

### B7 — Staging key-rotation drill

- Authorized drill scope: Ed25519 signing-key rotation, signing master-key
  rotation, optional MFA key rotations (`mfa-challenge-secret`,
  `mfa-encryption-key`) and optional client-secret replacement.
- Pre-drill staging backup target, off-host copy location and recorded
  restore path.
- Double-control approver identity if staging operator policy requires it.
- Drill window/order relative to the active OIDC journey, and whether a
  second login after the JWKS cache window is scheduled.

**Owner value:** Pending — owner.

### B8 — Teardown and destruction

- End-of-run criteria and date; whether the staging environment is ephemeral
  or retained.
- Staging data destruction or sealing method and who executes and attests it.
- Disabling/revoking staging OIDC clients and removing temporary credentials
  and certificates.
- Archiving non-secret evidence and recording the outcome; no production
  resource touched.

**Owner value:** Pending — owner.

### B9 — Dated staging authorization statement

- Explicit owner statement, dated and signed, authorizing dedicated staging
  qualification only — explicitly not production and not the production host.
- Named operators/executors and authorized execution window.
- Any bounded staging exception (for example an auth rate limit) with its
  exact owner-approved value, or `none`.
- Acknowledgement that S3–S5 must be met through their own recorded evidence
  before execution, that each provisioning step requires its own explicit go,
  and that no production action is authorized.
- Owner decision reference to be recorded in this dossier and in the tracking
  documents.

**Owner value:** Pending — owner.

## 4. Part C — decision sign-off block (to be completed by the owner)

```
Owner decision reference: Pending — owner
Decision date (UTC): Pending — owner
Scope confirmed staging-only, not production: [ ] yes
B1–B9 answered: [ ] yes
Bounded staging exceptions: Pending — owner (none or exact value)
Authorized execution window (UTC): Pending — owner
Owner signature/instruction quote: Pending — owner
```

S0 becomes MET only after this block is completed with a dated owner decision
and the resulting status is recorded in [CURRENT-STATE.md](../15-FOUNDATION-9.5/CURRENT-STATE.md).
S3–S5 then remain NOT MET until their own evidence is recorded.

## 5. Gate status at preparation (unchanged)

| Gate | State on 2026-12-31 |
|---|---|
| S0 — Staging authorization | NOT MET — dossier prepared, no dated owner decision |
| S1 — Authority Pro staging runtime path | NOT MET for staging execution — local implementation, local-only bootstrap, local smoke and a prepared hosted staging DB bootstrap/verification template tested with fake tools only; no hosted contact or execution |
| S2 — OIDC client-secret delivery | NOT MET for staging execution — local implementation and tests only, no staging secret delivered |
| S3 — Dedicated staging topology | NOT MET — no host, DNS or certificate exists; only a provisioning template and static tests exist, NOT EXECUTED |
| S4 — Control Center staging production safety | NOT MET — no staging Control Center, database or secret exists |
| S5 — Evidence, teardown and secret custody approval | NOT MET — no custodian, store, evidence location or teardown acceptance recorded |
| G2 — Production launcher activation | NOT MET — `AUTHORITY_PRO_MODE=production` fails closed with `MODE_INVALID`; ADR-0015 option B in force |

## Explicit limits

- This dossier authorizes nothing: no host, DNS, TLS, secret, key, OIDC
  client, database, container or production system is contacted, generated or
  changed by it.
- Preparation is not acceptance: local tests, local bootstrap, local smoke,
  the prepared hosted staging DB bootstrap template and its fake-tool tests are
  not staging qualification evidence and no operational acceptance is claimed.
- Production remains NOT APPROVED, hardening gates G1–G8 remain
  NOT MET/DEFERRED, ADR-0015 option B stays in force, `authority_pro` stays
  at V1 and `authority_cc` stays untouched.

## Related documents

- [OIDC staging qualification runbook — prepared, not executed](05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md)
- [Production hardening runbook — prepared, not deployed](03-PRODUCTION-HARDENING-RUNBOOK.md)
- [ADR-0037 — Authority Control Center OIDC federation](../adr/ADR-0037-identity-oidc-federation.md)
- [ADR-0013 — Production HTTP profile](../adr/ADR-0013-production-http-profile.md)
- [ADR-0015 — Main database level](../adr/ADR-0015-main-database-level.md)
- [Production deployment assets — prepared, not deployed](../../deploy/README.md)
- [Current state](../15-FOUNDATION-9.5/CURRENT-STATE.md)
