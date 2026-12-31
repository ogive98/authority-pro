# Authority Pro — Current State

**Decision status:** Status snapshot; no new decision is taken here.
**Delivery status:** Evidence-based status snapshot dated 2026-12-31 (after recording the inert W6 bootstrap alert-rules and local routing slice, the bounded W7 local alert-chain qualification (offline ephemeral real promtool 3.17.0 and amtool 0.35.1 checks, committed rule-test fixture, remotely qualified in Foundation run `52919350403` at `6ebdc35`), the local S1/S2 implementation, the local-only staging bootstrap execution, the prepared hosted staging DB bootstrap procedure (not executed), the static-tested hosted staging host provisioning template (not executed), and the locally implemented bounded FND-14 typed contract socle (E1 local and remote E3 qualification passed in Foundation run `52932054203` at `1e3d23e`; no generic dispatcher, event consumer, idempotency activation, HTTP, schema or manifest change), and the bounded FND-18 read-only configuration socle (E1 local and remote E3 qualification passed in Foundation run `52935419524` at `90546d6` on attempt 2 after a transient Maven wrapper download failure on attempt 1; D-03 recorded 2026-12-31; no Spring or startup wiring, schema, write path, audit, HTTP, cache or secrets), and the bounded FND-13 read-only availability projection socle (E1 local and remote E3 qualification passed in Foundation run `52941533104` at `bbcdf04` on attempt 1; D-04 recorded 2026-12-31; no HTTP, schema, live health, entitlement store, package admission or startup wiring), and the bounded FND-19 pure policy contract socle (D-05 recorded 2026-12-31; E1 local and remote E3 qualification passed in Foundation run `52968441335` at `de70d4d` on attempt 1; no expression language, contextual attributes, schema, persistence, HTTP, route rewiring or activation); the latest local live `dev:up` run remains 2026-12-07, see section 3). The Phase 0 baseline is revision `27e9b14`; the latest isolated qualification rerun is dated 2026-12-03 (L04 36, L05 47 and L06 19 checks, plus two L07 journeys); the snapshot is qualified at `058bedd` by green run 47509419764 (documentation, frontend, backend, security and migrations jobs); the latest local backend clean verify ran on 2026-12-31 with 681 unit, architecture and contract tests (after the bounded FND-19 pure policy contract socle, adding ten tests: `PolicyEvaluatorTest` 9 and `PolicyArchitectureTest` 1; 671 before that after the bounded FND-13 read-only availability projection socle, adding ten tests: `AvailabilityProjectionTest` 9 and `AvailabilityArchitectureTest` 1; 661 before that after the bounded FND-18 read-only configuration socle, adding seven tests: `ConfigurationEngineTest` 6 and `ConfigurationArchitectureTest` 1; 654 before that after the bounded FND-14 typed contract socle, adding eleven tests: `ContractEngineTest` 6, `ContractPayloadShapeTest` 4 and `ContractArchitectureTest` 1; 643 before that on 2026-12-30 after the inert W6 bootstrap alert-rules and local routing slice, adding one test: `BootstrapAlertRulesMetricsTest`; 642 before that after the inert L28 W5 command and telemetry observability slice, adding eight tests: `RuntimeCommandObservabilityTest` 6 and `RuntimeCommandSchedulerTest` +2; 634 before that after W4, adding six tests; 628 before that) and 8 packaged integration tests plus the Spotless formatting check; the latest remote Foundation run `52968441335` at `de70d4d` passed all five jobs on 2026-12-31 (backend log reports 681 unit, architecture and contract tests and 8 packaged integration tests, frontend reports 174 tests across 23 files, and documentation reports 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests); run `52943196215` at `24dd4db` and run `52942035916` at `0f1b2c7` passed all five jobs on 2026-12-31 (documentation-only evidence updates; backend remained 671 unit, architecture and contract tests and 8 packaged integration tests); run `52941533104` at `bbcdf04` passed all five jobs on 2026-12-31 (backend log reports 671 unit, architecture and contract tests and 8 packaged integration tests, frontend reports 174 tests across 23 files, and documentation reports 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests); run `52932054203` at `1e3d23e` passed all five jobs on 2026-12-31 (backend log reports 654 unit, architecture and contract tests and 8 packaged integration tests, frontend reports 174 tests across 23 files, and documentation reports 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests); run `52919350403` at `6ebdc35` passed all five jobs earlier on 2026-12-31 (backend log reports 643 unit, architecture and contract tests and 8 packaged integration tests, frontend reports 174 tests across 23 files, and documentation reports 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests; prior runs `52917972103` at `b5561a3` reported 456/456 tooling tests and `52906268019` at `77e6854` reported 444/444 tooling tests, and earlier runs `52739620534` at `b5329e2` reported 642, `52733153281` at `2a9fba1` reported 634, `52722333337` at `804c6dd` reported 628, `52711031696` at `63b38a8` and `52709552854` at `eb43e1b` reported 612 and `52695091948` at `ec3adce` reported 610); run 47509419764 covered the prior
257-unit corrections remotely. Revision numbers elsewhere in this package are evidence anchors, not the current HEAD.
**Document validation status:** DRAFT — G0 approval is not established by the inspected records. This is the working status index, the Pack Inventory preserves historical requirements/evidence, the evidence matrix qualifies claims, and explicit owner decisions/ADRs govern authorization. Neither publication nor this reconciliation approves G0.

## 1. Purpose

This is the consolidated working index of dated observations, not an approval authority. Every other document should link
here instead of restating delivery status. When a status changes, this file changes in
the same package, with its evidence link and date.

## 2. Status by area

| Area | Decision | Delivery | Verification | Evidence |
|---|---|---|---|---|
| L01 stack decisions | APPROVED (bounded) | n/a | n/a | ADR-0001, ADR-0010 |
| L02 backend skeleton | APPROVED (bounded) | IMPLEMENTED | TESTED locally (E4) | Pack Inventory L02 section |
| L03 dedicated PostgreSQL and data model | APPROVED (bounded) | IMPLEMENTED | TESTED locally; main database at V1 only | Pack Inventory L03 sections |
| L04 audit | APPROVED (contract D1–D6) | IMPLEMENTED | TESTED in isolation (E5 isolated, 36 checks, rerun 2026-12-03) | Audit Engine §9.11 |
| L05 identity and access | APPROVED (contract) | IMPLEMENTED | TESTED in isolation (E5 isolated, 47 checks, rerun 2026-12-03 after the version-aware schema fix) | Identity and Access §10.13 |
| L06 protected inventory | APPROVED (three owner decisions) | IMPLEMENTED | TESTED in isolation (E5 isolated, 19 checks, rerun 2026-12-03 on its retained V1–V10 database) | Pack Inventory L06 section |
| L07 Angular application | Per-slice approvals | IMPLEMENTED | 113 unit tests at closure (E3; 174 on 2026-12-25 after the OIDC login entry, see section 3); public screens checked in a browser (E4 local); two browser journeys (one anonymous, one authenticated) passed in Chromium against the disposable `authority_pro_l07_ui_test` database (E4 local, 2026-12-01) and again after V8, V9 and V10 on 2026-12-03 | Pack Inventory L07 section; journey evidence `tmp/l07-ui/journey-c2031b4c-55e3-4cab-a526-ce765d99ed3a.json`, `tmp/l07-ui/journey-cf33c026-f542-4eeb-9dda-822623ab07fe.json`, `tmp/l07-ui/journey-0416c7f7-ff97-4604-bf9a-54bf1e689813.json`, `tmp/l07-ui/journey-14ad8bcc-7259-4a14-b044-7cdcf351cef6.json` and `tmp/l07-ui/journey-2335c55e-1a20-4834-b7aa-1ca2c2209a85.json` (ignored) |
| L08 integrated qualification | INCREMENT 1 ACTIVATED 2026-12-08 (D1–D5 recorded in §5); BOUNDED ACCEPTANCE RECORDED 2026-12-11, option A (§5) | INCREMENT 1 PHASE A EXECUTED: inputs frozen, `environment:verify` preservation baseline green, guarded `ui:l07:prepare` on the retained disposable draft (V10, migrations no-op, JAR hash equal to the frozen one, main and other databases unchanged) — item 14 PASS with stated limits; PHASE B HTTP SUBSCHECKS EXECUTED 2026-12-09: 199 PASS, 0 FAIL, 8 named NOT RUN (items 1–7, 12); INCREMENT 2 EXECUTED 2026-12-09 at `52bb182`: 213 PASS, 0 FAIL, 11 named NOT RUN, including item 9 error envelopes and item 8 denial-admission correlation with the temporary insert-fault trigger created and dropped in-run; increment 3 tooling for item 10 (retention COMMIT-phase transaction) prepared 2026-12-09; first execution attempt the same day refused with `RUN_FAILED` due to a harness wiring defect (retention controls not nested), fixed at `27741c4`; INCREMENT 3 EXECUTED 2026-12-09: 233 checks, 221 PASS, 0 FAIL, 12 named NOT RUN, item 10 with 8 PASS subchecks (COMMIT-phase fault rolls back every purge; recovery commits deletions and the `audit.retention.executed` proof with `removedCount = 3`), full item 10 still NOT RUN; INCREMENT 4 EXECUTED 2026-12-09 at `31f7a6e`: 236 checks, 225 PASS, 0 FAIL, 11 named NOT RUN, item 2 with 11 PASS subchecks (real 5-failure threshold with 429 envelope, forged-header immunity, guarded row reset, recovery); INCREMENT 5 EXECUTED 2026-12-09 at `7f30bfb`: 237 checks, 227 PASS, 0 FAIL, 10 named NOT RUN, item 1 `boot-store-credential-refused` (decoy relaunch exited code 2, no listener, port free) and item 2 `auth-store-outage-recovery` (login 204, logout 204 after normal relaunch); INCREMENT 6 EXECUTED 2026-12-10 at `92dfb82`: 242 checks, 232 PASS, 0 FAIL, 10 named NOT RUN, item 1 with 7 PASS subchecks (decoy credential plus five refused-setting relaunches: exit code 2, expected token on stderr, port free, no listener); two preflight refusals (memory guard, container restart) executed nothing; INCREMENT 7 EXECUTED 2026-12-10 at `7d5c463`: 239 checks, 230 PASS, 8 NOT RUN, 1 FAIL — outage applied/restored, login and `/auth/me` 503 `SESSION_STORE_UNAVAILABLE`, inventory 403 `ACCESS_DENIED`; production fix applied to `SessionStoreFailureFilter` (translation on every `/api/v1/` surface, unit-tested, CI green at `c48b9d5`), second execution at `c48b9d5` reproduced the same FAIL because the phase-A frozen JAR predates the fix; PHASE-A RE-FREEZE EXECUTED 2026-12-10 (`run-20261210T082943Z`: JAR `41e73911…` rebuilt from `30b0a01`, unchanged tool/migration/pom/lock/wrapper hashes, item 14 carried forward) and INCREMENT 7 RE-EXECUTED: 248 checks, 240 PASS, 8 NOT RUN, 0 FAIL — store outage fail-closed 503 `SESSION_STORE_UNAVAILABLE` on login, `/auth/me` and inventory, anonymous caller denied at the admission boundary, recovery 200/200, item 1 seven boot subchecks PASS; INCREMENT 8 TOOLING PREPARED 2026-12-10 (items 6/7): three run-owned copies of the frozen JAR, each with one descriptor mutated (malformed JSON, missing declaration, incompatible kind), booted to prove 503 `INVENTORY_UNAVAILABLE` without fabricated modules, anonymous denial, and frozen-jar payload-hash recovery; FIRST EXECUTION ATTEMPT 2026-12-10 ran the matrix, credential refusals and store recovery (246 checks, cleanup/preservation PASS) then refused at the variant build with `CATALOGUE_FAULT_TARGET_MISSING` (fat-JAR entry path); harness fixed at `969c561` and variant build validated end to end; INCREMENT 8 RE-EXECUTED 2026-12-10 at `c924f14`: 251 checks, 245 PASS, 6 NOT RUN, 0 FAIL — three descriptor-fault variants fail closed 503 `INVENTORY_UNAVAILABLE` without fabricated modules, anonymous denied, frozen jar untouched and payload-hash recovery equal to baseline; INCREMENT 9 TOOLING PREPARED 2026-12-10 (item 9 timeout): a run-owned owner transaction holds an ACCESS EXCLUSIVE lock on `access.role_permissions`, the inventory catalogue read hits its 5 s JDBC statement timeout and must fail closed as 503 `INVENTORY_UNAVAILABLE` with a bounded envelope, then ROLLBACK releases the lock and the same session recovers the pre-fault payload hash; INCREMENT 9 EXECUTED 2026-12-10 at `4aa7b0f`: 252 checks, 247 PASS, 5 NOT RUN, 0 FAIL — the locked catalogue read timed out at 3040 ms and failed closed 503 `INVENTORY_UNAVAILABLE` with no leaked detail, ROLLBACK restored a payload identical to baseline `d2bbfe1e…`, frozen JAR `41e73911…` unchanged; ITEM 12 GLOBAL ADMISSION SATURATION DOCUMENTED 2026-12-10 AS AN INTENTIONAL LIMIT (eight item 12 subchecks PASS including the bounded denial burst; a saturation flood would consume the 600-request budget, starve the remaining sweep and deny every later probe — no execution, no claim); INCREMENT 10 TOOLING PREPARED 2026-12-10 (item 13, whole scope): the T4 UI harness is extended to eleven browser journeys with titles and per-journey DOM sha256 evidence — anonymous redirect, authenticated four-language journey, disabled login, no membership, inactive membership, revoked session on reload, CSRF-rejected revoke with the browser session intact, inventory outage with recovering retry, empty audit state, role without `platform.inventory.read` denied without any API request, and delayed bootstrap keeping every choice disabled — backed by a second company (`TENANT_ADMIN` role without inventory permission) and three negative identities reusing the operator bcrypt hash, with strict report gates (`JOURNEYS_INCOMPLETE`, `JOURNEYS_UNEXPECTED`, `JOURNEYS_SKIPPED`, `JOURNEYS_EVIDENCE_INVALID`); INCREMENT 10 EXECUTED 2026-12-11 under an explicit owner go: two harness defects refused before any journey ran — the new seed declared `actors` inside its transaction block and read it after that block (`ReferenceError` only reachable once fixtures actually seed), and the revoked-session journey waited on a `**/login` glob that ignores the `?returnUrl=` redirect — both fixed (declaration hoisted, sanitised seed failure reason, wait pattern accepting the query), the frontend dist was rebuilt after `ARTIFACT_STALE`, and the final run reported `L07_UI_JOURNEYS_OK journeys=11` with 11 expected, 0 skipped/unexpected/flaky and `L07_UI_VERIFY_OK`; item 13 PASS as a subcheck; INCREMENT 11 TOOLING PREPARED AND EXECUTED 2026-12-11 under an explicit owner go: the five remaining named NOT RUN subchecks now have executable checks — the runner records its owned-JVM stop report (item 1), proves client-side session-fixation resistance and a differing issued identifier (item 2), executes the guarded `revoke-sessions-local` CLI once and requires the `identity.sessions.revoked_all` control-plane row plus a 401 after revocation (item 8), records the trace-id envelope with family C `correlation_id` null as the designed absence (item 8), and accepts only the newest complete L05 evidence covering pooled reuse and rollback scope clearing (item 10, cross-reference); a packaged-receipt preflight (`PACKAGED_RECEIPT_DRIFT`) refuses a stale receipt before any side effect and the receipt was refreshed by `npm run check:backend` on the frozen JAR `41e73911…`; TWO REFUSALS BEFORE THE GREEN RUN: the rotation probe and the post-revocation probe both expected `AUTHENTICATION_REQUIRED` while a presented unknown cookie is refused 401 `SESSION_EXPIRED`, and the count parser expected the wrong CLI output prefix (`revoke-sessions-single` instead of `SESSIONS_REVOKE_OK … sessions=N`), both fixed and unit-tested; FINAL RUN at `tmp/l08-integrated/http-5f7b77f6-2421-4605-8716-b80832933f49/`: 252 checks, 252 PASS, 0 FAIL, cleanup PASS, fault residue 0, preservation baseline unchanged, the five subchecks PASS (stop report seven forced stops with final port free; forged session refused; CLI revocation of 2 sessions with matching family A row and post-revocation 401; trace-envelope with null persisted correlation; L05 `b08e4559…` reference), `acceptance=false` and every item still NOT RUN as a full protocol item; BOUNDED L08 ACCEPTANCE RECORDED 2026-12-11 under option A of the dossier (§5) — items remain NOT RUN as full items, item 11 ABSENT (D2), login/self-service audit absence excluded by name, no full fourteen-item PASS claimed | NOT VERIFIED | Implementation phases; [activation protocol](phase-3/02-L08-ACTIVATION-PROTOCOL.md), [decision dossier](phase-3/03-L08-DECISION-DOSSIER.md) and [D1–D5](#5-open-owner-decisions); evidence `tmp/l08-integrated/run-20261208T100218Z/`, `tmp/l08-integrated/http-fc5c90be-4785-4ddc-9eab-0d16644005e7/`, `tmp/l08-integrated/http-5c680f40-0d38-40e3-838f-8d9dc9bbb7af/`, `tmp/l08-integrated/http-dd942602-7de4-4a8c-8a02-428316694d4c/` (refused), `tmp/l08-integrated/http-8eba908d-0123-4f1a-8fca-601b92cdcaac/`, `tmp/l08-integrated/http-a7ac48a6-2f8b-4a54-a8b1-fa0de7e949ee/`, `tmp/l08-integrated/http-725a9f25-f488-4dcb-8fd9-38870e55bc5f/`, `tmp/l08-integrated/http-36e9c854-65b5-4d9f-865e-7a690141d8d0/`, `tmp/l08-integrated/http-a34a84c8-c2dd-446e-918c-ea56363a409f/` (contract deviation), `tmp/l08-integrated/http-ffd60441-1972-40aa-96e4-f3ea23e6bae2/` (frozen-artifact rerun), `tmp/l08-integrated/http-4fc295d4-780a-4f21-90f4-3ced7f22f6f2/` (refrozen rerun), `tmp/l08-integrated/http-c3457a08-a833-491f-9daa-7abdb794f5b0/` (descriptor-fault attempt, harness defect), `tmp/l08-integrated/http-b98b904f-a130-4295-826f-18bc1bc1eb12/` (descriptor-fault rerun, 0 FAIL), `tmp/l08-integrated/http-b3021391-b001-4b39-b5ea-23ad00c3cc13/` (item 9 timeout, 0 FAIL), `tmp/l08-integrated/http-5f7b77f6-2421-4605-8716-b80832933f49/` (increment 11, 252 PASS 0 FAIL), `tmp/l07-ui/run-18dea852-5e02-4770-b923-6b232c859ed4.json` (prepare) and `tmp/l07-ui/journey-9296eff8-6845-4753-935b-dec01f1626bb.json` (item 13, eleven journeys); phase-A inputs `tmp/l08-integrated/run-20261208T100218Z/` and `tmp/l08-integrated/run-20261210T082943Z/` |
| Local developer experience (Lot 1) | DELIVERED 2026-12-07 under owner instruction; no architectural decision changed | IMPLEMENTED: `jdk:ensure`, `environment:start`, `dev:up`, quickstart | TESTED at unit level (46 tests for the JDK/dev-up tooling: policy, environment/port/preflight guards, the exported stop helper — graceful intent, forced escalation on refusal or after eight seconds, survival reporting and a machine-written stop report — exported supervision — spawn failure, premature exit, SIGINT/SIGTERM mapping, disposable listeners — readiness polling, and, added 2026-12-08, a hardened downloader: per-process `.partial` staging adopted only after size and SHA-256 pass, stale-fragment purge, real abort on oversize, idle and overall timeouts, redirect-host refusal, interruption/retry, plus installation paths — installed, refused-by-inspection with cleanup, reused, corrupt archive refused before extraction — and the Windows extractor selection: System32 bsdtar on win32, plain GNU tar elsewhere) and EXECUTED live 2026-12-07 at `f74de19` under an explicit owner go: dedicated container started and healthy, backend liveness `200 {"status":"UP"}`, frontend `200` (`<title>AUTHORITY`), the three listeners loopback-only, protected containers unchanged by `environment:verify`; no browser interaction; stop then used the forced fallback. On 2026-12-08 the real 205,421,281-byte archive was downloaded and installed through the hardened path after the extractor was pinned to the System32 bsdtar (Git-Bash resolves GNU tar, which cannot read the ZIP), with empty problem lists, Temurin `21.0.13+9` and a second run reporting `JDK_READY source=project`; a console-control-event drill delivered `CTRL_C_EVENT` but Node did not convert it to SIGINT with stdin detached, so a true interactive Ctrl+C remains the one unexercised stop path | [Local quick start](../LOCAL-QUICKSTART.md), `tools/jdk.mjs`, `tools/dev-up.mjs`; `tmp/dev-up-live/live.log`, `tmp/dev-up-live/evidence-2026-12-07.json` and `tmp/dev-up-live/stop-helper-2026-12-08.json` (ignored) |
| Login throttle durability (T5) | DECIDED 2026-12-02 (owner tranche): unchanged thresholds, durable shared store | IMPLEMENTED (V6) | TESTED locally 2026-12-02 (204 unit tests; two browser journeys; JDBC draft at V6); V1–V6 green remotely at `d00b7df` (run 46832991435) | V6, `JdbcLoginThrottleQualification`, migrations job |
| Audit retention (T6) | DECIDED 2026-12-02 (owner): 90-day window, guarded tool disabled; maintenance and orphan enumeration decided 2026-12-03 ([ADR-0022](../adr/ADR-0022-maintenance-tenant-enumeration.md), [ADR-0023](../adr/ADR-0023-audit-orphan-tenant-enumeration.md)) | IMPLEMENTED (V9/V10 identifier-only grants, tool, no scheduler) | TESTED locally 2026-12-03 (10 retention tests; dry run enumerated one tenant; activated runs purged 1/1/1 eligible rows, preserved newer rows, a repeat observed 0/0/0, and one `audit.retention.executed` record was verified; orphan proof reported `tenants=3 orphans=2 observed=2/0/0` and removed exactly `2/0/0` with the recent orphan row preserved). The 2026-12-05 correction makes every purge and the proof one transaction with the evidence run ID as record ID; the ten-test retention suite covers it, and a real fault injection was EXECUTED 2026-12-07 at `60f12bb` on the disposable database (temporary proof-insert trigger; transaction aborted, `OUTCOME_UNCONFIRMED`, no record, no evidence file, counts unchanged; zero eligible rows so deleted-row restoration is not demonstrated; commit/post-commit interruption still open) | `ADR-0018`, `ADR-0022`, `ADR-0023`, `tools/audit-retention.mjs`; activation and main-database scope resolved by the owner-delegated decision of 2026-12-23 (U-04 option A: keep the bounded state; scheduling, broader activation and main scope deferred until the X-01 reopening or a deployment decision; any activation requires a separate explicit owner go) |
| Audit tamper evidence (ADR-0024 slice B) | APPROVED 2026-12-04 (owner, slice B only; slices C, A and D deferred) | IMPLEMENTED (new `audit.integrity.anchored` taxonomy, guarded `tools/audit-integrity.mjs`, manifest `audit` block) | TESTED locally 2026-12-04 (17 audit-integrity tests and 22 backup tests, including simulated snapshot/refusal regressions; backend metadata acceptance and rejection tests) and EXECUTED 2026-12-07 on the disposable `authority_pro_l07_ui_test` at `4761450` under an explicit owner go: activated anchor over 22 canonical rows wrote record `76f1dc44` (schema_version 2, digest `013105ce…`, closed window), `verify` MATCH, tampered anchor DRIFT (exit 2), cross-database anchor refused before access, missing activation refused with no write, main database refused; a version-3 demo backup manifest with the `audit` block (23 rows) was created and restored in 453 ms. The H08 integrated protocol was EXECUTED 2026-12-12 at `8d710bb` (one writer role fix: the guard now connects as the runtime identity, the only one with `INSERT` on `audit.control_plane_records`): anchor over 41 rows MATCH, 300 concurrent writer rows with the manifest capturing 31 of them mid-write and `match.catalog/flyway/audit` true after a 596 ms restore, expected backdated DRIFT (exit 2), interrupted dump with no retained pair and a clean 448 ms rerun, six refusals at exit 2, main Flyway unchanged at 1 | [ADR-0024](../adr/ADR-0024-audit-tamper-evidence.md); `tmp/audit-integrity/run-76f1dc44-…`, `run-d401de34-…`, `run-2156c9b3-…` and `tmp/backup-run/98966c18-…`, `62730a9d-…` (ignored); detection only from anchor to anchor |
| Master directive Phase 0 audit (T7) | PRODUCED 2026-12-02 against the owner's final-socle vision | AUDIT COMPLETE, implementation gated | REVIEWED against source, tools, tests and CI; classification uses IMPLEMENTED / PARTIAL / DOCUMENTED ONLY / ABSENT / OWNER DECISION | [Phase 0 audit and roadmap](MASTER-DIRECTIVE-PHASE-0-AUDIT.md); increments G1–G13 proposed |
| Self-service session revocation (G2a) | IMPLEMENTED 2026-12-02 without a new permission or schema | IMPLEMENTED | TESTED locally 2026-12-02 (4 controller tests, 2 service tests, 3 preferences tests; 208 unit and 8 packaged backend tests; 105 frontend tests) | `POST /api/v1/auth/sessions/revoke-others`; guarded operator enable/disable and forced session purge were subsequently delivered under ADR-0019 |
| Session inventory and targeted revocation (G2b) | IMPLEMENTED 2026-12-02 without schema or new permission | IMPLEMENTED | TESTED locally 2026-12-02 (6 controller and 4 adapter tests, 4 service and 4 preferences tests; 218 unit and 8 packaged backend tests; 113 frontend tests); five Foundation jobs succeeded at `c3be4b9` (run 46880003252) | `GET /api/v1/auth/sessions`, `POST /api/v1/auth/sessions/revoke`; derived SHA-256 reference, 404/409 semantics |
| Administrative account lifecycle (G2b) | DECIDED 2026-12-03 (owner tranche, [ADR-0019](../adr/ADR-0019-guarded-account-lifecycle.md)): guarded operator command, no administrative HTTP API | IMPLEMENTED (V7, operator tool) | TESTED locally 2026-12-03 (8 lifecycle unit tests, 7 guarded-tool tests; 226 unit and 8 packaged backend tests; E2E disable/enable with forced session purge on the disposable `authority_pro_l07_ui_test` database); V1–V8 green remotely at `da8b02c` (run 47089002369) | `tools/identity-lifecycle.mjs`, `disable-local`/`enable-local`, action codes `identity.account.disabled`/`identity.account.enabled`; V7 adds only column-level provisioner grants |
| Operator-assisted password reset (G2b) | DECIDED 2026-12-03 (owner tranche, [ADR-0020](../adr/ADR-0020-guarded-password-reset.md)): guarded stdin mode, no email and no HTTP API | IMPLEMENTED (V8, operator tool) | TESTED locally 2026-12-03 (11 reset unit tests, 8 guarded-tool tests; 237 unit and 8 packaged backend tests; E2E reset with hash rewrite, revision bump, forced session purge and audit row on the disposable `authority_pro_l07_ui_test` database); V1–V8 green remotely at `da8b02c` (run 47089002369) | `tools/password-reset.mjs`, `reset-local`, action code `identity.password.reset`; V8 adds only column-level hash-write grants plus `user_id` `SELECT` |
| Operator-issued global session revocation (G2b) | DECIDED 2026-12-03 (owner tranche, [ADR-0021](../adr/ADR-0021-guarded-session-revocation.md)): guarded operator command, no administrative HTTP API | IMPLEMENTED (operator tool, no migration) | TESTED locally 2026-12-03 (7 revocation unit tests, 7 guarded-tool tests; 244 unit and 8 packaged backend tests; E2E login, revoke and forced re-authentication on the disposable `authority_pro_l07_ui_test` database with an `identity.sessions.revoked_all` audit row); V1–V8 green remotely at `da8b02c` (run 47089002369) | `tools/operator-sessions.mjs`, `revoke-sessions-local`, action code `identity.sessions.revoked_all`; reuses the V7 session-deletion grants |
| Production HTTP profile (ADR-0013) | APPROVED 2026-11-30 (four owner parameters) | IMPLEMENTED (application side) | TESTED at unit/slice level (204 tests, 2026-12-01); no deployment | ADR-0013, phase 3 gate |
| Observability (T2) | DECIDED 2026-12-01 (owner tranche): loopback-only Prometheus scrape | IMPLEMENTED (twenty-seven alert rules: six infrastructure, twelve runtime and nine inert W2/W5 bootstrap; bounded runtime metrics without tenant labels: 9 counters, 5 gauges; loopback scrape and Alertmanager routing templates, not deployed) | TESTED locally (runtime metrics unit tests, `HttpBoundaryTest` scrape tests including runtime alert families, `BootstrapAlertRulesMetricsTest` for the conditional bootstrap families and `tools/observability.test.mjs` 8 tests covering rules, scrape target and loopback Alertmanager template; rules-to-scrape consistency) | [Observability gate](phase-3/01-OBSERVABILITY-GATE.md) |
| API contract (T10) | DECIDED 2026-12-01 (owner tranche): committed /api/v1 contract with a mechanical drift gate | IMPLEMENTED (13 operations, including the three OIDC federation routes) | TESTED locally; the generated document is compared at build time and any added, moved or removed path or method fails | Phase 2 OpenAPI file |
| CI hardening | DECIDED and DELIVERED under DEC-007 ([ADR-0017](../adr/ADR-0017-ci-security-gates.md)): frontend, security and migrations jobs, pinned actions, Dependabot, scans, SBOM, disposable migration qualification | DELIVERED | Five jobs green remotely at `058bedd` (run 47509419764, 2026-12-05, V1–V10) | `foundation.yml`, `dependabot.yml`, `.github/security/trivyignore` |
| Level D — durable publication and COMMANDER | BOUNDED EXIT RECORDED 2026-12-24 (P1–P5; not a production release, deployment or activation; H09 excluded) under the owner instruction "fait tt apart le H09 pour passer a la production proproment" (H09 excluded; prepare without deploying): ADR-0006 ACCEPTED option 2 explicit transactional outbox; outbox/inbox contract §9 owner gates decided with production parameters equal to the spike values; increments P1–P5 authorized | P1 and P2 IMPLEMENTED and remotely qualified on disposable databases; P3 IMPLEMENTED and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc` (P1: V11 runtime schema, allowlisted publisher, transactional inbox, dispatcher with lease fencing, audited replay and retention sweep; P2: V12 command idempotency, single Runtime scheduler primitive, worker identity, tenant-safe runtime metrics and alert rules; P3: V13 six workflow tables, durable workflow runtime with immutable versioned definitions, idempotent lifecycle commands, per-step authorization, transactional effects receipts, lease fencing and recovery, retries/backoff, approval gates, suspend/resume, cancel, reverse compensation, history, safe lifecycle outbox events and simulation); P4 PREPARED, NOT DEPLOYED (templates under `deploy/` and production hardening runbook; disposable PostgreSQL 16.16 Standard/PITR validation passed); P5 EXIT EVIDENCE AND RELEASE RECORD RECORDED at bounded-implementation level ([exit and release record](../19-LEVEL-D-EXECUTION/04-LEVEL-D-EXIT-EVIDENCE-AND-RELEASE-RECORD.md); not deployed) | P1 TESTED locally (420 unit/architecture/contract and 8 packaged tests; Spotless and JaCoCo green) and remotely (CI run `51605181175` at `c06d1cd`: V1–V11 migration qualification and 12-test `OutboxQualification` pass on disposable `authority_pro_ci`); P2 TESTED locally (440 unit/architecture/contract and 8 packaged tests; Spotless and JaCoCo green) and remotely (CI run `51622161106` at `bba6878`: V1–V12 migration qualification and 16-test `OutboxQualification` pass on disposable `authority_pro_ci`, all five jobs passed); P3 TESTED locally (446 unit/architecture/contract and 8 packaged tests; Spotless and JaCoCo green; guarded 12-test `WorkflowQualification` and V1–V13 `CiMigrationQualification` run in CI, remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`); P4 prepared and remotely qualified on disposable PostgreSQL 16.16 in CI run `51657387481` at `7ff5c2e` (all five jobs passed); P5 bounded exit evidence and release record recorded; main database at V1; bounded exit only, not a production release | [ADR-0006 decision record](../19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md); [spike evidence record](../19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md); [production hardening runbook](../19-LEVEL-D-EXECUTION/03-PRODUCTION-HARDENING-RUNBOOK.md); [Level D exit evidence and release record](../19-LEVEL-D-EXECUTION/04-LEVEL-D-EXIT-EVIDENCE-AND-RELEASE-RECORD.md) |
| Control Center runtime bootstrap client (ADR-0036) | ACCEPTED 2026-12-25 for the inert library; W1 wiring increment separately authorized 2026-12-29 ("go perimetre w1": fail-closed settings, key-provider abstraction, dev-only PKCS#12, conditional client bean) and W2 refresh slice separately authorized 2026-12-29 ("go pour tt ces etapes": ACTIVE/RETIRED trust-anchor enforcement, refresh/backoff policy, non-secret observability, inert single-flight scheduler; activation, enrollment, audit writer, OS keystore and gates still not authorized; W3 command/telemetry library slice authorized 2026-12-30 (L28 continuation: signed POST, command verification/execution, idempotency ledger, closed telemetry; inert, no activation); W4 conditional inert wiring separately authorized 2026-12-30 ("suite logique": conditional inert `RuntimeCommandProcessor` bean and never-started `RuntimeCommandScheduler`, no caller or activation); W5 command/telemetry observability slice separately authorized 2026-12-30 ("suite logique": non-secret logs, bounded metrics/gauges and local alerts for the inert scheduler, no activation); W6 bootstrap alert-rules and local routing slice separately authorized 2026-12-30 ("go": nine Prometheus alert rules for the W2/W5 bootstrap metrics, loopback Alertmanager routing template and rules-to-scrape consistency, no activation or audit writer) | IMPLEMENTED IN PART (library outside five closed roots, 40 tests plus 15 command/telemetry tests; W1 adds conditional `RuntimeBootstrapClient` bean disabled by default with no caller; W2 adds explicit `ACTIVE`/`RETIRED` trust-anchor enforcement, refresh policy, non-secret observability and an inert never-started `BootstrapRefreshScheduler` bean; W3 adds inert delivered-command verification/execution, atomic idempotency ledger and closed telemetry snapshot/send (`RuntimeCommandProcessor`, `CommandLedger`, signed POST); W4 adds conditional inert `RuntimeCommandProcessor` and never-started `RuntimeCommandScheduler` beans with no caller; W5 adds non-secret command/telemetry observability (`RuntimeCommandObservability`) wired into the still inert scheduler; W6 adds nine Prometheus alert rules for the W2/W5 bootstrap metrics, a loopback Alertmanager routing template and a rules-to-metrics contract test; no OS keystore/TPM, enrollment, key rotation, audit writer or gate wiring) | TESTED locally and remotely (40 library tests + 23 W1 wiring tests + 21 W2 refresh tests + 15 W3 command/telemetry tests + 6 W4 scheduler tests plus extended W4 configuration cases + 6 W5 observability tests + 2 extended scheduler tests + 1 W6 bootstrap alert-rules metrics test `BootstrapAlertRulesMetricsTest`, plus 8 `tools/observability.test.mjs` tests; 643 unit, architecture and contract tests and 8 packaged integration tests in clean verify 2026-12-30, Spotless clean 411 Java files, JaCoCo 73.34% line / 69.45% branch (642 before W6 with Spotless 410 and JaCoCo 73.34% / 69.45%; 634 before W5 with Spotless 408 and JaCoCo 73.00% / 69.15%); W6 commit `77e6854` pushed to `origin main` and Foundation run `52906268019` at `77e6854` passed all five jobs on 2026-12-31 with remote backend 643 unit, architecture and contract tests and 8 packaged integration tests; W5 commit `b5329e2` pushed to `origin main` and Foundation run `52739620534` at `b5329e2` passed all five jobs on 2026-12-30 with remote backend 642 unit, architecture and contract tests and 8 packaged integration tests; W4 commit `2a9fba1` pushed to `origin main` and Foundation run `52733153281` at `2a9fba1` passed all five jobs on 2026-12-30 with remote backend 634 unit, architecture and contract tests and 8 packaged integration tests; W3 commit `804c6dd` pushed to `origin main` and Foundation run `52722333337` at `804c6dd` passed all five jobs on 2026-12-30 with remote backend 628 unit, architecture and contract tests and 8 packaged integration tests; W1 commit `b38c396` pushed to `origin main` and Foundation run `52531523668` at `b38c396` passed all five jobs on 2026-12-29 with remote backend 580 unit, architecture and contract tests and 8 packaged integration tests; W2 commit `c7f94d8` pushed to `origin main` and Foundation run `52545604860` at `c7f94d8` passed all five jobs on 2026-12-29 with remote backend 601 unit, architecture and contract tests and 8 packaged integration tests; earlier 37 new tests and 483 tests remotely qualified in Foundation run `51770587616` at `2ed8762`, all five jobs passed 2026-12-25) | [ADR-0036](../adr/ADR-0036-control-center-runtime-bootstrap-client.md); ADR-0038 §15, §16, §17, §18, §19, §20 |
| Authority Control Center OIDC federation (ADR-0037) | ACCEPTED 2026-12-25 (owner instruction "il faut implementer le module authentification complet qui sera liées avec control center"); confidential backend client, V14 link table and login entry only; local S1 staging launcher and S2 OIDC client-secret file implemented 2026-12-30 under owner selection "Implémenter S1 + S2 (Recommandé)", plus local-only staging bootstrap modes and `tools/staging-bootstrap.mjs` executed locally on the fixed staging database; no production activation, hosted staging execution or main-database move | IMPLEMENTED locally (identity root; Authorization Code + PKCE S256, EdDSA/JWKS, `identity.oidc_identities`, session rotation, best-effort logout revocation, Angular login entry; local fail-closed `AUTHORITY_PRO_MODE=staging` launcher/datasource path; S2 `AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE` with exactly one secret source; local-only staging bootstrap modes `migrate-staging-local`/`verify-staging-local` and `tools/staging-bootstrap.mjs` executed locally on the fixed staging database; no hosted staging DB migration/bootstrap; `AUTHORITY_PRO_MODE=production` still fails closed with `MODE_INVALID`) | TESTED locally (71 new OIDC tests; nine local S1/S2 tests `OidcSettingsTest` +3, `LocalDatabaseInputTest` +3 and `SkeletonSettingsTest` +3 plus packaged staging/secret-file refusal assertions; two local staging bootstrap tests (`LocalDatabaseInputTest` +1 and `SkeletonSettingsTest` +1) plus extended packaged `migrate-staging-local`/`verify-staging-local` refusal assertions; 612 unit, architecture and contract tests and 8 packaged integration tests in clean verify 2026-12-30, Spotless clean 403 Java files, JaCoCo 71.89% line / 68.60% branch; 610 before that after local S1/S2 with JaCoCo 72.01% / 68.49%; 557 earlier at the OIDC lot; frontend 174 tests across 23 files; V1–V14 on disposable `authority_pro_l07_ui_test`; V1–V14 verified on local fixed `authority_pro_staging` (`STAGING_BOOTSTRAP_OK target=authority_pro_staging created=false migrations=14 history=14` and `STAGING_VERIFY_OK target=authority_pro_staging history=14`, ignored `tmp/staging-bootstrap/` evidence); live local Control Center exchange and Playwright journey 25/25 PASS on 2026-12-26 against disposable databases and a locally built Control Center; one-click local re-qualification 29/29 PASS on 2026-12-29 after Control Center fix `02fbf38`; remote CI run 52504436604 at `62a989f` passed all five jobs on 2026-12-29; commit `ec3adce` with the local S1/S2 increments passed Foundation run `52695091948` at `ec3adce` on 2026-12-30 (all five jobs; backend log 610 unit, architecture and contract tests and 8 packaged integration tests), and local bootstrap commit `eb43e1b` passed Foundation run `52709552854` at `eb43e1b` on 2026-12-30 (all five jobs; backend log 612 unit, architecture and contract tests and 8 packaged integration tests); a local packaged staging-mode startup smoke was executed on 2026-12-30 against fixed `authority_pro_staging` (liveness 200 UP, readiness 503 OUT_OF_SERVICE, OIDC disabled, HSTS/Secure cookie headers, no hosted contact)); hosted staging execution NOT EXECUTED, readiness gates S0–S5 and live on-staging S1/S2 qualification NOT MET; no production claim | [ADR-0037](../adr/ADR-0037-identity-oidc-federation.md); Identity and Access §10.17; OIDC staging qualification runbook |
| Control Center runtime bootstrap operating model (ADR-0038) | ACCEPTED AS DESIGN BASELINE 2026-12-25; W1 wiring increment authorized 2026-12-29 ("go perimetre w1": fail-closed settings, key-provider abstraction, dev-only PKCS#12, conditional client bean) and W2 refresh slice authorized 2026-12-29 ("go pour tt ces etapes": ACTIVE/RETIRED trust-anchor enforcement, refresh/backoff policy, non-secret observability, inert single-flight scheduler, and W3 command/telemetry library slice authorized 2026-12-30 (L28 continuation: signed POST, command verification/execution, idempotency ledger, closed telemetry; inert, no activation)) and W4 conditional inert wiring authorized 2026-12-30 ("suite logique": conditional inert processor and never-started scheduler, no caller) and W5 command/telemetry observability slice authorized 2026-12-30 ("suite logique": non-secret logs, bounded metrics/gauges and local alerts, no activation) and W6 bootstrap alert-rules and local routing slice authorized 2026-12-30 ("go": nine Prometheus rules for the W2/W5 bootstrap metrics, loopback Alertmanager routing template and rules-to-scrape consistency, no activation or audit writer) and W7 local alert-chain qualification authorized 2026-12-31 ("go option B": offline real promtool/amtool checks on the W6 rules, scrape and routing templates plus a committed promtool test fixture, no server, deployment or activation) | IMPLEMENTED IN PART — W1 to W7 slices only (fail-closed `BootstrapSettings` over allowlisted `AUTHORITY_PRO_BOOTSTRAP_*` keys, `InstallationKeyProvider` abstraction, dev-only PKCS#12 provider, conditional `RuntimeBootstrapClient` bean disabled by default with no caller, explicit `ACTIVE`/`RETIRED` key-status trust anchors, pure refresh/backoff rules, non-secret logs/bounded metrics/in-process alerts, an inert never-started `BootstrapRefreshScheduler` bean, inert W3 `RuntimeCommandProcessor`/`CommandLedger` signed POST, command and telemetry library, and conditional inert W4 `RuntimeCommandProcessor` and never-started `RuntimeCommandScheduler` beans, plus W5 non-secret command/telemetry observability (`RuntimeCommandObservability`) for the still inert scheduler, and W6 nine Prometheus alert rules for the W2/W5 bootstrap metrics, loopback Alertmanager routing template and rules-to-metrics contract test); OS keystore/TPM, enrollment, key rotation, audit writer, domain/TLS/clock operations and gate mapping remain design-only; ADR-0032 gates NOT IMPLEMENTED; production acceptance NOT MET | TESTED locally and remotely for W1, W4, W5 and W6, locally for W2 and W3 (one new W6 test `BootstrapAlertRulesMetricsTest`; 643 unit, architecture and contract tests and 8 packaged integration tests in local clean verify 2026-12-30; Spotless clean 411 Java files; JaCoCo 73.34% line / 69.45% branch; root `npm test` 444/444; W6 commit `77e6854` pushed to `origin main` and Foundation run `52906268019` at `77e6854` passed all five jobs on 2026-12-31 with remote backend 643 unit, architecture and contract tests and 8 packaged integration tests; 8 new W5 tests `RuntimeCommandObservabilityTest` 6 plus 2 extended `RuntimeCommandSchedulerTest` cases; 642 unit, architecture and contract tests and 8 packaged integration tests in local clean verify 2026-12-30; Spotless clean 410 Java files; JaCoCo 73.34% line / 69.45% branch; W5 commit `b5329e2` pushed to `origin main` and Foundation run `52739620534` at `b5329e2` passed all five jobs on 2026-12-30 with remote backend 642 unit, architecture and contract tests and 8 packaged integration tests; 6 new W4 tests `RuntimeCommandSchedulerTest` plus extended `RuntimeBootstrapConfigurationTest` cases; 634 unit, architecture and contract tests and 8 packaged integration tests in local clean verify 2026-12-30; Spotless clean 408 Java files; JaCoCo 73.00% line / 69.15% branch; W4 commit `2a9fba1` pushed to `origin main` and Foundation run `52733153281` at `2a9fba1` passed all five jobs on 2026-12-30 with remote backend 634 unit, architecture and contract tests and 8 packaged integration tests) and locally for W2 and W3 (16 new W3 tests; 628 unit, architecture and contract tests and 8 packaged integration tests in local clean verify 2026-12-30; Spotless clean 406 Java files; JaCoCo 72.72% line / 69.08% branch; W3 commit `804c6dd` pushed to `origin main` and Foundation run `52722333337` at `804c6dd` passed all five jobs on 2026-12-30 with remote backend 628 unit, architecture and contract tests and 8 packaged integration tests; 21 new W2 tests; 601 unit, architecture and contract tests and 8 packaged integration tests in local clean verify 2026-12-29; Spotless clean 401 Java files; JaCoCo 71.95% line / 68.21% branch; W1 commit `b38c396` pushed to `origin main` and Foundation run `52531523668` at `b38c396` passed all five jobs on 2026-12-29 with remote backend 580 unit, architecture and contract tests and 8 packaged integration tests; W2 commit `c7f94d8` pushed to `origin main` and Foundation run `52545604860` at `c7f94d8` passed all five jobs on 2026-12-29 with remote backend 601 unit, architecture and contract tests and 8 packaged integration tests); production acceptance remains NOT MET (staging drills and owner go required) | [ADR-0038](../adr/ADR-0038-control-center-runtime-bootstrap-production-operations.md) |
| Production deployment | NOT APPROVED (preparation programme authorized 2026-12-24 excluding H09, "préparer sans déployer": code, configuration, gates and runbooks only; Standard/PITR designed and validated on a disposable database now, real-volume acceptance withheld; no deployment or installation authorized) | PREPARED, NOT DEPLOYED (templates under `deploy/`: nginx TLS/reverse-proxy, systemd service/environment and prepared base-backup timer, PostgreSQL 16.16 PITR configuration, role bootstrap and fail-closed scripts; production hardening runbook) | NOT VERIFIED (only disposable PostgreSQL 16.16 PITR validation and template assertions; no nginx/systemd/TLS/browser or host rehearsal) | ADR-0006 decision record; Skeleton properties; [production hardening runbook](../19-LEVEL-D-EXECUTION/03-PRODUCTION-HARDENING-RUNBOOK.md) |
| Backup / restore | TARGETS DECIDED (ADR-0016, two tiers) | DEMO EXECUTED (2026-12-03; re-run 2026-12-07 with a version-3 manifest and `audit` block, restore 453 ms); FIRST MAIN ARCHIVE EXECUTED (2026-12-07: 16,273-byte V1 archive, local restore 232 ms); OFF-SITE COPY VERIFIED (external `D:\AUTHORITY-BACKUPS`, archive SHA-256 equal, restored from the copy four times at 312, 223, 252 and 333 ms); ESCROW FIRST RECOVERY TEST PASSED (ADR-0028: sealed off-site envelope, 393 ms from the copy) | Same-cluster V1 drill passed; off-site copy verified; host-loss protocol prepared and readiness re-checked read-only 2026-12-11 (local pair hashes equal to the 2026-12-07 values, external medium absent, fresh <24 h backup prerequisite for an RPO pass), drill NOT EXECUTED; H09 [dossier](phase-8/02-H09-MAIN-OFFSITE-RECOVERY-DOSSIER.md) DECIDED 2026-12-12 (A×6: bounded mechanics, main V1 only, condition 3 unmet) with exact gated commands; drill key generated outside the repository and its public key pinned 2026-12-12 (keyId `b47869c4…`, sign/verify exercised, tampered manifest refused), **EXECUTION DEFERRED 2026-12-12 by owner** — no machine-B restore, no negative run, no Lite acceptance; **H09 formally RE-SCOPED 2026-12-16 by owner** (closure brief D1 option B: deferred until deployment or hosting, residual risk accepted, the deployment gate carries the drill); P4 Standard/PITR design and disposable PostgreSQL 16.16 validation landed 2026-12-24 (no production WAL archiving, no real-volume or off-host timed restore, no backup schedule enabled; see [production hardening runbook](../19-LEVEL-D-EXECUTION/03-PRODUCTION-HARDENING-RUNBOOK.md)) | ADR-0016; ADR-0028; tool tests; restore drill evidence; backup evidence |
| Performance baseline | NO SLO SET | IMPLEMENTED (skeleton smoke) | MEASURED locally 2026-12-01 (p50/p95/p99); database and authenticated scope NOT MEASURED | [Performance baseline](phase-10/00-PERFORMANCE-BASELINE.md) |

## 3. What is true at this revision

- The backend builds and passes 681 unit/architecture/contract tests plus 8 packaged
  integration tests (local clean verify 2026-12-31 after the bounded FND-19
  pure policy contract socle, adding ten tests: `PolicyEvaluatorTest` 9 and
  `PolicyArchitectureTest` 1; 671 before that on 2026-12-31 after the bounded
  FND-13 read-only availability projection socle, adding ten tests:
  `AvailabilityProjectionTest` 9 and `AvailabilityArchitectureTest` 1; 661
  before that on 2026-12-31 after the bounded FND-18 read-only configuration
  socle, adding seven tests: `ConfigurationEngineTest` 6 and
  `ConfigurationArchitectureTest` 1; 654 before that on 2026-12-31 after the
  bounded FND-14 typed contract socle, adding eleven tests: `ContractEngineTest` 6,
  `ContractPayloadShapeTest` 4 and `ContractArchitectureTest` 1; 643 before that
  on 2026-12-30 after the inert W6 bootstrap alert-rules and local routing slice,
  adding one test: `BootstrapAlertRulesMetricsTest`; 642 before that after W5,
  adding eight tests:
  `RuntimeCommandObservabilityTest` 6 plus 2 extended `RuntimeCommandSchedulerTest`
  cases; 634 before that after W4; 628 before that
  on 2026-12-30 after the inert L28 W3
  command/telemetry library slice, adding sixteen tests: `RuntimeCommandProcessorTest`
  15 and `RuntimeBootstrapClientTest` +1; 612 before that on 2026-12-30 after the
  local staging bootstrap increment, adding two tests: `LocalDatabaseInputTest` +1 and
  `SkeletonSettingsTest` +1, plus extended packaged
  `migrate-staging-local`/`verify-staging-local` refusal assertions; 610 before
  that on 2026-12-30, adding nine tests for the local S1 staging launcher and S2
  OIDC client-secret file: `OidcSettingsTest` +3, `LocalDatabaseInputTest` +3
  and `SkeletonSettingsTest` +3, plus packaged staging/secret-file refusal
  assertions; 601 before that on 2026-12-29, adding
  twenty-one Control Center runtime bootstrap refresh (W2) tests; 580 before that,
  adding twenty-three Control Center runtime bootstrap wiring (W1) tests; 557
  before that, clean verify 2026-12-25, adding seventy-one Authority Control
  Center OIDC federation tests; 483 earlier tests, adding thirty-seven L17
  Control Center runtime bootstrap client tests; 446 before that, clean verify
  2026-12-24, adding six P3 durable
  workflow runtime tests; 440 before that, adding twenty P2 scheduler,
  command idempotency and runtime observability tests; 420 before that, adding
  fifteen P1 durable publication runtime tests; 405 before that, clean verify
  2026-12-21, adding eight
  Level C P1/P4/P5/P6 release-gate tests; 397 before that, adding six Level C P2
  trust-anchor drift-guard tests; 391 before that, adding four Level C P3
  release-signing drift-guard tests; 387 before that, adding the Level C P10
  inventory contribution projection tests; 385 before that, adding the Level C P9
  tuple loader, record validator, assembler and drift-guard tests; 364 before that,
  adding the Level C P8 compiled-package contract test; 363 before that, adding
  nine Level C slices 1–4
  audit-repair tests; 354 before that, adding sixteen Level C
  slice-4 read-only provenance-verification tests; 338 before slice 4, which
  added eleven Level C slice-3 read-only compatibility-evaluation and
  technical-package-validation tests; 327 before slice 3, which added
  twenty-four Level C
  slice-1 catalogue-record validator, capability-registry and classpath-loader
  tests and twenty slice-2 read-only dependency-resolution, lifecycle-plan and
  read-model tests; 307 before slice 2; 283 on 2026-12-16, including the copy-rehearsal database selection guard
  tests; five session-lifetime
  regression tests, five session-store failure filter tests, nine audit-store contract tests, the capability
  contract-type fixture, the attempt-admission tests and ten control-plane audit
  contract/schema/writer tests; 281 on 2026-12-05, 257 earlier on
  2026-12-05, 251 before that, 245 on 2026-12-04, 237 on 2026-12-03, 218 on
  2026-12-02, 204 on 2026-12-01, and before that 182 at `131eb81` and in CI at
  `841914b`), with five closed Modulith roots and the single approved
  `access -> audit::attempt-admission` edge. The clean verify also enforces
  JaCoCo line and branch coverage (55% / 53%; measured 63.49% / 56.16% on 2026-12-01)
  and deterministic Java formatting: Spotless 2.44.3 with Palantir Java Format 2.50.0
  checks every source at `process-sources`, and its first application normalized 214
  files on 2026-12-04 (local clean verify green with 245 unit and 8 packaged tests at
  that checkpoint; the qualification run 47276326538 at `4c875ff` on 2026-12-04
  included the check).
- All five Foundation checks jobs are green in GitHub Actions at `058bedd`
  (run 47509419764, 2026-12-05): documentation (91 documents, 178 tooling tests),
  frontend (Vitest, ESLint, Prettier, coverage thresholds and the production
  build), backend (257 unit and 8 packaged tests, JaCoCo gate and the Spotless
  Palantir formatting check), `security`
  (gitleaks, Trivy dependency scan blocking on fixable HIGH and CRITICAL, a
  non-blocking license report and a CycloneDX SBOM kept 90 days) and `migrations`
  (V1–V10 applied to an empty disposable PostgreSQL 16.15 pinned by digest,
  checksums validated, a second run proven to be a no-op, forced row security
  asserted on the five designed tables, and the closed provisioner lifecycle and
  V9 maintenance and V10 orphan-tenant enumeration privileges asserted). The V1–V7 qualification was `10746ce` (run 47055847250);
  the earlier qualification of 2026-12-01 remains run 46880003252 at `c3be4b9`
  (V1–V6), and the first remote V1–V6 qualification was `d00b7df` (run
  46832991435). The main database was not contacted. The earlier Java-setup
  failures used an unavailable version string (`21.0.13+9` instead of the
  published `21.0.13+9.0.LTS`); this does not describe every earlier run.
  Run 47289429609 at `7e93b02` was confirmed on 2026-12-04 before the H01/H03–H07
  corrections; run 47509419764 at `058bedd` covers them.
- The frontend builds and passes 174 unit tests across 23 files, with FR/EN/IT/AR and
  RTL support. ESLint, Prettier and the production build pass, and the test run
  enforces coverage thresholds of 87% statements, 80% branches, 88% functions and
  90% lines (measured 93.28% / 86.26% / 98.77% / 93.85% in the local run on
  2026-12-25 with the OIDC login entry; 167 tests and 93.32% / 86.06% / 99.57% /
  93.87% on 2026-12-25 before OIDC; 152 tests and 93.09% / 85.26% / 99.57% /
  94.85% on 2026-12-23 after the socle audit fixes; 150 tests and
  93.08% / 85.15% / 99.56% / 94.84% earlier the same day;
  92.55% / 84.64% / 99.53% / 94.46% on 2026-12-22;
  88.01% / 82.28% / 89.72% / 90.55% on 2026-12-04).
- Two browser journeys (one anonymous, one authenticated) passed locally on 2026-12-01 (tranche T4) and
  again on 2026-12-03 after V8 (including with a credential rewritten by the guarded reset): the guarded `tools/l07-ui.mjs run` executes two
  Playwright 1.65.1 Chromium journeys against the disposable
  `authority_pro_l07_ui_test` database, covering login, company-scope
  selection, overview permissions (TENANT_OWNER, platform.inventory.read),
  inventory, audit, preferences and FR/EN/IT/AR with RTL. The tool asserted main
  and other databases unchanged, protected containers unchanged and non-secret
  evidence at mode 0600; the earlier post-V7 run wrote
  `tmp/l07-ui/journey-cf33c026-f542-4eeb-9dda-822623ab07fe.json`, and the post-V8
  runs wrote `journey-ab835091`, `journey-25413c4a` (reset credential),
  `journey-0416c7f7` (restored credential), `journey-68973893` (after global
  session revocation), `journey-14ad8bcc` (after V9) and
  `journey-2335c55e` (after V10), all ignored. Journeys are local-only:
  no E2E job exists in CI and nothing ran against a main or production-like
  database.
- The login throttle is durable (2026-12-02, tranche T5): V6 stores per-source
  failures in `identity.login_throttle` (owner-owned, runtime DML only, no row
  security because the row predates tenant context) and two application instances
  share the counter. Thresholds are unchanged (five failures per fifteen-minute
  window, 1024 sources), a successful authentication deletes the row, and store
  failures fail closed. The packaged app applied V6 to the disposable
  `authority_pro_l07_ui_test` database, both browser journeys passed through the
  JDBC throttle, and the CI migrations job now asserts V1–V6 plus two-instance
  durability. The V6 change is green remotely: five Foundation jobs succeeded at
  `d00b7df` (run 46832991435).
- Audit retention is decided and guarded (2026-12-02, tranche T6, `ADR-0018`):
  the owner fixed a 90-day window, and `tools/audit-retention.mjs` only counts
  eligible rows unless `--execute` and `AUTHORITY_PRO_AUDIT_RETENTION=execute`
  are both provided. It refuses the main database by name and every database
  outside the four qualification targets, purges `tenant_records` one tenant at
  a time under the forced row-security context, and writes non-secret evidence.
  No scheduler exists. Ten retention tests cover refusals and statements; guarded
  purges and orphan-tenant coverage were executed on the disposable database on
  2026-12-03, as detailed below. Metadata redaction has explicit rejection tests;
  tamper evidence still lacks an executed anchor/verify qualification.
- The master directive Phase 0 audit is complete (2026-12-02, tranche T7): it
  compares the real repository with the owner's final-socle vision (N0–N7 plus
  eleven transversal mechanisms) and classifies each capability with evidence.
  The Core/métier boundary holds: no accounting, HR, stock or commercial rule
  exists in the five roots, so business modules are correctly absent. The
  proposed increments G1–G13 are ordered by risk and dependency; nothing beyond
  documentation changed, and the owner decisions listed in the audit still gate
  G5 and above.
- Self-service session revocation is delivered (2026-12-02, G2a): the authenticated
  and CSRF-protected `POST /api/v1/auth/sessions/revoke-others` deletes every other
  session of the caller through the existing JDBC session repository, keeps the
  caller's session, returns the number revoked and fails closed with 503 when the
  store is unavailable. No permission, migration or scheduler was added. The
  Preferences screen exposes the action in all four languages; four controller,
  two service and three component tests cover success, zero, unauthenticated,
  missing-session and store-failure paths. Guarded operator enable/disable and
  session purge were subsequently delivered under ADR-0019. The increment is green
  remotely at `febf67e` (run 46861371057).
- Administrative account lifecycle is delivered behind a guard (2026-12-03, G2b):
  no administrative HTTP endpoint exists. The packaged launcher gains the
  `disable-local` and `enable-local` modes, which read a bounded two-line secret
  stream, resolve one account by normalized login through the provisioner, apply a
  compare-and-set status transition with an authorization-revision bump, purge
  every stored session of that account, and append one `schema_version 2`
  control-plane audit row inside the same transaction; a lost transition, a missing
  provisioning guard or an audit failure rolls the whole change back. V7 grants
  the provisioner only column-level `SELECT`/`UPDATE` on `identity.users` and
  session deletion, never table-level reads. The guarded
  `tools/identity-lifecycle.mjs` command refuses the main database and every
  target outside the disposable qualification database, requires an explicit
  activation variable, and writes non-secret evidence. Locally, disabling then
  enabling `l07-ui-operator` ended with revision 11; a seeded session was purged
  (`sessions=1`) and the audit chain shows both rows. The remote V1–V8 run is
  green at `da8b02c` (run 47089002369).
- Operator-assisted password reset is delivered behind a guard (2026-12-03, G2b
  extension, `ADR-0020`): no email flow and no HTTP endpoint exist. The packaged
  `reset-local` mode reads a bounded four-line stdin stream (operator password,
  normalized login, new password twice), locks the credential row, rewrites the
  BCrypt hash with scheme `bcrypt`, bumps the authorization revision, purges every
  stored session of the account and appends one `schema_version 2`
  `identity.password.reset` record in the same transaction; a mismatch, missing
  guard or credential row, hash or audit failure rolls everything back with
  `PASSWORD_RESET_REFUSED`. V8 grants the provisioner only column-level
  `SELECT (user_id)` and `UPDATE (password_hash, scheme, changed_at)`; reading a
  stored hash stays denied. The guarded `tools/password-reset.mjs` refuses the
  main database and every target outside the disposable qualification database,
  requires `AUTHORITY_PRO_PASSWORD_RESET=execute`, accepts no password flag and
  writes non-secret evidence.
- Session inventory and targeted revocation are delivered (2026-12-02, G2b):
  authenticated `GET /api/v1/auth/sessions` lists the caller's sessions newest
  first with creation and last-access times plus a current marker, and the
  CSRF-protected `POST /api/v1/auth/sessions/revoke` removes exactly one session.
  Session identifiers never leave the server: both the list and the revocation
  use a SHA-256 reference recomputed per session, so a reference of another
  account cannot resolve. A foreign or stale reference is 404 `SESSION_NOT_FOUND`
  and the caller's own session is 409 `SESSION_CURRENT`; store failures remain
  503. The Preferences screen lists the sessions, marks the current one and
  closes an individual session in all four languages. No migration, permission
  or scheduler was added. The later guarded operator lifecycle covers account
  enable/disable and forced session purge; an administrative HTTP API stays absent.
- Operator-issued global session revocation is delivered behind a guard (2026-12-03,
  G2b extension, `ADR-0021`): no administrative HTTP endpoint exists. The packaged
  `revoke-sessions-local` mode reads a bounded two-line stdin stream (operator
  password, normalized login), resolves exactly one account through the
  provisioning guard, deletes every stored session of that account and appends one
  `schema_version 2` `identity.sessions.revoked_all` control-plane record in the
  same transaction; status, credential and authorization revision are unchanged and
  no migration is needed because V7 already grants session deletion. A missing
  guard, unknown account, purge or audit failure rolls everything back with
  `SESSIONS_REVOKE_REFUSED`; a zero count is a valid audited outcome. The guarded
  `tools/operator-sessions.mjs` refuses the main database and every target outside
  the disposable qualification database, requires
  `AUTHORITY_PRO_SESSIONS_REVOKE=execute` and writes non-secret evidence.
- Audit retention now executes end to end on the disposable
  `authority_pro_l07_ui_test` database (2026-12-03, R-008 partial, `ADR-0022`
  and `ADR-0023`): V9 grants `authority_pro_migrator` tenant-identifier
  enumeration only (`USAGE` on `tenancy`, `SELECT (tenant_id)`, one permissive
  policy; the label is not granted), and the tool counts unscoped tables under
  the owner role. V10 grants the equivalent identifier-only access on
  `audit.tenant_records` (`USAGE` on `audit`, `SELECT (tenant_id)`, one
  permissive policy), so orphan-tenant rows are no longer invisible.
  A guarded dry run enumerated one tenant and observed 1/1/1 eligible rows; an
  activated run deleted 1/1/1 and preserved newer rows; a repeat observed 0/0/0;
  a later activated run appended one `schema_version 2`
  `audit.retention.executed` control-plane record with target `retention`,
  service actor, the run identifier and exactly `policyRevision`,
  `windowStart`, `windowEnd` and `removedCount` metadata. With two seeded rows
  for an absent tenant, the dry run reported `tenants=3 orphans=2 observed=2/0/0`,
  the activated run removed `2/0/0` (record `6d7271de`, `removedCount: 2`), the
  recent orphan row was preserved and repeats observed and deleted `0/0/0`.
  The main database is still refused and activation remains an owner decision.
- Audit tamper evidence slice B is implemented at unit level (2026-12-04,
  [ADR-0024](../adr/ADR-0024-audit-tamper-evidence.md) approved by the owner):
  the taxonomy gains `audit.integrity.anchored` (control-plane target `integrity`,
  metadata `digest`, `rowCount`, `windowStart` and `windowEnd`, with a 64-hex
  digest and a zero-allowed row count). `tools/audit-integrity.mjs` computes an
  unkeyed SHA-256 over canonical rows ordered by tenant, then time and record
  identifier; tenant rows are read one tenant at a time under the forced
  row-security context and orphan tenants are enumerated through V10. It writes
  one bounded anchor record only when `AUTHORITY_PRO_AUDIT_INTEGRITY=execute`,
  refuses the main database, and verifies an external evidence file without
  printing row contents. Local corrections dated 2026-12-04 serialize fields as
  JSONB arrays (`jsonb-array-v1`, including nulls and outcome), reject impossible
  dates and future windows, and bind version-2 anchor evidence to its database,
  command and window before database access. Enumeration and all row reads share
  one exported read-only repeatable-read snapshot; backup fingerprints and
  `pg_dump --snapshot` use that same snapshot. New backup manifests are version 3
  and include an `audit` block only from schema V2 onward, avoiding absent audit
  tables in V1. Legacy no-audit archives remain catalog/Flyway-verifiable; old
  audit digests are explicitly refused, not reinterpreted or silently discarded.
  The external JSON manifest is plaintext and unauthenticated: AES-256-GCM
  authenticates the dump, not its sidecar. Seventeen integrity and twenty-two backup
  tests cover statements, mocked snapshot lifecycle, V1 behavior and refusals. The
  corrected path was EXECUTED on the disposable `authority_pro_l07_ui_test` on
  2026-12-07 at `4761450` under an explicit owner go: an activated anchor over 22
  canonical rows wrote `audit.integrity.anchored` record `76f1dc44` (schema_version 2
  with the 64-hex digest, row count and closed window in metadata), `verify` reported
  MATCH, a tampered anchor file reported DRIFT with exit 2, a cross-database anchor
  was refused before database access, a missing activation refused with no write, and
  the main database was refused by name. The same day, a demo backup of that database
  produced a version-3 manifest carrying the `audit` block (23 rows,
  `jsonb-array-v1`) and its restore into `authority_pro_restore_drill` passed in
  453 ms with equal catalog and Flyway fingerprints (both records
  `acceptanceEvidence: false`). No tamper-proof claim follows — detection is only
  from anchor to anchor, the manifest stays unauthenticated, and R-008 stays
  partially closed for main-database scope, trusted reference custody and slices C,
  A and D.
- Local developer experience delivered 2026-12-07 under owner instruction:
  `npm run jdk:ensure` reuses the pinned Temurin 21.0.13+9 JDK or installs the
  Adoptium archive after verifying its committed SHA-256 and size; `npm run dev:up`
  refuses on a missing JDK, unverified environment, missing JAR/dependencies or
  occupied `8080`/`4200`, starts the dedicated container through the existing
  guarded tool, then supervises backend `skeleton-local` and the Angular dev server
  with Ctrl+C cleanup. The backend child environment strips every override prefix;
  no trust-local shortcut exists, and `.env.example` now names the real `5434`.
  Refusal paths are unit-tested. A live `dev:up` startup was EXECUTED on 2026-12-07
  at `f74de19` after an explicit owner go: preflight reused the pinned project JDK
  (no download), the dedicated container reached `healthy` on `127.0.0.1:5434`, the
  backend answered `200 {"status":"UP"}` on liveness, the frontend answered `200`
  with `<title>AUTHORITY`, every listener bound loopback only, and a following
  `environment:verify` reported the three protected containers unchanged and no
  concurrent change. The run was stopped with the tool's win32 force fallback
  because the scripted session has no shared console for Ctrl+C; ports were freed
  and the container was left running as the quickstart states. No browser
  interaction occurred. Evidence: `tmp/dev-up-live/live.log` and
  `tmp/dev-up-live/evidence-2026-12-07.json` (ignored). The real JDK download and
  install were executed on 2026-12-08 after the extractor was pinned to the System32
  bsdtar (`tmp/dev-up-live/exercise-2026-12-08.json`, ignored); a true interactive
  Ctrl+C remains the one unexercised stop path.
- Documentation checks pass locally and in remote CI with 0 errors: 138 documents,
  1958 links, 13 diagrams, plus 458 tool tests (local 2026-12-31 after the W7
  local alert-chain qualification adding two fixture coverage tests in
  `tools/observability.test.mjs`; 456 before that after the hosted staging
  bootstrap procedure and static host provisioning tests; the W7 remote run
  `52919350403` at `6ebdc35` reported 458/458 tooling tests; the prior W6
  remote run `52906268019` at `77e6854` reported 444/444 tooling tests).
- Observability exposure is decided and tested (2026-12-01, tranche T2): the
  Prometheus endpoint is exposed read-only behind the closed chain and readable only
  by a direct loopback GET without forwarding headers; every other peer, method and
  endpoint stays 403, and `/actuator/metrics` and `/actuator/health` remain refused.
  The scrape carries the bounded request counter, MVC timings with histograms, JVM
  memory, GC and process metrics; `deploy/observability` ships twenty-seven
  Prometheus alert rules (six infrastructure, twelve runtime and nine inert W2/W5
  bootstrap), a loopback scrape template and a loopback-only Alertmanager routing
  template; `HttpBoundaryTest` requires always-on rule families in the loopback
  scrape, while `BootstrapAlertRulesMetricsTest` checks the conditional bootstrap
  families against a `PrometheusMeterRegistry` fed by both observability adapters.
  No Prometheus server, Alertmanager, webhook listener, delivery channel or
  representative database-backed latency baseline exists.
- A skeleton-scope performance smoke measures the packaged artifact without a
  database (2026-12-01, T3): 20 warm-up then 200 requests each on liveness,
  readiness and a denied path, ceilinged at 1 s p95 / 2 s p99, cross-checked
  against the bounded request counter, with evidence written to
  `backend/target/perf-baseline.json`. Local p95 is 4.6–7.2 ms and heap use
  44.9 MB under `-Xmx256m`; database-backed journeys, query-count assertions,
  soak, concurrency and SLOs remain unmeasured
  ([baseline](phase-10/00-PERFORMANCE-BASELINE.md)).
- The committed `/api/v1` contract is guarded mechanically (2026-12-01, T10): a
  test regenerates the document from the controllers with springdoc — using a
  refused-connection datasource stub, so no database is contacted — writes
  `backend/target/openapi-generated.json` and fails when its path/method set
  differs from the checked-in contract. The ten operations match today. Status
  codes, payload schemas and descriptions remain hand-curated and are not compared.
  This test is also the first to start the complete identity and inventory
  composition; it exposed and now covers the ambiguous injection of two
  same-type session-context repositories, resolved with explicit qualifiers.
  Exercising that composition raised measured coverage to 63.49% line and 56.16%
  branch.
- The Phase 2 blueprint exists as DESIGN ONLY in
  [phase-2](phase-2/00-TARGET-BLUEPRINT.md); nothing in it is approved, and Gate G2
  remains pending.
- Phase 3 increment 1 is implemented and tested: every application response carries
  framing, `nosniff`, referrer and permissions headers; increments 2 and 3 add the
  production profile and the deployment-side Angular CSP
  ([headers gate](phase-3/00-SECURITY-HEADERS-GATE.md)).
- Phase 3 increment 2 implements the application side of the production profile
  (ADR-0013, owner-decided 2026-11-30): the `production` profile refuses to start
  without an HTTPS public URL, a proxy allow-list, a Secure cookie and a `__Host-`
  session name; HSTS `max-age=15768000` is emitted only when an allow-listed proxy
  declares the request HTTPS, and forwarded headers from an unlisted peer are ignored;
  the session cookie becomes `__Host-authority_pro_session` and the CSRF cookie is
  `Secure`. No launcher activation, datasource path, real TLS/proxy rehearsal or
  browser load exists yet.
- Phase 3 increment 3 delivers the deployment side of the Angular document policy:
  `tools/csp-hashes.mjs` prints `script-src 'self'` plus the sha256 hash of the inline
  beasties script of a given build, and the template
  `deploy/nginx/authority-pro.conf.example` carries the resulting CSP alongside HSTS,
  TLS, same-origin `/api` proxying and forwarded headers. The hash is per build and
  moves with the artefact; the guarded L07 tool served the built bundle under this
  policy to Chromium on 2026-12-01 (both journeys, zero CSP violations), still on the
  local test server rather than nginx or TLS.
- The isolated qualifications were rerun on 2026-12-03 with L04 audit 36 checks,
  L05 identity/sessions 47 checks and L06 inventory 19 checks green, plus the L07
  journeys. That rerun exposed a latent guard defect: the identity profile
  required 17 relations and three throttle tables unconditionally, so the L05
  database frozen at V4 failed once V6 landed. The check now follows the applied
  history (16 relations and two tables below V6, 17 and three from V6) and pins
  the throttle columns; L06 now accepts its retained V1–V10 history while still
  pinning its V5 script. Evidence: `tmp/l04-audit/run-9bec0d3d-...json`,
  `tmp/l05-identity/run-c3c2cd83-...json`,
  `tmp/l06-inventory/run-46deb14d-...json`,
  `tmp/l07-ui/journey-c7cbdcc1-...json` (all ignored). After V10, the L07 prepare
  applied the last migration and two journeys passed again
  (`tmp/l07-ui/journey-2335c55e-...json`, ignored). The earlier runs were on 2026-11-28:
  L04 audit 36 checks, L06 inventory 19 checks at `606104f`; L05 identity/sessions
  47 checks at `131eb81`, including pool-reuse context clearing, rollback clearing,
  nested `REQUIRES_NEW` isolation with a refused joined scope switch, cross-tenant
  write denial, RLS isolation under four simultaneous tenant-scoped transactions, an
  atomic session cap: four parallel fresh sessions leave exactly the three newest, a
  lock timeout fails closed without inserting and rotation keeps the three newest,
  and revocation: a disabled account loses its profile, selected scope and audit
  grant, a disabled membership loses its scope, and `/auth/me` ends the session when
  the profile is empty (unit test). `environment:verify` confirms the main database,
  the public catalogue and the protected containers of other projects were unchanged.
  These historical L04–L06 runs do not qualify the later JDBC throttle or operator
  lifecycle. Two-instance throttle durability has separate V6 evidence; the guarded
  V7 lifecycle purges stored sessions immediately, as recorded above.
- The main database remains at V1; V2–V10 exist only as migrations and in isolated
  qualification databases. X-01 is decided
  ([ADR-0015](../adr/ADR-0015-main-database-level.md), option B): the main database
  stays at V1, `data-local`, `migrate-local` and `provision-local` refuse to start with
  `MAIN_DATABASE_NOT_QUALIFIED` unless `AUTHORITY_PRO_DATABASE` selects the disposable
  database, and the decision is revisited after a successful restore drill (P4).
- No production deployment or TLS/proxy rehearsal exists. Performance evidence
  covers only packaged skeleton probes/denials; authenticated browser evidence
  covers only the owner-gated disposable database. The production HTTP profile
  and proxy template are implemented but not qualified as a deployment.
- The restore drill passed on 2026-11-30: `authority_pro` (V1) was dumped read-only
  (16,223 bytes, 282 ms), restored into `authority_pro_restore_drill` (199 ms), and the
  18 catalog entries and the Flyway history compared equal; the target database was
  dropped and the container the tool started was stopped
  (`tmp/restore-drill/b9ebe6b3-5a92-4154-a3f9-591afb291757.json`, ignored). Scope is a
  same-cluster V1 drill with an empty dataset: no off-host copy, PITR, real-volume
  timing or measured objective. DEC-006 is decided
  ([ADR-0016](../adr/ADR-0016-backup-recovery-targets.md)): Lite RPO 24 h / RTO 4 h
  and Standard RPO 15 min / RTO 1 h, the latter conditional on a WAL/PITR design and
  a hosting decision, with acceptance conditioned on a timed off-host drill on
  real-volume data. Manual backups retain the newest 30 archives per series, but
  no scheduler or timed off-host drill exists and no target is verified. The X-01
  revisit trigger is met; reopening the migration
  decision remains an owner choice (dated revisit update 2026-12-23: no
  reopening is requested; option B stays in force and the main database stays
  at V1 — the five ADR-0015 preconditions are restated with their dated state
  in the revisit brief §7).
- A guarded manual backup tool exists (`tools/backup-run.mjs`, npm scripts
  `backup:run`, `backup:demo` and `backup:verify`, twenty-two backup tests): `create` accepts only an
  absolute destination outside the repository, dumps `authority_pro` read-only,
  records catalog and Flyway fingerprints, seals the archive with AES-256-GCM
  under an owner passphrase typed at each run and never stored (a synthetic demo
  run without a terminal may read `AUTHORITY_PRO_DEMO_PASSPHRASE`; the main
  source always prompts), writes a SHA-256
  manifest, keeps the 30 newest matching archives and deletes only its own file
  pattern; `verify` restores a sealed archive into the disposable
  `authority_pro_restore_drill` database, times the restore, compares catalog and
  Flyway fingerprints with the manifest and drops the target. A second, guarded
  demo source (`create --source demo`) accepts only the disposable
  `authority_pro_l07_ui_test` database, names its archives
  `authority_pro-demo-v7-...`, keeps a separate retention series and marks the
  manifest `sourceKind: synthetic-demo` with `acceptanceEvidence: false`; the
  manifest check rejects inconsistent demo/main labels but does not authenticate
  source metadata; coherent sidecar/name changes remain unprotected. Creation refuses
  with `DEMO_SOURCE_NOT_PROVISIONED` while that database is absent. The database
  exists for the L07 qualification (now V10). On 2026-12-03 the demo source was
  executed end to end: `create` produced a 54,484-byte sealed archive of the V9
  synthetic database (dump 646 ms, seal 258 ms, 53 catalog entries) and `verify`
  restored it into `authority_pro_restore_drill` in 668 ms with equal catalog and
  Flyway fingerprints and dropped the target (evidence
  `tmp/backup-run/a696a647-...json` and `...41fbb1b9-...json`, ignored). Both
  records carry `acceptanceEvidence: false` and the destination was a local test
  folder, not off-host. On 2026-12-07
  the same guarded demo source was re-executed at `4761450`: `create` produced a
  55,696-byte archive whose manifest is `version: 3` with an `audit` block over 23
  canonical rows (`jsonb-array-v1`, window closed at dump time), and `verify`
  restored it in 453 ms with equal catalog and Flyway fingerprints and dropped the
  target (`tmp/backup-run/98966c18-...json` and `...62730a9d-...json`, ignored).
  Also on 2026-12-07, at `879b459`, the main source was executed for the first
  time: `create` sealed a 16,273-byte archive of the V1 main database (dump
  410 ms, seal 130 ms, 18 catalog entries, Flyway V1, no audit block) into the
  local `C:\Users\admin\AUTHORITY-BACKUPS` folder, and `verify` restored it into
  `authority_pro_restore_drill` in 232 ms with equal catalog and Flyway
  fingerprints, within the Lite RPO/RTO at tool level; both artifact records
  carry tool-level `acceptanceEvidence: true` while their scope states local,
  not off-host (`tmp/backup-run/0dbf990b-...json` and `...466fb910-...json`,
  ignored). On the same day the owner copied the sealed pair to the external
  drive `D:\AUTHORITY-BACKUPS` (archive SHA-256 equal, `b0863862…`; manifest
  SHA-256 `8c7f5e18…`), and `verify` restored the off-site copy four times at
  312, 223, 252 and 333 ms with equal catalog and Flyway fingerprints, within
  RPO/RTO at tool level (`tmp/backup-run/5607661c-...json`, `...9fe6f12e-...json`,
  `f9862dd5-...json` and `a48e215c-...json`, ignored).
  The restore still runs on the same host and container and each record keeps
  the scope text "local test scope; not off-host", so this is an off-site copy,
  not a host-loss rehearsal. The demo source history check accepts any contiguous released
  history (V1–V10, at least one applied migration) instead of a hard-coded
  V1–V5 list, which had made the demo path unusable once V6–V10 landed; a tool
  test pins the acceptance and the refusals. Escrow is decided
  ([ADR-0028](../adr/ADR-0028-backup-passphrase-escrow.md): password-manager copy
  plus one sealed off-site copy, six-month recovery test) and its first recovery
  test passed on 2026-12-07: the sealed off-site envelope reproduced the
  passphrase and `verify` restored the off-site copy in 393 ms
  (`tmp/backup-run/ade0ac6f-...json`, ignored); the next test is due six months
  later or after any custodian change. The external-drive copy has only been
  read by the same host and container, so the
  ADR-0016 acceptance condition is not met: the tool-level timings are not an
  operational RPO/RTO acceptance and no host-loss rehearsal exists (its protocol
  is prepared in the off-site drill plan). The
  [backup and restore runbook](phase-8/00-BACKUP-RESTORE-RUNBOOK.md) records the
  failure model, manual cadence, 30-archive retention, both procedures, the
  passphrase-loss limit and the acceptance mapping; the host-loss rehearsal
  (protocol prepared) and the six-month escrow retest remain open. The owner
  deferred the host-loss stage on 2026-12-12; no fresh backup, machine-B restore,
  negative run or acceptance was produced. The
  [off-site drill plan](phase-8/01-OFFSITE-DRILL-PLAN.md) adds the prepared
  checklist (destination contract, synthetic DÉMO volume, command templates):
  on 2026-12-07 the owner supplied the external drive destination and the main
  archive copy was restored from it, but no synthetic DÉMO volume, host-loss
  rehearsal or escrow exists, and a synthetic volume would not be real data.

### Audit delta and local correction — 2026-12-04

The workshop review recovered five relevant conversations through supported session
history, with bounded/truncated windows, not an exhaustive chat archive. Current
source and executed evidence prevail over older estimates and plans. The
[consolidated mission report](MASTER-DIRECTIVE-PHASE-0-AUDIT.md#9-foundation-hardening-alignment-report--2026-12-04)
records the A–H findings and fourteen deliverable mappings.

Local baseline: 174 tooling tests, followed by 178 after four backup regressions;
22 focused backup tests pass. Rotation now fails closed on any missing, malformed,
unsafe or hash-inconsistent matching archive/manifest pair before deleting older
pairs; impossible, noncanonical and future manifest dates are refused. The policy
still keeps 30 per series. These tests use temporary synthetic files, not PostgreSQL,
a real backup, crash-safe publication or authenticated provenance. Earlier uncommitted
snapshot/JSONB corrections were preserved. Except for the later local session-lifetime
correction described below, backend/frontend source, migrations, workflows and approved
decisions were not changed in this audit.

Local security correction after that audit — 2026-12-05: absolute eight-hour expiry is
now enforced in the common session load, `CappedSessionRepository.findById`, which
deletes the expired session and returns none before any protected route can use it;
`AuthController.me` retains its explicit check. Both use the approved `SessionPolicy`
lifetime, and the 30-minute idle / 8-hour absolute / three-session policy is unchanged.
Five focused unit tests cover just-before, exact-boundary and later lookup, recent
activity not extending the deadline, missing sessions and creation-time preservation.
The full backend clean verify passed with 283 unit/architecture/contract and 8 packaged
tests (2026-12-16, including the copy-rehearsal selection guards; 281 on 2026-12-05
with the ten control-plane audit tests), coverage met and Spotless clean on
Temurin 21.0.13+9. This is local
repository-level evidence only: no JDBC/filter route matrix and no remote CI run qualify
the correction, so R-018 remains open to that extent. Update 2026-12-11: the L08 sweep
executed the eight-route JDBC/filter matrix as item-3 subchecks under the bounded
acceptance (item NOT RUN; 5-second clock margin; single-instance), qualifying R-018
only to that extent.

Local audit-retention correction after that audit — 2026-12-05: every tenant/global purge
and the `audit.retention.executed` insert now run in one SQL transaction, with the
evidence run ID used as the audit record ID. A failed statement rolls back all deletions;
a file-write failure after commit is reported as committed, never as “no row removed”.
The retention suite has ten tooling tests, four of which focus on one BEGIN/COMMIT,
proof ordering, count parsing and refusals. Real PostgreSQL fault injection was
EXECUTED on the disposable `authority_pro_l07_ui_test` on 2026-12-07, first at
`60f12bb` (proof insert failed, whole transaction aborted, no record or evidence
file) and then at `1a9d5e0` with six synthetic rows dated 2026-01-01: the failed
proof insert restored all six already-deleted rows; the following real purge
deleted 2/2/2 with the durable proof record; an evidence-file failure after commit
was reported as committed with the audit record present and no file written; and a
backend terminated mid-transaction left `AUDIT_RETENTION_OUTCOME_UNCONFIRMED`,
all rows restored and no proof. A fault exactly inside PostgreSQL COMMIT was not
injected because it would require crashing the shared container, so that window
remains unproven together with main-database scope, and R-019 stays open to that
extent (`tmp/audit-retention/qualification-r019-complete-2026-12-07.json`,
ignored).

Local identity-descriptor correction after that audit — 2026-12-05: `identity.json`
now declares the V6-owned `identity.login_throttle` relation as a control-plane
resource, and `ModuleCatalogueTest` pins that ownership. Global duplicate ownership
was already rejected by `ModuleManifestValidator`; no schema migration or live
schema-to-manifest comparison was added. R-024 is closed at descriptor scope only.

Local capability-type correction after that audit — 2026-12-05: provider resolution now
retains `contractType` and a requirement whose same-ID/same-version provider declares a
different command/query/event type is refused with `CAPABILITY_TYPE_MISMATCH`. One
negative and one positive fixture cover the comparison; the delivered manifests still
publish empty capability lists, so no dynamic provider is admitted by this correction.

Important confirmed residual defects override any broader historical delivery claim
(the session-expiry, retention-proof, identity-descriptor and capability-type defects are
corrected locally but remain open to their runtime qualification):

- External manifest source/date/audit metadata is unauthenticated (R-020).
- Access/inventory denies now pass through the bounded `audit.admission` facade and the
  direct SQL was removed; [ADR-0025](../adr/ADR-0025-bounded-attempt-admission.md) is
  approved for exactly one edge. The 2026-12-11 L08 sweep executed repeated denial,
  suppression and store-outage through real JDBC/filters as item-12 subchecks under the
  bounded acceptance (item NOT RUN; saturation excluded), and login/self-service
  revocation audit integration remains a named exclusion (R-022).
- Capability resolution now requires matching command/query/event types (R-023 corrected
  locally 2026-12-05); Identity's resource descriptor declares `login_throttle` (R-024
  corrected locally 2026-12-05).
- One narrow Java edge does not prove independent SQL ownership or absence of other
  functional coupling. The 2026-12-05 H07 map records ten cross-schema paths, including
  identity's four direct `audit.control_plane_records` writers, now a documented
  exception under [ADR-0026](../adr/ADR-0026-identity-control-plane-audit-append.md)
  (option A, no second edge) pinned by an action-code allowlist, seven
  contract/schema-drift/writer-inventory tests and the V2 column contract; runtime
  ownership/privilege proof is still pending. Catalog fingerprints do not prove complete
  schema integrity (R-025).

The [risk register](OPEN-RISKS-AND-UNKNOWNs.md) and
[remediation plan](FOUNDATION-9.5-ADAPTED-PLAN.md) specify closure evidence. These are
source-confirmed gaps, not attacks or newly observed production failures. No overall
quality score, user-capacity number, G0 approval or L08 acceptance follows from green
unit tests.

### Production readiness disposition — 2026-12-04

| Control group | State and remaining proof |
|---|---|
| HTTP profile, cookies, CSRF, HSTS, CSP, security headers | PARTIAL code/slice and local-HTTP browser evidence; actual TLS/proxy/application/browser topology UNVERIFIED |
| Authentication, permissions, isolation | PARTIAL bounded tests; all-route absolute expiry repair and integrated negative-path evidence required |
| CORS, trusted forwarding, secret custody | Closed-default/slice controls present; no qualified public topology, rotation/escrow or end-to-end proxy proof |
| Logs, metrics, health and errors | PARTIAL instrumentation and sanitization; readiness deliberately closed; operational collection/alert delivery not qualified |
| Graceful stop, pools, RAM, timeouts and retries | Configuration/limited tests only; authenticated load, global connection budgets, saturation and recovery UNVERIFIED |
| Jobs and durable event queues | ABSENT implementation; proposed contracts cannot be marked healthy or qualified |
| Backup, disaster recovery and capacity | PARTIAL first main archive, hash-equal off-site copy, four timed restores and a passed first escrow recovery test (ADR-0028); host-loss recovery, verified operational RPO/RTO and authenticated baseline UNVERIFIED |
| Production opening | NOT AUTHORIZED; repairs and explicit readiness/operational decisions required before exposure |

## 4. What is not true, despite older documents

- The project is not called AUTHORITY ONLINE. The blueprint title is historical.
- The repository is not frontend-free. L07 screens exist and are unit-tested.
- Test counts of 65/4 or 69 describe historical revisions, not the current suite.
- The main database is not migrated to V5.

Detailed contradictions and their corrections are in the
[documentation drift report](DOCUMENTATION-DRIFT-REPORT.md).

## 5. Open owner decisions

The Level A closure decisions were recorded by the owner on 2026-12-16 in the [closure decision brief](CLOSURE-DECISION-BRIEF.md) §5: D1 option B (H09 formally re-scoped, deferred until deployment or hosting, residual risk accepted); D2 option A (real-volume protocol and thresholds recorded, acceptance withheld until a real-volume archive exists); D3 option A (Lite is the only Foundation recovery target, Standard approved policy inactive); D4 option A (main stays V1, copy-rehearsal package before any reopening); D5 option A (bounded closure with the named limits, then Level B contract design only).

On 2026-12-16 the D4 copy-rehearsal package was prepared as a protocol only — restore the sealed main V1 archive into a fixed disposable copy, apply V2–V10, qualify the copy, measure a rollback — with its tooling gaps listed and nothing built or executed: [copy-rehearsal package](phase-8/03-COPY-REHEARSAL-PACKAGE.md). Later on 2026-12-16 the owner authorized the G1/G2 code work only, without any database or container execution: the guarded `tools/copy-rehearsal.mjs` (restore/migrate/drop, fixed copy `authority_pro_copy_rehearsal`, refusal helpers, eleven new tool tests) and the `migrate-local` backend guard accepting that copy selection only for `migrate-local` (two new backend tests; 283 unit and 8 packaged tests green locally) were delivered in code and unit-tested. Then, under a separate explicit go naming the restore only (no migrate, no drop, container already running), **G1 restore was executed 2026-12-16**: the sealed main V1 archive was restored into the marked copy `authority_pro_copy_rehearsal` (`copy-rehearsal-7b1ab481-e978-4076-9366-fd734f8255cd`), `COPY_REHEARSAL_RESTORE_OK` with restore 312 ms, catalog and Flyway equal to the manifest, main fingerprint unchanged before/after (re-checked independently), `environment:verify` green with three protected containers unchanged; non-secret evidence `tmp/copy-rehearsal/7b1ab481-e978-4076-9366-fd734f8255cd.json` (ignored), copy retained at V1 for G2. The main database stays at V1. Then on 2026-12-16, under a separate explicit go naming the migrate only (no drop, no forced container), **G2 migrate was executed**: the packaged migrate-local JAR (`25ad22ed…`, matching its receipt) applied V2–V10 on the marked copy — `COPY_REHEARSAL_MIGRATE_OK count=9 history=10`, migrate 5 336 ms, ten successful Flyway rows confirmed in read-only mode (54 catalog entries, `public` schema owner `authority_pro_owner`), main unchanged before/after (`mainUnchanged=true`), `environment:verify` green with three protected containers unchanged; non-secret evidence `tmp/copy-rehearsal/ee7f4b67-5c67-4b05-b1d8-d7cc5995a096.json` (ignored), copy retained at V10 for G3. Repeat count 0 and a separate Flyway validate were not run; G3 and G4 remain not started and precondition 3 of ADR-0015 §7 still lacks the full security suite on the copy. Later on 2026-12-16, under an explicit owner code-only go for G3 with Option A selected (bounded copy mode per suite, without any database or container execution), the guarded copy mode was delivered in code: shared `tools/copy-target.mjs` (fixed copy only, passed restore and migrate evidence plus live marker required, every other database including main refused), `--copy-rehearsal` on L04/L05/L06 qualifiers and L07 UI prepare/run/verify, `--database authority_pro_copy_rehearsal` on L08 HTTP, identity lifecycle/reset/sessions, audit retention/integrity, copy-aware backend guard for non-skeleton suite modes and copy-aware Java qualifiers; twelve new refusal/helper tests in `tools/copy-target.test.mjs` (337 tool-suite tests, 283 unit and 8 packaged tests green locally, Spotless clean, `check:docs` green). No suite was executed on the copy; the copy stays at V10 from G2, and G3 execution and G4 await separate explicit goes. Later on the same day, under a separate explicit owner go naming G3 on the fixed copy only, suite by suite, without drop or forced container, **G3 was executed 2026-12-16** against `authority_pro_copy_rehearsal` (marker `copy-rehearsal-7b1ab481-e978-4076-9366-fd734f8255cd`, V10): two copy-only corrections were committed at `7829c1b` (L05 catalogue expects six `TENANT_OWNER` permissions on V10; L07 copy prepare resets the leftover L05 provisioning guard via `COPY_GUARD_RESET`), then L04 (`checks=36`), L05 (`checks=47`), L06 (`checks=19`), L07 prepare/run/verify (eleven journeys on the copy), guarded revocation of the L07 sessions on the copy (3 + 1 + 1), L08 HTTP on the copy (252 checks PASS, 0 FAIL, `acceptance=false`, global items NOT RUN, item 11 ABSENT, cleanup PASS with database retained), identity lifecycle enable/disable, password reset, audit retention (0 rows removed) and audit integrity anchor/verify (16 rows MATCH) all ran green; host checks passed (`npm test` 337 passing; frontend coverage green; `check:backend` 283 unit and 8 packaged with Spotless; `check:docs` 0 errors); final `environment:verify` was green at `2026-12-16T13:24:40.852Z` with three protected containers unchanged, and a read-only canonical re-check confirmed main at V1 (`b78ef7702dbacb57e1ec80d61fc20d98b86be5554cf511cc2fa099c57de1af41`, 18 entries, one V1 row). The copy remains at V10 with its marker (no drop); this is local qualification of the empty V1-skeleton copy, not main or real-volume qualification, and G4 (timed rollback plan) remains not executed. Later the same day, **G4 rollback plan version 1 was prepared as documentation only** in the copy-rehearsal package §3 S4: scope and authority, six-step restore/cut-over procedure, data-loss window and measured skeleton timings (restore 312 ms, migrate 5 336 ms); no drop, rollback or main command was executed, no timed rollback record or real-volume timing exists, and precondition 4 of ADR-0015 §7 remains unmet. Details are recorded in the copy-rehearsal package §7 and §3 S4. On 2026-12-17, the owner **approved the bounded closure D5 and the Level B design package 00–05 as design baseline only**, recorded in the closure decision brief §6.1: the record maps D1–D5 and ADR-0015 §7 preconditions to dated evidence (G1–G3 executed on the empty V1-skeleton copy, G4 plan v1 documentation only, main V1 unchanged, no drop or rollback), keeps the named limits of that brief §6, and confirms as design baseline the catalogue dialect name `authority-catalogue-record` `0.1.0` and the ADR-0030 §5 envelope refinement. Still open: the identifier-length spike (`UNKNOWN — REQUIRES VERIFICATION`, not run), the read-model physical storage and availability query contract, and Level C machine validation of the inert fixtures (not authorized). This approval is design-only: no code, schema, validator, migration of the main database, drop, rollback or container action was performed or authorized. On the same day, the bounded identifier-length spike in 01 §4.1 was executed once as a local, read-only measurement: all seven illustrative catalogue IDs fit the manifest `contractId` limit 3–128 and both patterns (lengths 30–45, variable-segment sums 17–32 ≤ 115), with two recorded caveats (the catalogue pattern accepts trailing/doubled hyphens the manifest pattern rejects; a variable-segment budget ≤ 115 would be needed for any 1:1 mapping). The owner then recorded design-only decisions: the catalogue pattern is tightened to forbid trailing/doubled hyphens (7/7 illustrative IDs still valid, both edge cases rejected), the variable-segment budget ≤ 115 is adopted, and the catalogue and manifest namespaces stay separate with no 1:1 mapping; and for the read model (03 §6.1–§6.3) where the storage and availability query contract proposal stood, the decisions are: in-memory projection only, internal read-only query port without HTTP, startup scan only. No code, schema, validator, dialect file or manifest change was made; assembler placement (03 §6.4) and the Level C plan sketch in 05 §6 (validator and twelve conformance tests, not authorized) remain open, and the open items remain open. Later on 2026-12-17, under a separate explicit owner go naming Level C, the test-only catalogue validation tooling was delivered under `tools/` only: `tools/catalogue-record-validator.mjs` (fail-closed validator of the dialect `authority-catalogue-record` `0.1.0`), `tools/level-c-fixtures.mjs` (the eight inert fixtures F-01–F-08 verbatim) and `tools/level-c-conformance.test.mjs` (the twelve conformance tests of the extension contract register §11 plus eight fixture tests and thirteen validator checks, thirty-three tests in all), with `tools/level-c-conformance.test.mjs` added to the `npm test` script in `package.json`. Results: `npm test` 370/370 passing locally and `npm run check:docs` green with 0 errors; F-01/F-02 pass structure, F-03–F-08 are rejected with the expected codes (F-06 `PERMISSION_UNDECLARED`), 12/12 conformance tests pass; the frozen manifest `0.1.0` schema SHA-256 is unchanged (`58229fe2fd3699ed3dc278da55305417041494614068b4b7954522b49c56fce7`). Recorded observations: the heading count of component types says twenty-two while twenty-three are listed and the validator accepts the twenty-three listed names; the failure vocabulary of 03 §4 has no code for an Access denial (test 9 reports `failure: null`, missing `authorized`, without inventing a code); the `ui` block carries no permissions field so a UI permission claim in a manifest is refused by the frozen schema; conformance tests 9–12 run against a test-only reference evaluator of the seven states inside the test file, not a runtime read model. No runtime code, schema file, fixture in application paths, migration, endpoint, registry code, storage, container, database or backup action was performed; the validator is never imported by application code; assembler placement (03 §6.4), the compatibility tuple format and the deprecation window remain open and Level B stays approved as design baseline only, not exited. Also on 2026-12-17, the owner recorded the assembler placement decision for the read model (03 §6.4, design only): option A — inside the existing `runtime` root, adjacent to the L06 catalogue assembler, fed by compiled provider-owned declaration resources at startup, with no new root, edge, named export or manifest field; no code, assembler or projection exists. Later on 2026-12-17, under the owner's delegation of the next batch of recommended design decisions (no blocking, design only), the following were recorded design-only: the availability composition boundary in 03 §6.5 (the read-model port returns projection facts only; `currently executable` is composed only at the enforcement point holding the caller's Access decision on the request path; missing owner input fails closed); the twelfth failure code `AUTHORIZATION_DENIED` in 03 §4, distinct from `ENTITLEMENT_MISSING`, exercised on the test-only reference evaluator (still thirty-three Level C tests, `npm test` 370/370); the compatibility tuple record format in 04 §4.1 and the deprecation window with migration-plan record in 04 §4.2 (at least 180 days and at least one providing-module minor release, whichever ends later; removal only at the next major with a migration plan); the component-type wording corrected to twenty-three in 01 §6; **Level B exit recorded at design level only** (00 §3), with exit evidence met as approved design artifacts plus test-only validation and no schema file, runtime validator, projection, assembler, endpoint, storage or registry code; and the Level C contract design prepared design-only in `docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` (eight contracts: governed descriptors, capability registration, dependency resolution, lifecycle plan, version compatibility, UI contribution, trust boundary, technical package validation — all `À CONCEVOIR`, Level C not started in code). `npm run check:docs` is green locally with 122 documents, 1621 links and 12 diagrams; remote CI remained billing-blocked on 2026-12-17. Also on 2026-12-17, ADR-0035 (`docs/adr/ADR-0035-level-c-extensibility-contracts.md`) was written and accepted at design level only (owner-delegated): it records the Level C design baseline, fixes the UI contribution shape on the frozen manifest `ui.contributions[]` entry (`navigation` only, symbolic `routeKey`, declared `permission`) and adds a Level C implementation plan sketch (slices 0–4, proposal only, not authorized). None of these records authorizes code, execution or a runtime artifact. On 2026-12-18, under an explicit owner go naming slice 0 of the Level C plan sketch and nothing else, the test-only record tooling was delivered under `tools/` only: `tools/level-c-records-validator.mjs` (import-free fail-closed validators for the compatibility tuple record, the tuple-list conflict check, the migration-plan record, the lifecycle transition, the UI contribution entry and the package record; `{ ok, errors }` result, 64 KiB cap, prohibited-content scan), `tools/level-c-slice0-fixtures.mjs` (35 frozen inert fixtures, data only) and `tools/level-c-slice0.test.mjs` (13 tests, including a drift guard against the frozen manifest schema `uiContribution` entry and an application-code isolation scan), with the test file added to the `npm test` script in `package.json`; `npm test` passes 383/383 locally and `npm run check:docs` is green; the frozen manifest `0.1.0` schema SHA-256 is unchanged, and no runtime code, schema file, migration, new dependency or application import was added. Slices 1–4 of the sketch remain not authorized. Later on 2026-12-18, under a separate explicit owner go naming slice 1 of the Level C plan sketch and nothing else, the first bounded runtime implementation was delivered inside the existing `runtime` root only: fail-closed runtime catalogue-record validator `CatalogueRecordValidator` (`CatalogueRecord`, `CatalogueRecordException`), single-writer capability registration projection `CapabilityRegistry` and `CapabilityRegistryAssembler` (states `DECLARED -> VALIDATED -> REGISTERED`; duplicate ids reject every declaration with `CAPABILITY_AMBIGUOUS`, plus `OWNERSHIP_CONFLICT` when owners differ; undeclared permissions reject with `PERMISSION_UNDECLARED`), startup classpath scan `ClasspathCapabilityRegistryLoader` of `classpath*:authority-pro/catalogue-records/*.json` and bean wiring `CapabilityRegistryConfiguration`; UI contributions from frozen manifests are shape- and permission-validated and projected; a registered entry never grants a permission, entitlement, installation, activation or execution right. No packaged catalogue-record resource exists, so the packaged scan is empty and healthy; no new root, edge, named export, manifest field, HTTP endpoint, health indicator, schema file, migration or new dependency was added; the frozen manifest `0.1.0` schema SHA-256 is unchanged. Local `check:backend` passed on 2026-12-18 with 307 unit/architecture/contract and 8 packaged tests (24 new: 12 registry, 9 validator, 3 loader), Spotless, JaCoCo and architecture tests green; validation is local only (remote CI remains billing-blocked on 2026-12-18). Slices 2–4 remain not authorized and Level C is not exited. On 2026-12-18 a slice 2 design preparation (design only, NOT AUTHORIZED) was recorded in `docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` §12 (proposed read-only dependency resolution and lifecycle-plan evaluation over registered entries inside `runtime`, three query kinds without HTTP, exact-only rules, `DEPENDENCY_CYCLE` diagnostic, proposed closed lifecycle transition table, planned tests). Later on 2026-12-18, under a separate explicit owner go naming slice 2 and confirming those seven decisions, slice 2 was executed inside the existing `runtime` root only: read-only exact-only `DependencyResolver` (deterministic Kahn order with lexicographic tie-break, `DEPENDENCY_CYCLE` diagnostics via strongly connected components, degraded optional facts, sorted diagnostics), closed-table `LifecyclePlanEvaluator` (nine dialect states, shape codes, registered-state agreement, guards checked for presence only) and internal read-only query port `CapabilityReadModel` (resolve/explain/list over seven logical views, `executable` always `false`, missing owner inputs `AUTHORIZATION_DENIED` and `ENTITLEMENT_MISSING`, undeclared views `VIEW_SOURCE_UNDECLARED`) wired as `@Bean capabilityReadModel` in `CapabilityRegistryConfiguration`; validated dependency facts and validated `declaredId` retained without changing any validation rule. No new root, edge, named export, manifest field, HTTP endpoint, health indicator, schema file, migration, dependency or packaged catalogue record resource; no solver, no activation, no data deletion and no grant. Local `check:backend` passed on 2026-12-18 with 327 unit/architecture/contract and 8 packaged tests (20 new: 8 dependency resolver, 6 lifecycle evaluator, 6 read model), Spotless, JaCoCo and architecture tests green; validation is local only (remote CI remains billing-blocked on 2026-12-18). Slices 3–4 remain not authorized and Level C is not exited. On 2026-12-18 a slice 3 design preparation (design only, NOT AUTHORIZED) was recorded in `docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` §12: proposed read-only compatibility evaluation over recorded tuple facts and technical package validation logic returning `PASS`/`REJECT` with bounded codes inside `runtime`, as pure classes with caller-supplied facts, no Spring bean, no startup scan, no build/CI wiring and presence-only provenance. On 2026-12-19, under a separate explicit owner go naming slice 3 and confirming those prepared decisions, slice 3 was executed inside the existing `runtime` root only: read-only exact-only `CompatibilityEvaluator` over caller-supplied `04` §4.1 tuple facts (six closed states, `COMPATIBILITY_UNTESTED` when no tuple matches with no seventh state, `CONTRACT_INCOMPATIBLE` on conflicting outcomes, `INVALID_RECORD` on malformed input, deterministic and non-mutating, no cache and no grant) and pure `TechnicalPackageValidator` over already-assembled package facts (`PASS` with an empty code list only when metadata is valid, otherwise `REJECT` with bounded sorted codes; reuses `CapabilityRegistry`, `ModuleCatalogue` and `DependencyResolver`; presence-only `PROVENANCE_MISSING`; prohibited-content and size guards; claimed-outcome consistency with `OUTCOME_CODE_CONFLICT`/`CODE_REQUIRED`). No new root, edge, named export, manifest field, HTTP endpoint, health indicator, schema file, migration, dependency, packaged catalogue record resource, Spring bean, startup scan, classpath tuple loader, Maven plugin or CI wiring; no `CapabilityReadModel` change and no compatibility view; evaluation never returns `executable: true`. Local `check:backend` passed on 2026-12-19 with 338 unit/architecture/contract and 8 packaged tests (11 new: 5 compatibility evaluator, 6 package validator), Spotless, JaCoCo and architecture tests green; validation is local only (remote CI remains billing-blocked on 2026-12-19). Slice 4 remains not authorized and Level C is not exited. Later on 2026-12-19 a slice 4 design preparation (design only, owner-delegated, NOT AUTHORIZED) was recorded in `docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` §12: proposed read-only provenance verification inside `runtime` as one pure class (`ProvenanceVerifier`) over caller-supplied facts — detached Ed25519 signature through the JDK over a derived domain-separated canonical provenance statement, caller-supplied trust anchors with none shipped, two closed trust levels, outcomes `VERIFIED`/`UNTRUSTED` with a closed code set — with no Spring bean, startup scan, loader, build/CI wiring or change to slices 1–3. It added no code and authorized no verification, no registration gate and no key, secret or credential action; trust anchor source and custody, release signing, artefact digest observation, owner approval recording and enforcement at registration stay undecided. That preparation is superseded: later on 2026-12-19, under a separate explicit owner go naming slice 4 and its ephemeral in-memory test keys, slice 4 was executed inside the existing `runtime` root: `runtime.application.ProvenanceVerifier` (pure read-only verification over caller-supplied facts; re-runs `TechnicalPackageValidator` and never accepts a claimed `PASS`; derived domain-separated statement payload; subject and observed artefact digest binding; exactly one caller-supplied trust anchor with a recomputed key id; one detached Ed25519 signature through the JDK; matching owner approval fact for `approved-module-package`; `VERIFIED` with an empty code list or `UNTRUSTED` with bounded sorted codes). No new root, edge, named export, manifest field, HTTP endpoint, health indicator, schema file, migration, dependency, packaged catalogue record resource, Spring bean, startup scan, loader, Maven plugin or CI wiring; no change to the slices 1–3 classes; no trust anchor shipped, so every verification outside tests is `UNTRUSTED`; no real, release or drill key, signing tool or signed artefact; registration is gated on no verification result. Local `check:backend` passed on 2026-12-19 with 354 unit/architecture/contract and 8 packaged tests (16 new provenance-verifier tests using Ed25519 key pairs generated in JVM memory and never written to disk), Spotless, JaCoCo and architecture tests green; validation is local only (remote CI remains billing-blocked on 2026-12-19). Every slice of the plan sketch is executed, no further implementation scope is authorized and Level C is not exited. Ten post-sketch design preparations (P1–P10, design only, owner-delegated, **NOT AUTHORIZED**) were then recorded on 2026-12-19 in the Level C contract design §12 and in ADR-0035 §7 for enforcement of `VERIFIED`, trust anchors, release signing, artefact digest observation, owner approval records, rollback detection, third-party packages, build wiring of package validation, the tuple loader and UI contribution loading; they are recommended directions only, add no code, tool, file, key or wiring, and each needs its own explicit owner go. Later on 2026-12-19, under the owner instruction to audit everything and repair it, a minute audit of the executed slices 1–4 found and fixed nine bounded defects inside the existing classes and added nine tests, recorded in `docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` §12 and `docs/adr/ADR-0035-level-c-extensibility-contracts.md` §7 (claimed `REJECT` codes copied only when they match the bounded uppercase grammar; catalogue-id length checked before any regex; same-name classpath resources keyed by URL so none hides another; null-tolerant immutable copies in the public records with null elements rejected by a bounded code; compatibility tuples validated by the package validator; oversized reference lists rejected with `SIZE_LIMIT_EXCEEDED` alone; Unicode-space trimming aligned with the test-only JS reference; iterative strongly connected components plus self-dependency detection; strict three-part version grammar without leading zeros; null-safe provenance subject digest). Local `check:backend` passed on 2026-12-19 with 363 unit/architecture/contract and 8 packaged tests (354 before the repair), Spotless, JaCoCo and architecture tests green; validation is local only (remote CI remains billing-blocked on 2026-12-19). Two test-only fixture resources were added under `backend/src/test/resources/authority-pro/`; no new root, edge, named export, manifest field, HTTP surface, health indicator, schema file, migration, dependency, packaged resource, Spring bean, wiring, key or anchor; no change to the design baseline and Level C is not exited. Later on 2026-12-21, under a separate explicit owner go naming P8 of the post-sketch preparations and nothing else, the build-wired package validation contract test was delivered inside the existing backend test phase only: `CompiledPackageContractTest` assembles `PackageFacts` for each of the five compiled first-party modules (`access`, `audit`, `identity`, `runtime`, `tenancy`) from the compiled manifests (`packageId` `authority.f01.platform.<module>.package`, `moduleVersion` = manifest version, `manifestRef` = module id, dependency refs from `capabilities.requires`, UI refs from `ui.contributions`) and the packaged catalogue record scan of `classpath*:authority-pro/catalogue-records/*.json` (available, empty: no catalogue record resource is packaged), with no packaged compatibility tuple source (`List.of()`) and a blank provenance reference, then asserts that `TechnicalPackageValidator` returns `REJECT` with exactly `PROVENANCE_MISSING` alone for every module and the package id echoed; deterministic on repeat. No package record file or resource, no production code, no new root, edge, named export, manifest field, HTTP surface, health indicator, schema file, migration, dependency, packaged resource, Spring bean, startup scan, wiring, key or anchor, no workflow change, Maven plugin or CI wiring; provenance stays unverified and unenforced. Local `check:backend` passed on 2026-12-21 with 364 unit/architecture/contract and 8 packaged tests (363 before P8), Spotless, JaCoCo and architecture tests green; validation is local only (remote CI remains billing-blocked on 2026-12-21). P1–P7, P9 and P10 remain not authorized and Level C is not exited. Later on 2026-12-21, under a separate explicit owner go naming P9 of the post-sketch preparations and nothing else, the compatibility tuple loader was delivered inside the existing `runtime` root: fail-closed `runtime.application.CompatibilityTupleRecordValidator` (Java reading of the reference dialect `authority-compatibility-tuple` `0.1.0` of `tools/level-c-records-validator.mjs`; field lists, outcome lists, identifier, version, reference and date patterns and prohibited-content patterns identical); single-writer `CompatibilityTupleAssembler` (per-record rejection with bounded codes `INVALID_RECORD`, `RECORD_OVERSIZED`, `MALFORMED_JSON`, `PROHIBITED_CONTENT`, `UNKNOWN_FIELD`, `MISSING_FIELD`, `RECORD_VERSION_UNSUPPORTED`, `INVALID_VERSION`, `INVALID_IDENTIFIER`, `INVALID_ENUM`, `INVALID_FIELD`, `INVALID_REFERENCE`, `EVIDENCE_REQUIRED`, `INVALID_DATE`; conflicting outcomes for the same tuple combination reject every record of the group with `CONTRACT_INCOMPATIBLE` and no winner, identical combinations with the same outcome stay accepted; more than 4096 accepted tuples make the registry unavailable with `TUPLE_LIMIT_EXCEEDED`); immutable `CompatibilityTupleRegistry` (`tuples`, `results`, `unavailableReason`); startup classpath scan `runtime.infrastructure.registry.ClasspathCompatibilityTupleLoader` of `classpath*:authority-pro/compatibility-tuples/*.json` (bounded read 64 KiB + 1, strict duplicate detection, fail on trailing tokens, same-name resources keyed by URL, unreadable set `TUPLES_UNREADABLE`), wired as `@Bean compatibilityTupleRegistry` in `CapabilityRegistryConfiguration`; facts are handed to `CompatibilityEvaluator` and nothing is installed, activated, granted or executed. No tuple resource is packaged, so the packaged scan is available and empty and every query stays `COMPATIBILITY_UNTESTED`. A drift guard test reads `tools/level-c-records-validator.mjs` and fails if the tuple field lists, outcomes, format identity, size ceiling, identifier patterns, prohibited-content patterns or bounded codes diverge; test-only fixture resources were added under `backend/src/test/resources/authority-pro/compat-tuple-*`. No schema file, HTTP surface, health indicator, cache, storage, grant, `CapabilityReadModel` change or compatibility view, new root, edge, named export, manifest field, migration, dependency, packaged resource, workflow change, Maven plugin or CI wiring; no key, secret or credential action. Local `check:backend` passed on 2026-12-21 with 385 unit/architecture/contract and 8 packaged tests (364 before P9; 21 new: 8 record validator, 6 assembler, 3 loader, 4 drift guard), Spotless, JaCoCo and architecture tests green; validation is local only (remote CI remains billing-blocked on 2026-12-21). P1–P7 and P10 remained not authorized at that point and Level C is not exited. Later still on 2026-12-21, under a separate explicit owner go naming P10 of the post-sketch preparations and nothing else, the inert UI contribution projection without any loader was delivered: `InventoryController` also reads the startup `CapabilityRegistry` and exposes registered contributions as `uiContributions` (`id`, `kind`, `routeKey`, `permission`, `moduleId`; no digest, no URL) on the existing protected `GET /api/v1/platform/inventory` response — the API contract change named by the P10 go — and fails closed with the existing `INVENTORY_UNAVAILABLE` 503 problem when the registry is unavailable, never serving a partial payload; the Angular frontend keeps statically compiled routes (no loader, ADR-0008) and resolves contributions only through a closed compiled key-to-route table (`core/ui/ui-contributions.ts`) mapping `overview`, `inventory`, `audit`, `tenants` and `preferences` to their compiled paths: a navigation contribution with a known key and a granted permission renders its compiled entry, an entry whose permission is absent is hidden, any other key is ignored and reported (`console.warn` plus the `Shell.ignoredRouteKeys` signal) and never becomes a route; `InventoryService.ensureLoaded` loads the inventory once per active scope for the shell, the overview uses it and the inventory page keeps its explicit refresh. With the five manifests declaring empty contributions the navigation is unchanged; no manifest content changed, no route guard or backend authorization changed. Decisions taken owner-delegated on 2026-12-21: field name `uiContributions` on the existing response; minimal projection without digest; fail-closed 503 when the registry is unavailable; the five route keys above; unknown keys reported through `console.warn` and the shell signal. Non-secret decisions; no schema file, HTTP surface (only the named field on the existing response), health indicator, cache, storage, grant, new root, edge, named export, manifest field, migration, dependency, packaged resource, workflow change, Maven plugin or CI wiring; no key, secret or credential action. Local `check:backend` passed on 2026-12-21 with 387 unit/architecture/contract and 8 packaged tests (385 before P10; 2 new `InventoryControllerTest` cases), Spotless, JaCoCo and architecture tests green; frontend 124 unit tests across 17 files (new `ui-contributions.spec.ts`, updated shell, inventory-service and overview specs), ESLint and Prettier green; validation is local only (remote CI remains billing-blocked on 2026-12-21). P1–P7 remain not authorized and Level C is not exited.

| Decision | Question | Impact if unresolved |
|---|---|---|
| X-01 | Migrate the main database to V5, or keep strict disposable-database operation? | Decided 2026-11-30 (ADR-0015): option B — main stays at V1, database modes refuse the main database with `MAIN_DATABASE_NOT_QUALIFIED`. The P4 trigger is met; the [X-01 revisit brief](X-01-REVISIT-BRIEF.md) maps the five preconditions and options, and option B remains in force. Dated revisit 2026-12-23 (documentation only, no reopening requested): the five ADR-0015 preconditions are restated with their dated state in the revisit brief §7; no reopening is requested and the main database stays at V1 |
| X-02 | Production topology: TLS termination, cookie domain and secure profile | Decided 2026-11-30 (ADR-0013): proxy serves Angular, `__Host-` Secure cookie, HSTS six months, strict script CSP with inline styles. The application profile is delivered and tested at slice level; launcher activation and deployment remain blocked by X-01 |
| DEC-006 | RPO/RTO targets | Decided 2026-11-30 (ADR-0016): Lite 24 h / 4 h; Standard 15 min / 1 h conditional on WAL/PITR and hosting; acceptance after a timed off-host drill on real-volume data | Restore design can cite targets; no target is proven |
| DEC-007 | CI hardening (frontend, security, SBOM, migrations) | Decided and delivered under ADR-0017: gitleaks, Trivy (blocking fixable HIGH/CRITICAL), license report, CycloneDX SBOM and empty-database V1–V10 qualification; five jobs green at the qualified snapshot `058bedd` (run 47509419764). Main stays V1 and no upgrade-from-existing-data path is proven |
| U-04 | Audit retention activation and main scope | Decided 2026-12-02 (ADR-0018): 90-day policy; qualified purges and orphan coverage exist. Owner-delegated decision 2026-12-23 (option A of the dossier prepared 2026-12-23): keep the bounded state — guarded one-shot tool on the four qualification databases and the marked copy only, main refused, no scheduler; scheduling, broader activation and main scope stay deferred until the X-01 reopening or a deployment decision; any activation remains a separate explicit owner go |
| BKP-01 | Backup scheduling and H02 production signing key | Decided 2026-12-07 (owner-delegated): the manual 24 h cadence stays and no scheduler is built until the host-loss drill has passed; no production signing key is generated before a real-volume archive and the same drill. Provenance stays refusal-tooling only, with the key registry empty | Automation and authenticated provenance remain unproven; no RPO/RTO or provenance acceptance follows before those milestones |

**X-01 revisit update — 2026-12-23 (documentation only, no reopening
requested):** the [X-01 revisit brief](X-01-REVISIT-BRIEF.md) §7 restates the
five ADR-0015 preconditions — restore drill of the current database into an
isolated instance; Flyway `validate` plus a checksum audit of the migration
chain (V1–V5 at the ADR's date, V1–V10 today); migration on a copy followed by
the full security suite; rollback plan reviewed and timed; owner-signed
approval referencing the Phase 2 database map — with their dated state: (1)
same-cluster/same-host restore evidence (drill 2026-11-30, sealed main V1
archive and off-site copy restores 2026-12-07) and the host-loss machine-B
drill deferred under D1 option B; (2) disposable-database evidence only, never
run against the main database; (3) local evidence on the empty V1-skeleton
copy only (G1–G3, 2026-12-16); (4) unmet, documentation plan version 1 only
(G4, 2026-12-16); (5) absent for any main migration. No reopening is requested
or implied: ADR-0015 option B stays in force, the main database stays at V1,
the `MAIN_DATABASE_NOT_QUALIFIED` guard stays, and only a separate explicit
owner decision satisfying the five preconditions (including the signed
approval) could change the main database level. Recorded in the revisit brief
§7, the X-01 table row above, the open-risks register, the decision register
and the evidence matrix. Documentation only: no code, schema, migration,
container, database, backup, restore or drop action; no test count changes;
documentation validation 0 errors (138 documents, 1959 links, 13 diagrams).
Remote verification: Foundation run 51278347406 at `9d8e0a5` passed all five
jobs on 2026-12-23 (confirmed with `gh run watch --exit-status`).

**Dated coherence notes closing the U-04 and X-01 revisit lots — 2026-12-23
(documentation only):** the last dated baselines that still described the
audit retention and main-database scope as undecided or open carry now a dated
additive note, with no rewrite of the original text: the Phase 2 security
threat model header and audit tampering/deletion row (now bounded afterwards by
ADR-0018, the disabled guarded tool, U-04 option A and ADR-0024 slice B, with
redaction and remaining R-008 items open), the Phase 0 audit retention row and
its owner-decisions update (item 3 bounded by U-04 option A; item 1 unchanged
in substance — X-01 revisit update of 2026-12-23 restates the five ADR-0015
preconditions, no reopening requested, option B stays in force, main stays at
V1), the decision register's O10 row and the ADR-0022 closing bullet. No code,
schema, migration, container, database, backup, restore or drop action; no
test count changes; documentation validation 0 errors (127 documents, 1646
links, 12 diagrams). Remote verification: Foundation run 51281517551 at
`a7fcad1` passed all five jobs on 2026-12-23 (confirmed with
`gh run watch --exit-status`, including the record of CI run 51278868271 at
`46be721`).

**Level C exit decision — recorded 2026-12-22 (owner decision, option A of the
prepared brief `docs/18-LEVEL-C-EXTENSIBILITY/01-LEVEL-C-EXIT-DECISION-BRIEF.md`):**
Level C is recorded as exited at bounded-implementation level with the named
limits of the brief §3 (the eight blueprint §23 exit items met as dated bounded
implementations, offline tools and test-only validation; every slice 0–4, the
slice 1–4 audit repair and the ten post-sketch preparations P1–P10 executed or
reaffirmed). Named limits carried unchanged: the eight contracts stay
`À CONCEVOIR` as full contracts; no real key, anchor, signature or signed
artefact exists (anchor file `release/trust-anchors.json`, approvals directory
`release/approvals/` and ledger `release/release-ledger.json` committed empty;
no key ceremony; key custody stays open); no packaged catalogue record or
compatibility tuple resource exists; the five frozen manifests carry empty
`ui.contributions`; no build or CI wiring of package validation exists beyond
the test-only P8 contract test; no startup registration gate exists;
third-party packages are not admitted; nothing returns `executable: true` and
an admission never means safe, registered, installed, activated, authorized,
entitled or executable; validation is local only (remote CI billing-blocked,
run `50984626379`); the gate has never admitted a real built artefact with real
trust material. The exit authorizes no code, key, secret, ceremony, deployment,
migration, manifest change, dependency, workflow or CI change and does not open
Level D by itself (blueprint §23 also requires C approved and an ADR-0006
durable mechanism selection, which is unresolved). Documentation only: no test
count changes (405 backend unit, architecture and contract tests and 8 packaged
tests; 406/406 root tool suite; 124 frontend tests locally) and local
documentation validation 0 errors at that date.

**ADR-0006 durable publication mechanism — decision dossier prepared
2026-12-22 (documentation only):** `docs/03-CORE/OUTBOX-DECISION-DOSSIER.md`
states the dated evidence (ADR-0006 PROPOSED requirements and spike gate,
ADR-0031 approved boundary, outbox/inbox contract §2–§9, backend dependency
and schema state), the gaps, the candidate mechanisms, the spike protocol
outline and the options open to the owner. No mechanism is selected, ADR-0006
stays PROPOSED, no spike is authorized and Level D is not opened;
documentation only, no test count changes and local documentation validation
0 errors (138 documents, 1959 links, 13 diagrams).

**ADR-0006 durable publication mechanism — owner decision 2026-12-22 (option
C, defer):** the owner decided option C of the dossier §4.2: ADR-0006 stays
PROPOSED, no mechanism is selected (neither the Spring Modulith registry nor
an explicit outbox), no spike is authorized or executed, and no durable
schema, dependency, worker, scheduler, service identity or code is added.
Level D is not opened (blueprint §23 also requires C approved and an ADR-0006
selection; ADR-0031 §10 requires Levels A–C approved; Level A remains open);
the main database stays at V1 and the recorded Level C exit and its named
limits are unchanged. The dossier's evidence, gaps, spike protocol outline and
inputs remain the reference for a later decision; re-examination is required
before any durable publication work. Recorded in ADR-0006, the dossier §4.3,
the decision register, the outbox contract and the evidence matrix.
Documentation only: no test count changes; local documentation validation
0 errors (138 documents, 1959 links, 13 diagrams). Remote verification:
Foundation run 51066147621 at `da96ce0` passed all five jobs on 2026-12-22
(confirmed with `gh run watch --exit-status`).

**Dependency security refresh — executed 2026-12-22 at `a0201da` (owner go to
remediate every verified advisory):** Spring Boot parent `4.1.2 -> 4.1.4`
(includes the 4.1.3 fixes for CVE-2026-59414, CVE-2026-59409, CVE-2026-59378
and CVE-2026-22731 and the 4.1.4 fixes for CVE-2026-59463, CVE-2026-59464,
CVE-2026-59465 and CVE-2026-59466; managed spring-jdbc `7.0.12`,
spring-security `7.1.4`, spring-session `4.1.2`, postgresql `42.7.15`,
tomcat `11.0.30`, jackson-bom `3.1.9`), Spring Modulith `2.1.2 -> 2.1.3`
(Boot 4.1.3 alignment; `spring-modulith-api` compile, `spring-modulith-core`
test), root `engines.node` `>=24 <25` -> `>=24.24.0 <25` (CVE-2026-143941
fixed in Node 24.24.0; local Node stays 24.19.0 and CI uses `node-version: 24`,
so the local toolchain still needs an owner-side Node upgrade — resolved later
on 2026-12-22 by the local Node toolchain upgrade recorded below), and
`postgres:16.16-alpine` pinned by digest
`sha256:e7642ac3e515e24afb33f63eb6a21f3326e4c0ae6110129f5ef206ee48502c93`
(16.16 security release of 2026-11-12, superseding 16.15; the audit claims on
CVE-2026-15741 and CVE-2026-6464 were verified against the PostgreSQL security
page, where 16.15 already carried those two fixes, so 16.16 is a one-release
step forward, not a fix for them) in `compose.yaml`, the CI `migrations`
service and the environment tooling; `PackagedSkeletonIT` required-jar pins
updated to the 4.1.4 versions. Angular stays 22.3.2: CVE-2026-88056 affects
only `@angular/platform-server` (absent, no SSR). Verification at `a0201da`:
local `check:backend` clean verify green with 405 unit/architecture/contract
tests and 8 packaged integration tests plus Spotless, JaCoCo and architecture
tests; root `npm test` 406/406; `npm run check:docs` 0 errors (124 documents,
1623 links, 12 diagrams); manifest `0.1.0` schema SHA-256 unchanged
(`58229fe2fd3699ed3dc278da55305417041494614068b4b7954522b49c56fce7`).
Named limits: the existing local `authority-pro-postgres` container still
runs 16.15-alpine and its environment state file is unchanged until the
owner authorizes pulling the new image and re-creating the container, so
`environment:verify` and `dev:up` will report the image/manifest drift until
then (resolved 2026-12-22 by the local environment upgrade recorded below);
no container, database, backup or restore action occurred in that refresh; remote CI
resumed after this refresh: runs 51010991012 at `a0201da` and 51011392904 at
`69ae54c` report documentation, security, migrations and backend green with the
frontend job red on the functions threshold (83.56% < 88%), so no remote
all-green run is claimed for those revisions; local Node was still 24.19.0 at
that refresh (upgraded to 24.24.0 later on 2026-12-22, see below).

**Frontend coverage gate restored — executed 2026-12-22 (thresholds unchanged,
no runtime code change):** the frontend failure observed in remote runs
51010991012/51011392904 was reproduced locally (17 files, 124 tests passing;
coverage 87.5% statements, 82.77% branches, 83.56% functions, 90.28% lines;
functions below the 88% threshold). The repair keeps the thresholds
(87/80/88/90) and adds tests only: the new `frontend/src/app/app.routes.spec.ts`
exercises the route table, guards, lazy component loaders and title-key
presence in all four catalogues (covering the 16 previously untested loader
functions); DOM-level tests now exercise template event listeners and retry
paths in login (form submit through the DOM, in-app and external return URL
fallback, password toggle), overview (header refresh, error retry), inventory
(refresh, error retry, reset filters, previous page, identifier and lifecycle
column sorting), audit (header refresh, error retry, absent target) and
preferences (dark/comfortable switch-back, session-list failure and retry).
Local verification on 2026-12-22: `npm run test:coverage` 137 tests across 18
files green with coverage 92.55% statements, 84.64% branches, 99.53% functions
and 94.46% lines; `npm run lint`, `npm run format:check` and `npm run build`
green. No product code, route, permission, manifest, schema, migration,
dependency or backend count changed; documentation validation remains 0 errors
(138 documents, 1959 links, 13 diagrams). Remote verification: Foundation run
51019274143 at `361271b` passed all five jobs on 2026-12-22 (confirmed with
`gh run watch --exit-status`), including the frontend job's coverage gate and
build.

**Performance guidance arbitration — recorded 2026-12-22 (documentation only):**
the owner delegated the decision on the contradictions of an external
performance guide (scope `authority-pro` and `authority-control-center`); the
bounded arbitration is recorded in
`docs/15-FOUNDATION-9.5/phase-10/01-PERFORMANCE-DECISIONS.md` (APPROVED,
documentation only). Rejected: stateless JWT sessions, `HttpOnly` CSRF cookie,
asynchronous or batched audit, audit partitioning now, dynamic classloaders,
`lazy-initialization` with synthetic warm-up calls and PgBouncer for the current
single-container topology. Kept: synchronous atomic audit, cookie/JDBC sessions
with CSRF, the 30-minute idle session policy, transaction-local tenant context,
existing tenant-leading indexes, the 2-connection runtime pool and the 5 s and
3 s SQL timeouts. Deferred until measured under an approved load protocol: a
dedicated session pool, virtual threads, Caffeine or Redis caches, deployment
JVM, packaging and proxy tuning, and `@defer`, virtual scroll or ETag caching
for heavy screens. The guide's claim that `/api/v1` is limited to
liveness/readiness and its `HttpOnly` CSRF cookie statement are factually
corrected in the record. No code, configuration, dependency, schema, migration,
manifest, container, database or deployment change; the main database stays at
V1; local Node stays 24.19.0 and the PostgreSQL container upgrade remains
pending a separate owner go (both resolved later on 2026-12-22 by the local
environment and Node toolchain upgrades recorded below); documentation
validation 0 errors (138 documents, 1959 links, 13 diagrams, 428 tooling tests at that date).

**Local environment upgrade — executed 2026-12-22 (owner-authorized bounded
tranche):** the local `authority-pro-postgres` container was re-created on the
pinned `postgres:16.16-alpine` image already present locally
(`postgres@sha256:e7642ac3e515e24afb33f63eb6a21f3326e4c0ae6110129f5ef206ee48502c93`,
image id `sha256:e7642ac3…`; no pull and no network access). Only the single
dedicated container was replaced (previous id `b921d376…`, new id `b26e272d4627b83d62ccec6df2ea996bfcdadfa374921d7c86f523e0c4dc9a08`)
through `compose.yaml` with the unchanged environment id `f7706f0d…`; volumes
`authority-pro-pgdata` and `authority-pro-pgsecrets`, network
`authority-pro-network`, DPAPI credential store and `compose.env` were
preserved, no secret was displayed, and the five protected containers
(`authority-postgres`, `authority-minio`, `authority-redis`, `cc-gate6-pg`,
`authoritycontrolcenter-db-1`) were not touched. The environment state file
was updated (image, image id, manifest
`dbf17c6cdd23c958e06b70a6c7ee5bd32c8079fe9580e2da12523f717e5a51a1`, container
id), and the version assertions in `tools/local-environment.mjs` and
`tools/local-data.mjs` moved from `160015` to `160016`. Verification:
`npm run environment:start` ended `ENVIRONMENT_STARTED`, report
`tmp/l03/verification.json` checked at 2026-12-22T11:38:41.854Z with
`postgres: 16.16`, 11 denied privilege checks, wrong password rejected,
migration owner rollback, scram-only, `protectedContainersObserved: 5`,
`protectedContainersUnchanged: true`, memory 256 MiB and CPU 0.5 unchanged. A
read-only check confirmed the main database `authority_pro` still holds only
Flyway V1 (`tenancy foundation`) and its four empty technical tables
(`counts=0/0/0/0`); no migration ran and `migrate-main`/`recover-main` were not
replayed. Root tool suite 406/406 green; documentation validation 0 errors
(138 documents, 1959 links, 13 diagrams). Named limit carried at that point:
local Node remained 24.19.0 below the pinned `engines` `>=24.24.0 <25`;
resolved the same day by the local Node toolchain upgrade recorded below.
Remote verification: Foundation run 51052070837
at `bf1ab1e` passed all five jobs on 2026-12-22 (confirmed with
`gh run watch --exit-status` and `gh run view`); the first attempt failed only
in the backend job because `wget` could not fetch the Maven 3.9.16
distribution from repo.maven.apache.org, and rerunning the failed jobs passed.

**Local Node toolchain upgrade — executed 2026-12-22 (owner-elevated MSI,
prepared by the agent):** the official `nodejs.org` installer
`node-v24.24.0-x64.msi` (Node v24.24.0, security release of 2026-12-07,
bundled npm 11.21.3, SHA-256
`50f26ad6f4edf20c2e85800d344addc9c8173b174c2920cb926d4514282622c6` matching the
published `SHASUMS256.txt`, Authenticode `Valid`, signed by the OpenJS
Foundation) was downloaded to `tmp/node-upgrade-20261222/` and installed by
the owner in an elevated PowerShell window with the prepared script
(`msiexec exit=0`, in-place MSI upgrade of the previous 24.19.0 installation;
`install-output.txt`: `v24.24.0`, `11.21.3`). The winget
`OpenJS.NodeJS.LTS` route was not used because its feed offers 26.15.1,
outside the pinned `>=24.24.0 <25`, and does not list 24.24.0. Verification
from the agent shell under Node v24.24.0 / npm 11.21.3: `C:\Program
Files\nodejs\node.exe` reports v24.24.0 and npm 11.21.3, `engines.node`
satisfied; root `npm ci --ignore-scripts` and `npm test` 406/406 green;
`npm run check:docs` 0 errors (138 documents, 1959 links, 13 diagrams);
frontend `npm ci --ignore-scripts`, `npm run lint`, `npm run format:check`,
`npm run test:coverage` (137 tests across 18 files; coverage 92.55%
statements, 84.64% branches, 99.53% functions, 94.46% lines, thresholds
unchanged) and `npm run build` all green. No repository file changed in this
upgrade and the main database stays at V1. Remote verification: Foundation run
51061231633 at `78a9c09` passed all five jobs on 2026-12-22 (confirmed with
`gh run watch --exit-status`).

**Dated status coherence annotations — 2026-12-22 (documentation only):** the
live deployment architecture and the Foundation 9.5 dependency map now carry
dated notes for the executed 2026-12-22 changes (pinned
`postgres:16.16-alpine` image, server version `160016`, Node.js 24.24.0 /
npm 11.21.3, `engines` `>=24.24.0 <25`) without rewriting their dated
2026-11/12 baselines, and the global blueprint status documents (FND-15 of
`GLOBAL-CAPABILITY-STATUS-MATRIX`, `PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX`,
row 14 of `MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO` and §13 of
`EXTENSION-CONTRACT-REGISTER`) now carry the dated 2026-12-22 owner deferral
of ADR-0006 (option C, no mechanism selected, no spike authorized, Level D not
opened). No code, dependency, schema, migration, manifest, container, database
or deployment change; no test count changes; the main database stays at V1;
documentation validation 0 errors (138 documents, 1959 links, 13 diagrams).
Remote verification: Foundation run 51262629279 at `06eb46d` passed all five
jobs on 2026-12-23 (confirmed with `gh run watch --exit-status`).

**U-04 audit retention activation dossier — prepared 2026-12-23 (documentation
only, no selection):** `docs/15-FOUNDATION-9.5/phase-3/05-U04-AUDIT-RETENTION-ACTIVATION-DOSSIER.md`
restates the dated evidence (ADR-0018 90-day window and guarded disabled tool
with the four qualification targets, main refused by name; ADR-0022/0023
identifier-only enumeration; single-transaction purge and proof; 2026-12-07
fault injections; L08 item 10 subchecks; G3 retention run on the marked copy;
ADR-0006 option C deferral, BKP-01 no-scheduler precedent and H09 deferral),
the three open points (scheduling, broader activation, evidence retention),
four options (A keep the bounded state, B record a manual cadence, C scheduled
automation, D main-database scope) and the evidence a future option would
need. Proposed recommendation only: option A now, option B as the smallest
documentation-only step; option D is blocked upstream by ADR-0015 while the
main database stays at V1 (no audit schema applied) and option C conflicts
with the current no-worker/no-scheduler deferrals. No code, dependency,
schema, migration, scheduler, service identity, container, database, backup or
retention action; ADR-0018/0015/0022/0023/0024 unchanged; no test count
changes; documentation validation 0 errors (138 documents, 1959 links, 13 diagrams).
Remote verification: Foundation run 51268277669 at `1c85d36` passed all five
jobs on 2026-12-23 (confirmed with `gh run watch --exit-status`).

**U-04 audit retention — owner-delegated decision 2026-12-23 (option A, keep
the bounded state):** the owner-delegated decision following the dossier is
option A: the 90-day window (ADR-0018), the guarded one-shot tool delivered
disabled, the activation variable, the target allowlist (the four disposable
qualification databases and the marked copy-rehearsal database only) and the
refusal of the main database stay unchanged. No scheduler, worker, service
identity or new automatic execution is built; no target is added; the evidence
destination stays the in-database `audit.retention.executed` record plus the
local gitignored file until a real-volume or off-host posture is decided.
Scheduling, broader activation and main-database scope stay deferred and are
revisited at the X-01 reopening or at the first deployment decision; any
future option B, C or D — including any activation on a non-disposable target
— requires a separate explicit owner go, with the section 5 demonstrations
and, for option D, the ADR-0015 revisit with its five preconditions.
Recorded in the dossier section 4.1, the ADR-0018 addendum, the decision
register, the open-risks register and the evidence matrix. Documentation
only: no code, schema, migration, scheduler, container, database, backup or
retention action; no test count changes; the main database stays at V1;
documentation validation 0 errors (138 documents, 1959 links, 13 diagrams).
Remote verification: Foundation run 51271244227 at `28e3b53` passed all five
jobs on 2026-12-23 (confirmed with `gh run watch --exit-status`).

**Dated U-04 status propagation annotations — 2026-12-23 (documentation
only):** the U-04 option A decision is propagated as dated additive notes onto
the remaining live statements that still described activation and main scope
as open: the T6 row of the current-state table (section 2), the audit engine
row of the evidence matrix, the Phase 0 audit's owner-decisions list, the
retention hook of the Phase 2 database ownership map (marked as the
`27e9b14` observation), the R-019 row of the open-risks register and the
decided/decisions rows of the decision register. Dated baselines and
historical observations are annotated, not rewritten. No code, schema,
migration, container, database or retention action; no test count changes;
documentation validation 0 errors (138 documents, 1959 links, 13 diagrams).
Remote verification: Foundation run 51274729957 at `9be30e8` passed all five
jobs on 2026-12-23 (confirmed with `gh run watch --exit-status`).

**UI foundation lot — graphical constitution, chart primitives and UI toolkit
root — executed 2026-12-23 (frontend only, first real-code lot):** the owner
steered the first post-documentation code work to the graphical constitution,
charts and UI/DX engine. Delivered: the three token layers in
`frontend/src/styles.css` (primitives, semantic aliases with light-theme
overrides only, component tokens with compact density and reduced-motion
duration); the shared primitives root `frontend/src/app/ui/` with the chart
engine `chart-model.ts` and the standalone SVG components `app-bar-chart` and
`app-donut-chart` (no external dependency, visible text values, accessible
labels, locale-formatted numbers, both themes, RTL-safe layout, empty state);
the overview page now charts only the loaded inventory (owned resources and
declared permissions per module) inside panels consuming the component tokens;
FR/EN/IT/AR catalogue keys added (Arabic still draft, pending native review).
Local verification: `npm run lint`, `npm run format:check`,
`npm run test:coverage` (150 tests across 21 files; 100% statements, branches,
functions and lines on `app/ui/charts`; overall 93.08% / 85.15% / 99.56% /
94.84%, thresholds unchanged) and `npm run build` green; root `npm test`
406/406 and `npm run check:docs` 0 errors (127 documents, 1646 links,
12 diagrams). Named limits: no rendered screenshot in light, dark or Arabic
RTL, no contrast measurement, no zoom or target-size check, no browser
journey; the UI constitution remains browser-untested and the design-system
Button, Input, Table, Tenant selector, Navigation, Dialog and Status contracts
remain unimplemented. No backend, dependency, schema, migration, container or
database change; the main database stays at V1; `frontend/package-lock.json`
unchanged. Design-system and UI-constitution statuses updated in
`docs/05-UI-PLATFORM/`. Remote verification: Foundation run 51290743032 at
`cf60bea` passed all five jobs on 2026-12-23 (confirmed with
`gh run watch --exit-status`).

**Graphic constitution copied from legacy AUTHORITY — executed 2026-12-23
(frontend only):** the owner kept Authority Pro's constitution documents in
place and instructed to copy the same graphic constitution from the legacy
AUTHORITY project (not from Authority Pro's own prototype). Sources read for
the copy: legacy `docs/design/referentiel/VISUAL-CONSTITUTION.md`
("Constitution graphique AUTHORITY", owner-validated 2026-12-21),
`docs/design/referentiel/DESIGN-TOKENS.md`, `apps/web/src/app/globals.css`,
`apps/web/src/app/fonts/` and `apps/web/src/components/analytics/charts.tsx`;
nothing else is imported. Delivered: `frontend/src/styles.css` rewritten to the
Premium Glass Graphite constitution with the three layers kept (Graphite
primitives, lime functional accent with light lime-600 / dark lime-400, cyan
secondary, dark default in `:root`, light overrides in `:root[data-theme='light']`
only, radii 12/16/22/36 px, type scale 11–26 px, motion 140/200/240 ms,
compact/spacious table density, opaque glass defaults); Geist and Geist Mono
variable WOFF2 copied unmodified to `frontend/public/fonts/` with their
`NOTICE.txt`; chart series palette switched to the legacy five-role order
(`SERIES_COUNT = 5`, `series-1..5`, model spec and donut CSS updated); login
primary action on the lime accent pair, login panel/control radii on tokens,
overview links on the accent, trace fonts on `--font-mono`, `index.html`
theme-color `#0B0B0D`. The measured `--border-control` values are kept as a
documented Authority Pro addition (AA non-text contrast). Local verification:
`npm run lint`, `npm run format:check`, `npm run test:coverage` (150 tests
across 21 files; 100% on `app/ui/charts`; overall 93.08% / 85.15% / 99.56% /
94.84%, thresholds unchanged) and `npm run build` green, with both WOFF2 files
and `NOTICE.txt` emitted under `dist/frontend/browser/fonts/`; root `npm test`
406/406 and `npm run check:docs` 0 errors. Named limits: no rendered
screenshot or browser review of the copied fonts, palette or radii in light,
dark or Arabic RTL, no contrast measurement; the design-system Button, Input,
Table, Tenant selector, Navigation, Dialog and Status contracts remain
unimplemented and the legacy glass blur recipes are not ported (no floating
surface consumes them yet). No backend, dependency, schema, migration,
container or database change; the main database stays at V1;
`frontend/package-lock.json` unchanged. Design-system and UI-constitution
statuses updated in `docs/05-UI-PLATFORM/`; evidence matrix updated. Remote
verification: Foundation run 51301925940 at `8b4afb6` passed all five jobs on
2026-12-23 (confirmed with `gh run watch --exit-status`).

**Socle audit pass — executed 2026-12-23 (frontend code and documentation
only):** the owner ordered a complete audit of the socle, code, structure,
documentation coherence and tests before resuming UI/DX work. Frontend
corrections, each covered by a new unit test where behavior changed: (1)
`frontend/src/app/ui/charts/chart-model.ts` now treats non-finite values
(NaN, +/-Infinity) as zero in `barLayout` and `donutLayout`, so a single
non-finite metric can no longer zero every bar or leak `NaN` into an SVG
dash array; two spec cases added to `chart-model.spec.ts`. (2)
`frontend/src/app/features/login/login.ts` `returnUrl()` now accepts only
`/app` or `/app/...` instead of any `/app` prefix (a lookalike `/apple`
fell through before); one spec case added to `login.spec.ts`. (3)
`frontend/src/app/features/preferences/preferences.css` `.state-error`
referenced the undefined legacy token `--state-danger` (silently falling
back to `--text-secondary`) and now uses `--status-error`; a scan of every
`var(--...)` reference against every definition reports 147 tokens defined
and 0 undefined references. (4) `preferences.service.ts` reads storage
through the injected `document.defaultView?.localStorage` like its persist
path (was `globalThis.localStorage`). (5) `frontend/package.json`
`packageManager` moves from npm 11.17.0 to the installed npm 11.21.3 and
adds `engines.node` `>=24.24.0 <25`, aligned with the root manifest; no
dependency or lockfile change. Documentation corrections, dated and
additive only: `docs/01-PRODUCT/REQUIREMENTS-MVP.md` receives a dated
FR-01–FR-17 delivery block (original PLANNED statuses kept as the 2026-11
baseline), `docs/02-ARCHITECTURE/API-ARCHITECTURE.md` a dated note listing
the ten implemented routes, the `X-Authority-Tenant`/`X-Authority-Company`
headers and the candidate routes not implemented under the planned names,
`docs/02-ARCHITECTURE/FRONTEND-ARCHITECTURE.md` a dated implemented-state
note, and the L07 row of the section 2 table now points to the current 152
frontend tests. The H09 machine-B drill runner kit (`tools/h09-machine-b.ps1`
and `tools/h09-machine-b.cmd`, owner-gated, interactive, secret-free) is
committed with a provenance note in the H09 dossier; it was never executed
and H09 stays deferred under D1 option B. Backend code, migrations,
dependencies, containers and databases are unchanged; the main database
stays at V1. Local verification: frontend `npm run lint`, `npm run
format:check`, `npm run test:coverage` (152 tests across 21 files; 100% on
`app/ui/charts`; overall 93.09% / 85.26% / 99.57% / 94.85%, thresholds
unchanged) and `npm run build` green; root `npm test` 406/406 and `npm run
check:docs` 0 errors (138 documents, 1959 links, 13 diagrams). Backend sources
are unchanged: a local `npm run check:backend` rerun attempt the same day hit
two 5-second HTTP client timeouts in `HttpBoundaryTest`
(`nonGetMethodsCannotUseProbeAllowlist` HEAD case and
`prometheusScrapeIsReadOnlyForDirectLoopbackGet`) while the workstation was
saturated by another project's build processes (about 70 MB free of 8 GB,
CPU at 100 %, context startup above 40 s); local backend evidence therefore
stays the 2026-12-21 clean verify and the remote CI run of this commit is the
backend qualification for this pass. Named limits
unchanged: browser journeys remain local-only, rendered visual acceptance
and the seven design-system component contracts stay open (the contracts
are a PROPOSED specification, not approved scope), Level D is not opened,
and no release or deployment exists. Remote verification: Foundation run
51357653288 at `ec6cc79` passed all five jobs on 2026-12-23 (confirmed with
`gh run watch --exit-status`; the remote frontend log reports 152 tests
passed).

**Engines and layers readiness dossier prepared, 2026-12-31 (documentation only; no code, decision, ADR, schema, configuration, migration, activation, staging or production change):** under the owner instruction "suivant" (step 2 of the resume plan), `docs/20-ENGINES-AND-LAYERS/00-ENGINE-AND-LAYER-READINESS-DOSSIER.md` was added as documentation only and indexed in `docs/README.md`. From the verified 2026-12-31 baseline it restates what is missing for the platform engines (FND-12 to FND-24 and the 64 engine targets: 9 EXISTANT, 36 DOCUMENTÉ, 12 À CONCEVOIR, 7 FUTUR at that date) and for the twelve logical layers (partial: 1, 2, 3, 8, 12; absent: 4, 5, 6, 7, 9, 10, 11), maps each to what exists, what is missing, the blocking owner decision or ADR, a bounded first increment and the evidence level it could reach (E0–E5), proposes a dependency-ordered wave plan and an owner decision queue D-01 to D-09, and specifies one recommended first lot — FND-14 bounded scope inside the runtime root (typed contract declarations and build-time validation, no HTTP, no new schema, no generic dispatcher unless approved, no event consumer) — marked PROPOSAL ONLY and gated by D-01/D-02. No capability-matrix status, ADR, contract, plan gate, code, test, schema, dependency, configuration key, staging gate or production position changed: S0–S5 and G2 remain NOT MET, hosted staging execution NOT EXECUTED, production NOT APPROVED, ADR-0015 option B stays in force and `authority_pro` stays at V1; the documentation counters were updated in this change (138 documents, 1959 links, 13 diagrams). Local validation: `npm run check:docs` 0 errors and root `npm test` 458/458. Remote verification: commit `f6d5b12` was pushed to `origin main` on 2026-12-31 and Foundation run `52927099638` at `f6d5b12` passed all five jobs on 2026-12-31 (confirmed with `gh run watch --exit-status`; remote documentation reports 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests, remote backend reports 643 unit, architecture and contract tests and 8 packaged integration tests with BUILD SUCCESS, remote frontend reports 174 tests across 23 files, and remote security and migrations passed); this remote run validates the committed dossier snapshot only and neither authorizes nor changes any engine, layer, decision or gate.

**Bounded FND-14 typed contract socle implemented and remotely qualified, 2026-12-31 (D-01/D-02 recorded; E1 local and remote E3 passed in Foundation run `52932054203` at `1e3d23e`; no activation, schema, migration, dependency, manifest or other engine/layer status change):** under the dated owner decisions recorded in `docs/03-CORE/COMMAND-QUERY-EVENT-ENGINE.md` and `docs/20-ENGINES-AND-LAYERS/00-ENGINE-AND-LAYER-READINESS-DOSSIER.md`, thirteen new production types were added only inside the existing `com.authoritypro.platform.runtime.domain` and `com.authoritypro.platform.runtime.application` packages (typed command/query contracts, immutable payload and result markers, descriptor/scope/context/rules and bounded error codes, explicit registration, runtime-owned catalogue metadata and guarded direct-call boundary). No existing production file, package root, Modulith root, cross-root edge, dependency, HTTP route, OpenAPI document, schema, migration, manifest, catalogue record, trust anchor or configuration key changed. `ContractBoundary` guards direct typed calls before any handler and never dispatches by name or reflection; context is server-constructed and fails closed on missing scope, actor or membership, missing permission, invalid/duplicate/unknown/unsupported contract, descriptor/kind mismatch or stale expected revision; body-supplied actor/scope fields are ignored; the query path performs no write or event. Local validation: `npm run check:backend` BUILD SUCCESS with 654 unit, architecture and contract tests (`ContractEngineTest` 6, `ContractPayloadShapeTest` 4, `ContractArchitectureTest` 1 and all existing architecture tests green) and 8 packaged integration tests, Spotless check and JaCoCo met. Named limits: no generic dispatcher/reflection, no event registry/consumer/broker/scheduler or durable event, no command idempotency activation (replayed-key behavior deferred; stale revision returns `REVISION_CONFLICT`), no HTTP/UI, no schema/table/migration, no deadline enforcement, metrics or tracing, mutation atomicity and persistence remain provider-owned with inert in-memory handlers only, no COMMANDER PBC/UI, activation, feature flag or ADR-0032 gate mapping; production acceptance NOT MET, gates S0–S5 and G2 NOT MET, main database stays at V1. Remote E3 qualification: commit `1e3d23e` pushed to `origin main`; Foundation run `52932054203` passed all five jobs on 2026-12-31 (confirmed with `gh run watch --exit-status`; remote backend 654 unit, architecture and contract tests and 8 packaged integration tests with BUILD SUCCESS, remote documentation 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests, remote frontend 174 tests across 23 files, remote security and migrations passed). E1 and E3 validate the bounded socle only; production acceptance remains NOT MET, gates S0–S5 and G2 remain NOT MET, main database stays at V1, and no other engine or layer status changes.

**Bounded FND-18 read-only configuration socle implemented and remotely qualified, 2026-12-31 (D-03 recorded; E1 local and remote E3 passed in Foundation run `52935419524` at `90546d6`; no Spring or startup wiring, schema, write path, audit, HTTP, cache, secrets, activation or gate):** under the owner instruction "suivant" continuing the announced Wave B order, D-03 was recorded in `docs/03-CORE/CONFIGURATION-ENGINE.md` and the readiness dossier for a single bounded lot only: read-only typed definitions for a small non-secret deployment key set, `runtime` owning deployment keys and `tenancy` reserved for future tenant settings, with no schema, no write path before audit-in-transaction is approved and no HTTP. Thirteen new production types were added only inside the existing `com.authoritypro.platform.runtime.domain` and `com.authoritypro.platform.runtime.application` packages (configuration scope, value type, sensitivity, mutability, constraints, typed definition, bounded rejection codes, rules, server-constructed read context, explicit catalogue, resolution, guarded read boundary and declared runtime deployment settings). The runtime-owned catalogue declares four existing non-secret deployment keys (`authority.http.hsts-max-age`, `authority.session.cookie-name`, `authority.session.secure`, `authority.runtime.worker-id`). Definitions fail closed on unknown or invalid keys, undeclared owners, duplicate keys, malformed constraints and contradictory default or required declarations; tenant or company contexts, secret or sensitive definitions and missing read permission are refused before resolution; unknown or missing required keys and malformed stored overrides fail closed and are never silently replaced by defaults; a resolution is deterministic, carries the value type, source, definition version and mutability, and performs no write, event or audit. No existing production file, package root, Modulith root, cross-root edge, dependency, HTTP route, OpenAPI document, schema, migration, manifest, catalogue record, trust anchor or configuration key changed, and no startup behavior changes. Local validation: `npm run check:backend` BUILD SUCCESS with 661 unit, architecture and contract tests (`ConfigurationEngineTest` 6, `ConfigurationArchitectureTest` 1 and all existing architecture tests green) and 8 packaged integration tests, Spotless check (442 Java files) and JaCoCo met. Named limits: no Spring or startup wiring (existing `@Value` bindings and launcher validation remain authoritative), no schema, migration, table or persisted override store, no write path, revisioned write or audit, no HTTP/OpenAPI/frontend/UI, no cache, no tenant or company settings resolution, no secrets or sensitive values returned, no manifest or dependency change, no activation, gate mapping, staging or production action; production acceptance NOT MET, gates S0–S5 and G2 NOT MET, main database stays at V1. Remote E3 qualification: commit `90546d6` pushed to `origin main`; Foundation run `52935419524` passed all five jobs on 2026-12-31 on attempt 2 (attempt 1 failed only the backend job on a transient Maven wrapper download failure; confirmed with `gh run watch --exit-status`; remote backend 661 unit, architecture and contract tests and 8 packaged integration tests with BUILD SUCCESS, remote documentation 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests, remote frontend 174 tests across 23 files, remote security and migrations passed). E1 and E3 validate the bounded socle only; no other engine or layer status changes.

**Bounded FND-13 read-only availability projection socle implemented and remotely qualified, 2026-12-31 (D-04 recorded; E1 local and remote E3 passed in Foundation run `52941533104` at `bbcdf04`; no HTTP, schema, live health, entitlement store, package admission, startup wiring or gate):** under the owner instruction "go" continuing the announced Wave B order, D-04 was recorded in section 12 of `docs/03-CORE/MODULE-RUNTIME.md` and the readiness dossier for a single bounded lot only: a separately versioned read-only availability projection with bounded state and reason vocabulary, an explicit freshness bound of at most five minutes, runtime-owned projection over provider-owned declarations and an injected observation port, manifest `0.1.0` frozen, discovery never granting permission and missing or stale facts yielding unavailable or unknown. Sixteen new production types were added only inside the existing `com.authoritypro.platform.runtime.domain` and `com.authoritypro.platform.runtime.application` packages (bounded availability state and reason vocabulary, contract type, five observed fact enums for activation, health, dependencies, configuration and entitlement, fail-closed exception and rules, provider-owned capability declaration, provider-owned observation, read-only query, injected observation source port, bounded decision and pure projection). Projection version `1.0.0` maps every bounded reason to one state among `AVAILABLE`, `DEGRADED`, `UNAVAILABLE` and `UNKNOWN`; provider-owned declarations carry provider, capability, contract version and type, schema references, module id and version, artifact digest, supported profile and required permissions; injected observations carry installed version and digest, observed profile, activation, health, dependency readiness, configuration readiness, entitlement eligibility, revision and observed-at instant; queries carry capability, actor, profile, permissions and evaluation time. A valid active healthy configured entitled provider with a fresh matching observation yields `AVAILABLE` without ever becoming executable; unknown, ambiguous, version-, type-, profile- and observation-mismatched capabilities refuse; missing actor or required permission refuses before calling the observation source and leaks no provider metadata; missing, failed, stale or future observations and disabled, draining, unhealthy, degraded, unconfigured, unentitled, unready or unknown facts never yield `AVAILABLE`; invalid declarations, observations, queries and freshness bounds fail closed. No existing production file, package root, Modulith root, cross-root edge, dependency, HTTP route, OpenAPI document, schema, migration, manifest, catalogue record, trust anchor, configuration key or capability-matrix status value changed, and no startup behavior changes. Local validation: `npm run check:backend` BUILD SUCCESS with 671 unit, architecture and contract tests (`AvailabilityProjectionTest` 9, `AvailabilityArchitectureTest` 1 and all existing architecture tests green) and 8 packaged integration tests, Spotless check (460 Java files) and JaCoCo met. Named limits: no HTTP/OpenAPI/frontend/UI, no schema, migration, persisted store or entitlement store, no live health or schema check, no package admission, dynamic loader or signature verification, no provider implementation, no Spring or startup wiring, no cache, no dependency, manifest or capability-matrix status change, no activation, gate mapping, staging or production action; production acceptance NOT MET, gates S0–S5 and G2 NOT MET, main database stays at V1. E1 validates the bounded socle locally only; remote E3 qualification: commit `bbcdf04` pushed to `origin main`; Foundation run `52941533104` passed all five jobs on 2026-12-31 on attempt 1 (confirmed with `gh run watch --exit-status`; remote backend 671 unit, architecture and contract tests and 8 packaged integration tests with BUILD SUCCESS, remote documentation 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests, remote frontend 174 tests across 23 files, remote security and migrations passed). E1 and E3 validate the bounded socle only; no other engine or layer status changes.

**Bounded FND-19 pure policy contract socle implemented and remotely qualified, 2026-12-31 (D-05 recorded; E1 local passed; remote E3 passed in Foundation run `52968441335` at `de70d4d` on attempt 1; no expression language, contextual attributes, schema, persistence, HTTP, route rewiring, cache, audit writer or activation):** under the owner instruction "continue" continuing the announced Wave B order, D-05 was recorded in section 11 of `docs/04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md` and the readiness dossier for a single bounded lot only: policy contract `1.0.0` owned by `access`, no contextual attribute admitted, revision identity as contract version plus the pinned positive `authorizationRevision`, bounded safe reasons `PERMITTED`, `INVALID_REQUEST`, `SCOPE_UNRESOLVED`, `PERMISSION_DENIED` and `CONTEXT_NOT_SUPPORTED`, only `PERMITTED` producing `ALLOW`, non-enumerating denial, pure fail-closed evaluation behind existing `AccessDecision` and `PermissionEvaluator`, and discovery, flags and future entitlements never granting a permission or bypassing provider checks. Four new production types were added only inside the existing `com.authoritypro.platform.access.domain` and `com.authoritypro.platform.access.application` packages: `PolicyOutcome`, `PolicyReason`, immutable `PolicyDecision` and pure `PolicyEvaluator`. `PolicyDecision` carries policy version `1.0.0`, the pinned `authorizationRevision` (zero only when invalid input cannot supply a valid one), one outcome and one bounded reason; only `PERMITTED` may accompany `ALLOW` and only with a positive revision. The evaluator refuses any non-empty contextual attribute with `CONTEXT_NOT_SUPPORTED`, copies the selection revision without minting or relaxing it, returns `SCOPE_UNRESOLVED` for absent, foreign, stale, out-of-subtree or unknown-role grants, `PERMISSION_DENIED` when a resolved role lacks the explicit permission, `INVALID_REQUEST` for absent or malformed inputs, and converts runtime evaluation failure into a denial; architecture tests prove framework-free packages and no I/O, clock, random, reflection, cache, mutable static state, persistence or SQL dependency. No existing production file, package root, Modulith root, cross-root edge, dependency, HTTP route, OpenAPI document, schema, migration, manifest, catalogue record, trust anchor, configuration key or capability-matrix status value changed, and existing HTTP/JDBC policy behavior is unchanged. Local validation: `npm run check:backend` BUILD SUCCESS with 681 unit/architecture/contract tests (`PolicyEvaluatorTest` 9, `PolicyArchitectureTest` 1 and all existing architecture tests green) and 8 packaged integration tests, Spotless check (466 Java files) and JaCoCo met. Named limits: no expression language, DSL, rule interpreter or authoring; no general ABAC or contextual, resource, ownership, time or device attribute; no wildcard, inheritance, delegation, impersonation or support access; no schema, migration, persistence or decision history; no policy UI or HTTP/OpenAPI/frontend change; no startup wiring, filter, controller or existing policy rewrite; no decision cache or cross-node distribution; no new audit writer or `security_attempts` change; no change to `Permission`, `RoleCode` or `authorizationRevision` semantics; no activation, gate mapping, staging or production action; production acceptance NOT MET, gates S0–S5 and G2 NOT MET, main database stays at V1. Remote E3 qualification: commit `de70d4d` pushed to `origin main`; Foundation run `52968441335` passed all five jobs on 2026-12-31 on attempt 1 (confirmed with `gh run watch --exit-status`; remote backend 681 unit, architecture and contract tests and 8 packaged integration tests with BUILD SUCCESS, remote documentation 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests, remote frontend 174 tests across 23 files, remote security and migrations passed). E1 and E3 validate the bounded socle only; no other engine or layer status changes.

**Control Center runtime bootstrap — W7 local alert-chain qualification implemented and verified locally, 2026-12-31 (owner instruction "go option B"; no activation, caller, poller, enrollment, audit writer or gate; offline qualification with ephemeral real binaries, committed locally and remotely qualified 2026-12-31):** the W6 artefacts were qualified offline with the official pinned real binaries Prometheus v3.17.0 and Alertmanager v0.35.1, downloaded into gitignored `tmp/w7-tooling/` only after their SHA-256 matched the published release `sha256sums.txt`, used offline, then deleted; no server, socket, listener, container, manifest, dependency or CI job was added. `promtool check rules` reported `SUCCESS: 27 rules found`; `promtool check config` on `prometheus-scrape.example.yml` reported `SUCCESS: 1 rule files found`; `amtool check-config` on `alertmanager.example.yml` reported `SUCCESS` with two receivers; `amtool config routes test` assigned `severity=critical` to `local-operator-critical` and both `severity=warning` and an unknown severity to `local-operator-warning`. New committed fixture `deploy/observability/prometheus-rules.test.yml` holds 17 `promtool test rules` blocks exercising all nine bootstrap rules positively and negatively (purges, failure thresholds, clock-skew reason, key-history failure, offline window with and without a successful refresh) and asserting the `for: 5m` hold (`> 0` purge rules fire at minute 6, `>= 3` failure rules at minute 8, offline window at minute 5); `promtool test rules` reported `SUCCESS`. `tools/observability.test.mjs` gains two structural fixture tests (now ten); root `npm test` 458/458 and `npm run check:docs` 0 errors (138 documents, 1959 links, 13 diagrams). Backend files are unchanged (the existing local clean verify remains 643 unit, architecture and contract tests and 8 packaged integration tests from 2026-12-30). Named limits kept: offline real-binary checks only; no Prometheus or Alertmanager process, scrape over live samples, rule evaluation over time, webhook delivery, grouping or `send_resolved` notification was observed; repeated-failure rules still approximate the in-process three-consecutive-failure alert with a 15-minute increase; binaries are not committed or run in CI; ADR-0038 (§21) and the observability gate record the slice; no activation, startup caller, poller, OS keystore/TPM, enrollment, key rotation, audit writer (ADR-0026 unchanged), domain/TLS/NTP operations, production launcher or ADR-0032 gate mapping; `pkcs12-dev` development/test only; production acceptance NOT MET; ADR-0032 gates NOT IMPLEMENTED; main database stays at V1; no schema, migration, manifest, dependency, container or deployment change. Evidence logs are kept only in ignored `tmp/w7-evidence/`. Remote verification: commits `71f92b5` and `6ebdc35` were pushed to `origin main` on 2026-12-31 and Foundation run `52919350403` at `6ebdc35` passed all five jobs on 2026-12-31 (confirmed with `gh run watch --exit-status`; remote documentation reports 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests, remote backend reports 643 unit, architecture and contract tests and 8 packaged integration tests with BUILD SUCCESS, remote frontend reports 174 tests across 23 files, and remote security and migrations passed); this remote run validates the committed W7 snapshot only and neither deploys nor activates anything.

**Hosted staging host provisioning model prepared and statically verified, 2026-12-31 (preparation only; NOT EXECUTED on any host or service; no purchase, package install, unit, TLS certificate, secret, database or gate):** under the separate explicit owner go "go pour le modèle de provisioning d’hôte (PostgreSQL 16, TLS/reverse proxy, systemd) vérifié statiquement, non exécuté", `deploy/staging/provision-staging-host.sh.example`, `deploy/staging/nginx-authority-pro-staging.conf.example` and `deploy/staging/postgresql-staging.conf.example` add a staging-only host provisioning template for the dedicated staging host: root-only Ubuntu 24.04/Debian 12 check, PostgreSQL 16 and nginx package install steps, service user and directories, loopback-only SCRAM PostgreSQL 16 `listen_addresses = '127.0.0.1'` configuration, staging TLS reverse proxy with HTTPS 301 redirect, TLS 1.2/1.3, HSTS and CSP build-hash placeholder, rendering of the B1 app FQDN, CSP hash and database port, installation of the staging systemd unit and loopback `pg_hba`, TLS/runtime/env prerequisite checks and code-only refusals; it never creates secrets, never installs production PostgreSQL templates and never enables or starts `authority-pro-staging`. New `tools/staging-host-provisioning.test.mjs` adds 4 static tests (POSIX `sh -n` and shell guardrails, staging proxy TLS/loopback policy, PostgreSQL loopback/SCRAM policy, and template wiring/documentation) with no host, package, systemd, nginx, PostgreSQL, certificate or service execution. Local verification: root `npm test` 456/456 and `npm run check:docs` 0 errors (138 documents, 1959 links, 13 diagrams). Named limits: templates and static tests only; not executed on any host; provisioning templates and static tests are not staging qualification evidence and do not qualify S3; S0–S5 and G2 remain NOT MET, hosted staging execution NOT EXECUTED, production NOT APPROVED, ADR-0015 option B stays in force and `authority_pro` stays at V1. Remote verification: commit `b5561a3` was pushed to `origin main` on 2026-12-31 and Foundation run `52917972103` at `b5561a3` passed all five jobs on 2026-12-31 (confirmed with `gh run watch --exit-status`; remote documentation reports 0 errors with 138 documents, 1959 links, 13 diagrams and 456/456 tooling tests, remote backend reports 643 unit, architecture and contract tests and 8 packaged integration tests with BUILD SUCCESS, remote frontend reports 174 tests across 23 files, and remote security and migrations passed); this remote run validates the committed preparation snapshot only and neither executes provisioning nor changes any gate.

**Hosted staging database bootstrap procedure prepared and tested locally with fake tools, 2026-12-31 (preparation only; NOT EXECUTED on any host, database or container; no purchase, provisioning, secret or gate):** under a separate explicit owner go "go", `deploy/staging/bootstrap-authority-pro-staging.sh.example` and `deploy/staging/pg_hba.conf.example` add a staging-only hosted DB bootstrap/verification procedure template and loopback SCRAM `pg_hba` template targeting only the fixed `authority_pro_staging` database (never `authority_pro`). The POSIX shell template (`prepare`/`verify`) requires root with local `runuser -u postgres` peer access, validates the packaged JAR and SHA-256 receipt plus absolute regular non-symlink credential files under the bounded UTF-8 contract, sets/verifies the exact least-privilege roles and `authority-pro-staging-hosted` database marker, runs packaged Flyway V1–V14 through `migrate-staging-local`, verifies runtime through `verify-staging-local`, and exposes code-only refusals with no secret or path echo; `verify` is read-only for roles, target, history and runtime. New `tools/hosted-staging-bootstrap.test.mjs` adds 8 tests using fake `id`/`runuser`/`psql`/`java` tools and synthetic secrets in OS temporary directories only, covering arguments/port/path validation, non-root and artifact-drift refusal, credential-file contract cases, `prepare` on absent and existing marked targets (including zero executed migrations), `verify` success and wrong-marker/incomplete-history refusals, secret-free output/environment checks and `pg_hba`/shell-syntax assertions; root `npm test` 452/452 and `npm run check:docs` 0 errors (138 documents, 1959 links, 13 diagrams). Named limits: templates and fake-tool tests only; the procedure was NOT executed on any real PostgreSQL cluster, host, container or staging environment and does not qualify S1; production PostgreSQL templates stay unchanged and must not be applied to staging; S0–S5 and G2 remain NOT MET, hosted staging execution NOT EXECUTED, production NOT APPROVED, ADR-0015 option B stays in force and `authority_pro` stays at V1. Remote verification: commit `d00f61a` was pushed to `origin main` on 2026-12-31 and Foundation run `52912010788` at `d00f61a` passed all five jobs on 2026-12-31 (confirmed with `gh run watch --exit-status`; remote documentation reports 0 errors with 138 documents, 1959 links, 13 diagrams and 452/452 tooling tests, remote backend reports 643 unit, architecture and contract tests and 8 packaged integration tests, remote frontend reports 174 tests across 23 files, and remote security and migrations passed). This remote run validates the committed preparation snapshot only and neither executes the procedure nor qualifies S1 or changes any gate.

**Hosted staging pre-purchase preparation assets added, 2026-12-31 (preparation only; no purchase, provisioning, secret, database or hosted execution):** under the owner instruction "on vas essayer de tt faire ( possible ) avant tt acheter", pre-purchase staging preparation was added without buying or contacting anything. `deploy/staging/authority-pro-staging.env.example` and `deploy/staging/authority-pro-staging.service.example` provide non-secret staging-only coordinates (`AUTHORITY_PRO_MODE=staging`, loopback DB host and explicit port, runtime credential file, HTTPS public URL, exact proxy allow-list, worker ID, eight all-or-none OIDC keys with `AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE`, no environment secret, no migrator/provisioner keys) and a hardened systemd unit with `LoadCredential` for the runtime password and OIDC client secret. `tools/staging-evidence-scan.mjs` and `npm run evidence:scan` add a secret-aware evidence scan that reads one absolute, regular, non-symlink, bounded UTF-8 credential file and reports only `FOUND`/`NOT FOUND` plus scanned/skipped file counts (exit 0/1/2, code-only refusals, never echoing the value or path). `docs/19-LEVEL-D-EXECUTION/07-HOSTED-STAGING-PREPARATION-RUNBOOK.md` records the last-minute purchase checklist, future host layout, evidence workflow and the open hosted staging DB bootstrap/migration gap (production PostgreSQL templates hardcode `authority_pro` and must not be applied to staging). Local checks: five new `tools/staging-evidence-scan.test.mjs` tests and two added `tools/deploy-assets.test.mjs` tests pass locally (16/16 across those two files; root suite 442/442 at this committed snapshot, remote CI evidence recorded after push); no purchase, host, DNS, TLS, secret, key, OIDC client, database, container, staging or production system was contacted, generated or changed. S0–S5 and hardening gate G2 remain NOT MET, hosted staging execution NOT EXECUTED, production NOT APPROVED, ADR-0015 option B stays in force and `authority_pro` stays at V1.

**Staging S0 owner decision dossier prepared, 2026-12-30 (documentation only; S0 NOT MET, no staging authorization):** under the owner go of 2026-12-30, `docs/19-LEVEL-D-EXECUTION/06-STAGING-S0-OWNER-DECISION-BRIEF.md` was added as documentation only to prepare the S0 owner decision for hosted staging. It separates the staging contracts already fixed by the OIDC staging qualification runbook, the deploy secret-handling contract and the ADRs (dedicated two-origin topology, Authority Pro staging launcher and eight allowlisted OIDC keys, locked production HTTP profile, Control Center production-safety settings, credential-file and secret-custody contract, synthetic fixtures, evidence hygiene, key-rotation drill, teardown) from the choices and values still to be provided by the owner (hosts and domains, DNS/TLS, staging PostgreSQL target including the current launcher loopback constraint, secret store and absolute credential-file paths, synthetic accounts, evidence location and retention, rotation-drill scope, teardown/destruction, dated authorization statement). No host, DNS record, TLS certificate, secret, key, OIDC client, database, container or production system was contacted, generated or changed; gate S0 stays NOT MET until a dated owner decision answers those fields; gates S0–S5 and G2 remain NOT MET, staging execution NOT EXECUTED, production NOT APPROVED, ADR-0015 option B stays in force, `authority_pro` stays at V1 and `authority_cc` is untouched; no code, test, configuration, schema, migration or CI workflow change. Remote verification: commit `4916368` was pushed to `origin main` on 2026-12-30 and Foundation run `52729350347` at `4916368` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote documentation 0 errors with 138 documents, 1959 links, 13 diagrams).

**Authority Control Center OIDC federation — local-only dedicated staging bootstrap executed locally, 2026-12-30 (no hosted staging execution or production):** under the owner instruction "go pour le bootstrap staging dédié local, sans toucher à authority_pro ni à la prod mais comment", `tools/staging-bootstrap.mjs` adds `npm run staging:bootstrap` and `npm run staging:verify` for the fixed local `authority_pro_staging` database only (loopback `127.0.0.1:5434`, local `authority-pro-postgres` container). The packaged launcher adds fail-closed `migrate-staging-local` and `verify-staging-local` modes over the same fixed loopback coordinates: they reject database selection (`DATABASE_SELECTION_INVALID`), environment secrets (`SECRET_ENVIRONMENT_FORBIDDEN`), staging/OIDC/bootstrap overrides (`ENVIRONMENT_OVERRIDE_FORBIDDEN`) and disallowed Spring context (`MIGRATION_CONTEXT_FORBIDDEN`), use migrator/runtime credentials through bounded stdin without echo, and refuse without leaking raw output. `LocalDatabase.migrateStaging` runs Flyway V1–V14 with `authority_pro_migrator` activating `authority_pro_owner` then verifies the IDENTITY schema profile; `LocalDatabase.verifyStaging` verifies the database with the least-privilege `authority_pro_runtime` role. The Node tool verifies the packaged JAR/receipt SHA-256, reads the local DPAPI-verified environment, allows psql only against the `postgres` catalog or `authority_pro_staging` (never `authority_pro`), withholds raw Docker output and sends admin credentials via stdin; it creates the fixed database when absent with `authority_pro_owner`, marker `authority-pro-staging-local`, PUBLIC revoked, CONNECT only for migrator/runtime, connection limit 8, then hardens `public` schema grants/default privileges and enables connections before migration. Local execution: `STAGING_BOOTSTRAP_OK target=authority_pro_staging created=false migrations=14 history=14` at 2026-12-30T07:22:03Z then `STAGING_VERIFY_OK target=authority_pro_staging history=14` at 2026-12-30T07:22:33Z, artifact SHA-256 `950ae1c7623aed5e7de02715144cfb4e60a9f0bad53a4a09dc4b71486bfedf53`, ignored evidence `tmp/staging-bootstrap/prepare-1798615323753.json` and `verify-1798615353282.json`. Tests: seven new `tools/staging-bootstrap.test.mjs` tests, two new backend tests (`LocalDatabaseInputTest` +1, `SkeletonSettingsTest` +1) and extended packaged refusal assertions; backend clean verify 612 unit, architecture and contract tests and 8 packaged integration tests, Spotless clean (403 Java files), JaCoCo 71.89% line / 68.60% branch; root `npm test` 435/435, documentation validation 0 errors (138 documents, 1959 links, 13 diagrams). Named limits: local database only; no hosted staging host, DNS, TLS, secret, staging database or production system was contacted; main `authority_pro` was not opened or migrated and stays at V1; staging execution is NOT EXECUTED, readiness gates S0–S5 and live on-staging S1/S2 qualification remain NOT MET, `AUTHORITY_PRO_MODE=production` still fails closed with `MODE_INVALID`, hardening gate G2 remains NOT MET and ADR-0015 option B stays in force. Commit `eb43e1b` was pushed to `origin main` on 2026-12-30 and Foundation run `52709552854` at `eb43e1b` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 612 unit, architecture and contract tests and 8 packaged integration tests with BUILD SUCCESS and coverage checks met, remote frontend reports 174 tests across 23 files, remote documentation reports 0 errors with 138 documents, 1959 links, 13 diagrams and 435/435 tooling tests, and remote security passed); this remote run qualifies the committed local bootstrap snapshot only and does not execute staging or change the named limits above. On 2026-12-30 the packaged staging launcher was also started locally against `authority_pro_staging` in a startup smoke test (no external network contact): `AUTHORITY_PRO_MODE=staging` with fixed loopback `127.0.0.1:5434`, an absolute DPAPI-derived runtime credential file removed after the run, `AUTHORITY_PRO_PUBLIC_URL=https://authority-pro.staging.local`, trusted proxy `127.0.0.1/32`, worker `authority-pro-staging-smoke`, and OIDC unconfigured. Observed: liveness 200 `UP`, readiness 503 `OUT_OF_SERVICE` (existing closed-nucleus readiness), `/api/v1/auth/oidc/availability` 200 `{"enabled":false}` with `Cache-Control: no-store` and `Strict-Transport-Security: max-age=15768000` via the trusted loopback forwarded-HTTPS path, `/api/v1/auth/csrf` 204 with `XSRF-TOKEN` cookie attributes `Secure`/`SameSite=Lax`/`Path=/` and HSTS, unauthenticated `/api/v1/auth/me` 401 `AUTHENTICATION_REQUIRED`, and `/` 403 `application/problem+json`; the runtime password and any generated password were absent from the log; the process was stopped and the credential file was removed. Evidence: `tmp/staging-smoke/smoke-1798620277889.json` (ignored). This is local startup validation only; no hosted staging host, DNS, TLS, secret or production system was contacted, and hosted staging execution and gates S0–S5/G2 remain NOT MET.

**Authority Control Center OIDC federation — local S1 staging launcher and S2 client-secret file implemented and tested locally, 2026-12-30 (no staging execution or production):** under the owner selection "Implémenter S1 + S2 (Recommandé)", the identity settings add `AUTHORITY_PRO_OIDC_CLIENT_SECRET_FILE` with exactly one secret source (`AUTHORITY_PRO_OIDC_CLIENT_SECRET` or the file), an absolute regular non-symlink bounded UTF-8 single-line file contract (1–4096 bytes, optional single trailing LF/CRLF, no NUL/CR/embedded LF/whitespace/control characters, at most 512 characters) and no echo of value or path; the packaged launcher adds fail-closed `AUTHORITY_PRO_MODE=staging` (loopback `AUTHORITY_PRO_DB_HOST=127.0.0.1`, explicit decimal port in 1–65535, absolute runtime DB credential file under the bounded contract, HTTPS `AUTHORITY_PRO_PUBLIC_URL`, exact `AUTHORITY_PRO_TRUSTED_PROXIES`, valid `AUTHORITY_PRO_WORKER_ID`, fixed `authority_pro_staging` database; `AUTHORITY_PRO_DATABASE`, environment secrets and staging keys outside staging mode refused (`DATABASE_SELECTION_INVALID`, `SECRET_ENVIRONMENT_FORBIDDEN`, `ENVIRONMENT_OVERRIDE_FORBIDDEN`); OIDC prevalidation and runtime-role datasource/schema verification before Spring; locked production Spring profile; `STAGING_STARTUP_REFUSED`/`STAGING_WORKER_ID_INVALID` without echoing paths or values). `AUTHORITY_PRO_MODE=production` still fails closed with `MODE_INVALID`; at that S1/S2 snapshot no staging database migration/bootstrap mode existed (local-only bootstrap added later the same day, above). Local verification: nine new tests (`OidcSettingsTest` +3, `LocalDatabaseInputTest` +3, `SkeletonSettingsTest` +3) plus packaged staging/secret-file refusal assertions; backend clean verify 610 unit, architecture and contract tests and 8 packaged integration tests, Spotless clean (403 Java files), JaCoCo 72.01% line / 68.49% branch. ADR-0037, Identity and Access §10.17 and the OIDC staging qualification runbook record the increments. Named limits: staging execution is NOT EXECUTED; live on-staging qualification of S1/S2 and readiness gates S0/S3/S4/S5 remain NOT MET; no staging DB migration/bootstrap procedure at that snapshot; hardening gate G2 remains NOT MET and ADR-0015 option B keeps the main database `authority_pro` at V1; no production activation, key-rotation drill, OIDC audit writer, metric or log; no staging/main/production host, secret or database was contacted; commit `ec3adce` (`feat(identity): add local staging launcher and OIDC secret file (S1/S2)`) was pushed to `origin main` on 2026-12-30 and Foundation run `52695091948` at `ec3adce` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 610 unit, architecture and contract tests and 8 packaged integration tests with BUILD SUCCESS and coverage checks met, remote frontend reports 174 tests across 23 files with coverage 93.28% / 86.26% / 98.77% / 93.85%, remote documentation reports 0 errors with 138 documents, 1959 links, 13 diagrams and 428/428 tooling tests at that run, remote migrations validated V1–V14 with OutboxQualification 16/16, WorkflowQualification 12/12 and PITR_VALIDATION_OK, and security passed). This remote run qualifies only the committed local S1/S2 snapshot; the named limits above are unchanged and staging execution remains NOT EXECUTED.

**Control Center runtime bootstrap — W2 refresh, key-status and observability slice implemented locally, 2026-12-29 (owner instruction "go pour tt ces etapes"; no production activation, enrollment, audit writer or gate):** the library `com.authoritypro.controlcenter` now accepts only explicit `ACTIVE` and `RETIRED` signing keys as trust anchors (`ControlCenterProtocol.TRUST_ANCHOR_STATUSES`, `TrustedKey.trustAnchor()`, `BootstrapVerifier` anchor filtering, `RuntimeBootstrapClient.refresh()` refusing any null or non-trust-anchor key-history entry with `KEY_HISTORY_INVALID` while keeping the cache). The runtime root gains `BootstrapRefreshPolicy` (classification: schedule, stop on the four revocation purge codes, pause on `CC.SIGNATURE_TIMESTAMP_SKEW`; success next attempt at `refreshAfter` with 60-second floor and 0–60-second jitter; failure backoff 1/5/15/60 minutes capped before an open `offlineCacheUntil`), `BootstrapRefreshObservability` (allowlisted structured SLF4J line on `com.authoritypro.platform.runtime.bootstrap` from a sanitized event, bounded-label counters `authority.bootstrap.refresh.attempts`, `refresh.failures`, `key.history`, `purges`, gauges `cache.age.seconds`, `offline.remaining.seconds`, `last.success.epoch.seconds`, in-process alerts `REVOCATION_PURGE`, `CLOCK_SKEW`, `KEY_HISTORY_UNAVAILABLE`, `REPEATED_REFRESH_FAILURES` at three failures and `OFFLINE_WINDOW_BELOW_2H` below 7 200 seconds; no payload, token, key material or cache content) and `BootstrapRefreshScheduler` (startup immediate attempt, jittered `refreshAfter`, bounded backoff, single-flight coalescing, revocation stop with local alert, clock-skew pause until explicit `confirmTimeSynchronized()`, `stop()` interrupting a wait without purging the cache). `RuntimeBootstrapConfiguration` exposes the scheduler as a conditional bean only when bootstrap is configured, but it is inert: nothing calls `start()` or `requestRefresh()`, no thread exists before `start()`, and no activation, feature flag, licence/entitlement enforcement or ADR-0032 gate mapping is added. Local verification: 21 new tests (`BootstrapRefreshPolicyTest` 5, `BootstrapRefreshObservabilityTest` 5, `BootstrapRefreshSchedulerTest` 9, `RuntimeBootstrapClientTest` extended to 39 with two key-status cases) plus extended `RuntimeBootstrapConfigurationTest` cases; backend clean verify 601 unit, architecture and contract tests and 8 packaged integration tests, Spotless clean (401 Java files), JaCoCo 71.95% line / 68.21% branch. ADR-0036 and ADR-0038 (§16) updated. Named limits: no OS keystore/TPM custody, enrollment, key rotation, audit writer or audit root edge (ADR-0026 inventory unchanged), domain/TLS/NTP operations, production launcher, scheduler caller or gate mapping; `pkcs12-dev` remains development/test only; production acceptance NOT MET; main database stays at V1; no schema, migration, manifest, dependency, container or deployment change. Remote CI evidence: commit `c7f94d8` was pushed to `origin main` on 2026-12-29 and Foundation run `52545604860` at `c7f94d8` passed all five jobs on 2026-12-29 (confirmed with `gh run watch --exit-status`; remote backend log reports 601 unit, architecture and contract tests and 8 packaged integration tests).

**Control Center runtime bootstrap — W3 command and telemetry library slice implemented locally, 2026-12-30 (L28 CC-ADR-038 continuation; no activation, bean caller, enrollment, audit writer or gate):** the inert library `com.authoritypro.controlcenter` adds `RuntimeBootstrapClient.signedPost` (Ed25519 signature over `METHOD\npath\ntimestampMs\nsha256Hex(rawBody)`, `Content-Type: application/json`), `RuntimeCommandProcessor` (delivered-command envelope verification with `COMMAND_FORMAT_INVALID`, `COMMAND_KEY_UNKNOWN`, `COMMAND_SIGNATURE_INVALID`, `COMMAND_BINDING_MISMATCH`, `COMMAND_UNKNOWN_TYPE` and `COMMAND_EXPIRED`; local execution of `HEALTH_CHECK`, `SYNC_NOW` scopes `ALL`/`LICENSE`/`ENTITLEMENTS` and `COLLECT_TELEMETRY`; signed result POST; closed telemetry snapshot and `sendTelemetry` with 403 revocation purge handling) and `CommandLedger` (atomic `commands-ledger.json` v1 idempotency outcomes `PENDING`/`REPORTED`/`REPLAYED`/`CC.COMMAND_EXPIRED`/`CC.CONFLICT`/`RESULT_REJECTED`/`RESULT_NOT_REPORTED`, retry without re-execution, redelivery skip). No Spring bean, scheduler, poller, caller or activation is added. Local verification: 16 new tests (`RuntimeCommandProcessorTest` 15, `RuntimeBootstrapClientTest` +1); backend clean verify 628 unit, architecture and contract tests and 8 packaged integration tests, Spotless clean (406 Java files), JaCoCo 72.72% line / 69.08% branch. ADR-0036 and ADR-0038 (§17) updated. Named limits: inert library only; no OS keystore/TPM custody, enrollment, key rotation, audit writer (ADR-0026 unchanged), domain/TLS/NTP operations, production launcher or ADR-0032 gate mapping; licence and entitlement facts remain informational; production acceptance NOT MET; main database stays at V1; no schema, migration, manifest, dependency, container or deployment change. Remote CI evidence: commit `804c6dd` was pushed to `origin main` on 2026-12-30 and Foundation run `52722333337` at `804c6dd` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 628 unit, architecture and contract tests and 8 packaged integration tests).

**Control Center runtime bootstrap — W4 command and telemetry wiring slice implemented locally, 2026-12-30 (owner instruction "suite logique"; no activation, caller, poller, enrollment, audit writer or gate):** `RuntimeBootstrapConfiguration` exposes a `RuntimeCommandProcessor` bean and a `RuntimeCommandScheduler` bean only when bootstrap is configured with a runtime `DataSource`; both are absent when bootstrap is disabled or the datasource is absent. The scheduler is a two-stream orchestrator (default commands 60 s, telemetry 5 min) with immediate first tick, one in-flight call per stream, rescheduling after completion, snapshots of last outcomes and next times, `IDLE`/`RUNNING`/`STOPPED` modes, unexpected exceptions contained as `INTERNAL_ERROR:<exception>` and a clean stop interrupting the streams without touching the cache. Both beans are inert: Spring never starts the scheduler and nothing calls the processor or scheduler. Local verification: 6 new tests (`RuntimeCommandSchedulerTest` 6) plus extended `RuntimeBootstrapConfigurationTest` cases; backend clean verify 634 unit, architecture and contract tests and 8 packaged integration tests, Spotless clean (408 Java files), JaCoCo 73.00% line / 69.15% branch. ADR-0036 and ADR-0038 (§18) updated. Named limits: inert wiring only; no startup or scheduled caller, poller, activation, OS keystore/TPM custody, enrollment, key rotation, audit writer (ADR-0026 unchanged), domain/TLS/NTP operations, production launcher or ADR-0032 gate mapping; licence and entitlement facts remain informational; `pkcs12-dev` remains development/test only; production acceptance NOT MET; main database stays at V1; no schema, migration, manifest, dependency, container or deployment change. Remote CI evidence: commit `2a9fba1` was pushed to `origin main` on 2026-12-30 and Foundation run `52733153281` at `2a9fba1` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 634 unit, architecture and contract tests and 8 packaged integration tests).

**Control Center runtime bootstrap — W5 command and telemetry observability slice implemented locally, 2026-12-30 (owner instruction "suite logique"; no activation, caller, poller, enrollment, audit writer or gate):** `RuntimeCommandObservability` adds non-secret observability for the inert two-stream scheduler: sanitized allowlisted structured SLF4J events on `com.authoritypro.platform.runtime.bootstrap` (command and telemetry outcome, normalized reason, HTTP status, purge flag, counts, health), bounded-label Micrometer counters (`authority.bootstrap.commands.attempts`, `commands.failures`, `commands.pulled`, `commands.reported`, `commands.skipped`, `commands.purges`, `authority.bootstrap.telemetry.attempts`, `telemetry.failures`, `telemetry.purges`), last-success epoch gauges (`authority.bootstrap.commands.last.success.epoch.seconds`, `telemetry.last.success.epoch.seconds`) and local in-process alerts (`REVOCATION_PURGE`, `REPEATED_COMMAND_FAILURES`, `REPEATED_TELEMETRY_FAILURES` at three consecutive failures), with reason allowlist/`OTHER` normalization, HTTP class tags, health allowlist and clamped counters. `RuntimeCommandScheduler` reports bounded events with consecutive failure counts after scheduling the next tick and contains observability exceptions so rescheduling is never disturbed; `RuntimeBootstrapConfiguration` wires the adapter with the optional `MeterRegistry` and remains inert (never started by Spring, no caller). Command ids, payloads, signatures, tokens, key material and cache contents have no channel into logs or tags. Local verification: 8 new tests (6 `RuntimeCommandObservabilityTest` plus 2 `RuntimeCommandSchedulerTest`, scheduler now 8); backend clean verify 642 unit, architecture and contract tests and 8 packaged integration tests, Spotless clean (410 Java files), JaCoCo 73.34% line / 69.45% branch. ADR-0036 and ADR-0038 (§19) updated. Named limits: observability slice only; no activation, startup or scheduled caller, poller, OS keystore/TPM custody, enrollment, key rotation, audit writer (ADR-0026 unchanged), domain/TLS/NTP operations, production launcher or ADR-0032 gate mapping; licence and entitlement facts remain informational; `pkcs12-dev` remains development/test only; production acceptance NOT MET; main database stays at V1; no schema, migration, manifest, dependency, container or deployment change. Remote verification: commit `b5329e2` was pushed to `origin main` on 2026-12-30 and Foundation run `52739620534` at `b5329e2` passed all five jobs on 2026-12-30 (confirmed with `gh run watch --exit-status`; remote backend log reports 642 unit, architecture and contract tests and 8 packaged integration tests).

**Control Center runtime bootstrap — W6 bootstrap alert rules and local routing slice implemented locally, 2026-12-30 (owner instruction "go"; no activation, caller, poller, enrollment, audit writer or gate):** `deploy/observability/prometheus-rules.yml` adds nine bootstrap alert rules (twenty-seven total: six infrastructure, twelve runtime and nine bootstrap) for the inert W2/W5 bootstrap metrics: refresh, command and telemetry revocation purges at `critical`, refresh/command/telemetry failure counts at least three over fifteen minutes at `warning` (approximating the W2/W5 in-process consecutive-failure alerts), refresh clock skew `CC.SIGNATURE_TIMESTAMP_SKEW`, key-history failure and offline window below 7200 seconds gated on a last successful refresh at `warning`; all new rules use `for: 5m`. `deploy/observability/prometheus-scrape.example.yml` adds a loopback Alertmanager target `127.0.0.1:9093`; new `deploy/observability/alertmanager.example.yml` routes `critical` and `warning` alerts only to loopback webhook receivers `127.0.0.1:9099/authority-pro/alerts/{critical,warning}` with `send_resolved: true` and no non-loopback URL. `HttpBoundaryTest` excludes the conditional `hikaricp_*` and `authority_bootstrap_*` families from the skeleton scrape assertion; new `BootstrapAlertRulesMetricsTest` feeds `BootstrapRefreshObservability` and `RuntimeCommandObservability` into a `PrometheusMeterRegistry` and verifies every bootstrap family referenced by the rules exists in the scrape; `tools/observability.test.mjs` now has 8 tests for rules, expressions, scrape target and Alertmanager routing. ADR-0036 and ADR-0038 (§20) updated. Local verification: 1 new backend test; backend clean verify 643 unit, architecture and contract tests and 8 packaged integration tests, Spotless clean (411 Java files), JaCoCo 73.34% line / 69.45% branch; root `npm test` 444/444 (including the hosted-staging preparation tests committed separately); documentation validation 0 errors (138 documents, 1959 links, 13 diagrams). Named limits: rules and routing templates only; no Prometheus, Alertmanager, webhook listener or monitoring stack deployed or running; no activation, startup caller, poller, OS keystore/TPM, enrollment, key rotation, audit writer (ADR-0026 unchanged), domain/TLS/NTP operations, production launcher or ADR-0032 gate mapping; licence and entitlement facts remain informational; `pkcs12-dev` development/test only; production acceptance NOT MET; main database stays at V1; no schema, migration, manifest, dependency, container or deployment change. Remote verification: commit `77e6854` was pushed to `origin main` on 2026-12-31 and Foundation run `52906268019` at `77e6854` passed all five jobs on 2026-12-31 (confirmed with `gh run watch --exit-status`; remote backend log reports 643 unit, architecture and contract tests and 8 packaged integration tests, remote frontend reports 174 tests across 23 files, and remote documentation reports 0 errors with 138 documents, 1959 links, 13 diagrams and 444/444 tooling tests).

**CI and dependency maintenance — 2026-12-29:** the Foundation workflow migration step label is corrected from "V1-V13" to "V1-V14" to match the applied V1–V14 baseline; Dependabot triage merges the green frontend-minor (#11) and root-minor (#9) pull requests, closes the TypeScript 7.0.2 pull request (#2) because `@angular/build@22.3.0` requires peer `typescript >=6.0 <6.1`, and closes the Spring Boot 4.2.1 / Modulith 2.2.0 pull request (#12) because springdoc/swagger move to Jackson 3 (`tools.jackson`) while two OpenAPI tests still import `com.fasterxml.jackson.databind` and the qualified offline Maven repository has no 4.2.1/2.2.0 artifacts; both closed upgrades await dedicated migration lots. Merged dependency PR runs `52543576688` at `b27c525` and `52543589681` at `a6ccf15` passed all five jobs on 2026-12-29; run `52545604860` at `c7f94d8` validated the V1-V14 migration step label. No functional code change.

**Control Center runtime bootstrap — W1 wiring increment implemented locally and remotely CI qualified, 2026-12-29 (owner instruction "go perimetre w1"; no production activation, enrollment, scheduler or gate):** the runtime root gains `com.authoritypro.platform.runtime.infrastructure.bootstrap` with five classes: fail-closed `BootstrapSettings` (all-or-none over twelve allowlisted `AUTHORITY_PRO_BOOTSTRAP_*` keys — HTTPS base URL except loopback HTTP, identifiers, expected installation/instance/customer/edition/environment binding, absolute cache path, key provider, keystore path/password, optional alias and bounded timeout; refusals are exactly `BOOTSTRAP_CONFIGURATION_INVALID` and the password is never echoed or rendered); `InstallationKeyProvider` abstraction (provider id, public key, opaque in-process signing key, SPKI base64 and fingerprint; no key serialization); development-only `Pkcs12DevInstallationKeyProvider` storing raw PKCS#8 and SPKI as two PKCS#12 secret entries with load-time pair verification and exact `BOOTSTRAP_KEY_UNAVAILABLE` refusals without echoing secrets or paths; `InstallationKeyProviders` factory; and `RuntimeBootstrapConfiguration` conditional on `DataSource` that exposes `BootstrapSettings` and, only when at least one bootstrap key is configured, the `InstallationKeyProvider` and `RuntimeBootstrapClient` beans (disabled by default, no caller yet, no startup or scheduled refresh, no observability/audit, licence/entitlement facts informational only). `AuthorityProApplication` allowlists the twelve bootstrap environment keys and maps configured ones into `authority.bootstrap.*` with the `authority.bootstrap.configured` flag, mirroring the OIDC pattern. Local verification: 23 new tests (`BootstrapSettingsTest` 9, `Pkcs12DevInstallationKeyProviderTest` 8, `RuntimeBootstrapConfigurationTest` 5, one `SkeletonSettingsTest` allowlist case); backend clean verify 580 unit, architecture and contract tests and 8 packaged integration tests with Spotless clean (395 Java files) and JaCoCo met (71.11% line / 67.57% branch). ADR-0036 and ADR-0038 updated (ADR-0038 §15). Named limits: `pkcs12-dev` is a development/test fallback only, never a production keystore; OS keystore/TPM custody, enrollment, rotation, scheduling, key-status policy, observability/audit, domain/TLS/clock operations and ADR-0032 gate mapping remain unimplemented; production acceptance NOT MET; main database stays at V1; no schema, migration, manifest, dependency, container or deployment change. Commit `b38c396` (`feat(runtime): wire Control Center bootstrap client behind fail-closed settings (W1)`, 15 files, 1198 insertions, 38 deletions) was pushed to `origin main` on 2026-12-29; Foundation run `52531523668` at `b38c396` passed all five jobs on 2026-12-29 (confirmed with `gh run watch --exit-status`; remote backend log reports 580 unit, architecture and contract tests and 8 packaged integration tests, the packaged set 8/8 passing).

**Authority Control Center OIDC federation — staging qualification runbook prepared, not executed, 2026-12-29 (documentation only; no production):** a dedicated staging / production-scope qualification runbook and checklist was added at `docs/19-LEVEL-D-EXECUTION/05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md` and indexed in `docs/README.md`, covering real Control Center OIDC client registration through the operator API (CONFIDENTIAL, edition `pro`, exact HTTPS callback, explicit `openid profile email offline_access`, one-time secret captured only into an approved secret store), dedicated staging topology, Authority Pro's seven `AUTHORITY_PRO_OIDC_*` keys and production HTTP profile (`__Host-authority_pro_session` Secure/HttpOnly/SameSite=Lax/Path=/, Secure CSRF cookie, HSTS `max-age=15768000` without `includeSubDomains`/`preload`, proxy trust, build-specific CSP hash), Control Center `CC_ENV=production` production-safety/opaque-secret rules, staging-only browser journeys and evidence hygiene, a signing-key rotation drill (Ed25519 pair via `POST /control/v1/operator/signing-keys/rotate`, optional master-key/vault, MFA and client-secret replacement), stop conditions and rollback/teardown. It is preparation only and not executed: readiness gates S0–S5 are NOT MET, including hardening gate G2 (no production-profile launcher path; `AUTHORITY_PRO_MODE=production` still fails closed with `MODE_INVALID` and ADR-0015 option B keeps the main database at V1) and a newly identified secret-contract gap (Authority Pro accepts the OIDC client secret only through `AUTHORITY_PRO_OIDC_CLIENT_SECRET`, while the P4 secret contract prohibits secrets in environment variables and expects credential files; a separate authorized staging secret mechanism remains required). Both S1/S2 gaps were then implemented locally on 2026-12-30 without staging execution, as recorded above. No staging host, DNS, certificate, OIDC client, secret, key, backup, database, container, source or configuration was created, changed or contacted; hardening gates G1–G8 remain NOT MET/DEFERRED, production is NOT APPROVED, the main database stays at V1, and no staging, HTTPS/HSTS, Secure-cookie or key-rotation qualification is claimed. Local validation before commit: `npm run check:docs` 0 errors (138 documents, 1959 links, 13 diagrams) and `npm test` 428/428 tooling tests at that run green. Remote verification: Foundation run 52525456709 at `48282f4` passed all five jobs on 2026-12-29 (confirmed with `gh run watch --exit-status`), including documentation 0 errors (138 documents, 1959 links, 13 diagrams).

**Authority Control Center OIDC federation — one-click local re-qualification after Control Center fix, 2026-12-29 (local validation only; no production):** Control Center fix `02fbf38` (`fix: redirection OIDC portail en un seul clic`) makes `safePortalRedirect` accept and normalize the same-origin absolute redirect and makes `navigateAfterLogin` perform a full-page `window.location.assign` for `/control/` targets. Against Control Center `main` at `02fbf38` (left unmodified) on disposable `authority_cc_oidc_local` (loopback 5441, migrations V1–V21 applied at startup) and disposable `authority_pro_l07_ui_test` (main databases untouched), with the Control Center local jar and rebuilt frontend dist on loopback `http://127.0.0.1:4300` (`CC_ENV=development`, non-Secure cookie, local harness authentication rate limit 100) and the existing Authority Pro jar/dist on 4200, a new Playwright Chromium journey (`tmp/oidc-local/oidc-one-click-test.mjs`) passed 29/29 checks. From `/login`, one click on "Continuer avec Authority Control Center" and one portal login submit completed `302 /api/v1/auth/oidc/start` → `302 /control/v1/oidc/authorize` → `/connexion` → full-page `/control/v1/oidc/authorize` → `302 /api/v1/auth/oidc/callback` (with `code` and `state`) → `302 /app/tenants` without ever visiting `/portail`; the scope-selection screen showed tenant `UI tenant`, roles `TENANT_ADMIN` and `TENANT_OWNER` and user `OIDC Operator`, `/api/v1/auth/me` returned 200 with `login=oidc.operator@authority.local` and `AUTHORITY_PRO_SESSION` was HttpOnly; logout returned `/login`, `/me` was no longer 200 and `/app/tenants` redirected to `/login`. Unlinked and disabled portal accounts ended in one click on `/login?oidcError=unlinked` and `/login?oidcError=locked` with their localized messages and no session. No secret, token or JWT appeared in captured URLs, `Location` headers, final DOM or local logs (`backend.log` 0 bytes, `cc-backend.log` 4288 bytes); the single-use code appeared only in the callback navigation with `code` and `state`. Evidence: `tmp/oidc-local/evidence-one-click-2026-12-29/oidc-one-click-evidence.json`, five screenshots (`cc-login-active.png`, `active-tenants.png`, `unlinked.png`, `locked.png`, `logged-out.png`) and `tmp/oidc-local/RAPPORT-OIDC-UN-CLIC-2026-12-29.md` (ignored); local stacks and the disposable PostgreSQL container were stopped afterwards. This supersedes the two-click workaround limitation of the 2026-12-26 local exchange at local disposable level only. Named limits: loopback HTTP, `CC_ENV=development`, non-Secure cookie and rate limit 100; not a production, HTTPS/HSTS, TLS-cookie, key-rotation or real Control Center qualification; the ignored local harness only added the CSP hash of the Control Center inline script; no test count changes, no OIDC audit writer, metric or log; main databases stay at V1.

**Authority Control Center OIDC federation — committed and remote CI qualified, 2026-12-29:** commit `62a989f` (`feat(identity): add Control Center OIDC federation (ADR-0037)`, 55 files, 4613 insertions, 117 deletions) was pushed to `origin main` on 2026-12-29 after the 2026-12-26 E2E evidence was recorded in the tracking docs; the tree was clean after push (`main...origin/main` aligned; local `npm test` 428/428 and `npm run check:docs` 0 errors re-confirmed before commit). Foundation run `52504436604` at `62a989f` passed all five jobs on 2026-12-29 (confirmed with `gh run watch --exit-status`): documentation 0 errors (138 documents, 1959 links, 13 diagrams); frontend 174 tests across 23 files with coverage 93.28% / 86.26% / 98.77% / 93.85%; backend 557 earlier unit, architecture and contract tests and 8 packaged tests, BUILD SUCCESS; security passed (gitleaks, Trivy blocking scan, license report, SBOM); migrations passed (V1–V14 applied and validated on a disposable database with `CiMigrationQualification` 1/1, `OutboxQualification` 16/16, `WorkflowQualification` 12/12, `PITR_VALIDATION_OK` with 5 archive files and blocked missing/corrupt WAL promotion). Observation: the workflow migrations step label still reads "Apply and validate V1-V13 on the disposable database" although the qualification test asserts the V1–V14 chain; this is a label-only discrepancy, not changed in this commit. Named limits unchanged: this run qualifies the committed snapshot only, not a live/production Control Center, HTTPS/HSTS, key rotation or production activation; the main database stays at V1.

**Authority Control Center OIDC federation — live local Control Center exchange qualified on disposable databases, 2026-12-26 (local validation only; no commit, no remote CI, no production):** a locally built Control Center jar (from a dirty Control Center worktree left unmodified) served loopback `http://127.0.0.1:4300` (`CC_ENV=development`, non-Secure cookie) on the new disposable database `authority_cc_oidc_local` (loopback 5441; the main Control Center database `authority_cc` on 5440 was untouched), while Authority Pro ran on the disposable `authority_pro_l07_ui_test` with the seven `AUTHORITY_PRO_OIDC_*` variables; the main database `authority_pro` was never opened. An OIDC client was created through the operator API (`POST /control/v1/operator/oidc/clients`: `CONFIDENTIAL`, edition `pro`, `ACTIVE`, redirect URI `http://127.0.0.1:4200/api/v1/auth/oidc/callback`, scopes `openid profile email offline_access`); its generated secret stayed only in the ignored `tmp/oidc-local/local-secrets.json` and was never displayed, logged or committed. Fixtures in the disposable database: active `oidc.operator@authority.local` (memberships and two roles copied from `l07-ui-operator`) and disabled `oidc.disabled@authority.local`; portal accounts `oidc.operator@authority.local`, `oidc.disabled@authority.local` and `oidc.unlinked@authority.local` were created through the public Control Center registration API. Observed: discovery endpoints under the issuer with `EdDSA` and `S256`; `GET /api/v1/auth/oidc/availability` HTTP 200 `{"enabled":true}`; real Playwright Chromium journey 25/25 checks PASS — active account chain `302 /api/v1/auth/oidc/start` → `302 /control/v1/oidc/authorize` → callback → `302 /app/tenants`, scope-selection screen showing tenant `UI tenant`, roles `TENANT_ADMIN` and `TENANT_OWNER`, user `OIDC Operator`, `/api/v1/auth/me` 200 with `login=oidc.operator@authority.local` and `displayName=OIDC Operator`, `AUTHORITY_PRO_SESSION` cookie HttpOnly; logout `POST /api/v1/auth/logout` then `/login`, `/api/v1/auth/me` 401 and `/app/tenants` redirected to `/login`; unlinked portal account → `/login?oidcError=unlinked` with its localized message and `/me` 401; disabled local account → `/login?oidcError=locked` with its localized message and `/me` 401. `identity.oidc_identities` held exactly one row (`issuer=http://127.0.0.1:4300`, `login_normalized=oidc.operator@authority.local`, `last_login_at` set) and none for the refusals (no auto-provisioning); the disposable Control Center audit held `OIDC_CLIENT_CREATED=1`, `OIDC_TOKEN_REVOKED=2`, `OIDC_AUTHORIZE_GRANTED=6`, `OIDC_TOKEN_ISSUED=6`, `PORTAL_ACCOUNT_REGISTERED=3`. Captured navigation URLs, `Location` headers, local logs (`backend.log` empty, `cc-backend.log` about 4 KB) and final DOM contained no client secret, password or access/ID/refresh token (only the single-use PKCE `code` parameter appeared in the callback `Location`). Evidence: `tmp/oidc-local/evidence/oidc-browser-evidence.json` (`active-tenants.png`, `unlinked.png`, `locked.png`, `logged-out.png`) and `tmp/oidc-local/RAPPORT-OIDC-LOCAL.md` (all ignored); the local stacks were stopped afterwards. This supersedes the live-exchange and browser-E2E limits of the 2026-12-25 OIDC entry at local disposable level only. Named limits: loopback HTTP, `CC_ENV=development`, non-Secure cookie and local harness authentication rate limit raised to 100; not a production, HTTPS/HSTS, TLS-cookie, key-rotation, remote CI or real Control Center qualification; the pre-existing Control Center frontend defect `safePortalRedirect` rejects the absolute redirect URL in `/connexion?redirect=...` and falls back to `/portail`, so the journey used a two-click workaround (portal sign-in, then relaunch from Authority Pro) and the Control Center repository was not modified; the existing Authority Pro backend jar was reused without rebuild; no test count changes; no OIDC audit writer, metric or log; main database stays at V1; no commit and no remote CI run exist for this worktree; documentation validation 0 errors (138 documents, 1959 links, 13 diagrams). This redirect limitation was removed on 2026-12-29 by Control Center fix `02fbf38` and the one-click re-qualification recorded above.

**Authority Control Center OIDC federation — implemented locally and documented, 2026-12-25 (owner instruction "il faut implementer le module authentification complet qui sera liées avec control center"):** the confidential backend client is implemented inside the existing `identity` root without a new dependency or Modulith root: OIDC discovery under `{issuer}/control/v1/oidc`, Authorization Code + PKCE S256, five-minute single-use session-bound pending transaction, constant-time state/nonce checks, EdDSA JWT/JWKS validation (`alg=EdDSA`, bounded `kid`, `jku`/`jwk`/`x5u`/`crit` refused, five-minute key cache and 30-second unknown-key refresh floor), strict ID/access token rules (`iss`, `aud`, `azp`, `sub`, `nonce`, `email_verified=true`, `authority_edition`, time claims), V14 `identity.oidc_identities` keyed by `(issuer, subject)` with runtime-only `SELECT/INSERT/UPDATE`, resolution/linking by normalized email to exactly one active local account with no auto-provisioning, shared session rotation and principal indexing, best-effort logout refresh-token revocation, fail-closed all-or-none `AUTHORITY_PRO_OIDC_*` configuration (secret never echoed), and the Angular login entry with OIDC error mapping in FR/EN/IT/AR. Local verification: 71 new JUnit tests across seven OIDC classes plus updated contract/allowlist/logout tests; backend clean verify recorded 557 unit, architecture and contract tests and 8 packaged tests with Spotless clean (387 Java files) and JaCoCo met (70.67% line / 67.32% branch); frontend 174 tests across 23 files with coverage 93.28% / 86.26% / 98.77% / 93.85%; root `npm test` 428/428 and `npm run check:docs` 0 errors. Local qualification migrated the disposable `authority_pro_l07_ui_test` to V1–V14 (`MIGRATION_OK count=0`) after fixing the pre-existing `runtime.workflow_instance` column-order verification in `LocalDatabase`; the unconfigured stack returned `{"enabled":false}` from the availability probe and the existing password login/logout HTTP flow stayed green. Named limits: no live Control Center exchange, key-rotation drill or OIDC browser E2E; no OIDC audit writer, metric or log (ADR-0026 unchanged); provider role mapping and login-success audit out of scope; no remote CI run for this worktree; main database stays at V1 and no production activation is claimed.

**Control Center runtime bootstrap client library - inert in Authority Pro, 2026-12-25 (owner instruction "suite logique puis on implement le necessaire dans legacy et pro"):** after the Control Center L17 tranche and the legacy AUTHORITY client, Authority Pro receives the Java protocol library only, in package `com.authoritypro.controlcenter` outside the five closed roots, with no Spring bean, no environment or system-property read, no scheduled or startup refresh, no API or database change and no wiring into the ADR-0032 gates (still NOT IMPLEMENTED). Classes: `ControlCenterProtocol`, `TrustedKey`, `ExpectedBinding`, `ControlCenterCrypto` (JDK Ed25519/SHA-256, canonical JSON, SPKI fingerprint, signed installation request), `BootstrapVerifier` (envelope v1, key agreement, document hashes, binding, response consistency, freshness, anti-replay, licence/entitlement document policy), `RuntimeBootstrapClient` (caller-supplied base URL/key/cache/clock/transport; signed GET bootstrap, key history, atomic cache, purge on four 403 revocation codes, explicit failures), `CacheStore` (atomic JSON cache, no private key, corrupt read as absent) and `OfflineEvaluator` (fail-closed ACTIVE/GRACE/EXPIRED/REVOKED/NONE evaluation). Base URLs require HTTPS except loopback HTTP; redirects, user info, query, fragment and port zero are refused. ADR-0036 records the decision as PROPOSED (ADR acceptance not recorded) and the capability as IMPLEMENTED IN PART (unwired). Local verification: `RuntimeBootstrapClientTest` 37 tests; local backend clean verify 483 earlier unit, architecture and contract tests and 8 packaged integration tests, Spotless clean (365 Java files) and JaCoCo met (68.82% line / 65.66% branch); root `npm test` 428/428 and `npm run check:docs` 0 errors (138 documents, 1959 links, 13 diagrams). Named limits: key history is fetched unsigned over the validated base URL and relies on transport security; trusted key status is stored but no separate revocation or pinning policy is enforced; no OS keystore/TPM, enrollment, key rotation, scheduling, logging/metrics/audit or gate evaluation exists; ADR-0032 gates remain NOT IMPLEMENTED; no schema, migration, manifest, API, dependency, container or database change; main database stays at V1. Remote verification: initial Foundation run `51769582712` at `88af284` failed only the security job on a gitleaks false positive in a test-only PEM header literal; the fixture-only fix commit `2ed8762` splits that literal, and Foundation run `51770587616` at `2ed8762` passed all five jobs on 2026-12-25 (confirmed with `gh run watch --exit-status`; remote backend log reports 483 earlier unit, architecture and contract tests and 8 packaged integration tests).

**Control Center runtime bootstrap residual design closed - ADR-0036 accepted and ADR-0038 design baseline recorded, 2026-12-25 (documentation and governance only, owner instruction "termine tt ca"):** the inert Java protocol library decision is accepted under ADR-0036 for the existing scope only (unwired library, no environment or system-property read, no Spring bean, no scheduled refresh, no activation, no gate, no schema or migration), with the existing 483 unit/architecture/contract and 8 packaged integration tests and remote run `51770587616` unchanged. The residual subjects are designed in [ADR-0038](../adr/ADR-0038-control-center-runtime-bootstrap-production-operations.md) as an ACCEPTED AS DESIGN BASELINE, NOT IMPLEMENTED record: OS-protected private key custody (CNG/DPAPI, PKCS#11/TPM preferred; never repo, environment, database, cache, logs or plain file; non-exportable where hardware supports it); one-time expiring `CCENR-` token enrollment with locally generated key and public binding only; installation-key rotation with locally staged new key, operator registration through `POST /control/v1/operator/installations/{id}/rotate-key`, immediate old-key refusal and post-confirmation switch; disposable cache and optional offline owner-custody private-key backup or re-enrollment recovery; startup and `refreshAfter` scheduling with 0–60 s jitter, 1/5/15/60 min bounded backoff, single-flight, fail-closed `offlineCacheUntil` and purge on the four revocation codes; historical signing-key policy accepting `ACTIVE` and `RETIRED` and failing closed on missing or unrecognized status once enforced; non-secret structured logs, bounded-label metrics, alerts and local audit events alongside Control Center audit; HTTPS-only production base URL with system trust, TLS 1.2+ preferred 1.3, hostname verification, no redirects or user info, outbound allowlist, UTC/NTP discipline and ±5 minute skew handling; and a production acceptance gate that is NOT MET until a separately authorized implementation lot, non-production staging drills, observability proof and explicit owner go exist. No code, test, configuration, schema, migration, manifest, dependency, container, workflow or deployment change; ADR-0032 gates stay NOT IMPLEMENTED and the main database stays at V1. Unrelated OIDC/V14 worktree changes present in Authority Pro during this documentation pass were neither modified nor committed.

**UI/DX socle lot — standing UI constitution and first shared toolkit
components — executed 2026-12-25 (frontend and documentation only, owner
instruction):** the owner directed that the UI/DX and design references be
loaded, the constitution document prepared, and implementation started so
business modules never redo the same UI work. Delivered:
`docs/05-UI-PLATFORM/UI-CONSTITUTION.md` rewritten in place (English) as the
standing UI reference — decision status APPROVED AS THE STANDING UI REFERENCE,
implementation IMPLEMENTED IN PART; it states that approving a rule is not
evidence that it renders correctly. The constitution is organised in fifteen articles (direction
Premium Glass Graphite; three-layer tokens with measured exceptions; typography
and four-language content; color, status and a single inline SVG icon family;
layout, density, responsive viewports and RTL; motion 140/200/240 ms with
reduced motion; glass and depth limits; WCAG 2.2 AA target; shared toolkit and
component contracts; truthful page states and page patterns; security and
failure behavior; Angular conventions; the business-module UI playbook;
acceptance and evidence; amendments) plus a compliance checklist. First two
shared contracts implemented under `frontend/src/app/ui/`: `app-button`
(variants primary/secondary/ghost/danger, native type default `button`, small
and block inputs, disabled, busy with `aria-busy="true"`, an inline spinner
marked `aria-hidden` and the label kept in layout at zero opacity so the
accessible name and width do not jump, forwarded `aria-label`, `aria-pressed`,
`aria-expanded` and `aria-controls`; 8 unit tests) and `app-status` (neutral,
info, success, warning and error tones, each with an inline SVG glyph at 1.75
stroke marked `aria-hidden`, caller-set `role="status"` or `role="alert"`, tone
colors from `--status-*`; 7 test cases including one per tone). Both components
are adopted without redesign in login, shell, tenants, audit, inventory,
overview and preferences; feature-local ghost, secondary and action button CSS
was removed and touched radii and chips now use `--panel-radius`,
`--control-radius` and `--chip-radius`; overview metric values use tabular
numerals. Local verification: frontend `npm run lint`, `npm run format:check`,
`npm run test:coverage` (167 tests across 23 files; 100% on `app/ui/charts`,
`app/ui/button` and `app/ui/status`; overall 93.32% / 86.06% / 99.57% /
93.87%, thresholds unchanged) and `npm run build` green; root `npm test`
428/428 and `npm run check:docs` 0 errors (131 documents, 1763 links,
12 diagrams). Named limits: the Input/Field, Table, Tenant selector,
Navigation and Dialog contracts remain unimplemented; the inventory's native
sortable column headers wait for the Table contract; no rendered browser
acceptance, screenshot, contrast measurement, zoom or target-size check exists,
so rendered visual acceptance stays open. No backend, dependency, schema,
migration, container or database change; the main database stays at V1;
`frontend/package-lock.json` unchanged. Design-system, evidence matrix and
status snapshot updated with dated additive notes. Remote verification:
Foundation run 51759226074 at `6613af9` passed all five jobs on 2026-12-25
(confirmed with `gh run watch --exit-status`; the remote frontend log reports
167 tests across 23 files, overall 93.32% / 86.06% / 99.57% / 93.87%).

**Level D entry decision brief — prepared 2026-12-24 (documentation only, no
decision, no code):** `docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md`
restates the blueprint §23 Level D entry conditions ("C approved; ADR-0006
durable mechanism selected"), the dated state of Levels A–C (Level C exit
recorded 2026-12-22 at bounded-implementation level with its ten named limits;
ADR-0031 approved boundary with §10 Levels A–C approved and §11 open items;
ADR-0006 PROPOSED and deferred option C; Level A open — H09 deferred,
real-volume acceptance and Standard/PITR position open), the repository,
schema and capability state (no outbox, inbox, dispatcher, worker, scheduler
or idempotency code or table; five roots and the single edge; manifest `0.1.0`
unchanged; main database at V1), the gaps (C approved only at bounded level;
no mechanism selected; Level A open; no Level D design or ADR; outbox contract
§9 owner gates unapproved; spike not authorized and its inputs unnamed) and
three options: A — record the bounded Level C exit as sufficient for the entry
condition and authorize the bounded ADR-0006 spike tranche of
`docs/03-CORE/OUTBOX-DECISION-DOSSIER.md` §5 only (recommended); B —
design-first opening with no spike and no code; C — keep the 2026-12-22
deferral. The brief decides nothing and authorizes nothing: Level D stays
NOT STARTED and not opened, ADR-0006 stays PROPOSED, no mechanism is selected,
no spike is authorized and no Level D design, code, dependency, schema,
migration, container or database action exists. Recorded in `docs/README.md`,
the blueprint §23 narrative, the decision register, the outbox dossier §4.3 and
ADR-0006. Documentation only: no test count changes; local documentation
validation 0 errors (138 documents, 1959 links, 13 diagrams). Remote
verification: Foundation run 51519534664 at `93212c2` passed all five jobs on
2026-12-24 (confirmed with `gh run watch --exit-status`).

**Level A closure and Level D entry — owner decisions recorded 2026-12-24 (documentation only, no spike execution):**
on the owner instruction "option a , et fait le necessaire pour cloturer le
socle", (1) Level A is recorded closed at bounded-closure level on the basis
of the bounded closure record approved 2026-12-17 (`docs/15-FOUNDATION-9.5/CLOSURE-DECISION-BRIEF.md`
§6.1 item 30; D1–D5 of 2026-12-16/17 and the §6 named limits unchanged): H09
stays deferred and required before any production opening, real-volume
acceptance stays withheld until a real-volume archive exists, the Standard/PITR
position stays conditional, the main database stays at V1; no execution
authorized and no risk closed; (2) option A of the Level D entry decision
brief is recorded: the bounded Level C exit is accepted as "C approved" with
its ten named limits unchanged, Levels A–C are approved or closed at their
recorded bounded/design levels (ADR-0031 §10), the bounded ADR-0006 spike
tranche is authorized as one isolated execution lot on disposable database
`authority_pro_ld_spike` (test-scoped code only, option 1 adapter in test
scope only, spike-only parameters, twelve evidence rows; inputs named in
`docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md` §4) and NOT
executed, ADR-0006 stays PROPOSED, no mechanism is selected, Level D status
becomes "OPEN — ADR-0006 spike authorized" with exit evidence NOT MET, and
every later Level D increment requires its own explicit owner go. No code,
dependency, schema, migration, container, database, key, secret, ceremony,
manifest, workflow or CI change beyond documentation; main database at V1;
five roots, single edge and manifest `0.1.0` unchanged. Documentation only:
no test count changes; local documentation validation 0 errors (127 documents,
1646 links, 12 diagrams). Remote verification: Foundation run 51526062946 at
`2d0db4c` passed all five jobs on 2026-12-24 (confirmed with `gh run watch
--exit-status`).

**Level D exit evidence, final audit and release record P5 - bounded exit recorded, 2026-12-24:** under the authorized production-readiness programme, increment P5 records the Level D exit evidence and release record in the new [Level D exit evidence and release record](../19-LEVEL-D-EXECUTION/04-LEVEL-D-EXIT-EVIDENCE-AND-RELEASE-RECORD.md) (indexed in `docs/README.md`). The record maps the blueprint §23 Level D exit items (controlled orchestration, simulation, monitoring, recovery and idempotency) to the qualified P1–P3 runtime implementation, the P4 disposable Standard/PITR validation and the prepared deployment assets; the final audit confirms five Modulith roots, the single approved edge, permissions, audit, tenancy, manifest `0.1.0` and packaged forbidden-library guard unchanged, no backend/frontend source change after P3 commit `c934dfc`, no secret materialized, no server or production container touched, main `authority_pro` never opened and still at V1, and ADR-0015 option B still blocking any production launcher activation. The release record is explicitly a bounded release record, NOT DEPLOYED and NOT PUBLISHED AS A PRODUCTION ARTIFACT: H09 stays excluded and deferred, real-volume acceptance and RTO/RPO proof are withheld, Standard remains inactive, no COMMANDER PBC/UI or builder exists, and no production nginx/systemd/TLS/PostgreSQL/monitoring operation was rehearsed. Local verification at P5: root `npm test` passes 428/428; local documentation validation 0 errors (138 documents, 1959 links, 13 diagrams); backend evidence remains P3's 446 unit/architecture/contract and 8 packaged tests since no backend source changed. Remote final CI evidence on P5: Foundation run `51658848129` at `d774f82` passed all five jobs on 2026-12-24 (documentation, frontend, security, backend, migrations with V1–V13/outbox/workflow and PITR); P4/PITR qualification run `51657387481` at `7ff5c2e` also passed all five jobs on 2026-12-24. Level D is recorded as exited at bounded-implementation level for P1–P5; the main database stays at V1, no deployment occurs, and Level E is not started or opened.

**Production hardening preparation and disposable Standard/PITR validation P4 - prepared, not deployed, 2026-12-24:** under the authorized production-readiness programme, increment P4 prepares production deployment without deploying, installing or activating anything, and validates the Standard/PITR design only on disposable PostgreSQL 16.16 containers. Under `deploy/`: `README.md` records PREPARED, NOT DEPLOYED, the activation gate and the no-secret contract; `nginx/authority-pro.conf.example` adds TLS 1.2/1.3 termination, HTTP-to-HTTPS 301, HSTS `max-age=15768000`, XFO DENY, nosniff, no-referrer, Permissions-Policy, CSP with `sha256-REPLACE_WITH_BUILD_HASH` and `/actuator`/private-path denial plus `/api/` proxy to loopback; `systemd/authority-pro.service.example` and `authority-pro.env.example` run unprivileged with `LoadCredential=` and no `AUTHORITY_PRO_MODE` so startup stays fail-closed; prepared `authority-pro-base-backup.service.example` and `.timer.example` (02:00 UTC) are not enabled; `postgres/` holds `postgresql-16-pitr.conf.example`, loopback-only `scram-sha-256` `pg_hba.conf.example`, `bootstrap-roles.sql.example`, fail-closed no-overwrite `wal-push.sh.example`, `wal-fetch.sh.example` and `base-backup.sh.example`, and read-only `wal-health.sql.example` with a 5 minute archive-age threshold. The Standard/PITR design uses continuous WAL archiving (`wal_level=replica`, `archive_mode=on`, `archive_timeout=60s`), daily manifest-checksummed base backups, 14-day base and at least 15-day WAL retention, archive-lag alerting and a planned restore/promotion procedure; Standard stays conditional and inactive and hosting topology is undecided. `tools/deploy-assets.test.mjs` (9 tests) asserts the templates; `tools/pitr-validation.mjs` (`npm run pitr:validate`, 6 tests) executed locally on 2026-12-24 on pinned PostgreSQL 16.16 containers with `--network none` and memory caps, printing `PITR_VALIDATION_OK` with 7 archive files, base backup manifest true, inclusive LSN and time restores to markers `A,B` only, and missing/corrupt WAL blocked promotion, targets LSN `0/5000170` and time `2026-12-24T19:21:45.559Z`; containers and temporary directories were removed. `package.json` adds the script and test files, root `npm test` passes 428/428, and the CI `migrations` job adds Node setup and `node tools/pitr-validation.mjs` after migration qualification while keeping five jobs. No backend Java code, migration, dependency, permission, audit, tenancy, Modulith root/export, HTTP surface or manifest field changed (backend remains 446 unit/architecture/contract and 8 packaged tests). Dated additive updates were made to ADR-0013, ADR-0016, the backup runbook, the X-01 revisit brief, the ADR-0006 decision record, this state file and the evidence matrix, plus the new [production hardening runbook](../19-LEVEL-D-EXECUTION/03-PRODUCTION-HARDENING-RUNBOOK.md). Guardrails held: ADR-0015 option B stays in force and no production launcher/datasource activation was added; main `authority_pro` stays at V1 and was never opened; no server, production container, shared cluster or other project container was touched; no secret was generated or printed; H09 stays excluded and deferred; real-volume acceptance and RTO/RPO proof are withheld; At P4 completion P5 (exit evidence, final audit, release record) was not started; P5 is recorded separately in the P5 entry below. Local documentation validation 0 errors (138 documents, 1959 links, 13 diagrams). Remote qualification: initial P4 commit `1022647` (Foundation run `51655289385`) had documentation, frontend and security pass, while backend and migrations stopped at Java setup because the external Adoptium API returned HTTP 403 (temporarily offline during a security incident) before backend or PITR steps ran. CI-only commit `7ff5c2e` adds a probe and, only while `api.adoptium.net` is unavailable, installs pinned Temurin 21.0.13+9 from the official GitHub release verified by SHA-256; Foundation run `51657387481` at `7ff5c2e` passed all five jobs on 2026-12-24, including backend (446 + 8 tests), migration qualification V1–V13, `OutboxQualification` (16), `WorkflowQualification` (12), and remote disposable PITR validation (`PITR_VALIDATION_OK`: 5 archive files, manifest true, markers `A,B`, missing/corrupt WAL blocked; LSN `0/4000170`, time `2026-12-24T20:00:39.282Z`). No production behavior, backend/frontend code, secret or host changed.

**Durable workflow runtime P3 — implemented locally and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`, 2026-12-24:** under the same authorized production-readiness programme, increment P3 adds the Runtime-root durable workflow runtime on top of the selected outbox/inbox and scheduler, including the remaining Level D design decisions under ADR-0031. Migration `V13__runtime_workflow_runtime.sql` creates six owner-owned forced-RLS tables (`workflow_definition`, `workflow_definition_step`, `workflow_instance`, `workflow_history`, `workflow_compensation`, `workflow_step_receipt`) with `tenant_scope` policies for owner and runtime and least-privilege grants (definition/step/history/receipt `SELECT`/`INSERT`; instance/compensation `SELECT`/`INSERT`/`UPDATE`); the runtime schema now holds twelve forced-RLS tables, thirteen policies (twelve `tenant_scope` plus `scheduler_metadata_read`) and seventeen protected tenant tables (five non-runtime plus twelve runtime). The framework-free domain adds immutable versioned definitions and steps (NORMAL or APPROVAL; normal steps optionally compensate, approval steps cannot; 1–64 steps, payload 1–65536 bytes), statuses (`RUNNING`, `WAITING_APPROVAL`, `SUSPENDED`, `COMPENSATING`, `COMPLETED`, `FAILED`, `CANCELLED`), error codes (`WORKFLOW_STEP_UNREGISTERED`, `WORKFLOW_AUTHORIZATION_DENIED`, `LEASE_EXHAUSTED`, `ATTEMPTS_EXHAUSTED`, `COMPENSATION_FAILED`, `HANDLER_TRANSIENT`), a handler registry with publication-time coverage, and nine safe lifecycle outbox event registrations (producer `runtime`, aggregate `workflow-instance`, payload keys `workflowKey`, `definitionVersion`, `instanceId`, `state`, optional `stepOrder` and `detail` only; no step input payload or secrets). `JdbcWorkflowRuntime` is the sole durable workflow-state writer: definition publishing and instance commands (`workflow.definition.publish`, `workflow.instance.start|suspend|resume|approve|reject|cancel`, version 1) run through `CommandIdempotency`; each step is authorized by a per-step callback and fails closed (`WORKFLOW_AUTHORIZATION_DENIED`), unregistered handlers are refused (`WORKFLOW_STEP_UNREGISTERED`), handler effects and a `workflow_step_receipt` commit in the same handler transaction so retries and recovered workers skip an already committed effect, transient errors retry with the shared bounded policy (8 attempts, 1 s initial delay, 5 min cap, 30 s lease, `HANDLER_TRANSIENT`), exhaustion parks as `ATTEMPTS_EXHAUSTED`, expired leases park or recover (`LEASE_EXHAUSTED`), stale lease tokens are fenced out, approvals wait then approve/reject, suspend/resume resets the step attempt budget, cancel is terminal, and compensation runs registered normal steps in reverse order recording `workflow_compensation` (retry exhaustion ends as `COMPENSATION_FAILED`); persistent history records each transition and the runtime supports side-effect-free simulation with coverage, authorization and tenant isolation. `JdbcRuntimeScheduler.REFRESH_SCHEDULE` now includes workflow `next_action_at` through `LEAST`, and `RuntimeP2JdbcContractTest` asserts the scheduler SQL covers `runtime.workflow_instance`. `RuntimeMetrics` adds eager workflow-failure and workflow-resume counters (9 counters, 5 gauges, bounded labels only, no tenant labels) and two alert rules (`AuthorityProRuntimeWorkflowFailures`, `AuthorityProRuntimeWorkflowResumes`) bringing the set to eighteen; `HttpBoundaryTest` (52 tests) confirms every family in the loopback scrape. Local verification on 2026-12-24: `npm run check:backend` BUILD SUCCESS with 446 unit, architecture and contract tests (6 new `WorkflowDomainTest` tests; updated `RuntimeMetricsTest`, `RuntimeP2JdbcContractTest` and `OutboxArchitectureTest` sole-writer confinement for workflow tables) and 8 packaged integration tests, Spotless clean and JaCoCo met; root suite `413/413`; guarded `WorkflowQualification` (12 tests, not default-discovered) and updated V1–V13 `CiMigrationQualification` and `OutboxQualification` are wired into the CI migrations job and remote qualification passed in CI run `51643442784` at `c934dfc`. Local qualification was not executed against the shared workstation cluster; main `authority_pro` stays at V1 and was never opened; five roots, single edge, permissions, audit, tenancy and manifest `0.1.0` are unchanged; H09 stays excluded and deferred; P4–P5 are not started; no deployment occurs; real-volume acceptance stays withheld; Level D exit evidence stays NOT MET.

**Scheduler primitive, worker identity, command idempotency and observability P2 — implemented locally and remotely qualified on disposable databases, 2026-12-24:** under the same authorized production-readiness programme, increment P2 completes the Runtime control-plane primitives on top of P1. Migration `V12__runtime_command_idempotency.sql` creates owner-owned `runtime.command_idempotency` with forced RLS, the `tenant_scope` policy and least-privilege `SELECT/INSERT/UPDATE/DELETE` to `authority_pro_runtime`; the primary key is `(tenant_id, actor_id, command_contract, idempotency_key)` with constraints for scope (`site` inside `company`), positive version, canonical SHA-256 fingerprint, lifecycle status and retention, plus an expiry index; only the fingerprint, opaque result reference/revision and lifecycle metadata are stored, never request or response bodies. The framework-free domain adds `CommandScope`, `CommandFingerprint` (SHA-256 over scope, logical identity, contract, version and canonical input), `CommandIdempotencyRequest`, `CommandResult`, `CommandIdempotencyPolicy` (24 h key retention; expired keys are no longer detectable and are deleted lazily), `WorkerIdentity` bound to the technical scheduler actor `00000000-0000-4000-8000-000000000001`, and `SchedulerPolicy` (1 s tick, `COALESCE_RUN_ONCE_ON_RECOVERY` misfire policy). `JdbcCommandIdempotency` runs a fresh tenant transaction with the RLS context, calls `CommandAuthorization` before every lookup and replay so revocation wins over a cached result, claims the key with `INSERT ... ON CONFLICT DO NOTHING`, applies effects, critical audit and publication then stores the minimal committed result in the same transaction, replays the committed result for an equal request, rejects same-key/different-version/scope/fingerprint as `IDEMPOTENCY_CONFLICT`, fails closed as `IDEMPOTENCY_RESULT_UNAVAILABLE` for missing or in-progress records, and releases the claim on rollback. `JdbcRuntimeScheduler` is the single primitive owning `runtime.work_schedule`: metadata-only due-tenant enumeration (`tenant_id`, `next_due_at`) without `app.platform_scope`, per-tenant `FOR UPDATE SKIP LOCKED` locking, upsert on publication, and refresh coherent with budget, replay multiplier and blocked heads; the publisher, dispatcher and replay call it, the dispatcher uses `WorkerIdentity.scheduler(workerId)` configured by `authority.runtime.worker-id` (default `authority-pro-local`), records misfires against the policy, counts saturation only at the scan limit, and counts lease reclaims, stale completion rejections, inbox duplicates and delivery attempts through bounded labels. `RuntimeMetrics` eagerly registers seven counters and five gauges with only bounded `consumer`/`contract` labels and the `none` sentinel, aggregates per-tenant snapshots without ever using a tenant identifier as a label, and adds ten alert rules (pending age, consumer lag, parked deliveries, blocked streams, lease reclaims, stale completions, inbox duplicates, idempotency conflicts, scheduler misfires, dispatcher saturation) for sixteen total; `RuntimeMetricsConfiguration` wires the registry and worker identity. There is still one scheduler primitive, no duplicate idempotency implementation, no new Modulith root, export, HTTP endpoint, permission, manifest field or forbidden dependency; `OutboxArchitectureTest` pins the single scheduler and idempotency implementations and the SQL write confinement. Local verification on 2026-12-24 with sanitized environment: `npm run check:backend` BUILD SUCCESS with 440 unit, architecture and contract tests (20 new P2 tests: `CommandIdempotencyDomainTest` 6, `RuntimeMetricsTest` 3, `RuntimeP2JdbcContractTest` 10 and one new test in `OutboxArchitectureTest`) and 8 packaged integration tests, Spotless clean and JaCoCo thresholds met; `HttpBoundaryTest` (52 tests) confirms every runtime alert family is present in the loopback `/actuator/prometheus` scrape. Guarded `OutboxQualification` is extended to 16 tests (4 new P2 tests covering scoped replay, conflicts and revocation; concurrent equal requests and rollback release; key expiry, tenant/actor isolation and constraints; misfire, reclaim, stale completion, duplicate and gauge metrics) and `CiMigrationQualification` now validates V1–V12; both passed in the CI migrations job on disposable `authority_pro_ci` in Foundation CI run `51622161106` at commit `bba6878` on 2026-12-24 (all five jobs passed). The first P2 run `51620424987` at `b9f44ea` failed only in the test fixture `OutboxQualification.commandIdempotencyExpiresKeysAndIsolatesTenantsAndActors` on a duplicate `command_effects_pkey` when re-executing an expired key, fixed by an upsert in `62bf480`; the second run `51621403220` at `62bf480` then failed on the fixture role's missing `UPDATE` privilege for `ON CONFLICT DO UPDATE`, fixed by granting `UPDATE` in `bba6878`. Main `authority_pro` stays at V1 and was never opened; local qualification was not run against the shared workstation cluster to avoid touching shared roles or the main database; H09 stays excluded and deferred, P4–P5 are not started, no deployment or installation occurs, real-volume acceptance stays withheld and Level D exit evidence stays NOT MET.

**Durable publication runtime P1 — implemented locally and qualified remotely on disposable databases, 2026-12-24:** under the authorized production-readiness programme, increment P1 lands the production durable publication runtime on ADR-0006 option 2. Schema migration `V11__runtime_durable_publication.sql` creates the owner-owned `runtime` schema with five forced-RLS tables (`outbox_event`, `outbox_delivery`, `inbox`, `replay_audit`, `work_schedule`), tenant policies, one `scheduler_metadata_read` policy on `work_schedule` only, and least-privilege grants to the non-owner `authority_pro_runtime` role (no `BYPASSRLS`, no `app.platform_scope`). Production code under `com.authoritypro.platform.runtime` adds the framework-free domain contract (`OutboxPolicy.PRODUCTION`: 8 attempts, 1 s initial delay, 5 min cap, 30 s lease, 1 h publication retention, 24 h inbox retention, 1 h replay window), an explicit allowlisted consumer registry, a publisher joining the caller's transaction (state, audit, event, deliveries and schedule), a consumer inbox committing the dedupe receipt and effects in one transaction, and a JDBC dispatcher with per-tenant work-schedule metadata scanning, head-of-stream claiming by tenant/aggregate/consumer sequence, token-fenced completion, retry and renewal, expired-lease reclaim and final-attempt parking, bounded jittered backoff, deterministic-error parking, active-membership audited replay raising budget without resetting attempts, and a strict-cutoff retention sweep deleting only completed deliveries and orphan events. No framework registry runs on the production event path; five Modulith roots, the single approved edge, permission catalogue, manifest `0.1.0` and the packaged forbidden-library guard are unchanged. Local verification on 2026-12-24 with sanitized environment: `npm run check:backend` BUILD SUCCESS with 420 unit, architecture and contract tests (15 new: `OutboxArchitectureTest` 2, `OutboxDomainTest` 5, `OutboxJdbcContractTest` 8) and 8 packaged integration tests, Spotless clean and JaCoCo thresholds met. Guarded `OutboxQualification` (12 tests) and the updated `CiMigrationQualification` (V1–V11) run in the CI migrations job, which creates disposable owner and runtime logins with generated passwords. Remote qualification passed on 2026-12-24 in Foundation CI run `51605181175` at commit `c06d1cd`: all five jobs passed, with the migrations job applying and validating V1–V11 then passing the 12-test `OutboxQualification` on disposable `authority_pro_ci`; the first P1 run `51604289681` at `3ba8388` failed because the V11 payload check evaluated `chr(0)` (`null character not permitted`), fixed in `c06d1cd` because PostgreSQL text cannot contain NUL. Local qualification was not executed against the shared workstation cluster to avoid touching shared roles or the main database. `LocalDatabase` recognizes V11 and verifies the runtime schema least privilege and RLS on the L06/L07/copy profiles; main `authority_pro` stays at V1 and was never opened. H09 stays excluded and deferred, P2–P5 are not started, no deployment or installation occurs, real-volume acceptance stays withheld and Level D exit evidence stays NOT MET. No new document; local documentation validation 0 errors (138 documents, 1959 links, 13 diagrams); tool suite 413/413.

**ADR-0006 option 2 selected and production-readiness programme authorized — 2026-12-24 (decision record; implementation not started):** on the owner instruction "fait tt apart le H09 pour passer a la production proproment" and recorded answers (ADR-0006 mechanism "Option 2 — outbox explicite"; production parameters "Valeurs du spike"; deployment extent "Préparer sans déployer"; real-volume acceptance and Standard/PITR "Standard/PITR maintenant, volumes réels reportés"), the dated decision record `docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md` was written: ADR-0006 is ACCEPTED with option 2 explicit transactional outbox owned by Runtime (spike run `f89ac7af-7edf-4f48-892b-7214af01c209`: option 1 PASS rows 1–5, 11, 12 / FAIL rows 6–10; option 2 PASS all 12 rows; spike evidence stays test-scoped only), no framework registry runs on a production event path and the consumer inbox remains a deduplication receipt. Production parameters and §9 owner gates decided: 8 attempts, 1 s initial delay, 5 min delay cap, bounded exponential backoff with jitter, 30 s lease tied to the handler deadline with token fencing, publication retention 1 h, inbox retention 24 h, replay window 1 h, replay budget `MAX_ATTEMPTS × (replay_count + 1)`, explicit allowlisted consumers with independent completion and current permissions, ordering per tenant/aggregate type and id/consumer, deterministic-error and exhaustion parking, audited replay retaining identity and attempt history, retention sweep deleting only completed deliveries/orphans, inverted-window retention guards, upgrade/restore preserving IDs and recovery state, framework versions unchanged with no new framework dependency. Production-readiness increments P1–P5 are authorized (P1 durable publication runtime: production schema V11+ on disposable databases only, forced RLS, producer/consumer protocol, dispatcher, lease/fencing, retry/park/replay/retention, production-code tests and guarded disposable qualification; P2 scheduler primitive, worker identity, command idempotency and observability; P3 COMMANDER and workflow runtime with remaining Level D ADRs; P4 production hardening prepare-without-deploying, Standard/PITR design and disposable validation of WAL archiving and point-in-time recovery; P5 Level D exit evidence, final review and release record). H09 stays excluded and deferred; no deployment, installation or production activation; main database `authority_pro` never opened and stays at V1; real-volume acceptance stays withheld until a real archive exists; Standard tier RPO/RTO remains conditional; five roots, single edge, permissions, audit, tenancy, RLS rules and manifest `0.1.0` unchanged; Level D exit evidence NOT MET. Documentation only: no code, schema, migration, worker, scheduler, container, database, secret or CI workflow change; backend count was 405 unit/architecture and 8 packaged integration tests at that date (now 483 earlier unit, architecture and contract tests and 8 packaged integration tests after the Control Center runtime bootstrap client lot; 446 after P3; 440 after P2; 420 after P1); local tool suite 413/413; local documentation validation 0 errors (138 documents, 1959 links, 13 diagrams). Remote verification: Foundation run 51581151348 at `4befe6a` passed all five jobs on 2026-12-24 (confirmed with `gh run watch --exit-status`).

**ADR-0006 spike executed — 2026-12-24 (test-scoped evidence only, no mechanism
selected):** on the owner instruction "go pour le spike ADR-0006 dans le cadre
fixé : base jetable authority_pro_ld_spike, code test-scope uniquement, puis
record de preuve daté", the bounded ADR-0006 spike tranche authorized on
2026-12-24 was executed as one isolated run (`f89ac7af-7edf-4f48-892b-7214af01c209`,
marker `ld-spike-f89ac7af-7edf-4f48-892b-7214af01c209`, 2026-12-24T09:14:37.588Z)
on the disposable database `authority_pro_ld_spike`, created and dropped by the
guarded tool `npm run spike:adr0006`; the main database `authority_pro` was
never opened and its fingerprint was verified unchanged at V1, other database
identities and the protected containers were verified unchanged. Recorded
versions: PostgreSQL 16.16, Spring Boot 4.1.4, Spring Modulith 2.1.3, Spring
JDBC 7.0.12, Flyway 12.4.0, Java 21.0.13+9-LTS. Results against the twelve
evidence rows of `docs/03-CORE/OUTBOX-DECISION-DOSSIER.md` §5: option 1 (Spring
Modulith 2.1.3 JDBC event registry with a spike-only `tenant_id`/RLS adapter)
PASS rows 1–5, 11, 12 and FAIL rows 6–10 (stock `event_publication` has no
`tenant_id`, RLS or scheduler metadata; no claim, lease, token or fencing; no
backoff, attempt cap, parked state or audited replay; no aggregate identity or
sequence; no `PARKED` state, inbox-retention guard or replay audit); option 2
(spike-owned explicit outbox) PASS all 12 rows. Evidence record:
`docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`, which lists
the retained test-only evidence (`com.authoritypro.spike` test classes,
spike-only migrations V11–V12 under `backend/src/test/resources/db/spike/`,
`tools/adr0006-spike.mjs` with its seven tool tests, one test-scope dependency
`spring-modulith-events-jdbc` 2.1.3 with the test-classpath hygiene recorded
in the evidence record §8, one script and tool-test entry in
`package.json`). ADR-0006 stays PROPOSED; no mechanism is selected; Level D
stays OPEN at entry gate only with exit evidence NOT MET; every later Level D
increment requires its own explicit owner go. Backend counts unchanged (405
unit, architecture and contract tests and 8 packaged integration tests; the
qualification is not default-discovered and needs spike environment
variables); local tool suite 413/413; local documentation validation 0 errors
(138 documents, 1959 links, 13 diagrams). No production code, migration,
manifest, container, secret or CI workflow change. Remote verification:
Foundation run 51569324070 at `6a958de` passed all five jobs on 2026-12-24
(confirmed with `gh run watch --exit-status`).

### L08 activation decisions — recorded 2026-12-08

Owner instruction: "enregistrer les décisions D1–D5, puis lancer L08 par un premier
incrément borné". These lines are the D1–D5 gates of the
[activation protocol](phase-3/02-L08-ACTIVATION-PROTOCOL.md); they authorize increment 1
only and nothing below implies L08 acceptance.

- **D1 — Activation, increment 1 only**: frozen inputs, preservation baseline,
  migrations on the retained disposable draft `authority_pro_l07_ui_test`, then the HTTP
  matrix for authentication, sessions (the eight protected routes), isolation,
  permissions, inventory reads and unauthorized access. No shared-container fault
  windows and no browser journeys in this increment.
- **D2 — Row 11**: event delivery is EXCLUDED from the bounded L08 claim as a named
  limitation (ABSENT, never PASS); no separate event slice is approved.
- **D3 — H09**: main/off-host recovery and RPO/RTO remain outside L08 under their own
  decisions; execution was deferred by the owner on 2026-12-12 and no acceptance
  follows.
- **D4 — Findings**: any blocking session/audit/security finding stops the increment;
  no retry into a green state.
- **D5 — Boundaries**: CI/E2E enablement, main migration, production/TLS and capacity
  remain separate approvals.

### L08 bounded acceptance — recorded 2026-12-11

Owner decision on the [decision dossier](phase-3/03-L08-DECISION-DOSSIER.md), asked
and answered on 2026-12-11: **option A — bounded acceptance with the named
limitations**; the absent login and self-service audit coverage (item 8) is a
**named exclusion**, not a scheduled implementation. Owner statements recorded
verbatim: "A — Acceptation bornée" and "Exclusion nommée".

Recorded effect: the bounded L08 claim built from the executed subchecks is
accepted together with every limitation of dossier §4, carried verbatim. No item
status changes — all fourteen items remain `NOT RUN` as full protocol items,
item 11 stays `ABSENT` under D2, item 13 is browser-level only, item 14 is the
reused-draft `PASS` with limits — and no full fourteen-item `PASS` is claimed.
This acceptance does not authorize CI/E2E enablement, main migration,
production/TLS, capacity or disaster recovery (D5 unchanged).

### L08 increment 1 phase B — executed 2026-12-09

Owner go on the documented command; executed on `authority_pro_l07_ui_test` with the
harness at revision `d46914e` and the unchanged phase A bundle. Result:
`L08_HTTP_CHECKS_COMPLETED acceptance=false` with 207 recorded subchecks (199 PASS,
8 named NOT RUN, 0 FAIL); every item stays NOT RUN and item 11 ABSENT. Preservation
green (`mainConnectionMade: false`, catalog unchanged), fixtures retired, session rows
retained as dead, backend stopped with the port free. Four harness defects surfaced by
the runs themselves were fixed and committed before the final pass: readiness accepted
only as the declared skeleton `OUT_OF_SERVICE` state (liveness is the launch gate), the
module digest required its `sha256:` prefix, the post-logout envelope pinned to
`AUTHENTICATION_REQUIRED`, and the quiet-target refusal counts only unexpired sessions.
Evidence: `tmp/l08-integrated/http-fc5c90be-4785-4ddc-9eab-0d16644005e7/` (ignored).
These subchecks close no protocol item.

### L08 increment 2 (items 9 and 8) — executed 2026-12-09

Prepared and unit tested first (282 tooling tests and `check:docs` green), then run on
an owner go at revision `52bb182` with the unchanged phase A bundle. Result:
`L08_HTTP_CHECKS_COMPLETED acceptance=false` with 224 recorded subchecks (213 PASS,
11 named NOT RUN, 0 FAIL) over 322 requests in 10 minutes. Item 9 passed seven checks
(validation envelopes, scope and auth-body refusals, 405/404 envelopes, a no-oracle
comparison between an existing ungranted tenant and an absent UUID, recovery), with
store/timeout outage left NOT RUN. Item 8 passed seven checks: each inventory and audit
refusal was admitted exactly once with `authorization_denied` and a NULL correlation id,
granted reads wrote nothing to families A/B/C, a temporary
`l08_audit_insert_fault` trigger made denials answer `503 INVENTORY_UNAVAILABLE` or
`503 AUDIT_UNAVAILABLE` without a record while grants still succeeded, and the same-run
drop restored admission; residue after the run is `schemas: 0, triggers: 0` and operator
revocation audit (CLI-only) and trace-id correlation stay NOT RUN. Preservation stayed
green (`mainConnectionMade: false`, catalog unchanged, three protected containers
identical), the dedicated container was never restarted, fixtures were disabled and
their sessions expired, the owned backend stopped with the port free, and the disposable
database and evidence were retained.
Evidence: `tmp/l08-integrated/http-5c680f40-0d38-40e3-838f-8d9dc9bbb7af/` (ignored).
These subchecks close no protocol item.

### L08 increment 3 (item 10 transactions) — prepared 2026-12-09

The harness was extended and unit tested only (287 tooling tests and `check:docs`
green); no database, container or runtime execution happened and no item status
changes. Prepared subchecks: an eligibility guard that refuses any preexisting
backdated audit row instead of purging it, three backdated run-owned fixtures (one per
audit family), the canonical retention purge/proof transaction reused from
`audit-retention.mjs`, a temporary deferred COMMIT-phase trigger
(`l08_commit_fault` / `l08_commit_insert_fault` on `audit.control_plane_records`)
proving that a fault raised in the commit phase rolls back every purge, and a recovery
run proving the deletions and the proof record commit together. The trigger is created
and dropped in the same run; trigger residue or leftover fixture rows refuse the next
launch, and pooled JDBC scope clearing remains the L05 qualification (NOT RUN here).
The execution command is unchanged and runs only after a specific owner go.

First execution attempt (2026-12-09, evidence `tmp/l08-integrated/http-dd942602-7de4-4a8c-8a02-428316694d4c`)
ended `L08_HTTP_REFUSED_OR_FAILED RUN_FAILED` after 61 checks (items 1, 12(a), 2, 5, 4,
7, 6, 9 and 8 complete, no item-10 check recorded). Root cause was a harness wiring
defect, not a product or database fault: the runner spread `retentionControls(...)` at
top level while the matrix destructures one `retention` object, so `retention.eligible`
threw `TypeError: Cannot read properties of undefined` and the uncoded message mapped
to `RUN_FAILED`. Fault-trigger residue was 0/0 and cleanup PASS (backend forced, port
free, 7 accounts retired); nothing was purged and no item changed. Fix at 2026-12-09:
the composition is extracted into `matrixOptions(...)` with retention controls nested
under the single `retention` key, a unit test pins that shape (no top-level leak), and
an uncoded failure now persists a sanitized `failureDetail` in `items.json`. 288
tooling tests green; the same gated command awaits a new owner go.

Execution succeeded at `27741c4` (2026-12-09, evidence
`tmp/l08-integrated/http-8eba908d-0123-4f1a-8fca-601b92cdcaac`): 233 checks, 221 PASS,
0 FAIL, 12 named NOT RUN. Item 10 produced 8 PASS subchecks: eligibility guard 0/0/0,
seed 1/1/1, the deferred COMMIT-phase trigger rejected the transaction with
`L08_FAULT_COMMIT` after every purge statement and left all three fixtures present,
no proof record and unchanged counts, the trigger was dropped with 0/0 residue, and
the recovery run deleted exactly 1/1/1 rows and wrote the `audit.retention.executed`
proof (record id = run id, `removedCount = 3`, `policyRevision = 1`, 90-day window),
then the surviving-fixture clear reported 0/0/0. Preservation held (catalog unchanged,
no main connection) and cleanup PASS (7 accounts, 7 sessions, backend forced, port
free). Pooled JDBC nested-scope clearing remains NOT RUN (L05). Full item 10 stays NOT
RUN: subchecks only, no item closes.

### L08 increment 4 (item 2 throttle threshold) — executed 2026-12-09

Tooling and unit tests prepared first (291 tooling tests and `check:docs` green). The
`auth-throttle-threshold` skip is replaced by real subchecks: five wrong-password
logins reach `LoginThrottle.MAX_FAILURES`, the sixth attempt carries the correct
password and must still return the `AUTHENTICATION_THROTTLED`/429 envelope, forged
forwarding headers must not move the source key, the single run-created
`identity.login_throttle` row is deleted by a guarded `throttleReset` (exactly one
loopback row at the limit, otherwise `THROTTLE_FIXTURE_MISSING`; preflight already
refuses preexisting rows), and a recovery login/logout proves the source unlocks.
Execution at `31f7a6e` (evidence
`tmp/l08-integrated/http-a7ac48a6-2f8b-4a54-a8b1-fa0de7e949ee`): 236 checks, 225 PASS,
0 FAIL, 11 named NOT RUN; item 2 now carries 11 PASS subchecks — threshold row
`127.0.0.1 / 5` with the 429 envelope, spoof attempt unchanged on the same row, guarded
reset removed exactly 1 row, recovery 204/204 with zero rows. Preservation and cleanup
PASS; residue 0/0. Recorded limit: the application never admits a `rate_limited`
family C record, so throttling asserts the envelope and durable counter only.
`auth-login-rotation` and `auth-store-outage` stay NOT RUN.

### L08 increment 5 (items 1 and 2 store-credential boot refusal) — executed 2026-12-09

Tooling and unit tests prepared first (292 tooling tests and `check:docs` green). The
HTTP sweep now ends by stopping its owned backend, checking the port is free, and
relaunching the same frozen jar with a decoy runtime credential. Boot-time runtime
verification eagerly opens a pooled connection, so the observed shape was a boot
refusal without a listener: the probe waited for process exit only (no HTTP) and
recorded item 1 `boot-store-credential-refused` with the exit code and port state.
The runner then relaunched with the normal credential, verified readiness and listener
ownership, and proved recovery with a login/logout pair recorded as item 2
`auth-store-outage-recovery`. The matrix no longer records an `auth-store-outage` skip;
the runner owns the backend lifecycle. Execution at `7f30bfb` (evidence
`tmp/l08-integrated/http-725a9f25-f488-4dcb-8fd9-38870e55bc5f`): 237 checks, 227 PASS,
0 FAIL, 10 named NOT RUN. The decoy relaunch exited by itself with code 2, no listener
and the port free; the normal relaunch answered login 204 then logout 204. Residue
0/0; preservation PASS (no main connection, catalog unchanged, dedicated container
identical, no restart); cleanup PASS (7 accounts and 7 sessions retired, backend
forced, port free). Limits: no mid-run store outage, and `auth-login-rotation` stays
NOT RUN; items remain NOT RUN (subchecks only).

### L08 increment 6 (item 1 negative bootstrap variants) — executed 2026-12-10

Tooling and unit tests prepared first (55 targeted tests, 293 total tooling tests and
`check:docs` green). Five refusal relaunches of the same frozen jar join the sweep:
forbidden `SPRING_` environment override, command-line argument, invalid mode, missing
database selection and the main database name. Each launch must leave by itself with
code 2, print the named refusal token on stderr, and leave port 8080 free (exit-only
probe, no HTTP); captured output stays in memory and only the token boolean is
recorded. The main-database variant supplies only the name — the guard refuses during
settings parsing before any connection is built. Two preflight refusals preceded the
successful run, neither executing anything: `MEMORY_GUARD_REFUSED` (free memory
oscillating around the 640 MiB floor; recovered to ~1 GiB) and
`CONTAINER_NOT_HEALTHY` (the dedicated container had exited on 2026-12-10T04:49 with
the Docker daemon, code 255; restarted with the same id, image and data). Execution at
`92dfb82` (evidence `tmp/l08-integrated/http-36e9c854-65b5-4d9f-865e-7a690141d8d0`):
242 checks, 232 PASS, 0 FAIL, 10 named NOT RUN; all five probes exited code 2 with
their token and a free port, item 1 now carries 7 PASS subchecks, and the increment 5
refusal/recovery pair re-ran PASS. Residue 0/0; preservation and cleanup PASS. Limits:
no mid-boot store failure injection; items remain NOT RUN (subchecks only).

### L08 increment 7 (items 3 and 12 session-store outage) — prepared 2026-12-10

Preparation only; no database or runtime execution. A real mid-run outage is injected
by revoking exactly the four privileges V4 granted the runtime role (`SELECT, INSERT,
UPDATE, DELETE` on `identity.spring_session` and `identity.spring_session_attributes`)
from the owner connection while the backend serves. All eight role/table/privilege
pairs are pre-read into `store-fault-residue.json` and a partial state refuses the run;
the revoke must be confirmed fully denied before probing and recorded
(`fixture-store-outage-applied`). Probes require fail-closed 503
`SESSION_STORE_UNAVAILABLE` on login (item 2), authenticated `/auth/me` (item 3), the
inventory envelope (item 9) and the admission boundary with the anonymous caller still
denied at the auth boundary (item 12). Restore is an unconditional verifying `GRANT`
in a `finally` (`fixture-store-outage-restored`, else `STORE_FAULT_RESTORE_FAILED`),
followed by 200/200 recovery on the reused jar. Limits: no timeout fault
(`error-timeout-outage` stays NOT RUN), no container change, no schema object, no main
connection; a deviation from the documented contract records FAIL rather than being
retried into green. Command unchanged:
`npm run l08:http -- run --database authority_pro_l07_ui_test --phase-a run-20261208T100218Z --confirm-disposable`.
Tooling at 59 targeted tests and 297 total tooling tests with `check:docs` green.

Execution 2026-12-10 at `7d5c463` (evidence
`tmp/l08-integrated/http-a34a84c8-c2dd-446e-918c-ea56363a409f`): 239 checks, 230 PASS,
8 NOT RUN, 1 FAIL — the outage was applied and restored, login and `/auth/me` both
answered 503 `SESSION_STORE_UNAVAILABLE`, but the inventory answered 403
`ACCESS_DENIED` (`error-store-outage-envelope`), contradicting the documented
fail-closed contract. Root cause: the store-failure translation covered only
`/api/v1/auth/`; on other protected routes the failure escaped and the `/error`
dispatch was refused by the closed boundary, masking the real 500. Cleanup and
preservation PASS (7 accounts, 8 sessions retired, backend forced, port free, no
residue, privileges restored); no automatic retry. A second execution at `c48b9d5`
reproduced the identical FAIL (evidence `http-ffd60441-1972-40aa-96e4-f3ea23e6bae2`):
the runner executes the phase-A frozen JAR (sha256 `909f174a…`), so the workspace fix
cannot appear until the artifact is re-frozen. Owner decision: fix production —
`SessionStoreFailureFilter` now translates store failures on every `/api/v1/` surface
with unit tests (6/6 local, CI green at `c48b9d5`); re-qualification required a
phase-A re-freeze. Owner go received: the JAR was rebuilt from `30b0a01`
(sha256 `41e73911…`, class inspected for the widened prefix), `ui:l07:prepare`
re-proved the draft (`state=reusable`, marker unchanged, 0 migrations, no main
connection), and `run-20261210T082943Z` re-froze the inputs with the unchanged
V1–V10/tool/pom/lock/wrapper hashes and the 2026-12-08 item-14 values carried forward
(explicit `refreeze` note, not re-earned). Re-execution evidence
`tmp/l08-integrated/http-4fc295d4-780a-4f21-90f4-3ced7f22f6f2`: 248 checks, 240 PASS,
8 NOT RUN, 0 FAIL — login, `/auth/me` and inventory answer 503
`SESSION_STORE_UNAVAILABLE`, the anonymous caller stays denied at the authentication
boundary (item 12), recovery 200/200, item 1 seven boot subchecks PASS, residue 0/0,
preservation and cleanup PASS. Items remain NOT RUN (subchecks only).

### L08 increment 8 (items 6 and 7 descriptor faults / catalogue unavailable) — prepared 2026-12-10

Preparation only; no database, container or runtime execution. Three run-owned copies
of the phase-A frozen JAR are built with the pinned JDK `jar` tool, each mutating the
same packaged `identity.json` descriptor: malformed JSON, removed `trust` declaration
and incompatible `kind`. Each copy boots with the normal runtime credential; login
must succeed, the authorized inventory must answer 503 `INVENTORY_UNAVAILABLE` from
the controller without `modules`, module ids or validator detail, and the anonymous
caller must stay denied (401 `AUTHENTICATION_REQUIRED`). After the three variants the
untouched frozen JAR is relaunched and the inventory payload hash must equal the
baseline captured right after the matrix. The frozen JAR hash is re-verified before
each launch and after the phase (`FROZEN_JAR_MUTATED` refuses); copies are deleted in
a `finally` and only hashes/observations remain in evidence. Checks added: item 6
`inventory-descriptor-fault-{malformed,missing,incompatible}`, item 7
`inventory-error-does-not-fabricate` and `inventory-catalogue-recovery`; the two former
matrix NOT RUN entries are removed. Limits: mutations only in run-owned copies, no
workspace artifact or main connection; any 200, fabricated payload, validator detail,
anonymous 200 or recovery hash drift records FAIL (no retry into green); item 9
timeout stays NOT RUN. Command unchanged:
`npm run l08:http -- run --database authority_pro_l07_ui_test --phase-a run-20261210T082943Z --confirm-disposable`.
Tooling at 62 targeted tests and 300 total tooling tests with `check:docs` green.

First execution attempt 2026-12-10 after the owner go (evidence
`tmp/l08-integrated/http-c3457a08-a833-491f-9daa-7abdb794f5b0`): the memory guard
passed, the full matrix, credential refusals and store-outage recovery ran (246
checks recorded, cleanup and preservation PASS), then the variant build refused with
`CATALOGUE_FAULT_TARGET_MISSING` — the harness targeted
`authority-pro/modules/identity.json`, but the fat JAR stores it under
`BOOT-INF/classes/`. No variant booted, no item 6/7 check was recorded, the frozen
JAR was untouched and the run cleaned up (7 accounts and 7 sessions retired, backend
already exited, port free). Fixed at `969c561` (entry
`BOOT-INF/classes/authority-pro/modules/identity.json`, extraction via the jar tool
working directory, build validated end to end, unit test pins the entry path);
re-execution awaited an explicit owner go.

Re-execution 2026-12-10 at `c924f14` (evidence
`tmp/l08-integrated/http-b98b904f-a130-4295-826f-18bc1bc1eb12`): **251 checks,
245 PASS, 6 named NOT RUN, 0 FAIL**, 482 requests, `acceptance=false`. All three
descriptor-fault variants booted and failed closed with 503 `INVENTORY_UNAVAILABLE`
(no module payload, no validator detail, anonymous 401); the aggregate
`inventory-error-does-not-fabricate` and `inventory-catalogue-recovery` PASS — the
untouched frozen JAR `41e73911…` restored a 200 payload identical to the pre-fault
baseline `d2bbfe1e…`. Cleanup and preservation PASS (7 accounts and 7 sessions
retired, backend forced, port free, catalog unchanged, main connection never made).
Items remain NOT RUN (subchecks only); full L08 was not approved at this point
(bounded acceptance recorded later on 2026-12-11, §5).

### L08 increment 9 (item 9 timeout) — prepared and executed 2026-12-10

Preparation only; no database, container or runtime execution at preparation time. A real JDBC statement
timeout is injected after the pre-fault baseline: the run-owned owner connection opens
a transaction and takes `LOCK TABLE access.role_permissions IN ACCESS EXCLUSIVE MODE`,
so the inventory authorization policy's catalogue read (`setQueryTimeout(5)`) blocks
server-side and fails closed to 503 `INVENTORY_UNAVAILABLE`
(`urn:authority-pro:problem:inventory-unavailable`, detail "The authorization service
is unavailable.") — never a hang, a 500 or a permissive read. Checks added: item 9
`error-timeout-outage` (exact status/code/type/detail, in-process `elapsedMs >= 3000`
proving a real wait, no tenant/company id and no `SQL|stack|57014|Timeout` text in the
body) and `error-timeout-recovery` (ROLLBACK releases the lock; the same session
answers 200 with a payload hash equal to the baseline). The former matrix NOT RUN entry
`error-timeout-outage` is removed. Limits: the lock lives only inside the run-owned
owner transaction on the disposable database and is always released by `ROLLBACK` (the
owner connection is closed in final cleanup); the 5 s timeout stays below the client's
10 s request bound and any transport failure records FAIL without retry; five extra
requests fit the unchanged 600 budget and 10-minute deadline. Global admission
saturation (item 12) stays excluded as budget-infeasible; item 13 browser and named
NOT RUN subchecks are unchanged. Command unchanged:
`npm run l08:http -- run --database authority_pro_l07_ui_test --phase-a run-20261210T082943Z --confirm-disposable`.
Tooling at 63 targeted tests and 301 total tooling tests with `check:docs` green.

Execution 2026-12-10 after the owner go at `4aa7b0f` (evidence
`tmp/l08-integrated/http-b3021391-b001-4b39-b5ea-23ad00c3cc13`): **252 checks,
247 PASS, 5 named NOT RUN, 0 FAIL**, 486 requests, `acceptance=false`. Item 9
`error-timeout-outage` PASS — the locked catalogue read hit the 5 s JDBC statement
timeout after 3040 ms and the boundary answered 503 `INVENTORY_UNAVAILABLE` (detail
"The authorization service is unavailable.") with no tenant/company id, SQL state,
stack or exception text in the body. `error-timeout-recovery` PASS after `ROLLBACK`
(200, payload hash `d2bbfe1e…` equal to baseline, frozen JAR `41e73911…` unchanged).
Cleanup and preservation PASS (7 accounts and 7 sessions retired, backend forced,
port free, containers and catalog unchanged, main connection never made). Remaining
named NOT RUN: `owned-backend-stop-report`, `auth-login-rotation`,
`audit-operator-revocation-record`, `audit-trace-correlation`,
`tx-pool-scope-clear-reuse`. Items remain NOT RUN (subchecks only); full L08 was
not approved at this point (bounded acceptance recorded later on 2026-12-11, §5).

### Item 12 global admission saturation — documented limit (2026-12-10)

Decision: global admission saturation is an intentional, named limit of the HTTP
sweep, not a pending execution. Item 12 already carries eight PASS subchecks
(anonymous session-route sweep, login CSRF requirement, missing-CSRF unsafe routes,
wrong methods, sanitized unknown paths, bounded denial burst ending with a 200 owner
read, no session state change, store-outage admission). A saturation flood would
consume the 600-request budget, starve the remaining checks and deny every probe
that follows, so the run could no longer distinguish saturation from an unrelated
outage. No command, no injection, no claim: the limit is stated in the plan
(`excluded`), the item 12 check limits and `items.json` limitations. Proving
saturation later would need a separate protocol with its own budget, isolated
instance and recovery criteria. Item 12 remains NOT RUN (subchecks only).

### L08 increment 10 (item 13 browser journeys) — prepared 2026-12-10, executed 2026-12-11

Preparation only; no database, container or browser execution at preparation
time. The whole item 13 runs through the extended T4 harness: `ui:l07:prepare`
adds a second company `UI company B` with the operator pinned as `TENANT_ADMIN`
on it (a role without `platform.inventory.read`) and three negative identities —
`l08-ui-disabled` (status disabled), `l08-ui-no-scope` (active, no membership)
and `l08-ui-inactive` (membership `active = false`) — that reuse the operator's
bcrypt hash copied in the same transaction, so no new secret or provisioning
path exists. The suite now demands exactly eleven `expected` journeys, zero
skipped/unexpected/flaky, unique titles and a 64-hex `dom-sha256` annotation per
journey, else the run refuses with `JOURNEYS_INCOMPLETE`,
`JOURNEYS_UNEXPECTED`, `JOURNEYS_SKIPPED` or `JOURNEYS_EVIDENCE_INVALID`.
Journeys: anonymous redirect, authenticated four-language journey, disabled
login refused generically, no membership, inactive membership, revoked session
refused on reload through the real `revoke-others` endpoint with CSRF, revoked
without CSRF header answered 403 `CSRF_REJECTED` with the browser session
intact, inventory outage surfaced with a recovering retry, empty audit state
without a table, role without inventory permission denied without any API
request, and delayed bootstrap keeping every choice disabled until the first
selection applies. Journey 2 selects the company by name. Journey evidence
(`tmp/l07-ui/journey-<runId>.json`) records `purpose: 'l08-item-13'` and the
title plus DOM digest of every journey. Limits: journeys 8 and 9 inject browser
route failures — a UI-contract proof, not a backend fault (backend faults are
proven by items 6, 7 and 9); the digests bind each journey to the document
observed in that run. Command sequence: `npm run ui:l07:prepare`,
`npm run ui:l07:run`, `npm run ui:l07:verify`. Tooling at 75 targeted harness
tests and 304 total tooling tests with `check:docs` green.

Execution 2026-12-11 under an explicit owner go (prepare evidence
`tmp/l07-ui/run-18dea852-5e02-4770-b923-6b232c859ed4.json`, journey evidence
`tmp/l07-ui/journey-9296eff8-6845-4753-935b-dec01f1626bb.json`). The dedicated
container was found exited; the guarded `environment:start` restarted it
(`ENVIRONMENT_STARTED`, protected containers unchanged) before any attempt to
seed. The first attempt never reached the harness (PostgreSQL check refused with
the container down). The seed then refused twice with
`FIXTURES_FAILED FIXTURE_SEED_FAILED refused`; instrumentation showed the new
fixtures declared their `actors` record inside the transaction block and read it
after that block — a `ReferenceError` only reachable once the seed actually
runs, since the increment had never been executed. The declaration was hoisted
to function scope and the failure path now carries the sanitised first line of
the underlying error. A later refusal, `ARTIFACT_STALE`, required rebuilding the
frontend dist (the 2026-12-04 build predated its sources). The first full suite
ran ten of eleven journeys: the revoked-session journey waited for `**/login`
while the application correctly redirected to `/login?returnUrl=%2Fapp%2Foverview`,
a query string that glob does not match; the wait now accepts the optional
query. The final run reported `L07_UI_JOURNEYS_OK journeys=11` — 11 expected, 0
skipped, 0 unexpected, 0 flaky in 17.3 s, every journey carrying its
`dom-sha256` annotation — and `ui:l07:verify` answered `L07_UI_VERIFY_OK` with
the marker and cluster unchanged. Item 13 PASS as a subcheck; the five named NOT
RUN subchecks (item 12's saturation limit stays documented) are unchanged; full
L08 was not approved at this point (bounded acceptance recorded later on
2026-12-11, §5).

## 6. Update rule

1. A change that alters a status above must edit this file in the same package and cite
   the command, date and revision that prove it.
2. No status may advance on a document claim alone; use the evidence levels of the
   [implementation evidence matrix](IMPLEMENTATION-EVIDENCE-MATRIX.md).
3. Contradictions are resolved here first, then propagated by links.

## Related documents

- [Pack inventory](../PACK-INVENTORY.md)
- [Implementation phases](../13-IMPLEMENTATION/IMPLEMENTATION-PHASES.md)
- [Validation gates](../13-IMPLEMENTATION/VALIDATION-GATES.md)
- [Open risks and unknowns](OPEN-RISKS-AND-UNKNOWNs.md)
- [Foundation 9.5 adapted plan](FOUNDATION-9.5-ADAPTED-PLAN.md)
