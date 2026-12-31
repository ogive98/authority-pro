# ADR-0038 — Control Center runtime bootstrap production operating model

**Decision status:** ACCEPTED AS DESIGN BASELINE 2026-12-25 — the owner
instruction "termine tt ca" closes the residual design list of the L17 client
lot; this record selects the operating model only and authorizes no wiring,
activation, gate, configuration setting, schema change or production action.  
**Capability status:** IMPLEMENTED IN PART — the operating model stays
design-only (library of
[ADR-0036](ADR-0036-control-center-runtime-bootstrap-client.md)), and bounded
wiring slices were delivered on 2026-12-29 and 2026-12-30: W1 implements
fail-closed `BootstrapSettings`, the `InstallationKeyProvider` abstraction with
a development-only PKCS#12 provider and a conditional `RuntimeBootstrapClient`
bean disabled by default; W2 adds explicit `ACTIVE`/`RETIRED` trust-anchor
enforcement for key history, pure refresh/backoff rules, a non-secret
observability adapter (logs, bounded metrics, in-process alerts) and an inert
single-flight `BootstrapRefreshScheduler` bean that is never started and has no
caller; W3 adds the inert delivered-command verification/execution library,
atomic idempotency ledger, closed telemetry snapshot/send and signed POST; W4
wires `RuntimeCommandProcessor` as a conditional inert bean and adds an inert
never-started `RuntimeCommandScheduler`; W5 adds non-secret observability for
those inert command and telemetry streams (sanitized structured logs,
bounded-label counters, last-success gauges and local alerts) without activation;
W6 adds nine Prometheus alert rules for those W2/W5 bootstrap metrics, a
loopback alerting/routing template and a rule-to-metric contract check, still
without activation or deployed monitoring; W7 qualifies those artefacts offline
with ephemeral, checksum-verified real `promtool` 3.17.0 and `amtool` 0.35.1
binaries and adds a committed `promtool test rules` fixture, remotely qualified
in Foundation run `52919350403` at `6ebdc35`, without starting a server or
changing CI; no OS keystore/TPM, enrollment, key
rotation, audit writer, domain/TLS/clock operations or ADR-0032 gate mapping is
implemented, and production acceptance is NOT MET. See §15, §16, §17, §18, §19,
§20 and §21.

**Proposal date:** 2026-12-25.  
**Proposal owner:** Architecture governance maintainers.  
**Decision authority:** Project owner (N1 architecture; design instruction of
2026-12-25).  
**Governance level:** N1.  
**Source principles:** [Platform Constitution](../00-GOVERNANCE/PLATFORM-CONSTITUTION.md);
[ADR-0032](ADR-0032-entitlement-license-flag-permission.md) (four independent
gates, permission always decisive, no gate code authorized);
[ADR-0036](ADR-0036-control-center-runtime-bootstrap-client.md) (inert
protocol library).  
**Related decisions:** [ADR-0005](ADR-0005-sessions.md),
[ADR-0013](ADR-0013-production-http-profile.md) (fail-closed production HTTP),
[ADR-0028](ADR-0028-backup-passphrase-escrow.md) (offline passphrase vault),
[ADR-0016](ADR-0016-backup-recovery-targets.md) (recovery targets);
Control Center CC-ADR-026 and CC-ADR-027 (external repository, runtime
bootstrap protocol L17).  
**Dependencies:** Control Center L17 signed bootstrap contract, key history,
installation enrollment and key rotation endpoints; production hosting,
domain, TLS, clock service, OS keystore and observability stack decisions
outside this repository.

## 1. Context and problem

The L17 protocol library in `com.authoritypro.controlcenter` verifies signed
bootstrap responses, fetches key history, signs installation requests,
maintains an atomic cache and evaluates offline licence/entitlement facts.
It is deliberately inert. Before any later wiring or activation, seven
operating questions had to be designed: private-key custody, installation
enrollment, key rotation and backup, refresh scheduling, historical key-status
policy, logging/metrics/audit, and domain/TLS/clock operations. Production
acceptance must also be made an explicit gate rather than inferred from
library tests or CI.

## 2. Scope, non-scope and ownership

In scope: the operating model, invariants, failure modes and acceptance
criteria for those seven subjects.

Out of scope and not authorized by this record: Spring beans, environment or
system-property settings, startup or scheduled refresh, API endpoints, schema
or migration changes, private-key storage implementation, enrollment UI,
feature flags, mapping evaluated states into ADR-0032 gates, licence or
entitlement enforcement, release, deployment or production activation. The
five closed platform roots, single approved edge, manifest `0.1.0` and
ADR-0032 gates remain unchanged and the gates remain NOT IMPLEMENTED.

Owners: Control Center owns signing keys, installation records, enrollment
tokens, rotation audit and revocation responses. Authority Pro runtime owns
local key custody, scheduling and local audit once separately authorized.
Access remains the sole permission authority; the bootstrap model grants
nothing. Operations owns OS platform, keystore, domain, TLS, NTP/clock,
outbound network, monitoring and backups.

## 3. Decision summary

| Subject | Accepted operating decision | State |
|---|---|---|
| Private-key storage | Generate the installation Ed25519 key locally in an OS-protected keystore (CNG/DPAPI or PKCS#11/TPM when available); never in repository, environment variables, database, cache, logs or plain files | DESIGN ONLY |
| Enrollment | Operator issues a one-time expiring `CCENR-` token for an instance; local client generates its key and posts the public key, token, machine fingerprint, version, platform and hostname; local state stores only installation id and expected binding | DESIGN ONLY |
| Rotation and backup | Installation key rotation is operator-initiated with a client-generated new key staged locally; old key is rejected immediately after registration; cache is disposable; private-key backup is optional offline owner custody or absent for hardware-bound keys | DESIGN ONLY |
| Refresh scheduling | Refresh at startup before first use, then at `refreshAfter` with jitter, bounded backoff, single-flight execution and fail-closed offline evaluation up to `offlineCacheUntil` | DESIGN ONLY |
| Historical key status | `ACTIVE` and `RETIRED` keys remain trust anchors for verification; unknown, missing or revoked-like statuses fail closed once enforced; key history is transported over authenticated TLS | DESIGN ONLY |
| Logging, metrics, audit | Structured non-secret logs, bounded-label metrics, alerts on refresh/key-history/purge/clock failures, and local audit events for enrollment, rotation, manual refresh and revocation purge | DESIGN ONLY |
| Domain, TLS, clock | Separate HTTPS Control Center base URL with system trust, TLS 1.2+ preferred 1.3, hostname verification, no redirects or user info, outbound allowlist, UTC/NTP discipline and a 5-minute server skew window | DESIGN ONLY |
| Production acceptance | Explicit Go/No-Go gate with staging evidence, drills and owner sign-off; currently NOT MET and no production test is authorized | NOT MET |

## 4. Private-key storage (OS, TPM, keystore)

Option A is selected: the installation private key is generated locally and
held by an OS-protected keystore, non-exportable where hardware supports it.

- Preferred backend per deployment OS: Windows CNG/DPAPI-backed key store or
  PKCS#11 provider backed by TPM/HSM; on Linux an OS key store or PKCS#11/TPM
  provider. A plain PKCS#12 file with a local passphrase is a fallback only
  for development or a named, owner-approved deployment constraint.
- The key never enters the repository, environment variables, database,
  configuration files, JSON cache, logs, metrics, audit payloads or support
  bundles. The cache already stores public keys and accepted responses only.
- Signing is performed through a key handle; the key material is not read
  into application fields or serialized. Startup fails closed if the selected
  provider, key or required hardware protection is unavailable.
- Development and tests keep using caller-supplied ephemeral JDK keys. No
  production key is created by this design.
- Implementation requires a provider abstraction, a CI-safe fake provider and
  a platform qualification on the chosen hosting OS; none is created here.

## 5. Enrollment and installation identity

The Control Center flow remains the source of record:

1. An operator creates or selects an instance and issues a single-use,
   expiring `CCENR-` enrollment token (session, CSRF, step-up, reason).
2. The local administrator starts an explicit enrollment command; the client
   generates the installation key pair in the selected keystore.
3. The client posts `token`, `machineFingerprint`, SPKI `publicKey`,
   `appVersion`, `platform` and optional `hostname` to
   `POST /control/v1/installations/enroll`. The request is unsigned because
   the installation identity does not exist yet; possession of the one-time
   token is the enrollment credential.
4. The Control Center consumes the token, creates the installation, activates
   a pending instance and returns `installationId`, `instanceId`, customer,
   edition and environment. These values form the local `ExpectedBinding`
   used on every refresh.
5. Local state persists only the public binding, installation id, key handle
   reference and non-secret metadata. The token is never logged, cached or
   stored after enrollment; the private key never leaves the keystore.

Re-enrollment requires a new operator-issued token and, when applicable,
revocation of the old installation. Enrollment is never automatic on startup
and never uses a shared default token. A failed enrollment leaves no
installation id and no trusted cache. Machine fingerprint is an operational
correlation value, not a secret or a cryptographic identity.

## 6. Rotation, backup and recovery

Two different key classes are kept separate:

- **Control Center signing keys.** The Control Center rotates its own signing
  key server-side. `/control/v1/keys/history` keeps both the `ACTIVE` key and
  `RETIRED` keys needed to verify previously issued bundles and documents.
  The client refreshes history before accepting a bundle and never accepts a
  bundle whose signing key is absent from the history.
- **Installation request keys.** To rotate an installation key, the client
  first generates a new Ed25519 pair in the keystore and stages it locally as
  pending while retrying its existing key. The operator registers the new
  public key through
  `POST /control/v1/operator/installations/{id}/rotate-key` with operator
  session, CSRF, step-up, idempotency key, reason and a different public key
  (Control Center records `INSTALLATION_KEY_ROTATED`). The old key is refused
  immediately with `403 CC.SIGNATURE_INVALID`; the client switches atomically
  to the staged key, refreshes once to prove the binding, and only then
  destroys the old key. If rotation is interrupted, the client retries with
  the staged key and never reverts to the old key after operator confirmation.
  Operators must approve the staged public key after verifying its
  fingerprint out of band; the client prints or displays only the public
  key fingerprint.

Backup and recovery decisions:

- The local cache is disposable state and is never backed up as a trust
  anchor; a restore rebuilds it by a fresh signed refresh.
- The expected binding and installation id are non-secret metadata and are
  included in normal operational backup.
- Private-key backup is optional and owner-controlled. If the platform
  cannot export the key, the recovery path is operator revocation and a new
  enrollment (new installation id). If export is allowed, backup must stay
  encrypted under offline owner custody in the style of
  [ADR-0028](ADR-0028-backup-passphrase-escrow.md); no passphrase or key is
  stored in this repository or in Control Center.
- Restoring a key backup without a valid installation record fails at the
  first signed request and is handled as an enrollment incident. No recovery
  path bypasses signature or binding verification.

## 7. Refresh scheduling and cache lifecycle

A future scheduler observes these rules:

- Refresh once on startup before licence or entitlement facts are consulted
  by any consumer, then schedule the next attempt at `refreshAfter` from the
  last accepted bundle, with 0–60 s positive jitter and a floor of 60 s to
  avoid tight loops on clock anomalies.
- Retry a failed refresh with bounded backoff (1 min, 5 min, 15 min, then
  60 min), capped before `offlineCacheUntil`. Backoff is not a new licence
  grant: offline evaluation remains fail-closed at `offlineCacheUntil`.
- Only one refresh runs at a time. Concurrent triggers coalesce into one
  in-flight refresh; shutdown interrupts pending waits without deleting the
  cache.
- `NETWORK_ERROR`, `HTTP_<status>`, `KEY_HISTORY_UNAVAILABLE` and verifier
  rejections retain the previous valid cache and evaluate offline. Purge
  codes `CC.INSTALLATION_REVOKED`, `CC.INSTALLATION_UNKNOWN`,
  `CC.INSTANCE_INACTIVE` and `CC.CUSTOMER_INACTIVE` purge the cache
  best-effort, stop automatic refresh and surface a local alert until an
  operator re-enrolls or reactivates the installation.
- `403 CC.SIGNATURE_TIMESTAMP_SKEW` is a clock incident, not a revocation;
  it does not purge the cache, stops retries until time synchronization is
  confirmed, and then resumes normal refresh.
- A successful refresh replaces the cache atomically only after full bundle,
  key-history, binding, document, freshness and anti-replay verification.
  The client does not refresh more often than once per minute and never
  evaluates an expired offline window as usable.

## 8. Historical signing-key status policy

Control Center exposes signing keys with status `ACTIVE` (current signing
key) and `RETIRED` (historical key kept for verifying earlier documents).
The future enforcing layer applies:

- Both `ACTIVE` and `RETIRED` keys may verify bundles and licence/entitlement
  documents; a retired key never triggers issuance or grants a fresh trust
  extension beyond the bundle timestamps.
- Any entry with a missing, non-textual or unrecognized status, or an
  explicitly revoked/disabled status if one is introduced later, is not a
  trust anchor and causes a fail-closed key-history or signature rejection
  once the policy is wired. The inert library currently stores status without
  enforcing it; this gap is named and must close before enforcement use.
- Absence of a signing key from fetched history is a rejection, not a reason
  to fall back to a previously cached key during an online refresh. Offline
  verification uses the trusted key list stored with the accepted cache and
  remains bounded by `offlineCacheUntil`.
- Key history is fetched unsigned over the validated HTTPS base URL; trust in
  history derives from TLS server authentication and the configured base URL.
  Certificate or SPKI pinning is not selected here and requires a separate
  owner decision if the threat model demands it.

## 9. Logging, metrics and audit

No logging, metric or audit event is emitted by the inert library. A future
wired adapter must follow these boundaries:

- Structured logs contain timestamp, outcome (`ok`/`failure`), reason code,
  HTTP status, `installationId`, `keyId`, `issuedAt`, `refreshAfter` and
  `offlineCacheUntil` when present. They never contain enrollment tokens,
  private keys, signatures, full response payloads, licence or entitlement
  documents, customer personal data or cache file contents.
- Metrics use bounded labels only (`result`, `reason`, HTTP class); they never
  use installation, customer, tenant or key identifiers as labels. Proposed
  families: refresh attempts and failures by reason, cache age and remaining
  offline seconds, last successful refresh timestamp, key-history result, and
  purge count by code. Alert on repeated refresh failures, key-history
  unavailability, any revocation purge, remaining offline window below 2 h,
  and clock-skew refusals.
- Local audit events, owned by the platform Audit boundary once wiring is
  authorized, cover enrollment completed/failed, key rotation staged/confirmed,
  manual refresh triggered, cache purge on revocation and recovery restore.
  Events record outcome, reason code, installation id, key fingerprint (never
  key material) and actor; no payload or secret. Control Center already
  audits `INSTALLATION_ENROLLED`, `INSTALLATION_KEY_ROTATED` and
  `RUNTIME_BOOTSTRAP_PULLED`; local events complement rather than replace them.

## 10. Domain, TLS and clock operations

- The Control Center base URL is an HTTPS origin selected per deployment; no
  value is committed in this repository or accepted from unscoped
  environment settings. Loopback HTTP remains local-development-only and is
  refused outside it once configuration is wired.
- TLS requires a valid certificate chain under the OS trust store, hostname
  verification, TLS 1.2 minimum with TLS 1.3 preferred, no redirect following
  (already enforced by the library transport), no user info, query or
  fragment, and outbound 443 allowlisting to the Control Center host or an
  explicitly approved proxy using the same trust rules. Custom trust managers
  and hostname verifiers are forbidden.
- Hosts run UTC with a managed NTP/time service. The Control Center rejects
  signed requests outside a ±5 minute window (`CC.SIGNATURE_TIMESTAMP_SKEW`).
  Alerts fire when observed server time differs from local time by more than
  60 s or when skew refusals occur. The client never steps the system clock
  from a network response; operators correct time synchronization.
- Clock rollback does not erase the cache or lower `lastIssuedAt`; offline
  eligibility is still bounded by the stored timestamps. A machine whose
  clock is unreliable is treated as an availability incident until fixed.

## 11. Production acceptance

Production acceptance is NOT MET. No production deployment, host, database,
secret or test exists in this lot, and inspecting local files or green CI is
not production evidence. The later Go/No-Go gate requires, at minimum:

1. Accepted implementation lot wiring the selected OS keystore provider,
   enrollment, scheduler, key-status policy, observability and tests into the
   approved composition root without changing the five closed roots or the
   single-edge manifest unless separately approved.
2. A non-production staging Control Center over the approved domain and TLS
   topology, with a signed bundle, key rotation, revocation purge and offline
   window exercised end to end.
3. Drills proving: enrollment success and token refusal/reuse refusal; key
   rotation with staged key and old-key refusal; revocation purge stopping
   refresh; offline expiry fail-closed; clock-skew refusal and recovery;
   key-history failure; backup/restore or re-enrollment recovery.
4. Evidence that logs and metrics contain no secrets or payloads, alerts
   route to an owner, TLS/hostname/redirect checks pass in staging, NTP
   discipline is monitored and local audit records are emitted.
5. Explicit owner approval of the production target, credentials/key custody,
   domain/TLS/clock operations, monitoring ownership, gate mapping if any,
   and a separate production go. Tests and installs are never run on a
   production workstation or production database as acceptance evidence.

Until all items are evidenced, the capability remains IMPLEMENTED IN PART for
the inert library and the W1/W2/W3/W4/W5 slices only; requests for activation,
feature flags, licence or entitlement enforcement and ADR-0032 gate mapping
stay refused.

## 12. Tests, acceptance and evidence

This is a documentation-only design record. No source, test, configuration,
schema, migration, manifest, dependency, container or workflow changes; the
backend count remains 483 unit/architecture/contract tests and 8 packaged
integration tests, with the earlier L17 remote evidence unchanged. No new
test is claimed. Documentation validation is recorded in
[current state](../15-FOUNDATION-9.5/CURRENT-STATE.md) and the
[evidence matrix](../15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md).

## 13. Migration, rollout and reversal

No migration, rollout or activation. The design can be amended or removed
with no runtime effect. ADR-0032 gates remain NOT IMPLEMENTED and main database
stays at V1.

## 14. Decision and approval record

- **Decision date:** 2026-12-25.
- **Approver:** Project owner (instruction "termine tt ca" completing the
  residual design list reported after the L17 client lot).
- **Scope approved:** this operating-model baseline only — private-key
  storage, enrollment, rotation/backup, refresh scheduling, historical key
  status policy, observability/audit, domain/TLS/clock and the production
  acceptance gate.
- **Residual owner inputs before implementation:** hosting OS and keystore
  backend (TPM/CNG/PKCS#11), deployment domain/TLS/proxy topology,
  private-key backup or non-exportable policy, observability stack and alert
  routing, whether licence/entitlement facts ever feed ADR-0032 gates, and a
  separate implementation/wiring authorization.
- **Not authorized by this record:** code or configuration changes, Spring
  wiring, environment settings, activation, gates, schema or migration,
  deployment, production testing or acceptance.

## 15. W1 wiring increment — 2026-12-29

Separately authorized under the owner instruction "go perimetre w1", this
first bounded slice implements only the composition-root wiring of the
ADR-0036 client:

- `BootstrapSettings` fail-closed all-or-none configuration over twelve
  allowlisted `AUTHORITY_PRO_BOOTSTRAP_*` environment keys mapped by the
  application entrypoint (base URL HTTPS except loopback, installation id,
  expected instance/customer/edition/environment binding, absolute cache path,
  key provider selector, keystore path and password, optional alias and
  bounded timeout); any partial or invalid configuration refuses with
  `BOOTSTRAP_CONFIGURATION_INVALID` and the password is never echoed or
  rendered.
- `InstallationKeyProvider` abstraction (provider id, public key, opaque
  in-process signing key, SPKI base64 and fingerprint; no key serialization)
  with the owner-approved development-only `pkcs12-dev` implementation
  storing raw PKCS#8 and SPKI as two PKCS#12 secret entries and validating
  the pair at load time; missing or corrupt material refuses with
  `BOOTSTRAP_KEY_UNAVAILABLE`. OS-protected keystore/TPM custody remains
  unimplemented.
- `RuntimeBootstrapConfiguration`, conditional on the runtime `DataSource`
  like the OIDC configuration, exposes `BootstrapSettings` and, only when at
  least one bootstrap key is configured, the `InstallationKeyProvider` and
  `RuntimeBootstrapClient` beans. The client uses a bounded clock and the
  default transport; nothing invokes it yet, there is no startup or
  scheduled refresh, and licence/entitlement facts remain informational with
  no audit writer, metric, log or ADR-0032 gate mapping.

Named limits: `pkcs12-dev` is for development and tests only and is never a
production keystore; enrollment, key rotation, scheduling, key-status policy,
observability/audit, TLS/clock operations and gate mapping remain
design-only; production acceptance stays NOT MET; ADR-0032 gates remain NOT
IMPLEMENTED; main database stays at V1; no schema, migration, manifest,
dependency, container or deployment change. Tests: 23 new backend tests
(`BootstrapSettingsTest` 9, `Pkcs12DevInstallationKeyProviderTest` 8,
`RuntimeBootstrapConfigurationTest` 5, one `SkeletonSettingsTest` allowlist
case) for 580 unit/architecture/contract tests and 8 packaged integration
tests in local clean verify on 2026-12-29, Spotless clean (395 Java files) and
JaCoCo met (71.11% line / 67.57% branch). Remote verification: commit
`b38c396` pushed to `origin main` on 2026-12-29 and Foundation run
`52531523668` at `b38c396` passed all five jobs on 2026-12-29 (confirmed with
`gh run watch --exit-status`; remote backend log reports 580
unit/architecture/contract tests and 8 packaged integration tests).

## 16. W2 refresh, key-status and observability slice — 2026-12-29

Separately authorized under the owner instruction "go pour tt ces etapes", this
second bounded slice implements the ADR-0038 §7 refresh scheduling, §8 key
status policy and §9 observability rules without activation, feature flag,
licence/entitlement enforcement or ADR-0032 gate mapping:

- Key-status policy (§8): `ControlCenterProtocol.TRUST_ANCHOR_STATUSES`
  accepts only explicit `ACTIVE` and `RETIRED` signing keys;
  `TrustedKey.trustAnchor()` exposes the rule; `BootstrapVerifier` ignores
  null, missing, unknown or invalid-status keys as anchors; and
  `RuntimeBootstrapClient.refresh()` refuses a key history containing any
  null or non-trust-anchor key with `KEY_HISTORY_INVALID` (key id as detail),
  keeps the existing cache and changes no local permission.
- Refresh policy (§7): the pure `BootstrapRefreshPolicy` class classifies
  outcomes into schedule, stop on the four revocation purge codes and pause on
  `CC.SIGNATURE_TIMESTAMP_SKEW`; a successful refresh schedules the next
  attempt at `refreshAfter` with a 60-second floor and 0–60-second jitter; a
  failed refresh uses bounded backoff 1, 5, 15 then 60 minutes, capped to the
  remaining open `offlineCacheUntil` window when one exists.
- Observability (§9): `BootstrapRefreshObservability` emits one allowlisted
  SLF4J structured line on logger
  `com.authoritypro.platform.runtime.bootstrap` from a sanitized event
  (outcome, normalized reason, HTTP class, identifiers and ISO timestamps
  only — no token, key material, signature, payload or cache content),
  bounded-label Micrometer counters (`authority.bootstrap.refresh.attempts`
  with result/reason/http_class, `refresh.failures`, `key.history`,
  `purges`), in-memory gauges (`cache.age.seconds`,
  `offline.remaining.seconds`, `last.success.epoch.seconds`) and local alerts
  (`REVOCATION_PURGE`, `CLOCK_SKEW`, `KEY_HISTORY_UNAVAILABLE`,
  `REPEATED_REFRESH_FAILURES` at three consecutive failures,
  `OFFLINE_WINDOW_BELOW_2H` below 7 200 seconds). No audit writer or audit
  root edge is added (ADR-0026 writer inventory unchanged); alerts stay
  in-process with a pluggable sink.
- Scheduler (§7): `BootstrapRefreshScheduler` performs one immediate attempt
  at startup, schedules the next attempt from the policy, coalesces
  concurrent triggers into one in-flight refresh, stops scheduling and raises
  a local alert on revocation purge codes, pauses until an explicit
  `confirmTimeSynchronized()` call on clock skew, and on `stop()` interrupts
  a pending wait without deleting the cache. `RuntimeBootstrapConfiguration`
  exposes it as a conditional bean only when bootstrap is configured, but
  the bean is inert: nothing calls `start()` or `requestRefresh()`, no
  thread exists before `start()`, and no gate, permission or activation
  depends on it.

Named limits: no OS keystore/TPM custody, one-time token enrollment, key
rotation/backup, audit writer, domain/TLS/NTP operations, production launcher
or ADR-0032 gate mapping; the scheduler has no caller and is never started by
Spring; `pkcs12-dev` remains development/test only; licence and entitlement
facts stay informational; production acceptance stays NOT MET; ADR-0032 gates
remain NOT IMPLEMENTED; main database stays at V1; no schema, migration,
manifest, dependency, container or deployment change. Tests: 21 new backend
tests (`BootstrapRefreshPolicyTest` 5, `BootstrapRefreshObservabilityTest` 5,
`BootstrapRefreshSchedulerTest` 9, `RuntimeBootstrapClientTest` extended to
39 with two key-status cases) plus extended
`RuntimeBootstrapConfigurationTest` cases, for 601
unit/architecture/contract tests and 8 packaged integration tests in local
clean verify on 2026-12-29, Spotless clean (401 Java files) and JaCoCo met
(71.95% line / 68.21% branch). Remote verification: commit `c7f94d8` was pushed to `origin main` on 2026-12-29 and Foundation run `52545604860` at `c7f94d8` passed all five jobs on 2026-12-29 (confirmed with `gh run watch --exit-status`; remote backend log reports 601 unit/architecture/contract tests and 8 packaged integration tests).

## 17. W3 command and telemetry library slice — 2026-12-30

Continuation of the L28 CC-ADR-038 contract on the authority-pro side without
activation, Spring bean, scheduler, caller, feature flag, licence enforcement
or ADR-0032 gate mapping:

- Signed installation requests: `RuntimeBootstrapClient.signedPost(path, rawBody)`
  reuses the L17/L28 request signature (`METHOD\npath\ntimestampMs\nsha256Hex(rawBody)`,
  Ed25519 base64) and sends `Content-Type: application/json`; GET keeps its
  existing signature path.
- Command verification (`RuntimeCommandProcessor.verifyDeliveredCommand`):
  envelope format (`COMMAND_FORMAT_INVALID`), `ACTIVE`/`RETIRED` trust anchor
  (`COMMAND_KEY_UNKNOWN`), Ed25519 canonical payload
  (`COMMAND_SIGNATURE_INVALID`), binding to the delivered command id, agent
  id, target instance id, command type, schema version, non-blank idempotency
  key and optional object parameters (`COMMAND_BINDING_MISMATCH`), allowlist
  `HEALTH_CHECK`/`SYNC_NOW`/`COLLECT_TELEMETRY` (`COMMAND_UNKNOWN_TYPE`) and
  expiry (`COMMAND_EXPIRED`; invalid date `COMMAND_FORMAT_INVALID`). Rejected
  commands are skipped only — never executed, reported or ledgered.
- Execution: `HEALTH_CHECK` evaluates the local cache and returns
  `cache_present`/`usable`/`rights`/`key_protection`; `SYNC_NOW` validates
  `scope` (`ALL`/`LICENSE`/`ENTITLEMENTS`), runs `refresh()` and reports
  license/entitlement/usable facts; `COLLECT_TELEMETRY` sends the closed
  telemetry snapshot inside the command result.
- Ledger (`CommandLedger`): atomic `commands-ledger.json` v1 keyed by command
  id with `idempotencyKey`, `executedAt`, bounded `result`, `reportedAt` and
  outcome (`PENDING`, `REPORTED`, `REPLAYED`, `CC.COMMAND_EXPIRED`,
  `CC.CONFLICT`, `RESULT_REJECTED`, `RESULT_NOT_REPORTED`); redeliveries are
  skipped with `COMMAND_ALREADY_REPORTED`, idempotency mismatches with
  `COMMAND_IDEMPOTENCY_MISMATCH`, unreported entries re-POST their stored
  result without re-execution, HTTP 409 terminal codes mark the entry reported
  while other failures stay retryable, and 403 purge codes purge the cache.
- Telemetry (`collectTelemetry`, `sendTelemetry`): closed payload limited to
  `appVersion` (64), `health` (`OK`/`DEGRADED`), `collectedAt`, `components`
  (`runtime` `UP`/`DEGRADED`) and metrics `cache_present`/`rights_usable` —
  no installation, instance, customer token, signature or key material; other
  HTTP statuses report `HTTP_<status>` and network failures `NETWORK_ERROR`.

Named limits: inert library only — no Spring bean, scheduler, poller, caller,
activation, OS keystore/TPM, enrollment, key rotation, audit writer or
ADR-0032 gate mapping; licence and entitlement facts remain informational;
production acceptance stays NOT MET; ADR-0032 gates remain NOT IMPLEMENTED;
main database stays at V1; no schema, migration, manifest, dependency,
container or deployment change. Tests: 16 new backend tests
(`RuntimeCommandProcessorTest` 15, `RuntimeBootstrapClientTest` extended to 40
with signed POST), for 628 unit/architecture/contract tests and 8 packaged
integration tests in local clean verify on 2026-12-30, Spotless clean (406
Java files) and JaCoCo met (72.72% line / 69.08% branch). Remote verification: commit `804c6dd` was pushed to `origin main` on 2026-12-30 and Foundation run `52722333337` at `804c6dd` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 628 unit/architecture/contract tests and 8 packaged integration tests).

## 18. W4 command and telemetry wiring slice — 2026-12-30

Continuation of the L28 CC-ADR-038 contract on the authority-pro side without
activation, feature flag, licence/entitlement enforcement or ADR-0032 gate
mapping:

- Conditional wiring (`RuntimeBootstrapConfiguration`): only when bootstrap is
  configured with a runtime `DataSource`, the runtime root exposes a
  `RuntimeCommandProcessor` bean (default app version, configured key-provider
  id, ledger beside the cache path) and a `RuntimeCommandScheduler` bean; both
  are absent when bootstrap is disabled or the datasource is absent.
- Scheduler (`RuntimeCommandScheduler`): inert two-stream orchestrator with
  default command (60 s) and telemetry (5 min) intervals, immediate first tick
  per stream, one in-flight call per stream, rescheduling after completion,
  snapshots of last command/telemetry outcome and next times, `IDLE`/`RUNNING`/
  `STOPPED` modes, unexpected exceptions contained as
  `INTERNAL_ERROR:<exception>` and a clean stop that interrupts the streams
  without touching the cache. It is never started by Spring and has no caller.

Named limits: inert wiring only — no startup or scheduled caller, poller,
activation, OS keystore/TPM, enrollment, key rotation, audit writer or
ADR-0032 gate mapping; `pkcs12-dev` remains development/test only; licence and
entitlement facts remain informational; production acceptance stays NOT MET;
ADR-0032 gates remain NOT IMPLEMENTED; main database stays at V1; no schema,
migration, manifest, dependency, container or deployment change. Tests: 6 new
backend tests (`RuntimeCommandSchedulerTest` 6) plus extended
`RuntimeBootstrapConfigurationTest` cases, for 634 unit/architecture/contract
tests and 8 packaged integration tests in local clean verify on 2026-12-30,
Spotless clean (408 Java files) and JaCoCo met (73.00% line / 69.15% branch). Remote verification: commit `2a9fba1` was pushed to `origin main` on 2026-12-30 and Foundation run `52733153281` at `2a9fba1` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 634 unit, architecture and contract tests and 8 packaged integration tests).

## 19. W5 command and telemetry observability slice — 2026-12-30

Continuation of the L28 CC-ADR-038 contract and ADR-0038 §9 on the
authority-pro side without activation, caller, poller, feature flag,
licence/entitlement enforcement or ADR-0032 gate mapping:

- Adapter (`RuntimeCommandObservability`): sanitized allowlisted structured
  SLF4J events on `com.authoritypro.platform.runtime.bootstrap` (command and
  telemetry outcome, normalized reason, HTTP status, purge flag, counts,
  health), bounded-label Micrometer counters
  (`authority.bootstrap.commands.attempts`, `commands.failures`,
  `commands.pulled`, `commands.reported`, `commands.skipped`,
  `commands.purges`, `authority.bootstrap.telemetry.attempts`,
  `telemetry.failures`, `telemetry.purges`), last-success epoch gauges
  (`authority.bootstrap.commands.last.success.epoch.seconds`,
  `telemetry.last.success.epoch.seconds`) and a local in-process alert sink
  (`REVOCATION_PURGE` on the four purge codes,
  `REPEATED_COMMAND_FAILURES`/`REPEATED_TELEMETRY_FAILURES` at three
  consecutive failures). Reasons are restricted to an allowlist
  (`CC.*`, `INTERNAL_ERROR:*`, uppercase codes) and otherwise normalized to
  `OTHER`; HTTP tags are reduced to status classes; health values are
  allowlisted; negative counters are clamped.
- Scheduler integration (`RuntimeCommandScheduler`): after scheduling the next
  fixed-delay tick, the scheduler reports the bounded command/telemetry event
  and the current consecutive failure count to the adapter; any runtime
  exception from observability is contained so the inert schedule is never
  disturbed. The scheduler remains never started by Spring and has no caller.
- Wiring (`RuntimeBootstrapConfiguration`): the conditional scheduler bean
  receives the observability adapter backed by the optional `MeterRegistry`
  and an in-process alert sink; no secret, command id, payload, signature,
  token, key material or cache content has a channel into the adapter.
- No activation, startup caller, poller, OS keystore/TPM, enrollment, key
  rotation, audit writer (ADR-0026 unchanged), domain/TLS/NTP operations,
  production launcher or ADR-0032 gate mapping is added; `pkcs12-dev` remains
  development/test only; licence and entitlement facts remain informational;
  production acceptance stays NOT MET; ADR-0032 gates remain NOT IMPLEMENTED;
  main database stays at V1; no schema, migration, manifest, dependency,
  container or deployment change.

Tests: 8 new backend tests (6 `RuntimeCommandObservabilityTest` plus 2
`RuntimeCommandSchedulerTest`, scheduler now 8), for 642
unit/architecture/contract tests and 8 packaged integration tests in local clean
verify on 2026-12-30, Spotless clean (410 Java files) and JaCoCo met (73.34%
line / 69.45% branch). Remote verification: commit `b5329e2` was pushed to `origin main` on 2026-12-30 and Foundation run `52739620534` at `b5329e2` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 642 unit/architecture/contract tests and 8 packaged integration tests).

## 20. W6 bootstrap alert rules and local routing templates — 2026-12-30

Continuation of the W2/W5 non-secret observability work without activation,
caller, poller, feature flag, licence/entitlement enforcement or ADR-0032 gate
mapping:

- Alert rules (`deploy/observability/prometheus-rules.yml`): nine rules added
  for job `authority-pro` (twenty-seven total): refresh revocation purge
  (`authority_bootstrap_purges_total`), refresh failures (at least three over
  15 minutes), clock skew (`reason="CC.SIGNATURE_TIMESTAMP_SKEW"`), key-history
  failure (`result="failure"`), offline window below two hours gated on a last
  successful refresh (`last.success >= 0`), command-stream revocation purge,
  command-stream failures (at least three over 15 minutes), telemetry-stream
  revocation purge and telemetry-stream failures (at least three over
  15 minutes). The three revocation purge rules are `critical`; the other six
  are `warning`. Repeated-failure rules approximate the in-process three-
  consecutive-failure alert with a 15-minute increase threshold because the
  exported counters carry no consecutive-failure series.
- Local routing templates: `deploy/observability/prometheus-scrape.example.yml`
  now points its `alerting` section at loopback Alertmanager `127.0.0.1:9093`;
  new `deploy/observability/alertmanager.example.yml` routes `critical` to
  `http://127.0.0.1:9099/authority-pro/alerts/critical` and keeps all other
  severities on the default warning route
  `http://127.0.0.1:9099/authority-pro/alerts/warning`, grouped by `alertname`
  and `severity` with `send_resolved: true`. Nothing is deployed: no
  Prometheus, Alertmanager, webhook listener or delivery channel is running,
  and the template has not been parsed by an Alertmanager binary.
- Consistency checks: `HttpBoundaryTest` keeps requiring every always-on
  rule family in the loopback skeleton scrape and excludes conditional
  `hikaricp_*` and `authority_bootstrap_*` families; new
  `BootstrapAlertRulesMetricsTest` feeds a `PrometheusMeterRegistry` through
  `BootstrapRefreshObservability` and `RuntimeCommandObservability`, scrapes
  it and asserts every bootstrap family referenced by the rules is emitted.
  `tools/observability.test.mjs` checks the twenty-seven-alert set, exact
  bootstrap expressions and severities, scrape alerting target and
  loopback-only Alertmanager routes.
- No activation, startup caller, poller, OS keystore/TPM, enrollment, key
  rotation, audit writer (ADR-0026 unchanged), domain/TLS/NTP operations,
  production launcher or ADR-0032 gate mapping is added; `pkcs12-dev` remains
  development/test only; licence and entitlement facts remain informational;
  production acceptance stays NOT MET; ADR-0032 gates remain NOT IMPLEMENTED;
  main database stays at V1; no schema, migration, manifest, dependency,
  container or deployment change.

Tests: one new backend test (`BootstrapAlertRulesMetricsTest`) and two new
tool tests in `tools/observability.test.mjs` (now eight), for 643
unit/architecture/contract tests and 8 packaged integration tests in local clean
verify on 2026-12-30, Spotless clean (411 Java files) and JaCoCo met (73.34%
line / 69.45% branch); root tool suite 444/444 (2026-12-31); documentation
validation 0 errors (137 documents, 1873 links, 12 diagrams). Remote verification: commit `77e6854` was pushed to `origin main` on 2026-12-31 and
Foundation run `52906268019` at `77e6854` passed all five jobs on 2026-12-31
(confirmed with `gh run watch --exit-status`; remote backend log reports 643
unit/architecture/contract tests and 8 packaged integration tests, remote
frontend reports 174 tests across 23 files, and remote documentation reports
0 errors with 137 documents, 1873 links, 12 diagrams and 444/444 tool tests).

## 21. W7 local alert-chain qualification — 2026-12-31

Continuation of W6 without activation, caller, poller, feature flag,
licence/entitlement enforcement or ADR-0032 gate mapping:

- Offline real-binary qualification (owner instruction "go option B"): the
  official pinned Prometheus v3.17.0 and Alertmanager v0.35.1 Windows archives
  were downloaded into gitignored `tmp/w7-tooling/` only after their SHA-256
  matched the published release `sha256sums.txt`, used offline and deleted
  afterwards; no server, socket, listener, container, manifest or CI job was
  added. `promtool check rules` reported `SUCCESS: 27 rules found`; `promtool
  check config` on `prometheus-scrape.example.yml` reported `SUCCESS: 1 rule
  files found`; `amtool check-config` on `alertmanager.example.yml` reported
  `SUCCESS` with two receivers; `amtool config routes test` assigned
  `severity=critical` to `local-operator-critical` and `severity=warning` and
  an unknown severity to `local-operator-warning`.
- Rule unit fixture (`deploy/observability/prometheus-rules.test.yml`): 17
  `promtool test rules` blocks exercise the nine bootstrap rules positively
  (revocation purges, three failures over 15 minutes, `reason="CC.SIGNATURE_TIMESTAMP_SKEW"`,
  key-history `result="failure"`, offline window below 7200 s after a
  successful refresh) and negatively (flat counters, another failure reason,
  key-history `result="success"`, missing last-success epoch, offline window
  above two hours), and assert the `for: 5m` hold (`> 0` purge rules become
  active at minute 1 and fire at minute 6; `>= 3` failure rules become active
  at minute 3 and fire at minute 8; the offline window rule fires at minute 5).
  `promtool test rules` reported `SUCCESS`. The fixture is an artefact only and
  CI neither downloads nor runs `promtool`.
- Tooling coverage: two new structural tests in `tools/observability.test.mjs`
  (now ten) require a positive and an empty/pending check for every bootstrap
  alert, bootstrap-only series referenced by the rules, and the committed
  runbook; root tool suite 458/458 (2026-12-31). Documentation validation 0
  errors (138 documents, 1958 links, 13 diagrams). Backend files are unchanged:
  the existing local clean verify remains 643 unit/architecture/contract tests
  and 8 packaged integration tests from 2026-12-30. The W7 slice was committed
  locally as `71f92b5` and `6ebdc35` after this verification. Remote
  verification: those commits were pushed to `origin main` on 2026-12-31 and
  Foundation run `52919350403` at `6ebdc35` passed all five jobs on 2026-12-31
  (confirmed with `gh run watch --exit-status`; remote documentation reports 0
  errors with 138 documents, 1958 links, 13 diagrams and 458/458 tooling tests,
  remote backend reports 643 unit/architecture/contract tests and 8 packaged
  integration tests with BUILD SUCCESS, remote frontend reports 174 tests across
  23 files, and remote security and migrations passed); the remote-evidence
  documentation commit `9c2b4bf` was then pushed to `origin main` and Foundation
  run `52922643659` at `9c2b4bf` likewise passed all five jobs on 2026-12-31
  (confirmed with `gh run watch --exit-status`; remote documentation reports 0
  errors with 138 documents, 1958 links, 13 diagrams and 458/458 tooling tests,
  remote backend reports 643 unit/architecture/contract tests and 8 packaged
  integration tests, remote frontend reports 174 tests across 23 files, and
  remote security and migrations passed); these remote runs validate the
  committed W7 snapshot only and neither activate nor deploy anything. Logs are
  kept only in ignored `tmp/w7-evidence/`.
- No activation, startup caller, poller, OS keystore/TPM, enrollment, key
  rotation, audit writer (ADR-0026 unchanged), domain/TLS/NTP operations,
  production launcher or ADR-0032 gate mapping is added; `pkcs12-dev` remains
  development/test only; licence and entitlement facts remain informational;
  production acceptance stays NOT MET; ADR-0032 gates remain NOT IMPLEMENTED;
  main database stays at V1; no schema, migration, manifest, dependency,
  container or deployment change. Named limits kept: offline real-binary checks
  only; no Prometheus or Alertmanager process, scrape over live samples, rule
  evaluation over time, webhook delivery, grouping or `send_resolved`
  notification was observed; repeated-failure rules still approximate the
  in-process three-consecutive-failure alert with a 15-minute increase.
