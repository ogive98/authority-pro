# ADR-0036 — Control Center runtime bootstrap client library (unwired)

**Decision status:** ACCEPTED 2026-12-25 — the owner instruction "termine tt ca"
records acceptance of the inert protocol-library decision under the earlier
instruction "suite logique puis on implement le necessaire dans legacy et pro";
acceptance covers this library only and authorizes no wiring, gate,
entitlement, licence, feature flag, Spring bean, environment variable or
production activation.  
**Capability status:** IMPLEMENTED IN PART — pure Java library
`com.authoritypro.controlcenter` outside the five closed platform roots, with
40 unit tests in `RuntimeBootstrapClientTest` plus 15 command/telemetry tests
in `RuntimeCommandProcessorTest` and 6 W5 command/telemetry observability tests
in `RuntimeCommandObservabilityTest`; the library remains inert and its original
acceptance authorized no Spring bean, environment read, scheduled refresh or
gate. Bounded slices recorded in
[ADR-0038](ADR-0038-control-center-runtime-bootstrap-production-operations.md) §15–§19
add fail-closed `BootstrapSettings`, an `InstallationKeyProvider` abstraction
with a development-only PKCS#12 provider, a conditional `RuntimeBootstrapClient`
bean disabled by default with no caller, explicit `ACTIVE`/`RETIRED` trust-anchor
enforcement for key history, pure refresh policy rules, a non-secret
observability adapter, an inert never-started `BootstrapRefreshScheduler` bean,
the inert L28 signed-POST/command/telemetry library (`RuntimeCommandProcessor`,
`CommandLedger`), in W4 conditional inert `RuntimeCommandProcessor` and
never-started `RuntimeCommandScheduler` beans, in W5 a non-secret
command/telemetry observability adapter for that inert scheduler, and in W6
nine Prometheus alert rules for the W2/W5 bootstrap metrics plus a loopback
Alertmanager routing template and rule-to-metric contract test; no startup or
scheduled caller, activation, enrollment, key rotation, audit writer or
integration into the ADR-0032 gates, which stay NOT IMPLEMENTED.
**Proposal date:** 2026-12-25.  
**Proposal owner:** Architecture governance maintainers.  
**Decision authority:** Project owner (N1 architecture; implementation
instruction of 2026-12-25; ADR acceptance recorded 2026-12-25 under the
instruction "termine tt ca").  
**Governance level:** N1.  
**Source principles:** [Platform Constitution](../00-GOVERNANCE/PLATFORM-CONSTITUTION.md)
(closed roots, fail-closed configuration);
[ADR-0032](ADR-0032-entitlement-license-flag-permission.md) (four independent
gates, no code authorized).  
**Related decisions:** [ADR-0002](ADR-0002-modular-monolith.md) (modular
monolith and closed roots); [ADR-0038](ADR-0038-control-center-runtime-bootstrap-production-operations.md)
(design-only production operating model for the residual L17 subjects);
Control Center CC-ADR-027 (external repository, runtime bootstrap protocol
L17; not linked from this repository).  
**Dependencies:** Control Center L17 signed bootstrap contract: enrollment
binding, Ed25519 bundle envelope v1, key history array, signed installation GET,
offline cache window and purgeable revocation codes.

## 1. Context and problem

Control Center L17 defines a signed runtime bootstrap response that an edition
should verify locally: an Ed25519 envelope over a canonical JSON payload, a
trusted key history, installation/instance/customer/edition/environment binding,
document hashes, issue/refresh/offline timestamps, anti-replay, atomic caching
and fail-closed offline evaluation of licence and entitlement state. A legacy
edition now carries a verified TypeScript client. Authority Pro needs the
Java-side protocol library so a later, separately authorized tranche can wire
it without re-implementing cryptographic and cache rules ad hoc.

Authority Pro has five closed Modulith roots under `com.authoritypro.platform`,
one approved dependency edge, a frozen manifest and no licensing, entitlement
or feature-flag capability: ADR-0032 records those four gates as NOT
IMPLEMENTED and states that no code is authorized. Adding a Spring component,
reading environment variables, scheduling refreshes or consulting the library
from Access or Runtime would silently cross those boundaries.

## 2. Scope, non-scope and ownership

In scope: a dependency-free Java 21 library package, placed outside the five
closed roots following the existing `com.authoritypro.release` precedent, that
verifies the Control Center bootstrap response, fetches key history, signs the
installation GET request, maintains an atomic caller-supplied cache and
evaluates offline licence/entitlement states from that cache.

Out of scope: Spring configuration or beans; HTTP or admin endpoints; startup,
scheduled or background refresh; enrollment UI or automatic enrollment; OS
keystore, TPM or hardware key storage; private-key generation, distribution or
rotation; mapping the evaluated states into ERP permissions, feature flags or
any ADR-0032 gate; database schema or migration; frontend code; dependency,
manifest, container or CI change; activation or deployment.

Owners: Control Center owns key issuance, rotation, signing and the L17
contract semantics. The Authority Pro owner owns the eventual wiring decision
and any change to ADR-0032. Operations owns deployment configuration, domain,
TLS, clock quality and backups. Access remains the sole permission authority;
this library grants nothing.

## 3. Options and trade-offs

### Option A — Inert pure package outside the closed roots (chosen for this lot)

Place `com.authoritypro.controlcenter` beside the platform roots, with no
Spring annotations and no reads of environment, system properties, default
clock, default paths or network without a caller-supplied configuration.

Benefits: zero effect on the running application and on the closed-root and
single-edge architecture tests; the protocol can be unit-tested deterministically
with ephemeral keys, fixed clocks and a fake transport; a later tranche can
decide wiring separately. Costs: no product behavior changes yet; the caller
must supply the base URL, installation identity, private key, cache path,
expected binding, timeout, clock and transport.

### Option B — New Runtime subpackage or Modulith module

Rejected: the five roots are closed and `PlatformArchitectureTest` enforces
them; adding a root or a new edge would require an architecture decision and
owner approval not present in this lot.

### Option C — Wire the library into existing gates immediately

Rejected: ADR-0032 states that no entitlement, licensing, feature-flag or
metering code is authorized, the packaged configuration guard forbids new
`AUTHORITY_PRO_*` environment settings, and no owner decision selects an
edition client, a refresh schedule or a denial mapping. Wiring would also make
a library-only review impossible.

## 4. Decision

Add the inert package `com.authoritypro.controlcenter` with these
responsibilities:

- `ControlCenterCrypto`: JDK-only Ed25519 and SHA-256, canonical JSON (sorted
  keys, UTF-8, compact), SPKI key decoding, fingerprinting and installation
  request signatures (`METHOD\npath\ntimestampMs\nsha256hex(rawBody)`).
- `BootstrapVerifier`: pure verification of bundle envelope v1, issuer,
  signing key agreement, canonical document hashes, licence and entitlement
  states and binding, response consistency, timestamps, freshness and strict
  anti-replay.
- `RuntimeBootstrapClient`: caller-configured refresh (`GET
  /control/v1/installations/current/bootstrap` with `X-Installation-Id`,
  `X-Request-Timestamp` and `X-Request-Signature`), unsigned key-history fetch
  (`GET /control/v1/keys/history`), atomic cache write, offline evaluation and
  cache purge on `403` codes `CC.INSTALLATION_REVOKED`,
  `CC.INSTALLATION_UNKNOWN`, `CC.INSTANCE_INACTIVE` or
  `CC.CUSTOMER_INACTIVE`.
- `CacheStore`: atomic JSON cache of the last verified response and trusted
  key list; it never writes a private key.
- `OfflineEvaluator`: fail-closed evaluation from cache (freshness, signature,
  binding, licence ACTIVE/GRACE/EXPIRED/REVOKED/NONE and entitlement
  ACTIVE/SCHEDULED/EXPIRED/REVOKED/NONE, effective dates, modules and limits).

The library never reads configuration implicitly. Base URLs require HTTPS,
except loopback HTTP for local development; user info, query, fragment,
redirect following and port zero are refused. Callers supply the clock,
timeout, transport and cache path. Errors stay explicit (`BUNDLE_*`,
`LICENSE_*`, `ENTITLEMENT_*`, `NETWORK_ERROR`, `KEY_HISTORY_UNAVAILABLE`,
`CACHE_EXPIRED`, `NO_CACHE`, `HTTP_<status>`, `FORBIDDEN`,
`CACHE_WRITE_FAILED`).

## 5. Interfaces, contracts and data

Public surface: `ControlCenterProtocol`, `TrustedKey`, `ExpectedBinding`,
`ControlCenterCrypto`, `BootstrapVerifier`, `RuntimeBootstrapClient` (with
nested `Config`, `HttpTransport`, `TransportResponse` and `SignedResponse`),
`RefreshResult`, `CacheStore`, `OfflineEvaluation` and `OfflineEvaluator`.
`RuntimeBootstrapClient.Config.of(...)` supplies the minimal inputs; the full
constructor accepts timeout, clock supplier and transport for tests or explicit
composition. No API contract operation, manifest capability, permission,
schema table or migration changes; cache format is version 1 local JSON owned
by the caller-supplied path.

## 6. Security, privacy and trust boundaries

The verifier checks the Ed25519 signature over canonical JSON and refuses
unknown keys, signing-key disagreement, altered payloads or documents, binding
mismatches, stale timestamps and non-increasing `issuedAt` replays. Offline
evaluation re-verifies the cached envelope and documents before returning
licence or entitlement facts and denies everything once the offline window is
past. The cache stores public data and trusted public keys only.

Named limits: key history is fetched unsigned over the validated base URL and
relies on transport authentication; trusted key `status` is stored but no
separate revocation or pinning policy is enforced; the library does not manage
private-key storage, OS keystore/TPM, enrollment, key rotation or backup; local
clock integrity is assumed; offline results are facts only and grant no
permission; no audit event, metric, log or alert is emitted; no refresh runs
unless a caller invokes `refresh()`.

## 7. Failure, recovery and operations

Network, interrupted, non-200, key-history and cache-write failures return a
structured failure without replacing the previous cache. A valid response is
written through a temporary sibling file and atomic move (falling back to a
replace move when the filesystem refuses atomic moves). Revocation purge
codes delete the cache best-effort and report `purged`. Corrupt or incompatible
cache files read as absent, and offline evaluation then denies with `NO_CACHE`.
Because the package is unreferenced by `AuthorityProApplication`, none of these
paths execute in the running service.

## 8. Observability

None wired: the library emits no logs, metrics or audit events, and no runtime
configuration exposes it. Any future wiring must decide logging of non-secret
refresh outcomes, alerting on key-history failures and audit of revocation
purges in a separate approved change.

## 9. Tests, acceptance and evidence

37 new JUnit 5 tests in `RuntimeBootstrapClientTest` cover canonical JSON and
hash vectors, key loading and fingerprints, request signature verification,
verifier acceptance and every rejection family, all offline licence and
entitlement states, cache atomic round-trip and tamper rejection, signed
refresh against a fake transport, key-history failures, all four purge codes,
non-purge statuses, network and interruption failures, cache-write failure and
base-URL validation. Local full backend verification reports 483
unit, architecture and contract tests plus 8 packaged integration tests, with
Spotless and JaCoCo thresholds passing. Remote Foundation CI run `51770587616` at
`2ed8762` passed all five jobs on 2026-12-25 after initial run `51769582712` at
`88af284` failed only the security job on a gitleaks false positive in a
test-only PEM header literal, fixed by splitting that literal; dated evidence is
recorded in the
[evidence matrix](../15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md) and
[current state](../15-FOUNDATION-9.5/CURRENT-STATE.md). This remains
protocol-library qualification only, not production acceptance.

## 10. Migration, rollout and reversal

No migration, rollout or activation: the package is not referenced by the
application, configuration, manifest, database or CI workflow. Removing the
package and this ADR reverses the lot with no operational effect. Wiring,
activation and any gate use remain separate owner decisions.

## 11. Decision and approval record

Proposed on 2026-12-25 by architecture governance maintainers under the owner
instruction to implement what is necessary in Authority Pro after the Control
Center and legacy client tranches. Implementation of the inert library is
recorded. **Accepted on 2026-12-25 by the project owner instruction "termine
tt ca"**, limited to the inert protocol-library decision and its existing
named limits; the residual operating-model subjects are recorded as a
design-only baseline in
[ADR-0038](ADR-0038-control-center-runtime-bootstrap-production-operations.md).
Open items before any production or gate use: OS/keystore private key storage;
enrollment UX and installation identity; refresh scheduling and startup
behavior; a decision on whether and how licence/entitlement facts feed
ADR-0032 gates, or remain informational; key-history authenticity and status
policy; domain, TLS and clock operations; monitoring and alerting; actual
Control Center base URL and credentials outside this repository; production
acceptance. Not authorized by this record: wiring, activation, entitlement or
licence enforcement, feature flags, new environment settings, schema or
migration, release or deployment.

**W1 wiring increment — 2026-12-29.** Under the separate owner instruction
"go perimetre w1", the runtime root now conditionally exposes
`RuntimeBootstrapClient` through the allowlisted `AUTHORITY_PRO_BOOTSTRAP_*`
environment keys and a development-only PKCS#12 key provider, as recorded in
ADR-0038 §15. The bean is disabled by default, nothing invokes it, and the limits above
remain except for the library package being referenced by that wiring.
Commit `b38c396` was pushed to `origin main` on 2026-12-29, and Foundation run
`52531523668` at `b38c396` passed all five jobs on 2026-12-29 (confirmed with
`gh run watch --exit-status`; remote backend log reports 580
unit/architecture/contract tests and 8 packaged integration tests).

**W2 refresh, key-status and observability slice — 2026-12-29.** Under the
owner instruction "go pour tt ces etapes", the library now enforces the
explicit `ACTIVE`/`RETIRED` trust-anchor policy across the verifier and the
refresh key history (`KEY_HISTORY_INVALID`, cache kept), and the runtime root
gains `BootstrapRefreshPolicy`, `BootstrapRefreshObservability` and an inert
`BootstrapRefreshScheduler`, as recorded in ADR-0038 §16. The client bean is
still disabled by default with no caller and no activation; the limits above
remain. Local clean verify on 2026-12-29 reports 601
unit/architecture/contract tests and 8 packaged integration tests; remote
verification: commit `c7f94d8` was pushed to `origin main` on 2026-12-29 and Foundation run `52545604860` at `c7f94d8` passed all five jobs on 2026-12-29 (confirmed with `gh run watch --exit-status`; remote backend log reports 601 unit/architecture/contract tests and 8 packaged integration tests).

**W3 command and telemetry library slice — 2026-12-30.** Continuing the L28
CC-ADR-038 contract, the library adds signed POST
(`RuntimeBootstrapClient.signedPost`), delivered-command verification and
execution (`RuntimeCommandProcessor`), the atomic idempotency ledger
(`CommandLedger`) and the closed telemetry snapshot/send path, as recorded in
ADR-0038 §17. At W3 no Spring bean, scheduler or caller was added; the limits
above remain. Local clean verify on 2026-12-30 reports 628
unit/architecture/contract tests and 8 packaged integration tests; Remote verification: commit `804c6dd` was pushed to `origin main` on 2026-12-30 and Foundation run `52722333337` at `804c6dd` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 628 unit/architecture/contract tests and 8 packaged integration tests).

**W4 command and telemetry wiring slice — 2026-12-30.** Continuing the L28
CC-ADR-038 contract, `RuntimeBootstrapConfiguration` exposes
`RuntimeCommandProcessor` and an inert never-started `RuntimeCommandScheduler`
only when bootstrap is configured with a runtime datasource, as recorded in
ADR-0038 §18. Both beans have no caller; no activation, enrollment, audit
writer or gate mapping is added and the limits above remain. Local clean verify
on 2026-12-30 reports 634 unit, architecture and contract tests and 8 packaged
integration tests. Remote verification: commit `2a9fba1` was pushed to `origin main` on 2026-12-30 and Foundation run `52733153281` at `2a9fba1` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 634 unit, architecture and contract tests and 8 packaged integration tests).

**W5 command and telemetry observability slice — 2026-12-30.** Continuing the
L28 CC-ADR-038 contract, `RuntimeCommandObservability` adds non-secret
observability for the inert command and telemetry streams (ADR-0038 §19):
sanitized allowlisted structured SLF4J events, bounded-label Micrometer
counters, last-success epoch gauges and local alerts (`REVOCATION_PURGE`,
repeated failures at three consecutive failures), with reason allowlist
normalization and HTTP class tags. `RuntimeCommandScheduler` records bounded
events with consecutive failure counts and contains observability exceptions so
rescheduling is never disturbed; command ids, payloads, signatures, tokens, key
material and cache contents never reach logs or tags. The scheduler remains
never started by Spring with no caller; no activation, enrollment, audit writer
or gate mapping is added and the limits above remain. Local clean verify on
2026-12-30 reports 642 unit/architecture/contract tests and 8 packaged
integration tests, Spotless clean (410 Java files) and JaCoCo met (73.34% line /
69.45% branch). Remote verification: commit `b5329e2` was pushed to `origin main` on 2026-12-30 and Foundation run `52739620534` at `b5329e2` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 642 unit/architecture/contract tests and 8 packaged integration tests).


**W6 bootstrap alert rules and local routing slice — 2026-12-30.** Continuing the
W2/W5 observability work, `deploy/observability/prometheus-rules.yml` adds nine
bootstrap alert rules (twenty-seven total), the scrape template targets a
loopback Alertmanager, `deploy/observability/alertmanager.example.yml` routes
`critical` and `warning` alerts only to loopback webhook receivers, and
`BootstrapAlertRulesMetricsTest` verifies every bootstrap family referenced by
the rules against a `PrometheusMeterRegistry` fed by both observability
adapters, as recorded in ADR-0038 §20. Nothing is deployed or activated; no
Prometheus, Alertmanager or webhook listener runs, the schedulers remain never
started with no caller, and the limits above remain. Local clean verify on
2026-12-30 reports 643 unit/architecture/contract tests and 8 packaged
integration tests, Spotless clean (411 Java files), JaCoCo met (73.34% line /
69.45% branch), root tool suite 444/444 (2026-12-31). Remote verification: commit `77e6854` was pushed to `origin main` on 2026-12-31 and Foundation run `52906268019` at `77e6854` passed all five jobs on 2026-12-31 (confirmed with `gh run watch --exit-status`; remote backend log reports 643 unit/architecture/contract tests and 8 packaged integration tests, remote frontend reports 174 tests across 23 files, and remote documentation reports 0 errors with 137 documents, 1873 links, 12 diagrams and 444/444 tool tests).