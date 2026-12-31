# Implementation Evidence Matrix

**Decision status:** N/A — read-only audit output.
**Delivery status:** PHASE 0 OUTPUT. Evidence is dated and anchored to the Phase 0
baseline `27e9b14`; each phase increment below cites its own evidence revision. These
revisions are evidence anchors, not the current HEAD: the Phase 3 increments are tied
to `606104f`, the L05 isolation checks to `9e19a2b`, the atomic session cap to
`56e5662`, its lock-timeout and rotation checks to `dfaf1f8`, the parallel RLS
concurrency checks to `9def7f2`, the revocation checks to `55ba979`, the nested
transaction checks to `131eb81`, and the green three-job CI run to `841914b`.
**Document validation status:** DRAFT — awaiting Gate G0 owner approval.

## 1. Evidence hierarchy used by the Foundation 9.5 programme

| Level | Meaning |
|---|---|
| E0 | No evidence / unknown |
| E1 | Documentation claim only |
| E2 | Source inspection |
| E3 | Automated test evidence |
| E4 | Integration / packaged test evidence |
| E5 | Isolated security, failure or performance qualification |
| E6 | Production-like operational drill and owner acceptance |

A capability is never upgraded because a document asserts it. This matrix records
dated evidence through 2026-12-16. The local snapshot/serialization corrections have
unit and simulated-runner evidence only, not PostgreSQL or remote CI qualification.

## 2. Capability matrix

| Capability | Claim | Evidence | Level | Gaps |
|---|---|---|---|---|
| Backend skeleton | Spring Boot application with five closed Modulith roots and the single approved `access -> audit::attempt-admission` edge | `PlatformArchitectureTest`, clean `check:backend` run | E4 | Isolated denial runtime qualification pending |
| Configuration guard | Refuses Java/command-line/security overrides; loopback-only port; fixed properties | `SkeletonSettingsTest`, `PackagedSkeletonIT` | E4 | Production launcher mode absent |
| HTTP probes | Only liveness/readiness exposed, readiness 503 until complete | Packaged integration tests | E4 | None observed |
| API contract | Thirteen committed /api/v1 operations (including the three Authority Control Center OIDC federation routes); a document regenerated from the controllers has the same path/method set | `OpenApiContractDriftTest` (complete identity and inventory composition, refused-connection datasource stub) | E3 local | Status codes, payload schemas and descriptions stay hand-curated and are not compared; runtime authorization remains L05/L06 evidence |
| Database environment | Dedicated PostgreSQL container, distinct roles and DPAPI secret; re-created 2026-12-22 on the pinned `postgres:16.16-alpine` image (16.15 at initial provision 2026-11-18) | `tools/local-environment.mjs`, README evidence sections; same-cluster V1 restore drill passed 2026-11-30; `environment:start`/verify green 2026-12-22 (`tmp/l03/verification.json`, `postgres: 16.16`, five protected containers unchanged, main database still Flyway V1 with empty tables) | E4 local | Off-host recovery and production topology unqualified; local Node 24.24.0 / npm 11.21.3 since 2026-12-22, `engines` `>=24.24.0 <25` satisfied |
| Data model | V1–V13 migrations, RLS FORCE, tenant context checks; V1–V10 apply and validate on disposable pinned databases, V11 adds the owner-owned `runtime` schema, V12 adds `runtime.command_idempotency` and V13 adds the six forced-RLS workflow tables (`workflow_definition`, `workflow_definition_step`, `workflow_instance`, `workflow_history`, `workflow_compensation`, `workflow_step_receipt`; twelve runtime tables in total) | Isolated qualification scripts L03–L06; disposable draft and T4/T5 journeys; `CiMigrationQualification` asserts V1–V10 locally and remotely (run 47155535863); copy-rehearsal G1–G3 executed 2026-12-16 on the fixed copy `authority_pro_copy_rehearsal` (sealed V1 restore, V2–V10 migrate, bounded L04–L08 and operator-tool qualification on the empty V1-skeleton copy; main unchanged at V1); V11 added 2026-12-24 for the P1 runtime schema and wired into the CI migrations job (`CiMigrationQualification` V1–V11 passed in remote run `51605181175` at `c06d1cd`); V12 added 2026-12-24 for P2 command idempotency; V13 added 2026-12-24 for P3 workflow runtime; V1–V12 and the 16-test `OutboxQualification` passed in remote run `51622161106` at `bba6878` (all five jobs passed); V1–V13 validation and the 12-test `WorkflowQualification` are wired for the next CI run (remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`) | E4/E5 isolated; E4 remote (V1–V11 run `51605181175` at `c06d1cd`); E5 local copy | Main stays V1 (X-01 decided B, `ADR-0015`); database modes refuse it; no upgrade-from-existing-data path on real volume, and the copy suite qualifies the empty V1 skeleton only (no main or production qualification) |
| Login throttle durability | Five failures per source in fifteen minutes block authentication; rows persist in `identity.login_throttle` and are shared by every instance | V6 applied and validated locally and in CI; two browser journeys through the JDBC throttle; `CiMigrationQualification` asserts V1–V10 and two-instance durability; `JdbcLoginThrottleQualification` for window expiry, 1024 bound and refused inputs | E3/E4 local; E5 isolated | Account-level locking, distributed rate limits and load-level concurrency stay out of scope |
| Audit engine | Atomic audit with protected state, attempt stream; a 90-day retention tool enumerates tenants and audit tenant identifiers, counts and, only when activated, purges qualification databases including orphan-tenant rows, and appends `audit.retention.executed`; the owner-approved ADR-0024 slice B adds an unkeyed anchored digest over canonical audit rows (`audit.integrity.anchored`), a guarded digest/verify tool and an external plaintext-manifest anchor block | L04 isolated qualification, 36 checks, rerun 2026-12-03; `tools/audit-retention.mjs` with 10 tests, including four focused on the 2026-12-05 single-transaction purge/proof correction (record ID equals the evidence run ID), and an executed dry run and purge on the disposable database (1/1/1 removed, newer rows preserved, record verified); V10 orphan proof `tenants=3 orphans=2 observed=2/0/0`, `2/0/0` removed, recent orphan preserved, repeats 0/0/0 (2026-12-03); `tools/audit-integrity.mjs` with 17 statement/refusal/digest/snapshot tests; 22 backup tests including V1 audit omission, shared-snapshot wiring and format refusals (2026-12-04, unit/simulated); executed 2026-12-07 at `4761450` on the disposable `authority_pro_l07_ui_test`: anchor `76f1dc44` over 22 rows, verify MATCH, tampered file DRIFT, cross-database/main/activation refusals, demo manifest v3 with `audit` block, restore 453 ms | E5 isolated; E4 local (retention, anchor/verify and demo backup on the disposable database) | Activation and main-database scope are owner decisions (dated update 2026-12-23: U-04 option A recorded — keep the bounded state; no scheduler, no scope widening, main refused; scheduling, broader activation and main scope stay deferred and any activation requires a separate explicit owner go); anchored digests now run end to end only on a qualification database; slices C, A and D deferred. The H08 integrated protocol was EXECUTED 2026-12-12 at `8d710bb` on the disposable database: anchor 41 rows MATCH; 300 concurrent writer rows with the manifest audit block capturing 31 mid-write and `match.catalog/flyway/audit` true after a 596 ms restore; expected backdated DRIFT (exit 2); interrupted dump failing at phase `dump` with no retained pair, clean rerun 448 ms; six refusals at exit 2; main Flyway 1/1 unchanged. One preparation defect was fixed before the conforming run: the writer guard connected as `authority_pro_migrator`, which has no `INSERT` grant, and now uses `authority_pro_runtime` |
| Identity and access | JDBC sessions, CSRF, operator-only provisioning, scoped grants, atomic session cap, parallel RLS isolation, nested transaction isolation, revocation cuts authorization and ends the session at the profile read, session inventory with opaque references, targeted and bulk self-service revocation, guarded administrative disable/enable with forced session purge and atomic version-2 audit, guarded operator password reset with BCrypt rewrite, revision bump, forced session purge and atomic version-2 audit, guarded operator global session revocation with atomic version-2 audit, Authority Control Center OIDC federation (confidential Authorization Code + PKCE S256 client, EdDSA/JWKS token validation, V14 `identity.oidc_identities` link resolution without auto-provisioning, session rotation and best-effort logout revocation) | L05 isolated qualification, `checks=47`, rerun 2026-12-03 after the schema guard became version-aware (previously required throttle tables unconditionally, which failed the V4 database from V6); G2a/G2b controller, adapter, service and component tests; 8 lifecycle, 11 reset and 7 revocation tests with local end-to-end runs on the disposable database; V1–V10 green locally and remotely at `2511ec9` (run 47155535863) | E5 isolated; E4 local and remote | Two-instance throttle durability and production cookie slices are tested, but load-level rate limiting and TLS/proxy browser behavior are not; lifecycle, reset and global revocation are command-only (no HTTP administrative API, no email flow) |
| Protected inventory | Compiled descriptors, permissioned read | L06 isolated qualification, 19 checks, rerun 2026-12-03 on its retained V1–V10 database (V5 script still pinned) | E5 isolated | Dynamic lifecycle deferred |
| Durable publication runtime (P1) | Explicit transactional outbox owned by Runtime: single allowlisted producer, consumer inbox dedupe receipt, head-of-stream dispatcher with lease tokens and fencing, bounded jittered backoff, deterministic exhaustion parking, audited active-membership replay, retention sweep with guards; V11 forced-RLS schema and least-privilege runtime role | `OutboxArchitectureTest` (2), `OutboxDomainTest` (5), `OutboxJdbcContractTest` (8), `OutboxQualification` (12 guarded tests, not default-discovered), updated `CiMigrationQualification` V1–V11 and `LocalDatabase` V11 schema verifier | E3 local; E5 isolated remotely (CI run `51605181175` at `c06d1cd`) | Disposable qualification passed in the CI migrations job; worker identity, scheduler primitive and misfire policy remain P2; no production deployment or main-database migration |
| Scheduler, command idempotency and runtime observability (P2) | Single `JdbcRuntimeScheduler` primitive owning `runtime.work_schedule` (metadata-only due-tenant scan, per-tenant lock, publication upsert, budget/blocking-aware refresh, coalescing misfire policy); `WorkerIdentity` bound to technical scheduler actor `00000000-0000-4000-8000-000000000001` with configured worker id; `JdbcCommandIdempotency` (fresh tenant transaction, authorization before every lookup/replay, unique key claim `(tenant, actor, contract, key)`, minimal committed result replay, conflict on version/scope/fingerprint mismatch, fail-closed unavailable, rollback release, 24 h retention); `RuntimeMetrics` with 7 counters and 5 gauges using bounded `consumer`/`contract` labels only, aggregated per-tenant snapshots, 10 new runtime alert rules (16 total); V12 forced-RLS `runtime.command_idempotency` with least-privilege grants | `CommandIdempotencyDomainTest` (6), `RuntimeMetricsTest` (3), `RuntimeP2JdbcContractTest` (10), `OutboxArchitectureTest` (3, pins the single scheduler and idempotency implementations), `HttpBoundaryTest` (52, runtime alert families in scrape), guarded `OutboxQualification` (16 tests, 4 new P2 cases), updated `CiMigrationQualification` V1–V12 and `LocalDatabase` V12 schema verifier | E3 local (440 unit/architecture/contract + 8 packaged tests, 2026-12-24); E5 isolated remotely (CI run `51622161106` at `bba6878`) | Disposable qualification passed in the CI migrations job on `authority_pro_ci` (all five jobs passed on 2026-12-24; two earlier fixture-only failures `51620424987` at `b9f44ea` and `51621403220` at `62bf480` fixed in `62bf480` and `bba6878`); no production deployment or main-database migration |
| Durable workflow runtime (P3) | Runtime-root durable workflow execution on the selected outbox/inbox and scheduler: V13 adds six owner-owned forced-RLS tables (`workflow_definition`, `workflow_definition_step`, `workflow_instance`, `workflow_history`, `workflow_compensation`, `workflow_step_receipt`, twelve runtime tables total) with `tenant_scope` policies and least-privilege grants; `JdbcWorkflowRuntime` is the sole durable-state writer; immutable versioned definitions with handler coverage (1–64 steps, NORMAL/APPROVAL, normal optional compensation, payload 1–65536 bytes); idempotent lifecycle commands (`workflow.definition.publish`, `workflow.instance.start|suspend|resume|approve|reject|cancel`) through `CommandIdempotency`; per-step authorization callback with fail-closed denial; handler effects and `workflow_step_receipt` in one transaction with duplicate-effect skip after retry and lease recovery; bounded retries/backoff (8 attempts, 1 s initial, 5 min cap, 30 s lease) with `HANDLER_TRANSIENT`, `ATTEMPTS_EXHAUSTED`, `LEASE_EXHAUSTED` and stale-token fencing; approvals, suspend/resume with attempt reset, cancel, reverse-order compensation with `COMPENSATION_FAILED`; persistent history and nine safe lifecycle outbox events (no input payload or secrets); side-effect-free simulation with coverage, authorization and tenant isolation; scheduler refresh covers workflow `next_action_at`; `RuntimeMetrics` adds workflow failure/resume counters (9 counters, 5 gauges) and two alerts (18 total) | `WorkflowDomainTest` (6), `RuntimeMetricsTest` (3, updated), `RuntimeP2JdbcContractTest` (10, scheduler SQL covers workflow instance), `OutboxArchitectureTest` (3, workflow write-token confinement), `HttpBoundaryTest` (52, 18 alert families in scrape), guarded `WorkflowQualification` (12 tests, not default-discovered), updated `OutboxQualification`, `CiMigrationQualification` V1–V13 and `LocalDatabase` V13 verifier | E3 local and remote (446 unit/architecture/contract + 8 packaged tests, 2026-12-24; remote disposable qualification passed in CI run `51643442784` at `c934dfc`) | Remote disposable qualification passed in the CI migrations job (`WorkflowQualification`, updated `OutboxQualification` and V1–V13 `CiMigrationQualification` on `authority_pro_ci`); local qualification was not executed against the shared cluster; no production deployment or main-database migration; P4 preparation landed, P5 bounded exit evidence and release record recorded (not deployed) |
| Production hardening and Standard/PITR (P4) | Prepared only, not deployed: `deploy/nginx/authority-pro.conf.example` (TLS 1.2/1.3, HTTP to HTTPS 301, HSTS 15768000, XFO DENY, nosniff, no-referrer, Permissions-Policy, CSP build-hash placeholder, `/actuator`/private denial, `/api/` loopback proxy), `deploy/systemd/` service/environment templates (`LoadCredential=`, no `AUTHORITY_PRO_MODE`, prepared 02:00 UTC base-backup timer not enabled), `deploy/postgres/` PostgreSQL 16.16 PITR config, loopback-only `scram-sha-256` `pg_hba`, role bootstrap, fail-closed no-overwrite WAL push/fetch and base-backup scripts, read-only 5 minute archive-health query; Standard/PITR design (continuous WAL archiving, daily manifest-checksummed base backup, 14-day bases and at least 15-day WAL retention, planned restore, deployment gates G1-G8) and production hardening runbook | `tools/deploy-assets.test.mjs` (9), `tools/pitr-validation.mjs` and `tools/pitr-validation.test.mjs` (6), local `PITR_VALIDATION_OK` 2026-12-24 (disposable pinned PostgreSQL 16.16, `--network none`; 7 archive files, inclusive LSN/time restores markers `A,B`, missing/corrupt WAL blocked promotion), [production hardening runbook](../19-LEVEL-D-EXECUTION/03-PRODUCTION-HARDENING-RUNBOOK.md), `deploy/README.md`, remote qualification run `51657387481` at `7ff5c2e` | E3 local/remote (9 deploy-assets tests plus 6 PITR tests; root 428/428; local and remote disposable container validation) | Not deployed, installed or activated; no nginx/systemd/TLS/browser or host rehearsal; no production WAL archive, base backup or monitoring; no real-volume or timed off-host restore; Standard inactive; ADR-0015 option B still blocks launcher activation; H09 deferred; real-volume acceptance withheld; P5 bounded exit evidence and release record recorded separately (not deployed) |
| Level D exit evidence and release record (P5) | Bounded Level D exit recorded from dated P1–P5 evidence: blueprint §23 exit items mapped to P1 durable publication runtime, P2 scheduler/worker identity/command idempotency/observability, P3 Runtime-root durable workflow runtime with simulation, recovery and lifecycle events, P4 prepared deployment templates and disposable Standard/PITR validation; final audit records architecture invariants unchanged, no post-P3 backend/frontend source change, main database V1 untouched, no secret or production host/container action; release record explicitly BOUNDED, NOT DEPLOYED and not a published production artifact | [Level D exit evidence and release record](../19-LEVEL-D-EXECUTION/04-LEVEL-D-EXIT-EVIDENCE-AND-RELEASE-RECORD.md), [production hardening runbook](../19-LEVEL-D-EXECUTION/03-PRODUCTION-HARDENING-RUNBOOK.md), P1–P3 remote CI runs `51605181175`, `51622161106`, `51643442784`, P4/PITR remote CI run `51657387481` at `7ff5c2e`, local PITR validation 2026-12-24 | E1/E4 record (local audit and dated evidence) | Bounded-implementation exit only; no production release, deployment or activation; H09 excluded and deferred; real-volume acceptance and RTO/RPO unproven; Standard inactive; no COMMANDER PBC/UI or builder; ADR-0015 option B and main database V1 guard remain; Level E not started |
| Control Center runtime bootstrap client (ADR-0036) | Pure Java library `com.authoritypro.controlcenter` outside the five closed roots (initially inert; now referenced only by the W1/W2/W3/W4/W5/W6 runtime library, wiring and alert configuration): JDK Ed25519/SHA-256 and canonical JSON, envelope v1 and document verification, binding/freshness/anti-replay, signed installation GET, signed POST for command results and telemetry (W3), unsigned key history, explicit `ACTIVE`/`RETIRED` trust-anchor enforcement for key history (W2), atomic cache without private key, purge on four 403 revocation codes, fail-closed offline licence/entitlement evaluation, delivered-command verification/execution allowlist and closed telemetry snapshot with atomic command ledger (W3), conditional inert `RuntimeCommandProcessor` bean and never-started `RuntimeCommandScheduler` (W4), plus W5 non-secret command/telemetry observability (`RuntimeCommandObservability`) wired into the inert scheduler, plus W6 nine Prometheus alert rules for the W2/W5 bootstrap metrics, loopback Alertmanager routing template and rules-to-metrics contract test, plus W7 committed `promtool test rules` fixture and offline real-binary qualification of the rules, scrape and routing templates; ADR-0036 ACCEPTED 2026-12-25 for the inert library only and ADR-0032 gates remain NOT IMPLEMENTED | `RuntimeBootstrapClientTest` 40 tests (37 at the library lot + 2 key-status cases in W2 + 1 signed POST in W3), `RuntimeCommandProcessorTest` 15 tests, `RuntimeCommandSchedulerTest` 8 tests (6 W4 + 2 W5) plus 6 `RuntimeCommandObservabilityTest` tests, 1 `BootstrapAlertRulesMetricsTest` test, 10 `tools/observability.test.mjs` tests (8 at W6 plus 2 W7 fixture tests) and extended `RuntimeBootstrapConfigurationTest` W4 cases; local clean verify 2026-12-30 with 643 unit/architecture/contract tests and 8 packaged integration tests (642 before W6 on 2026-12-30; 634 before W5 on 2026-12-30; 628 before W4 on 2026-12-30; 601 on 2026-12-29; W4 remote Foundation run `52733153281` at `2a9fba1` passed all five jobs on 2026-12-30; W6 remote Foundation run `52906268019` at `77e6854` passed all five jobs on 2026-12-31 with remote backend 643 unit/architecture/contract tests and 8 packaged integration tests; W7 remote Foundation run `52919350403` at `6ebdc35` passed all five jobs on 2026-12-31 with remote documentation 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests and remote backend 643 unit/architecture/contract tests and 8 packaged integration tests (the W7 fixture is checked structurally in CI and run offline with real binaries; binaries are not downloaded or run in CI); W5 remote Foundation run `52739620534` at `b5329e2` passed all five jobs on 2026-12-30; W3 remote Foundation run `52722333337` at `804c6dd` passed all five jobs on 2026-12-30; earlier library lot 2026-12-25 with 483 unit/architecture/contract tests, Spotless clean and JaCoCo met (68.82% line / 65.66% branch); remote Foundation run `51770587616` at `2ed8762` passed all five jobs on 2026-12-25 | E3 local/remote | Unwired library except the inert conditional runtime beans and never-started schedulers (no caller, command poller or telemetry sender for W4/W5); no OS keystore/TPM, enrollment, key rotation, audit writer, live scheduling caller or gate mapping; key history unsigned over TLS; no schema, manifest, API or deployment change |
| Control Center runtime bootstrap operating model (ADR-0038) | ACCEPTED AS DESIGN BASELINE 2026-12-25; W1 wiring increment authorized and implemented locally 2026-12-29, W2 refresh slice authorized and implemented locally 2026-12-29, W3 command/telemetry library slice implemented locally 2026-12-30 (L28) W4 command/telemetry wiring slice authorized, implemented locally and remotely qualified 2026-12-30 ("suite logique"), and W5 command/telemetry observability slice authorized, implemented locally and remotely qualified 2026-12-30 ("suite logique"), and W6 bootstrap alert-rules and local routing slice authorized, implemented locally 2026-12-30 and remotely qualified 2026-12-31 ("go"), and W7 local alert-chain qualification authorized, implemented locally and remotely qualified 2026-12-31 ("go option B": offline real `promtool` 3.17.0/`amtool` 0.35.1 checks, committed rule-test fixture, no server, deployment or activation): fail-closed `BootstrapSettings` over twelve allowlisted `AUTHORITY_PRO_BOOTSTRAP_*` keys (`BOOTSTRAP_CONFIGURATION_INVALID`, password never echoed), `InstallationKeyProvider` abstraction, development-only PKCS#12 provider with pair verification (`BOOTSTRAP_KEY_UNAVAILABLE`), conditional `RuntimeBootstrapClient` bean on the runtime `DataSource` disabled by default with no caller, explicit `ACTIVE`/`RETIRED` key-status trust-anchor enforcement (`KEY_HISTORY_INVALID`), pure refresh/backoff policy, non-secret logs/bounded metrics/in-process alerts (no audit writer) inert single-flight `BootstrapRefreshScheduler` bean never started by Spring, inert W3 `RuntimeCommandProcessor`/`CommandLedger` signed POST, delivered-command verification/execution and closed telemetry library, W4 conditional inert `RuntimeCommandProcessor` bean and never-started two-stream `RuntimeCommandScheduler` with no caller, and W5 non-secret command/telemetry observability (sanitized allowlisted structured logs, bounded-label counters, last-success epoch gauges and local alerts) wired into that inert scheduler, and W6 nine Prometheus alert rules for the W2/W5 bootstrap metrics, loopback Alertmanager routing template and rules-to-metrics contract test; OS keystore/TPM custody, one-time token enrollment, key rotation/backup, audit writer, HTTPS domain/TLS/NTP clock operations, production launcher and the production acceptance gate remain design-only; no activation, gate or production action | 1 new W6 test (`BootstrapAlertRulesMetricsTest`, with 10 `tools/observability.test.mjs` tests at W7, 8 at W6); 8 new W5 tests (`RuntimeCommandObservabilityTest` 6, `RuntimeCommandSchedulerTest` +2); plus 6 new W4 tests (`RuntimeCommandSchedulerTest` 6 at W4) plus extended `RuntimeBootstrapConfigurationTest` cases; 16 new W3 tests (`RuntimeCommandProcessorTest` 15, `RuntimeBootstrapClientTest` +1); plus 21 W2 tests (`BootstrapRefreshPolicyTest` 5, `BootstrapRefreshObservabilityTest` 5, `BootstrapRefreshSchedulerTest` 9, `RuntimeBootstrapClientTest` +2); plus earlier 23 W1 tests (`BootstrapSettingsTest` 9, `Pkcs12DevInstallationKeyProviderTest` 8, `RuntimeBootstrapConfigurationTest` 5, one `SkeletonSettingsTest` allowlist case); local clean verify 2026-12-30 with 643 unit/architecture/contract tests and 8 packaged integration tests, Spotless clean (411 Java files) and JaCoCo 73.34% line / 69.45% branch; root `npm test` 458/458 at the current tree (W7 remote in Foundation run `52919350403` at `6ebdc35`, all five jobs passed 2026-12-31 with remote documentation 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests, remote backend 643 unit/architecture/contract tests and 8 packaged integration tests, and remote frontend 174 tests across 23 files; W6 remote in Foundation run `52906268019` at `77e6854`, all five jobs passed 2026-12-31; W5 remote in Foundation run `52739620534` at `b5329e2`, all five jobs passed 2026-12-30; earlier W4 local 634 tests, Spotless 408 and JaCoCo 73.00% / 69.15%; W4 remote in Foundation run `52733153281` at `2a9fba1`, all five jobs passed 2026-12-30; W3 remote in Foundation run `52722333337` at `804c6dd`, all five jobs passed 2026-12-30); earlier local clean verify 2026-12-30 with 628 unit/architecture/contract tests and 8 packaged integration tests, Spotless clean (406 Java files) and JaCoCo 72.72% line / 69.08% branch; earlier local clean verify 2026-12-29 with 601 unit/architecture/contract tests and 8 packaged integration tests, Spotless clean (401 Java files) and JaCoCo 71.95% line / 68.21% branch; W1 commit `b38c396` pushed to `origin main` and Foundation run `52531523668` at `b38c396` passed all five jobs on 2026-12-29 (remote backend at that run reported 580 unit/architecture/contract tests and 8 packaged integration tests); production acceptance NOT MET | E3/E4 local and remote for W1; E3/E4 local for W2; E3/E4 local and remote for W3 (Foundation run `52722333337` at `804c6dd` passed all five jobs on 2026-12-30); E3/E4 local and remote for W4 (Foundation run `52733153281` at `2a9fba1` passed all five jobs on 2026-12-30); E3/E4 local and remote for W5 (Foundation run `52739620534` at `b5329e2` passed all five jobs on 2026-12-30); E3/E4 local and remote for W6 (Foundation run `52906268019` at `77e6854` passed all five jobs on 2026-12-31); E3/E4 local and remote for W7 (Foundation run `52919350403` at `6ebdc35` passed all five jobs on 2026-12-31; offline `promtool` 3.17.0/`amtool` 0.35.1 run on 2026-12-31, no server) | W1–W7 slices only; rules and routing templates not deployed and no Prometheus, Alertmanager or webhook listener running; W7 offline real-binary qualification only (no live evaluation, delivery, grouping or `send_resolved` notification); `pkcs12-dev` is development/test only and never a production keystore; scheduler beans inert and unstarted with no caller; command processor conditional inert bean with no caller, poller or telemetry sender; W5 observability adds no secret or payload channel; no OS keystore/TPM, enrollment, rotation, audit writer, TLS/clock operations or gate mapping; ADR-0032 gates remain NOT IMPLEMENTED; main database stays at V1 |
| Authority Control Center OIDC federation (ADR-0037) | Confidential backend client in the existing `identity` root: issuer discovery under `/control/v1/oidc`, Authorization Code + PKCE S256, five-minute single-use session-bound transaction, EdDSA JWT/JWKS verification with `authority_edition=pro` and audience `authority-control-center`, V14 `identity.oidc_identities` links to existing active local accounts without auto-provisioning, shared session rotation, best-effort logout revocation, fail-closed `AUTHORITY_PRO_OIDC_*` settings (eight allowlisted keys, exactly one secret source, `AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE` added 2026-12-30) and Angular login entry; local S1 staging launcher/datasource path (`AUTHORITY_PRO_MODE=staging`, fixed `authority_pro_staging`, credential files, pre-Spring verification, locked production Spring profile) implemented 2026-12-30 and local-only staging bootstrap modes/tool executed locally on fixed `authority_pro_staging` (no hosted staging DB migration/bootstrap); ADR-0037 ACCEPTED 2026-12-25 | 71 new JUnit tests (`OidcSettingsTest` 8, `OidcTokenRulesTest` 11, `OidcLoginServiceTest` 12, `EdDsaJwtVerifierTest` 9, `ControlCenterOidcProviderTest` 11, `OidcAuthControllerTest` 11, `JdbcFederatedIdentityStoreTest` 9) plus updated contract/allowlist/logout tests and nine local S1/S2 tests 2026-12-30 (`OidcSettingsTest` +3, `LocalDatabaseInputTest` +3, `SkeletonSettingsTest` +3) with packaged staging/secret-file refusal assertions, plus two local staging bootstrap tests (`LocalDatabaseInputTest` +1, `SkeletonSettingsTest` +1) and extended packaged `migrate-staging-local`/`verify-staging-local` refusal assertions; local clean verify 2026-12-30 with 612 unit/architecture/contract tests and 8 packaged integration tests (610 before that after local S1/S2; 557 at the OIDC lot), Spotless clean (403 Java files), JaCoCo 71.89% line / 68.60% branch; V1–V14 on disposable `authority_pro_l07_ui_test`; V1–V14 verified on local fixed `authority_pro_staging` with `STAGING_BOOTSTRAP_OK target=authority_pro_staging created=false migrations=14 history=14` and `STAGING_VERIFY_OK target=authority_pro_staging history=14` (ignored `tmp/staging-bootstrap/` evidence); unconfigured availability `{"enabled":false}`; live local Control Center exchange and Playwright journey 25/25 PASS on 2026-12-26 against disposable `authority_cc_oidc_local` and `authority_pro_l07_ui_test` with a locally built Control Center; one-click local re-qualification 29/29 PASS on 2026-12-29 after Control Center fix `02fbf38` | E3/E4 local | No key-rotation drill, production/HTTPS/HSTS or real Control Center qualification (the 2026-12-26 live exchange is loopback HTTP only against a locally built Control Center and used a two-click workaround for a pre-existing Control Center `safePortalRedirect` defect, superseded at local disposable level by the 2026-12-29 one-click re-qualification); no OIDC audit writer, metric or log (ADR-0026 unchanged); provider role mapping and login-success audit out of scope; remote CI run `52504436604` at `62a989f` passed all five jobs on 2026-12-29; local S1/S2 commit `ec3adce` passed Foundation run `52695091948` at `ec3adce` on 2026-12-30 (all five jobs; backend log 610 unit, architecture and contract tests and 8 packaged integration tests), and local bootstrap commit `eb43e1b` passed Foundation run `52709552854` at `eb43e1b` on 2026-12-30 (all five jobs; backend log 612 unit, architecture and contract tests and 8 packaged integration tests); a local packaged staging-mode startup smoke was executed on 2026-12-30 against fixed `authority_pro_staging` with OIDC disabled and no hosted contact; hosted staging execution NOT EXECUTED, readiness gates S0–S5 and live on-staging S1/S2 qualification NOT MET; no hosted staging DB migration/bootstrap; hardening gate G2 remains NOT MET and ADR-0015 option B keeps the main database at V1 |
| Frontend shell | Login, scope selection, overview, inventory, audit, preferences, i18n, RTL, Control Center OIDC entry when available | 174 unit tests at this revision; two browser journeys (one anonymous, one authenticated) passed in Chromium against the disposable `authority_pro_l07_ui_test` database on 2026-12-01 and again after V8, V9 and V10 on 2026-12-03 (`L07_UI_JOURNEYS_OK journeys=2`); eleven journeys (L08 item 13) passed in Chromium on 2026-12-11 on the same disposable database (`L07_UI_JOURNEYS_OK journeys=11`, 0 skipped/unexpected/flaky) | E3/E4 local | Journeys are owner-gated, local-only, run on a dedicated disposable database and never run in CI |
| Public screens | Login, not-found, responsive and accessibility checks | Earlier browser qualification, commit `4573701` | E4 local | Not reproducible in CI |
| Observability | Correlation ID, structured JSON access logs, bounded request counter; runtime metrics with bounded `consumer`/`contract` labels and no tenant labels (9 counters, 5 gauges); a Prometheus scrape exposed read-only and reachable only by a direct loopback GET without forwarding headers; twenty-seven alert rules (six original, twelve runtime and nine inert W2/W5 bootstrap rules); `HttpBoundaryTest` requires always-on rule families in the loopback scrape while `BootstrapAlertRulesMetricsTest` checks conditional bootstrap families against a `PrometheusMeterRegistry` fed by both observers; loopback scrape target `127.0.0.1:9093` and loopback-only Alertmanager routing template (`critical`/`warning` webhooks at `127.0.0.1:9099`), neither deployed | Source inspection, unit coverage, `RuntimeMetricsTest`, `HttpBoundaryTest` scrape tests (loopback 200, other peer/method/header 403, rules consistency, runtime alert families present), `BootstrapAlertRulesMetricsTest`, `tools/observability.test.mjs` (10 tests: rule names, W2/W5 conditions, scrape target, Alertmanager routes, W7 `promtool` fixture positive/negative coverage and bounded series/runbook contract), committed `deploy/observability/prometheus-rules.test.yml` fixture run offline with real `promtool` 3.17.0 (`check rules`, `check config`, `test rules` SUCCESS) and `amtool` 0.35.1 (`check-config`, `config routes test` SUCCESS, 2026-12-31); the structural `tools/observability.test.mjs` tests ran in remote Foundation run `52919350403` at `6ebdc35` on 2026-12-31 (all five jobs passed; the real binaries are not downloaded or run in CI), [observability gate](phase-3/01-OBSERVABILITY-GATE.md) | E3 local; structural fixture tests also ran remotely in Foundation run `52919350403` at `6ebdc35` (2026-12-31, all five jobs passed; offline real-binary checks remain local only) | No Prometheus server, Alertmanager, webhook listener, delivery channel or representative database-backed latency baseline; W7 offline real-binary checks only (no live scrape, evaluation over time, webhook delivery, grouping or resolved notification; binaries not committed or run in CI); pool rule verified structurally only; pool rule verified structurally only; bootstrap rules evaluate only when bootstrap is configured with a runtime datasource |
| Documentation tooling | Links, index, Mermaid, manifest fixtures, counters, backend and tooling test-count agreement and CI anchor agreement validated | `validate-docs`, 458/458 tool tests, 0 errors | E4 local | Checks count and CI-anchor consistency against the qualified snapshot, not remote greenness |
| CI | Documentation, frontend, backend, security and migrations jobs defined, and all five green remotely | `Foundation checks` run 47509419764 at `058bedd` (2026-12-05, V1–V10) | E4 remote | No required-check branch policy |
| Backend quality gates | Compiler, ArchUnit, unit and packaged tests; JaCoCo gate at 55% line / 53% branch (measured 73.34% / 69.45% on 2026-12-30 after W6 bootstrap alert-rules slice and after W5 command/telemetry observability slice, 73.00% / 69.15% earlier the same day after W4 command/telemetry wiring slice, 72.72% / 69.08% earlier the same day after W3 command/telemetry slice, 71.89% / 68.60% on 2026-12-30 after the local staging bootstrap, 72.01% / 68.49% on 2026-12-30 after local S1/S2, 71.95% / 68.21% on 2026-12-29 after W2 refresh slice, 71.11% / 67.57% the same day after W1 wiring, 70.67% / 67.32% on 2026-12-25 after OIDC, 68.82% / 65.66% earlier the same day, 60.42% / 55.35% on 2026-12-05); Spotless 2.44.3 with Palantir Java Format 2.50.0 checks all 411 Java sources at `process-sources` (2026-12-30) | Clean verify | E4 local | No mutation threshold |
| Frontend quality gates | TypeScript build, Vitest, ESLint, Prettier and coverage thresholds (87/80/88/90; measured 93.28/86.26/98.77/93.85 locally on 2026-12-25 after OIDC, 93.32/86.06/99.57/93.87 earlier the same day, 93.08/85.15/99.56/94.84 on 2026-12-23, 88.01/82.28/89.72/90.55 on 2026-12-04; `app/ui/charts`, `app/ui/button` and `app/ui/status` at 100% on 2026-12-25) | `ng build`, `npm run test:coverage`, `npm run lint`, `npm run format:check` in the CI frontend job | E3/E4 | No E2E, no Angular template linting and no rendered screenshot, contrast or zoom check for the UI tokens and charts |
| Supply chain | Version pins in manifests, Maven wrapper checksum, SHA-pinned actions, weekly Dependabot; gitleaks and Trivy scans, license report and CycloneDX SBOM in CI ([ADR-0017](../adr/ADR-0017-ci-security-gates.md)) | Manifest inspection, `dependabot.yml`, `security` job green at `8160d1e` | E4 remote | Ignore list untested against a real finding; SBOM unsigned and 90-day retention |
| Backup / restore | Same-cluster V1 drill passed: dump and restore with equal catalog and Flyway fingerprints; targets decided by [ADR-0016](../adr/ADR-0016-backup-recovery-targets.md) (Lite 24 h / 4 h; Standard 15 min / 1 h conditional); runbook records failure model, cadence, retention and procedures; guarded backup `create` and `verify` delivered, and the demo source executed end to end on 2026-12-03 (54,484-byte sealed V9 archive, 646 ms dump, 668 ms restore, equal catalog and Flyway fingerprints, `acceptanceEvidence: false`, local destination); the main source was first executed on 2026-12-07 at `879b459` (16,273-byte V1 archive, 232 ms restore, equal catalog and Flyway fingerprints, local folder, tool-level `acceptanceEvidence: true`, not off-host) and its sealed pair was then copied hash-equal to the external drive `D:\AUTHORITY-BACKUPS` and restored from that copy five times (312, 223, 252, 333, 393 ms, same host); a guarded demo source (`--source demo`, disposable `authority_pro_l07_ui_test` now existing at V10, separate series, `acceptanceEvidence: false`, refused as main evidence) with a history check that accepts any contiguous released V1–V10 history rather than a hard-coded V1–V5 list; new version-3 manifests carry a `jsonb-array-v1` audit block only from schema V2 onward; V1 omits it. Catalog/Flyway/audit reads and dump share an exported snapshot, and `verify` recomputes audit after restore when present (unit/simulated-tested 2026-12-04, not executed end to end). Legacy no-audit archives remain supported, but old audit digests are explicitly refused. On 2026-12-16 the D4 copy-rehearsal package executed G1–G3 on the fixed copy `authority_pro_copy_rehearsal`: sealed main V1 archive restored, V2–V10 applied, bounded suite (L04–L08, lifecycle/reset/sessions, retention, integrity anchor/verify) green on that copy, main unchanged at V1, copy retained; no rollback was executed (G4 plan version 1 documented 2026-12-16 without execution). The sidecar JSON is plaintext and unauthenticated; [off-site drill plan](phase-8/01-OFFSITE-DRILL-PLAN.md) prepared with a deferred destination and a synthetic DÉMO volume; [H09 dossier](phase-8/02-H09-MAIN-OFFSITE-RECOVERY-DOSSIER.md) D1–D6 decided 2026-12-12 (A×6) and the drill key pinned, then **execution deferred by the owner** then **formally re-scoped 2026-12-16** (closure brief D1 option B: deferred until deployment or hosting, deployment gate carries the drill) — no machine-B restore or host-loss evidence | [Runbook](phase-8/00-BACKUP-RESTORE-RUNBOOK.md), [drill plan](phase-8/01-OFFSITE-DRILL-PLAN.md), `restore:drill` evidence `tmp/restore-drill/b9ebe6b3-5a92-4154-a3f9-591afb291757.json` (ignored), demo backup evidence `tmp/backup-run/a696a647-...json` and `...41fbb1b9-...json` (ignored), `backup-run` tool tests | E4 local (drill, demo, main archive and off-site-copy restores); E2 (host-loss plan) | No host-loss rehearsal (protocol prepared in the off-site plan) or seeded volume; escrow sealed off-site with the first recovery test passed ([ADR-0028](../adr/ADR-0028-backup-passphrase-escrow.md), 2026-12-07); the off-site copy has only been restored on the same host; Standard/PITR design and disposable PostgreSQL 16.16 validation landed 2026-12-24 ([production hardening runbook](../19-LEVEL-D-EXECUTION/03-PRODUCTION-HARDENING-RUNBOOK.md)) but no production WAL archiving, real-volume restore or timed host-loss drill exists; H09 deferred |
| Performance | Skeleton-scope smoke on the packaged artifact: three scenarios, 200 measured requests each, 1 s p95 / 2 s p99 ceilings, counter cross-check, evidence JSON; local p95 4.6–7.2 ms, heap 44.9 MB under `-Xmx256m` | `PerformanceBaselineIT`, [baseline](phase-10/00-PERFORMANCE-BASELINE.md) | E3/E4 local | No database-backed, authenticated, multi-client or soak measurement; no SLO; bundle budgets only for the frontend; external 2026-12-22 guidance contradictions arbitrated in `phase-10/01-PERFORMANCE-DECISIONS.md` (documentation only, no measurement changed) |
| Production deployment | Application profile fails closed and hardens transport; a proxy template and a CSP generator exist, and the built bundle loaded in Chromium under the generated document policy on 2026-12-01; P4 adds prepared nginx/systemd/PostgreSQL templates and a production hardening runbook (not deployed) | `authority-skeleton-production.properties`, `ProductionHttpProfileTest`, `ProductionHttpContextTest`, `UntrustedForwardedHeadersTest`, `csp-hashes` tool tests, L07 journey evidence `4c137052`, `tools/deploy-assets.test.mjs` (9), `tools/pitr-validation.mjs` (6) | E3/E4 local | X-01 decided B (`ADR-0015`): no launcher mode, datasource path or TLS/proxy rehearsal; the CSP load used the local test server, not nginx or TLS; P4 templates were not parsed by nginx/systemd or exercised on a host and do not activate production |

| Master directive audit and mission alignment | Historical G1–G13 classification retained; dated §9 separates five real roots, proposed responsibilities/contracts, confirmed defects and fourteen document roles | [Alignment report](MASTER-DIRECTIVE-PHASE-0-AUDIT.md) | E1 report; source/test evidence classified separately | Local backup correction only; security remediation and approved isolated L08 qualification precede new engines. The mission P0–P7 sequence does not rename historical gates |

## 3. Test counts at the observed revision

| Suite | Result | Command |
|---|---|---|
| Backend unit/architecture/contract | 681 passing, 0 failures (local clean verify 2026-12-31 after the bounded FND-19 pure policy contract socle, adding ten tests: `PolicyEvaluatorTest` 9 and `PolicyArchitectureTest` 1; 671 before that after the bounded FND-13 read-only availability projection socle, adding ten tests: `AvailabilityProjectionTest` 9 and `AvailabilityArchitectureTest` 1; 661 before that after the bounded FND-18 read-only configuration socle, adding seven tests: `ConfigurationEngineTest` 6 and `ConfigurationArchitectureTest` 1; 654 before that after the bounded FND-14 typed contract socle, adding eleven tests: `ContractEngineTest` 6, `ContractPayloadShapeTest` 4 and `ContractArchitectureTest` 1; 643 before that on 2026-12-30 after the inert W6 bootstrap alert-rules and local routing slice, adding one test: `BootstrapAlertRulesMetricsTest`; 642 before that after the inert L28 W5 command and telemetry observability slice, adding eight tests: `RuntimeCommandObservabilityTest` 6 and `RuntimeCommandSchedulerTest` +2; 634 before that on 2026-12-30 after the inert L28 W4 command and telemetry wiring slice, adding six tests: `RuntimeCommandSchedulerTest` 6 plus extended `RuntimeBootstrapConfigurationTest` assertions; 628 before that on 2026-12-30 after the inert L28 W3 command/telemetry library slice, adding sixteen tests: `RuntimeCommandProcessorTest` 15 and `RuntimeBootstrapClientTest` +1; 612 before that on 2026-12-30 after the local staging bootstrap increment, adding two local staging bootstrap tests: `LocalDatabaseInputTest` +1 and `SkeletonSettingsTest` +1 plus extended packaged `migrate-staging-local`/`verify-staging-local` refusal assertions; 610 before that on 2026-12-30, adding nine local S1/S2 tests: `OidcSettingsTest` +3, `LocalDatabaseInputTest` +3 and `SkeletonSettingsTest` +3, plus packaged staging/secret-file refusal assertions; 601 before that on 2026-12-29, adding twenty-one Control Center runtime bootstrap refresh (W2) tests: `BootstrapRefreshPolicyTest` 5, `BootstrapRefreshObservabilityTest` 5, `BootstrapRefreshSchedulerTest` 9, `RuntimeBootstrapClientTest` +2 key-status cases; 580 before that, adding twenty-three Control Center runtime bootstrap wiring (W1) tests: `BootstrapSettingsTest` 9, `Pkcs12DevInstallationKeyProviderTest` 8, `RuntimeBootstrapConfigurationTest` 5 and one `SkeletonSettingsTest` allowlist case; 557 earlier tests on 2026-12-25 adding seventy-one Authority Control Center OIDC federation tests across seven classes; 483 earlier tests adding thirty-seven L17 Control Center runtime bootstrap client tests: `RuntimeBootstrapClientTest` 37; 446 before that, clean verify 2026-12-24, adding six P3 durable workflow runtime tests: `WorkflowDomainTest` 6, plus updated `RuntimeMetricsTest`, `RuntimeP2JdbcContractTest` and `OutboxArchitectureTest` confinement; 440 before that, adding twenty P2 scheduler, command idempotency and runtime observability tests: `CommandIdempotencyDomainTest` 6, `RuntimeMetricsTest` 3, `RuntimeP2JdbcContractTest` 10 and one new `OutboxArchitectureTest` case; 420 before that, adding fifteen P1 durable publication runtime tests: two architecture, five domain and eight JDBC contract tests; 405 before that, local clean verify 2026-12-21, adding eight Level C P1/P4/P5/P6 release-gate tests; 397 before that, adding six Level C P2 trust-anchor drift-guard tests; 391 before that, adding four Level C P3 release-signing drift-guard tests; 387 before that, adding the Level C P10 inventory contribution projection tests; 385 before that, adding the Level C P9 tuple loader, record validator, assembler and drift-guard tests; 364 before that, adding the Level C P8 compiled-package contract test; 363 before that, adding nine Level C slice 1–4 audit-repair tests; 354 before that, adding sixteen Level C slice-4 read-only provenance-verification tests; 338 before slice 4, which added eleven Level C slice-3 read-only compatibility-evaluation and technical-package-validation tests; 327 before slice 3, which added twenty-four Level C slice-1 catalogue-record validator, capability-registry and classpath-loader tests and twenty slice-2 read-only dependency-resolution, lifecycle-plan and read-model tests; 307 before slice 2; 283 passing on 2026-12-16, adding the copy-rehearsal database selection guard tests; 281 passing on 2026-12-05, including ten control-plane audit contract/schema/writer tests, attempt-admission facade/limiter tests, five session-lifetime tests, five session-store failure filter tests, nine audit-store contract tests and the capability contract-type fixture; 257 earlier on 2026-12-05, 251 before that, 245 on 2026-12-04 with metadata redaction and global session revocation; 237 with the operator password reset, 226 with the administrative lifecycle, 218 with session inventory, 208 with G2a, 204 on 2026-12-01) | `mvnw test` |
| Backend packaged integration | 8 passing (extended refusal assertions for the local staging bootstrap modes; clean verify locally 2026-12-30 and 2026-12-05; also 2026-12-04; 7 at `131eb81` and in CI at `841914b`, 2026-11-28) | `check:backend` (clean verify) |
| Frontend unit | 174 passing across 23 files (local 2026-12-25, OIDC login entry: updated `session.service` and `login` specs for availability, redirect sanitization and error mapping; 167 earlier the same day, UI/DX socle lot: new `app-button` spec 8 tests and `app-status` spec 7 cases, features adopting both components without changing their feature tests except preferences selectors; 152 passing across 21 files on 2026-12-23, socle audit pass: two new tests, `chart-model` non-finite values and `login` lookalike return-URL prefix; 150 before that the same day, UI foundation lot: three-layer tokens, `app/ui/charts` chart model and `app-bar-chart` / `app-donut-chart` specs at 100%, overview chart assertions; 137 passing across 18 files, rerun 2026-12-22 under Node 24.24.0 / npm 11.21.3 after `npm ci --ignore-scripts`, coverage unchanged; local rerun 2026-12-22, restoring the coverage gate without lowering thresholds: new `app.routes.spec.ts` route, guard, lazy-loader and title-key coverage plus DOM interaction and retry tests; CI run 51019274143 at `361271b` passed all five jobs on 2026-12-22; 124 passing across 17 files on 2026-12-21, adding the Level C P10 inert UI contribution projection tests: new `ui-contributions.spec.ts` and updated shell, inventory-service and overview specs; 113 passing across 16 files on 2026-12-04; G2b added 2026-12-02; 105 with G2a, 100 in CI at `841914b`) | `frontend: npm test` |
| Documentation tooling | 458 passing (local 2026-12-31 after adding two W7 fixture coverage tests in `tools/observability.test.mjs` for `deploy/observability/prometheus-rules.test.yml` positive/negative per-alert coverage and bounded series/runbook contract, plus the offline real-binary qualification; remote Foundation run `52919350403` at `6ebdc35` passed all five jobs on 2026-12-31 with 458/458 tooling tests and 0 errors with 138 documents, 1959 links, 13 diagrams); 456 passing after adding four static hosted staging host provisioning tests in `tools/staging-host-provisioning.test.mjs`: POSIX shell guardrails, staging proxy TLS/loopback policy, PostgreSQL loopback/SCRAM policy and template wiring/documentation; 452 passing earlier on 2026-12-31 after adding eight hosted staging database bootstrap procedure tests in `tools/hosted-staging-bootstrap.test.mjs`: argument/port/path validation, non-root and artifact-drift refusal, credential-file contract, prepare on absent/existing marked targets, verify success and wrong-marker/history refusals, secret-free output/environment checks and pg_hba/shell-syntax assertions; 444 passing at the W6/pre-purchase snapshot (remote Foundation run `52906268019` at `77e6854` on 2026-12-31 and local 2026-12-31, adding two W6 bootstrap alerting tool tests in `tools/observability.test.mjs` for rule expressions and loopback Alertmanager routing, plus seven pre-purchase staging tool tests: five staging-evidence-scan tests for arguments, credential-file contract, chunk-boundary search, recursive symlink-skipping scan and value-free CLI output, plus two staging deploy-asset template assertions); 435 passing on 2026-12-30, adding seven staging-bootstrap tool tests for arguments, database allowlist, target classification, history, output parsing, artifact receipt and sanitized packaged environment; previous 428 passing on 2026-12-24, adding six PITR validation tool tests and nine deployment-template tests; prior 413 passing adding seven ADR-0006 spike tool tests: database selection, target classification, memory guard, output parsing, evidence validation accept/refuse and secret redaction; rerun 2026-12-22 under Node 24.24.0 / npm 11.21.3 after `npm ci --ignore-scripts`; local 2026-12-21, adding eleven Level C P2 trust-anchor validator tests; 395 before that, adding twelve Level C P3 release-signing tool tests; 383 before that on 2026-12-18, adding thirteen test-only Level C slice-0 record-validator and inert-fixture tests; 370 on 2026-12-17 after the thirty-three Level C catalogue-validator, inert-fixture and conformance tests; 337 on 2026-12-16 after the twelve bounded copy-mode refusal/helper tests; 314 on 2026-12-12 and 2026-12-11; 308 before the H08 writer, 238 on 2026-12-08, 237 after the extraction-platform fix, 235 after the supervision and download-bound step, 229 after the coverage step, 220 after the download hardening, 211 after the same-day stop helper, 204 on 2026-12-07 including corrected integrity and backup paths) | `npm test` |
| Documentation validation | 0 errors, 138 documents, 1959 links, 13 diagrams | `npm run check:docs` |
| Isolated qualifications | L04 36 checks, L05 47 checks, L06 19 checks; re-executed on the fixed copy `authority_pro_copy_rehearsal` 2026-12-16 (G3: L04 36, L05 47, L06 19, L07 eleven journeys and verify, L08 252 HTTP subchecks with `acceptance=false`, lifecycle/reset/sessions, retention and integrity anchor/verify MATCH); main database unchanged at V1 and protected containers unchanged | `npm run audit:l04`, `identity:l05`, `inventory:l06`, copy modes, `environment:verify` |
| ADR-0006 spike (test-scoped, owner-gated, local only) | Option 1 (Spring Modulith 2.1.3 JDBC registry with spike-only `tenant_id`/RLS adapter): PASS rows 1–5, 11, 12; FAIL rows 6–10; option 2 (spike-owned explicit outbox): PASS all 12 rows (run `f89ac7af-7edf-4f48-892b-7214af01c209`, 2026-12-24); disposable `authority_pro_ld_spike` created and dropped by the guarded tool, main database unchanged at V1, other databases and protected containers unchanged | `npm run spike:adr0006` (test-scoped evidence only; not acceptance) |
| Browser journeys (eleven, L08 item 13) | 11 passing in Chromium (Playwright 1.65.1) against the disposable `authority_pro_l07_ui_test` database on 2026-12-11 (`L07_UI_JOURNEYS_OK journeys=11`, 0 skipped/unexpected/flaky), every journey annotated by a DOM digest; re-executed on the fixed copy 2026-12-16 in G3 (`L07_UI_JOURNEYS_OK journeys=11 database=authority_pro_copy_rehearsal`); earlier two-journey runs on 2026-12-01 and 2026-12-03 remain recorded above; main and other databases unchanged, protected containers unchanged | `node tools/l07-ui.mjs run` (owner-gated, local) |

The backend numbers replace earlier counts of 65/4 (L02) and 151/7 (L06) still present
in some documents; the drift is recorded in the
[documentation drift report](DOCUMENTATION-DRIFT-REPORT.md).

### Verification provenance — audit session 2026-12-04

- Remote follow-up 2026-12-05: `gh run watch 47509419764 --repo ogive98/authority-pro
  --exit-status` confirmed run 47509419764 at `058bedd` green across all five jobs.
  That revision carries the local H01/H03–H07 corrections and the reconciled
  documents; the backend job ran 257 unit/architecture/contract and 8 packaged tests.
- Inspected committed HEAD: `7e93b02a325a5031e504fab1a30e547f28625cb5`.
  `gh run watch 47289429609 --repo ogive98/authority-pro --exit-status` and run/job
  details confirm all five jobs successful for that exact revision. Backend logs
  report 245 unit/architecture/contract and 8 packaged cases, zero failures/skips.
  The backend was not rebuilt locally during this audit; earlier local clean-verify
  claims above are historical results, not a fresh run here.
- Local `npm test`: baseline 174, then 178 passing after backup safety regressions;
  `node --test tools/backup-run.test.mjs`: 22 passing. The initial new-test run
  failed because the new export did not yet exist; it was not a demonstrated
  four-case behavioral failure. Assertions subsequently pass against the fix.
- Local frontend `npm run lint`, `npm run format:check`, `npm run test:coverage`
  pass; 113 tests, 16 files, coverage 88.01/82.28/89.72/90.55. No frontend source
  changed and no browser or dev server was started by this audit.
- Follow-up local correction — 2026-12-05: `CappedSessionRepositoryTest` adds five
  absolute-lifetime cases (past, exact boundary, recent activity, missing session and
  creation time). The latest official clean verify with portable Temurin 21.0.13+9 passed
  251 unit/architecture/contract (including the later capability-type fixture) and 8
  packaged tests, coverage met and Spotless clean. No
  JDBC/filter route matrix, browser, database or remote CI run was performed; the last
  remote run at `7e93b02` remains 245 + 8 and does not include this local change.
- Source review E2 confirms R-018–R-025 in the risk register. Rotation/date repairs
  have E3 synthetic-file evidence only; the session-lifetime lookup now has local unit
  evidence and retention purge/proof has local structural evidence, while PostgreSQL
  fault proof, manifest authenticity, all-route JDBC expiry and nonempty-provider lifecycle
  remain open.
- Database-scoped commands now include executed qualification runs: retention purges
  (2026-12-03), and on 2026-12-07 at `4761450` an integrity anchor/verify, tamper and
  refusal checks and a demo backup/restore, all on the disposable
  `authority_pro_l07_ui_test`. On 2026-12-07 at `879b459` the first main-source
  backup created and verified a V1 archive by read-only dump; the main database
  remains V1 and unmodified. The sealed pair was copied hash-equal to the
  external drive `D:\AUTHORITY-BACKUPS` and restored from that copy four times
  (312, 223, 252, 333 ms; evidence `5607661c`, `9fe6f12e`, `f9862dd5`,
  `a48e215c`), still on the same host. The sealed off-site envelope then
  reproduced the passphrase and restored the copy in 393 ms (`ade0ac6f`), the
  first escrow recovery test.
  Historical ignored evidence is readable but not an independently authenticated
  ledger; artifact digests are not always accompanied by execution commit IDs.
  Remote CI at HEAD does not qualify the subsequent uncommitted local edits.

## 4. What is explicitly not proven

- Load-level/cross-region rate limiting and account-level locking. V6 persists the
  bounded per-source throttle and two-instance counter sharing is tested.
- Account disablement now purges stored sessions, but only through the guarded
  `disable-local`/`enable-local` command on the disposable database; password reset
  works only through the guarded `reset-local` command; global session revocation
  works only through the guarded `revoke-sessions-local` command; no administrative HTTP
  surface, remote run of the new mode or production execution exists.
- Production cookie flags and HTTPS enforcement are proven only at slice level; there
  is no launcher mode or TLS/proxy rehearsal, and the Angular-document CSP has been
  loaded only on the local test server (plain HTTP, 2026-12-01).
- Audit retention activation beyond owner-gated qualification databases, and
  tamper-evidence anchor/verify beyond the disposable database, main scope or
  trusted reference custody. Qualification purges (including orphan rows) and
  metadata rejection tests exist, and anchor/verify with tamper detection ran end to
  end on 2026-12-07; the transactional purge/proof fault injection is still
  structural-tested only and plaintext reference files are unauthenticated.
- Backup restore beyond local same-host restores: the first main archive
  (2026-12-07 at `879b459`) has a hash-equal copy on an external drive and was
  restored from that copy five times, but no host-loss rehearsal (protocol
  prepared in the off-site plan; H09 execution deferred by the owner 2026-12-12 and formally re-scoped 2026-12-16, closure brief D1 option B),
  point-in-time recovery, real-volume timing or
  verified operational RPO/RTO exists; the escrow is sealed off-site and its
  first recovery test passed (ADR-0028).
- Copy-rehearsal qualification is local and skeleton-only: restore and
  migration on the fixed copy and the bounded suite (G1–G3, 2026-12-16) ran
  on the empty V1 skeleton copy with replay fixtures, not on main or real
  volume; the copy is retained at V10, no rollback was executed, and the timed
  rollback plan G4 exists only as a documentation version 1 (no timed rollback
  record or real-volume timing). On 2026-12-17 the owner approved the bounded
  closure record and the Level B design package 00–05 as design baseline only
  in the closure decision brief §6.1; the identifier-length spike was then
  measured as a local read-only single pass (7/7 illustrative IDs fit
  3–128 and both patterns) and followed by design-only owner decisions
  (tightened catalogue pattern, variable-segment budget ≤ 115, namespaces
  separate; in-memory projection only, internal read-only query port, startup
  scan only), and later the assembler placement decision (03 §6.4, design
  only): option A, inside the existing runtime root adjacent to the L06
  catalogue assembler, compiled declaration resources at startup, no new root,
  edge, named export or manifest field; the remaining read-model open
  questions stay open at that point (later decided design-only, see below). Later on 2026-12-17, under a separate explicit owner go naming
  Level C, the test-only fail-closed catalogue validator, the eight inert
  fixtures and the twelve register §11 conformance tests were delivered under
  `tools/` only and pass locally (`npm test` 370/370, `npm run check:docs`
  green; F-01/F-02 PASS, F-03–F-08 REJECT with the expected codes; manifest
  `0.1.0` schema SHA-256 unchanged). Later still on 2026-12-17, under the
  owner-delegated next batch of recommended design decisions (design only),
  recorded: the availability composition boundary (03 §6.5), the twelfth
  failure code `AUTHORIZATION_DENIED` (03 §4, exercised on the test-only
  reference evaluator), the compatibility tuple record format and deprecation
  window with migration-plan record (04 §4.1–§4.2), the component-type wording
  correction to twenty-three (01 §6), the **Level B exit at design level only**
  (00 §3), and the Level C contract design in
  `docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` (eight
  contracts, all `À CONCEVOIR`, Level C not started in code). ADR-0035
  (accepted, design only) records that baseline, the UI contribution shape on
  the frozen manifest `ui.contributions[]` entry and a Level C implementation
  plan sketch (slices 0–4, proposal only, not authorized). No runtime
  validator, schema file, projection, assembler, endpoint, storage, registry
  code, migration or database action exists; none of these records authorizes
  code or execution; remote CI stayed billing-blocked on 2026-12-17. On
  2026-12-18, under an explicit owner go naming slice 0 only, the test-only
  Level C record tooling was delivered under `tools/` only:
  `tools/level-c-records-validator.mjs` (import-free, fail-closed validators
  for tuple records, tuple-list conflict, migration plans, lifecycle
  transitions, UI contributions and package records; `{ ok, errors }`, 64 KiB
  cap, prohibited-content scan), `tools/level-c-slice0-fixtures.mjs` (35
  frozen inert fixtures, data only) and `tools/level-c-slice0.test.mjs`
  (thirteen tests, including a drift guard against the frozen manifest schema
  `uiContribution` entry and an application-code isolation scan); `npm test`
  passes 383/383 locally, manifest `0.1.0` schema SHA-256 unchanged, no
  runtime code, schema file, migration or new dependency; slices 1–4 remain
  not authorized.
- Level C slice 1, executed 2026-12-18 under a separate explicit owner go
  naming slice 1 only: bounded runtime catalogue-record validation and
  capability registration inside the existing `runtime` root
  (`CatalogueRecordValidator`, `CapabilityRegistry`,
  `CapabilityRegistryAssembler`, `ClasspathCapabilityRegistryLoader`,
  `CapabilityRegistryConfiguration`); startup scan of
  `classpath*:authority-pro/catalogue-records/*.json` (empty and healthy in the
  packaged artefact, no record resource exists); states
  `DECLARED -> VALIDATED -> REGISTERED`; duplicates fail closed
  (`CAPABILITY_AMBIGUOUS`, plus `OWNERSHIP_CONFLICT`), undeclared permissions
  fail closed (`PERMISSION_UNDECLARED`); UI contributions from frozen
  manifests validated and projected; a registered entry never grants.
  Local `check:backend` 307 unit/architecture/contract at that slice and 8
  packaged tests (24 new), Spotless, JaCoCo and architecture tests green;
  manifest `0.1.0` schema SHA-256 unchanged; no new root, edge, named export,
  manifest field, HTTP surface, health indicator, schema file, migration or
  dependency; local validation only (remote CI billing-blocked on 2026-12-18);
  slices 2–4 remained not authorized at that point.
- Level C slice 2, executed 2026-12-18 under a separate explicit owner go
  naming slice 2 and confirming the seven slice 2 design decisions: read-only
  exact-only dependency resolution (`DependencyResolver`: Kahn order with
  lexicographic tie-break, `DEPENDENCY_CYCLE` via strongly connected
  components, degraded optional facts, sorted diagnostics), closed-table
  lifecycle-plan evaluation (`LifecyclePlanEvaluator`: nine states, shape
  codes, registered-state agreement, guards checked for presence only) and
  internal read-only query port (`CapabilityReadModel`: resolve/explain/list
  over seven logical views, `executable` always `false`, missing owner inputs
  `AUTHORIZATION_DENIED` and `ENTITLEMENT_MISSING`, undeclared views
  `VIEW_SOURCE_UNDECLARED`) wired as `@Bean capabilityReadModel` inside the
  existing `runtime` root; validated dependency facts and `declaredId`
  retained without changing validation. Local `check:backend` 327
  unit/architecture/contract and 8 packaged tests (20 new: 8 dependency
  resolver, 6 lifecycle evaluator, 6 read model), Spotless, JaCoCo and
  architecture tests green; manifest `0.1.0` schema SHA-256 unchanged; no new
  root, edge, named export, manifest field, HTTP surface, health indicator,
  schema file, migration, dependency or packaged catalogue record resource; no
  solver, no activation, no grant; local validation only (remote CI
  billing-blocked on 2026-12-18); slices 3–4 remain not authorized and Level C
  is not exited.
- Level C slice 3, executed 2026-12-19 under a separate explicit owner go
  naming slice 3 and confirming the slice 3 design decisions: read-only
  exact-only version compatibility evaluation over caller-supplied `04` §4.1
  tuple facts (`CompatibilityEvaluator`: six closed states,
  `COMPATIBILITY_UNTESTED` with no seventh state, `CONTRACT_INCOMPATIBLE` on
  conflicting outcomes, `INVALID_RECORD` on malformed input, deterministic and
  non-mutating) and pure technical package validation over already-assembled
  package facts (`TechnicalPackageValidator`: `PASS` with an empty code list
  only when metadata is valid, otherwise `REJECT` with bounded sorted codes;
  reuses `CapabilityRegistry`, `ModuleCatalogue` and `DependencyResolver`;
  presence-only `PROVENANCE_MISSING`; prohibited-content and size guards;
  claimed-outcome consistency with `OUTCOME_CODE_CONFLICT`/`CODE_REQUIRED`),
  both inside the existing `runtime` root. Local `check:backend` 338
  unit/architecture/contract and 8 packaged tests (11 new: 5 compatibility
  evaluator, 6 package validator), Spotless, JaCoCo and architecture tests
  green; manifest `0.1.0` schema SHA-256 unchanged; no new root, edge, named
  export, manifest field, HTTP surface, health indicator, schema file,
  migration, dependency or packaged catalogue record resource; no Spring bean,
  startup scan, classpath tuple loader, Maven plugin or CI wiring; no
  `CapabilityReadModel` change and no compatibility view; evaluation never
  returns `executable: true`; local validation only (remote CI billing-blocked
  on 2026-12-19); Level C is not exited.
- Level C slice 4, executed 2026-12-19 under a separate explicit owner go
  naming slice 4 and its ephemeral in-memory test keys: pure read-only
  provenance verification over caller-supplied facts (`ProvenanceVerifier`:
  re-runs `TechnicalPackageValidator` and never accepts a claimed `PASS`;
  derived domain-separated statement payload; subject and observed artefact
  digest binding; exactly one caller-supplied trust anchor with a recomputed
  key id; one detached Ed25519 signature through the JDK; matching owner
  approval fact for `approved-module-package`; `VERIFIED` with an empty code
  list or `UNTRUSTED` with bounded sorted codes), inside the existing
  `runtime` root. Local `check:backend` 354 unit/architecture/contract and 8
  packaged tests (16 new provenance-verifier tests, key pairs generated in JVM
  memory and never written to disk), Spotless, JaCoCo and architecture tests
  green; manifest `0.1.0` schema SHA-256 unchanged; no new root, edge, named
  export, manifest field, HTTP surface, health indicator, schema file,
  migration, dependency or packaged catalogue record resource; no Spring bean,
  startup scan, loader, Maven plugin or CI wiring; no change to the slices 1–3
  classes. It proves verification logic only: no trust anchor is shipped, no
  real key, signing tool or signed artefact exists, no real package or release
  was verified and registration is gated on no verification result; local
    validation only (remote CI billing-blocked on 2026-12-19); Level C is not
  exited.
- Level C slices 1–4 audit repair, executed 2026-12-19 on the owner
  instruction to audit everything and repair it: nine bounded defects of the
  executed slice classes fixed (claimed `REJECT` codes copied only when they
  match the bounded uppercase grammar; catalogue-id length checked before any
  regex; same-name classpath resources keyed by URL so none hides another;
  null-tolerant immutable copies in the public records with null elements
  rejected by a bounded code; compatibility tuples validated by the package
  validator; oversized reference lists rejected with `SIZE_LIMIT_EXCEEDED`
  alone; Unicode-space trimming aligned with the test-only JS reference;
  iterative strongly connected components plus self-dependency detection;
  strict three-part version grammar without leading zeros; null-safe
  provenance subject digest) and nine tests added, inside the existing
  `runtime` root. Local `check:backend` 363 unit/architecture/contract and 8
  packaged tests (354 before the repair), Spotless, JaCoCo and architecture
  tests green; manifest `0.1.0` schema SHA-256 unchanged; two test-only
  fixture resources added under `backend/src/test/resources/authority-pro/`;
  no new scope, root, edge, named export, manifest field, HTTP surface, health
  indicator, schema file, migration, dependency, packaged resource, Spring
  bean, startup scan, wiring, key or anchor; validation is local only (remote
  CI billing-blocked on 2026-12-19); Level C is not exited.
- Level C P8 build-wired package validation contract test, executed 2026-12-21
  under a separate explicit owner go naming P8 only: `CompiledPackageContractTest`
  in the existing backend test phase assembles `PackageFacts` for each of the
  five compiled first-party modules (`access`, `audit`, `identity`, `runtime`,
  `tenancy`) from the compiled manifests and the packaged catalogue record scan
  (available, empty), with no packaged compatibility tuple source and a blank
  provenance reference, and asserts that `TechnicalPackageValidator` returns
  `REJECT` with exactly `PROVENANCE_MISSING` alone for every module and the
  package id echoed. Test-only: no package record file or resource, production
  code, workflow change, Maven plugin, dependency, startup scan, wiring, key
  or anchor; provenance stays unverified and unenforced; local `check:backend`
  364 unit/architecture/contract and 8 packaged tests (363 before P8), Spotless,
  JaCoCo and architecture tests green; validation is local only (remote CI
  billing-blocked on 2026-12-21); P1–P7, P9 and P10 remain not authorized and
  Level C is not exited.
- Level C P9 compatibility tuple loader, executed 2026-12-21 under a separate
  explicit owner go naming P9 only: `CompatibilityTupleRecordValidator` (mirror
  of the reference tuple dialect `authority-compatibility-tuple` `0.1.0`),
  `CompatibilityTupleAssembler` (per-record bounded codes, conflicting outcomes
  for the same combination rejected fail-closed with `CONTRACT_INCOMPATIBLE`
  and no winner, ceiling 4096 accepted tuples with `TUPLE_LIMIT_EXCEEDED`),
  `CompatibilityTupleRegistry`, startup scan `ClasspathCompatibilityTupleLoader`
  of `classpath*:authority-pro/compatibility-tuples/*.json` wired as `@Bean
  compatibilityTupleRegistry` in `CapabilityRegistryConfiguration`, and the
  drift guard test against `tools/level-c-records-validator.mjs`. No tuple
  resource is packaged, so the packaged scan is available and empty and every
  query stays `COMPATIBILITY_UNTESTED`. No schema file, HTTP surface, health
  indicator, cache, storage, grant, `CapabilityReadModel` change or
  compatibility view, new root, edge, named export, manifest field, migration,
  dependency, packaged resource, workflow change, Maven plugin, CI wiring, key
  or anchor; local `check:backend` 385 unit/architecture/contract and 8
  packaged tests (364 before P9; 21 new), Spotless, JaCoCo and architecture
  tests green; validation is local only (remote CI billing-blocked on
  2026-12-21); P1–P7 and P10 remain not authorized and Level C is not exited.
- Level C P10 inert UI contribution projection without any loader, executed
  2026-12-21 under a separate explicit owner go naming P10 only:
  `InventoryController` also reads the startup `CapabilityRegistry` and
  exposes registered contributions as `uiContributions` (`id`, `kind`,
  `routeKey`, `permission`, `moduleId`; no digest, no URL) on the existing
  protected `GET /api/v1/platform/inventory` response — the API contract
  change named by the P10 go — and fails closed with the existing
  `INVENTORY_UNAVAILABLE` 503 problem when the registry is unavailable, never
  serving a partial payload. The Angular frontend keeps its statically
  compiled routes (no loader, ADR-0008) and resolves contributions only
  through a closed compiled key-to-route table (`core/ui/ui-contributions.ts`)
  mapping `overview`, `inventory`, `audit`, `tenants` and `preferences` to
  their compiled paths: a navigation contribution with a known key and a
  granted permission renders its compiled entry, an entry whose permission is
  absent is hidden, any other key is ignored and reported (`console.warn` plus
  the `Shell.ignoredRouteKeys` signal) and never becomes a route;
  `InventoryService.ensureLoaded` loads the inventory once per active scope
  for the shell, the overview uses it and the inventory page keeps its
  explicit refresh. With the five manifests declaring empty contributions the
  navigation is unchanged; no manifest content changed, no route guard or
  backend authorization changed. Decisions taken owner-delegated on 2026-12-21:
  field name `uiContributions` on the existing response; minimal projection
  without digest; fail-closed 503 when the registry is unavailable; the five
  route keys above; unknown keys reported through `console.warn` and the shell
  signal. No new HTTP endpoint, health indicator, schema file, migration,
  dependency, packaged resource, manifest field, route, loader, script/DSL
  execution or grant; the OpenAPI payload schema documents the new field;
  local `check:backend` 387 unit/architecture/contract and 8 packaged tests
  (385 before P10; 2 new `InventoryControllerTest` cases), Spotless, JaCoCo and
  architecture tests green; frontend 124 unit tests across 17 files, ESLint and
  Prettier green; validation is local only (remote CI billing-blocked on
  2026-12-21); P1–P7 remain not authorized and Level C is not exited.
- Level C P3 offline release signing tool with public-vector drift guard,
  executed 2026-12-21 under a separate explicit owner go naming P3 only:
  `tools/release-provenance-sign.mjs`, import-free (Node built-ins through
  `process.getBuiltinModule`, no dependency), invoked offline as `node
  tools/release-provenance-sign.mjs sign --request <abs> --private-key <abs>
  --out-dir <abs>`, reproduces the slice 4 decision 4 derived statement
  encoding (domains `authority-pro/level-c/provenance-statement/0.1.0` and
  `authority-pro/level-c/package-subject/0.1.0`, length-prefixed fields,
  sorted reference lists, `sha256:` subject digest, eleven statement fields
  in verifier order). The request file is a closed six-field record
  (`packageFacts` with the eight package fact fields, `trustLevel`,
  `artefactDigest`, `releaseEvidenceRef`, optional `ownerApprovalRef` required
  for `approved-module-package`, `issuedAt` canonical UTC seconds not in the
  future); `statementVersion` `0.1.0`, `statementRef` = `provenanceRef`,
  `subjectDigest` and `keyId` (SHA-256 hex of the SPKI DER public key) are
  derived, never taken from the request. The private key is Ed25519 only,
  read from an operator-supplied absolute path outside the repository
  (regular file, not a symbolic link, bounded 16 KiB); the tool refuses when
  `CI` is set (`CI_SIGNING_REFUSED`), refuses malformed, unknown, incomplete,
  prohibited-content or oversized input with bounded codes, never prints or
  logs key or signature material (stdout one bounded
  `RELEASE_PROVENANCE_SIGNED packageId=... keyId=... trustLevel=...
  statement=<path> signature=<path>` line, stderr `RELEASE_PROVENANCE_REFUSED
  <bounded code>`, exit 2), and writes `provenance-statement.json` and
  `provenance-signature.json` (`algorithm` `Ed25519`, base64 `value`) as
  release evidence files outside the package into an existing absolute output
  directory with exclusive creation and no overwrite (`OUTPUT_EXISTS`).
  Drift guard: committed public verification vectors under
  `backend/src/test/resources/authority-pro/release-provenance-vectors/`
  (`platform-first-party.json`, `approved-module-package.json`), holding
  public material, signature, package facts, anchor and approval only and
  produced with discarded ephemeral keys generated in memory and never
  stored, verify `VERIFIED` under the Java `ProvenanceVerifier`
  (deterministically on repeat), a tampered statement yields `UNTRUSTED` with
  `SIGNATURE_INVALID`, and the tool domains, version, trust levels, field
  lists and prohibited markers are compared to the Java verifier source.
  Decisions taken owner-delegated on 2026-12-21: CLI `sign` with three
  absolute path flags; closed request field set with derived statement
  identity fields; witness file names `provenance-statement.json` and
  `provenance-signature.json`; public verification vectors shipped as backend
  test resources only, never packaged. No real key, anchor, signature or
  signed artefact, no key ceremony, no anchor file, no release gate, no
  enforcement, no CI signing, no production code, endpoint, health indicator,
  schema file, manifest change, migration, dependency, packaged resource,
  workflow change, Maven plugin or CI wiring; `tools/release-provenance-sign.test.mjs`
  (12 new tool tests) and `ReleaseProvenanceSigningDriftGuardTest` (4 new
  backend tests); local tool suite 395/395 (383 before P3), local
  `check:backend` 391 unit/architecture/contract and 8 packaged tests (387
  before P3), Spotless, JaCoCo and architecture tests green; validation is
  local only (remote CI billing-blocked on 2026-12-21); P1, P2 and P4–P7
  remain not authorized and Level C is not exited.
- Level C P2 platform trust anchor file and offline anchor validator,
  executed 2026-12-21 under a separate explicit owner go naming P2 only and
  no key ceremony: `release/trust-anchors.json` at the repository root
  (reviewed, git-tracked, outside every package, not a runtime resource),
  committed with `trustAnchorsVersion` `0.1.0` and an empty `anchors` list;
  `tools/release-trust-anchors.mjs`, import-free and read-only, invoked
  offline as `node tools/release-trust-anchors.mjs validate [--file <abs>]`,
  validating a closed two-field document and closed seven-field `TrustAnchor`
  entries (Ed25519 only, one trust level per anchor, status `active` or
  `revoked`, keyId lower hex SHA-256 recomputed from the canonical base64
  SPKI DER key, canonical UTC-second windows, unique keyIds, continuous
  per-level rotation windows, `notAfter` not before `notBefore`, prohibited
  markers and size ceilings, absolute regular file inside the repository
  bounded 64 KiB) with bounded codes and one bounded
  `RELEASE_TRUST_ANCHORS_VALID version=... anchors=N active=A revoked=R
  file=<abs>` line (stderr `RELEASE_TRUST_ANCHORS_REFUSED <bounded code>`,
  exit 2). Revocation is a reviewed commit setting `status: revoked`; no
  configuration property, environment variable, endpoint or runtime input
  adds an anchor; nothing reads the file at startup. Drift guard: test-only
  public anchor fixtures under
  `backend/src/test/resources/authority-pro/trust-anchor-fixtures/` reusing
  the P3 public keys verify both P3 vectors `VERIFIED` under the Java
  `ProvenanceVerifier`, a revoked fixture yields `TRUST_ANCHOR_REVOKED`, a
  late-window fixture yields `TRUST_ANCHOR_OUT_OF_WINDOW`, four invalid
  fixtures yield `TRUST_ANCHOR_INVALID`, the platform file is checked empty
  and absent from runtime resources, and the tool vocabulary, trust levels,
  statuses, shared codes, prohibited markers and anchor fields are compared
  to the Java verifier source. Decisions taken owner-delegated on 2026-12-21:
  file path `release/trust-anchors.json`; closed fields
  `trustAnchorsVersion` and `anchors`; anchor entry shape equal to the Java
  `TrustAnchor` record; duplicate keyIds refused in the canonical file;
  continuous per-level rotation windows (`ROTATION_GAP`); public anchor
  fixtures shipped as backend test resources only. No real key, anchor,
  signature or signed artefact, no key ceremony, no private key handling, no
  release gate, no runtime or startup wiring, no enforcement, no production
  code, endpoint, health indicator, schema file, manifest change, migration,
  dependency, packaged resource, workflow change, Maven plugin or CI wiring;
  `tools/release-trust-anchors.test.mjs` (11 new tool tests) and
  `ReleaseTrustAnchorsDriftGuardTest` (6 new backend tests); local tool suite
  406/406 (395 before P2), local `check:backend` 397
  unit/architecture/contract and 8 packaged tests (391 before P2), Spotless,
  JaCoCo and architecture tests green; validation is local only (remote CI
  billing-blocked on 2026-12-21); P1 and P4–P7 remain not authorized and
  Level C is not exited.
- Level C P4, P5, P1 and P6 owner-run release verification gate, with P7
  reaffirmed not admitted, executed 2026-12-21 under one explicit owner go
  chaining P1–P7 in the dependency order P4, P5, P1, P6, P7:
  `com.authoritypro.release.ReleaseVerificationGate` in the backend main
  sources, root-level package outside `com.authoritypro.platform`, plain
  `main` without Spring (no bean, no startup scan, no Spring context, no
  property, no environment variable, no bypass, no report-only mode),
  read-only, launched with the built artefact on its classpath
  (`java -Dloader.main=com.authoritypro.release.ReleaseVerificationGate -cp
  <built jar> org.springframework.boot.loader.launch.PropertiesLauncher
  --repository <abs> --request <abs>`; CLI accepts only `--repository` and
  `--request`, exactly four arguments). The artefact digest is the SHA-256 of
  the built artefact file bytes, streamed by the gate within a 512 MiB bound
  and never taken from the artefact, a descriptor or the statement. One closed
  request record (`requestVersion` `0.1.0`, the eight-field `packageFacts`,
  absolute regular `artefactFile`, `statementFile` and `signatureFile` paths
  read as strict JSON, canonical UTC-second `evaluatedAt`); the gate loads the
  compiled module catalogue and available registry scan from the artefact on
  its classpath and hands the caller-supplied facts to the single Java
  `ProvenanceVerifier`; supporting readers `ReleaseAnchorFile` (the P2 anchor
  rules including continuous rotation windows `ROTATION_GAP`),
  `ReleaseApprovalRecords` (git-tracked `release/approvals/` directory
  committed with `.gitkeep`, one immutable closed five-field JSON record per
  `approvalRef`: `approvalRef`, `packageId`, `moduleVersion`, `subjectDigest`,
  `approvedAt`; at most 256 records, 16 KiB per file, `APPROVAL_DUPLICATE` and
  `APPROVAL_INVALID`; withdrawal is a reviewed commit removing the record;
  never inside the approved package, never a grant, nothing written at
  runtime so ADR-0006 is not engaged) and `ReleaseLedger` (git-tracked
  `release/release-ledger.json`, closed fields `releaseLedgerVersion` `0.1.0`
  and `entries` of `packageId`, `moduleVersion`, `subjectDigest`, at most 256
  entries, unique package ids, committed empty, updated by a reviewed commit
  after a release; fail-closed `LEDGER_MISSING`, `LEDGER_INVALID_JSON`,
  `LEDGER_INVALID`, `LEDGER_VERSION_UNSUPPORTED`). Rollback detection: against
  the ledger entry of the statement's package id, a lower module version or
  the same version with another subject digest is refused with the new
  bounded code `PROVENANCE_ROLLBACK`, declared on `ProvenanceVerifier` beside
  the slice 4 closed code set; numeric version ordering is used for this check
  only and never for dependency resolution, and the pure verifier reads no
  ledger. Admission only when the verifier returns `VERIFIED` with no code and
  no rollback code applies: stdout `RELEASE_ADMITTED packageId=...
  trustLevel=... keyId=... artefactDigest=sha256:...`, exit 0; any refusal
  prints `RELEASE_REFUSED codes=<sorted bounded codes, CSV>` on stderr, exit
  2, and invalid arguments or unreadable or malformed request, statement,
  signature, anchor, approval or ledger files print `RELEASE_REFUSED <bounded
  code>` on stderr, exit 2. The §8 words "not registered" are amended for the
  single compiled deployable to "not admitted into a releasable artefact",
  recorded in ADR-0035 §4 under the explicit owner go of 2026-12-21 naming
  P1: enforcement point is the owner-run release verification gate outside the
  application runtime path; no startup registration gate exists and nothing
  changes in the application path; revisited only if separately delivered
  packages are ever admitted (Level H). An admission never means safe,
  registered, installed, activated, authorized, entitled or executable. P7 is
  reaffirmed not admitted: `TRUST_LEVEL_NOT_ADMITTED` stays the only answer, no
  third trust level, anchor class, upload, marketplace or installer is
  designed and nothing is implemented; the subject stays Level H and reopens
  only by a new ADR. Tests: `ReleaseVerificationGateTest` (8 new backend
  tests, ephemeral test key pair and temporary repository only, package
  `com.authoritypro.registry`) covering admission with the digest observed
  from bytes and an exact `RELEASE_ADMITTED` line, refusal
  `ARTEFACT_DIGEST_MISMATCH` after the artefact bytes change, the
  `approved-module-package` approval chain `OWNER_APPROVAL_MISSING` → admitted
  → `OWNER_APPROVAL_MISMATCH` → withdrawn `OWNER_APPROVAL_MISSING`, invalid
  anchor files `ANCHORS_VERSION_UNSUPPORTED` / `ROTATION_GAP` /
  `UNKNOWN_FIELD`, ledger `PROVENANCE_ROLLBACK` downgrade and changed digest
  with forward version admitted, `LEDGER_MISSING` and `LEDGER_INVALID_JSON`,
  CLI exit codes and bounded output without public-key material, and
  vocabulary drift against the Java verifier and
  `tools/release-trust-anchors.mjs` with gate package outside
  `com.authoritypro.platform` and no-bypass source checks. Decisions taken
  owner-delegated on 2026-12-21: gate package `com.authoritypro.release`
  outside the five roots; request record shape and bounded codes; approvals
  directory `release/approvals/`; ledger path `release/release-ledger.json`
  committed empty; rollback code name `PROVENANCE_ROLLBACK`; fail-closed
  reading when the ledger file is missing or invalid. No real key, anchor,
  signature or signed artefact, no key ceremony, no private key handling, no
  startup registration gate, no runtime enforcement or writing, no production
  runtime wiring, no endpoint, health indicator, schema file, manifest change,
  migration, dependency, packaged resource, workflow change, Maven plugin or
  CI wiring; the anchor file, the approvals directory and the ledger stay
  outside the packaged artefact; local tool suite 406/406 unchanged, local
  `check:backend` 405 unit/architecture/contract and 8 packaged tests (397
  before), Spotless, JaCoCo and architecture tests green; validation is local
  only (remote CI billing-blocked on 2026-12-21); all ten preparations P1–P10
  are executed or reaffirmed and Level C is not exited.
- Level C exit decision, recorded 2026-12-22 (documentation only, no new scope):
  option A of the prepared brief
  `docs/18-LEVEL-C-EXTENSIBILITY/01-LEVEL-C-EXIT-DECISION-BRIEF.md` — Level C
  is recorded as exited at bounded-implementation level with the named limits
  of the brief §3 (the eight blueprint §23 exit items met as dated bounded
  implementations, offline tools and test-only validation; every slice 0–4,
  the slice 1–4 audit repair and the ten post-sketch preparations P1–P10
  executed or reaffirmed). Named limits carried unchanged: the eight contracts
  stay `À CONCEVOIR` as full contracts; no real key, anchor, signature or
  signed artefact exists (anchor file `release/trust-anchors.json`, approvals
  directory `release/approvals/` and ledger `release/release-ledger.json`
  committed empty; no key ceremony; key custody stays open); no packaged
  catalogue record or compatibility tuple resource exists; the five frozen
  manifests carry empty `ui.contributions`; no build or CI wiring of package
  validation exists beyond the test-only P8 contract test; no startup
  registration gate exists; third-party packages are not admitted; nothing
  returns `executable: true`; validation is local only (remote CI
  billing-blocked, run `50984626379`); the gate has never admitted a real built
  artefact with real trust material. The exit authorizes no code, key, secret,
  ceremony, deployment, migration, manifest change or CI change and does not
  open Level D by itself. Documentation only: no test count changes; local
  documentation validation 0 errors.
- ADR-0006 durable publication mechanism — decision dossier, prepared
  2026-12-22 (documentation only, no selection): `docs/03-CORE/OUTBOX-DECISION-DOSSIER.md`
  restates the dated evidence (ADR-0006 PROPOSED requirements and spike gate,
  ADR-0031 approved boundary, outbox/inbox contract §2–§9, backend dependency
  and schema state: no `spring-modulith-events-*` adapter declared and
  `PackagedSkeletonIT` forbids it in the packaged artifact, no outbox/inbox
  code or table, main database at V1, runtime role `NOBYPASSRLS`), the gaps,
  the candidate mechanisms, the spike protocol outline and the owner options.
  No mechanism is selected, ADR-0006 stays PROPOSED, no spike is authorized
  and Level D is not opened. Documentation only: no test count changes.
- ADR-0006 durable publication mechanism — owner decision 2026-12-22 (option C,
  defer): recorded in ADR-0006, the dossier §4.3, the decision register, the
  outbox contract and CURRENT-STATE. ADR-0006 stays PROPOSED; no mechanism is
  selected, no spike is authorized or executed, no durable schema,
  dependency, worker, scheduler, service identity or code is added; Level D is
  not opened and the main database stays at V1. Documentation only: no test
  count changes. Remote verification: CI run 51066147621 at `da96ce0` passed
  all five jobs on 2026-12-22.
- Local environment upgrade, executed 2026-12-22 (owner-authorized bounded
  tranche): the dedicated `authority-pro-postgres` container was re-created on
  the pinned `postgres:16.16-alpine` image already present locally (no pull),
  preserving volumes, network, DPAPI credentials, `compose.env` and the
  environment id; state file updated; version assertions in
  `tools/local-environment.mjs` and `tools/local-data.mjs` moved from `160015`
  to `160016`. `npm run environment:start` ended `ENVIRONMENT_STARTED` with
  `postgres: 16.16`, 11 denied privilege checks, five protected containers
  unchanged (report `tmp/l03/verification.json`, 2026-12-22T11:38:41.854Z); the
  main database remains on Flyway V1 with its four empty technical tables
  (read-only counts 0/0/0/0) and no main migration was run; root tool suite
  406/406. Named limit at that point: local Node remained 24.19.0 (resolved by
  the Node toolchain upgrade recorded next). Remote verification: CI
  run 51052070837 at `bf1ab1e` passed all five jobs on 2026-12-22 (attempt 2,
  after a transient Maven download failure in the backend job).
- Local Node toolchain upgrade, executed 2026-12-22 (owner-elevated MSI,
  prepared by the agent): official `node-v24.24.0-x64.msi` (Node 24.24.0
  security release of 2026-12-07, npm 11.21.3, SHA-256
  `50f26ad6f4edf20c2e85800d344addc9c8173b174c2920cb926d4514282622c6`,
  Authenticode Valid, OpenJS Foundation) staged in `tmp/node-upgrade-20261222/`
  and installed by the owner in an elevated PowerShell window
  (`msiexec exit=0`); `node -v` v24.24.0 and `npm -v` 11.21.3 satisfy
  `engines.node >=24.24.0 <25`. Rerun under the new toolchain: root
  `npm ci --ignore-scripts` + `npm test` 406/406; `npm run check:docs` 0 errors
  (138 documents, 1959 links, 13 diagrams); frontend `npm ci --ignore-scripts`,
  lint, format:check, test:coverage (137 tests, 18 files; coverage unchanged
  92.55/84.64/99.53/94.46) and build green. No repository file changed. Remote
  verification: CI run 51061231633 at `78a9c09` passed all five jobs on
  2026-12-22.
- Dated status coherence annotations, 2026-12-22 (documentation only): dated
  notes on the deployment architecture, the Foundation 9.5 dependency map and
  the global blueprint status documents reflecting the executed 2026-12-22
  changes (pinned `postgres:16.16-alpine` image, server version `160016`,
  Node.js 24.24.0 / npm 11.21.3) and the ADR-0006 owner deferral (option C, no
  mechanism selected, no spike authorized, Level D not opened); the dated
  historical baselines are preserved. No test count changes; documentation
  validation 0 errors (138 documents, 1959 links, 13 diagrams). Remote
  verification: CI run 51262629279 at `06eb46d` passed all five jobs on
  2026-12-23.
- U-04 audit retention activation dossier, prepared 2026-12-23 (documentation
  only, no selection): `docs/15-FOUNDATION-9.5/phase-3/05-U04-AUDIT-RETENTION-ACTIVATION-DOSSIER.md`
  restates the dated retention evidence and the three open points
  (scheduling, broader activation, evidence retention) with four options and a
  proposed recommendation only (option A keep the bounded state now; option B
  manual cadence as the smallest documentation-only step; option C scheduled
  automation; option D main-database scope blocked upstream by ADR-0015 while
  main stays at V1). ADR-0018/0015/0022/0023/0024 unchanged; no code, schema,
  migration, scheduler, container, database or retention action. Remote
  verification: CI run 51268277669 at `1c85d36` passed all five jobs on
  2026-12-23.
- U-04 audit retention — owner-delegated decision 2026-12-23 (option A, keep
  the bounded state): recorded in the dossier section 4.1, the ADR-0018
  addendum, the decision register, the open-risks register and CURRENT-STATE.
  The 90-day window, the guarded one-shot tool delivered disabled, the target
  allowlist (four qualification databases and the marked copy only) and the
  main-database refusal stay unchanged; no scheduler, worker, service identity
  or new automatic execution is built, no target is added, and the evidence
  destination stays the in-database `audit.retention.executed` record plus the
  local gitignored file. Scheduling, broader activation and main-database
  scope stay deferred until the X-01 reopening or a deployment decision; any
  future option B, C or D requires a separate explicit owner go. Documentation
  only: no code, schema, migration, container, database, backup or retention
  action; no test count changes. Remote verification: CI run 51271244227 at
  `28e3b53` passed all five jobs on 2026-12-23.
- Dated U-04 status propagation annotations, 2026-12-23 (documentation only):
  the U-04 option A decision is propagated as dated additive notes onto the
  remaining live statements that still described activation and main scope as
  open (the T6 row of the current-state table, the audit engine row above, the
  Phase 0 audit owner-decisions list, the Phase 2 database ownership map's
  `27e9b14` observation, the R-019 row of the open-risks register and the
  decision register's decided/decisions rows). No code, schema, migration,
  container, database or retention action; no test count changes. Remote
  verification: CI run 51274729957 at `9be30e8` passed all five jobs on
  2026-12-23.
- X-01 revisit update, 2026-12-23 (documentation only, no reopening
  requested): the X-01 revisit brief §7 restates the five ADR-0015
  preconditions (restore drill; Flyway `validate` and checksum audit;
  migration on a copy followed by the full security suite; reviewed and timed
  rollback plan; owner-signed approval referencing the Phase 2 map) with their
  dated state — precondition 1 same-cluster/same-host restore evidence and the
  host-loss drill deferred under D1 option B; precondition 2 disposable
  evidence only, never against main; precondition 3 empty V1-skeleton copy
  only (G1–G3, 2026-12-16); precondition 4 unmet (plan version 1
  documentation only); precondition 5 absent for a main migration. No reopening
  is requested: ADR-0015 option B stays in force, the main database stays at
  V1. No code, schema, migration, container, database, backup, restore or drop
  action; no test count changes. Remote verification: CI run 51278347406 at
  `9d8e0a5` passed all five jobs on 2026-12-23.
- Dated coherence notes closing the U-04 and X-01 revisit lots, 2026-12-23
  (documentation only): dated additive notes, no rewrite of the original text,
  on the Phase 2 security threat model header and audit tampering/deletion row,
  the Phase 0 audit retention row and owner-decisions update (item 3 bounded by
  U-04 option A; item 1 unchanged in substance — X-01 revisit update, five
  ADR-0015 preconditions restated, no reopening requested), the decision
  register's O10 row and the ADR-0022 closing bullet. No code, schema,
  migration, container, database, backup, restore or drop action; no test count
  changes. Remote verification: CI run 51281517551 at `a7fcad1` passed all
  five jobs on 2026-12-23 (including the record of CI run 51278868271 at
  `46be721`).
- UI foundation lot, executed 2026-12-23 (frontend only, first real-code lot):
  three token layers in `frontend/src/styles.css` (primitives, semantic aliases
  with light-theme overrides only, component tokens with compact density and a
  reduced-motion duration), shared UI primitives root `frontend/src/app/ui/`,
  chart engine `chart-model.ts` and standalone SVG components `app-bar-chart`
  and `app-donut-chart` (no external dependency, visible text values,
  accessible labels, locale-formatted numbers, both themes, RTL-safe layout,
  empty state), overview charts wired only to the loaded inventory (owned
  resources and declared permissions per module) inside panels consuming the
  panel and control tokens, FR/EN/IT/AR keys added (Arabic draft). Local
  verification: `npm run lint`, `npm run format:check`, `npm run test:coverage`
  (150 tests across 21 files; 100% on `app/ui/charts`; overall 93.08% / 85.15%
  / 99.56% / 94.84%) and `npm run build` green; root `npm test` 406/406 and
  `npm run check:docs` 0 errors (138 documents, 1959 links, 13 diagrams).
  Named limits: no rendered screenshot in light, dark or Arabic RTL, no
  contrast or zoom measurement, no browser journey; UI constitution remains
  browser-untested and the Button, Input, Table, Tenant selector, Navigation,
  Dialog and Status contracts remain unimplemented. No backend, dependency,
  schema, migration, container or database change; the main database stays at
  V1; `frontend/package-lock.json` unchanged. Remote verification: CI run
  51290743032 at `cf60bea` passed all five jobs on 2026-12-23.
- Graphic constitution copied from legacy AUTHORITY, executed 2026-12-23
  (frontend only, owner instruction): the three token layers in
  `frontend/src/styles.css` now carry the legacy Premium Glass Graphite
  constitution (Graphite primitives, lime functional accent, cyan secondary,
  dark default in `:root`, light overrides in `:root[data-theme='light']` only,
  radii 12/16/22/36 px, type scale 11–26 px, motion 140/200/240 ms,
  compact/spacious table density, opaque glass defaults); Geist and Geist Mono
  variable WOFF2 copied unmodified to `frontend/public/fonts/` with their
  `NOTICE.txt`; chart series palette switched to the legacy five-role order
  (`SERIES_COUNT = 5`, `series-1..5`, model spec and donut CSS updated); login
  primary action on the lime accent pair, login radii on tokens, overview links
  on the accent, trace fonts on `--font-mono`, `index.html` theme-color
  `#0B0B0D`. The measured `--border-control` values are kept as a documented
  Authority Pro addition (AA non-text contrast). Sources read from the legacy
  AUTHORITY project only (`VISUAL-CONSTITUTION.md` 2026-12-21, `DESIGN-TOKENS.md`,
  `globals.css`, `fonts/`, `charts.tsx`). Local verification: `npm run lint`,
  `npm run format:check`, `npm run test:coverage` (150 tests across 21 files;
  100% on `app/ui/charts`; overall 93.08% / 85.15% / 99.56% / 94.84%) and
  `npm run build` green, both WOFF2 files and `NOTICE.txt` emitted under
  `dist/frontend/browser/fonts/`; root `npm test` 406/406 and
  `npm run check:docs` 0 errors. Named limits: no rendered screenshot or
  browser review in light, dark or Arabic RTL, no contrast measurement; the
  Button, Input, Table, Tenant selector, Navigation, Dialog and Status
  contracts remain unimplemented and the legacy glass blur recipes are not
  ported yet. No backend, dependency, schema, migration, container or database
  change; the main database stays at V1; `frontend/package-lock.json`
  unchanged. Remote verification: CI run 51301925940 at `8b4afb6` passed all
  five jobs on 2026-12-23.
- Socle audit pass, executed 2026-12-23 (frontend code and documentation
  only): `chart-model.ts` treats non-finite values as zero in `barLayout` and
  `donutLayout` (two spec cases added); `login.ts` `returnUrl()` accepts only
  `/app` or `/app/...` (one spec case added); `preferences.css` `.state-error`
  uses `--status-error` instead of the undefined `--state-danger` (token
  scan: 147 defined, 0 undefined references); `preferences.service.ts` reads
  storage through the injected document view like its persist path;
  `frontend/package.json` `packageManager` npm 11.21.3 and `engines.node`
  `>=24.24.0 <25`; dated status notes added to the MVP requirements, API
  architecture and frontend architecture documents, and the H09 machine-B
  runner kit is committed unexecuted (H09 stays deferred under D1 option B).
  Local verification: frontend `npm run lint`, `npm run format:check`,
  `npm run test:coverage` (152 tests across 21 files; 100% on
  `app/ui/charts`; overall 93.09% / 85.26% / 99.57% / 94.85%) and `npm run
  build` green; root `npm test` 406/406 and `npm run check:docs` 0 errors
  (138 documents, 1959 links, 13 diagrams). Backend sources are unchanged; a
  local `npm run check:backend` rerun attempt the same day hit two 5-second
  HTTP client timeouts in `HttpBoundaryTest` while the workstation was
  saturated by another project's build processes (about 70 MB free of 8 GB,
  CPU at 100 %), so local backend evidence stays the 2026-12-21 clean verify
  (405 unit/architecture/contract tests and 8 packaged integration tests) and
  the remote CI run of this commit is the backend qualification for this
  pass. No backend, dependency, lockfile, schema, migration, container or
  database change; the main database stays at V1. Named limits unchanged:
  browser journeys local-only, rendered visual acceptance and the seven
  proposed design-system contracts open. Remote verification: CI run
  51357653288 at `ec6cc79` passed all five jobs on 2026-12-23 (remote
  frontend log: 152 tests passed, overall 93.09% / 85.26% / 99.57% /
  94.85%).
- Authority Control Center OIDC federation staging qualification runbook and
  checklist prepared, 2026-12-29 (documentation only; not executed; no
  production): `docs/19-LEVEL-D-EXECUTION/05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md`
  defines readiness gates S0–S5, dedicated staging topology, real Control
  Center client registration (`POST /control/v1/operator/oidc/clients`,
  CONFIDENTIAL, edition `pro`, HTTPS callback, explicit
  `openid profile email offline_access`, one-time secret captured only into an
  approved secret store), Authority Pro's seven `AUTHORITY_PRO_OIDC_*` keys
  and production HTTP profile (Secure `__Host-authority_pro_session`, Secure
  CSRF cookie, HSTS `15768000`, proxy trust, build-specific CSP hash), Control
  Center `CC_ENV=production` production-safety/opaque-secret settings,
  staging-only browser journeys and evidence hygiene, a staging signing-key
  rotation drill (Ed25519 pair rotation via
  `POST /control/v1/operator/signing-keys/rotate`, optional secret-vault
  master-key/MFA rotation and client-secret replacement), stop conditions and
  rollback/teardown. All gates S0–S5 are NOT MET; hardening gate G2 is NOT MET
  (no staging/production-profile launcher path; ADR-0015 option B keeps the
  main database at V1), and a secret-contract gap is recorded (the OIDC client
  secret is accepted only through `AUTHORITY_PRO_OIDC_CLIENT_SECRET`, while
  the P4 secret contract prohibits secrets in environment variables and expects
  credential files). No staging host, DNS, certificate, OIDC client, secret,
  key, backup, database, container, source or configuration was created,
  changed or contacted; production is NOT APPROVED and no staging, HTTPS/HSTS,
  Secure-cookie or key-rotation qualification is claimed. Both gaps were then implemented locally on 2026-12-30 without staging execution, as recorded below. Local validation before commit: `npm run check:docs` 0 errors (138 documents, 1959 links, 13 diagrams) and `npm test` 428/428 tooling tests at that date green. Remote verification: Foundation run 52525456709 at `48282f4` passed all five jobs on 2026-12-29 (confirmed with `gh run watch --exit-status`).
- Authority Control Center OIDC federation one-click local re-qualification,
  2026-12-29 (local validation only; no production): after Control Center fix
  `02fbf38` (`safePortalRedirect` same-origin absolute redirection
  normalization and full-page redirect for `/control/` targets), the exchange
  was replayed against Control Center `main` at `02fbf38` (left unmodified) on
  disposable `authority_cc_oidc_local` (loopback 5441, V1–V21 applied at
  startup) and disposable `authority_pro_l07_ui_test` (main databases
  untouched), with the local jar and rebuilt frontend dist on loopback
  `http://127.0.0.1:4300` (`CC_ENV=development`, non-Secure cookie, rate limit
  100) and the existing Authority Pro jar/dist on 4200. New Playwright Chromium
  journey (`tmp/oidc-local/oidc-one-click-test.mjs`) passed 29/29 checks: one
  click on "Continuer avec Authority Control Center" from `/login` and one
  portal login submit completed `302 /api/v1/auth/oidc/start` → `302
  /control/v1/oidc/authorize` → `/connexion` → full-page
  `/control/v1/oidc/authorize` → `302 /api/v1/auth/oidc/callback` (with `code`
  and `state`) → `302 /app/tenants` without ever visiting `/portail`; scope
  selection showed tenant `UI tenant`, roles `TENANT_ADMIN` and `TENANT_OWNER`,
  user `OIDC Operator`; `/api/v1/auth/me` 200 with
  `login=oidc.operator@authority.local`, `AUTHORITY_PRO_SESSION` HttpOnly;
  logout returned `/login`, `/me` no longer 200, `/app/tenants` redirected to
  `/login`; unlinked and disabled accounts ended in one click on
  `/login?oidcError=unlinked` and `/login?oidcError=locked` with localized
  messages and no session. No secret, token or JWT in captured URLs, `Location`
  headers, final DOM or logs (`backend.log` 0 bytes, `cc-backend.log` 4288
  bytes); the single-use code appeared only in the callback navigation with
  `code` and `state`. Evidence:
  `tmp/oidc-local/evidence-one-click-2026-12-29/oidc-one-click-evidence.json`,
  five screenshots (`cc-login-active.png`, `active-tenants.png`,
  `unlinked.png`, `locked.png`, `logged-out.png`) and
  `tmp/oidc-local/RAPPORT-OIDC-UN-CLIC-2026-12-29.md` (ignored); local stacks
  and disposable PostgreSQL container stopped afterwards. Supersedes the
  two-click workaround limitation of the 2026-12-26 local exchange at local
  disposable level only. Named limits: loopback HTTP, `CC_ENV=development`,
  non-Secure cookie, rate limit 100; not a production, HTTPS/HSTS,
  TLS-cookie, key-rotation or real Control Center qualification; ignored local
  harness only added the CSP hash of the Control Center inline script; no test
  count changes, no OIDC audit writer, metric or log; main databases stay at
  V1.
- Authority Control Center OIDC federation committed and remote CI
  qualified, 2026-12-29: commit `62a989f` (`feat(identity): add Control Center
  OIDC federation (ADR-0037)`, 55 files, 4613 insertions, 117 deletions) was
  pushed to `origin main` on 2026-12-29 after recording the 2026-12-26 E2E
  evidence; local `npm test` 428/428 and `npm run check:docs` 0 errors were
  re-confirmed before commit and the tree was clean after push
  (`main...origin/main` aligned). Foundation run `52504436604` at `62a989f`
  passed all five jobs on 2026-12-29 (confirmed with `gh run watch
  --exit-status`): documentation 0 errors (134 documents, 1800 links,
  12 diagrams); frontend 174 tests across 23 files with coverage 93.28% /
  86.26% / 98.77% / 93.85%; backend 557 unit/architecture/contract tests and
  8 packaged tests, BUILD SUCCESS; security passed (gitleaks, Trivy blocking
  scan, license report, SBOM); migrations passed (V1–V14 applied and validated
  on a disposable database with `CiMigrationQualification` 1/1,
  `OutboxQualification` 16/16, `WorkflowQualification` 12/12,
  `PITR_VALIDATION_OK` with 5 archive files and blocked missing/corrupt WAL
  promotion). Observation: the workflow migrations step label still reads
  "Apply and validate V1-V13 on the disposable database" although the
  qualification test asserts the V1–V14 chain; label-only discrepancy, not
  changed in this commit. Named limits unchanged: this run qualifies the
  committed snapshot only, not a live/production Control Center,
  HTTPS/HSTS, key rotation or production activation; the main database
  stays at V1.
- Authority Control Center OIDC federation live local exchange, qualified on
  disposable databases 2026-12-26 (local validation only; no commit, no remote
  CI, no production): locally built Control Center jar (from a dirty Control
  Center worktree left unmodified) on loopback `http://127.0.0.1:4300`
  (`CC_ENV=development`, non-Secure cookie) with new disposable database
  `authority_cc_oidc_local` (loopback 5441; main Control Center database
  `authority_cc` on 5440 untouched) and Authority Pro on disposable
  `authority_pro_l07_ui_test` with the seven `AUTHORITY_PRO_OIDC_*` variables
  (main `authority_pro` never opened). OIDC client created through the operator
  API (`POST /control/v1/operator/oidc/clients`: `CONFIDENTIAL`, edition `pro`,
  `ACTIVE`, redirect URI `http://127.0.0.1:4200/api/v1/auth/oidc/callback`,
  scopes `openid profile email offline_access`), generated secret only in
  ignored `tmp/oidc-local/local-secrets.json`, never displayed, logged or
  committed. Observed: discovery with `EdDSA` and `S256`; availability HTTP 200
  `{"enabled":true}`; real Playwright Chromium journey 25/25 checks PASS —
  active account `oidc.operator@authority.local` chain `start` → `authorize` →
  callback → `302 /app/tenants`, scope-selection screen (tenant `UI tenant`,
  roles `TENANT_ADMIN` and `TENANT_OWNER`, user `OIDC Operator`),
  `/api/v1/auth/me` 200 with `login=oidc.operator@authority.local`, HttpOnly
  `AUTHORITY_PRO_SESSION`; logout then `/login`, `/me` 401, `/app/tenants`
  redirected to `/login`; unlinked portal account →
  `/login?oidcError=unlinked` with localized message and `/me` 401; disabled
  local account → `/login?oidcError=locked` and `/me` 401.
  `identity.oidc_identities` exactly one row (`issuer=http://127.0.0.1:4300`,
  `login_normalized=oidc.operator@authority.local`, `last_login_at` set), none
  for refusals (no auto-provisioning); disposable Control Center audit
  `OIDC_CLIENT_CREATED=1`, `OIDC_TOKEN_REVOKED=2`, `OIDC_AUTHORIZE_GRANTED=6`,
  `OIDC_TOKEN_ISSUED=6`, `PORTAL_ACCOUNT_REGISTERED=3`; no secret or token in
  captured URLs, `Location` headers, local logs or final DOM (only the
  single-use PKCE `code` parameter in the callback `Location`). Evidence:
  `tmp/oidc-local/evidence/oidc-browser-evidence.json`, four screenshots
  (`active-tenants.png`, `unlinked.png`, `locked.png`, `logged-out.png`) and
  `tmp/oidc-local/RAPPORT-OIDC-LOCAL.md` (ignored); local stacks stopped
  afterwards. Supersedes the live-exchange and browser-E2E limits of the
  2026-12-25 OIDC bullet at local disposable level only. Named limits: loopback
  HTTP, `CC_ENV=development`, non-Secure cookie, local harness authentication
  rate limit raised to 100; not a production, HTTPS/HSTS, TLS-cookie,
  key-rotation, remote CI or real Control Center qualification; pre-existing
  Control Center frontend defect `safePortalRedirect` rejects the absolute
  redirect URL in `/connexion?redirect=...` and falls back to `/portail`, so a
  two-click workaround was used (portal sign-in, then relaunch from Authority
  Pro) and the Control Center repository was not modified; existing Authority
  Pro backend jar reused without rebuild; fixtures only in the disposable
  database; no test count changes; no OIDC audit writer, metric or log; main
  database stays at V1; no commit and no remote CI run. This redirect
  limitation was removed on 2026-12-29 by Control Center fix `02fbf38` and the
  one-click re-qualification recorded above. Documentation
  validation 0 errors (138 documents, 1959 links, 13 diagrams).
- Authority Control Center OIDC federation, implemented locally and
  documented on 2026-12-25 under the owner instruction "il faut implementer le
  module authentification complet qui sera liées avec control center":
  confidential backend client inside the existing `identity` root with no new
  dependency or Modulith root — discovery under `/control/v1/oidc`,
  Authorization Code + PKCE S256, five-minute single-use session-bound pending
  transaction, constant-time state/nonce checks, EdDSA JWT/JWKS verification
  (`alg=EdDSA`, bounded `kid`, `jku`/`jwk`/`x5u`/`crit` refused, five-minute key
  cache and 30-second unknown-key refresh floor), strict ID/access token rules
  (`iss`, `aud`, `azp`, `sub`, `nonce`, `email_verified=true`,
  `authority_edition`, time claims), V14 `identity.oidc_identities` keyed by
  `(issuer, subject)` with runtime-only `SELECT/INSERT/UPDATE` and no secret or
  token stored, resolution/linking by normalized email to exactly one active
  local account with no auto-provisioning, shared session rotation and
  principal indexing, best-effort logout refresh-token revocation, fail-closed
  all-or-none `AUTHORITY_PRO_OIDC_*` configuration, and the Angular login entry
  with OIDC error mapping in FR/EN/IT/AR. Local verification: 71 new JUnit
  tests across seven OIDC classes plus updated contract/allowlist/logout tests;
  backend clean verify 557 unit/architecture/contract tests and 8 packaged
  tests with Spotless clean (387 Java files) and JaCoCo met (70.67% line /
  67.32% branch); frontend 174 tests across 23 files with coverage 93.28% /
  86.26% / 98.77% / 93.85%; root `npm test` 428/428 and `npm run check:docs`
  0 errors (138 documents, 1959 links, 13 diagrams). Local qualification
  migrated the disposable `authority_pro_l07_ui_test` to V1–V14
  (`MIGRATION_OK count=0`) after fixing the pre-existing
  `runtime.workflow_instance` column-order verification in `LocalDatabase`;
  the unconfigured stack returned `{"enabled":false}` from the availability
  probe and the existing password login/logout HTTP flow stayed green. Named
  limits: no live Control Center exchange, key-rotation drill or OIDC browser
  E2E; no OIDC audit writer, metric or log (ADR-0026 writer inventory
  unchanged); provider role mapping and login-success audit out of scope; no
  remote CI run for this worktree; main database stays at V1 and no production
  activation or deployment is claimed.
- Local-only dedicated staging bootstrap executed locally, 2026-12-30 (no
  hosted staging execution or production): packaged `migrate-staging-local`
  and `verify-staging-local` modes plus `tools/staging-bootstrap.mjs`
  (`npm run staging:bootstrap` / `npm run staging:verify`) target only the
  fixed local `authority_pro_staging` database on loopback 127.0.0.1:5434;
  psql connections are restricted to the `postgres` catalog and
  `authority_pro_staging` (never `authority_pro`), admin/migrator/runtime
  passwords pass through bounded stdin with no echo, raw Docker output is
  withheld, and database selection, environment secrets and staging overrides
  fail closed. `LocalDatabase.migrateStaging` runs Flyway V1–V14 with
  `authority_pro_migrator` activating `authority_pro_owner` then verifies
  the IDENTITY schema profile; `LocalDatabase.verifyStaging` verifies with the
  least-privilege runtime role. Local execution produced `STAGING_BOOTSTRAP_OK
  target=authority_pro_staging created=false migrations=14 history=14` then
  `STAGING_VERIFY_OK target=authority_pro_staging history=14` (ignored evidence
  `tmp/staging-bootstrap/prepare-1798615323753.json` and
  `verify-1798615353282.json`, artifact SHA-256
  `950ae1c7623aed5e7de02715144cfb4e60a9f0bad53a4a09dc4b71486bfedf53`). Tests:
  seven new `tools/staging-bootstrap.test.mjs` tests, two new backend tests
  (`LocalDatabaseInputTest` +1, `SkeletonSettingsTest` +1) and extended
  packaged refusal assertions; backend clean verify 612
  unit/architecture/contract tests and 8 packaged integration tests, Spotless
  clean (403 Java files), JaCoCo 71.89% line / 68.60% branch; root `npm test`
  435/435 and documentation validation 0 errors (135 documents, 1819 links, 12
  diagrams). Named limits: local database only; no hosted staging host, DNS,
  TLS, secret, staging database or production system was contacted; main
  `authority_pro` was not opened or migrated and stays at V1; staging execution
  NOT EXECUTED; readiness gates S0–S5, live on-staging S1/S2 qualification and
  hardening gate G2 NOT MET; `AUTHORITY_PRO_MODE=production` still fails closed
  with `MODE_INVALID`; ADR-0015 option B in force. Commit `eb43e1b` was
  pushed to `origin main` on 2026-12-30 and Foundation run `52709552854` at
  `eb43e1b` passed all five jobs on 2026-12-30 (confirmed with
  `gh run watch --exit-status`; remote backend log reports 612
  unit/architecture/contract tests and 8 packaged integration tests with BUILD
  SUCCESS and coverage checks met, remote frontend reports 174 tests across 23
  files, remote documentation reports 0 errors with 135 documents, 1819 links,
  12 diagrams and 435/435 tooling tests, and remote security passed); this remote
  run qualifies the committed local bootstrap snapshot only and does not
  execute staging or change the named limits above. On 2026-12-30 the
  packaged staging launcher was also started locally against
  `authority_pro_staging` in a startup smoke test (fixed loopback
  `127.0.0.1:5434`, absolute DPAPI-derived runtime credential file removed
  after the run, `AUTHORITY_PRO_PUBLIC_URL=https://authority-pro.staging.local`,
  trusted proxy `127.0.0.1/32`, worker `authority-pro-staging-smoke`, OIDC
  unconfigured). Observed: liveness 200 `UP`, readiness 503 `OUT_OF_SERVICE`
  (existing closed-nucleus readiness), `/api/v1/auth/oidc/availability` 200
  `{"enabled":false}` with `Cache-Control: no-store` and
  `Strict-Transport-Security: max-age=15768000`, `/api/v1/auth/csrf` 204 with
  `XSRF-TOKEN` cookie attributes `Secure`/`SameSite=Lax`/`Path=/` and HSTS,
  unauthenticated `/api/v1/auth/me` 401 `AUTHENTICATION_REQUIRED`, and `/` 403
  `application/problem+json`; runtime and generated passwords were absent from
  the log; the process was stopped and the credential file removed. Evidence:
  `tmp/staging-smoke/smoke-1798620277889.json` (ignored). This is local startup
  validation only; no hosted staging host, DNS, TLS, secret or production
  system was contacted.
- Engines and layers readiness dossier prepared, 2026-12-31 (documentation
  only, no decision or implementation): under the owner instruction "suivant"
  (step 2 of the resume plan), the new
  `docs/20-ENGINES-AND-LAYERS/00-ENGINE-AND-LAYER-READINESS-DOSSIER.md` is
  indexed in `docs/README.md`. Grounded in the verified 2026-12-31 baseline,
  it restates the missing capability for FND-12 to FND-24 and the 64 engine
  targets (9 EXISTANT, 36 DOCUMENTÉ, 12 À CONCEVOIR, 7 FUTUR at that date) and
  for the twelve logical layers (partial: 1, 2, 3, 8, 12; absent: 4, 5, 6, 7,
  9, 10, 11), maps each to existing evidence, what is missing, the blocking
  owner decision or ADR, a bounded first increment and its evidence level
  (E0–E5 ladder), proposes a dependency-ordered wave plan and a nine-item owner
  decision queue (D-01 to D-09), and specifies one recommended first lot —
  FND-14 bounded scope inside the existing `runtime` root (typed command and
  query contract declarations, runtime-owned catalogue metadata, build-time
  validation with inert handlers, no HTTP, no new schema, no generic
  dispatcher unless approved, no event consumer, no new module or root) —
  labelled PROPOSAL ONLY and gated by D-01 and D-02. No capability-matrix
  status, ADR, contract, plan gate, code, test, schema, dependency,
  configuration key, staging gate or production position changed; S0–S5 and
  G2 remain NOT MET, hosted staging execution NOT EXECUTED, production NOT
  APPROVED, ADR-0015 option B stays in force and `authority_pro` stays at V1.
  Local validation: `npm run check:docs` 0 errors (138 documents, 1958 links,
  13 diagrams) and root `npm test` 458/458; backend and frontend sources are
  unchanged (existing local counts stand). Remote verification: commit
  `f6d5b12` was pushed to `origin main` on 2026-12-31 and Foundation run
  `52927099638` at `f6d5b12` passed all five jobs on 2026-12-31 (confirmed
  with `gh run watch --exit-status`; remote documentation reports 0 errors
  with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests,
  remote backend reports 643 unit/architecture/contract tests and 8 packaged
  integration tests with BUILD SUCCESS, remote frontend reports 174 tests
  across 23 files, and remote security and migrations passed); this remote
  run validates the committed dossier snapshot only and neither authorizes
  nor changes any engine, layer, decision or gate. Named limits: preparation
  only; no engine, layer, decision or gate advances; the first lot is not
  authorized.
- Bounded FND-14 typed contract socle implemented and remotely qualified,
  2026-12-31 (E1 local and remote E3 qualified in Foundation run `52932054203`
  at `1e3d23e`; D-01 and D-02 recorded 2026-12-31; no activation, schema,
  migration, dependency, manifest or other engine/layer status change): under the owner instruction "premier incrément borné
  FND-14", thirteen new production types were added only in the existing
  `com.authoritypro.platform.runtime.domain` and
  `com.authoritypro.platform.runtime.application` packages (typed command and
  query contracts, immutable payload/result markers, descriptor, scope,
  server-constructed context, rules, bounded error codes, explicit
  registration, runtime-owned catalogue metadata and guarded direct-call
  boundary). No existing production file, new package root, Modulith root,
  cross-root edge, dependency, HTTP route, OpenAPI contract, schema, migration,
  manifest, catalogue record, trust anchor or configuration key changed. Build-time
  tests cover single typed resolution per declaration, duplicate/unknown/version/
  undeclared-provider rejection, payload shape and non-leakage on representative
  fixture records (records only, bounded scalars/nesting, no entity/repository/
  mutable/collection/framework session/storage types; no production provider
  contract exists yet), architecture confinement without reflection or Spring
  wiring, fail-closed context and permission checks before mutation, ignored
  body actor/scope, stale revision conflict before mutation, handler failure with
  restored inert state, and a query path with no write or event. Local
  validation: `npm run check:backend` BUILD SUCCESS with 654 unit/architecture/
  contract tests (`ContractEngineTest` 6, `ContractPayloadShapeTest` 4,
  `ContractArchitectureTest` 1, all existing architecture tests green) and 8
  packaged integration tests, Spotless check and JaCoCo thresholds met.
  Named limits: no generic reflective dispatcher; no event registry, consumer,
  broker, scheduler or durable event; no command idempotency activation (the
  existing `JdbcCommandIdempotency` contract is untouched and replayed-key
  behavior is deferred to a separate owner decision with disposable-database
  evidence; stale expected revision fails closed with `REVISION_CONFLICT`); no
  HTTP/OpenAPI/frontend/UI; no schema, migration or table; no manifest, trust
  anchor or admission change; no new Maven module, package root, Modulith root,
  cross-root edge, dependency or configuration key; no deadline enforcement,
  metrics or tracing; mutation atomicity, rollback and persistence remain
  provider-owned with inert in-memory handlers only; no COMMANDER PBC/UI,
  activation, feature flag, ADR-0032 gate mapping, staging or production action.
  Production acceptance remains NOT MET, gates S0–S5 and G2 remain NOT MET,
  main database stays at V1. Remote E3 qualification: commit `1e3d23e` pushed to
  `origin main`; Foundation run `52932054203` at `1e3d23e` passed all five jobs
  on 2026-12-31 (confirmed with `gh run watch --exit-status`; remote backend
  654 unit/architecture/contract tests and 8 packaged integration tests with
  BUILD SUCCESS, remote documentation 0 errors with 138 documents, 1958 links,
  13 diagrams and 458/458 tooling tests, remote frontend 174 tests across 23
  files, remote security and migrations passed). E1 and E3 validate the bounded
  socle only.
- Bounded FND-18 read-only configuration socle implemented and remotely
  qualified, 2026-12-31 (E1 local and remote E3 qualified in Foundation run
  `52935419524` at `90546d6`; D-03 recorded 2026-12-31; no Spring or
  startup wiring, schema, write path, audit, HTTP, cache, secrets, activation
  or other engine/layer status change): under the owner instruction "suivant"
  continuing the announced Wave B order, D-03 records the recommended options
  for a single bounded lot only — read-only typed definitions for a small
  non-secret deployment key set, `runtime` owning deployment keys and
  `tenancy` reserved for future tenant settings, no schema, no write path
  before audit-in-transaction is approved and no HTTP. Thirteen new production
  types were added only inside the existing
  `com.authoritypro.platform.runtime.domain` and
  `com.authoritypro.platform.runtime.application` packages: configuration
  scope, value type, sensitivity, mutability, constraints, typed definition,
  bounded rejection codes, rules, server-constructed read context, explicit
  catalogue, resolution, guarded read boundary and declared runtime deployment
  settings. The catalogue declares four existing runtime-owned non-secret
  deployment keys (`authority.http.hsts-max-age`,
  `authority.session.cookie-name`, `authority.session.secure`,
  `authority.runtime.worker-id`). Build-time tests cover definition and
  constraint validation, fail-closed context construction, catalogue ownership
  and key declaration, rejection of tenant or company scopes, secret or
  sensitive definitions and missing permission before resolution, invalid
  overrides for every value type including a null stored override, and a
  deterministic side-effect-free resolution with provenance. Local validation:
  `npm run check:backend` BUILD SUCCESS with 661 unit/architecture/contract
  tests (`ConfigurationEngineTest` 6, `ConfigurationArchitectureTest` 1 and all
  existing architecture tests green) and 8 packaged integration tests, Spotless
  check (442 Java files) and JaCoCo thresholds met. Named limits: no Spring or
  startup wiring (existing `@Value` bindings and launcher validation remain
  authoritative); no schema, migration, table or persisted override store; no
  write path, revisioned write or audit; no HTTP/OpenAPI/frontend/UI; no cache;
  no tenant or company settings resolution; no secrets or sensitive values
  returned; no manifest, trust anchor or admission change; no new Maven module,
  package root, Modulith root, cross-root edge, dependency or configuration
  key; no activation, feature flag, ADR-0032 gate mapping, staging or
  production action. Production acceptance remains NOT MET, gates S0–S5 and G2
  remain NOT MET, main database stays at V1. Remote E3 qualification: commit
  `90546d6` pushed to `origin main`; Foundation run `52935419524` passed all
  five jobs on 2026-12-31 on attempt 2 (attempt 1 failed only the backend job
  on a transient Maven wrapper download failure; confirmed with `gh run watch
  --exit-status`; remote backend 661 unit/architecture/contract tests and 8
  packaged integration tests with BUILD SUCCESS, remote documentation 0 errors
  with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests,
  remote frontend 174 tests across 23 files, remote security and migrations
  passed). E1 and E3 validate the bounded socle only.
- Bounded FND-13 read-only availability projection socle implemented and
  remotely qualified, 2026-12-31 (E1 local and remote E3 qualified in
  Foundation run `52941533104` at `bbcdf04`; D-04 recorded
  2026-12-31; no HTTP, schema, live health, entitlement store, package
  admission, startup wiring or other engine/layer status change): under the
  owner instruction "go" continuing the announced Wave B order, D-04 records
  the recommended options for a single bounded lot only — separately versioned
  read-only projection with bounded state and reason vocabulary, explicit
  freshness bound of at most five minutes, runtime-owned projection over
  provider-owned declarations and an injected observation port, manifest
  `0.1.0` frozen, discovery never granting permission, and missing or stale
  facts yielding unavailable or unknown. Sixteen new production types were
  added only inside the existing
  `com.authoritypro.platform.runtime.domain` and
  `com.authoritypro.platform.runtime.application` packages: bounded
  availability state and reason vocabulary, contract type, five observed fact
  enums for activation, health, dependencies, configuration and entitlement,
  fail-closed exception and rules, provider-owned capability declaration,
  provider-owned observation, read-only query, injected observation source
  port, bounded decision and pure projection. Projection version `1.0.0` maps
  every bounded reason to one state among `AVAILABLE`, `DEGRADED`, `UNAVAILABLE`
  and `UNKNOWN`; declarations carry provider, capability, contract version and
  type, schema references, module id and version, artifact digest, supported
  profile and required permissions; observations carry installed version and
  digest, observed profile, activation, health, dependency readiness,
  configuration readiness, entitlement eligibility, revision and observed-at
  instant. Build-time tests cover a valid fresh provider yielding `AVAILABLE`
  without executable authority, refusal of unknown, ambiguous, version-, type-,
  profile- and observation-mismatched capabilities, missing actor or required
  permission refusing before observation and leaking no provider metadata,
  missing, failed, stale or future observations, disabled, draining,
  unhealthy, degraded, unconfigured, unentitled, unready or unknown facts
  never yielding `AVAILABLE`, invalid declarations, observations, queries and
  freshness bounds failing closed, deterministic side-effect-free projection,
  and the absence of framework, reflection or storage dependencies. Local
  validation: `npm run check:backend` BUILD SUCCESS with 671
  unit/architecture/contract tests (`AvailabilityProjectionTest` 9,
  `AvailabilityArchitectureTest` 1 and all existing architecture tests green)
  and 8 packaged integration tests, Spotless check (460 Java files) and JaCoCo
  thresholds met. Named limits: no HTTP/OpenAPI/frontend/UI; no schema,
  migration, persisted store or entitlement store; no live health or schema
  check; no package admission, dynamic loader or signature verification; no
  provider implementation; no Spring or startup wiring; no cache; no manifest,
  trust anchor, dependency or capability-matrix status change; no activation,
  feature flag, ADR-0032 gate mapping, staging or production action. Production
  acceptance remains NOT MET, gates S0–S5 and G2 remain NOT MET, main database
  stays at V1. Remote E3 qualification: commit `bbcdf04` pushed to
  `origin main`; Foundation run `52941533104` passed all five jobs on
  2026-12-31 on attempt 1 (confirmed with `gh run watch --exit-status`; remote
  backend 671 unit/architecture/contract tests and 8 packaged integration
  tests with BUILD SUCCESS, remote documentation 0 errors with 138 documents,
  1959 links, 13 diagrams and 458/458 tooling tests, remote frontend 174 tests
  across 23 files, remote security and migrations passed). E1 and E3 validate
  the bounded socle only.
- Bounded FND-19 pure policy contract socle implemented and remotely qualified,
  2026-12-31 (E1 local passed; remote E3 passed in Foundation run `52968441335` at
  `de70d4d` on attempt 1; D-05 recorded 2026-12-31; no expression
  language, contextual attributes, schema, persistence, HTTP, route rewiring,
  cache, audit writer, activation or other engine/layer status change): under
  the owner instruction "continue" continuing the announced Wave B order, D-05
  records option A for a single bounded lot only — policy contract `1.0.0`
  owned by `access`, no contextual attribute admitted and general ABAC
  deferred, revision identity as contract version plus pinned positive
  `authorizationRevision`, immutable `ALLOW`/`DENY` decision with bounded
  safe reasons `PERMITTED`, `INVALID_REQUEST`, `SCOPE_UNRESOLVED`,
  `PERMISSION_DENIED` and `CONTEXT_NOT_SUPPORTED`, only `PERMITTED` producing
  `ALLOW`, non-enumerating denial, pure fail-closed evaluation behind existing
  `AccessDecision` and `PermissionEvaluator`, and discovery, flags and future
  entitlements never granting permission or bypassing provider checks. Four new
  production types live only in the existing `access.domain` and
  `access.application` packages: `PolicyOutcome`, `PolicyReason`, immutable
  `PolicyDecision` and pure `PolicyEvaluator`. The decision carries version
  `1.0.0`, pinned `authorizationRevision` (zero only when invalid input cannot
  supply a valid one), one outcome and one bounded reason; `ALLOW` requires
  `PERMITTED` and a positive revision and `PERMITTED` is rejected on `DENY`. The
  evaluator refuses any non-empty contextual attribute with
  `CONTEXT_NOT_SUPPORTED`, returns `SCOPE_UNRESOLVED` for absent, foreign,
  stale, out-of-subtree or unknown-role grants, `PERMISSION_DENIED` when a
  resolved role lacks the explicit permission, `INVALID_REQUEST` for absent or
  malformed inputs, and converts runtime evaluation failure into denial; no I/O,
  clock, random, reflection, cache, mutable static state, Spring, Jackson, JPA
  or SQL dependency exists. No existing production file, root, module,
  dependency, route, schema, migration, manifest or configuration key changed.
  Build-time tests cover explicit allow under pinned revision, deny-by-default,
  stale/foreign/out-of-subtree/unknown-role non-enumerating denial, malformed or
  absent input denial, refusal of any contextual attribute, deterministic pure
  output with no labels or metadata, decision invariants, deny-by-default via
  the existing evaluator, and architecture confinement. Local validation:
  `npm run check:backend` BUILD SUCCESS with 681 unit/architecture/contract tests
  (`PolicyEvaluatorTest` 9, `PolicyArchitectureTest` 1 and all existing
  architecture tests green) and 8 packaged integration tests, Spotless check
  (466 Java files) and JaCoCo thresholds met. Named limits: no expression
  language, DSL, rule interpreter or authoring; no general ABAC or contextual,
  resource, ownership, time or device attribute; no wildcard, inheritance,
  delegation, impersonation or support access; no persistence, schema, migration
  or decision history; no policy UI or HTTP/OpenAPI/frontend change; no startup
  wiring, filter, controller or existing policy rewrite; no cache or cross-node
  distribution; no new audit writer or `security_attempts` change; no change to
  `Permission`, `RoleCode` or `authorizationRevision` semantics; no activation,
  feature flag, ADR-0032 gate mapping, staging or production action. Production
  acceptance remains NOT MET, gates S0–S5 and G2 remain NOT MET, main database
  stays at V1. Remote E3 qualification: commit `de70d4d` pushed to `origin main`;
  Foundation run `52968441335` passed all five jobs on 2026-12-31 on attempt 1
  (confirmed with `gh run watch --exit-status`; remote backend 681
  unit/architecture/contract tests and 8 packaged integration tests with BUILD
  SUCCESS, remote documentation 0 errors with 138 documents, 1959 links, 13
  diagrams and 458/458 tooling tests, remote frontend 174 tests across 23 files,
  remote security and migrations passed). E1 and E3 validate the bounded socle
  only.
- Control Center runtime bootstrap W7 local alert-chain qualification, 2026-12-31
  (offline local validation, committed 2026-12-31 and remotely qualified
  2026-12-31; no activation or deployment): the W6 artefacts were validated offline with ephemeral official
  real binaries Prometheus v3.17.0 and Alertmanager v0.35.1, downloaded to
  gitignored `tmp/w7-tooling/` after matching the published SHA-256 sums, used
  offline and deleted; no server, socket, listener, container, manifest,
  dependency or CI job was added. `promtool check rules` reported `SUCCESS: 27
  rules found`; `promtool check config` reported `SUCCESS: 1 rule files found`
  for `deploy/observability/prometheus-scrape.example.yml`; `amtool check-config`
  reported `SUCCESS` with two receivers; `amtool config routes test` mapped
  `severity=critical` to `local-operator-critical` and `severity=warning` plus
  an unknown severity to `local-operator-warning`. New fixture
  `deploy/observability/prometheus-rules.test.yml` (17 `promtool test rules`
  blocks) exercises all nine bootstrap rules positively (revocation purges,
  three failures over 15 minutes, `CC.SIGNATURE_TIMESTAMP_SKEW`, key-history
  failure, offline window below 7200 s after a successful refresh) and
  negatively (flat counters, another failure reason, key-history success,
  missing last-success epoch, offline window above two hours), asserting the
  `for: 5m` hold; `promtool test rules` reported `SUCCESS`. Two new
  `tools/observability.test.mjs` fixture tests (now 10); root `npm test`
  458/458 and `npm run check:docs` 0 errors (137 documents, 1879 links, 12
  diagrams). Backend files unchanged (existing local clean verify 643
  unit/architecture/contract tests and 8 packaged integration tests from
  2026-12-30). Named limits: offline real-binary checks only; no Prometheus or
  Alertmanager process, live scrape, rule evaluation over time, webhook
  delivery, grouping or `send_resolved` notification observed; repeated-failure
  rules still approximate the in-process three-consecutive-failure alert with a
  15-minute increase; binaries are not committed or run in CI; evidence logs in
  ignored `tmp/w7-evidence/`. ADR-0038 (§21) records the slice. Remote
  verification: commits `71f92b5` and `6ebdc35` were pushed to `origin main` on
  2026-12-31 and Foundation run `52919350403` at `6ebdc35` passed all five jobs
  on 2026-12-31 (confirmed with `gh run watch --exit-status`; remote
  documentation reports 0 errors with 138 documents, 1959 links, 13 diagrams
  and 458/458 tooling tests, remote backend reports 643 unit/architecture/contract
  tests and 8 packaged integration tests with BUILD SUCCESS, remote frontend
  reports 174 tests across 23 files, and remote security and migrations
  passed); this remote run validates the committed W7 snapshot only and neither
  deploys nor activates anything.
- Hosted staging host provisioning model prepared and statically verified,
  2026-12-31 (preparation only; NOT EXECUTED on any host or service; no
  purchase, package install, unit, TLS certificate, secret, database or gate):
  under the separate explicit owner go "go pour le modèle de provisioning
  d’hôte (PostgreSQL 16, TLS/reverse proxy, systemd) vérifié statiquement, non
  exécuté", `deploy/staging/provision-staging-host.sh.example`,
  `deploy/staging/nginx-authority-pro-staging.conf.example` and
  `deploy/staging/postgresql-staging.conf.example` add a staging-only host
  provisioning template for PostgreSQL 16, TLS reverse proxy and systemd:
  root-only Ubuntu 24.04/Debian 12 check, PostgreSQL 16 and nginx package
  install steps, service user/directories, loopback-only SCRAM PostgreSQL 16
  settings, staging TLS reverse proxy (HTTP-to-HTTPS 301, TLS 1.2/1.3, HSTS,
  CSP build-hash placeholder, `/actuator` and private-path denial, loopback
  `/api/` proxy), rendering of B1 app FQDN, CSP hash and database port,
  installation of staging `pg_hba` and systemd unit, TLS/runtime/env
  prerequisite checks and code-only refusals; it never creates secrets, never
  installs production PostgreSQL templates and never enables or starts
  `authority-pro-staging`. New `tools/staging-host-provisioning.test.mjs` adds
  4 static tests (POSIX `sh -n` and guardrails, proxy TLS/loopback policy,
  PostgreSQL loopback/SCRAM policy, template wiring/documentation) with no
  host, package, systemd, nginx, PostgreSQL, certificate or service execution.
  Local verification: root `npm test` 456/456 and `npm run check:docs` 0 errors
  (138 documents, 1959 links, 13 diagrams). Named limits: templates and static
  tests only; not executed on any host; provisioning templates and static tests
  are not staging qualification evidence and do not qualify S3; S0–S5 and G2
  remain NOT MET, hosted staging execution NOT EXECUTED, production NOT
  APPROVED, ADR-0015 option B stays in force and `authority_pro` stays at V1.
  Remote verification: commit `b5561a3` was pushed to `origin main` on
  2026-12-31 and Foundation run `52917972103` at `b5561a3` passed all five jobs
  on 2026-12-31 (confirmed with `gh run watch --exit-status`; remote
  documentation reports 0 errors with 138 documents, 1959 links, 13 diagrams
  and 456/456 tooling tests, remote backend reports 643 unit/architecture/contract
  tests and 8 packaged integration tests with BUILD SUCCESS, remote frontend
  reports 174 tests across 23 files, and remote security and migrations
  passed); this remote run validates the committed preparation snapshot only
  and neither executes provisioning nor changes any gate.
- Hosted staging database bootstrap procedure prepared and fake-tool tested,
  2026-12-31 (preparation only; NOT EXECUTED on any host, database or container;
  no purchase, provisioning, secret or gate): under a separate explicit owner
  go "go", `deploy/staging/bootstrap-authority-pro-staging.sh.example` and
  `deploy/staging/pg_hba.conf.example` add a staging-only hosted DB
  bootstrap/verification template and loopback SCRAM `pg_hba` template for the
  fixed `authority_pro_staging` database only. The POSIX shell template
  (`prepare`/`verify`) requires root with local `runuser -u postgres` peer
  access, validates the packaged JAR/SHA-256 receipt and bounded UTF-8
  credential files, verifies or creates the five least-privilege roles and
  `authority-pro-staging-hosted` marker, runs packaged Flyway V1–V14 via
  `migrate-staging-local`, verifies runtime via `verify-staging-local`, and
  emits code-only refusals without secret or path echo; `verify` is read-only.
  New `tools/hosted-staging-bootstrap.test.mjs` adds 8 tests using fake
  `id`/`runuser`/`psql`/`java` tools and synthetic secrets in OS temporary
  directories only (arguments/port/path, non-root/artifact drift, credential
  contract, prepare absent/existing target including zero executed migrations,
  verify success and marker/history refusals, secret-free output/environment,
  pg_hba/shell syntax). Local verification: root `npm test` 452/452 and
  `npm run check:docs` 0 errors (138 documents, 1959 links, 13 diagrams).
  Named limits: templates and fake-tool tests only; not executed on any real
  PostgreSQL cluster, host, container or staging environment and no S1
  qualification; production PostgreSQL templates stay unchanged and must not
  be applied to staging; S0–S5 and G2 remain NOT MET, hosted staging execution
  NOT EXECUTED, production NOT APPROVED, ADR-0015 option B stays in force and
  `authority_pro` stays at V1. Remote verification: commit `d00f61a` was
  pushed to `origin main` on 2026-12-31 and Foundation run `52912010788` at
  `d00f61a` passed all five jobs on 2026-12-31 (confirmed with
  `gh run watch --exit-status`; remote documentation reports 0 errors with 137
  documents, 1879 links, 12 diagrams and 452/452 tooling tests, remote backend
  reports 643 unit/architecture/contract tests and 8 packaged integration
  tests, remote frontend reports 174 tests across 23 files, and remote
  security and migrations passed); this remote run validates the committed
  preparation snapshot only and neither executes the procedure nor qualifies
  S1 or changes any gate.
- Hosted staging pre-purchase preparation assets added, 2026-12-31
  (preparation only; no purchase, provisioning, secret, database or hosted
  execution): `deploy/staging/authority-pro-staging.env.example` and
  `deploy/staging/authority-pro-staging.service.example` provide staging-only
  non-secret coordinates and a hardened systemd unit with `LoadCredential`
  entries for runtime password and OIDC client secret (placeholder
  `.example` hosts, no environment secret, no migrator/provisioner keys,
  OIDC all-or-none via `AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE`);
  `tools/staging-evidence-scan.mjs` / `npm run evidence:scan` scans evidence
  files or directories for the bytes of one bounded UTF-8 credential file and
  reports only `FOUND`/`NOT FOUND` plus scanned/skipped counts with
  code-only refusals and no value or path echo;
  `docs/19-LEVEL-D-EXECUTION/07-HOSTED-STAGING-PREPARATION-RUNBOOK.md` records
  the last-minute purchase checklist, future host layout, evidence workflow and
  the open hosted staging DB bootstrap/migration gap. Five new
  `tools/staging-evidence-scan.test.mjs` tests and two added
  `tools/deploy-assets.test.mjs` tests pass locally (16/16 across those two
  files; root suite 442/442 at this committed snapshot, remote CI evidence recorded
  after push). No purchase, host, DNS, TLS, secret, key, OIDC client, database,
  container, staging or production system was contacted, generated or changed;
  S0–S5 and G2 remain NOT MET, hosted staging execution NOT EXECUTED,
  production NOT APPROVED, ADR-0015 option B stays in force and
  `authority_pro` stays at V1.
- Staging S0 owner decision dossier prepared, 2026-12-30 (documentation only;
  no staging authorization): `docs/19-LEVEL-D-EXECUTION/06-STAGING-S0-OWNER-DECISION-BRIEF.md`
  separates the contracts already fixed by the OIDC staging qualification
  runbook, the deploy secret-handling contract and the ADRs (topology,
  Authority Pro staging launcher and OIDC settings, production HTTP profile,
  Control Center production-safety settings, credential-file contract,
  synthetic fixtures, evidence hygiene, rotation drill, teardown) from the
  owner-provided choices still pending (hosts and domains, DNS/TLS, staging
  PostgreSQL target with the current launcher loopback constraint, secret
  store and absolute credential-file paths, synthetic accounts, evidence
  location and retention, rotation-drill scope, teardown/destruction, dated
  authorization statement). No host, DNS record, TLS certificate, secret,
  key, OIDC client, database, container or production system was contacted,
  generated or changed; S0 stays NOT MET until a dated owner decision answers
  the dossier fields; S0–S5 and G2 remain NOT MET, hosted staging execution
  NOT EXECUTED, production NOT APPROVED, ADR-0015 option B stays in force and
  `authority_pro` stays at V1. Remote verification: commit `4916368` was
  pushed to `origin main` on 2026-12-30 and Foundation run `52729350347` at
  `4916368` passed all five jobs on 2026-12-30 (confirmed with
  `gh run watch --exit-status`; remote documentation 0 errors with 136
  documents, 1849 links, 12 diagrams).
- Authority Control Center OIDC federation local S1 staging launcher and S2
  client-secret file implemented and tested locally, 2026-12-30 (no staging
  execution or production): `AUTHORITY_PRO_MODE=staging` is a fail-closed local
  staging launcher/datasource path (loopback `AUTHORITY_PRO_DB_HOST=127.0.0.1`,
  explicit decimal port 1–65535, absolute runtime DB credential file, HTTPS
  public URL, exact trusted-proxy allow-list, valid worker ID, fixed
  `authority_pro_staging` database, `AUTHORITY_PRO_DATABASE` and environment
  secrets refused, staging keys refused outside staging mode, OIDC prevalidation
  and runtime-role datasource/schema verification before Spring, locked
  production Spring profile, `STAGING_STARTUP_REFUSED` without echoed paths or
  values, no staging DB migration/bootstrap at that S1/S2 snapshot). `AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE`
  adds the S2 credential-file secret source with exactly one of the environment
  secret or file allowed (absolute regular non-symlink bounded UTF-8 file,
  1–4096 bytes, optional single trailing LF/CRLF, no whitespace/control
  characters, at most 512 characters, no value or path echo). Local
  verification: nine new tests (`OidcSettingsTest` +3, `LocalDatabaseInputTest`
  +3, `SkeletonSettingsTest` +3) plus packaged staging/secret-file refusal
  assertions; backend clean verify 610 unit/architecture/contract tests and 8
  packaged integration tests, Spotless clean (403 Java files), JaCoCo 72.01%
  line / 68.49% branch. Named limits: staging execution is NOT EXECUTED; live
  on-staging qualification of S1/S2 and readiness gates S0/S3/S4/S5 remain NOT
  MET; no staging DB migration/bootstrap at that S1/S2 snapshot (local-only bootstrap added later the same day, above); `AUTHORITY_PRO_MODE=production` still
  fails closed with `MODE_INVALID`, hardening gate G2 remains NOT MET and
  ADR-0015 option B keeps the main database at V1; no production activation,
  key-rotation drill, OIDC audit writer, metric or log; no staging/main/production
  host, secret or database was contacted; commit `ec3adce` was pushed to
  `origin main` on 2026-12-30 and Foundation run `52695091948` at `ec3adce`
  passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`;
  remote backend log reports 610 unit, architecture and contract tests and 8
  packaged integration tests with BUILD SUCCESS and coverage checks met, remote
  frontend 174 tests across 23 files, remote documentation 0 errors with 135
  documents, 1819 links, 12 diagrams and 428/428 tooling tests at that date, remote migrations
  V1–V14 with OutboxQualification 16/16, WorkflowQualification 12/12 and
  PITR_VALIDATION_OK, and security passed). This remote run qualifies only the
  committed local S1/S2 snapshot; staging execution remains NOT EXECUTED and
  the named limits above are unchanged.
- Control Center runtime bootstrap alert-rules and local routing slice W6,
  2026-12-30, remotely qualified 2026-12-31 (no activation): `deploy/observability/prometheus-rules.yml`
  adds nine bootstrap alert rules (twenty-seven total: six infrastructure, twelve
  runtime and nine bootstrap) for the inert W2/W5 bootstrap metrics: refresh,
  command and telemetry revocation purges at `critical`, refresh/command/telemetry
  failure counts at least three over fifteen minutes at `warning` (approximating
  the W2/W5 in-process consecutive-failure alerts), refresh clock skew
  `CC.SIGNATURE_TIMESTAMP_SKEW`, key-history failure and offline window below
  7200 seconds gated on a last successful refresh at `warning`, all with `for: 5m`.
  `deploy/observability/prometheus-scrape.example.yml` adds loopback Alertmanager
  `127.0.0.1:9093`; new `deploy/observability/alertmanager.example.yml` routes
  `critical` and `warning` alerts only to loopback webhook receivers
  `127.0.0.1:9099/authority-pro/alerts/{critical,warning}` with `send_resolved: true`
  and no non-loopback URL. `HttpBoundaryTest` excludes conditional `hikaricp_*` and
  `authority_bootstrap_*` families from the skeleton scrape assertion; new
  `BootstrapAlertRulesMetricsTest` feeds `BootstrapRefreshObservability` and
  `RuntimeCommandObservability` into a `PrometheusMeterRegistry` and verifies every
  bootstrap family referenced by the rules exists; `tools/observability.test.mjs`
  now has 8 tests. Local verification: 1 new backend test; backend clean verify
  643 unit/architecture/contract tests and 8 packaged integration tests, Spotless
  clean (411 Java files), JaCoCo 73.34% line / 69.45% branch; root `npm test`
  444/444 at the current tree (including hosted-staging preparation tests); documentation validation 0 errors (137 documents, 1873 links, 12
  diagrams). Named limits: rules and routing templates only; no Prometheus,
  Alertmanager, webhook listener or monitoring stack deployed or running; no
  activation, startup caller, poller, OS keystore/TPM, enrollment, key rotation,
  audit writer (ADR-0026 unchanged), domain/TLS/NTP operations, production
  launcher or ADR-0032 gate mapping; `pkcs12-dev` development/test only;
  production acceptance NOT MET; main database stays at V1; no schema, migration,
  manifest, dependency, container or deployment change. ADR-0036 and ADR-0038
  (§20) record the slice. Remote verification: commit `77e6854` was pushed to
  `origin main` on 2026-12-31 and Foundation run `52906268019` at `77e6854`
  passed all five jobs on 2026-12-31 (confirmed with `gh run watch --exit-status`;
  remote backend log reports 643 unit/architecture/contract tests and 8 packaged
  integration tests, remote frontend reports 174 tests across 23 files, and
  remote documentation reports 0 errors with 137 documents, 1873 links,
  12 diagrams and 444/444 tooling tests).
- Control Center runtime bootstrap command/telemetry observability slice W5,
  2026-12-30 (local validation only, no activation): `RuntimeCommandObservability`
  adds sanitized allowlisted structured SLF4J events on
  `com.authoritypro.platform.runtime.bootstrap`, bounded-label Micrometer
  counters (`authority.bootstrap.commands.attempts`, `commands.failures`,
  `commands.pulled`, `commands.reported`, `commands.skipped`, `commands.purges`,
  `telemetry.attempts`, `telemetry.failures`, `telemetry.purges`), last-success
  epoch gauges (`commands`/`telemetry.last.success.epoch.seconds`) and local
  in-process alerts (`REVOCATION_PURGE`, `REPEATED_COMMAND_FAILURES`,
  `REPEATED_TELEMETRY_FAILURES` at three consecutive failures), with reason
  allowlist/`OTHER` normalization, HTTP class tags, health allowlist and clamped
  counters. `RuntimeCommandScheduler` reports bounded events with consecutive
  failure counts after scheduling the next tick and contains observability
  exceptions so rescheduling is never disturbed; `RuntimeBootstrapConfiguration`
  wires the adapter with the optional `MeterRegistry` and remains inert (never
  started, no caller). Command ids, payloads, signatures, tokens, key material
  and cache contents never reach logs or tags. Local verification: 8 new tests
  (`RuntimeCommandObservabilityTest` 6, `RuntimeCommandSchedulerTest` +2);
  backend clean verify 642 unit/architecture/contract tests and 8 packaged
  integration tests, Spotless clean (410 Java files), JaCoCo 73.34% line /
  69.45% branch. Named limits: observability slice only; no activation, startup
  or scheduled caller, poller, OS keystore/TPM, enrollment, key rotation, audit
  writer (ADR-0026 unchanged), domain/TLS/NTP operations, production launcher or
  ADR-0032 gate mapping; `pkcs12-dev` development/test only; production
  acceptance NOT MET; main database stays at V1; no schema, migration, manifest,
  dependency, container or deployment change. ADR-0036 and ADR-0038 (§19) record
  the slice; Remote verification: commit `b5329e2` was pushed to `origin main` on 2026-12-30 and Foundation run `52739620534` at `b5329e2` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 642 unit/architecture/contract tests and 8 packaged integration tests).
- Control Center runtime bootstrap command/telemetry wiring slice W4,
  2026-12-30 (local validation only, no activation): `RuntimeBootstrapConfiguration`
  conditionally exposes a `RuntimeCommandProcessor` bean and an inert
  never-started `RuntimeCommandScheduler` bean only when bootstrap is configured
  with a runtime `DataSource`; both are absent when disabled or without the
  datasource. The scheduler is a two-stream orchestrator (default commands 60 s,
  telemetry 5 min) with immediate first tick, one in-flight call per stream,
  fixed-delay reschedule after completion, snapshots, `IDLE`/`RUNNING`/`STOPPED`
  modes, exceptions contained as `INTERNAL_ERROR:<exception>` and a clean stop
  interrupting both streams without touching the cache. No startup caller,
  poller, telemetry sender or activation. Local verification: 6 new tests
  (`RuntimeCommandSchedulerTest` 6) plus extended
  `RuntimeBootstrapConfigurationTest` assertions; backend clean verify 634
  unit/architecture/contract tests and 8 packaged integration tests, Spotless
  clean (408 Java files), JaCoCo 73.00% line / 69.15% branch. Named limits:
  inert wiring only; no OS keystore/TPM, enrollment, key rotation, audit writer
  or audit root edge (ADR-0026 unchanged), domain/TLS/clock operations,
  production launcher or ADR-0032 gate mapping; `pkcs12-dev` development/test
  only; production acceptance NOT MET; main database stays at V1; no schema,
  migration, manifest, dependency, container or deployment change. ADR-0036 and
  ADR-0038 (§18) record the slice; remote verification: commit `2a9fba1` was pushed to `origin main` on 2026-12-30 and Foundation run `52733153281` at `2a9fba1` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 634 unit, architecture and contract tests and 8 packaged integration tests).
- Control Center runtime bootstrap command/telemetry library slice W3,
  2026-12-30 (local validation only, no activation): library
  `com.authoritypro.controlcenter` adds signed POST
  (`RuntimeBootstrapClient.signedPost`, Ed25519 over method/path/timestamp/body
  hash and JSON content type), `RuntimeCommandProcessor` (delivered-command
  envelope/key/signature/binding/allowlist/expiry verification, local
  `HEALTH_CHECK`/`SYNC_NOW`/`COLLECT_TELEMETRY` execution, signed result POST,
  closed telemetry snapshot and `sendTelemetry` with 403 purge handling) and
  `CommandLedger` (atomic `commands-ledger.json` v1 idempotency outcomes,
  retry of unreported results without re-execution, redelivery skip). No
  Spring bean, scheduler, poller, caller or activation. Local verification:
  16 new tests (`RuntimeCommandProcessorTest` 15, `RuntimeBootstrapClientTest`
  +1); backend clean verify 628 unit/architecture/contract tests and 8
  packaged integration tests, Spotless clean (406 Java files), JaCoCo 72.72%
  line / 69.08% branch. Named limits: inert library only; no OS keystore/TPM,
  enrollment, key rotation, audit writer or audit root edge (ADR-0026
  unchanged), domain/TLS/clock operations, production launcher or ADR-0032
  gate mapping; `pkcs12-dev` development/test only; production acceptance NOT
  MET; main database stays at V1; no schema, migration, manifest, dependency,
  container or deployment change. ADR-0036 and ADR-0038 (§17) record the
  slice; Remote verification: commit `804c6dd` was pushed to `origin main` on 2026-12-30 and Foundation run `52722333337` at `804c6dd` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 628 unit/architecture/contract tests and 8 packaged integration tests).
- Control Center runtime bootstrap refresh slice W2, 2026-12-29 (local
  validation only, no activation): library `com.authoritypro.controlcenter`
  now treats only explicit `ACTIVE`/`RETIRED` keys as trust anchors
  (`TRUST_ANCHOR_STATUSES`, `TrustedKey.trustAnchor()`,
  `BootstrapVerifier` filtering, `RuntimeBootstrapClient.refresh()`
  refusing any null or non-trust-anchor key-history entry with
  `KEY_HISTORY_INVALID` and keeping the cache). Runtime root adds
  `BootstrapRefreshPolicy` (schedule / stop on four revocation purge codes /
  pause on `CC.SIGNATURE_TIMESTAMP_SKEW`; next attempt at `refreshAfter`
  with 60-second floor and 0–60-second jitter; failure backoff 1/5/15/60
  minutes capped before an open `offlineCacheUntil`),
  `BootstrapRefreshObservability` (allowlisted SLF4J line, sanitized event,
  bounded-label counters `authority.bootstrap.refresh.attempts`,
  `refresh.failures`, `key.history`, `purges`, gauges `cache.age.seconds`,
  `offline.remaining.seconds`, `last.success.epoch.seconds`, local alerts
  `REVOCATION_PURGE`, `CLOCK_SKEW`, `KEY_HISTORY_UNAVAILABLE`,
  `REPEATED_REFRESH_FAILURES` at three failures,
  `OFFLINE_WINDOW_BELOW_2H` below 7 200 seconds; no payload, token, key
  material or cache content) and `BootstrapRefreshScheduler` (immediate
  startup attempt, jittered refresh, bounded backoff, single-flight
  coalescing, revocation stop with local alert, clock-skew pause until
  explicit `confirmTimeSynchronized()`, `stop()` interrupting a wait
  without purging the cache); `RuntimeBootstrapConfiguration` exposes it as
  a conditional bean only when bootstrap is configured, inert and never
  started, with no caller. Local verification: 21 new tests
  (`BootstrapRefreshPolicyTest` 5, `BootstrapRefreshObservabilityTest` 5,
  `BootstrapRefreshSchedulerTest` 9, `RuntimeBootstrapClientTest` +2) plus
  extended `RuntimeBootstrapConfigurationTest` cases; backend clean verify
  601 unit/architecture/contract tests and 8 packaged integration tests,
  Spotless clean (401 Java files), JaCoCo 71.95% line / 68.21% branch.
  Named limits: no OS keystore/TPM, enrollment, key rotation, audit writer
  or audit root edge (ADR-0026 unchanged), domain/TLS/clock operations,
  production launcher or ADR-0032 gate mapping; `pkcs12-dev` development/test
  only; production acceptance NOT MET; main database stays at V1; no schema,
  migration, manifest, dependency, container or deployment change. ADR-0036
  and ADR-0038 (§16) record the slice; remote verification: commit `c7f94d8` was pushed to `origin main` on 2026-12-29 and Foundation run `52545604860` at `c7f94d8` passed all five jobs on 2026-12-29 (confirmed with `gh run watch --exit-status`; remote backend log reports 601 unit/architecture/contract tests and 8 packaged integration tests).
- Control Center runtime bootstrap wiring W1, 2026-12-29 (owner instruction
  "go perimetre w1"; local validation only, no activation): runtime root
  `com.authoritypro.platform.runtime.infrastructure.bootstrap` adds
  fail-closed `BootstrapSettings` over twelve allowlisted
  `AUTHORITY_PRO_BOOTSTRAP_*` environment keys (HTTPS base URL except
  loopback HTTP, installation/instance/customer/edition/environment binding,
  absolute cache path, key provider, keystore path/password, optional alias
  and bounded timeout; refusal `BOOTSTRAP_CONFIGURATION_INVALID`, password
  never echoed), the `InstallationKeyProvider` abstraction (public key,
  opaque in-process signing key, SPKI base64, fingerprint; no key
  serialization), a development-only `pkcs12-dev` provider storing raw
  PKCS#8 and SPKI as two PKCS#12 secret entries with load-time pair
  verification (`BOOTSTRAP_KEY_UNAVAILABLE`), and
  `RuntimeBootstrapConfiguration` conditional on `DataSource` exposing the
  `RuntimeBootstrapClient` bean only when configured (disabled by default,
  no caller, no startup or scheduled refresh, no observability/audit,
  licence/entitlement facts informational only). `AuthorityProApplication`
  allowlists the bootstrap environment keys and maps configured values into
  locked `authority.bootstrap.*` properties. Local verification: 23 new tests
  (`BootstrapSettingsTest` 9, `Pkcs12DevInstallationKeyProviderTest` 8,
  `RuntimeBootstrapConfigurationTest` 5, one `SkeletonSettingsTest` case);
  backend clean verify 580 unit/architecture/contract tests and 8 packaged
  integration tests, Spotless clean (395 Java files), JaCoCo 71.11% line /
  67.57% branch. Named limits: development-only PKCS#12 keystore, no OS
  keystore/TPM, enrollment, rotation, scheduling, key-status policy,
  observability/audit, domain/TLS/clock operations or ADR-0032 gate mapping;
  production acceptance NOT MET; main database stays at V1; no schema,
  migration, manifest, dependency, container or deployment change. Commit
  `b38c396` was pushed to `origin main`; Foundation run `52531523668` at
  `b38c396` passed all five jobs on 2026-12-29 (confirmed with
  `gh run watch --exit-status`; remote backend log reports 580
  unit/architecture/contract tests and 8 packaged integration tests). ADR-0036
  and ADR-0038 (§15) record the slice.
- Control Center runtime bootstrap client library, 2026-12-25 (inert Java
  package under owner instruction "suite logique puis on implement le
  necessaire dans legacy et pro"): `com.authoritypro.controlcenter` outside
  the five closed roots implements the L17/CC-ADR-027 protocol only — JDK
  Ed25519/SHA-256 canonical JSON, SPKI fingerprint, signed installation GET,
  key-history fetch, bootstrap envelope and licence/entitlement document
  verification, binding, freshness and anti-replay checks, atomic cache with no
  private key, purge on four 403 revocation codes and fail-closed offline
  licence/entitlement evaluation. Caller supplies base URL, installation id,
  private key, cache path, expected binding, timeout, clock and transport;
  HTTPS is required except loopback HTTP and redirects are refused. ADR-0036 is
  PROPOSED (acceptance not recorded) and records the capability as IMPLEMENTED
  IN PART (unwired); no Spring bean, environment or system-property read,
  startup or scheduled refresh, API, schema, migration, manifest, dependency,
  container or database change. Local verification: `RuntimeBootstrapClientTest`
  37 tests; local backend clean verify at that lot 483 earlier unit/architecture/contract tests and
  8 packaged integration tests, Spotless clean (365 Java files) and JaCoCo met
  (68.82% line / 65.66% branch); root `npm test` 428/428 and `npm run
  check:docs` 0 errors (138 documents, 1959 links, 13 diagrams). Named limits:
  key history is unsigned over TLS; key status is stored but no separate
  revocation/pinning policy is enforced; no OS keystore/TPM, enrollment, key
  rotation, logging, metrics, audit, scheduling or gate mapping; ADR-0032 gates
  remain NOT IMPLEMENTED; main database stays at V1; Remote verification: initial Foundation run `51769582712` at `88af284` failed only the security job on a gitleaks false positive in a test-only PEM header literal; the fixture-only fix commit `2ed8762` splits that literal, and Foundation run `51770587616` at `2ed8762` passed all five jobs on 2026-12-25 (confirmed with `gh run watch --exit-status`; remote backend log reports 483 unit/architecture/contract tests and 8 packaged integration tests).
- Control Center runtime bootstrap residual design, 2026-12-25 (documentation
  and governance only, owner instruction "termine tt ca"): ADR-0036 is
  ACCEPTED for the inert library scope only; residual subjects are recorded
  in ADR-0038 as an ACCEPTED AS DESIGN BASELINE, NOT IMPLEMENTED model:
  OS/TPM/keystore private-key custody, one-time `CCENR-` token enrollment,
  staged installation-key rotation and backup/recovery, jittered single-flight
  refresh scheduling with bounded backoff and revocation purge, `ACTIVE` and
  `RETIRED` historical key-status policy, non-secret logs/metrics/alerts and
  local audit, HTTPS domain/TLS/NTP clock operations and an explicit
  production acceptance gate (NOT MET). No code, configuration, schema,
  migration, manifest, dependency, container, workflow or deployment change;
  ADR-0032 gates remain NOT IMPLEMENTED; main database stays at V1. Unrelated
  OIDC/V14 worktree changes present during this pass were neither modified nor
  committed. Prior L17 library local/remote evidence (483
  unit/architecture/contract tests, 8 packaged integration tests, run
  `51770587616` at `2ed8762`) is unchanged.
- UI/DX socle lot, executed 2026-12-25 (frontend and documentation only,
  owner instruction): `docs/05-UI-PLATFORM/UI-CONSTITUTION.md` rewritten in
  place as the standing UI reference for business-module screens (decision
  status APPROVED AS THE STANDING UI REFERENCE, implementation IMPLEMENTED IN
  PART; Fifteen-article structure covering direction, tokens, typography,
  color and icons, layout, motion, glass, accessibility, shared toolkit
  contracts, page patterns, security, Angular conventions, the module UI
  playbook, acceptance and amendments) and the design system received a dated
  update. First two shared contracts implemented and unit-tested under
  `frontend/src/app/ui/`: `app-button` (primary/secondary/ghost/danger
  variants, native type, small, block, disabled, busy with spinner and
  width-preserving hidden label, forwarded `aria-label`, `aria-pressed`,
  `aria-expanded`, `aria-controls`; 8 tests) and `app-status` (neutral, info,
  success, warning, error tones, each with an inline SVG glyph marked
  `aria-hidden`, caller-set `role="status"` or `role="alert"`; 7 test cases
  including one per tone). Adopted without redesign in login, shell, tenants,
  audit, inventory, overview and preferences; feature-local ghost/secondary
  action button CSS removed and touched radii/chips moved to component tokens.
  Local verification: frontend `npm run lint`, `npm run format:check`,
  `npm run test:coverage` (167 tests across 23 files; 100% on `app/ui/charts`,
  `app/ui/button` and `app/ui/status`; overall 93.32% / 86.06% / 99.57% /
  93.87%, thresholds unchanged) and `npm run build` green. No backend,
  dependency, schema, migration, container or database change; the main
  database stays at V1. Named limits: the Input/Field, Table, Tenant selector,
  Navigation and Dialog contracts remain unimplemented; no rendered browser
  acceptance, screenshot, contrast measurement, zoom or target-size check
  exists. Remote verification: CI run 51759226074 at `6613af9` passed all five
  jobs on 2026-12-25 (remote frontend log: 167 tests passed, overall 93.32% /
  86.06% / 99.57% / 93.87%).
- Level D entry decision brief, prepared 2026-12-24 (documentation only, no
  decision, no code): `docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md`
  restates the blueprint §23 entry conditions ("C approved; ADR-0006 durable
  mechanism selected"), the dated state of Levels A–C, the ADR-0006 deferral
  (option C, 2026-12-22) and the approved ADR-0031 boundary, and records three
  options with a recommendation only (option A: record the bounded Level C
  exit as sufficient for the entry condition and authorize the bounded
  ADR-0006 spike tranche of `docs/03-CORE/OUTBOX-DECISION-DOSSIER.md` §5;
  option B: design-first opening, no spike, no code; option C: keep the
  deferral). Level D stays NOT STARTED and not opened, ADR-0006 stays
  PROPOSED, no mechanism is selected, no spike is authorized and no Level D
  design, code, dependency, schema, migration, container or database action
  exists; main database at V1. Documentation only: no test count changes;
  local documentation validation 0 errors (127 documents, 1646 links,
  12 diagrams). Remote verification: CI run 51519534664 at `93212c2` passed
  all five jobs on 2026-12-24.
- Level A closure and Level D entry — owner decisions recorded 2026-12-24
  (documentation only, no spike execution), on the owner instruction "option
  a , et fait le necessaire pour cloturer le socle": Level A is recorded
  closed at bounded-closure level on the basis of the bounded closure record
  approved 2026-12-17 (`docs/15-FOUNDATION-9.5/CLOSURE-DECISION-BRIEF.md`
  §6.1 item 30) with D1–D5 and the §6 named limits unchanged (H09 deferred
  and required before any production opening; real-volume acceptance withheld
  until a real-volume archive exists; Standard/PITR conditional; main database
  at V1; no execution authorized, no risk closed); option A of the Level D
  entry decision brief
  (`docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md` §4): the
  bounded Level C exit is accepted as "C approved" with its ten named limits
  unchanged, Levels A–C are approved or closed at their recorded
  bounded/design levels (ADR-0031 §10), the bounded ADR-0006 spike tranche is
  authorized as one isolated execution lot on disposable database
  `authority_pro_ld_spike` (test-scoped code only, option 1 adapter in test
  scope only, spike-only parameters, twelve evidence rows of the outbox
  dossier §5) and NOT executed, ADR-0006 stays PROPOSED, no mechanism is
  selected, Level D status becomes "OPEN — ADR-0006 spike authorized" with
  exit evidence NOT MET, and every later Level D increment requires its own
  explicit owner go. No code, dependency, schema, migration, container,
  database, key, secret, ceremony, manifest, workflow or CI change beyond
  documentation; main database at V1; five roots, single edge and manifest
  `0.1.0` unchanged. Documentation only: no test count changes; local
  documentation validation 0 errors (138 documents, 1959 links, 13 diagrams).
  Remote verification: CI run 51526062946 at `2d0db4c` passed all five jobs on
  2026-12-24.
- ADR-0006 spike executed, 2026-12-24 (test-scoped evidence only, no mechanism
  selected): on the owner instruction "go pour le spike ADR-0006 dans le cadre
  fixé : base jetable authority_pro_ld_spike, code test-scope uniquement, puis
  record de preuve daté", the bounded ADR-0006 spike tranche authorized the
  same day was executed as one isolated run
  (`f89ac7af-7edf-4f48-892b-7214af01c209`) on the disposable database
  `authority_pro_ld_spike`, created and dropped by the guarded tool
  `npm run spike:adr0006`; main database never opened and verified unchanged
  at V1, other database identities and protected containers unchanged.
  Versions: PostgreSQL 16.16, Spring Boot 4.1.4, Spring Modulith 2.1.3, Spring
  JDBC 7.0.12, Flyway 12.4.0, Java 21.0.13+9-LTS. Option 1 (Spring Modulith
  2.1.3 JDBC event registry with a spike-only `tenant_id`/RLS adapter): PASS
  rows 1–5, 11, 12; FAIL rows 6–10. Option 2 (spike-owned explicit outbox):
  PASS all 12 rows. Evidence record:
  `docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md` lists the
  retained test-only evidence. ADR-0006 stays PROPOSED, no mechanism is
  selected, Level D stays OPEN at entry gate only with exit evidence NOT MET;
  nothing is kept in production paths; backend counts unchanged (405
  unit/architecture/contract and 8 packaged), root tool suite 413/413 (7 new
  spike tool tests), local documentation validation 0 errors (129 documents,
  1691 links, 12 diagrams). Remote verification: CI run 51569324070 at
  `6a958de` passed all five jobs on 2026-12-24.
- ADR-0006 option 2 selected and production-readiness programme authorized,
  2026-12-24 (decision record; implementation NOT IMPLEMENTED): on the owner
  instruction "fait tt apart le H09 pour passer a la production proproment"
  with recorded answers (option 2 outbox explicite; valeurs du spike; préparer
  sans déployer; Standard/PITR maintenant, volumes réels reportés), the dated
  decision record `docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`
  selects option 2 explicit transactional outbox (ADR-0006 ACCEPTED; option 1
  PASS rows 1–5, 11, 12 / FAIL rows 6–10, option 2 PASS all 12 rows in run
  `f89ac7af-7edf-4f48-892b-7214af01c209`; spike stays test-scoped evidence
  only), decides the outbox/inbox contract §9 owner gates with production
  parameters equal to the spike values (8 attempts, 1 s initial delay, 5 min
  delay cap, 30 s lease, 1 h publication retention, 24 h inbox retention, 1 h
  replay window, replay budget `MAX_ATTEMPTS × (replay_count + 1)`, explicit
  allowlisted consumers, per-tenant/aggregate/consumer ordering, token
  fencing, audited replay, retention guards, unchanged framework versions, no
  new framework dependency) and authorizes production-readiness increments
  P1–P5 (durable publication runtime; scheduler primitive, worker identity,
  command idempotency and observability; COMMANDER and workflow runtime;
  production hardening prepare-without-deploying with Standard/PITR designed
  and validated on a disposable database and real-volume acceptance withheld;
  Level D exit evidence and final review). H09 stays excluded and deferred; no
  deployment or installation; main database stays at V1; exit evidence NOT
  MET. Documentation only: no code, schema, migration, container, database,
  secret or CI workflow change; backend counts unchanged (405
  unit/architecture/contract and 8 packaged), root tool suite 413/413, local
  documentation validation 0 errors (138 documents, 1959 links, 13 diagrams).
  Remote verification: CI run 51581151348 at `4befe6a` passed all five jobs on
  2026-12-24.
- Level D exit evidence, final audit and release record P5 recorded on
  2026-12-24 (bounded exit, not deployed): the new
  [Level D exit evidence and release record](../19-LEVEL-D-EXECUTION/04-LEVEL-D-EXIT-EVIDENCE-AND-RELEASE-RECORD.md)
  maps blueprint §23 exit items to P1–P3 qualified runtime evidence, P4
  prepared deployment assets and disposable Standard/PITR validation, records
  the final architecture/safety/tooling audit and the named limits, and states
  that the release record is BOUNDED, NOT DEPLOYED and not a published
  production artifact. Local `npm test` passes 428/428 and documentation
  validation 0 errors (138 documents, 1959 links, 13 diagrams); no backend or
  frontend source changed after P3 commit `c934dfc`; main `authority_pro` stays
  at V1 and was never opened; no secret, server, production container, shared
  cluster or deployment was touched; H09 stays excluded and deferred;
  real-volume acceptance stays withheld; Level E is not started or opened.
  Remote final CI evidence: Foundation run `51658848129` at `d774f82` passed
  all five jobs on 2026-12-24 (documentation, frontend, security, backend,
  migrations with V1–V13/outbox/workflow and PITR); P4/PITR qualification run
  `51657387481` at `7ff5c2e` also passed all five jobs on 2026-12-24.
- Production hardening preparation and disposable Standard/PITR validation P4
  landed locally on 2026-12-24 (prepared, not deployed): `deploy/` holds
  template-only nginx TLS/reverse-proxy, hardened systemd service/environment
  and unenabled base-backup timer, PostgreSQL 16.16 PITR configuration,
  loopback-only `scram-sha-256` `pg_hba`, role bootstrap, fail-closed
  no-overwrite WAL push/fetch and base-backup scripts and read-only archive
  health query; `tools/deploy-assets.test.mjs` has 9 tests; `tools/pitr-validation.mjs`
  (6 tests) validated the Standard/PITR design on disposable pinned
  PostgreSQL 16.16 `--network none` containers (`PITR_VALIDATION_OK`: 7 archive
  files, manifest true, inclusive LSN and time restores to markers `A,B` only,
  missing/corrupt WAL blocked promotion; containers and temp dirs removed); the
  CI `migrations` job runs the tool after migration qualification while keeping
  five jobs; root `npm test` passes 428/428; no backend code changed (446
  unit/architecture/contract and 8 packaged tests). No deployment, installation,
  activation, secret, production archive, monitoring or host change occurred;
  ADR-0015 option B stays in force, main `authority_pro` stays at V1 and was
  never opened, no shared or project container was touched, H09 stays excluded
  and deferred, real-volume acceptance stays withheld, at P4 completion P5 was not started and Level D exit evidence was NOT MET;
  the P5 entry below records the bounded exit. Local documentation validation
  0 errors (138 documents, 1959 links, 13 diagrams). Remote qualification: initial P4 commit `1022647`
  (run `51655289385`): documentation, frontend and security passed; backend and
  migrations stopped at Java setup on external Adoptium API HTTP 403
  (temporarily offline during a security incident) before backend or PITR
  steps ran. CI-only commit `7ff5c2e` adds a probe and, only while
  `api.adoptium.net` is unavailable, installs pinned Temurin 21.0.13+9 from its
  official GitHub release verified by SHA-256; Foundation run `51657387481` at
  `7ff5c2e` passed all five jobs on 2026-12-24 including backend (446 + 8),
  V1–V13/`OutboxQualification` (16)/`WorkflowQualification` (12) and remote
  disposable PITR validation (`PITR_VALIDATION_OK`: 5 archive files, manifest
  true, markers `A,B`, missing/corrupt WAL blocked; LSN `0/4000170`, time
  `2026-12-24T20:00:39.282Z`).
- Durable workflow runtime P3 implemented locally and remotely qualified on
  disposable databases (CI run `51643442784` at `c934dfc`, all five jobs passed),
  2026-12-24: `V13__runtime_workflow_runtime.sql` adds six owner-owned
  forced-RLS tables (`workflow_definition`, `workflow_definition_step`,
  `workflow_instance`, `workflow_history`, `workflow_compensation`,
  `workflow_step_receipt`; twelve runtime tables in total) with `tenant_scope`
  policies and least-privilege grants to `authority_pro_runtime`. The
  framework-free domain and `JdbcWorkflowRuntime` implement the Runtime-root
  durable workflow runtime under ADR-0031: immutable versioned definitions with
  publication-time handler coverage, idempotent lifecycle commands through
  `CommandIdempotency`, per-step authorization, transactional effects receipt
  and duplicate-effect skip, bounded retries/backoff with lease tokens and
  stale-worker fencing, approval gates, suspend/resume, cancel, reverse-order
  compensation, persistent history, nine safe lifecycle outbox events (no
  payload/secrets) and side-effect-free simulation with authorization and tenant
  isolation; the scheduler refresh includes workflow `next_action_at`.
  `RuntimeMetrics` adds workflow failure/resume counters (9 counters, 5 gauges)
  and two alerts (18 total). Local `check:backend` clean verify passes 446
  unit/architecture/contract and 8 packaged tests, Spotless clean and JaCoCo
  met; guarded `WorkflowQualification` (12 tests), updated
  `OutboxQualification`, `CiMigrationQualification` V1–V13 and
  `OutboxArchitectureTest` workflow write confinement are wired into the CI
  migrations job. Local qualification was not executed against the shared
  workstation cluster; main `authority_pro` stays at V1 and was never opened;
  no new root, export, HTTP surface, permission or manifest field; H09 stays
  excluded and deferred; P4–P5 not started; no deployment; real-volume
  acceptance withheld; Level D exit evidence NOT MET. No new document; local
  documentation validation 0 errors (138 documents, 1959 links, 13 diagrams);
  tool suite 413/413.
- Scheduler, command idempotency and runtime observability P2 implemented
  locally and remotely qualified on disposable databases, 2026-12-24: V12 adds owner-owned
  forced-RLS `runtime.command_idempotency`; `JdbcCommandIdempotency`
  authorizes before every lookup and replay, claims one key per tenant, actor,
  contract and key, applies effects, audit and publication with the minimal
  result in one transaction, replays committed results, rejects conflicting
  version/scope/fingerprint, fails closed when unavailable and releases claims
  on rollback; `JdbcRuntimeScheduler` is the single owner of
  `runtime.work_schedule` with metadata-only due-tenant scanning and
  budget/blocking-aware refresh; `WorkerIdentity` binds the technical scheduler
  actor; `RuntimeMetrics` exposes 7 counters and 5 gauges with bounded labels
  only and ten new runtime alert rules (16 total), all present in the loopback
  scrape. Local backend clean verify passes 440 unit/architecture/contract and
  8 packaged tests, Spotless clean, JaCoCo met; guarded `OutboxQualification`
  (16 tests) and `CiMigrationQualification` (V1–V12) passed in remote
  Foundation CI run `51622161106` at commit `bba6878` on 2026-12-24 (all five
  jobs passed); the first P2 run `51620424987` at `b9f44ea` exposed a fixture
  duplicate-key conflict on expired-key re-execution fixed in `62bf480`, and
  the second run `51621403220` at `62bf480` exposed a missing fixture
  `UPDATE` grant fixed in `bba6878`. Main database stays at V1; no deployment;
  exit evidence NOT MET.
- Durable publication runtime P1 implemented locally and remotely qualified on
  disposable databases, 2026-12-24: schema migration
  `V11__runtime_durable_publication.sql` adds the owner-owned `runtime` schema
  with five forced-RLS tables (`outbox_event`, `outbox_delivery`, `inbox`,
  `replay_audit`, `work_schedule`), tenant policies, a single
  `scheduler_metadata_read` policy on `work_schedule`, and least-privilege
  grants to `authority_pro_runtime`. Production code under
  `com.authoritypro.platform.runtime` adds the framework-free outbox domain
  contract, explicit allowlisted consumer registry, transactional publisher,
  transactional consumer inbox, token-fenced dispatcher, audited replay with
  active-membership check and rising replay budget, and retention sweep
  deleting only completed deliveries and orphan events; no framework registry
  runs on the production event path and roots, single edge, permissions,
  manifest `0.1.0` and packaged forbidden-library guard are unchanged. Local
  `npm run check:backend` clean verify on 2026-12-24 with sanitized environment:
  BUILD SUCCESS, 420 unit/architecture/contract and 8 packaged tests, Spotless
  clean, JaCoCo met. The CI migrations job creates disposable owner/runtime
  logins and runs `CiMigrationQualification` (V1–V11) then
  `OutboxQualification` (12 tests). Remote qualification passed on 2026-12-24 in
  Foundation CI run `51605181175` at commit `c06d1cd`: all five jobs passed, and
  the migrations job applied and validated V1–V11 then passed the 12-test
  `OutboxQualification` on disposable `authority_pro_ci`. The first P1 run
  `51604289681` at `3ba8388` failed because the V11 payload check evaluated
  `chr(0)` (`null character not permitted`); `c06d1cd` removed that expression
  because PostgreSQL text cannot contain NUL. Local qualification was not
  executed against the shared workstation cluster. `LocalDatabase` verifies the
  V11 runtime schema on the
  L06/L07/copy profiles; main `authority_pro` stays at V1 and was never opened.
  H09 remains excluded and deferred; P2–P5 not started; no deployment;
  real-volume acceptance withheld; Level D exit evidence NOT MET. No new
  document; local documentation validation 0 errors (129 documents, 1691 links,
  12 diagrams); tool suite 413/413.

- Any representative, database-backed or authenticated performance characteristic;
  the skeleton smoke covers probes and denials only.
- Authenticated browser journeys in CI, or against a main or production-like
  database: the 2026-12-01 run used the disposable `authority_pro_l07_ui_test`
  database through a local, owner-gated tool.

## Related documents

- [Baseline file inventory](BASELINE-FILE-INVENTORY.md)
- [Open risks and unknowns](OPEN-RISKS-AND-UNKNOWNs.md)
- [Foundation 9.5 adapted plan](FOUNDATION-9.5-ADAPTED-PLAN.md)
