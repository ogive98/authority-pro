# ADR-0037 — Authority Control Center OIDC federation

**Decision status:** ACCEPTED 2026-12-25 — the owner instruction "il faut
implementer le module authentification complet qui sera liées avec control
center" records the decision to implement a complete confidential OIDC client
for the Authority Control Center and to bind verified federated identities to
existing Authority Pro accounts.  
**Capability status:** IMPLEMENTED locally — backend confidential client,
Authorization Code + PKCE S256, EdDSA JWT/JWKS verification, V14
`identity.oidc_identities`, account resolution/linking, session start and
best-effort logout revocation, plus the login-page federation entry and error
reporting. Local full clean verify passes with 612 unit/architecture/contract
tests and 8 packaged integration tests (2026-12-30, after the local staging
bootstrap, S1 staging launcher and S2 OIDC client-secret file increments; 610
before the bootstrap increment; 557 at the OIDC lot); frontend passes 174 tests
across 23 files. A live local exchange against a
locally built Control Center on disposable databases passed 25/25 browser
checks on 2026-12-26 (loopback HTTP only); after Control Center fix `02fbf38`,
a one-click local re-qualification passed 29/29 browser checks on 2026-12-29
(loopback HTTP only), superseding the two-click workaround; remote CI run
`52504436604` at `62a989f` passed all five jobs on 2026-12-29. On 2026-12-30
the OIDC client secret may be delivered through
`AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE`, a fail-closed
`AUTHORITY_PRO_MODE=staging` launcher/datasource path exists locally and the
local-only dedicated staging bootstrap (`migrate-staging-local` /
`verify-staging-local` via `npm run staging:bootstrap` /
`npm run staging:verify`) was executed locally on fixed
`authority_pro_staging` (V1–V14, runtime verified, never `authority_pro`);
all are local only and staging execution and readiness gates S0–S5 remain NOT
MET. Commit `eb43e1b` was pushed to `origin main` on 2026-12-30 and Foundation
run `52709552854` at `eb43e1b` passed all five jobs on 2026-12-30 (confirmed
with `gh run watch --exit-status`). The packaged staging launcher was then
started locally against fixed `authority_pro_staging` in a startup smoke test
(liveness 200, expected readiness 503, OIDC disabled, HSTS/Secure cookie
headers, no hosted contact). No production, signing-key rotation or
HTTPS/HSTS qualification is claimed.
**Proposal date:** 2026-12-25.  
**Decision authority:** Project owner (instruction of 2026-12-25).  
**Governance level:** N1.  
**Source principles:** [Platform Constitution](../00-GOVERNANCE/PLATFORM-CONSTITUTION.md)
(fail-closed configuration, no implicit privilege);
[ADR-0002](ADR-0002-modular-monolith.md) (modular monolith and closed roots);
[ADR-0026](ADR-0026-identity-control-plane-audit-append.md) (only the four named
identity adapters may write control-plane audit records).  
**Related evidence:** [Identity and Access §10.17](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md#1017-oidc-federation-evidence--2026-12-25),
[OpenAPI contract](../15-FOUNDATION-9.5/phase-2/openapi/authority-pro-v1.yaml),
[OIDC staging qualification runbook — prepared, not executed](../19-LEVEL-D-EXECUTION/05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md),
[Local quickstart](../LOCAL-QUICKSTART.md).

## 1. Context and problem

Authority Pro already owns local password authentication, sessions, throttling,
account lifecycle, password reset, global revocation and tenant scope
selection. The Authority Control Center is the platform identity authority for
Control Center users and publishes an OIDC provider under
`/control/v1/oidc`, with EdDSA-signed ID and access tokens carrying the
`authority_edition` claim. Operators asked for a complete authentication flow
linked to that provider while keeping the local account model, the five closed
Modulith roots and the existing session and authorization contracts unchanged.

The implementation must not introduce an OAuth2/JWT client library, must not
auto-provision accounts, must not store tokens or secrets in PostgreSQL, must
not invent a new audit writer, and must stay fail-closed when federation is
unconfigured or partial.

## 2. Scope, non-scope and ownership

In scope: confidential server-side OIDC client (`client_secret_basic`), OIDC
discovery under the configured issuer, Authorization Code + PKCE S256,
single-use pending transaction bound to the browser session, strict ID-token
and access-token validation, JWKS-based EdDSA verification with key caching,
V14 federated identity link table, resolution by `(issuer, subject)` or
normalized email to an existing active local account, session rotation and
principal indexing, logout-time refresh-token revocation, fail-closed
`AUTHORITY_PRO_OIDC_*` configuration, OpenAPI updates, Angular login entry and
localized error reporting.

Out of scope: live Control Center end-to-end qualification, account creation or
provisioning through OIDC, profile synchronization, group or role mapping from
provider claims, token refresh or background access-token use, IDP-initiated
login, single logout across sessions, a new audit writer or audit event for
OIDC, new Modulith roots or exports, production deployment or main-database
migration.

Owners: Authority Control Center owns provider endpoints, signing keys, client
registration and token claims. Authority Pro owns account resolution, local
sessions, configuration and the browser redirect surface. Access remains the
sole permission authority; OIDC authentication grants no permission by itself.

## 3. Options and trade-offs

### Option A — Confidential backend client with JDK primitives and existing session (chosen)

Implement discovery, PKCE S256, token exchange, EdDSA verification and JWKS
caching with the JDK `HttpClient`, Ed25519, `MessageDigest` and Jackson 3
inside the existing `identity` root. Bind verified subjects to existing local
accounts through a dedicated link table and reuse the existing session
rotation, principal indexing and authorization paths.

Benefits: no new dependency or root, secrets and tokens stay server-side,
existing account lifecycle and permission rules apply unchanged, deterministic
unit tests with ephemeral keys and fake provider/store. Costs: the client owns
its own discovery cache, JWKS cache and strict claim rules; refresh tokens are
kept only in the server-side session and not persisted.

### Option B — Add a Spring Security OAuth2 client / JWT library

Rejected: it would add dependencies to the offline repository, bypass the five
root boundaries or pull a new configuration model, while the Control Center
contract is narrow enough to validate explicitly and test deterministically.

### Option C — Browser-side implicit or public client

Rejected: tokens would be exposed to the browser, PKCE alone would not protect
a confidential client secret, and the existing session and CSRF boundary would
be duplicated or weakened.

## 4. Decision

Implement the following backend components inside the `identity` root:

- `OidcSettings` reads eight allowlisted environment keys through the locked
  property source: `AUTHORITY_PRO_OIDC_ISSUER`,
  `AUTHORITY_PRO_OIDC_CLIENT_ID`, `AUTHORITY_PRO_OIDC_CLIENT_SECRET`,
  `AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE`,
  `AUTHORITY_PRO_OIDC_REDIRECT_URI`, `AUTHORITY_PRO_OIDC_WEB_ORIGIN`,
  `AUTHORITY_PRO_OIDC_EDITION` (default `pro`) and
  `AUTHORITY_PRO_OIDC_AUDIENCE` (default `authority-control-center`). All
  required keys are all-or-none; none disables federation, a partial or
  invalid set refuses startup with `OIDC_CONFIGURATION_INVALID`. When
  federation is configured, exactly one of `AUTHORITY_PRO_OIDC_CLIENT_SECRET`
  and `AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE` must be set; both or neither
  refuse startup. The file form requires an absolute regular non-symlink file,
  1–4096 bytes, strict UTF-8 single-line content with optional single trailing
  LF/CRLF, no NUL/CR/embedded LF/whitespace/control characters and at most 512
  characters. HTTPS is required except loopback HTTP, redirect URI must be
  absolute without query and not root, web origin must have no path or query,
  and the client secret, file path and file value are never echoed.
- A local staging launcher mode `AUTHORITY_PRO_MODE=staging` (added 2026-12-30,
  runbook gate S1) requires loopback `AUTHORITY_PRO_DB_HOST=127.0.0.1`, an
  explicit port in 1–65535, an absolute runtime credential file, an HTTPS
  public URL, an exact trusted-proxy allow-list and a valid worker ID; it
  refuses `AUTHORITY_PRO_DATABASE`, environment secrets and non-staging
  overrides, fixes the database to `authority_pro_staging`, prevalidates OIDC
  settings and verifies the runtime datasource before starting Spring with
  locked production profile properties. `AUTHORITY_PRO_MODE=production` still
  fails closed with `MODE_INVALID`; at the S1/S2 snapshot no staging
  migration/bootstrap path existed. Later on 2026-12-30, local-only
  `migrate-staging-local` / `verify-staging-local` modes and
  `tools/staging-bootstrap.mjs` were added and executed locally against the
  fixed `authority_pro_staging` database only; a hosted staging database
  still requires a separate approved procedure.
- `OidcLoginService` creates a 5-minute single-use pending transaction with a
  high-entropy state, nonce and PKCE verifier, computes the S256 challenge,
  sanitizes `returnUrl` to `/app` or `/app/...` (default `/app/tenants`),
  compares state in constant time and resolves the account only after the
  provider exchange.
- `ControlCenterOidcProvider` discovers endpoints only under
  `{issuer}/control/v1/oidc/.well-known/openid-configuration`, requires every
  discovered endpoint to stay under `{issuer}/` normalized without user-info
  or fragment, sends client credentials only in the server-side Basic header,
  exchanges the code with `code_verifier`, verifies ID and access tokens and
  exposes best-effort refresh-token revocation.
- `EdDsaJwtVerifier` accepts only `alg=EdDSA` with a bounded `kid`, refuses
  `jku`, `jwk`, `x5u` and `crit` headers, parses Ed25519 OKP keys from JWKS,
  caches keys for five minutes and allows one refresh for an unknown `kid`
  after a 30-second floor.
- `OidcTokenRules` verifies issuer, audience, `azp`, `sub`, constant-time
  `nonce`, `email_verified=true`, `authority_edition` and time claims for ID
  tokens, and issuer, audience, matching `sub`, `authority_edition` and time
  claims for access tokens.
- `JdbcFederatedIdentityStore` resolves an existing `(issuer, subject)` link,
  otherwise links a single active local account by normalized email; it never
  auto-provisions, refuses disabled, unlinked, ambiguous or already-linked
  accounts, and retries once after a unique-key race.
- `OidcAuthController` exposes the three OIDC operations, stores the pending
  transaction in the session, removes it on every callback outcome, starts the
  session through the shared rotation helper, stores the refresh token in the
  session and redirects browser outcomes only to the configured web origin
  with whitelisted error codes.
- `AuthController` logout invalidates the local session first and then revokes
  the stored refresh token best-effort; a provider failure never blocks local
  logout.

## 5. Interfaces, contracts and data

HTTP surface (only when the runtime datasource is installed):

| Method and path | Behavior |
|---|---|
| `GET /api/v1/auth/oidc/availability` | 200 `{"enabled": bool}` with `Cache-Control: no-store`; never creates a session |
| `GET /api/v1/auth/oidc/start?returnUrl=` | 302 to the discovered authorization endpoint with Authorization Code + PKCE S256; 503 `OIDC_UNAVAILABLE` when disabled or the provider cannot be reached |
| `GET /api/v1/auth/oidc/callback` | 302 to the configured web origin application path, or to `/login?oidcError=<code>` with whitelisted codes `state`, `expired`, `provider`, `unlinked`, `locked`, `conflict`, `unavailable`, `disabled`; 503 `OIDC_UNAVAILABLE` when federation is not configured |

The committed OpenAPI document gains these three operations and the
`OidcAvailability`, `OidcUnavailable` and `OIDC_UNAVAILABLE` components; the
contract drift test now counts 13 operations.

V14 `V14__identity_oidc_federation.sql` creates `identity.oidc_identities`
owned by `authority_pro_owner` with primary key `(issuer, subject)`, unique
`(issuer, user_id)`, foreign key to `identity.users`, bounded issuer/subject
and optional normalized email, `linked_at` and `last_login_at`. PUBLIC,
runtime and provisioner privileges are revoked; the runtime receives only
`SELECT, INSERT, UPDATE` and no delete. No secret, token or password is stored
in the table.

## 6. Security, privacy and trust boundaries

The browser never receives the client secret, authorization code exchange
details, raw provider errors, tokens or state values other than the redirect
parameters it must echo. The pending transaction is stored only in the
server-side session and is removed before validation so it cannot be replayed;
the callback error redirect is built exclusively from the configured web
origin and whitelisted codes. Return URLs are restricted to the application
area and reject whitespace, control characters and backslashes.

Named limits: no signing-key rotation drill was executed; the 2026-12-25
implementation tests use ephemeral Ed25519 keys and fake provider/store/transport,
while the 2026-12-26 local qualification exercised live discovery, code exchange
and logout revocation only against a locally built Control Center on loopback
disposable databases. Local logout revocation is best-effort;
the provider response is ignored and repeated logout is not audited. OIDC
produces no new audit record and no new metric or log line, in line with
ADR-0026 which keeps the four named identity adapters as the only
control-plane audit writers; login-success audit remains out of scope. Provider
roles or groups are not mapped; permissions stay local through existing
membership and Access evaluation. Idle/absolute session lifetimes, the
three-session cap and throttling keep their existing behavior; federated login
is not separately throttled beyond the existing session cap. Local loopback
HTTP is allowed for development only, and TLS cookies/deployment remain
subject to the existing production gates. No production activation or main
database migration is claimed.

## 7. Failure, recovery and operations

Federation is disabled when none of the eight allowlisted keys is set; a
partial or invalid configuration refuses startup, and a configured federation
requires exactly one secret source. In staging mode the environment secret is
refused (`SECRET_ENVIRONMENT_FORBIDDEN`) and only the credential file is
accepted. In disabled state the availability probe
returns `enabled=false`, start returns 503 `OIDC_UNAVAILABLE` and the callback
redirects to the login page with `oidcError=disabled`. Discovery, network,
non-200, malformed JWKS or endpoint escapes map to unavailable/refused outcomes
without caching partial endpoints. Pending transactions expire after five
minutes and are consumed once. Account lookup failures and unique races roll
back their transaction and return a conflict, unlinked, locked or unavailable
code without leaking provider details. Session-start or limiter failures after
a successful exchange map to `unavailable` and never keep a partial session.

## 8. Observability

No OIDC-specific log line, metric, alert or audit row is added. Existing
authentication metrics and the four existing identity audit adapters are
unchanged. Failure mapping is visible only through the bounded redirect error
code and standard HTTP statuses; provider payloads and tokens are never
logged. Any future OIDC audit or metric must be approved separately, including
revisiting the ADR-0026 writer inventory if a fifth writer is proposed.

## 9. Tests, acceptance and evidence

Backend adds 71 JUnit tests across seven classes: `OidcSettingsTest` (8),
`OidcTokenRulesTest` (11), `OidcLoginServiceTest` (12),
`EdDsaJwtVerifierTest` (9), `ControlCenterOidcProviderTest` (11),
`OidcAuthControllerTest` (11) and `JdbcFederatedIdentityStoreTest` (9).
Existing tests are extended for the three contract operations, the new
environment allowlist and logout revocation. Local full backend clean verify
on 2026-12-25 passes with 557 unit/architecture/contract tests plus 8 packaged
integration tests, Spotless formatting and JaCoCo thresholds. On 2026-12-30,
nine tests cover the client-secret file contract and staging settings
(`OidcSettingsTest` +3, `LocalDatabaseInputTest` +3, `SkeletonSettingsTest`
+3), and `PackagedSkeletonIT` adds packaged staging and secret-file refusal
assertions. Later on 2026-12-30, two further tests cover the local-only staging
bootstrap (`LocalDatabaseInputTest` +1, `SkeletonSettingsTest` +1) with
extended packaged `migrate-staging-local`/`verify-staging-local` refusal
assertions; local clean verify reports 612 unit/architecture/contract tests and
8 packaged integration tests, Spotless clean (403 Java files) and JaCoCo
71.89% line / 68.60% branch (610 and 72.01% / 68.49% at the S1/S2 snapshot).
The local staging bootstrap run against fixed `authority_pro_staging`
reported `STAGING_BOOTSTRAP_OK target=authority_pro_staging created=false
migrations=14 history=14` and `STAGING_VERIFY_OK target=authority_pro_staging
history=14`; main `authority_pro` was not opened. Frontend `session.service` and login specs cover
availability, redirect sanitization, error mapping and localized strings; the
frontend passes 174 tests across 23 files with coverage 93.28% statements,
86.26% branches, 98.77% functions and 93.85% lines.

Local qualification applied V1–V14 to the disposable
`authority_pro_l07_ui_test` database through packaged `migrate-local`; the
run exposed and fixed a pre-existing column-order check for
`runtime.workflow_instance` in `LocalDatabase` schema verification, after
which migration reported `MIGRATION_OK count=0`. The running `data-local`
application returned `{"enabled":false}` from the availability probe with no
OIDC configuration, and the existing password login/logout HTTP flow stayed
green. The main `authority_pro` database was not contacted. Dated evidence is
recorded in the
[evidence matrix](../15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md) and
[current state](../15-FOUNDATION-9.5/CURRENT-STATE.md).

**Live local Control Center qualification — 2026-12-26 (local validation only,
no commit, no remote CI, no production):** a disposable Control Center database
(`authority_cc_oidc_local`, loopback 5441, local Control Center jar built from
a dirty Control Center worktree left unmodified) and the disposable Authority
Pro database `authority_pro_l07_ui_test` were used; the main Authority Pro
database `authority_pro` was never opened and the main Control Center database
`authority_cc` (5440) was untouched. An OIDC client was created through the
operator API (`POST /control/v1/operator/oidc/clients`: `CONFIDENTIAL`, edition
`pro`, `ACTIVE`, redirect URI
`http://127.0.0.1:4200/api/v1/auth/oidc/callback`, scopes
`openid profile email offline_access`); its generated secret stayed only in an
ignored local file and was never displayed, logged or committed. With the seven
`AUTHORITY_PRO_OIDC_*` variables set, discovery returned endpoints under the
loopback issuer with `EdDSA` and `S256`, availability returned HTTP 200
`{"enabled":true}`, and a real Playwright Chromium journey passed 25/25 checks:
the active portal account `oidc.operator@authority.local` completed `start` →
`authorize` → callback → `302 /app/tenants`, saw the scope-selection screen with
tenant `UI tenant`, roles `TENANT_ADMIN` and `TENANT_OWNER` and user
`OIDC Operator`, had `/api/v1/auth/me` 200 with `login=oidc.operator@authority.local`
and an HttpOnly session cookie, then logout returned `/login`, `/api/v1/auth/me`
401 and `/app/tenants` redirected to `/login`. Refusals behaved as designed:
the unlinked portal account went to `/login?oidcError=unlinked` with the
localized message, the disabled local account went to `/login?oidcError=locked`
with its localized message, both leaving `/api/v1/auth/me` at 401.
`identity.oidc_identities` held exactly one row (issuer `http://127.0.0.1:4300`,
normalized login `oidc.operator@authority.local`, `last_login_at` set) and none
for the refusals (no auto-provisioning); the disposable Control Center audit
held `OIDC_CLIENT_CREATED=1`, `OIDC_TOKEN_REVOKED=2`,
`OIDC_AUTHORIZE_GRANTED=6`, `OIDC_TOKEN_ISSUED=6` and
`PORTAL_ACCOUNT_REGISTERED=3`. Captured navigation URLs, `Location` headers,
local logs and final DOM contained no client secret, password or
access/ID/refresh token (only the single-use PKCE `code` parameter appeared in
the callback `Location`). Evidence: `tmp/oidc-local/evidence/oidc-browser-evidence.json`,
four screenshots in the same directory and `tmp/oidc-local/RAPPORT-OIDC-LOCAL.md`
(ignored by Git). Named limits: loopback HTTP only, `CC_ENV=development`,
non-Secure cookie and the local harness authentication rate limit raised to 100,
so this is not a production, HTTPS/HSTS, TLS-cookie, key-rotation, remote CI or
real Control Center qualification; the pre-existing Control Center frontend
defect `safePortalRedirect` rejects the absolute `redirect` URL in
`/connexion?redirect=...` and falls back to `/portail`, so the journey was
qualified with a two-click workaround (portal sign-in, then relaunch from
Authority Pro) and the Control Center repository was not modified; the existing
Authority Pro backend jar was reused without rebuild; fixtures were injected
only into the disposable database; no commit and no remote CI run existed at
that local step. This redirect limitation was removed on 2026-12-29 by Control
Center fix `02fbf38` and the one-click re-qualification recorded below.

**Remote CI qualification — 2026-12-29:** commit `62a989f`
(`feat(identity): add Control Center OIDC federation (ADR-0037)`, 55 files,
4613 insertions, 117 deletions) was pushed to `origin main` after recording
the 2026-12-26 evidence; the Foundation workflow run `52504436604` at
`62a989f` passed all five jobs on 2026-12-29 (confirmed with `gh run watch
--exit-status`): documentation 0 errors (134 documents, 1800 links,
12 diagrams); frontend 174 tests across 23 files with coverage 93.28% /
86.26% / 98.77% / 93.85%; backend 557 unit/architecture/contract tests and
8 packaged tests, BUILD SUCCESS; security passed (gitleaks, Trivy blocking
scan, license report, SBOM); migrations passed (V1–V14 applied and validated
on the disposable database with `CiMigrationQualification` 1/1,
`OutboxQualification` 16/16, `WorkflowQualification` 12/12 and
`PITR_VALIDATION_OK`). Observation: the workflow migrations step label still
reads "Apply and validate V1-V13 on the disposable database" although the
qualification test asserts the V1–V14 chain; label-only discrepancy, not
changed here. Named limits: this run qualifies the committed snapshot only,
not a live/production Control Center, HTTPS/HSTS, key rotation or production
activation; the main database was not contacted.

**One-click local re-qualification — 2026-12-29 (local validation only; no
production):** Control Center fix `02fbf38` (`fix: redirection OIDC portail en
un seul clic`) makes `safePortalRedirect` accept and normalize the same-origin
absolute redirect and makes `navigateAfterLogin` perform a full-page
`window.location.assign` for `/control/` targets. Against Control Center
`main` at `02fbf38` (left unmodified) on disposable `authority_cc_oidc_local`
(loopback 5441, migrations V1–V21 applied at startup) and disposable
`authority_pro_l07_ui_test` (main databases untouched), with the Control Center
local jar and rebuilt frontend dist on loopback `http://127.0.0.1:4300`
(`CC_ENV=development`, non-Secure cookie, local harness authentication rate
limit 100) and the existing Authority Pro jar/dist on 4200, a new Playwright
Chromium journey (`tmp/oidc-local/oidc-one-click-test.mjs`) passed 29/29
checks: from `/login`, one click on "Continuer avec Authority Control Center"
and one portal login submit completed `302 /api/v1/auth/oidc/start` → `302
/control/v1/oidc/authorize` → `/connexion` → full-page
`/control/v1/oidc/authorize` → `302 /api/v1/auth/oidc/callback` (with `code`
and `state`) → `302 /app/tenants` without ever visiting `/portail`; the
scope-selection screen showed tenant `UI tenant`, roles `TENANT_ADMIN` and
`TENANT_OWNER`, user `OIDC Operator`, `/api/v1/auth/me` returned 200 with
`login=oidc.operator@authority.local`, `AUTHORITY_PRO_SESSION` was HttpOnly;
logout returned `/login`, `/me` was no longer 200 and `/app/tenants` redirected
to `/login`; the unlinked and disabled portal accounts ended in one click on
`/login?oidcError=unlinked` and `/login?oidcError=locked` with their localized
messages and no session. No secret, token or JWT appeared in captured URLs,
`Location` headers, final DOM or local logs (`backend.log` 0 bytes,
`cc-backend.log` 4288 bytes); the single-use code appeared only in the callback
navigation with `code` and `state`. Evidence:
`tmp/oidc-local/evidence-one-click-2026-12-29/oidc-one-click-evidence.json`,
five screenshots (`cc-login-active.png`, `active-tenants.png`,
`unlinked.png`, `locked.png`, `logged-out.png`) and
`tmp/oidc-local/RAPPORT-OIDC-UN-CLIC-2026-12-29.md` (ignored); local stacks and
the disposable PostgreSQL container were stopped afterwards. This supersedes
the two-click workaround limitation of the 2026-12-26 local exchange at local
disposable level only. Named limits: loopback HTTP, `CC_ENV=development`,
non-Secure cookie and rate limit 100; not a production, HTTPS/HSTS,
TLS-cookie, key-rotation or real Control Center qualification; the ignored
local harness only added the CSP hash of the Control Center inline script; no
test count changes, no OIDC audit writer, metric or log; main databases stay
at V1.

## 10. Migration, rollout and reversal

V14 adds the link table and is applied by the normal `migrate-local` path on
the disposable draft; the main database and production remain untouched under
ADR-0015. Rollout requires a registered confidential client in the Control
Center, the eight allowlisted environment keys with exactly one secret source
(`AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE` in staging) and a restart; without
them federation stays disabled and local password login is unchanged. The
local `AUTHORITY_PRO_MODE=staging` launcher is unqualified on staging; the
local-only staging bootstrap was executed only against the fixed local
`authority_pro_staging` database, and hosted staging migration remains
unqualified. Production rollout remains blocked by ADR-0015 and hardening
gates G1–G8. Reversal removes the
routes, controller/configuration, client package and V14 table in a separately
approved migration; existing local accounts and sessions are unaffected
because linking never changes credentials or permissions.

## 11. Decision and approval record

Implemented on 2026-12-25 under the owner instruction "il faut implementer le
module authentification complet qui sera liées avec control center".
**Accepted on 2026-12-25 by the project owner instruction**, limited to the
local OIDC federation client, V14 link table and frontend login entry
described above. Open items before production use: real Control Center client
registration and production-scope end-to-end exchange qualification (the
2026-12-26 exchange, and its 2026-12-29 one-click re-qualification after
Control Center fix `02fbf38`, ran only against a locally built Control Center
on loopback disposable databases); signing-key rotation drill; decision on
provider role mapping, login-success audit and OIDC observability;
TLS/domain/clock operations; explicit reopening of the main-database migration
and deployment gates. Remote CI run `52504436604` at `62a989f` passed all five
jobs on 2026-12-29. The staging / production-scope qualification runbook and
checklist is prepared in
[05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md](../19-LEVEL-D-EXECUTION/05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md)
(preparation only; not executed; readiness gates S0–S5 are NOT MET), with the
2026-12-30 local S1/S2 implementation recorded below. Not authorized by this
record: production activation, main-database migration, account
auto-provisioning, new audit writers, new Modulith roots or exports, or any
change to ADR-0015/ADR-0032 gates.

**S1 staging launcher and S2 client-secret file — 2026-12-30 local
implementation only.** Under the owner selection "Implémenter S1 + S2
(Recommandé)", the identity settings add `AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE`
(exactly one secret source; absolute regular non-symlink file, 1–4096 bytes,
strict UTF-8 single-line with optional single trailing LF/CRLF, bounded at 512
characters, no echo of value or path; invalid files still refuse with
`OIDC_CONFIGURATION_INVALID`), and the packaged launcher adds the fail-closed
`AUTHORITY_PRO_MODE=staging` path (loopback host and explicit port, absolute
runtime DB credential file under the same bounded file contract, HTTPS public
URL, exact trusted-proxy allow-list, valid worker ID, fixed
`authority_pro_staging` database, `AUTHORITY_PRO_DATABASE` and environment
secrets refused, `SECRET_ENVIRONMENT_FORBIDDEN`, OIDC prevalidation and
runtime-role datasource verification before Spring, locked production Spring
profile, `STAGING_STARTUP_REFUSED` on failure, no value/path echo).
`AUTHORITY_PRO_MODE=production` still fails closed with `MODE_INVALID`. Local
verification: backend clean verify 2026-12-30 passed 610
unit/architecture/contract tests and 8 packaged integration tests, Spotless
clean (403 Java files), JaCoCo 72.01% line / 68.49% branch; no staging host,
DNS, TLS certificate, database, secret, container or production system was
contacted. Named limits: staging execution is NOT EXECUTED; on-staging
qualification of S1/S2 and readiness gates S0, S3, S4 and S5 remain NOT MET;
no staging database migration/bootstrap mode existed at that S1/S2 snapshot
(local-only bootstrap added later the same day, below), so a hosted staging
database must still be migrated and configured by a separate approved
procedure;
hardening gate G2 remains NOT MET and ADR-0015 option B keeps the main
database `authority_pro` at V1; no production activation, key-rotation drill,
OIDC audit writer, metric or log is added. Remote CI evidence: commit `ec3adce`
was pushed to `origin main` on 2026-12-30 and Foundation run `52695091948` at
`ec3adce` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 610 unit,
architecture and contract tests and 8 packaged integration tests with BUILD
SUCCESS and coverage checks met, remote frontend 174 tests across 23 files,
remote documentation 0 errors with 135 documents, 1819 links, 12 diagrams and
428/428 tool tests, remote migrations V1–V14 with OutboxQualification 16/16,
WorkflowQualification 12/12 and PITR_VALIDATION_OK, and security passed); this
remote run qualifies the committed local S1/S2 snapshot only and does not
execute staging or change the limits above.

**Local-only dedicated staging bootstrap — 2026-12-30 local execution only.**
Under the owner instruction "go pour le bootstrap staging dédié local, sans
toucher à authority_pro ni à la prod mais comment", the packaged launcher adds
fail-closed `migrate-staging-local` and `verify-staging-local` modes over the
fixed loopback coordinates and fixed `authority_pro_staging` database, and
`tools/staging-bootstrap.mjs` adds `npm run staging:bootstrap` /
`npm run staging:verify`. The tool verifies the packaged JAR/receipt SHA-256,
uses local DPAPI-verified credentials, restricts psql to the `postgres` catalog
and `authority_pro_staging` (never `authority_pro`), sends passwords through
stdin without echo and withholds raw Docker output. It creates/hardens the
fixed database (owner `authority_pro_owner`, recognized marker, PUBLIC revoked,
CONNECT restricted to migrator/runtime, connection limit 8, schema grants and
default privileges), runs packaged Flyway V1–V14 with the migrator role and
verifies the IDENTITY schema profile, then verifies with the least-privilege
runtime role. Local execution: `STAGING_BOOTSTRAP_OK
target=authority_pro_staging created=false migrations=14 history=14` and
`STAGING_VERIFY_OK target=authority_pro_staging history=14`, artifact SHA-256
`950ae1c7623aed5e7de02715144cfb4e60a9f0bad53a4a09dc4b71486bfedf53`, ignored
evidence `tmp/staging-bootstrap/prepare-1798615323753.json` and
`verify-1798615353282.json`. Tests: seven new tool tests, two new backend tests
and extended packaged refusal assertions; local clean verify 612
unit/architecture/contract tests and 8 packaged integration tests, Spotless
clean (403 Java files), JaCoCo 71.89% line / 68.60% branch; root `npm test`
435/435 and documentation validation 0 errors (135 documents, 1819 links, 12
diagrams). Named limits: local database only; no hosted staging host, DNS, TLS,
secret, staging database or production system was contacted; main
`authority_pro` was not opened or migrated and stays at V1; staging execution
is NOT EXECUTED; on-staging S1/S2 qualification and readiness gates S0, S3, S4
and S5 remain NOT MET; `AUTHORITY_PRO_MODE=production` still fails closed with
`MODE_INVALID`, hardening gate G2 remains NOT MET and ADR-0015 option B stays
in force. Commit `eb43e1b` was pushed to `origin main` on 2026-12-30 and
Foundation run `52709552854` at `eb43e1b` passed all five jobs on 2026-12-30
(confirmed with `gh run watch --exit-status`; remote backend log reports 612
unit/architecture/contract tests and 8 packaged integration tests with BUILD
SUCCESS and coverage checks met, remote frontend reports 174 tests across 23
files, remote documentation reports 0 errors with 135 documents, 1819 links,
12 diagrams and 435/435 tool tests, and remote security passed); this remote
run qualifies the committed local bootstrap snapshot only and does not execute
staging or change the named limits above. On 2026-12-30 the packaged staging launcher was also started locally against `authority_pro_staging` in a startup smoke test (no external network contact): `AUTHORITY_PRO_MODE=staging` with fixed loopback `127.0.0.1:5434`, an absolute DPAPI-derived runtime credential file removed after the run, `AUTHORITY_PRO_PUBLIC_URL=https://authority-pro.staging.local`, trusted proxy `127.0.0.1/32`, worker `authority-pro-staging-smoke`, and OIDC unconfigured. Observed: liveness 200 `UP`, readiness 503 `OUT_OF_SERVICE` (existing closed-nucleus readiness), `/api/v1/auth/oidc/availability` 200 `{"enabled":false}` with `Cache-Control: no-store` and `Strict-Transport-Security: max-age=15768000` via the trusted loopback forwarded-HTTPS path, `/api/v1/auth/csrf` 204 with `XSRF-TOKEN` cookie attributes `Secure`/`SameSite=Lax`/`Path=/` and HSTS, unauthenticated `/api/v1/auth/me` 401 `AUTHENTICATION_REQUIRED`, and `/` 403 `application/problem+json`; the runtime password and any generated password were absent from the log; the process was stopped and the credential file was removed. Evidence: `tmp/staging-smoke/smoke-1798620277889.json` (ignored). This is local startup validation only; no hosted staging host, DNS, TLS, secret or production system was contacted, and hosted staging execution and gates S0–S5/G2 remain NOT MET.
