# Performance baseline — skeleton scope

**Decision status:** MEASURED, not decided: no SLO or production threshold is set
here (tranche T3 of the adapted plan, owner-directed 2026-12-01).
**Delivery status:** IMPLEMENTED and MEASURED locally (2026-12-01) on the packaged
artifact without a database. Authenticated and database-backed journeys are NOT
MEASURED.
**Document validation status:** DRAFT.

## 1. Purpose

The Phase 10 gate asks for a workload model, p50/p95/p99, memory and soak before
any performance claim. Only the first three can be produced without an authorized
disposable database, so this page records exactly that slice and nothing more.
No SLO, capacity promise or production threshold may cite it.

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

## 5. Not measured — explicitly out of scope

- Any database-backed or authenticated journey: needs an authorized disposable
  database and seeded tenant data; the main database stays refused under
  [ADR-0015](../../adr/ADR-0015-main-database-level.md).
- Query-count and N+1 assertions per endpoint (plan addition A5): no database
  route is executable today; the assertion arrives with the first authorized
  database slice.
- Soak, concurrency beyond one client, memory ceilings, GC pressure under load and
  multi-instance behaviour.
- SLOs: no target may be set before a representative workload exists.
