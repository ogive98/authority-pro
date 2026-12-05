# Performance baseline — skeleton scope

**Decision status:** MEASURED, not decided: no SLO or production threshold is set
here (tranche T3 of the adapted plan, owner-directed 2026-12-01).
**Delivery status:** IMPLEMENTED and MEASURED locally (2026-12-01) on the packaged
artifact without a database. Authenticated and database-backed journeys are NOT
MEASURED.
**Document validation status:** DRAFT.

## 1. Purpose

The Phase 10 gate asks for a workload model, p50/p95/p99, memory and soak before
any performance claim. Sections 2–4 preserve the exact historical no-database
smoke and its bounded heap observation; they do not describe representative load.
Sections 6–8 propose a future isolated authenticated/database protocol, NOT RUN.
No SLO, capacity promise or production threshold may cite the skeleton smoke.

## 2. Workload model (skeleton)

| Scenario | Request | Expected status |
|---|---|---|
| `liveness` | `GET /actuator/health/liveness` | 200, `{"status":"UP"}` |
| `readiness` | `GET /actuator/health/readiness` | 503, `{"status":"OUT_OF_SERVICE"}` |
| `denied` | `GET /` | 403 problem detail |

Method: the packaged JAR is launched with `AUTHORITY_PRO_MODE=skeleton-local` on
loopback port 8080, 20 warm-up requests per scenario, then 200 measured requests
sequentially from a single client. Durations are client-side monotonic times;
percentiles use the nearest-rank method. The Prometheus scrape then cross-checks
that the bounded request counter accounts for every request sent. Evidence is
written to `backend/target/perf-baseline.json` (ignored).

## 3. Local measurement — 2026-12-01

| Scenario | p50 | p95 | p99 | max |
|---|---:|---:|---:|---:|
| liveness | 5.349 ms | 7.195 ms | 8.413 ms | 16.852 ms |
| readiness | 5.389 ms | 6.312 ms | 7.676 ms | 8.353 ms |
| denied | 3.411 ms | 4.616 ms | 5.629 ms | 13.534 ms |

Counter cross-check: 663 requests instrumented for 663 sent; heap in use after the
load: 44,935,448 bytes under `-Xmx256m` on the development host (Windows, single
loopback client). Shared-runner CI values will differ and are not claimed here.

## 4. Ceilings in the smoke test

`PerformanceBaselineIT` fails above 1 000 ms p95 or 2 000 ms p99 for any scenario,
and if the counter accounts for fewer requests than were sent. The ceilings are
deliberately far above the measured values so shared CI runners stay stable; they
catch catastrophic regressions, not percent-level drift.

## 5. Not measured — limits of the historical smoke

- Any database-backed or authenticated workload: L05–L07 routes and isolated
  qualification databases now exist, but their functional tests are **not load
  measurements**. A new load run needs explicit disposable-target/fixture approval;
  the main database stays refused under
  [ADR-0015](../../adr/ADR-0015-main-database-level.md).
- Query-count and N+1 assertions per endpoint (plan addition A5) remain unmeasured;
  the former “no database route is executable” statement described the historical
  skeleton slice, not today's bounded implementation.
- Soak, concurrency beyond one client, memory ceilings, GC pressure under load and
  multi-instance behaviour remain unmeasured. The heap observation above is not a
  memory budget or steady-state/leak qualification.
- SLOs and production capacity: no target or user-capacity claim follows from probe
  latency, a local functional browser pass or a documentation proposal.

## 6. Proposed isolated authenticated/database measurement protocol

**PROPOSED / NOT APPROVED / NOT RUN.** This protocol addresses mission §8 and
complements the [L08 proposal](../../11-QUALITY-AND-TESTING/TEST-STRATEGY.md#l08-integrated-qualification-proposal).
It authorizes no database/container action, deployment, CI edit or load on real
infrastructure. Use the existing packaged backend and frontend, not a new benchmark
application. Confirm [current remediation](../FOUNDATION-9.5-ADAPTED-PLAN.md#9-prioritized-remediation-and-qualification),
especially all-route session expiry, before treating successful requests as
correctly authenticated. A throughput number cannot waive a security failure.

### Environment and hard bounds before activation

- Obtain approval for a named **disposable fixture environment**, exact source
  revision/local delta and artifact hashes. Use real PostgreSQL at the pinned
  supported version with restricted runtime roles, actual migrations, RLS and
  JDBC sessions. Refuse main `authority_pro`, retained qualification databases
  and all preexisting/unrelated targets; no reuse of real identities or data.
- Record actual hardware/OS: CPU model and allocated cores, host/runner RAM and
  available headroom, JVM heap/GC, database memory/connection limits, disk type and
  free space, network path and client placement. Declare bounded CPU/RAM/disk,
  request/connection/queue and total-duration budgets for **application, database
  and load client combined** before running. Missing approved limits block the
  run; this document neither invents hardware nor allocates resources on this host.
- Keep client and server telemetry separable; record client saturation and
  background activity. Pin application/frontend/browser/JDK/Node/PostgreSQL versions,
  schema and migration hashes, fixtures, connection pool sizes and timeouts.
  A mocked datasource or superuser connection is not qualifying evidence.
- Seed two synthetic tenants with at least two companies per tenant, permitted and
  denied roles, single/multiple memberships and an operator with no tenant grant.
  Use fixed small/medium inert audit/descriptor fixture sizes and paging limits
  recorded in the run specification; no stock or other business data. Each virtual
  user has its own synthetic identity/cookie jar so shared sessions and the
  three-session cap do not accidentally define the load result.
- Candidate concurrency staircase: **1 → 2 → 4 → 8 authenticated clients**, only
  within the approved resource ceiling, with no automatic expansion beyond 8.
  These are proposed test inputs, not supported-user counts. Approve any larger
  experiment separately. Record arrival rate/think time, maximum in-flight work,
  mix and per-tenant allocation; bounded queues and no hidden request retries.

### Workloads and correctness assertions

| Workload | Positive measured path | Negative/control path and interpretation |
|---|---|---|
| Authenticated session/context reads | Log in before the steady-state window; read own profile/session directory and select an authorized company through the real APIs | Exercise stale/revoked/idle/absolute-expired sessions on each protected route separately, without first calling `/auth/me`; unexpected success is an isolation/security failure, not useful throughput |
| Protected technical inventory | Authorized read of actual compiled descriptors at declared scopes/roles | Denied role, foreign scope, absent permission and unsupported mutation must not expose or alter inventory; no dynamic lifecycle or commercial inventory workload is claimed |
| Audit reads and bounded pagination | Permissioned tenant audit queries at declared fixture sizes/page sizes; count statements per successful logical operation | Foreign-tenant/company IDs, invalid scope and operator-without-grant must leak no rows, counts or sensitive errors; large/invalid page requests obey bounds |
| Mixed authenticated navigation | Fixed reviewed mix of context, inventory, audit and session API requests, with preferences exercised through the existing UI and a low-rate real-browser canary through the selected profile | Tenant-switch late responses, denied/empty/unavailable states, logout/revocation and CSRF/filter failures remain safe; browser rendering measurements are reported separately from HTTP service timings |
| Tenant fairness and isolation under load | Equal-budget tenant A/B traffic, then one bounded noisy tenant while the other keeps its fixed offered rate | Compare per-tenant throughput, tails, pool wait and denial/error rate; alternate scopes on reused connections and run cross-tenant probes during load. No foreign data or starvation may be hidden by aggregate averages |
| Login throttle/security control (separate trial) | Limited valid logins with isolated synthetic sources; retain the approved V6 durable/shared thresholds | Invalid credentials, threshold exhaustion, store outage and, if separately approved, two-instance sharing are security experiments. Expected 401/429 and source throttling are **not authenticated-user throughput**, and the throttle is not disabled or loosened to improve a load chart |

Inventory is read-only. Any fault-injected protected write/audit or session-mutation
workload requires the approved inert L08 fixture/transaction scope; no generic
write loop, new engine or mutation of preexisting data is implied. List each
request's expected status/body and count correctness assertions as well as timings.
Expected negative responses are reported separately from unexpected failures.

### Timing, overload and recovery

For each approved workload/concurrency trial, use a **proposed** bounded sequence:
60 seconds warm-up, 180 seconds steady-state measurement, up to 10 minutes soak
at the selected bounded level, and at least 60 seconds cooldown/verification,
with a 20-minute hard trial ceiling including startup and cleanup reserve. The
approved run sheet must also cap the number of trials and whole-run duration;
there is no automatic repeat-until-green. These durations are a proposed small
baseline, not adequate evidence for arbitrary long-lived production workloads.

Exclude warm-up from reported steady-state percentiles but retain its observations;
record offered/completed request counts and the sampling interval. Stop the ramp
on resource-budget breach, unbounded pool/queue growth, unexpected error surge,
loss of readiness or any security/data-integrity failure. Stopping is a recorded
limit or failure, not a passing skipped stage.

Only after separate fault-scope approval, apply a **time- and request-bounded**
overload within the same fixture resource ceiling (for example demand exceeding
the declared connection-pool budget, not exhausting the real host). Observe
backpressure, explicit overload/timeouts and bounded retries, then remove the
load, drain and measure time to recovered readiness, pool availability and normal
latency. Verify tenant isolation, sessions, audit/state consistency and no residual
queues/leaks after cooldown. If recovery exceeds its predeclared observation
window, record it as unrecovered; do not silently extend the test or restart away
the evidence. Cleanup affects only run-owned fixtures/resources, including failure
and cancellation paths, and preserves every preexisting database.

### Mandatory measurements

| Dimension | Required record |
|---|---|
| Request distribution | Client end-to-end and server request p50/p95/p99, max, sample count and per-route/tenant/workload status; retain histogram/raw sanitized timings and percentile method rather than averaging percentiles |
| Throughput and errors | Offered/completed requests per second, concurrent authenticated clients, successful logical operations, expected denials/throttles separately, unexpected errors/timeouts/cancellations, client scheduling delay; record a closed-loop client's under-reported stall risk |
| CPU and RAM | Application, PostgreSQL and load-client CPU; RSS/heap/non-heap, allocation/GC count and pause/time distribution, memory trend throughout soak and cooldown, disk/network constraints |
| PostgreSQL/pool | Pool active/idle/pending/wait/timeout values, total database connections, query latency distribution and query counts per endpoint/logical operation at each fixture size; sanitized query identities, locks/waits and slow queries without parameters/secrets |
| Fairness/isolation | Per-tenant throughput/tails/errors under equal and noisy-neighbour demand; negative-probe outcomes during pool reuse, scope switching and overload; any leakage is a blocking failure |
| Recovery | Saturation onset, overload response, drain/recovery elapsed time, readiness, post-cooldown resources and integrity checks; explicit observations for unfinished work and cleanup failures |

A query-count budget or N+1 ratchet must be derived from observed endpoint behavior
and reviewed before becoming a threshold. The historical smoke ceilings in §4
remain unchanged; they are not authenticated/database latency targets.

## 7. Production-readiness prerequisite to any capacity claim

The implemented production HTTP profile and proxy template are not a qualified
production deployment. Before extrapolating an isolated measurement to any
production profile, separately approve and qualify **application + actual TLS +
reverse proxy + real browser** in an isolated fixture environment. No real
infrastructure or deployment is authorized here.

Required evidence includes:

- Production profile startup/refusal, HTTPS origin and trusted-proxy/forwarded-header
  handling; spoofed/untrusted forwarding, plaintext and wrong-origin paths deny.
- TLS and certificate trust, HSTS only on the intended HTTPS path, per-build CSP
  hashes and browser violations, security headers and static/frontend/API routing.
- Secure/HttpOnly/SameSite/`__Host-` session-cookie behavior as applicable, CSRF
  across login/logout/mutations, CORS/same-origin denial and actual authenticated
  permissions/expiry. Unit header assertions do not replace browser evidence.
- Safe secret injection, no repository/log/artifact credentials, redacted errors
  and protected metrics/health endpoints; bounded rate limiting and safe store
  outages without bypassing auth/audit controls.
- Total PostgreSQL pool budget, bounded queues/connections, connect/query/request/
  proxy timeouts, bounded retry policy and overload responses; graceful drain and
  shutdown with in-flight transaction/session/audit correctness and measured recovery.

Application-only numbers may be labelled isolated non-production measurements
with these limitations, never production capacity. A profile/TLS/browser or
isolation failure blocks a readiness claim even when latency is low.

## 8. Evidence and acceptance boundary

For a future authorized run, preserve the exact revision plus local-delta identity,
JAR/bundle/fixture/configuration and migration hashes, hardware/resource limits,
commands/tool versions, test names, expected/observed outcomes and timestamps.
Record every trial, fault window and stopped/skipped stage, sanitized artifact
hashes, retention/access limits and cleanup/preservation results. Attach logs and
metrics without secrets, SQL parameters, tokens or real tenant data; keep failed
results, not only the fastest run. Compare like-for-like repeated authorized
trials before proposing regression budgets.

Acceptance of this protocol's execution means a reproducible bounded baseline and
explicit limits, not a user-capacity or SLO promise. Derive any later SLO from
representative measured workloads and owner review; never translate one virtual
client, one session or probe throughput into fictional thousands of users. Main
migration, deployment, off-host recovery, multi-instance scaling and G0/programme
closure remain separate gates. **No performance, browser, database or other test
was run for this documentation update; no new measurement is reported.**
