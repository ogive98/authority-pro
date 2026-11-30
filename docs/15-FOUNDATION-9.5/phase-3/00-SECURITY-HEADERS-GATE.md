# Phase 3 — Security headers qualification (increment 1)

**Decision status:** Increment 1 implements previously unspecified hardening; increment 2
implements ADR-0013 (owner-accepted 2026-11-30) at application level.
**Delivery status:** IMPLEMENTED for the local profile and for the production profile at
application level; no deployable production runtime.
**Verification status:** TESTED at unit/slice level on 2026-11-28 and 2026-11-30; no
database used, no packaged integration rerun in increment 2.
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
- A CSP for the Angular document served by the frontend host; the API policy above does not protect it.
- `Secure` session/CSRF cookies in a production profile.
- Runtime scenarios requiring PostgreSQL: distributed throttling. Revocation, nested
  transactions, RLS under pooling and the atomic session cap are proven on a disposable
  database (L05 `checks=47`, `131eb81`).
- Header behavior through the frontend dev proxy or a real reverse proxy.

## 7. Next qualification increments

1. Launcher activation of the production profile and a disposable TLS/proxy rehearsal.
2. Full CSP tuned against the built Angular bundle, verified in a browser.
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
and hashes, and any browser load under the CSP.

## Related documents

- [Security threat model](../phase-2/05-SECURITY-THREAT-MODEL.md)
- [ADR-0013 — Production HTTP profile](../../adr/ADR-0013-production-http-profile.md)
- [Current state](../CURRENT-STATE.md)
