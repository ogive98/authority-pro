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
