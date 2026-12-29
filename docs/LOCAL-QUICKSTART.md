# Local quick start

**Status:** Delivered tooling, local development only. No deployment, production
topology or business feature is implied.

## Prerequisites (once)

Windows 10/11, Node.js 24, Docker Desktop with the **local** daemon running, and the
pinned PostgreSQL image present locally. Do not point `DOCKER_HOST` at a remote daemon
or reuse another project's database.

## First installation

Run from the repository root:

```powershell
npm ci --ignore-scripts
npm --prefix frontend ci --ignore-scripts
npm run jdk:ensure
npm run environment:prepare
npm run check:backend
```

`jdk:ensure` reuses the approved Temurin 21.0.13+9 JDK when present, otherwise installs
it under `tmp/l02/tooling/` from the pinned Adoptium archive and verifies its SHA-256.
`environment:prepare` creates or re-verifies the dedicated PostgreSQL environment and
stores credentials only in the Windows DPAPI file; it never prints them.
`check:backend` produces the verified JAR that `dev:up` runs.

## Daily start

```powershell
npm run dev:up
```

The command first refuses if the JDK, environment, ports `8080`/`4200` or required
files are wrong; it never adopts another process or database. It then starts the
dedicated PostgreSQL container if needed, verifies it, launches the backend in
`skeleton-local` and the Angular development server, and waits for both to answer.

| Service | Address |
|---|---|
| Frontend | http://127.0.0.1:4200 |
| Backend health | http://127.0.0.1:8080/actuator/health/liveness |
| Dedicated PostgreSQL | 127.0.0.1:5434 (tooling only; `skeleton-local` uses no datasource) |

## Optional Control Center OIDC federation

Federation is **disabled by default**: `dev:up` runs `skeleton-local`, which has no
runtime datasource and does not expose the OIDC routes. To try federated sign-in
locally, run the packaged backend in `data-local` against the disposable
`authority_pro_l07_ui_test` database (never the main `authority_pro` database) and
set the seven allowlisted variables before starting it:

| Variable | Required | Notes |
|---|---|---|
| `AUTHORITY_PRO_OIDC_ISSUER` | yes | Control Center issuer URL; endpoint discovery uses `{issuer}/control/v1/oidc/.well-known/openid-configuration` |
| `AUTHORITY_PRO_OIDC_CLIENT_ID` | yes | Registered confidential client identifier |
| `AUTHORITY_PRO_OIDC_CLIENT_SECRET` | yes | Supply from your secret store; never commit or paste it into shared logs |
| `AUTHORITY_PRO_OIDC_REDIRECT_URI` | yes | Must match the client registration, for example `http://127.0.0.1:8080/api/v1/auth/oidc/callback` |
| `AUTHORITY_PRO_OIDC_WEB_ORIGIN` | yes | Frontend origin only, for example `http://127.0.0.1:4200` |
| `AUTHORITY_PRO_OIDC_EDITION` | no | Defaults to `pro` and must match the token `authority_edition` |
| `AUTHORITY_PRO_OIDC_AUDIENCE` | no | Defaults to `authority-control-center` |

All five required keys are all-or-none: setting none keeps federation disabled, while a
partial or invalid set refuses startup with `OIDC_CONFIGURATION_INVALID`. HTTPS is
required except loopback HTTP. The login page shows the Control Center button only when
`GET /api/v1/auth/oidc/availability` returns `{"enabled":true}`; without configuration
it returns `{"enabled":false}` and `GET /api/v1/auth/oidc/start` returns 503
`OIDC_UNAVAILABLE`. The federated user must already exist as an active local Authority
Pro account; OIDC never auto-provisions accounts. See
[ADR-0037](adr/ADR-0037-identity-oidc-federation.md) and the
[identity contract](04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md#1017-oidc-federation-evidence--2026-12-25).

## Stop

Press `Ctrl+C` once. `dev:up` sends each child a termination request, waits up to
eight seconds, and only then force-terminates a tree that refuses to close; it stops
only the backend and frontend it started. If a tree still survives, the tool prints
`CHILD_STOP_INCOMPLETE`. The dedicated PostgreSQL container is left running so
`environment:verify` remains cheap; stop it yourself only when you intend to.

## Troubleshooting

| Symptom | Command |
|---|---|
| `JDK_MISSING` | `npm run jdk:ensure` |
| `ENVIRONMENT_NOT_PREPARED` | `npm run environment:prepare` |
| `ENVIRONMENT_NOT_VERIFIED` | `npm run environment:verify` |
| `BACKEND_JAR_MISSING` | `npm run check:backend` once |
| `FRONTEND_DEPS_MISSING` | `npm --prefix frontend ci --ignore-scripts` |
| `*_PORT_BUSY` | stop the process you own on that port; nothing is killed automatically |

After backend source changes, re-run `npm run check:backend` before the next
`dev:up`; the daily command intentionally runs the last verified JAR. Frontend
changes are served live by the Angular development server.

There is no "trust local" switch: every critical environment check runs at each
start.
