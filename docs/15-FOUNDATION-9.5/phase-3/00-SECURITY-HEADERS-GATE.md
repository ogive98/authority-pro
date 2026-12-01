# Phase 3 — Security headers qualification (increment 1)

**Decision status:** Increment 1 implements previously unspecified hardening; increment 2
implements ADR-0013 (owner-accepted 2026-11-30) at application level; increment 3
delivers the deployment-side Angular CSP generator and proxy template.
**Delivery status:** IMPLEMENTED for the local profile and for the production profile at
application level; deployment assets exist as templates; no deployable production runtime.
**Verification status:** TESTED at unit/slice level and with tooling tests on 2026-11-28
and 2026-11-30; no database used, no packaged integration rerun in increments 2–3.
**Document validation status:** DRAFT.

## 1. Scope of this increment

Address the application-emitted part of X-07: every response produced by the backend
now carries a fixed hardening set. This does not create the production profile and
does not claim HSTS or a script-restricting CSP.

## 2. Implemented controls

| Header | Value | Applies to |
|---|---|---|
| `X-Frame-Options` | `DENY` | all application responses |
| `Content-Security-Policy` | `default-src 'none'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'` | all application responses (JSON/API only) |
| `X-Content-Type-Options` | `nosniff` | all application responses |
| `Referrer-Policy` | `no-referrer` | all application responses |
| `Permissions-Policy` | `camera=(), geolocation=(), microphone=(), payment=(), usb=()` | all application responses |

The filter is registered ahead of the session and problem filters and writes the
headers before the chain runs, so rejected, unauthenticated and error responses carry
them too. A CSP for the Angular document and HSTS remain in ADR-0013: HSTS requires a trusted
HTTPS scheme, which only the production profile can establish.

## 3. Container-terminated TRACE

Tomcat terminates `TRACE` before the servlet filter chain. Its 403 response does not
carry the hardening headers. A dedicated test asserts that it does not echo request
headers and returns the standard problem envelope; this is recorded as a bounded
exception, not as header coverage.

## 4. Files changed

- `backend/src/main/java/com/authoritypro/platform/runtime/infrastructure/http/SecurityHeadersFilter.java`
- `backend/src/main/java/com/authoritypro/platform/runtime/infrastructure/http/HttpSecurityConfiguration.java` (registration)
- `backend/src/test/java/com/authoritypro/http/HttpBoundaryTest.java`

## 5. Evidence

| Check | Command | Result |
|---|---|---|
| HTTP boundary slice | `mvnw -Dtest=HttpBoundaryTest test` | 49 tests, 0 failures |
| Full backend unit suite | `mvnw test` | 182 tests, 0 failures (`55ba979`) |

Executed with the portable Temurin 21.0.13+9 JDK, Maven offline, no
`AUTHORITY_PRO_DATABASE` environment, no container started or restarted. The packaged
integration suite (7 tests) was not rerun in this increment.

## 6. Not proven

- HSTS emission under TLS and trusted proxy headers (ADR-0013).
- A CSP for the Angular document served by the frontend host; the API policy above does
  not protect it. Increment 3 generates the policy as a deployment asset; a local
  Chromium load under it passed on 2026-12-01 (§10), but no nginx or deployment serves
  it yet.
- `Secure` session/CSRF cookies in a production profile.
- Runtime scenarios requiring PostgreSQL: distributed throttling. Revocation, nested
  transactions, RLS under pooling and the atomic session cap are proven on a disposable
  database (L05 `checks=47`, `131eb81`).
- Header behavior through the frontend dev proxy or a real reverse proxy.

## 7. Next qualification increments

1. Launcher activation of the production profile and a disposable TLS/proxy rehearsal
   (blocked by [ADR-0015](../../adr/ADR-0015-main-database-level.md) until the owner
   reopens X-01; not executed).
2. ~~Browser load of the built Angular bundle under the generated CSP (item 5 of the
   ADR).~~ Executed locally on 2026-12-01 (§10).
3. PostgreSQL-dependent scenarios from the threat model, on disposable databases,
   under an explicit environment authorization.

## 8. Increment 2 — production HTTP profile (2026-11-30)

Owner decision: ADR-0013 accepted with a proxy that serves the Angular bundle,
`__Host-` Secure cookies, HSTS six months and a strict script CSP with inline styles.

| Control | Implementation | Evidence |
|---|---|---|
| Fail-closed profile | `production` refuses to start without an HTTPS public URL, a non-blank proxy allow-list, a Secure cookie and a `__Host-` session name | `ProductionHttpProfileTest`, 9 tests |
| HSTS | `max-age=15768000`, emitted only when `request.isSecure()` after the allow-listed proxy declares HTTPS | `ProductionHttpContextTest` (trusted and plain HTTP), `UntrustedForwardedHeadersTest` |
| Session cookie | `__Host-authority_pro_session`, `Secure`, `HttpOnly`, `SameSite=Lax`, `Path=/`, no `Domain` | `SessionCookieSerializerTest`, `ProductionHttpContextTest` |
| Cookie name propagation | identity, access and inventory boundaries classify the configured name | `SessionCookieNameTest`, 3 tests |
| CSRF cookie | `Secure` in production, still readable by the SPA | `ProductionHttpContextTest` |
| Proxy trust | `server.forward-headers-strategy=native` with the configured `internal-proxies` regex; unlisted peers cannot declare HTTPS | `UntrustedForwardedHeadersTest` |
| Local profile | Unchanged; HSTS absent because `max-age=0` | `HttpBoundaryTest`, 49 tests |

Local clean verify on 2026-11-30: 200 unit/architecture/contract tests and 7 packaged
integration tests, 0 failures. No database was used.

Not proven: launcher activation, a real TLS/proxy deployment, the Angular-document CSP
and hashes, and any browser load under the CSP. X-01 is decided
([ADR-0015](../../adr/ADR-0015-main-database-level.md), option B): the launcher and any
real deployment stay blocked until a restore drill passes and the decision is reopened.

## 9. Increment 3 — Angular document CSP generator (2026-11-30)

The proxy that serves the bundle applies the document policy; the hash must come from
the deployed build, not a constant.

| Asset | Purpose |
|---|---|
| `tools/csp-hashes.mjs` | Prints the sha256 hashes of the inline `<script>` bodies of a build and the full directive: `default-src 'self'; script-src 'self' 'sha256-…'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; font-src 'self'; connect-src 'self'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'; object-src 'none'` |
| `deploy/nginx/authority-pro.conf.example` | Template: TLS, six-month HSTS, the five fixed headers, the CSP placeholder, same-origin `/api` proxy with `X-Forwarded-For`/`X-Forwarded-Proto` |
| `tools/csp-hashes.test.mjs` | 4 tests: sha256 of the inline body, external scripts ignored and duplicates collapsed, strict script source with inline styles, external-only document keeps `script-src 'self'` |

Observed on the existing build: one inline script, hash
`sha256-LMY6wYoFV9I4wWzxaq1N/dTpl4iurQktw706UCHK3vM=`; the value changes with the
build and is not committed as a valid hash. Tooling suite: 78 tests, 0 failures.

Not proven: no deployment applies this policy and the template has not been parsed by nginx. A local Chromium load under the policy passed on 2026-12-01 (§10). A build that adds another inline
script or style requires regenerating the hash; the policy must never grow
`script 'unsafe-inline'`.

## 10. Increment 4 — local browser load under the document policy (2026-12-01)

The guarded L07 tool now serves the built bundle with the generated document policy:
the e2e static server computes `documentCsp(index.html)` from the artefact it serves,
adds it as `Content-Security-Policy` on HTML responses, and proxies `/api` unchanged.

| Check | Result |
|---|---|
| Header on the document | `default-src 'self'; script-src 'self' 'sha256-LMY6wYoFV9I4wWzxaq1N/dTpl4iurQktw706UCHK3vM='; …; object-src 'none'` observed on the navigation response |
| Anonymous screen | login screen renders, redirect from `/app/overview` unchanged |
| Authenticated journeys | two Chromium journeys (login, company scope, overview, inventory, audit, preferences, FR/EN/IT/AR + RTL) completed with zero `securitypolicyviolation`/CSP console messages, enforced by a per-test assertion |
| Evidence | `tmp/l07-ui/journey-4c137052-db84-407d-91c5-0c4f9e5676fe.json` (mode 0600): `dist` sha256 `4b7dac28…` and `documentPolicy` sha256 `aa510c48…` |

Limits: the policy was served by the local test server over plain HTTP, not by nginx,
not over TLS and not through the production profile. The proxy template is still
unparsed and the production launcher remains blocked by ADR-0015.

## Related documents

- [Security threat model](../phase-2/05-SECURITY-THREAT-MODEL.md)
- [ADR-0013 — Production HTTP profile](../../adr/ADR-0013-production-http-profile.md)
- [Current state](../CURRENT-STATE.md)
