# ADR-0006 spike — dated evidence record (bounded Level D spike tranche)

**Evidence status:** EXECUTED 2026-12-24 — one bounded, isolated execution lot of
the ADR-0006 spike tranche authorized by the owner on 2026-12-24 (option A of
`docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md` §4; protocol
`docs/03-CORE/OUTBOX-DECISION-DOSSIER.md` §5). Run
`f89ac7af-7edf-4f48-892b-7214af01c209`, marker
`ld-spike-f89ac7af-7edf-4f48-892b-7214af01c209`, executed 2026-12-24T09:14:37.588Z.
Option 1 (Spring Modulith 2.1.3 JDBC event publication with a spike-only
adapter): PASS rows 1–5, 11, 12; FAIL rows 6–10. Option 2 (spike-owned explicit
outbox): PASS all 12 rows. This record selects no mechanism: ADR-0006 stays
PROPOSED, Level D stays OPEN at entry gate only ("OPEN — ADR-0006 spike
authorized"), the exit evidence stays NOT MET and every later Level D
increment requires its own explicit owner go.
**Decision status:** N/A — evidence record only. It takes no decision, selects
no mechanism and authorizes no production code, dependency, schema, migration,
worker, scheduler or operational default.
**Delivery status:** TEST-SCOPED AND SPIKE-ONLY. Spike classes under
`backend/src/test/java/com/authoritypro/spike/`, spike-only migrations V11–V12
under `backend/src/test/resources/db/spike/`, guarded tool
`tools/adr0006-spike.mjs` with `tools/adr0006-spike.test.mjs`,
`spring-modulith-events-jdbc` 2.1.3 in test scope only (with the build hygiene
described in §8) and one script plus tool-test entry in `package.json`; all
listed in §8. The disposable database
`authority_pro_ld_spike` was created and dropped by `npm run spike:adr0006`
only (state `absent` after the run, `databaseDropped: true`). Main database
`authority_pro` was never opened and its fingerprint was verified unchanged
(`mainDatabaseUnchanged: true`, still at V1); other database identities and the
protected containers were verified unchanged (`otherDatabasesUnchanged: true`,
`protectedContainersUnchanged: true`). No `backend/src/main` change, no V1–V10
change, no manifest change and no CI workflow change.
**Document validation status:** local documentation validation green after this
record was added (0 errors, 129 documents, 1691 links, 12 diagrams, 413 tool
tests). Remote verification: Foundation run 51569324070 at `6a958de` passed all
five jobs on 2026-12-24 (confirmed with `gh run watch --exit-status`).
**Dated follow-up — 2026-12-24 (option 2 selected):** the owner selected
option 2 (explicit transactional outbox) in
[`docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`](02-ADR-0006-DECISION-RECORD.md)
and decided the outbox/inbox contract §9 gates with production parameters
equal to the spike values; this record stays test-scoped evidence only (it is
not acceptance), the retained test-only evidence stays test-only, the main
database stays at V1 and H09 stays excluded and deferred.

## 1. Scope and fixed frame

The execution lot applied the authorized frame without deviation:

- **Code location:** test scope only — `com.authoritypro.spike` under
  `backend/src/test/java/` and spike-only fixtures under
  `backend/src/test/resources/db/spike/`; never `backend/src/main`. The five
  closed Modulith roots, the single `access -> audit::attempt-admission` edge,
  permissions, audit, tenancy, RLS rules, V1–V10 and manifest `0.1.0` are
  untouched.
- **Dependency:** option 1 uses `org.springframework.modulith:spring-modulith-events-jdbc:2.1.3`
  (`${spring-modulith.version}`) in test scope only (with the Surefire
  auto-configuration exclusion and transitive exclusion described in §8); the
  packaged artifact and the `PackagedSkeletonIT` forbidden-library guard are
  unchanged. Option 2 adds no framework dependency.
- **Database:** one disposable database `authority_pro_ld_spike` on the
  dedicated `authority-pro-postgres` container (`127.0.0.1:5434`, pinned
  PostgreSQL 16.16), created and dropped by the guarded tool only. Migrations
  V11–V12 are spike-only and live under `backend/src/test/resources/db/spike/`;
  the main database stays at V1 under the `MAIN_DATABASE_NOT_QUALIFIED` guard.
- **Scenario and topology:** the technical tenant-settings-change scenario
  only (`spike.tenant-settings.changed`, event version 1, aggregate type
  `tenant-setting`, payload `v1|aggregateId|sequence|value`), two independent
  consumers (`settings-projection`, `settings-audit`) with separate completion
  state, at least two concurrent workers, and the production-equivalent
  runtime role `authority_pro_runtime` (non-owner, `NOSUPERUSER NOBYPASSRLS`,
  no DDL, no delete/truncate grants, transaction-local tenant context set with
  `set_config('app.tenant_id', …, true)`).
- **Out of scope (unchanged):** final worker or scheduler technology,
  production defaults or budgets, command idempotency beyond the evidence,
  business events, HTTP endpoint, UI, release or deployment.

## 2. Execution environment and versions

Versions were read from the runtime and from the Maven artifacts inside the
reproducible qualification and asserted before the evidence lines were emitted
(dossier §5 row 11):

| Component | Version | Source |
|---|---|---|
| PostgreSQL | 16.16 | `server_version` on the dedicated container |
| Spring Boot | 4.1.4 | test classpath manifest |
| Spring Modulith events | 2.1.3 | test classpath manifest (option 1 use only) |
| Spring JDBC | 7.0.12 | test classpath manifest |
| Flyway | 12.4.0 | test classpath manifest |
| Java | 21.0.13+9-LTS | portable Temurin JDK, `java.version` |

The qualification also asserts the runtime role properties: not superuser,
`NOBYPASSRLS`, no create-db, no create-role, can login, not a member of
`authority_pro_owner`, no `CREATE` on schema `spike`, and DDL is refused. The
spike runtime connections carry spike-only `statement_timeout=5000`,
`lock_timeout=3000`, `row_security=on` and `search_path=pg_catalog,public`.
Migrations run through Flyway with the migrator identity (`SET ROLE
authority_pro_owner`) on the disposable database only.

## 3. Spike parameters (spike-only, never operational defaults)

| Parameter | Value | Note |
|---|---|---|
| `MAX_ATTEMPTS` | 8 | base attempt budget (outbox contract §6 starting value) |
| `INITIAL_DELAY` | 1 second | base of the exponential backoff |
| `DELAY_CAP` | 5 minutes | upper bound of the backoff delay |
| `DEFAULT_LEASE` | 30 seconds | tied to the handler deadline |
| `PUBLICATION_RETENTION` | 1 hour | completed publication/delivery sweep window |
| `INBOX_RETENTION` | 24 hours | must exceed `REPLAY_WINDOW` |
| `REPLAY_WINDOW` | 1 hour | deduplication window relied on after restore/replay |
| Replay budget | `MAX_ATTEMPTS × (replay_count + 1)` | 8 before any replay, 16 after one audited replay, 24 after two; never reset |

Option 2 enforces two retention guards and refuses inverted windows:
`INBOX_RETENTION` must be strictly greater than `REPLAY_WINDOW`
(`SPIKE_INBOX_RETENTION_NOT_BEYOND_REPLAY_WINDOW`) and `PUBLICATION_RETENTION`
must not outrun `INBOX_RETENTION`
(`SPIKE_PUBLICATION_RETENTION_OUTRUNS_INBOX`). The scheduler scan reads only a
minimal metadata table `spike.work_schedule(tenant_id, next_due_at)` with a
runtime `SELECT` policy `USING (true)`; every data table fails closed without
a tenant context.

## 4. Evidence matrix — option 1 (Spring Modulith 2.1.3 JDBC event registry)

Option 1 wires `JdbcEventPublicationAutoConfiguration` and
`EventPublicationAutoConfiguration` from `spring-modulith-events-jdbc` 2.1.3
against the disposable database with schema `spike`,
`schema-initialization.enabled=false` and `use-legacy-structure=false`; the
registry and its repository come from the framework, and fresh
`DefaultEventPublicationRegistry` instances represent restart. Because stock
`event_publication` has neither a tenant column nor RLS, the spike-only adapter
migration `V12__spike_option1_registry.sql` adds `tenant_id uuid NOT NULL
DEFAULT nullif(current_setting('app.tenant_id', true), '')::uuid` and forced
RLS policies on the framework table. This adapter surgery is test-scope only
and is itself a finding reported under row 6.

| Row | Check (dossier §5) | Verdict | Observed |
|---|---|---|---|
| 1 | Atomic production | PASS | `registry.store` joined the producer transaction: state, history and 2 listener publications rolled back together and committed together |
| 2 | Crash after producer commit | PASS | a fresh registry found 2 incomplete publications after the producer commit and completed both from durable rows; nothing was lost |
| 3 | Crash after consumer commit, lost ack | PASS | after consumer commit and lost ack the publication stayed incomplete; redelivery produced no second effect through the spike inbox (1 effect) and the publisher ack then completed |
| 4 | Consumer rollback | PASS | consumer rollback left no inbox receipt and no effect; the publication stayed incomplete and was redelivered to exactly one effect |
| 5 | Two independent consumers | PASS | `listener_id` rows keep separate completion state: completing the projection listener left the audit listener incomplete |
| 6 | Runtime role and tenant context | FAIL | runtime role is restricted and adapter RLS fails closed, but stock `event_publication` has no `tenant_id`, RLS or scheduler metadata; a global scan with no context sees nothing and startup replay needs external per-tenant enumeration or an unrestricted registry read |
| 7 | Concurrent claims, lease expiry, stale completion | FAIL | two workers observed the same incomplete publication and both delivered it (2 deliveries); no claim, lease, token or fencing exists; the second completion silently updated 0 rows |
| 8 | Retry, backoff, parking, replay | FAIL | `completion_attempts=1` and `FAILED` are durable, but resubmission exposes only `maxInFlight`/`batchSize`/`minAge`/`filter`: no backoff, jitter, attempt cap, parked/dead-letter state or audited replay |
| 9 | Per-aggregate order | FAIL | `event_publication` has no aggregate identity or sequence: sequence 2 was completed while sequence 1 of the same aggregate stayed incomplete |
| 10 | Retention, upgrade and restore | FAIL | completed-only deletion protected incomplete rows and the V11→V12 upgrade and restore kept IDs and `FAILED` state, but there is no `PARKED` state, no inbox-retention guard, no replay audit and no framework recovery state beyond rows; 2 events, 4 deliveries, 2 inbox receipts and 2 effects preserved across V11→V12 (leased token and parked state intact) |
| 11 | Compatibility | PASS | PostgreSQL 16.16; Spring Boot 4.1.4; Spring JDBC 7.0.12; Flyway 12.4.0; Java 21.0.13+9-LTS; Spring Modulith 2.1.3; versions asserted in the reproducible qualification |
| 12 | Two-tenant isolation and permissions | PASS | runtime role is non-super/no-bypass/no-DDL; tenant A and B publications stay isolated under the adapter tenant_id and forced RLS; a cross-tenant update affected 0 rows |

**Option 1 result:** does not satisfy the ADR-0006 spike gate on this evidence.
Rows 1–5 confirm the framework's transactional store, restart recovery from
durable rows, at-least-once redelivery behind an inbox, independent listener
completion state, and non-disclosure across tenants once a spike-only adapter
adds the tenant column and forced RLS. Rows 6–10 fail for framework-inherent
reasons: the stock table is global with no tenant column, RLS or scheduler
metadata; there is no claim, lease, token or fencing for concurrent workers and
stale completion silently affects 0 rows; retry is limited to resubmission
options with no backoff, attempt cap, parked state or audited replay; there is
no aggregate identity or sequence so per-aggregate ordering cannot be enforced;
and there is no `PARKED` state, no inbox-retention guard and no replay audit.

## 5. Evidence matrix — option 2 (spike-owned explicit outbox)

Option 2 is a spike-only explicit outbox: a publisher inserts `outbox_event`
and one `outbox_delivery` row per consumer in the producer transaction; workers
claim a per-tenant `work_schedule` row with `FOR UPDATE SKIP LOCKED`, then the
head-of-stream delivery with `FOR UPDATE OF d SKIP LOCKED`, holding a lease
token and expiry; completion and retry are conditional on the lease token;
failures use bounded exponential backoff with jitter capped at 5 minutes,
deterministic errors park immediately, transient exhaustion parks at the
attempt budget; replay is audited in `replay_audit`, raises the budget
without resetting attempts, and retains event identity and attempt history; a
sweep deletes only completed deliveries and orphans. Consumer effects are
applied with an inbox dedupe (`INSERT … ON CONFLICT DO NOTHING`) in the same
transaction as the effect.

| Row | Check (dossier §5) | Verdict | Observed |
|---|---|---|---|
| 1 | Atomic production | PASS | state, history, event, 2 consumer deliveries and schedule write rolled back together on a fault before commit and committed together otherwise |
| 2 | Crash after producer commit | PASS | after producer commit a fresh worker claimed and delivered the event to both consumers from durable state; nothing was lost |
| 3 | Crash after consumer commit, lost ack | PASS | consumer commit with lost ack left the lease to expire; the second claim deduplicated through the inbox (1 effect), completed, and the stale worker ack was refused |
| 4 | Consumer rollback | PASS | consumer rollback left inbox and effect absent together while the delivery stayed eligible; the next claim applied exactly one effect |
| 5 | Two independent consumers | PASS | two consumers keep separate completion state: audit parked and replayed independently while the projection stayed completed; each consumer applied one effect |
| 6 | Runtime role and tenant context | PASS | runtime role restricted; scheduler scan without context returned only minimal `tenant_id`/`next_due_at` metadata; data tables failed closed without context; per-tenant fresh transactions processed only the authorized tenant without bypass |
| 7 | Concurrent claims, lease expiry, stale completion | PASS | two concurrent claims produced exactly one winner; lease expiry reassigned with a new token and attempt 2; stale completion and retry were refused by the lease-token fence |
| 8 | Retry, backoff, parking, replay | PASS | deterministic error parked attempt 1 immediately; transient errors used bounded exponential backoff with jitter and parked at the 16-attempt replay budget (8 × (1 replay + 1)); audited replay retained event identity and attempt history and raised the budget without reset |
| 9 | Per-aggregate order | PASS | sequence 1 stayed head through lease, retry and re-claim before sequence 2; a parked head blocked only its own stream while another aggregate and another tenant proceeded; no global order |
| 10 | Retention, upgrade and restore | PASS | retention sweep deleted only completed deliveries/orphans (2) and kept pending and parked rows; retention guards refused inverted windows; V11→V12 upgrade and snapshot restore preserved IDs, parked state, inbox receipts and prevented duplicate effect inside the replay window; 2 events, 4 deliveries, 2 inbox receipts and 2 effects preserved across V11→V12 (leased token and parked state intact) |
| 11 | Compatibility | PASS | PostgreSQL 16.16; Spring Boot 4.1.4; Spring JDBC 7.0.12; Flyway 12.4.0; Java 21.0.13+9-LTS; Spring Modulith 2.1.3 (option 1 use only); versions asserted in the reproducible qualification |
| 12 | Two-tenant isolation and permissions | PASS | runtime role is non-super/no-bypass/no-DDL without delete/truncate grants; forced RLS blocked cross-tenant insert and update; both tenants processed independently with one effect each |

**Option 2 result:** satisfies all twelve rows of the dossier §5 matrix on
this evidence.

## 6. Upgrade, restore and retention evidence

The qualification runs one shared schema lifecycle before either option: Flyway
applies V11 on the disposable database, a fixture is seeded, Flyway then
migrates to V12 and validates, and the preserved state is checked once for both
options — 2 events, 4 deliveries, 2 inbox receipts and 2 effects survive the
V11→V12 upgrade, the leased token and the parked state stay intact, the Flyway
history holds 12 entries and `spike.event_publication` stays empty. Row 10
then exercises, per option, a retention sweep that deletes only completed
rows (and, for option 2, keeps pending and parked rows), the inverted-window
refusals (option 2) and a full snapshot/wipe/restore cycle performed by the
owner-only path (`NO FORCE`/`FORCE ROW LEVEL SECURITY` toggled only by
`authority_pro_owner`), verifying that event IDs, recovery state, inbox
receipts and effects are preserved and that no duplicate effect occurs inside
the replay window.

## 7. Guarded execution and isolation verification

`npm run spike:adr0006` (`tools/adr0006-spike.mjs`, Windows workstation only,
no arguments) is the only entry point used. Its guards are unit-tested by
`tools/adr0006-spike.test.mjs` (7 tests):

- a free-memory floor of 640 MiB (`MEMORY_GUARD_REFUSED`);
- database selection restricted to `authority_pro_ld_spike`
  (`DATABASE_SELECTION_INVALID`);
- target classification `absent` or `disposable` only — an existing database
  is dropped only if owned by `authority_pro_owner` and marked
  `ld-spike-<uuid>`; any other owner, marker, duplicate or missing marker is
  refused (`DATABASE_MARKER_INVALID`);
- before creating the database: memory guard, snapshot of the protected
  containers, main-database fingerprint and database identities (with an
  assertion that `authority_pro` exists and the portable JDK 21.0.13+9 is
  present);
- database creation with `ALLOW_CONNECTIONS false`, marker comment, public
  revoked, `CONNECT` granted only to the migrator and runtime roles, public
  schema owned by `authority_pro_owner`, then connections allowed;
- the qualification is spawned as `mvnw.cmd --batch-mode
  --no-transfer-progress --settings .mvn/settings.xml --global-settings
  .mvn/settings.xml -Dtest=Adr0006SpikeQualification test` in `backend/` with a
  sanitized environment, the spike JDBC URL and the runtime and migrator
  passwords passed only through `LD_SPIKE_*` environment variables (the
  passwords come from the verified local environment DPAPI store and are never
  printed; tool output is passed through `redactSecrets`);
- evidence parsing and validation: exactly 24 evidence lines (12 per option,
  no missing, duplicate or malformed row) and the six required version lines,
  with exact assertions on PostgreSQL 16.16, Spring Boot 4.1.4 and Spring
  Modulith 2.1.3;
- in `finally`: drop the database only after verifying owner and marker and
  terminating backends, then re-compare the protected-container snapshot; after
  that re-assert database identities (minus the spike database) and the
  main-database fingerprint;
- the evidence JSON is written to `tmp/ld-spike/run-<runId>.json` (local,
  ignored) with `mainDatabaseUnchanged`, `otherDatabasesUnchanged`,
  `protectedContainersUnchanged` and `databaseDropped` all `true`; the tool
  prints `LD_SPIKE_OK run=<runId> option1=[…] option2=[…]` and
  `LD_SPIKE_EVIDENCE tmp/ld-spike/run-<runId>.json`.

Observed run output:

```
LD_SPIKE_OK run=f89ac7af-7edf-4f48-892b-7214af01c209 option1=[1:PASS,2:PASS,3:PASS,4:PASS,5:PASS,6:FAIL,7:FAIL,8:FAIL,9:FAIL,10:FAIL,11:PASS,12:PASS] option2=[1:PASS,2:PASS,3:PASS,4:PASS,5:PASS,6:PASS,7:PASS,8:PASS,9:PASS,10:PASS,11:PASS,12:PASS]
LD_SPIKE_EVIDENCE tmp/ld-spike/run-f89ac7af-7edf-4f48-892b-7214af01c209.json
```

## 8. Retained test-only evidence

In line with the authorized frame, nothing is kept in production paths; the
following test-scoped and spike-only files are retained and explicitly listed
here because they are green:

- `backend/src/test/java/com/authoritypro/spike/Adr0006SpikeQualification.java`
  — the qualification: V11→V12 upgrade fixture and checks, option 1 rows
  1–12, option 2 rows 1–12, version and runtime-role assertions. Its name does
  not match the Surefire default includes, so the ordinary `mvn test` / CI
  backend run does not discover or execute it (backend counts stay 405
  unit/architecture/contract tests and 8 packaged integration tests); it is
  selected explicitly by `-Dtest=Adr0006SpikeQualification` and refuses to run
  without `LD_SPIKE_URL`, `LD_SPIKE_RUNTIME_PASSWORD` and
  `LD_SPIKE_MIGRATOR_PASSWORD`.
- `backend/src/test/java/com/authoritypro/spike/Option1Spike.java` — option 1
  wiring of Spring Modulith 2.1.3 JDBC event publication against the spike
  schema.
- `backend/src/test/java/com/authoritypro/spike/SpikeOutbox.java` — option 2
  spike-owned explicit outbox (claims, lease tokens, retry, park, replay,
  retention sweep, inbox).
- `backend/src/test/java/com/authoritypro/spike/SpikeEventSerializer.java` —
  `EventSerializer` for the spike event used by option 1.
- `backend/src/test/java/com/authoritypro/spike/SpikeDatabase.java` —
  spike-only datasource pools and tenant/owner helpers; refuses any URL other
  than `jdbc:postgresql://127.0.0.1:5434/authority_pro_ld_spike`.
- `backend/src/test/java/com/authoritypro/spike/SpikeSettingsChangedEvent.java`
  — technical tenant-settings-change event record and wire format.
- `backend/src/test/resources/db/spike/V11__spike_scenario_and_outbox.sql` —
  spike-only schema `spike`: scenario tables, option 2 outbox tables, inbox,
  effects, replay audit, work schedule, forced RLS and grants.
- `backend/src/test/resources/db/spike/V12__spike_option1_registry.sql` —
  spike-only `spike.event_publication` with adapter `tenant_id`, forced RLS
  and snapshot tables.
- `tools/adr0006-spike.mjs` — guarded spike execution and evidence tool.
- `tools/adr0006-spike.test.mjs` — 7 tool tests (database selection, target
  classification, memory guard, output parsing, evidence validation accept and
  refuse, secret redaction).
- `backend/pom.xml` — one test-scope dependency:
  `org.springframework.modulith:spring-modulith-events-jdbc:${spring-modulith.version}`
  (2.1.3), with two build-hygiene settings added after the recorded run when
  local `npm run check:backend` revealed that the jar registers three Spring
  Boot auto-configurations and pulls `spring-boot-jdbc` transitively, which
  activated them (and Boot's `DataSourceAutoConfiguration`) in the existing
  Spring Boot test contexts: the dependency excludes the unused transitive
  `org.springframework.boot:spring-boot-jdbc`, and the Surefire configuration
  passes `spring.autoconfigure.exclude` with
  `org.springframework.modulith.events.jdbc.JdbcEventPublicationAutoConfiguration`,
  `org.springframework.modulith.events.config.EventPublicationAutoConfiguration`
  and
  `org.springframework.modulith.events.config.EventExternalizationAutoConfiguration`.
  The spike classes reference none of these Boot jdbc classes and option 1
  registers the Modulith auto-configurations explicitly on a plain
  `AnnotationConfigApplicationContext`, so the recorded run's subjects and
  verdicts are unchanged; after this hygiene, local `npm run check:backend` is
  green with 405 unit/architecture/contract tests and 8 packaged integration
  tests.
  **Dated note — 2026-12-24:** the exclusion was added after the recorded run
  `f89ac7af-7edf-4f48-892b-7214af01c209`; it changes only the Surefire test
  classpath hygiene and does not alter the spike subjects, parameters or
  verdicts recorded in §4–§6.
- `package.json` — script `spike:adr0006` and `tools/adr0006-spike.test.mjs`
  appended to the `test` script list (406 → 413 tool tests).

No other file is kept: no `backend/src/main` file, no V1–V10 migration, no
manifest, no workflow, no container, no database and no secret. The retained
files are test-scoped only; the packaged artifact and the
`PackagedSkeletonIT` forbidden-library guard are unchanged.

## 9. Reproduction

From the repository root on the Windows workstation, with the verified local
environment (DPAPI credentials) and the portable JDK 21.0.13+9 present:

```bash
npm ci --ignore-scripts
npm run environment:verify
npm run spike:adr0006
npm run environment:verify
npm test
npm run check:docs
```

The tool refuses to run below 640 MiB free memory, drops only an owned,
marked `authority_pro_ld_spike` database, creates it fresh, runs the
qualification, drops it again and re-verifies the main database fingerprint,
the other databases and the protected containers. The qualification alone can
be rerun against an existing `authority_pro_ld_spike` database with the
`LD_SPIKE_URL`, `LD_SPIKE_RUNTIME_PASSWORD` and `LD_SPIKE_MIGRATOR_PASSWORD`
environment variables and `mvnw -Dtest=Adr0006SpikeQualification test` in
`backend/`.

## 10. Limits and recommendation input (no selection)

- **No mechanism is selected.** ADR-0006 stays PROPOSED and the selection
  requires a separate dated ADR-0006 decision record approved by the owner.
- **No production default.** The spike parameters of §3 are evidence inputs
  only; retry thresholds, lease/deadline budgets and retention/replay windows
  remain separately gated by the outbox contract §9.
- **No production path, no CI change.** The spike code, migrations and tooling
  are test-scoped only; the five-job CI workflow is unchanged and its backend
  job does not run the qualification (no spike environment is configured in
  CI). Validation of this record is local for the spike execution itself; the
  record commit is verified by remote CI and recorded in the status documents.
- **Evidence scope.** One isolated disposable run on one workstation, one
  scenario, two consumers and at least two workers; it is not a load,
  performance, production-like or operational drill and confers no acceptance.
- **Input for the later selection decision.** On this dated evidence, option
  2 (explicit outbox) satisfies all twelve rows of the dossier §5 matrix,
  while option 1 (Spring Modulith 2.1.3 JDBC registry) fails rows 6–10 and
  needs a spike-only adapter to add `tenant_id` and forced RLS even for the
  rows it passes. This record states the observed results only; choosing
  option 2 (or any other mechanism) is a separate owner decision.
- **Named limits unchanged:** Level A closed at bounded-closure level with its
  limits, Level C exit with its ten named limits, main database at V1,
  `MAIN_DATABASE_NOT_QUALIFIED` guard, L08 D2 event delivery ABSENT, no
  durable worker, scheduler or business event, no release or deployment.

## Related documents

- [ADR-0006 decision record 2026-12-24](02-ADR-0006-DECISION-RECORD.md)
- [Level D entry decision brief](00-LEVEL-D-ENTRY-DECISION-BRIEF.md)
- [ADR-0006 durable publication](../adr/ADR-0006-outbox.md)
- [ADR-0031 COMMANDER runtime durable publication](../adr/ADR-0031-commander-runtime-durable-publication.md)
- [Outbox decision dossier](../03-CORE/OUTBOX-DECISION-DOSSIER.md)
- [Outbox, inbox and idempotency contract](../03-CORE/OUTBOX-INBOX-IDEMPOTENCY.md)
- [Decision management](../00-GOVERNANCE/DECISION-MANAGEMENT.md)
- [Current state](../15-FOUNDATION-9.5/CURRENT-STATE.md)
- [Implementation evidence matrix](../15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md)
