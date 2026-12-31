# Authority Pro

Independent Angular + Spring Boot platform foundation. Business-neutral Thunder Core,
modular monolith, DDD, hexagonal architecture and Plugin-Based Components.

**Current state: L02, bounded closed L03, the L04 audit engine, the L05
identity/access surface, the L06 protected inventory and the L07 Angular
application are locally implemented and tested.** Main V1 has four empty technical
tables; L04–L06 run only against their isolated test databases (the L06 rerun
on 2026-12-03 used its retained V1–V10 history with the V5 script pinned).
The backend verifies 681 unit/architecture/contract tests and 8 packaged
integration tests locally (clean verify 2026-12-31 after the bounded FND-19
pure policy contract socle, adding ten tests: `PolicyEvaluatorTest` 9 and
`PolicyArchitectureTest` 1; 671 before that on 2026-12-31 after the bounded
FND-13 read-only availability projection socle, adding ten tests:
`AvailabilityProjectionTest` 9 and `AvailabilityArchitectureTest` 1; 661
before that on 2026-12-31 after the bounded FND-18 read-only configuration
socle, adding seven tests: `ConfigurationEngineTest` 6 and
`ConfigurationArchitectureTest` 1; 654 before that on 2026-12-31 after the
bounded FND-14 typed contract socle, adding eleven tests: `ContractEngineTest` 6,
`ContractPayloadShapeTest` 4 and `ContractArchitectureTest` 1; 643 before that
on 2026-12-30 after the inert W6 bootstrap alerting slice, adding one test:
`BootstrapAlertRulesMetricsTest`; 642 before that on 2026-12-30 after the inert L28 W5
command/telemetry observability slice, adding eight tests:
`RuntimeCommandObservabilityTest` 6 and `RuntimeCommandSchedulerTest` +2; 634
before that on 2026-12-30 after the inert L28 W4
command/telemetry wiring slice, adding six tests: `RuntimeCommandSchedulerTest`
6; 628 before that on 2026-12-30 after the inert L28 W3 command/telemetry
library slice, adding sixteen tests: `RuntimeCommandProcessorTest`
15 and `RuntimeBootstrapClientTest` +1; 612 before that on 2026-12-30 after the
local staging bootstrap increment, adding two tests: `LocalDatabaseInputTest` +1 and
`SkeletonSettingsTest` +1, plus extended packaged
`migrate-staging-local`/`verify-staging-local` refusal assertions; 610 before
that on 2026-12-30, adding nine tests for the local S1 staging launcher and S2
OIDC client-secret file: `OidcSettingsTest` +3, `LocalDatabaseInputTest` +3
and `SkeletonSettingsTest` +3, plus packaged staging/secret-file refusal
assertions; 601 before that on 2026-12-29, adding
twenty-one Control Center runtime bootstrap refresh (W2) tests; 580 before
that, adding twenty-three Control Center runtime bootstrap wiring (W1) tests;
557 before that, clean verify 2026-12-25, adding seventy-one
Authority Control Center OIDC federation tests; 483 earlier tests, adding
thirty-seven L17 Control Center runtime bootstrap client tests; 446 before
that, clean verify 2026-12-24, adding six P3 durable
workflow runtime tests; 440 before that, adding twenty P2 scheduler,
command idempotency and runtime observability tests; 420 before that, adding
fifteen P1 durable publication runtime tests; 405 before that, clean verify
2026-12-21, adding the
Level C P1/P4/P5/P6 release-gate tests; 397 before that, adding the Level C P2
trust-anchor drift-guard tests; 391 before that, adding the Level C P3
release-signing drift-guard tests; 387 before that, adding the Level C P10
inventory contribution projection tests; 385 before that, adding the Level C
P9 tuple loader, record validator, assembler and drift-guard tests; 364 before
that, adding the Level C P8 compiled-package contract test; 363 before that,
adding nine Level C
slices 1–4 audit-repair tests; 354 before that, adding sixteen Level C
slice-4 read-only provenance-verification tests; 338 before slice 4, which
added eleven Level C slice-3 read-only compatibility-evaluation and
technical-package-validation tests; 327 before slice 3, which added
twenty-four Level C slice-1
catalogue-record validator, capability-registry and classpath-loader
tests and twenty slice-2 read-only dependency-resolution, lifecycle-plan and
read-model tests; 307 before slice 2; 283 on 2026-12-16, including the copy-rehearsal
launcher selection guards; 281 on 2026-12-05, including the
attempt-admission facade/limiter, five session-lifetime tests, nine audit-store contract tests, the
contract-type capability fixture and ten control-plane audit contract tests;
257 earlier on 2026-12-05, 251 before that, 245 on 2026-12-04). Foundation run 47289429609 at `7e93b02` was confirmed
successful with `gh run watch` on 2026-12-04; it predates the local session-lifetime
correction and the H04 attempt-admission edge. Run 47509419764 at `058bedd` then
passed all five jobs on 2026-12-05 with 257 + 8 and the reconciled documents, so it
qualifies them and the earlier local audit-integrity and backup corrections. Foundation run 51019274143 at `361271b` passed all five jobs on 2026-12-22, confirmed with `gh run watch --exit-status`, including the restored frontend coverage gate; run 51052070837 at `bf1ab1e` then passed all five jobs on 2026-12-22 (attempt 2 after a transient Maven download failure in the backend job), qualifying the pinned PostgreSQL 16.16 local re-creation record; run 51061231633 at `78a9c09` passed all five jobs on 2026-12-22, qualifying the local Node 24.24.0 toolchain upgrade record; run 51066147621 at `da96ce0` passed all five jobs on 2026-12-22, qualifying the ADR-0006 deferral record (option C); run 51262629279 at `06eb46d` passed all five jobs on 2026-12-23, qualifying the dated status coherence annotations; run 51268277669 at `1c85d36` passed all five jobs on 2026-12-23, qualifying the U-04 audit retention decision dossier; run 51271244227 at `28e3b53` passed all five jobs on 2026-12-23, qualifying the U-04 option A decision record; run 51274729957 at `9be30e8` passed all five jobs on 2026-12-23, qualifying the U-04 decision propagation annotations; run 51278347406 at `9d8e0a5` passed all five jobs on 2026-12-23, qualifying the X-01 revisit update (five ADR-0015 preconditions restated, no reopening requested); run 51281517551 at `a7fcad1` passed all five jobs on 2026-12-23, qualifying the closing dated coherence notes (Phase 2 threat model, Phase 0 audit items 1 and 3, O10, ADR-0022); run 51290743032 at `cf60bea` passed all five jobs on 2026-12-23, qualifying the UI foundation lot (three-layer tokens, SVG chart primitives, overview charts); run 51301925940 at `8b4afb6` passed all five jobs on 2026-12-23, qualifying the constitution copy from legacy AUTHORITY (Graphite tokens, Geist fonts, five-role chart palette); run 51357653288 at `ec6cc79` passed all five jobs on 2026-12-23, qualifying the socle audit pass (frontend defect fixes, dated delivery notes, H09 runner kit); run 51519534664 at `93212c2` passed all five jobs on 2026-12-24, qualifying the Level D entry decision brief (documentation only, no decision); run 51526062946 at `2d0db4c` passed all five jobs on 2026-12-24, qualifying the owner option A record (Level A closure declaration, bounded ADR-0006 spike authorized, not executed); run 51569324070 at `6a958de` passed all five jobs on 2026-12-24, qualifying the bounded ADR-0006 spike execution and dated evidence record (test-scoped evidence only, no mechanism selected); run 51570241186 at `bdce3a6` passed all five jobs on 2026-12-24, qualifying the spike CI-run record; run 51581151348 at `4befe6a` passed all five jobs on 2026-12-24, qualifying the ADR-0006 option 2 selection and production-readiness programme authorization record. The Angular application
passes 152 unit tests across 21 files, also run in those checks, with the coverage
gate enforced locally and in CI. Authenticated browser journeys
remain local-only. The UI foundation lot executed on 2026-12-23 adds the
three-layer tokens in `frontend/src/styles.css` and the shared SVG chart
primitives (`app-bar-chart`, `app-donut-chart`) under `frontend/src/app/ui/charts/`,
wired to the real inventory numbers on the overview; rendered light/dark/Arabic
screenshots, contrast measurement and browser acceptance remain open. On owner
instruction, the graphic constitution was then copied from the legacy AUTHORITY
project on 2026-12-23: `frontend/src/styles.css` carries the Premium Glass
Graphite token layers (Graphite palette, lime functional accent, cyan
secondary, dark default and light overrides), Geist and Geist Mono are
self-hosted under `frontend/public/fonts/`, and the chart series use the legacy
five-role palette; browser acceptance stays open. A socle audit pass on
2026-12-23 fixed four small frontend defects (non-finite chart values, a
lookalike return-URL prefix, an undefined CSS token and inconsistent storage
access), aligned the frontend npm/Node metadata with the installed toolchain,
and added dated delivery notes to the MVP requirements, API and frontend
architecture documents; backend counts are unchanged. Level C is recorded as exited at bounded-implementation
level with the named limits of `docs/18-LEVEL-C-EXTENSIBILITY/01-LEVEL-C-EXIT-DECISION-BRIEF.md`
§3 (owner decision 2026-12-22, option A); the eight contracts stay
`À CONCEVOIR` as full contracts, no real key, anchor, signature or signed
artefact exists. On 2026-12-24 the owner closed Level A at bounded-closure
level (`docs/15-FOUNDATION-9.5/CLOSURE-DECISION-BRIEF.md` §6.1 item 30; D1–D5
and named limits unchanged: H09 deferred and required before any production
opening, real-volume acceptance withheld until a real-volume archive exists,
Standard/PITR conditional, main database at V1) and recorded option A of the
Level D entry decision brief: the bounded Level C exit counts as "C approved",
the bounded ADR-0006 spike tranche is authorized as one isolated execution lot
on disposable database `authority_pro_ld_spike` (test-scoped code only; inputs
named in `docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md` §4).
The bounded ADR-0006 spike was then executed on 2026-12-24 as one isolated
test-scoped run on the disposable database `authority_pro_ld_spike` (created
and dropped by the guarded tool `npm run spike:adr0006`; main database never
opened and unchanged at V1): option 1 (Spring Modulith 2.1.3 JDBC event
registry with a spike-only tenant_id/RLS adapter) passed rows 1–5, 11 and 12
and failed rows 6–10, option 2 (spike-owned explicit outbox) passed all 12
rows; evidence record
`docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`. On the same
day, under the owner instruction "fait tt apart le H09 pour passer a la
production proproment" (answers: option 2 outbox explicite; valeurs du spike;
préparer sans déployer; Standard/PITR maintenant, volumes réels reportés), the
owner selected **option 2 explicit transactional outbox** in the dated decision
record `docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`: ADR-0006
becomes ACCEPTED, the outbox/inbox contract §9 owner gates are decided with
production parameters equal to the spike values (8 attempts, 1 s initial
delay, 5 min delay cap, 30 s lease, 1 h publication retention, 24 h inbox
retention, 1 h replay window), and the production-readiness programme
increments P1–P5 are authorized (H09 excluded; prepare without deploying;
Standard/PITR designed and validated on a disposable database with real-volume
acceptance withheld). Increment P1 (durable publication runtime) is implemented
locally (schema V11 on disposable databases only, explicit allowlisted outbox
publisher, transactional consumer inbox, token-fenced dispatcher, audited replay
and retention sweep; guarded `OutboxQualification` and
`CiMigrationQualification` V1–V11 pass in remote CI run `51605181175` at
`c06d1cd` on the disposable database). Increment P2 (scheduler primitive, worker
identity, command idempotency and runtime observability) is implemented locally:
schema V12 `runtime.command_idempotency`, the single `JdbcRuntimeScheduler`
owning `work_schedule`, `WorkerIdentity` and coalescing misfire policy,
`JdbcCommandIdempotency` (authorization before lookup/replay, unique key claim,
atomic minimal result, conflict/fail-closed/rollback/retention semantics), and
bounded `RuntimeMetrics` without tenant labels plus ten runtime alert rules
(16 total, all present in the loopback scrape); local backend clean verify
passes 446 unit, architecture and contract tests and 8 packaged integration tests,
with guarded `OutboxQualification` (16 tests) and `CiMigrationQualification`
(V1–V12) passing in remote Foundation CI run `51622161106` at `bba6878` (all
five jobs passed on 2026-12-24, after two fixture-only fixes recorded in the
evidence matrix). Increment P3 (durable workflow runtime in the Runtime root) is
implemented locally: schema V13 adds six forced-RLS workflow tables
(`workflow_definition`, `workflow_definition_step`, `workflow_instance`,
`workflow_history`, `workflow_compensation`, `workflow_step_receipt`; twelve
runtime tables in total) with least-privilege runtime grants; `JdbcWorkflowRuntime`
is the sole durable-state writer with immutable versioned definitions and
handler coverage, command-idempotent lifecycle commands, per-step authorization,
transactional effects receipts that skip duplicate effects after retry or lease
recovery, bounded retries and backoff, lease/token fencing and recovery,
approval gates, suspend/resume and cancel, reverse-order compensation, persistent
history, safe lifecycle outbox events (no payload or secrets), and side-effect-free
simulation; `RuntimeMetrics` adds workflow failure and resume counters (9 counters,
5 gauges) and two alert rules (18 total); guarded `WorkflowQualification`
(12 tests) and the updated V1–V13 `CiMigrationQualification` passed in remote
Foundation CI run `51643442784` at `c934dfc` (all five jobs passed on
2026-12-24). Increment P4 (production hardening preparation, not deployed) adds
template-only nginx TLS/reverse-proxy, hardened systemd units and environment,
PostgreSQL 16.16 PITR configuration, fail-closed WAL/base-backup scripts and a
production hardening runbook; `tools/deploy-assets.test.mjs` (9 tests) and
`tools/pitr-validation.mjs` (6 tests, local disposable PostgreSQL 16.16
validation passed) are wired into the tool suite and CI migrations job without
deploying anything; Foundation run `51657387481` at `7ff5c2e` passed all five
jobs on 2026-12-24 including remote disposable PITR validation, after a CI-only
fallback downloaded the same pinned Temurin 21.0.13+9 archive during an
external Adoptium API outage. Increment P5 records the bounded Level D exit evidence,
final audit and release record in
`docs/19-LEVEL-D-EXECUTION/04-LEVEL-D-EXIT-EVIDENCE-AND-RELEASE-RECORD.md`:
Level D is exited at bounded-implementation level only, not a production
release or deployment, with H09 excluded and real-volume acceptance withheld.
The main database stays at V1 and was never opened; no deployment or
installation exists. The Control Center runtime bootstrap client (L17 /
CC-ADR-027, 2026-12-25) is implemented in Authority Pro as a pure Java
library package `com.authoritypro.controlcenter` outside the five closed roots:
caller-supplied configuration only, Ed25519 envelope and canonical document
verification, signed installation GET, key history, atomic cache and
fail-closed offline licence/entitlement evaluation, with 37 new unit tests
(the current backend clean verify reports 681 unit/architecture/contract tests
and 8 packaged integration tests after the bounded FND-19 pure policy contract
socle, adding ten tests: `PolicyEvaluatorTest` 9 and `PolicyArchitectureTest` 1;
671 before that after the bounded FND-13 read-only availability projection
socle, adding ten tests: `AvailabilityProjectionTest` 9 and
`AvailabilityArchitectureTest` 1; 661 before that after the bounded FND-18
read-only configuration socle, adding seven tests: `ConfigurationEngineTest` 6
and `ConfigurationArchitectureTest` 1; 654 before that after the bounded FND-14
typed contract socle, adding eleven tests: `ContractEngineTest` 6,
`ContractPayloadShapeTest` 4 and
`ContractArchitectureTest` 1; 643 before that after the inert W6 bootstrap
alerting slice; 642 before that after the inert L28 W5 command/telemetry observability slice;
634 before that after the inert L28 W4 command/telemetry wiring
slice; 628 before that after the inert L28 W3 command/telemetry library slice;
612 before that after the local staging bootstrap increment;
610 after the local S1/S2 increments; 601 before those after the W2 refresh
slice). A bounded W1
wiring increment (2026-12-29, ADR-0038 §15) adds fail-closed
`BootstrapSettings` over allowlisted `AUTHORITY_PRO_BOOTSTRAP_*` keys, an
`InstallationKeyProvider` abstraction with a development-only PKCS#12 provider
and a conditional `RuntimeBootstrapClient` bean disabled by default, and a
bounded W2 slice (2026-12-29, ADR-0038 §16) adds explicit
`ACTIVE`/`RETIRED` trust-anchor enforcement for key history, pure
refresh/backoff policy rules, a non-secret observability adapter
(logs/bounded metrics/in-process alerts) and an inert single-flight
`BootstrapRefreshScheduler` bean; a bounded W3 slice (2026-12-30, ADR-0038 §17)
adds signed POST, delivered-command verification and execution for the three
allowlisted commands, an atomic idempotent command ledger and the closed
telemetry snapshot/send library; a bounded W4 slice (2026-12-30, ADR-0038 §18)
wires `RuntimeCommandProcessor` as a conditional inert bean and adds an inert
never-started `RuntimeCommandScheduler`; a bounded W5 slice (2026-12-30, ADR-0038 §19)
adds non-secret observability for the inert command and telemetry streams
(sanitized structured logs, bounded-label Micrometer counters, last-success
gauges and local alerts) while keeping the scheduler unstarted; nothing starts the schedulers, polls
commands, sends telemetry or invokes the client yet, there is no enrollment, OS
keystore/TPM custody, key rotation, audit writer, domain/TLS/clock operation or
wiring into the ADR-0032 gates, which remain NOT IMPLEMENTED. ADR-0036 is
ACCEPTED 2026-12-25 for the inert library, the residual operating model is
recorded in ADR-0038 (production acceptance gate is NOT MET), and no
schema, migration, manifest, API, dependency or deployment change exists.
Remote verification: initial Foundation run `51769582712` at `88af284` failed only the security job on a gitleaks false positive in a test-only PEM header literal; the fixture-only fix commit `2ed8762` splits that literal, and Foundation run `51770587616` at `2ed8762` passed all five jobs on 2026-12-25 (confirmed with `gh run watch --exit-status`; remote backend log reports 483 earlier unit, architecture and contract tests plus 8 packaged integration tests).
Remote verification for the W1 wiring increment: commit `b38c396` was pushed to `origin main` on 2026-12-29, and Foundation run `52531523668` at `b38c396` passed all five jobs on 2026-12-29 (confirmed with `gh run watch --exit-status`; remote backend log reports 580 unit, architecture and contract tests and 8 packaged integration tests).
Remote verification for the W2 refresh slice: commit `c7f94d8` was pushed to `origin main` on 2026-12-29 and Foundation run `52545604860` at `c7f94d8` passed all five jobs on 2026-12-29 (confirmed with `gh run watch --exit-status`; remote backend log reports 601 unit, architecture and contract tests and 8 packaged integration tests).
The bounded W3 command/telemetry library slice (2026-12-30, ADR-0038 §17) is implemented and tested locally only: `RuntimeBootstrapClient.signedPost` signs `METHOD\npath\ntimestampMs\nsha256Hex(rawBody)` with `Content-Type: application/json`; `RuntimeCommandProcessor` verifies delivered command envelopes/signatures/bindings/allowlist/expiry, executes `HEALTH_CHECK`, `SYNC_NOW` and `COLLECT_TELEMETRY`, reports bounded results and builds the closed telemetry payload; `CommandLedger` stores atomic `commands-ledger.json` v1 idempotency outcomes; at W3 nothing instantiated or scheduled the processor, and no OS keystore/TPM, enrollment, key rotation, audit writer, gate mapping or activation is added (production acceptance remains NOT MET, main database stays at V1). Local clean verify on 2026-12-30 passes 628 unit, architecture and contract tests and 8 packaged integration tests, Spotless clean (406 Java files), JaCoCo 72.72% line / 69.08% branch; remote verification for W3: commit `804c6dd` was pushed to `origin main` on 2026-12-30 and Foundation run `52722333337` at `804c6dd` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 628 unit, architecture and contract tests and 8 packaged integration tests).
The bounded W4 command/telemetry wiring slice (2026-12-30, ADR-0038 §18) is implemented and tested locally and remotely: `RuntimeBootstrapConfiguration` exposes `RuntimeCommandProcessor` and `RuntimeCommandScheduler` only when bootstrap is configured with a runtime datasource; the processor uses the configured key provider id and derives `commands-ledger.json` beside the cache path, and the scheduler is a two-stream inert orchestrator (60 s commands, 5 min telemetry) that is never started by Spring and has no caller; nothing polls commands or sends telemetry automatically, and no OS keystore/TPM, enrollment, key rotation, audit writer, gate mapping or activation is added (production acceptance remains NOT MET, main database stays at V1). Local clean verify on 2026-12-30 passes 634 unit, architecture and contract tests and 8 packaged integration tests, Spotless clean (408 Java files), JaCoCo 73.00% line / 69.15% branch. Remote verification for W4: commit `2a9fba1` was pushed to `origin main` on 2026-12-30 and Foundation run `52733153281` at `2a9fba1` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 634 unit, architecture and contract tests and 8 packaged integration tests).
The bounded W5 command/telemetry observability slice (2026-12-30, ADR-0038 §19) is implemented and tested locally only: `RuntimeCommandObservability` adds non-secret observability for the inert two-stream scheduler with sanitized allowlisted structured SLF4J events on `com.authoritypro.platform.runtime.bootstrap`, bounded-label Micrometer counters (`authority.bootstrap.commands.attempts`, `commands.failures`, `commands.pulled`, `commands.reported`, `commands.skipped`, `commands.purges`, `authority.bootstrap.telemetry.attempts`, `telemetry.failures`, `telemetry.purges`), last-success epoch gauges (`commands.last.success.epoch.seconds`, `telemetry.last.success.epoch.seconds`), reason allowlist normalization, HTTP class tags, health allowlist and local alerts (`REVOCATION_PURGE`, `REPEATED_COMMAND_FAILURES`, `REPEATED_TELEMETRY_FAILURES` at three consecutive failures); `RuntimeCommandScheduler` reports bounded events with consecutive failure counts and contains observability exceptions so rescheduling is never disturbed, while the scheduler remains never started by Spring with no caller; command ids, payloads, signatures, tokens, key material and cache contents never reach logs or tags, and no OS keystore/TPM, enrollment, key rotation, audit writer, gate mapping or activation is added (production acceptance remains NOT MET, main database stays at V1). Local clean verify on 2026-12-30 passes 642 unit, architecture and contract tests and 8 packaged integration tests, Spotless clean (410 Java files), JaCoCo 73.34% line / 69.45% branch. Remote verification: commit `b5329e2` was pushed to `origin main` on 2026-12-30 and Foundation run `52739620534` at `b5329e2` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 642 unit, architecture and contract tests and 8 packaged integration tests).
The bounded W6 bootstrap alerting slice (2026-12-30, ADR-0038 §20) is implemented and tested locally and remotely: `deploy/observability/prometheus-rules.yml` adds nine rules (twenty-seven total) for the inert W2/W5 bootstrap metrics (refresh/command/telemetry revocation purges at `critical`, refresh/command/telemetry failure counts at least three over 15 minutes, clock skew, key-history failure and offline window below two hours gated on a last successful refresh at `warning`); `deploy/observability/prometheus-scrape.example.yml` points `alerting` at loopback Alertmanager `127.0.0.1:9093` and new `deploy/observability/alertmanager.example.yml` routes critical and warning alerts only to loopback webhook receivers (`127.0.0.1:9099`) with no deployed stack or listener; `HttpBoundaryTest` keeps requiring always-on rule families in the loopback scrape while new `BootstrapAlertRulesMetricsTest` verifies every bootstrap family referenced by the rules against a `PrometheusMeterRegistry` fed by both observability adapters, and `tools/observability.test.mjs` checks the rules, expressions, scrape target and Alertmanager routes. The bounded W7 local alert-chain qualification (2026-12-31, ADR-0038 §21, offline qualification with ephemeral real binaries) validates those artefacts offline with ephemeral, checksum-verified official `promtool` 3.17.0 (`check rules`, `check config`, `test rules` on new `deploy/observability/prometheus-rules.test.yml`) and `amtool` 0.35.1 (`check-config`, `config routes test`) binaries used in gitignored `tmp/` and deleted afterwards; no server, listener, container, dependency or CI change was added, and no activation, startup caller, poller, OS keystore/TPM, enrollment, key rotation, audit writer, domain/TLS/NTP operation, production launcher or ADR-0032 gate mapping is added; `pkcs12-dev` remains development/test only; licence and entitlement facts remain informational; production acceptance remains NOT MET; ADR-0032 gates remain NOT IMPLEMENTED; main database stays at V1; no schema, migration, manifest, dependency, container or deployment change. Local clean verify on 2026-12-30 passes 643 unit, architecture and contract tests and 8 packaged integration tests, Spotless clean (411 Java files), JaCoCo 73.34% line / 69.45% branch; root tool suite 458/458 (2026-12-31); documentation validation 0 errors (138 documents, 1959 links, 13 diagrams). Remote verification for W6: commit `77e6854` was pushed to `origin main` on 2026-12-31 and Foundation run `52906268019` at `77e6854` passed all five jobs on 2026-12-31 (confirmed with `gh run watch --exit-status`; remote backend log reports 643 unit, architecture and contract tests and 8 packaged integration tests, remote frontend reports 174 tests across 23 files, and remote documentation reports 0 errors with 137 documents, 1873 links, 12 diagrams and 444/444 tool tests). Remote verification for W7: commits `71f92b5` and `6ebdc35` were pushed to `origin main` on 2026-12-31 and Foundation run `52919350403` at `6ebdc35` passed all five jobs on 2026-12-31 (confirmed with `gh run watch --exit-status`; remote documentation reports 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests, remote backend reports 643 unit, architecture and contract tests and 8 packaged integration tests with BUILD SUCCESS, remote frontend reports 174 tests across 23 files, and remote security and migrations passed); the remote-evidence documentation commit `9c2b4bf` was then pushed to `origin main` and Foundation run `52922643659` at `9c2b4bf` likewise passed all five jobs on 2026-12-31 (confirmed with `gh run watch --exit-status`; remote documentation reports 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests, remote backend reports 643 unit, architecture and contract tests and 8 packaged integration tests, remote frontend reports 174 tests across 23 files, and remote security and migrations passed); these remote runs validate the committed W7 snapshot only and neither activate nor deploy anything.
The Authority Control Center OIDC federation (ADR-0037, 2026-12-25) is implemented locally as a confidential backend client inside the existing `identity` root: Authorization Code + PKCE S256, discovery under `{issuer}/control/v1/oidc`, EdDSA JWT/JWKS validation with `authority_edition=pro` and audience `authority-control-center`, V14 `identity.oidc_identities` links to existing active local accounts without auto-provisioning, shared session rotation, best-effort logout revocation, fail-closed `AUTHORITY_PRO_OIDC_*` configuration and the Angular login entry with FR/EN/IT/AR errors. Local clean verify passes 612 unit, architecture and contract tests and 8 packaged integration tests at the current revision (610 after the 2026-12-30 local S1/S2 increments; 601 before those; 557 at the OIDC lot); frontend passes 174 tests across 23 files. A live local exchange against a locally built Control Center on disposable databases and loopback HTTP passed 25/25 browser checks on 2026-12-26; after the Control Center redirect fix `02fbf38`, a one-click local re-qualification against the fixed Control Center passed 29/29 browser checks on 2026-12-29 (no `/portail` landing). Commit `62a989f` was pushed to `origin main` and Foundation run `52504436604` at `62a989f` passed all five jobs on 2026-12-29 (confirmed with `gh run watch --exit-status`). Remaining limits: no signing-key rotation drill, OIDC audit writer (ADR-0026 unchanged), production activation or main-database migration is claimed.
On 2026-12-30 the local staging readiness increments S1/S2 were implemented and tested locally only: `AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE` delivers the OIDC client secret from an absolute, regular, non-symlink bounded UTF-8 file with exactly one of `AUTHORITY_PRO_OIDC_CLIENT_SECRET` or `AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE` configured and no value or path echoed; `AUTHORITY_PRO_MODE=staging` provides a fail-closed staging launcher/datasource path (loopback host and explicit port, absolute runtime database credential file, HTTPS public URL, exact trusted-proxy allow-list, valid worker ID, fixed `authority_pro_staging` database, environment secrets and `AUTHORITY_PRO_DATABASE` refused, pre-Spring OIDC and runtime-role verification, locked production Spring profile; no staging database was migrated or bootstrapped by S1/S2). No staging host, DNS, TLS certificate, secret, staging/main database or production system was contacted; staging execution is NOT EXECUTED, readiness gates S0/S3/S4/S5 and live on-staging qualification of S1/S2 remain NOT MET, `AUTHORITY_PRO_MODE=production` still fails closed with `MODE_INVALID`, hardening gate G2 remains NOT MET and ADR-0015 option B keeps the main database `authority_pro` at V1. Commit `ec3adce` was pushed to `origin main` on 2026-12-30 and Foundation run `52695091948` at `ec3adce` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 610 unit, architecture and contract tests and 8 packaged integration tests, remote frontend reports 174 tests across 23 files, and remote documentation reports 0 errors with 136 documents, 1849 links, 12 diagrams).
On 2026-12-30 the dedicated local staging bootstrap was added and executed locally only: `npm run staging:bootstrap` / `npm run staging:verify` target the fixed local `authority_pro_staging` database on loopback `127.0.0.1:5434` through local DPAPI-verified admin credentials, harden it (owner `authority_pro_owner`, recognized marker, PUBLIC revoked, CONNECT restricted to migrator/runtime, connection limit 8, schema grants and default privileges), and run the packaged fail-closed `migrate-staging-local` (migrator role, Flyway V1–V14, IDENTITY schema verification) and `verify-staging-local` (least-privilege runtime role) modes. The tool allows database connections only to the `postgres` catalog and `authority_pro_staging`, refuses database selection and secrets in the environment, sends passwords through stdin without echo and withholds raw Docker output; it never targets `authority_pro`. Local execution reported `STAGING_BOOTSTRAP_OK target=authority_pro_staging created=false migrations=14 history=14` and `STAGING_VERIFY_OK target=authority_pro_staging history=14` with ignored evidence under `tmp/staging-bootstrap/`; main `authority_pro` was not opened or migrated and no staging host or production system was contacted. Remote verification for the local staging bootstrap: commit `eb43e1b` was pushed to `origin main` on 2026-12-30 and Foundation run `52709552854` at `eb43e1b` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 612 unit, architecture and contract tests and 8 packaged integration tests, remote frontend reports 174 tests across 23 files, and remote documentation reports 0 errors with 136 documents, 1849 links, 12 diagrams and 435/435 tool tests). On 2026-12-30 the packaged staging launcher was also started locally against `authority_pro_staging` in a startup smoke test (no external network contact): `AUTHORITY_PRO_MODE=staging` with fixed loopback `127.0.0.1:5434`, an absolute DPAPI-derived runtime credential file removed after the run, `AUTHORITY_PRO_PUBLIC_URL=https://authority-pro.staging.local`, trusted proxy `127.0.0.1/32`, worker `authority-pro-staging-smoke`, and OIDC unconfigured. Observed: liveness 200 `UP`, readiness 503 `OUT_OF_SERVICE` (existing closed-nucleus readiness), `/api/v1/auth/oidc/availability` 200 `{"enabled":false}` with `Cache-Control: no-store` and `Strict-Transport-Security: max-age=15768000` via the trusted loopback forwarded-HTTPS path, `/api/v1/auth/csrf` 204 with `XSRF-TOKEN` cookie attributes `Secure`/`SameSite=Lax`/`Path=/` and HSTS, unauthenticated `/api/v1/auth/me` 401 `AUTHENTICATION_REQUIRED`, and `/` 403 `application/problem+json`; the runtime password and any generated password were absent from the log; the process was stopped and the credential file was removed. Evidence: `tmp/staging-smoke/smoke-1798620277889.json` (ignored). This is local startup validation only; no hosted staging host, DNS, TLS, secret or production system was contacted, and hosted staging execution and gates S0–S5/G2 remain NOT MET. Staging execution remains NOT EXECUTED; readiness gates S0–S5 and live on-staging S1/S2 qualification remain NOT MET, `AUTHORITY_PRO_MODE=production` still fails closed with `MODE_INVALID`, hardening gate G2 remains NOT MET and ADR-0015 option B keeps the main database `authority_pro` at V1.

On 2026-12-31 the engines and layers readiness dossier (`docs/20-ENGINES-AND-LAYERS/00-ENGINE-AND-LAYER-READINESS-DOSSIER.md`) was added as documentation only: it maps the platform engines and the twelve logical layers to what exists, what is missing, the blocking owner decisions and a proposed first bounded FND-14 lot, and is indexed in `docs/README.md`; nothing is authorized or implemented and no capability status or gate changes. Commit `f6d5b12` was pushed to `origin main` on 2026-12-31 and Foundation run `52927099638` at `f6d5b12` passed all five jobs on 2026-12-31 (confirmed with `gh run watch --exit-status`); this remote run validates the committed dossier snapshot only.
On 2026-12-31 the bounded FND-14 typed contract socle was implemented after the project owner recorded D-01 and D-02 in `docs/03-CORE/COMMAND-QUERY-EVENT-ENGINE.md` (typed command/query contracts, immutable payload/result markers, server-verified scope/actor/membership/permission/revision guards, explicit registration, runtime-owned catalogue metadata and guarded direct calls inside the existing `runtime` domain and application packages, with no new root, module, dependency, HTTP route, schema, migration or manifest change). Local `npm run check:backend` passes with 654 unit, architecture and contract tests and 8 packaged integration tests, Spotless check and JaCoCo met; named limits remain no generic reflective dispatcher, no event consumer or durable event, no command idempotency activation, no deadline enforcement or metrics, provider-owned mutation atomicity with inert in-memory handlers only, and no activation or gate mapping. Remote E3 qualification passed in Foundation run `52932054203` at `1e3d23e` on 2026-12-31 (confirmed with `gh run watch --exit-status`; all five jobs green, remote documentation 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests, remote backend 654 unit, architecture and contract tests and 8 packaged integration tests, remote frontend 174 tests across 23 files, remote security and migrations passed); E1 and E3 validate the bounded socle only and neither activate any engine nor change any gate or named limit.
On 2026-12-31 the bounded FND-18 read-only configuration socle was implemented after the project owner recorded D-03 in `docs/03-CORE/CONFIGURATION-ENGINE.md` (read-only typed definitions for a small non-secret deployment key set, `runtime` owning deployment keys and `tenancy` reserved for future tenant settings; explicit runtime-owned catalogue of four declared keys `authority.http.hsts-max-age`, `authority.session.cookie-name`, `authority.session.secure` and `authority.runtime.worker-id`; guarded deployment read resolving the explicit override or declared default with value type, source and definition version; fail-closed rejection of unknown or invalid keys, undeclared owners, duplicate keys, tenant or company contexts, secret or sensitive definitions, missing permission, missing required values and malformed overrides; no reflection or Spring annotation, all inside the existing `runtime` domain and application packages, with no new root, module, dependency, startup wiring, schema, migration, HTTP route or manifest change). Local `npm run check:backend` passes with 661 unit, architecture and contract tests and 8 packaged integration tests, Spotless check (442 Java files) and JaCoCo met; named limits remain no Spring or startup wiring (existing `@Value` bindings and launcher validation stay authoritative), no schema, migration, persisted override store, write path, revisioned write or audit, no HTTP/OpenAPI/frontend/UI, no cache, no tenant or company settings resolution, no secrets or sensitive values returned, and no activation, gate mapping, staging or production action. E1 validates the bounded socle locally only; remote E3 qualification passed in Foundation run `52935419524` at `90546d6` on 2026-12-31 on attempt 2 (attempt 1 failed only the backend job on a transient Maven wrapper download failure; confirmed with `gh run watch --exit-status`; remote backend 661 unit, architecture and contract tests and 8 packaged integration tests with BUILD SUCCESS, remote documentation 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests, remote frontend 174 tests across 23 files, remote security and migrations passed), and E1/E3 neither validate anything beyond the bounded socle nor change any gate or named limit.
On 2026-12-31 the bounded FND-13 read-only availability projection socle was implemented locally after the project owner recorded D-04 in `docs/03-CORE/MODULE-RUNTIME.md` §12 under the owner instruction "go" (separately versioned read-only projection `1.0.0` over provider-owned capability declarations and an injected observation port inside the existing `runtime` domain and application packages, with bounded `AVAILABLE`, `DEGRADED`, `UNAVAILABLE` and `UNKNOWN` states and one-state bounded reasons, freshness bound from one second up to five minutes, fail-closed refusal of unknown, ambiguous, version-, type-, profile- or observation-mismatched capabilities and of missing actor or permission before observation, and no `AVAILABLE` for missing, failed, stale or future observations or disabled, draining, unhealthy, degraded, unconfigured, unentitled, unready or unknown facts; no existing production file, reflection, Spring annotation, HTTP route, schema, migration, persisted or entitlement store, live health or schema check, package admission, dynamic loader, signature verification, provider implementation, startup wiring, dependency, manifest `0.1.0` change or capability-matrix status change). Local `npm run check:backend` passes with 671 unit, architecture and contract tests and 8 packaged integration tests, Spotless check (460 Java files) and JaCoCo met; named limits remain no live state or entitlement lookup, no package admission or signature verification, no provider implementation, no HTTP/OpenAPI/frontend/UI, no schema or cache, and no activation, gate mapping, staging or production action. E1 validates the bounded socle locally only; remote E3 qualification passed in Foundation run `52941533104` at `bbcdf04` on 2026-12-31 on attempt 1 (confirmed with `gh run watch --exit-status`; remote backend 671 unit, architecture and contract tests and 8 packaged integration tests with BUILD SUCCESS, remote documentation 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests, remote frontend 174 tests across 23 files, remote security and migrations passed), and E1/E3 neither validate anything beyond the bounded socle nor change any gate or named limit.
On 2026-12-31 the bounded FND-19 pure policy contract socle was implemented locally and remotely qualified at E3 (Foundation run `52968441335` at `de70d4d` on attempt 1) after the project owner recorded D-05 in `docs/04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md` §11 under the owner instruction "continue" (policy contract `1.0.0` owned by `access` with immutable revisioned `ALLOW`/`DENY` decisions, bounded safe reasons `PERMITTED`, `INVALID_REQUEST`, `SCOPE_UNRESOLVED`, `PERMISSION_DENIED` and `CONTEXT_NOT_SUPPORTED`, only `PERMITTED` producing `ALLOW`, pinned `authorizationRevision` copied from the selection, any contextual attribute refused with `CONTEXT_NOT_SUPPORTED`, pure fail-closed evaluation behind existing `AccessDecision` and `PermissionEvaluator`, and no expression language, ABAC, schema, persistence, HTTP route, policy rewrite, cache, audit writer or activation; all four new types live in the existing `access` domain and application packages with no existing production file, dependency, manifest or configuration key changed). Local `npm run check:backend` passes with 681 unit/architecture/contract tests and 8 packaged integration tests, Spotless check (466 Java files) and JaCoCo met; named limits remain no expression language, DSL, rule authoring or policy UI, no general ABAC or contextual/resource/ownership/time/device attribute, no wildcard, inheritance, delegation, impersonation or support access, no decision history, persistence, cache, cross-node distribution or decision audit, no change to `Permission`, `RoleCode` or `authorizationRevision` semantics, and no activation, gate mapping, staging or production action. Remote E3 qualification passed in Foundation run `52968441335` at `de70d4d` on 2026-12-31 on attempt 1 (confirmed with `gh run watch --exit-status`; remote backend 681 unit, architecture and contract tests and 8 packaged integration tests with BUILD SUCCESS, remote documentation 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests, remote frontend 174 tests across 23 files, remote security and migrations passed), and E1/E3 neither validate anything beyond the bounded socle nor change any gate or named limit.
See the [recovery evidence and retained failure](docs/PACK-INVENTORY.md#l03-main-recovery-evidence--2026-11-20),
the [L05 implementation evidence](docs/04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md#1013-isolated-implementation-evidence--2026-11-23),
the [L06 evidence](docs/PACK-INVENTORY.md#l06-protected-inventory-evidence--2026-11-24),
the [L07 evidence](docs/PACK-INVENTORY.md#l07-angular-application-evidence--2026-11-28)
and the [current state](docs/15-FOUNDATION-9.5/CURRENT-STATE.md).
No business module, main-database V2–V12 migration, release or hosted deployment
exists.

## Decisions

Approved: Authority Pro name, this independent monorepo, Angular/Spring Boot,
shared PostgreSQL with `tenant_id` and RLS, documentation plus platform socle only.
The owner subsequently approved cookie/JDBC sessions with CSRF, local operator
provisioning, restricted database runtime with verified transaction-local context,
critical-change/audit atomicity, compiled first-party contracts and `/api/v1` with
controlled tenant selection and standardized errors. The bounded L02 toolchain and
closed HTTP boundary are approved and tested; detailed database/identity policies,
SQL/grants, integration and frontend versions remain separately gated.

PostgreSQL already serves another application. After a read-only privilege preflight,
the owner explicitly approved a **separate PostgreSQL instance** for Authority Pro,
replacing the earlier same-server local topology. The dedicated database, accounts,
network and volumes share no application objects with other projects. Their existing
containers, databases, credentials, pgAdmin registrations and settings remain untouched.
The shared-tenancy design still applies within Authority Pro's own database.

The project does not import legacy AUTHORITY code, assets or assumptions.

Dated exception 2026-12-23: on explicit owner instruction, the graphic
constitution tokens and the Geist/Geist Mono fonts (with their notice) were
copied from the legacy AUTHORITY project; nothing else is imported.

## Local documentation checks

Requirements: Node.js 24.24 or later (24.x) and npm. Run from this repository root:

```bash
npm ci --ignore-scripts
npm test
npm run check:docs
```

These validate document links, index coverage, Mermaid syntax and proposed JSON
manifest fixtures. They do not test an application, prove runtime security or
render/visually review diagrams.

For daily local development, follow the [local quick start](docs/LOCAL-QUICKSTART.md):
`npm run jdk:ensure` and `npm run environment:prepare` once, then `npm run dev:up`.

## L01 compatibility checkpoint — 2026-11-17

The [candidate matrix and probe evidence](docs/adr/ADR-0010-java-spring-versions.md)
records the observed tools, supported release constraints and completed disposable
checks. Java 21 / Spring Boot 4.1.2 passed five narrow tests, including an offline
rerun. Angular 22 strict dependency resolution failed; an Angular 21 LTS compiler
probe passed but development-tool advisories remain open. These findings do not
by themselves approve application pins or prove backend/database/browser acceptance.
The subsequent L02 approval and implementation are recorded below; the remaining G1
decisions stay open. PostgreSQL was untouched during L01/L02; the later environment
preparation below is separate evidence. The later L07 implementation resolved the
frontend selection with Angular 22.3.0, initially with 100 unit tests (150 now); the
earlier Angular 21 fallback remains the historical L01 finding.

## L02 backend skeleton — 2026-11-18

[Execution evidence](docs/PACK-INVENTORY.md#l02-execution-evidence--2026-11-18) records
65 unit/HTTP/architecture/contract tests and four packaged-JAR integration tests,
all passing both a clean build and an offline clean repeat with the same JAR hash.
These are the historical L02 counts; the current backend verifies 681
unit/architecture/contract tests and 8 packaged integration tests in the same clean
verify locally (2026-12-31 after FND-19; 671 after FND-13; 661 after FND-18; 654 after FND-14; 643 after W6; 642 after W5; 634 after W4; 628 after W3; 612 after the local staging bootstrap; 610 after local S1/S2; 601 on 2026-12-29 after W2; 580 on 2026-12-29 after W1; 557 on 2026-12-25; 281 on 2026-12-05). This is
a closed technical skeleton, not a usable tenant application.

Requirements: Node.js 24 and publisher-verified **Temurin 21.0.13+9** (release 21).
Use a portable JDK and a process-local `JAVA_HOME`, not a system-wide Java change.
The wrapper verifies Maven 3.9.16 against its pinned SHA-256. Maven settings,
repository and wrapper cache are project-local; the first run downloads dependencies.
Run from the repository root in PowerShell after obtaining the approved portable JDK:

```powershell
$env:JAVA_HOME = 'C:\Users\admin\Documents\authority-pro\tmp\l02\tooling\jdk-21.0.13+9'
npm run check:backend
npm run check:backend -- --offline
```

Adjust the JDK path for another checkout. The offline repeat requires a populated
wrapper/dependency cache. Port 8080 must be free for packaged tests; do not stop an
existing service to satisfy this requirement. Test servers are stopped by the tests.

For an explicit manual local run, in a clean shell without another project's Spring
configuration or JVM options, set the portable `JAVA_HOME` and run:

```powershell
$env:AUTHORITY_PRO_MODE = 'skeleton-local'
& "$env:JAVA_HOME\bin\java.exe" -Xmx256m -jar backend/target/authority-pro-backend-0.0.1-SNAPSHOT.jar
```

Only exact GET `/actuator/health/liveness` (200/UP) and
`/actuator/health/readiness` (503/OUT_OF_SERVICE) are permitted on `127.0.0.1:8080`.
Readiness deliberately stays unavailable until later capabilities exist. Other
requests are denied, CSRF stays enabled, and no account or HTTP session is created.
There is no login, Swagger UI, datasource or migration. Stop this manual foreground
process normally when finished; do not expose it beyond loopback.

## Dedicated local PostgreSQL environment

The [separate environment authorization](docs/00-GOVERNANCE/DECISION-MANAGEMENT.md#l03-local-environment-authorization--2026-11-18)
and [executed checks](docs/PACK-INVENTORY.md#l03-local-environment-evidence--2026-11-18)
record the original empty environment. The main database now contains V1's empty
technical tables; its [bounded local recovery passed](docs/PACK-INVENTORY.md#l03-main-recovery-evidence--2026-11-20).
Do not rerun either claimed main command or delete the original or recovery journals.

| Item | Dedicated Authority Pro setting |
|---|---|
| Container / server | `authority-pro-postgres`, PostgreSQL 16.16 pinned by image digest |
| Windows endpoint | `127.0.0.1:5434`, database `authority_pro` |
| Runtime identity | `authority_pro_runtime`, no DDL, ownership, elevated role or maintenance database access |
| Migration identity | `authority_pro_migrator`, explicit `SET ROLE authority_pro_owner`; never a runtime credential |
| Storage / network | `authority-pro-pgdata`, `authority-pro-pgsecrets`, `authority-pro-network` |
| Budgets | 256 MiB, 0.5 CPU, 20 server connections; runtime 5, migrator 2 |

Security refresh 2026-12-22 (owner go to remediate the verified dependency
advisories): the repository pins `postgres:16.16-alpine`
(`sha256:e7642ac3e515e24afb33f63eb6a21f3326e4c0ae6110129f5ef206ee48502c93`)
in `compose.yaml`, the CI migrations service and the environment tooling. On
2026-12-22 the owner-authorized bounded local upgrade re-created the dedicated
`authority-pro-postgres` container on that pinned 16.16-alpine image
(volumes, network, DPAPI credentials and environment id preserved; state file
updated; `environment:start`/verify green), and the main database stays
untouched at V1. On 2026-12-22 the owner also upgraded the local Node
toolchain to 24.24.0 (npm 11.21.3, official nodejs.org MSI), meeting the
pinned `engines` `>=24.24.0 <25`.

From this checkout, with Windows Docker Desktop running and Node.js 24:

```powershell
npm run test:environment
npm run environment:prepare
npm run environment:verify
```

Preparation requires the pinned image already present locally, available port 5434
and unused dedicated names. It rejects name/Compose-label collisions and remote Docker
daemons; it never adopts or deletes another project's resources. Repeating preparation
on the verified environment runs checks without reinitialization or password rotation.
A partial setup stops for inspection; do not delete state files or run `down -v` to
bypass the guard. Do not restart Docker or another project's service to free resources.

Generated passwords are stored only in a Windows CurrentUser DPAPI-encrypted file at
`tmp/l03/credentials.dpapi`; they are not printed or committed. The bootstrap secret
volume is mounted read-only by PostgreSQL, with restricted Linux permissions; Docker
administrators can still access it. The current Windows user can decrypt the DPAPI
file, which contains setup and migration credentials and must never be provided to
an application runtime. Loss of that Windows profile/file requires a separately
reviewed credential recovery, not automatic re-creation. No production secret vault,
rotation or backup/restore guarantee is claimed.

Verification authenticates through the actual Windows endpoint, checks the database
cluster identity and role grants, rejects bad credentials and forbidden operations,
and rolls back its technical DDL probe. It leaves no application tables. The ignored
`tmp/l03/verification.json` contains non-secret results. The pinned `pg` Node client
is local development tooling, not a backend JDBC dependency.

pgAdmin and its existing server registrations remain unchanged. The environment
commands do not start Java/Angular or change L02 readiness; migrations, transaction
context, RLS and recovery qualification are the next separately scoped L03 work.

## Current files

- [Documentation index](docs/README.md), [coverage inventory](docs/PACK-INVENTORY.md)
- [Decision log](docs/00-GOVERNANCE/DECISION-MANAGEMENT.md)
- [Foundation boundaries](docs/13-IMPLEMENTATION/MVP-BOUNDARIES.md)
- [Validation gates](docs/13-IMPLEMENTATION/VALIDATION-GATES.md)
- [Local validator](tools/validate-docs.mjs) and [tests](tools/validate-docs.test.mjs)
- [CI definition](.github/workflows/foundation.yml) and [Dependabot updates](.github/dependabot.yml); remote results require separate verification
- [Dedicated Compose environment](compose.yaml), guarded by [local preparation](tools/local-environment.mjs)
- [Local bootstrap SQL](tools/local-postgres-init.sql) and [environment guard tests](tools/local-environment.test.mjs)

Follow the [safe provisioning boundary](docs/02-ARCHITECTURE/DEPLOYMENT-ARCHITECTURE.md#safe-provisioning-boundary);
no backend may use the operator's elevated credential. `npm test` and documentation
checks do not start a database or run migrations.

## Name and source

The [source blueprint](docs/MASTER-BLUEPRINT.md) retains its original AUTHORITY ONLINE
title unchanged. The owner renamed this independent project **Authority Pro** on
2026-11-17. New identifiers use `authority-pro`. The initial documentation commit
`f5d2914` was pushed to the private repository `ogive98/authority-pro` on `main`.
The owner's subsequent L02 instruction authorizes committing and pushing the verified
skeleton together with pending documentation and the L01 checkpoint. This lifts the
intermediate review hold, not the restrictions on future lots, releases, deployments
or database operations; no application release or deployment is claimed.
