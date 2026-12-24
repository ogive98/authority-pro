# ADR-0013 — Production HTTP profile

- **Status:** ACCEPTED (owner decision, 2026-11-30).
- **Decision parameters (owner, 2026-11-30):**
  - A reverse proxy serves the built Angular bundle and relays `/api` to the
    application; the deployment stays same-origin.
  - The session cookie becomes `__Host-authority_pro_session`: `Secure`, `HttpOnly`,
    `SameSite=Lax`, `Path=/`, no `Domain`.
  - HSTS is `max-age=15768000` (six months), without `includeSubDomains` or `preload`.
  - The Angular document CSP keeps `script-src 'self'` with deploy-computed hashes for
    the single inline beasties script, and allows `style-src 'self' 'unsafe-inline'`
    because Angular inlines critical styles.
- **Implementation note (2026-11-30):** the application side of the production profile
  is implemented and tested at unit/slice level: startup is refused without an HTTPS
  public URL, a proxy allow-list, a Secure cookie and a `__Host-` session name; HSTS is
  emitted only when an allow-listed proxy declares the request HTTPS; the CSRF cookie is
  Secure. The document CSP is delivered as a deployment asset: `tools/csp-hashes.mjs`
  prints the policy with the build's inline-script hash and
  `deploy/nginx/authority-pro.conf.example` embeds it. The launcher mode, the datasource
  path (X-01, decided on 2026-11-30 as option B by
  [ADR-0015](ADR-0015-main-database-level.md)), a real TLS/proxy rehearsal and a browser
  load under the CSP remain open.
  See [Phase 3 headers gate](../15-FOUNDATION-9.5/phase-3/00-SECURITY-HEADERS-GATE.md).
- **Scope:** HTTP transport, cookie flags, security headers and proxy trust for a
  production deployment. Local development behaviour is unchanged.
- **Risk addressed:** R-007 (cookie not Secure), X-07 (security headers absent).

## Context

The local profile sets `UseSecureCookie=false`, binds same-origin, and emits only
`Cache-Control: no-store` and `X-Content-Type-Options: nosniff`. There is no HSTS,
Content-Security-Policy, frame protection, Referrer-Policy or Permissions-Policy, and
no declared rule for trusting proxy headers. A production deployment behind TLS
termination would otherwise ship a non-Secure session cookie and rely on luck for
response hardening.

## Options considered

1. **Application terminates TLS.** Simplest cookie story, but certificate lifecycle
   and key storage move into the application container; unusual for typical hosting.
2. **TLS terminated at a reverse proxy with a production Spring profile.** The app
   trusts a configured proxy for `Forwarded`/`X-Forwarded-*`, sets Secure cookies,
   and emits its own headers. Recommended.
3. **Headers emitted only by the proxy.** Fewer application changes, but the app can
   be misconfigured behind a proxy that forgets them, and tests cannot assert them
   at the application boundary.
4. **No production profile yet.** Rejected: the gap is already recorded as a risk.

## Decision (accepted 2026-11-30)

Adopt option 2, with the application also emitting the headers (defence in depth).

- The production profile must refuse to start unless an HTTPS public URL is
  configured; there is no silent fallback to an insecure cookie.
- Session and CSRF cookies are `Secure`, `HttpOnly` (session), `SameSite=Lax`, with
  the existing host-only scope.
- Emit `Strict-Transport-Security` with a bounded max-age, `Content-Security-Policy`
  compatible with the built Angular bundle, `X-Frame-Options: DENY` plus
  `frame-ancestors 'none'`, `Referrer-Policy: no-referrer`, and a restrictive
  `Permissions-Policy`.
- Trust forwarding headers only from explicitly configured proxy addresses; reject
  or ignore them otherwise. Never derive the Secure flag or redirect targets from an
  untrusted `X-Forwarded-Proto`.
- Keep same-origin deployment; no credentialed wildcard CORS.
- The local profile keeps its current flags and must be visibly marked as local in
  configuration, so the two profiles cannot be confused.

## Consequences

Production configuration gains mandatory settings and a fail-closed startup check.
CSP must be tuned against the actual bundle: inline styles or scripts introduced later
will break and must be fixed rather than weakening the policy. Header tests belong in
the HTTP slice tests, not only in deployment checks.

## Security considerations

HSTS is only meaningful over HTTPS and must not be sent on plain HTTP. CSP is a
mitigation, not a replacement for output encoding. Proxy trust mistakes are a common
source of auth bypass; the allow-list is mandatory. No header may echo request data.

## Validation and tests

1. Startup fails when the production profile lacks an HTTPS public URL.
2. Cookie flags observed on login/logout/CSRF responses in the production profile.
3. Header presence and values asserted on API and static responses.
4. Forwarded headers from an unlisted source are ignored.
5. Angular application loads and authenticates under the CSP without console errors.
6. Local profile unchanged: existing tests still pass.

## Implementation evidence (2026-11-30)

| Check | Result |
|---|---|
| Startup refusal without HTTPS URL, allow-list, Secure cookie or `__Host-` name | `ProductionHttpProfileTest`, 9 tests |
| HSTS 15768000 behind an allow-listed proxy; absent on plain HTTP; unlisted peer ignored | `ProductionHttpContextTest`, `UntrustedForwardedHeadersTest` |
| `__Host-` Secure session cookie and Secure CSRF cookie flags | `SessionCookieSerializerTest`, `ProductionHttpContextTest` |
| Every boundary classifies the configured session name | `SessionCookieNameTest`, 3 tests |
| Local profile unchanged (HSTS absent, existing flags) | `HttpBoundaryTest`, clean verify 200 tests |
| Packaged integration suite | 7 tests, clean verify 2026-11-30 |
| Document CSP generation | `tools/csp-hashes.mjs`: one inline script, `script-src 'self' 'sha256-…'`, `style-src 'self' 'unsafe-inline'`; `csp-hashes.test.mjs`, 4 tests |

Not proven: items 5 (browser load of the bundle under the CSP), launcher activation, and
any real TLS/proxy deployment rehearsal. The template has not been parsed by nginx.

## Migration implications

Deployment documentation and environment templates must list the new mandatory
settings. No database change. Rollout must be rehearsed on a disposable deployment,
never on the production host.

## P4 preparation note (2026-12-24 - prepared, not deployed)

Under the authorized production-readiness programme (P4, prepare without
deploying), hardened deployment templates were added without installing,
enabling or activating anything: `deploy/nginx/authority-pro.conf.example`
(TLS termination on 443, HTTP to HTTPS 301, security headers, CSP build-hash
placeholder, `/actuator` and private-path denial, `/api/` proxy to loopback),
`deploy/systemd/authority-pro.service.example` and
`authority-pro.env.example` (unprivileged user, `LoadCredential=`, no
`AUTHORITY_PRO_MODE` so startup stays fail-closed), with assertion tests in
`tools/deploy-assets.test.mjs` (9 tests). These templates do not activate the
production profile: ADR-0015 option B stays in force and the launcher still has
no production mode or datasource path. No nginx parsing (`nginx -t`), systemd
verification, TLS certificate, reverse-proxy allow-list or browser rehearsal
was performed, and no deployment exists. See the
[production hardening runbook](../19-LEVEL-D-EXECUTION/03-PRODUCTION-HARDENING-RUNBOOK.md)
and the deployment notes in [deploy/README.md](../../deploy/README.md).

## Related

- [ADR-0005 — Sessions](ADR-0005-sessions.md)
- [ADR-0012 — Atomic session cap](ADR-0012-atomic-session-cap.md)
- [Security threat model](../15-FOUNDATION-9.5/phase-2/05-SECURITY-THREAT-MODEL.md)
