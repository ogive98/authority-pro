# Observability gate — protected metrics and alert rules

**Decision status:** DECIDED by the owner on 2026-12-01 (tranche T2 of the adapted
plan): metrics are exposed on the application port as a Prometheus scrape target,
readable only by a direct loopback GET. No new decision is taken here.
**Delivery status:** IMPLEMENTED and TESTED locally (2026-12-01; extended 2026-12-24 by P2 runtime metrics and ten runtime alert rules, then by P3 workflow failure/resume counters and two more runtime alert rules). No monitoring stack,
scrape target or alert delivery channel is deployed or configured.
**Document validation status:** DRAFT.

## 1. Purpose

The H2 spike (`tmp/h2-observability/H2-OBSERVABILITY.md`, ignored local evidence)
already ships correlation identifiers, structured access logs and the bounded
`authority.http.requests` counter, and deliberately defers metric exposure as a
"separate decision". This gate takes that decision and adds the alert side.

## 2. Exposure model

- The `prometheus` Actuator endpoint is exposed read-only
  (`management.endpoint.prometheus.access=read-only`); the default access stays
  `none`, endpoint discovery stays disabled and the health endpoint remains the only
  other readable endpoint.
- The closed security chain keeps `anyRequest().denyAll()`. Only exact
  `GET /actuator/prometheus` requests whose peer is a loopback address **and** that
  carry no `X-Forwarded-For`, `X-Real-IP` or `Forwarded` header are permitted.
  Everything else — other peers, other methods, other endpoints — stays a 403
  problem detail. `/actuator/metrics` and `/actuator/health` themselves are refused.
- The nginx template proxies only `/api/`; `/actuator/prometheus` is not reachable
  through it. Under the production profile Tomcat rewrites the peer from the
  allow-listed proxy, so a proxied scrape is refused twice.
- Requests to the scrape target skip the access log but still increment
  `authority.http.requests` with the bounded `method`/`status` labels.

## 3. Metric families relied upon

| Family | Source | Present when |
|---|---|---|
| `authority_http_requests_total` | `RequestCorrelationFilter` counter | always |
| `http_server_requests_seconds_*` | Spring MVC observation, histogram enabled | always |
| `jvm_memory_used_bytes`, `jvm_memory_max_bytes` | JVM metrics | always |
| `jvm_gc_overhead` | JVM GC metrics | always |
| `process_cpu_usage` | processor metrics | always |
| `hikaricp_connections{state="pending"}` | Hikari instrumentation | only when a datasource exists |
| `authority_runtime_*` | `RuntimeMetrics` counters and gauges (bounded `consumer`/`contract` labels, no tenant label) | always (sentinels registered eagerly) |

No tenant, user, session, path or payload label is added; label cardinality stays
bounded by construction.

## 4. Alert rules

[`deploy/observability/prometheus-rules.yml`](../../../deploy/observability/prometheus-rules.yml)
declares eighteen alerts for job `authority-pro` (six original infrastructure rules plus twelve runtime outbox, inbox, idempotency, scheduler and workflow rules):

| Alert | Condition | Severity |
|---|---|---|
| `AuthorityProInstanceDown` | `up == 0` for 2 min | critical |
| `AuthorityProServerErrorRate` | more than 5 % of requests 5xx for 10 min | warning |
| `AuthorityProLatencyP95High` | p95 above 1 s for 10 min (provisional) | warning |
| `AuthorityProHeapSaturated` | heap above 90 % of max for 10 min | warning |
| `AuthorityProGcOverhead` | more than half the JVM time in GC for 10 min | warning |
| `AuthorityProPoolPending` | a connection waits for the pool for 5 min | warning |
| `AuthorityProRuntimePendingAgeHigh` | oldest pending delivery age above 5 min for 10 min | warning |
| `AuthorityProRuntimeConsumerLagHigh` | consumer lag above 5 min for 10 min | warning |
| `AuthorityProRuntimeParkedDeliveries` | any parked delivery for 5 min | warning |
| `AuthorityProRuntimeBlockedStreams` | any blocked aggregate stream for 10 min | warning |
| `AuthorityProRuntimeLeaseReclaims` | lease reclaims increase over 5 min | warning |
| `AuthorityProRuntimeStaleCompletions` | stale completion rejections increase over 5 min | warning |
| `AuthorityProRuntimeInboxDuplicates` | more than 20 inbox duplicate hits over 15 min | warning |
| `AuthorityProRuntimeIdempotencyConflicts` | idempotency conflicts increase over 5 min | warning |
| `AuthorityProRuntimeSchedulerMisfires` | scheduler misfires increase over 10 min | warning |
| `AuthorityProRuntimeDispatcherSaturation` | dispatcher saturation increases over 5 min | warning |
| `AuthorityProRuntimeWorkflowFailures` | workflow failures increase over 5 min | warning |
| `AuthorityProRuntimeWorkflowResumes` | more than 20 workflow resumes over 15 min | warning |

[`deploy/observability/prometheus-scrape.example.yml`](../../../deploy/observability/prometheus-scrape.example.yml)
is the matching scrape template: same host, `127.0.0.1:8080`,
`/actuator/prometheus`, every 30 s, loading the rules file.

## 5. Response steps

1. Confirm the target: `curl -s http://127.0.0.1:8080/actuator/prometheus | head`
   from the host itself; a 403 from any other host is the expected closure.
2. Instance down: check the launcher state and `/actuator/health/liveness`; a
   readiness 503 with a live liveness points at the datasource, not the process.
3. Error rate: read the JSON access log (`com.authoritypro.platform.runtime.http.access`)
   filtered by `http.status` and `correlationId`; correlate with the RFC 9457
   `traceId` shown to the user.
4. Latency: compare against the Phase 10 baseline once it exists; until then the
   threshold is provisional.
5. Memory and GC: compare `jvm_memory_max_bytes` and `jvm_gc_overhead` with the
   launcher JVM options before changing any bound.
6. Pool pending: check the datasource settings and the database availability; a
   locked main database refuses by design (`MAIN_DATABASE_NOT_QUALIFIED`).

## 6. Verification evidence

- `HttpBoundaryTest` (2026-12-01): the scrape answers 200 for a loopback peer with a
  `text/plain` body containing the families above, HEAD/POST stay 403, remote peers
  and forwarded requests never reach the handler, no cookie is issued, and the
  alert rules reference only families the scrape actually emits.
- `tools/observability.test.mjs`: the alert set, required fields, bounded family
  prefixes, scrape template and runbook link are checked on every `npm test`.
- `RuntimeMetricsTest` (3 tests) and `HttpBoundaryTest` (52 tests, 2026-12-24): the
  runtime families (9 counters, 5 gauges, including the workflow failure and resume
  counters) are eagerly registered without tenant labels, bounded labels fall back
  to `none`, tenant snapshots aggregate without tenant tags, and every family
  referenced by the eighteen alert rules is present in the loopback scrape.

## 7. Limits

- Any process on the host can scrape; the loopback peer is the trust boundary, not
  an authentication factor. Moving the scrape behind a dedicated token is a
  separate decision if the host becomes shared.
- No Prometheus server, Alertmanager, retention or delivery channel is deployed;
  the rules and template are artefacts, not running configuration.
- `hikaricp_connections` exists only with a datasource; the skeleton integration
  test cannot observe it, so the pool rule is verified structurally only.
- Embedded Tomcat emits session metrics only (no worker-thread gauges) in this
  stack, so thread saturation is not alerted; the GC and heap rules cover
  starvation instead.
- Latency thresholds are provisional; the Phase 10 baseline (T3) replaces them.
- No tracing, no metric-based audit-failure counter yet; audit suppression remains
  probe-based (`FailedAttemptLimiter.suppressionCounters`).
