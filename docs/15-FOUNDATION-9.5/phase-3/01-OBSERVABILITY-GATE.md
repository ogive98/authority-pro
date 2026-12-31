# Observability gate — protected metrics and alert rules

**Decision status:** DECIDED by the owner on 2026-12-01 (tranche T2 of the adapted
plan): metrics are exposed on the application port as a Prometheus scrape target,
readable only by a direct loopback GET. No new decision is taken here.
**Delivery status:** IMPLEMENTED and TESTED locally (2026-12-01; extended 2026-12-24 by P2 runtime metrics and ten runtime alert rules, then by P3 workflow failure/resume counters and two more runtime alert rules, then on 2026-12-30 by the inert W6 bootstrap observer rules and local Alertmanager routing template for the W2/W5 metrics, then on 2026-12-31 by the bounded W7 offline qualification of those artefacts with ephemeral real `promtool` 3.17.0 and `amtool` 0.35.1 binaries and a committed `promtool test rules` fixture; no server, socket or listener was started). No monitoring stack,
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
| `authority_bootstrap_refresh_*`, `authority_bootstrap_purges_total`, `authority_bootstrap_key_history_total`, `authority_bootstrap_cache_age_seconds`, `authority_bootstrap_offline_remaining_seconds`, `authority_bootstrap_last_success_epoch_seconds` | `BootstrapRefreshObservability` counters and gauges (W2, bounded `result`/`reason`/`http_class`/`code` labels) | only when bootstrap is configured with a runtime datasource and the refresh observer is constructed |
| `authority_bootstrap_commands_*`, `authority_bootstrap_telemetry_*`, `authority_bootstrap_commands_last_success_epoch_seconds`, `authority_bootstrap_telemetry_last_success_epoch_seconds` | `RuntimeCommandObservability` counters and gauges (W5, bounded `result`/`reason`/`http_class`/`code`/`health` labels) | only when bootstrap is configured with a runtime datasource and the inert scheduler observer is constructed |

No tenant, user, session, path, payload, command id or secret label is added; label
cardinality stays bounded by construction. Bootstrap rules therefore evaluate only
when the conditional bootstrap beans exist; while bootstrap stays disabled the
families are absent and no bootstrap alert fires.

## 4. Alert rules

[`deploy/observability/prometheus-rules.yml`](../../../deploy/observability/prometheus-rules.yml)
declares twenty-seven alerts for job `authority-pro` (six original infrastructure rules, twelve runtime outbox, inbox, idempotency, scheduler and workflow rules, and nine W6 bootstrap rules for the inert W2/W5 observability metrics):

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
| `AuthorityProBootstrapRefreshRevocationPurge` | any refresh revocation purge increase over 15 min, held 5 min | critical |
| `AuthorityProBootstrapRefreshFailures` | at least 3 refresh failures over 15 min, held 5 min | warning |
| `AuthorityProBootstrapClockSkew` | any refresh failure with reason `CC.SIGNATURE_TIMESTAMP_SKEW` over 15 min, held 5 min | warning |
| `AuthorityProBootstrapKeyHistoryUnavailable` | any key-history failure over 15 min, held 5 min | warning |
| `AuthorityProBootstrapOfflineWindowLow` | offline remaining below 7200 s after a last successful refresh (`last.success >= 0`), held 5 min | warning |
| `AuthorityProBootstrapCommandRevocationPurge` | any command-stream revocation purge increase over 15 min, held 5 min | critical |
| `AuthorityProBootstrapCommandFailures` | at least 3 command-stream failures over 15 min, held 5 min | warning |
| `AuthorityProBootstrapTelemetryRevocationPurge` | any telemetry-stream revocation purge increase over 15 min, held 5 min | critical |
| `AuthorityProBootstrapTelemetryFailures` | at least 3 telemetry-stream failures over 15 min, held 5 min | warning |

[`deploy/observability/prometheus-scrape.example.yml`](../../../deploy/observability/prometheus-scrape.example.yml)
is the matching scrape template: same host, `127.0.0.1:8080`,
`/actuator/prometheus`, every 30 s, loading the rules file and pointing its
`alerting` section at a loopback Alertmanager `127.0.0.1:9093`.

[`deploy/observability/alertmanager.example.yml`](../../../deploy/observability/alertmanager.example.yml)
is the matching local routing template: critical alerts go to a dedicated
`local-operator-critical` loopback webhook (`http://127.0.0.1:9099/authority-pro/alerts/critical`),
all other severities stay on the default `local-operator-warning` loopback
webhook (`http://127.0.0.1:9099/authority-pro/alerts/warning`), grouped by
`alertname` and `severity` with `send_resolved: true`. It is a template only:
no Alertmanager process, webhook listener or delivery channel is running. It
was parsed offline by `amtool` 0.35.1 (`check-config` and `config routes test`)
on 2026-12-31, and no live Alertmanager evaluation, grouping or webhook
delivery was observed.

[`deploy/observability/prometheus-rules.test.yml`](../../../deploy/observability/prometheus-rules.test.yml)
is the committed `promtool test rules` fixture for the nine bootstrap rules:
synthetic counter and gauge series emulate revocation purges, failure counts,
the signature clock-skew reason, key-history failure and the offline-window
gauges with positive, pending, below-threshold and no-success cases. It is an
artefact only: CI does not download or run `promtool`; the fixture is executed
locally with the real binary and its coverage, bounded series and runbook
contract are asserted structurally by `tools/observability.test.mjs`.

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
7. Bootstrap rules: first confirm that bootstrap is configured and the
   conditional beans exist; while bootstrap is disabled these families are
   absent and no bootstrap alert fires. Read the sanitized structured logs on
   `com.authoritypro.platform.runtime.bootstrap` (`outcome`, normalized
   `reason`, HTTP status, purge flag, bounded counters/health; no secret,
   command id, payload, signature or key material). A revocation purge means
   cached local state was removed and the affected stream stopped until an
   authorized re-enrollment or refresh; clock skew pauses refresh until time is
   synchronized; key-history failure keeps the previous cache; offline window
   below two hours after a successful refresh requires checking
   `refreshAfter`/`offlineCacheUntil`. These Prometheus rules approximate the
   in-process repeated-failure alert (three consecutive failures) as an
   increase of at least three failures over 15 minutes, because the exported
   counters do not carry a consecutive-failure series.

## 6. Verification evidence

- `HttpBoundaryTest` (2026-12-01; extended 2026-12-30 for W6): the scrape answers
  200 for a loopback peer with a `text/plain` body containing the families above,
  HEAD/POST stay 403, remote peers and forwarded requests never reach the handler,
  no cookie is issued, and every always-on family referenced by the alert rules
  is present in the loopback scrape. Conditional `hikaricp_*` and
  `authority_bootstrap_*` families are excluded from the skeleton scrape assertion
  because the skeleton has no datasource or bootstrap configuration.
- `BootstrapAlertRulesMetricsTest` (2026-12-30, one test): feeds a
  `PrometheusMeterRegistry` through `BootstrapRefreshObservability` and
  `RuntimeCommandObservability`, scrapes the registry, reads the committed rules
  file, and verifies that every `authority_bootstrap_*` family referenced by the
  nine bootstrap rules is actually emitted by the observability adapters.
- `tools/observability.test.mjs` (2026-12-30, eight tests; extended 2026-12-31
  to ten tests for W7): the full alert set (twenty-seven alerts), required
  fields, bounded family prefixes and keyword allowlist, exact bootstrap
  expressions and severities, scrape template (`rule_files`, loopback
  Alertmanager target), loopback-only Alertmanager routing with
  critical/warning receivers, and runbook link are checked on every `npm test`;
  the two W7 tests require the `promtool` fixture to carry a positive and an
  empty/pending check for each of the nine bootstrap alerts and to use only
  bootstrap families referenced by the rules plus the committed runbook.
- `promtool` 3.17.0 and `amtool` 0.35.1 offline qualification (2026-12-31, W7):
  official release archives pinned by version were downloaded into gitignored
  `tmp/w7-tooling/` only after their SHA-256 matched the published
  `sha256sums.txt`, used offline and deleted afterwards; no server, socket,
  listener or container was started. `promtool check rules` reported
  `SUCCESS: 27 rules found`; `promtool check config` on the scrape template
  reported `SUCCESS: 1 rule files found` and a valid Prometheus config;
  `promtool test rules deploy/observability/prometheus-rules.test.yml` reported
  `SUCCESS` across 17 test blocks (11 positive alert expectations, 16
  empty/pending/below-threshold expectations; the `>= 3` failure rules become
  active at minute 3 and fire after the 5-minute hold at minute 8, the `> 0`
  purge rules become active at minute 1 and fire at minute 6, and the offline
  window rule fires at minute 5 after a successful refresh). `amtool
  check-config` reported `SUCCESS` with two receivers; `amtool config routes
  test` assigned `severity=critical` to `local-operator-critical` and both
  `severity=warning` and an unknown severity to `local-operator-warning`. Logs
  are kept only in ignored `tmp/w7-evidence/`.
- `RuntimeMetricsTest` (3 tests) and `HttpBoundaryTest` (52 tests, 2026-12-24): the
  runtime families (9 counters, 5 gauges, including the workflow failure and resume
  counters) are eagerly registered without tenant labels, bounded labels fall back
  to `none`, tenant snapshots aggregate without tenant tags, and the runtime
  families referenced by the eighteen alert rules at that checkpoint were present
  in the loopback scrape.

## 7. Limits

- Any process on the host can scrape; the loopback peer is the trust boundary, not
  an authentication factor. Moving the scrape behind a dedicated token is a
  separate decision if the host becomes shared.
- No Prometheus server, Alertmanager, retention or delivery channel is deployed;
  the rules, scrape template and Alertmanager routing template are artefacts, not
  running configuration. They were validated offline on 2026-12-31 with real
  `promtool` 3.17.0 (`check rules`, `check config`, `test rules`) and `amtool`
  0.35.1 (`check-config`, `config routes test`), so rule syntax, evaluation on
  synthetic series and static route matching to receiver names were exercised;
  no server was started, no scrape or rule evaluation over live samples ran, and
  no webhook delivery, grouping, `send_resolved` notification or timing was
  observed. The binaries are not committed or downloaded by CI; the fixture is
  checked structurally on every `npm test` and executed with `promtool` only
  locally.
- `hikaricp_connections` exists only with a datasource; the skeleton integration
  test cannot observe it, so the pool rule is verified structurally only.
- Bootstrap families exist only when bootstrap is configured with a runtime
  datasource and the conditional observers are constructed; the skeleton live
  scrape does not contain them, so their rules/scrape consistency is verified
  against an in-memory Prometheus registry fed by both observers
  (`BootstrapAlertRulesMetricsTest`). The Prometheus repeated-failure rules use a
  15-minute failure increase of at least three, not the exact consecutive-failure
  count kept by the in-process alert sink.
- Embedded Tomcat emits session metrics only (no worker-thread gauges) in this
  stack, so thread saturation is not alerted; the GC and heap rules cover
  starvation instead.
- Latency thresholds are provisional; the Phase 10 baseline (T3) replaces them.
- No tracing, no metric-based audit-failure counter yet; audit suppression remains
  probe-based (`FailedAttemptLimiter.suppressionCounters`).
