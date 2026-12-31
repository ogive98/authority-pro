# OIDC staging qualification runbook and checklist — S1/S2 implemented locally, not executed

**Decision status:** PREPARATION ONLY — no new decision is taken here. The
production deployment remains NOT APPROVED and
[ADR-0015](../adr/ADR-0015-main-database-level.md) option B stays in force: the
main database `authority_pro` stays at V1, the main Control Center database
`authority_cc` stays untouched, and production launcher activation remains
blocked until a separate signed owner reopening satisfies all five X-01
preconditions. ([Production hardening runbook](03-PRODUCTION-HARDENING-RUNBOOK.md) gates
G1–G8 stay NOT MET or DEFERRED.)

**Delivery status:** Prepared on 2026-12-29 as documentation only, under the
owner's selection of the preparation option following the one-click local
re-qualification and its remote CI qualification. This runbook and checklist
close no gate: no staging host, DNS record, TLS certificate, Control Center OIDC
client, secret, key, backup, database or container was created, installed,
restarted, rotated or contacted for it. No Authority Pro or Control Center
source, configuration or runbook was changed. The only executed OIDC evidence
remains the local loopback qualification of 2026-12-29 recorded in
[Identity and Access](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md) and
[ADR-0037](../adr/ADR-0037-identity-oidc-federation.md). On 2026-12-30, under
the owner selection "Implémenter S1 + S2 (Recommandé)", the S1 staging
launcher/datasource path and the S2 OIDC client-secret file mechanism were
implemented and locally tested without contacting any staging host, the main
database or production; the runbook checklist itself remains unexecuted.
Commit `ec3adce` was pushed to `origin main` on 2026-12-30 and Foundation run
`52695091948` at `ec3adce` passed all five jobs on 2026-12-30 (confirmed with
`gh run watch --exit-status`); this remote run validates the committed local
S1/S2 snapshot only and neither executes this runbook nor qualifies any staging
gate. Later on 2026-12-30 the local-only dedicated staging bootstrap
(`npm run staging:bootstrap` and `npm run staging:verify`, fixed local
`authority_pro_staging` on loopback `127.0.0.1:5434`) was executed locally
with V1–V14 and runtime verification; it never opened `authority_pro` and did
not provision or contact a hosted staging environment. Commit `eb43e1b` was
pushed to `origin main` on 2026-12-30 and Foundation run `52709552854` at
`eb43e1b` passed all five jobs on 2026-12-30 (confirmed with
`gh run watch --exit-status`); this remote run validates the committed local
bootstrap snapshot only and neither executes this runbook nor qualifies any
staging gate. On 2026-12-30 the packaged staging launcher was also started
locally against fixed `authority_pro_staging` in a startup smoke test
(liveness 200 `UP`, readiness 503 `OUT_OF_SERVICE`, OIDC disabled, HSTS and
Secure XSRF cookie headers via the trusted loopback forwarded-HTTPS path,
unauthenticated `/api/v1/auth/me` 401, `/` 403; runtime credential file
removed after the run; evidence `tmp/staging-smoke/smoke-1798620277889.json`,
ignored); it made no hosted staging contact and this runbook remains
unexecuted. On 2026-12-30 the [S0 owner decision dossier](06-STAGING-S0-OWNER-DECISION-BRIEF.md)
was prepared as documentation only under the owner go; it authorizes no action
and gate S0 stays NOT MET until a dated owner decision answers its fields. On
2026-12-31, under the owner instruction "on vas essayer de tt faire ( possible )
avant tt acheter", the [hosted staging pre-purchase preparation runbook](07-HOSTED-STAGING-PREPARATION-RUNBOOK.md)
added staging-only env/systemd templates under `deploy/staging/` and the
secret-aware evidence scan tool (`npm run evidence:scan`) as preparation only;
no purchase, host, DNS, TLS, secret, database, container or hosted execution
occurred at that snapshot. On 2026-12-31, under a separate explicit owner go
("go"), a staging-only hosted DB bootstrap/verification procedure template and
loopback `pg_hba` template were added under `deploy/staging/` and tested
locally with fake tools only (8 new tool tests, root suite 452/452, `npm run
check:docs` 0 errors); no database, container, host, secret or staging/production
system was contacted or executed. The S1 hosted-staging DB procedure is now
covered by a prepared template only; hosted staging execution and qualification
remain NOT MET.

**Execution status:** NOT EXECUTED — S1 and S2 are implemented locally on
2026-12-30, the local-only fixed `authority_pro_staging` bootstrap was
executed and verified locally the same day, and a hosted staging DB
bootstrap/verification procedure template was prepared and fake-tool tested
locally on 2026-12-31, but no gate is qualified for staging execution: live on-staging qualification of S1/S2 and gates S0/S3/S4/S5
remain NOT MET. A future execution
needs a separate explicit owner go, a dedicated staging environment that is not
production, and resolution of the gaps in §3. This document must not be cited
as evidence that staging, HTTPS/HSTS, Secure cookies, a real Control Center
client or a key-rotation drill was run.

## 1. Purpose, scope and guardrails

This runbook defines the repeatable preparation, execution, evidence and
reversal steps for qualifying Authority Pro's confidential OIDC client against a
**dedicated staging Control Center over public HTTPS**, with production
security settings. It addresses the ADR-0037 open item "real Control Center
client registration and production-scope end-to-end exchange qualification"
at staging level only.

**In scope:** staging prerequisites and readiness gates; dedicated staging
topology and configuration; real Control Center OIDC client registration over
the operator API; Authority Pro production HTTP profile settings
(`__Host-authority_pro_session`, Secure cookies, HSTS, proxy trust, CSP build
hash); OIDC discovery/JWKS verification; one-click active, unlinked and
disabled/locked browser journeys; logout revocation; audit and link checks;
non-secret evidence hygiene; a signing-key rotation drill; rollback, stop
conditions and teardown.

**Out of scope:** any production deployment, activation, migration, DNS/TLS
change, secret installation or data copy on a production host; migration of the
main database; account auto-provisioning; provider role or group mapping;
login-success audit, OIDC metrics or log lines; IDP-initiated login or
single logout; desktop/legacy clients; a production signing-key decision; H09
host-loss recovery; changing ADR-0015, ADR-0032 or any permission model.

Binding guardrails:

- **No production or main database contact:** use only dedicated staging hosts,
  staging databases and synthetic staging identities; never import production
  or customer data, never point a staging run at `authority_pro` or
  `authority_cc`.
- **No secret material in repository, environment variables, command-line
  arguments, logs, URLs, browser storage, screenshots or evidence.** Client
  secrets, passwords, TOTP secrets, tokens, private keys and master keys stay in
  the approved staging secret store or root-owned `0600` credential files.
  Captured evidence records only booleans, headers, names, identifiers, key IDs,
  event names, counts and status codes.
- **No weakening to pass a check:** do not disable certificate verification,
  TLS, HSTS, CSP, Secure cookies or proxy-trust checks; do not switch to
  `CC_ENV=development`; do not use loopback HTTP as a staging substitute; do not
  raise rate limits merely to hide failures (if a staging exception is
  authorized, record its exact bounded value).
- **Staging only:** Control Center runbooks under the sibling Control Center
  repository (`docs/runbooks/KEY-ROTATION.md`, `SECRET-VAULT.md`,
  `INCIDENT-RESPONSE.md`, `RELEASE-ROLLBACK.md`) apply to the staging host;
  their production instructions must not be replayed on production.
- **Stop on any stop condition in §8**; record the failure and do not mark the
  checklist item passed.

## 2. Executed baseline and the staging gap

The local baseline is useful as a functional reference, not as staging
evidence:

| Dimension | Local qualification 2026-12-29 (executed, local disposable only) | Staging target (not executed) |
|---|---|---|
| Control Center | Local jar/frontend from `main` at `02fbf38`, loopback `http://127.0.0.1:4300`, `CC_ENV=development`, disposable `authority_cc_oidc_local` | Dedicated staging host, public HTTPS origin, `CC_ENV=production`, production-safety checks, opaque secrets, persistent staging database |
| Authority Pro | Existing jar/dist, loopback `http://127.0.0.1:4200`, local profile, disposable `authority_pro_l07_ui_test` | Production HTTP profile behind TLS proxy on a dedicated staging host, dedicated staging database, build with CSP hash |
| Client | Confidential client created through the operator API on the disposable database | Real staging client created through the operator API on the staging Control Center, `ACTIVE`, edition `pro`, exact HTTPS callback, four scopes |
| Browser journey | Playwright Chromium 29/29 PASS: one-click active, unlinked, locked, logout; never visited `/portail`; no secret/token/JWT in URLs, `Location`, DOM or logs | Same journeys over HTTPS with trusted certificate, Secure/HttpOnly cookies, HSTS and CSP enforced, plus staging audit/link/evidence checks |
| Remaining named limits | Loopback HTTP, non-Secure cookie, rate limit 100, no HTTPS/HSTS, no Secure cookie, no signing-key rotation drill, no real Control Center | All must be replaced by staging evidence; none is claimed by this preparation |

## 3. Readiness gates (all NO-GO until separately met)

No item in §5–§7 may be executed until every gate below is met and recorded in
a dated owner decision. Preparing this document satisfies none of them.

| Gate | Requirement | State on 2026-12-31 |
|---|---|---|
| S0 — Staging authorization | Separate explicit owner go naming the dedicated staging hosts, domains, DNS/TLS, staging databases, synthetic data, secret handling and staging-only key-rotation drill; explicitly not production and not the production host | NOT MET — preparation only; S0 decision dossier prepared on 2026-12-30 ([06-STAGING-S0-OWNER-DECISION-BRIEF.md](06-STAGING-S0-OWNER-DECISION-BRIEF.md)), awaiting a dated owner decision |
| S1 — Authority Pro staging runtime path | A separately authorized increment implements and qualifies a staging-capable production-profile launcher/datasource path under the credential-file contract, without contacting the main database; production activation remains unlaunchable through the packaged launcher (`AUTHORITY_PRO_MODE=production` fails closed with `MODE_INVALID`), and ADR-0015 option B still blocks activation | NOT MET for staging execution — local implementation and tests 2026-12-30 (`AUTHORITY_PRO_MODE=staging`, loopback host and explicit port, absolute DB runtime credential file, fixed `authority_pro_staging`, pre-Spring runtime verification, locked production Spring profile), plus local-only staging bootstrap (`migrate-staging-local`/`verify-staging-local` via `npm run staging:bootstrap`/`staging:verify`) executed locally with V1–V14 and runtime verification, and a local packaged staging-mode startup smoke executed against fixed `authority_pro_staging` on 2026-12-30 (liveness 200, readiness 503 expected, OIDC disabled, HSTS/Secure cookie headers, no hosted contact; `tmp/staging-smoke/smoke-1798620277889.json` ignored); no hosted staging host contact or live qualification; the hosted staging DB bootstrap/verification procedure template and loopback `pg_hba` template are prepared under `deploy/staging/` and tested locally with fake tools only on 2026-12-31 (8 new tool tests, root suite 452/452), NOT EXECUTED on any host, database or container (pre-purchase preparation runbook 07 §5; executing it requires a separate explicit owner go after S0); hardening gate G2 NOT MET; option B in force |
| S2 — OIDC client-secret delivery under the secret contract | Authority Pro must accept the OIDC client secret from a credential file under the P4 secret contract, with exactly one secret source, no secret material in environment variables in staging, and no echoed value or path | NOT MET for staging execution — local implementation and tests 2026-12-30 (`AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE`, absolute regular non-symlink bounded UTF-8 file contract, exactly one of `CLIENT_SECRET`/`CLIENT_SECRET_FILE`, `SECRET_ENVIRONMENT_FORBIDDEN` for environment secrets in staging, `OIDC_CONFIGURATION_INVALID` without echo); no staging secret delivered or qualified |
| S3 — Dedicated staging topology | Two dedicated staging public origins (Control Center and Authority Pro) with DNS, trusted browser-valid TLS certificates, NTP-synchronized clocks, reverse proxies forwarding only `/control/` or `/api/` to loopback backends, and no production host or data | NOT MET — no host, certificate or DNS exists |
| S4 — Control Center staging production safety | Staging Control Center starts with `CC_ENV=production`, `CC_COOKIE_SECURE=true`, native forwarded headers, non-default database credentials with non-superuser app role owning no tables and no audit mutation grants, opaque secret references, distinct keys, an active `pro` edition, a staging `ADMIN` with TOTP and synthetic portal accounts; `ProductionSafety` accepts the configuration | NOT MET — no staging Control Center or secret exists |
| S5 — Evidence, teardown and secret custody approval | Named owner for staging secrets and backups, approved secret store/credential paths, non-secret evidence location and retention, and teardown/destruction plan accepted before the first secret is generated | NOT MET — no staging secret or evidence location approved |

Execution stops at S0–S5 today; the local S1/S2 implementation changes no
staging, main-database or production authorization, and the remaining sections
are the future procedure, not an authorization to run it.

## 4. Staging topology and configuration

### 4.1 Topology

Use two separate same-origin staging deployments, each behind its own
HTTPS-terminating reverse proxy on a **dedicated staging host** (never the
production host):

| Origin | Frontend | Backend proxied | Notes |
|---|---|---|---|
| `https://<cc-staging-host>` | Control Center portal (`/connexion`, `/portail`) and console | `/control/` → loopback Control Center backend | Public OIDC issuer; no loopback or development settings; HSTS/CSP/cookie hardening as in the Control Center repository |
| `https://<ap-staging-host>` | Authority Pro Angular bundle | `/api/` → loopback `http://127.0.0.1:8080` | Same-origin production HTTP profile; CSP build hash from the exact staged bundle |

Both hosts must have trusted, unexpired certificates matching their hostnames,
TLS 1.2/1.3, synchronized clocks (NTP; record observed UTC offset before the
run; it must be well within the OIDC transaction and token tolerances), and no
route from staging to production databases or secret stores. Backends listen on
loopback only; proxies set explicit `Host`, `X-Forwarded-For`,
`X-Forwarded-Proto`, `X-Forwarded-Host`, `Forwarded ""` and `Connection ""`
headers and allow only the proxy peer to assert forwarded headers.

### 4.2 Authority Pro staging settings

The eight allowlisted OIDC keys are all-or-none: setting none disables
federation; a partial or invalid set refuses startup with
`OIDC_CONFIGURATION_INVALID` without echoing the secret, file path or value.
When federation is configured, exactly one of `AUTHORITY_PRO_OIDC_CLIENT_SECRET`
and `AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE` must be set (both or neither
refuses startup). HTTPS is mandatory outside loopback.

| Variable | Staging value or rule |
|---|---|
| `AUTHORITY_PRO_OIDC_ISSUER` | `https://<cc-staging-host>` — origin only, no path/query/fragment/userinfo; discovery uses `{issuer}/control/v1/oidc/.well-known/openid-configuration` |
| `AUTHORITY_PRO_OIDC_CLIENT_ID` | Identifier of the staging client created in §5; matches `^[a-z0-9][a-z0-9-]{2,63}$` |
| `AUTHORITY_PRO_OIDC_CLIENT_SECRET` | Local modes only; refused in staging mode with `SECRET_ENVIRONMENT_FORBIDDEN`. Never committed, echoed, logged or placed in evidence; in staging use the file row instead |
| `AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE` | S2 mechanism for staging (and future production): absolute regular non-symlink file, 1–4096 bytes, strict UTF-8 single-line secret with optional single trailing LF/CRLF, no NUL/CR/embedded LF/whitespace/control characters and at most 512 characters; invalid, missing, relative or unreadable files refuse startup without echoing the path or value |
| `AUTHORITY_PRO_OIDC_REDIRECT_URI` | `https://<ap-staging-host>/api/v1/auth/oidc/callback` — exact match to the client registration; non-root path, no query, no wildcard |
| `AUTHORITY_PRO_OIDC_WEB_ORIGIN` | `https://<ap-staging-host>` — origin only, no path/query/fragment/userinfo |
| `AUTHORITY_PRO_OIDC_EDITION` | `pro` (or the explicit edition registered on the staging client) and matching the token `authority_edition` claim |
| `AUTHORITY_PRO_OIDC_AUDIENCE` | `authority-control-center` — must equal the staging Control Center `CC_OIDC_AUDIENCE` |

Production HTTP profile coordinates (prepared templates under
[`deploy/`](../../deploy/README.md); the staging launcher exists locally as
`AUTHORITY_PRO_MODE=staging` but remains unqualified on staging):

- `AUTHORITY_PRO_PUBLIC_URL=https://<ap-staging-host>` and
  `AUTHORITY_PRO_TRUSTED_PROXIES=<staging proxy address/CIDR>` must be set so
  the production profile accepts startup; include exactly the staging proxy,
  never a broad range.
- Session cookie `__Host-authority_pro_session`: `Secure`, `HttpOnly`,
  `SameSite=Lax`, `Path=/`, no `Domain`; CSRF cookie `Secure`.
- HSTS `Strict-Transport-Security: max-age=15768000` without `includeSubDomains`
  or `preload`, emitted only when an allow-listed proxy declares HTTPS;
  forwarded headers from unlisted peers are ignored and plain HTTP from the
  origin must not carry HSTS.
- Security headers on responses: `X-Frame-Options: DENY`,
  `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`, restrictive
  `Permissions-Policy`, and the document CSP generated with
  `node tools/csp-hashes.mjs frontend/dist/frontend/browser/index.html` after
  building the exact staged bundle (replace every `sha256-REPLACE_WITH_BUILD_HASH`
  placeholder; never add `script-src 'unsafe-inline'`).
- Proxy denies `/actuator`, dotfiles, source maps, `.env`, `.sql` and `.log`
  paths; TLS 1.2/1.3 only, session tickets off, HTTP port 80 returns `301` to
  HTTPS.
- Local staging launcher contract (implemented and tested on 2026-12-30, not
  staging-qualified): `AUTHORITY_PRO_MODE=staging` requires
  `AUTHORITY_PRO_DB_HOST=127.0.0.1` exactly, an explicit decimal
  `AUTHORITY_PRO_DB_PORT` in 1–65535, an absolute
  `AUTHORITY_PRO_RUNTIME_PASSWORD_FILE` (regular non-symlink bounded UTF-8
  credential file under the same 4096-byte contract; pool password at most
  256 UTF-8 bytes and no CR/LF/NUL), `AUTHORITY_PRO_PUBLIC_URL` (HTTPS),
  `AUTHORITY_PRO_TRUSTED_PROXIES` (non-empty exact proxy allow-list, never a
  broad regex or wildcard) and `AUTHORITY_PRO_WORKER_ID` (validated worker
  identifier). The fixed database is `authority_pro_staging`;
  `AUTHORITY_PRO_DATABASE` and environment secrets
  (`AUTHORITY_PRO_OIDC_CLIENT_SECRET`,
  `AUTHORITY_PRO_BOOTSTRAP_KEYSTORE_PASSWORD`) are refused
  (`DATABASE_SELECTION_INVALID`, `SECRET_ENVIRONMENT_FORBIDDEN`); staging keys
  are refused outside staging mode (`ENVIRONMENT_OVERRIDE_FORBIDDEN`). Before
  Spring starts, OIDC settings are prevalidated and the runtime datasource is
  opened as the least-privilege runtime role and verified against
  `current_database() = 'authority_pro_staging'`, role identity, privileges and
  schema; failures refuse with `STAGING_STARTUP_REFUSED` without echoing paths
  or secrets. Spring then runs the locked `production` profile properties
  (`__Host-authority_pro_session`, Secure cookies, HSTS, forwarded headers,
  trusted proxies) on loopback port 8080. Local-only staging bootstrap modes
  `migrate-staging-local` and `verify-staging-local` (added and executed
  locally on 2026-12-30 through `npm run staging:bootstrap` /
  `npm run staging:verify`) target only the fixed local
  `authority_pro_staging` database on `127.0.0.1:5434`: the tool restricts
  psql to the `postgres` catalog and `authority_pro_staging` (never
  `authority_pro`), sends local DPAPI-verified credentials via stdin without
  echo, hardens the database, runs packaged Flyway V1–V14 with the migrator
  role and verifies with the least-privilege runtime role. This local tool is
  not a hosted staging procedure. A prepared hosted staging DB
  bootstrap/verification procedure template now exists at
  `deploy/staging/bootstrap-authority-pro-staging.sh.example` with
  `deploy/staging/pg_hba.conf.example` (runbook 07 §5), tested locally with fake
  tools only; it has NOT been executed on any host, database or container, so
  a real staging database must still be provisioned, migrated and verified on
  the approved staging host by a separately owner-authorized execution and
  secret store. `AUTHORITY_PRO_MODE=production`
  still fails closed with `MODE_INVALID`, and local modes are not staging
  runtimes; ADR-0015 option B still blocks activation.

### 4.3 Control Center staging settings

The staging Control Center emulates production safety on a staging host.

| Variable | Staging value or rule |
|---|---|
| `CC_ENV` | `production` (enables `ProductionSafety`; never use `development` for staging) |
| `CC_COOKIE_SECURE` | `true` |
| `CC_FORWARD_HEADERS_STRATEGY` | `native` (accepted by `ProductionSafety` behind the TLS proxy) |
| `CC_PORTAL_PUBLIC_URL` | `https://<cc-staging-host>` |
| `CC_OIDC_ISSUER` | `https://<cc-staging-host>` (no trailing path; must equal Authority Pro's issuer) |
| `CC_OIDC_AUDIENCE` | `authority-control-center` (must equal Authority Pro's audience) |
| `CC_SECRET_REQUIRE_OPAQUE` | `true` |
| `CC_MFA_ENCRYPTION_KEY`, `CC_MFA_CHALLENGE_SECRET`, `CC_SIGNING_MASTER_KEY` | Opaque `file:<root-only-path>` references to three distinct 32-byte secrets; files readable by the service, `file:` provider is needed for the online rotation drill. `*_PREVIOUS` keys remain empty except during a transition, when they must also be opaque and distinct from the other keys |
| `CC_DB_URL`, `CC_DB_USER`, `CC_DB_PASSWORD`, `CC_FLYWAY_*` | Dedicated staging database; non-empty, non-development app password; application role not superuser, owns no tables, holds no `UPDATE`/`DELETE`/`TRUNCATE` on `cc_audit_event` (use the Control Center role bootstrap) |
| `CC_AUTH_RATE_LIMIT` / `CC_AUTH_RATE_WINDOW` | Keep the production default (`10` per `PT60S`) unless an explicit documented staging value is owner-approved and recorded; never silently reuse the local harness value `100` |
| `CC_TLS` termination | Control Center frontend nginx over HTTPS: CSP, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, `Permissions-Policy`, HSTS (`max-age=31536000; includeSubDomains` in its shipped nginx config) and `/control/` proxied to the backend with forwarded headers |

Cookies to verify on staging: Control Center portal session
`cc_portal_session` and operator session `cc_session` must both be `Secure`,
`HttpOnly`, `Path=/`, without `Domain`, with `SameSite=Lax` for the portal and
`SameSite=Strict` for the operator session. Control Center `ProductionSafety`
refuses startup if the cookie is not Secure, forwarded headers are disabled, the
database password is empty or a development default, opaque references resolve
to literals or are unreadable, the three core keys are equal, or the database
application role violates least-privilege rules.

### 4.4 Staging data fixtures

Use synthetic staging data only; never copy production or customer rows.

- An active `pro` edition and an active staging `ADMIN` operator with a
  password and TOTP secret delivered through the approved secret channel.
  If the staging operator count triggers Control Center double-control for key
  rotation, prepare a second distinct `ADMIN` to approve operations.
- Portal account `oidc.active@<staging-domain>` linked to one active local
  Authority Pro account with a known tenant and roles; portal account
  `oidc.unlinked@<staging-domain>` without a local account; a disabled or
  locked local Authority Pro account paired with another portal account for the
  `locked` refusal; optionally an ambiguous/already-linked fixture for the
  `conflict` refusal and a portal account with MFA enabled to exercise the
  staging portal MFA step.
- Record only synthetic identifiers and expected refusals in the run sheet; do
  not record passwords, TOTP secrets or tokens.

## 5. Control Center OIDC client registration checklist

Preconditions: S0–S5 met, staging Control Center healthy, staging database
backed up per its staging runbook, and an `ADMIN` operator session established
over HTTPS with TOTP step-up. Use a unique `Idempotency-Key` per operation and a
reason of at least 8 characters.

- [ ] Confirm the staging Control Center discovery and `pro` edition are active;
      confirm no stale staging client already exists (list
      `GET /control/v1/operator/oidc/clients`). Disable any obsolete staging
      client with a reason and idempotency key; never reuse a loopback or
      wildcard redirect URI.
- [ ] Create the client with
      `POST /control/v1/operator/oidc/clients` and CSRF, `X-Step-Up-Code`,
      `Idempotency-Key`:
      `name` (2–120 characters, staging-labelled),
      `clientType: "CONFIDENTIAL"`,
      `editionCode: "pro"`,
      `redirectUris: ["https://<ap-staging-host>/api/v1/auth/oidc/callback"]`,
      `postLogoutRedirectUris: []`,
      `scopes: ["openid", "profile", "email", "offline_access"]`,
      `reason` (staging registration rationale).
      The four scopes must be explicit: omitting `offline_access` yields a
      client without refresh-token issuance, while Authority Pro requests
      `openid profile email offline_access`.
- [ ] Verify the response: generated `clientId` (`cc-…`, matching
      `^[a-z0-9][a-z0-9-]{2,63}$`), `status: "ACTIVE"`, `clientType:
      "CONFIDENTIAL"`, edition `pro`, exactly one HTTPS redirect URI matching
      the callback, no loopback URI, and the four scopes. The one-time
      `clientSecret` is present only on creation.
- [ ] Capture the one-time `clientSecret` directly into the approved staging
      secret store/credential file (mode `0600`, root-owned, outside the
      repository and shell history). Do not print it, paste it into chat or a
      ticket, pass it in an argument, write it to documentation, logs or
      evidence. A replay with the same `Idempotency-Key` returns the client
      without a secret; treat an unexpected second secret exposure as a stop
      condition.
- [ ] Verify the Control Center audit/operations trail records
      `OIDC_CLIENT_CREATED` and `OIDC_CLIENT_CREATE` with non-secret metadata
      (client ID, type, edition, redirect count, reason) and no secret value.
- [ ] Record non-secret registration evidence: staging origin, client ID,
      type, edition, redirect URI, scopes, status, operator ID, operation ID,
      timestamp and audit event name.
- [ ] Configure Authority Pro with the client ID and the secret through the
      S2 credential file (`AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE`, absolute
      regular 0600 file; no environment secret in staging); verify the client
      list still shows one `ACTIVE` staging client and no secret is retrievable
      afterwards.
- [ ] For a future client-secret replacement: the Control Center API has no
      in-place client-secret rotation endpoint. Create a replacement client
      with a new secret, switch and verify Authority Pro, then disable the old
      client with a reason and confirm its refusal; delete the old secret only
      after the rollback window is closed.

## 6. Staging execution checklist

### 6.1 Pre-flight: TLS, proxy trust, headers, cookies and clock

- [ ] Both staging hosts resolve to the intended staging addresses only; no
      production DNS or host is contacted.
- [ ] Clocks on both hosts and the test workstation are NTP-synchronized;
      record observed UTC offset (must be far inside token and pending
      transaction tolerances; any unexplained skew stops the run).
- [ ] `http://<host>` returns `301` to `https://<host>` for both origins;
      TLS negotiation succeeds with a browser-trusted certificate, TLS 1.2/1.3
      only, no warning/interstitial.
- [ ] Authority Pro HTTPS responses carry HSTS
      `max-age=15768000` (no `includeSubDomains`, no `preload`),
      `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`,
      `Referrer-Policy: no-referrer`, the restrictive `Permissions-Policy`, and
      the build-specific CSP with a real `sha256-…` script hash and no
      `script-src 'unsafe-inline'`.
- [ ] Control Center HTTPS responses carry its expected CSP, XFO, nosniff,
      Referrer-Policy, Permissions-Policy and HSTS. `/control/` goes through the
      proxy over HTTPS; the backend is not publicly exposed.
- [ ] Trusted-proxy behavior: HSTS/forwarded scheme is produced only behind the
      allow-listed staging proxy; direct plain-HTTP or unlisted forwarded
      headers do not produce HSTS or alter redirect/secure-cookie behavior.
- [ ] `/actuator`, dotfiles, source maps, `.env`, `.sql` and `.log` paths are
      denied by the Authority Pro proxy; no secret or debug path is exposed.
- [ ] Browser cookie inspection (attribute check only, never values) shows
      Authority Pro `__Host-authority_pro_session` as `Secure`, `HttpOnly`,
      `SameSite=Lax`, `Path=/`, no `Domain`, CSRF cookie `Secure`; Control
      Center `cc_portal_session` as `Secure`, `HttpOnly`, `SameSite=Lax`,
      `Path=/`; `cc_session` as `Secure`, `HttpOnly`, `SameSite=Strict`,
      `Path=/`.
- [ ] The staged Angular bundles load under their CSP with no CSP violation or
      severe console error on `/login` and `/connexion` before starting the OIDC
      journey.

### 6.2 Discovery, JWKS and configuration

- [ ] `GET https://<ap-staging-host>/api/v1/auth/oidc/availability` returns
      HTTP 200 `{"enabled":true}` with `Cache-Control: no-store`.
- [ ] `GET https://<cc-staging-host>/control/v1/oidc/.well-known/openid-configuration`
      returns issuer equal to `https://<cc-staging-host>`, all endpoints HTTPS
      under that issuer, `EdDSA` signing and `S256` PKCE support, and no
      development/loopback endpoint.
- [ ] `GET https://<cc-staging-host>/control/v1/oidc/jwks` exposes only
      public Ed25519 OKP keys with bounded `kid` values; no private material.
- [ ] The eight allowlisted OIDC keys match the client registration exactly
      (issuer, client ID, HTTPS callback, origin-only web origin, edition,
      audience), with exactly one secret source using
      `AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE` in staging; the staging launcher
      settings (host, port, runtime credential file, public URL, trusted
      proxies, worker ID) come from the authorized staging decision; the
      control-plane OIDC configuration was not bypassed by Spring/system-property
      overrides (the launcher rejects those).
- [ ] Confirm no test or operator environment variable weakens the setup
      (e.g. no `CC_ENV=development`, no insecure TLS flag, no raised rate limit
      without an approved staging record).

### 6.3 Browser journeys and backend/audit checks

Run with Playwright Chromium or an approved equivalent against the public
staging origins, capturing only non-secret status/headers/flags/screenshots.

- [ ] **Active account:** from Authority Pro `/login`, one click on
      "Continuer avec Authority Control Center" and one Control Center login
      submit (plus TOTP if the staging portal account has MFA) complete
      `/api/v1/auth/oidc/start` → `/control/v1/oidc/authorize` → `/connexion`
      → full-page authorize → callback with single-use `code` and `state` →
      `/app/tenants`, without ever visiting `/portail`. The scope-selection
      screen shows the expected staging tenant, roles and user;
      `/api/v1/auth/me` returns 200; `/app/tenants` and other protected routes
      work; the session cookie has the attributes in §6.1.
- [ ] `identity.oidc_identities` holds exactly one row for the active user
      with the staging issuer and `last_login_at` set; no row exists for any
      refused user; no account was auto-provisioned.
- [ ] **Unlinked account:** ends on `/login?oidcError=unlinked` with the
      localized message, no session (`/api/v1/auth/me` is non-200), and no link
      row or local account created.
- [ ] **Locked/disabled local account:** ends on
      `/login?oidcError=locked` with the localized message, no session and no
      link row.
- [ ] **Conflict/ambiguous account (if fixture provided):** ends on
      `/login?oidcError=conflict` with no session; no automatic link.
- [ ] **Negative callback checks:** an altered `state`, replayed or expired
      authorization code, or mismatched redirect result in a whitelisted OIDC
      error or refusal without a session; no token is issued.
- [ ] **Logout:** Authority Pro logout invalidates the local session first
      (`/api/v1/auth/me` non-200, `/app/tenants` redirects to `/login`), and
      best-effort refresh-token revocation reaches the staging Control Center
      (audit `OIDC_TOKEN_REVOKED` when the provider call succeeds). Provider
      unavailability must never block local logout.
- [ ] **Hygiene:** captured URLs, `Location` headers, DOM, localStorage,
      sessionStorage, screenshots, browser logs and both backend logs contain no
      client secret, password, TOTP secret or access/ID/refresh token (only the
      single-use authorization code may appear in the callback navigation).
      Run a secret-aware scan that reads the secret from its protected store
      and reports only `FOUND`/`NOT FOUND`, never the value.
- [ ] **Control Center audit:** counts for `OIDC_CLIENT_CREATED`,
      `OIDC_AUTHORIZE_GRANTED`, `OIDC_TOKEN_ISSUED`, `OIDC_TOKEN_REVOKED` and
      any portal session/revocation events match the scenarios;
      `docker compose run --rm backend --verify-audit` (or the staging
      equivalent) reports `AUDIT_CHAIN_OK`; no secret appears in audit metadata
      or an audited export.
- [ ] **Non-regression:** local password login/logout still works on staging;
      unconfigured federation behavior stays fail-closed (verified separately
      by tests or on a disposable instance, not by breaking staging).

### 6.4 Evidence package

Retain only non-secret artifacts (JSON run record, header/status captures with
cookie values stripped, screenshots of synthetic accounts, audit event
names/counts, key IDs, commit hashes, timestamps, staging hostnames):

- [ ] Evidence is written outside the repository or in an ignored staging
      directory, with restrictive permissions; no secret material.
- [ ] A redacted summary may be committed to tracking docs only after the
      secret scan and owner review; raw staging evidence is not committed.
- [ ] The run record lists every checklist item as PASS/FAIL/BLOCKED with
      pointers to evidence and any stop condition encountered.
- [ ] Staging client secret, TOTP secrets, operator passwords and any exported
      tokens are not referenced by value in the evidence package.

## 7. Signing-key rotation drill (staging only)

Run only after S0–S5 and the §6 active journey pass. Use a staging backup and
staging secret backups taken before the drill; never perform this drill on
production. The Control Center signing key signs OIDC JWT/JWKS and signed
documents; Authority Pro caches JWKS for five minutes and has a 30-second
unknown-`kid` refresh floor.

Pre-drill:

- [ ] Back up the staging Control Center database and staging secret files
      (root-only, off-host staging backup) and record the restore path from the
      Control Center `BACKUP-RESTORE.md`/`RELEASE-ROLLBACK.md` runbooks.
- [ ] Record baseline: `GET /control/v1/operator/signing-keys`,
      `GET /control/v1/keys/history`, `GET /control/v1/keys/license`,
      `GET /control/v1/operator/signing-keys/rotation-status` (ADMIN), the
      active `kid` from `/control/v1/oidc/jwks`, and at least one existing
      staging signed document whose `keyId` is the active key.
- [ ] Verify `AUDIT_CHAIN_OK`, one active staging OIDC client, and a successful
      active OIDC login immediately before rotation.

Ed25519 signing-key pair rotation:

- [ ] As staging `ADMIN`, with TOTP step-up, mandatory reason, CSRF and a unique
      `Idempotency-Key`, call
      `POST /control/v1/operator/signing-keys/rotate` (console: **Opérateurs** →
      **Clés de signature** → **Rotation**). If the staging setup requires
      double control and the API answers `202`, have a distinct active `ADMIN`
      approve it under `/control/v1/operator/approvals/**`, then execute with
      the same idempotency key.
- [ ] Verify the response reports `newKeyId` and `previousKeyId`; exactly one
      key is `ACTIVE` and the old key is `RETIRED` with overlap
      (`CC_SIGNING_KEY_ROTATION_OVERLAP`, default `P7D`); both keys remain
      published in `/keys/history`; `/keys/license` serves the new public key;
      `rotation-status` shows the new key age/state and overlap.
- [ ] Verify OIDC tokens issued after rotation carry the new `kid`, JWKS
      publishes it, and an active Authority Pro login after rotation succeeds
      without a provider error (including when the new `kid` is unknown to a
      pre-rotation JWKS cache). Repeat a second login after the cache window if
      scheduled.
- [ ] Verify documents issued before rotation still verify using the old
      public key from `/keys/history`; documents/assertions issued after
      rotation use the new key. Confirm logout revocation still reaches the
      provider.
- [ ] Verify the staging audit records `SIGNING_KEY_ROTATE` and
      `SIGNING_KEY_ROTATED` with non-secret key identifiers/reason and
      `AUDIT_CHAIN_OK`. Do not delete the retired key, edit the database or
      disable audit.

Master-key and related rotations (staging only, same backup/evidence rules):

- [ ] **Signing master key:** confirm `CC_SIGNING_MASTER_KEY` is a writable
      `file:` reference and `CC_SECRET_REQUIRE_OPAQUE=true`; record only its
      vault fingerprint via the secret-vault status API/console; rotate with
      `POST /control/v1/operator/secret-vault/secrets/signing-master-key/rotate`
      (`X-CSRF-Token`, `X-Step-Up-Code`, `Idempotency-Key`, reason). Verify
      `OPERATOR SECRET_ROTATED` records `fingerprintBefore`/`fingerprintAfter`
      and never a value; public keys and `kid`s are unchanged; signing and
      verification still work; restart the staging backend and re-verify stored
      private-key decryption and an OIDC login. Back up the new secret file
      off-host and follow `KEY-ROTATION.md` for any previous-key transition.
- [ ] **Optional extended rotation:** rotate `mfa-challenge-secret` and observe
      pending MFA challenges becoming invalid (`401 CC.MFA_CHALLENGE_INVALID`),
      then rotate `mfa-encryption-key` and verify TOTP login is re-encrypted and
      still works. The same `file:` provider, audit and non-secret fingerprint
      rules apply.
- [ ] **Optional client-secret replacement:** create a replacement staging OIDC
      client per §5, switch Authority Pro's credential under S2, verify one
      click + login + logout, then disable the old client with a reason and
      verify its refusal (`CC.OIDC_CLIENT_DISABLED`/invalid client). Keep the
      old secret only until rollback is no longer needed.

Failure handling:

- [ ] On any failed rotation check, stop the drill, preserve non-secret
      evidence, and follow the Control Center `KEY-ROTATION.md` and
      `INCIDENT-RESPONSE.md` runbooks. Do not un-retire a key by hand, edit
      audit rows, delete key history or weaken checks. Restore staging from the
      pre-drill backup only if authorized; otherwise forward-fix with a new
      approved rotation and record the failure.

## 8. Stop conditions, rollback and teardown

Stop immediately and mark the run BLOCKED/FAILED on any of these:

- any secret, password, TOTP secret, token, private key or master key appears
  in output, a URL, browser storage, a log, a screenshot, the repository or an
  evidence file;
- any production host, production data, `authority_pro` or `authority_cc` is
  contacted or modified;
- certificate/TLS, HSTS, CSP, proxy-trust or Secure/HttpOnly cookie checks fail,
  a browser shows a certificate warning, or CSP is weakened to make a page load;
- OIDC discovery is not HTTPS under the staging issuer, `/authorize` is reached
  over loopback/HTTP, an endpoint escapes the issuer, availability is not
  enabled, or startup fails with `OIDC_CONFIGURATION_INVALID` because of a
  configuration mismatch;
- the active one-click journey visits `/portail`, ends without the expected
  scope-selection screen, auto-provisions or links a refused account, or leaves
  a refused session;
- audit chain verification is not `AUDIT_CHAIN_OK`, a rotation audit is missing,
  or audit metadata contains a secret;
- a rotation reports key loss, no active key, unexpected key deletion or
  private-key decryption failure;
- any staging gate S0–S5 turns out unmet or any guardrail is bypassed.

Rollback and teardown:

- **Authority Pro:** stop the staging service, restore the previous staging
  configuration/credential (and the old OIDC client if one was replaced),
  restart and re-run §6.1–§6.3 smoke checks. Do not point staging at main or
  production data.
- **Control Center:** if data or keys are corrupted, stop the service and
  restore the pre-drill staging backup and secret files following the Control
  Center `RELEASE-ROLLBACK.md`/`BACKUP-RESTORE.md` runbooks (never restart an
  old image on a migrated database); verify `AUDIT_CHAIN_OK` and production
  safety. For an ordinary failed key rotation, keep key history and follow
  `KEY-ROTATION.md`/`INCIDENT-RESPONSE.md`; never edit tables or audit.
- **End of staging run:** disable/revoke the staging OIDC clients, stop staging
  services, remove temporary credentials and certificates if the environment is
  ephemeral, and destroy or seal staging data per S5. Archive the non-secret
  evidence and record the outcome, owner decision reference, staging URLs
  (hostnames only), commit hashes and remaining gaps. No production resource is
  touched by teardown.

## 9. Exit criteria and explicit limits

Staging qualification may be recorded as PASS only when every applicable §5–§7
item passes on the dedicated staging environment, no stop condition occurs,
every evidence artifact is non-secret and the outcome is separately accepted by
the owner. Even then:

- This is **staging evidence only**; it does not approve or activate production.
  Production hardening gates G1–G8 remain NOT MET/DEFERRED, production remains
  NOT APPROVED, ADR-0015 option B remains in force and the main database stays
  at V1.
- S2 is implemented locally on 2026-12-30 through
  `AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE`, and S1 is implemented locally as
  `AUTHORITY_PRO_MODE=staging`; neither is staging-qualified and the future
  production launcher still requires a separate authorized increment.
- ADR-0037 open items outside this runbook stay open: provider role/group
  mapping, login-success audit, OIDC metrics/logs/observability, production
  TLS/domain/clock operations, production key-rotation policy and the separate
  main-database/deployment reopening.
- As of 2026-12-31 S1/S2 are **implemented and locally tested only**, the
  hosted staging DB bootstrap procedure is a **prepared template tested with
  fake tools only**, and this runbook remains **prepared and not executed**; no
  staging qualification, HTTPS/HSTS, Secure-cookie or key-rotation evidence
  exists from it.

## Related documents

- [ADR-0037 — Authority Control Center OIDC federation](../adr/ADR-0037-identity-oidc-federation.md)
- [Staging S0 owner decision dossier — prepared, not signed](06-STAGING-S0-OWNER-DECISION-BRIEF.md)
- [Identity and Access](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md)
- [ADR-0013 — Production HTTP profile](../adr/ADR-0013-production-http-profile.md)
- [ADR-0015 — Main database level](../adr/ADR-0015-main-database-level.md)
- [Production hardening runbook — prepared, not deployed](03-PRODUCTION-HARDENING-RUNBOOK.md)
- [Level D exit evidence and release record](04-LEVEL-D-EXIT-EVIDENCE-AND-RELEASE-RECORD.md)
- [Production deployment assets — prepared, not deployed](../../deploy/README.md)
- [Local quickstart](../LOCAL-QUICKSTART.md)
- [Hosted staging pre-purchase preparation runbook — prepared, not executed](07-HOSTED-STAGING-PREPARATION-RUNBOOK.md)
- [Current state](../15-FOUNDATION-9.5/CURRENT-STATE.md)
- [Implementation evidence matrix](../15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md)
