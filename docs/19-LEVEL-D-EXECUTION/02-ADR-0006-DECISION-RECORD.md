# ADR-0006 — durable publication mechanism decision record (owner decision, 2026-12-24)

**Decision status:** OWNER DECISION RECORDED 2026-12-24 — ADR-0006 option 2
(Explicit transactional outbox with a polling dispatcher, owned by Runtime) is
selected as the single durable internal event publication mechanism, and the
owner gates of §9 of the outbox/inbox contract are decided for production with
the spike values. Recorded under the owner instruction "fait tt apart le H09
pour passer a la production proproment" and four owner answers: option 2
outbox explicite; paramètres de production = valeurs du spike; préparer sans
déployer; Standard/PITR maintenant, volumes réels reportés. This record is the
separate dated ADR-0006 decision record required after the spike; the
2026-12-22 option C deferral and the 2026-12-24 "no mechanism selected" state
are superseded for the selection only. H09 stays excluded and deferred.
**Delivery status:** DOCUMENTATION ONLY at creation. This record adds no code, schema,
migration, dependency, worker, scheduler, service identity, container,
database action, secret, deployment, installation or CI change. The
production-readiness programme is authorized to proceed in bounded increments
(§5); the main database stays at V1; no production deployment or installation
is authorized or performed by this record. Implementation follow-up: increments
P1 and P2 have since landed locally on disposable-database scope and are
recorded in §8 and §9 below (both remotely qualified on disposable databases);
increment P3 has landed locally and been remotely qualified on disposable databases in §10 (CI run `51643442784` at `c934dfc`);
increment P4 has landed locally as prepared deployment templates, a production
hardening runbook and a disposable Standard/PITR validation in §11 (not
deployed, not activated); increment P5 records the bounded Level D exit
evidence, final audit and release record in §12 (not a production release or
deployment); the initial statement describes this record's own delivery only.
**Document validation status:** local documentation validation reported 0
errors after this record was added (131 documents, 1754 links, 12
diagrams, 428 tool tests). Remote verification: Foundation run `51658848129` at
`d774f82` passed all five jobs on 2026-12-24 (confirmed with `gh run watch
--exit-status`), qualifying the P5 documentation revision; Foundation run
`51657387481` at `7ff5c2e` passed all five jobs on 2026-12-24, qualifying P4
assets and remote PITR after the pinned Temurin fallback.

## 1. Owner instruction and recorded answers

Owner instruction, 2026-12-24: "fait tt apart le H09 pour passer a la
production proproment" (do everything except H09 to move to production
properly).

The owner then answered four framing questions for the programme:

| Question | Owner answer |
|---|---|
| ADR-0006 durability mechanism | "Option 2 — outbox explicite (Recommended)" |
| Production parameters | "Valeurs du spike (Recommended)" |
| Deployment extent | "Préparer sans déployer (Recommended)" |
| Real-volume acceptance and Standard/PITR | "Standard/PITR maintenant, volumes réels reportés (Recommended)" |

Fixed exclusions carried unchanged: H09 (off-site host-loss recovery drill and
the BKP-01 production signing key) is excluded from the programme and stays
deferred under the closure decision brief D1; the main database `authority_pro`
is never opened, migrated or touched by this record and stays at V1; no real
deployment or installation on any server is authorized ("préparer sans
déployer"); no other project container or database is touched; no secret is
materialized or printed.

## 2. Selected mechanism — ADR-0006 option 2

Evidence basis: the bounded ADR-0006 spike executed 2026-12-24 as one isolated
run (`f89ac7af-7edf-4f48-892b-7214af01c209`, marker
`ld-spike-f89ac7af-7edf-4f48-892b-7214af01c209`) on the disposable database
`authority_pro_ld_spike`, recorded in
[the spike evidence record](01-ADR-0006-SPIKE-EVIDENCE-RECORD.md). Option 1
(Spring Modulith 2.1.3 JDBC event publication registry with a spike-only
`tenant_id`/RLS adapter) passed rows 1–5, 11 and 12 and failed rows 6–10
(stock global `event_publication` without tenant column, RLS or scheduler
metadata; no claim, lease, token or fencing; no backoff, attempt cap, parked
state or audited replay; no aggregate identity or sequence; no `PARKED` state,
inbox-retention guard or replay audit). Option 2 (explicit transactional
outbox owned by the application) passed all twelve rows of the dossier §5
matrix, with no framework dependency.

Owner decision: **option 2** is accepted. This is the single durable
publication mechanism. Consequences:

- Runtime owns the outbox publication log, per-consumer delivery state, the
  per-tenant work schedule, the dispatcher/worker claim protocol, retention,
  park and audited replay, as defined by ADR-0031 and the outbox contract.
- A Spring Modulith durable event publication registry is not used on any
  production event path; a custom outbox and a framework registry are never
  run together for one event path. The test-scope spike evidence
  (`com.authoritypro.spike`, spike-only V11–V12 migrations under
  `backend/src/test/resources/db/spike/`, `spring-modulith-events-jdbc` 2.1.3
  in test scope only with its build hygiene) stays test-only historical
  evidence; the packaged-artifact forbidden-library guard (`PackagedSkeletonIT`)
  remains unchanged.
- The consumer inbox is a deduplication receipt protecting local database
  effects in the same transaction; it is not a second producer durability
  store.
- Delivery remains **at least once**; inbox deduplication makes a defined
  transactional database effect occur once within its retained deduplication
  scope. No exactly-once transport or external-effect guarantee is claimed.
- [ADR-0006](../adr/ADR-0006-outbox.md) becomes **ACCEPTED (option 2)**
  by this dated owner decision record; the implementation status stays NOT
  IMPLEMENTED until the code and migrations of increment P1 land.

## 3. Production parameters approved

The owner selected the spike values as the production baseline:

| Parameter | Value |
|---|---|
| Maximum attempts per budget | 8 |
| Initial retry delay | 1 s |
| Retry delay cap | 5 min |
| Backoff | Bounded exponential backoff with jitter |
| Lease | 30 s, tied to the handler deadline |
| Publication retention | 1 h |
| Inbox retention | 24 h |
| Replay window | 1 h |
| Replay budget | `MAX_ATTEMPTS × (replay_count + 1)` (8, then 16, 24, …) |

Rules attached to the values: a deterministic contract error parks immediately;
transient failure exhaustion parks at the current attempt budget; a parked
delivery retains event identity and attempt history; replay is an authorized,
audited action that raises the budget without resetting attempts; the retention
sweep deletes only completed deliveries and orphans, never pending or parked
deliveries; the retention guards refuse inverted windows (inbox retention must
stay strictly greater than the replay window; publication retention must not
outrun inbox retention). Backup and restore preserve event IDs, recovery state
and inbox receipts.

These are production baseline settings approved by the owner; load and
real-volume sizing stays subject to the withheld real-volume acceptance (§6)
and may be tuned only by a later dated decision.

## 4. Owner gates of outbox/inbox contract §9 — decided

| Gate | Decision (2026-12-24) |
|---|---|
| Durability ADR | ADR-0006 ACCEPTED, option 2 explicit transactional outbox; one mechanism, no competing producer log; consumer inbox as dedupe receipt only |
| Framework versions | Unchanged pinned stack: PostgreSQL 16.16, Spring Boot 4.1.4, Spring JDBC 7.0.12, Flyway 12.4.0, Java 21.0.13+9-LTS; Spring Modulith API 2.1.3 stays as the existing modular architecture, not as a durable publication registry; the selected mechanism adds no framework dependency |
| Service/scheduler authority | Non-owner, non-superuser, `NOBYPASSRLS` `authority_pro_runtime` role processes one authorized tenant per fresh transaction; the scheduler enumerates only minimal approved work-scheduling metadata (`tenant_id`, `next_due_at`) through the tenant-safe work schedule; no `app.platform_scope`, no owner or global payload scan; the worker technology and concrete worker identity are decided in increment P2, the §9 gate stays open until then |
| Consumer authorization | Explicit allowlisted consumer identity bound to its event contract/version; deliveries exist only for registered consumers; each consumer runs under its own current tenant scope and permissions, never under historical actor rights; it validates schema, tenant, destination and aggregate identity before installing database context; independent per-consumer completion; runtime self-registration is not allowed; adding a consumer needs an approved change with explicit starting-position/replay policy |
| Per-stream ordering | Per tenant, aggregate type/id and consumer, using a monotonic aggregate sequence assigned in the producer transaction; a later sequence never overtakes an unresolved earlier delivery; a parked head blocks only its own stream; no global order across aggregates, tenants or consumers |
| Lease/deadline budgets | 30 s lease matching the handler deadline; one active lease token per delivery; conditional completion/retry on the token (fencing) so a stale worker cannot acknowledge reclaimed work; expiry makes pending work recoverable; claim transactions stay short and hold no lock during slow work; lease renewal/fencing is required for any handler that may exceed the lease |
| Retry thresholds | 8 attempts, 1 s initial delay, 5 min cap, bounded exponential backoff with jitter; deterministic errors park immediately; exhausted deliveries park durably; audited replay raises the budget without resetting attempt history; no indefinite silent retry |
| Retention/replay windows | Publication retention 1 h, inbox retention 24 h, replay window 1 h; guards refuse inverted windows; sweep deletes only completed deliveries/orphans; upgrade and restore preserve IDs and recovery state; inbox dedupe covers the full allowed replay and restore redelivery window |
| Implementation increment | The production-readiness programme increments of §5 are authorized (H09 excluded); increment P1 (durable publication runtime) starts next; the main database stays at V1 and any database execution happens only on disposable, guarded databases until a separate X-01 reopening decision |

Remaining §9 acceptance items are unchanged and must be met by increment P1
evidence before any capability claim: reproducible crash/race tests on the
production code, complete role/table/policy design, bounded retry/retention
proven on the production schema, safe operational recovery, fair scheduling,
truthful at-least-once documentation, and no competing producer log.

## 5. Authorized programme increments (H09 excluded)

The production-readiness programme is authorized in bounded increments, each
with its own dated execution record, local verification, commit, push and
confirmed remote CI:

- **P1 — durable publication runtime:** production schema migration V11+ on
  disposable databases only (publication, per-consumer delivery, inbox receipt,
  replay audit, per-tenant work schedule), non-null tenant keys, forced RLS,
  least-privilege runtime grants; producer API committing state, audit and
  publication intent in one transaction; consumer inbox API committing receipt
  and effects in one transaction; dispatcher with head-of-stream claiming,
  lease/token fencing, backoff/jitter, parking, audited replay and retention
  sweep with guards; tests covering the spike matrix on production code
  (failure injection across commit boundaries, crash recovery, duplicate-effect
  prevention, exactly-one-producer architecture test, concurrent claims, stale
  completion, ordering, tenant isolation, permissions, audit correlation) and a
  guarded disposable-database qualification.
- **P2 — scheduler primitive, worker identity, command idempotency and
  observability:** per-tenant scheduler contract and misfire policy decision,
  worker/service identity, bounded command idempotency primitive (§7 of the
  contract), metrics/alert coverage for pending age, lag, parked count, lease
  reclaim and duplicate hits.
- **P3 — COMMANDER and workflow runtime:** the remaining Level D design
  decisions and implementation under ADR-0031 (workflow ownership, versioning,
  persistence, controlled orchestration, suspend/resume, compensation,
  simulation, monitoring, recovery), built on the selected outbox and inbox.
- **P4 — production hardening (prepare without deploying):** production
  profile, TLS/reverse-proxy configuration, secret handling, backup/restore
  operation and deployment gates/runbooks; Standard/PITR design and disposable
  database validation of WAL archiving and point-in-time recovery; no real
  deployment, installation or production activation.
- **P5 — Level D exit evidence and final review:** exit evidence against the
  Level D criteria, final audit, green remote CI and release record. Exit
  evidence stays NOT MET until P5 is recorded.

No increment changes the five Modulith roots, the single approved
`access -> audit::attempt-admission` edge, the permission catalogue, audit
guarantees, tenant isolation, manifest `0.1.0` or the packaged forbidden-library
guard.

## 6. Recorded limits of this decision

- **H09 excluded:** the off-site host-loss recovery drill, production signing
  key and full disaster-recovery rehearsal stay deferred and required before
  any production opening; this record neither executes nor waives H09.
- **Prepare without deploying:** deployment remains NOT APPROVED, NOT
  IMPLEMENTED and NOT VERIFIED; no server, production environment or main
  database is touched.
- **Standard/PITR:** the Standard/PITR design and its disposable-database
  validation are authorized now; real-volume acceptance (archive age, restore
  time and signature checks against a real operational archive) stays withheld
  until a real archive exists, as recorded in the closure decision brief D2;
  the Standard tier RPO/RTO stays conditional under ADR-0016.
- **Not acceptance:** the spike evidence does not become acceptance by this
  record; acceptance requires the P1 production-code tests and qualification.
- **Main database:** stays at V1 under ADR-0015 and the
  `MAIN_DATABASE_NOT_QUALIFIED` guard; reopening requires the five recorded
  preconditions and a separate owner decision.
- **Foundation remains bounded:** "production-ready preparation" is not a
  production opening; Level D exit evidence stays NOT MET and the named limits
  of Levels A–C stay unchanged.

## 7. Records updated by this decision

ADR-0006 becomes ACCEPTED (option 2); the outbox/inbox contract and the
decision dossier record the mechanism and §9 gates; ADR-0031 §11 records the
mechanism as resolved with worker technology, state store schema and misfire
policy still open; the decision register, the blueprint §23 and product rows,
the capability and ownership matrices, the Level D entry brief, the spike
evidence record, `README.md`, `docs/README.md`,
`docs/15-FOUNDATION-9.5/CURRENT-STATE.md` and
`docs/15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md` carry dated updates.

## 8. P1 implementation record — 2026-12-24 (local evidence; remote disposable qualification passed)

Increment P1 is implemented in the repository on disposable-database scope. The
production migration `V11__runtime_durable_publication.sql` creates the
owner-owned `runtime` schema with five forced-RLS tables (`outbox_event`,
`outbox_delivery`, `inbox`, `replay_audit`, `work_schedule`), tenant policies, one
`scheduler_metadata_read` policy on `work_schedule` only, and least-privilege
grants for the non-owner `authority_pro_runtime` role. Production code under
`com.authoritypro.platform.runtime` implements the framework-free outbox domain
contract, explicit allowlisted consumer registry, transactional publisher,
transactional consumer inbox and token-fenced JDBC dispatcher with head-of-stream
ordering, bounded jittered backoff, deterministic and exhausted-lease parking,
active-membership audited replay, and strict-cutoff retention sweep. No framework
registry runs on a production event path; the five Modulith roots, the single
`access -> audit::attempt-admission` edge, permission catalogue, audit guarantees,
tenant isolation, manifest `0.1.0` and the packaged forbidden-library guard are
unchanged.

Local verification on 2026-12-24 with sanitized environment: `npm run
check:backend` clean verify BUILD SUCCESS with 420 unit/architecture/contract tests
(15 new: `OutboxArchitectureTest` 2, `OutboxDomainTest` 5,
`OutboxJdbcContractTest` 8) and 8 packaged integration tests, Spotless clean and
JaCoCo thresholds met. Guarded `OutboxQualification` (12 tests) and the updated
`CiMigrationQualification` (V1–V11) run in the CI migrations job against a
disposable database with generated least-privilege logins. Remote qualification
passed on 2026-12-24 in Foundation CI run `51605181175` at commit `c06d1cd`: all
five jobs green, with the migrations job applying and validating V1–V11 and then
passing the 12-test `OutboxQualification` on disposable `authority_pro_ci`. The
first P1 run `51604289681` at `3ba8388` failed because the V11 payload check
evaluated `chr(0)` (`null character not permitted`); `c06d1cd` removed that
expression because PostgreSQL text cannot contain NUL. Local qualification was
not executed against the shared workstation cluster to avoid touching shared
roles or the main database. `LocalDatabase` recognizes V11 and verifies the
runtime schema on the L06/L07/copy profiles; main `authority_pro` stays at V1 and
was never opened.
H09 stays excluded and deferred; P2–P5 are not started; no deployment or
installation occurs; real-volume acceptance stays withheld; Level D exit evidence
stays NOT MET. No new document; local documentation validation 0 errors
(130 documents, 1724 links, 12 diagrams); tool suite 413/413.

## 9. P2 implementation record — 2026-12-24 (local and remote disposable-database evidence)

Increment P2 implements the Runtime control-plane primitives authorized in §5.
`V12__runtime_command_idempotency.sql` creates owner-owned
`runtime.command_idempotency` with forced RLS, the `tenant_scope` policy and
least-privilege `SELECT/INSERT/UPDATE/DELETE` to `authority_pro_runtime`; the
primary key is `(tenant_id, actor_id, command_contract, idempotency_key)` with
constraints for scope, positive version, canonical SHA-256 fingerprint,
lifecycle status and retention plus an expiry index. Only the fingerprint,
opaque result reference/revision and lifecycle metadata are stored, never
request or response bodies. `JdbcCommandIdempotency` runs one fresh tenant
transaction with RLS context, calls `CommandAuthorization` before every lookup
and replay, claims the key atomically, applies effects, critical audit and
publication with the minimal committed result in one transaction, replays equal
requests, returns `IDEMPOTENCY_CONFLICT` for same-key differing version, scope
or fingerprint, fails closed as `IDEMPOTENCY_RESULT_UNAVAILABLE` for missing or
in-progress records, releases the claim on rollback and deletes expired keys
lazily under 24 h retention (expired keys are no longer detectable).
`JdbcRuntimeScheduler` is the single primitive and sole reader/writer of
`runtime.work_schedule`: metadata-only due-tenant scanning without
`app.platform_scope`, per-tenant `FOR UPDATE SKIP LOCKED`, publication upsert
and budget/replay/blocked-head-aware refresh. `WorkerIdentity` binds the
technical scheduler actor `00000000-0000-4000-8000-000000000001` with configured
worker id (`authority.runtime.worker-id`, default `authority-pro-local`), and
`SchedulerPolicy.PRODUCTION` fixes the 1 s tick and
`COALESCE_RUN_ONCE_ON_RECOVERY` misfire policy. `RuntimeMetrics` registers 7
counters and 5 gauges with bounded `consumer`/`contract` labels and a `none`
sentinel only, aggregates per-tenant snapshots and never uses tenant IDs or
payloads as labels; ten runtime alert rules bring the Prometheus rule set to
sixteen, and `HttpBoundaryTest` confirms every referenced family in the loopback
scrape. No new Modulith root, export, HTTP endpoint, permission, manifest field
or dependency is added; `OutboxArchitectureTest` pins one scheduler primitive
and one idempotency implementation.

Local verification on 2026-12-24 with sanitized environment: `npm run
check:backend` clean verify BUILD SUCCESS with 440 unit/architecture/contract
tests (20 new P2 tests: `CommandIdempotencyDomainTest` 6, `RuntimeMetricsTest`
3, `RuntimeP2JdbcContractTest` 10 and one new test in `OutboxArchitectureTest`)
and 8 packaged integration tests, Spotless clean and JaCoCo thresholds met;
`HttpBoundaryTest` passes 52/52 including runtime alert-family scrape checks.
Guarded `OutboxQualification` is extended to 16 tests (4 new P2 cases covering
scoped replay/conflict/revocation, concurrent equal requests and rollback
release, expiry/tenant/actor isolation/constraints, and misfire/reclaim/stale
completion/duplicate/gauge metrics), and `CiMigrationQualification` now validates
V1–V12; both passed in the CI migrations job on disposable `authority_pro_ci`
in Foundation CI run `51622161106` at commit `bba6878` on 2026-12-24 (all five
jobs passed). The first P2 run `51620424987` at `b9f44ea` failed only in the
fixture `OutboxQualification.commandIdempotencyExpiresKeysAndIsolatesTenantsAndActors`
on a duplicate `command_effects_pkey` when re-executing an expired key, fixed
by an upsert in `62bf480`; the second run `51621403220` at `62bf480` failed
only on the fixture role's missing `UPDATE` privilege for `ON CONFLICT DO
UPDATE`, fixed by granting `UPDATE` in `bba6878`. Documentation follow-up
records the remote evidence. Local
qualification was not executed against the shared workstation cluster; main
`authority_pro` stays at V1 and was never opened. H09 stays excluded and
deferred; P4–P5 are not started; no deployment or installation occurs;
real-volume acceptance stays withheld; Level D exit evidence stays NOT MET.

## 10. P3 implementation record — 2026-12-24 (local and remote disposable-database evidence)

Increment P3 implements the Runtime-root durable workflow runtime authorized in
§5 on the selected option 2 outbox/inbox and single scheduler, recording the
remaining Level D design decisions in production code. `V13__runtime_workflow_runtime.sql`
creates six owner-owned forced-RLS workflow tables (`workflow_definition`,
`workflow_definition_step`, `workflow_instance`, `workflow_history`,
`workflow_compensation`, `workflow_step_receipt`) with `tenant_scope` policies
for owner and runtime and least-privilege grants (`SELECT`/`INSERT` on
definition, step, history and receipt; `SELECT`/`INSERT`/`UPDATE` on instance and
compensation). The runtime schema now holds twelve forced-RLS tables, thirteen
policies (twelve `tenant_scope` plus `scheduler_metadata_read`) and seventeen
protected tenant tables (five non-runtime plus twelve runtime). The
framework-free domain defines immutable versioned definitions and steps (NORMAL
or APPROVAL; normal steps optionally compensate, approval steps cannot; 1–64
steps; payload 1–65536 bytes), statuses (`RUNNING`, `WAITING_APPROVAL`,
`SUSPENDED`, `COMPENSATING`, `COMPLETED`, `FAILED`, `CANCELLED`), error codes
(`WORKFLOW_STEP_UNREGISTERED`, `WORKFLOW_AUTHORIZATION_DENIED`,
`LEASE_EXHAUSTED`, `ATTEMPTS_EXHAUSTED`, `COMPENSATION_FAILED`,
`HANDLER_TRANSIENT`), a handler registry with publication-time coverage, and
`WorkflowEvents` registering nine lifecycle outbox events (producer `runtime`,
aggregate type `workflow-instance`, payload keys `workflowKey`,
`definitionVersion`, `instanceId`, `state`, optional `stepOrder` and `detail`
only; no step input payload or secrets). `JdbcWorkflowRuntime` is the sole
durable workflow-state writer: definition publication and instance commands
(`workflow.definition.publish`, `workflow.instance.start|suspend|resume|approve|reject|cancel`,
version 1) run through `CommandIdempotency`; every step is authorized by a
per-step callback and fails closed; unregistered handlers are refused; handler
effects and a `workflow_step_receipt` commit in the handler transaction so
retries and recovered workers skip an already committed effect; transient
errors retry under the shared bounded policy (8 attempts, 1 s initial delay,
5 min cap, 30 s lease) with deterministic exhaustion parking, lease expiry,
recovery and stale-worker token fencing; approvals wait then approve or reject;
suspend/resume resets the step attempt budget; cancel is terminal; compensation
runs registered normal steps in reverse order and records
`workflow_compensation` (retry exhaustion ends as `COMPENSATION_FAILED`);
persistent history records transitions; simulation checks coverage,
authorization and tenant isolation without side effects.
`JdbcRuntimeScheduler.REFRESH_SCHEDULE` now includes workflow minimum
`next_action_at` through `LEAST`, and `RuntimeP2JdbcContractTest` asserts it.
`RuntimeMetrics` adds eager workflow failure/resume counters (9 counters,
5 gauges, bounded labels only, no tenant labels) and two alert rules
(`AuthorityProRuntimeWorkflowFailures`, `AuthorityProRuntimeWorkflowResumes`)
for eighteen total, all present in the loopback scrape.

Local verification on 2026-12-24 with sanitized environment: `npm run
check:backend` clean verify BUILD SUCCESS with 446
unit/architecture/contract tests (6 new `WorkflowDomainTest` tests plus updated
`RuntimeMetricsTest`, `RuntimeP2JdbcContractTest` and `OutboxArchitectureTest`
workflow write-token confinement) and 8 packaged integration tests, Spotless
clean and JaCoCo thresholds met; `HttpBoundaryTest` passes 52/52 including
workflow alert-family scrape checks; root `npm test` 413/413; local
documentation validation 0 errors (130 documents, 1724 links, 12 diagrams).
Guarded `WorkflowQualification` has 12 tests (schema/RLS/privilege matrix;
definition coverage, immutability, versioning and idempotency; start idempotency
and safe ordered events; transient retry/backoff/exhaustion/compensation;
deterministic reverse compensation; approvals, rejection and cancel;
suspend/resume attempt reset; expired lease exhaustion; stale-worker fencing and
committed-effect duplicate skip; compensation retry exhaustion; simulation
side-effect safety, coverage, authorization and tenant isolation; fail-closed
authorization denial), and `CiMigrationQualification` validates V1–V13; both
are wired into the CI migrations job. Remote qualification passed on 2026-12-24 in
Foundation CI run `51643442784` at commit `c934dfc`: all five jobs green, with
the migrations job applying and validating V1–V13 and passing
`CiMigrationQualification`, `OutboxQualification` and `WorkflowQualification` on
disposable `authority_pro_ci`. The P3 qualification path fixed four issues
before green: `4b9f2c8` corrected the V13 constraint/count fixture and used
`FOR NO KEY UPDATE` instance row locks; `7920e08` allowed one allowlisted
consumer to subscribe to multiple event contracts while rejecting exact
duplicates; `508827c` used valid 8+-character idempotency keys in fixtures;
`c934dfc` replaced a null-hostile `List.of` assertion. Local
qualification was not executed against the shared workstation cluster to avoid
touching shared roles or the main database. Main `authority_pro` stays at V1
and was never opened; five roots, single edge, permissions, audit, tenancy,
manifest `0.1.0` and packaged forbidden-library guard are unchanged; no new
HTTP surface, export or framework dependency; H09 stays excluded and deferred;
P4–P5 are not started; no deployment or installation occurs; real-volume
acceptance stays withheld; Level D exit evidence stays NOT MET.

## 11. P4 production hardening preparation and disposable PITR validation - 2026-12-24 (not deployed)

Under the authorized programme (P4: "Préparer sans déployer"; Standard/PITR
now, real-volume acceptance withheld), production hardening preparation landed
as files, tests and documentation only:

- **Deployment templates (`deploy/`):** `deploy/README.md` (PREPARED, NOT
  DEPLOYED; secret contract; activation gate), `deploy/nginx/authority-pro.conf.example`
  (TLS 1.2/1.3 termination, HTTP-to-HTTPS 301, HSTS 15768000, XFO DENY,
  nosniff, no-referrer, Permissions-Policy, CSP with build-hash placeholder,
  `/actuator` and private-path denial, `/api/` proxy to loopback),
  `deploy/systemd/authority-pro.service.example`,
  `deploy/systemd/authority-pro.env.example` (no `AUTHORITY_PRO_MODE`, no
  secrets, `LoadCredential=` files), prepared daily 02:00 UTC
  `authority-pro-base-backup.service.example`/`.timer.example` (not enabled),
  and `deploy/postgres/` (`postgresql-16-pitr.conf.example`,
  `pg_hba.conf.example`, `bootstrap-roles.sql.example`, `wal-push.sh.example`,
  `wal-fetch.sh.example`, `base-backup.sh.example`, `wal-health.sql.example`).
  `tools/deploy-assets.test.mjs` has 9 tests asserting TLS/header/denial rules,
  systemd hardening and credential loading, non-secret env and fail-closed mode,
  loopback-only `scram-sha-256` rules, role bootstrap, fail-closed POSIX shell
  scripts and read-only health query.
- **Standard/PITR design:** WAL archiving (`wal_level=replica`,
  `archive_mode=on`, `archive_timeout=60s`, checksum sidecar and no-overwrite
  archive command), daily base backup with manifest checksums and atomic
  publication, retention of 14 daily bases and at least 15 days of WAL,
  archive-age alert threshold above 5 minutes, planned restore/promotion
  procedure and deployment gates G1-G8. Standard remains conditional and
  inactive; hosting topology stays undecided.
- **Disposable validation (`tools/pitr-validation.mjs`, 6 tests):** executed
  locally on 2026-12-24 against pinned PostgreSQL 16.16 containers with
  `--network none` and small memory caps. It produced
  `PITR_VALIDATION_OK` with `archiveFiles: 7`, `baseBackupManifest: true`,
  `lsnRestore` and `timeRestore` both `passed` with markers `A,B` (never `C`),
  `missingWalBlockedPromotion: true`, `corruptWalBlockedPromotion: true`,
  targets LSN `0/5000170` and time `2026-12-24T19:21:45.559Z`. The containers
  and temporary directories were removed; the validation never touched the
  main database, the shared workstation cluster, `authority-pro-postgres` or
  another project container.
- **CI and tooling:** `package.json` adds `pitr:validate` and the two new test
  files (root suite 428/428); the CI `migrations` job adds Node setup and
  `node tools/pitr-validation.mjs` after migration qualification while keeping
  the five jobs. No backend Java source, migration, dependency, permission,
  audit, tenancy, Modulith root/export, HTTP surface or manifest field changed
  (backend count stays 446 unit/architecture/contract and 8 packaged tests).
- **Documentation:** new
  [production hardening runbook](03-PRODUCTION-HARDENING-RUNBOOK.md) indexed in
  `docs/README.md`; dated additive updates to ADR-0013, ADR-0016, the backup
  runbook, the X-01 revisit brief, CURRENT-STATE and the evidence matrix.
- **Guardrails held:** ADR-0015 option B stays in force; the main database
  `authority_pro` remains at V1 and was never opened; no production mode,
  datasource activation, deployment, installation, host change, secret
  generation or production monitoring/WAL archive exists; `AUTHORITY_PRO_MODE`
  stays unset in the example environment so launcher startup fails closed;
  H09 remains excluded and deferred; real-volume acceptance and RTO/RPO proof
  are withheld. At P4 completion P5 had not started; P5 is now recorded in
  §12 below at bounded-implementation level.

Local verification: root `npm test` 428/428; local documentation validation
0 errors (131 documents, 1754 links, 12 diagrams); PITR validation as above.
Remote qualification: initial P4 commit `1022647` (Foundation run
`51655289385`) passed documentation, frontend and security, but backend and
migrations failed at Java setup with external Adoptium API HTTP 403
("Adoptium API temporarily offline ... security incident") before any backend or
PITR step ran. CI-only commit `7ff5c2e` adds a probe and, only while
`api.adoptium.net` is unavailable, installs pinned Temurin 21.0.13+9 from its
official GitHub release verified by SHA-256; Foundation run `51657387481` at
`7ff5c2e` passed all five jobs on 2026-12-24: backend (446 +
8), migrations V1–V13/`OutboxQualification` (16)/`WorkflowQualification` (12)
and remote disposable PITR validation (`PITR_VALIDATION_OK`: 5 archive files,
manifest true, markers `A,B`, missing/corrupt WAL blocked; LSN `0/4000170`,
time `2026-12-24T20:00:39.282Z`). No production behavior, backend/frontend
code or secret changed.

## 12. P5 Level D exit evidence, final audit and release record - 2026-12-24 (bounded exit, not deployed)

Under the authorized programme, P5 records the bounded Level D exit evidence,
final audit and release record in
[Level D exit evidence and release record](04-LEVEL-D-EXIT-EVIDENCE-AND-RELEASE-RECORD.md):

- The record maps the blueprint §23 Level D exit items (controlled
  orchestration, simulation, monitoring, recovery and idempotency) to the
  remotely qualified P1–P3 runtime implementation (CI runs `51605181175` at
  `c06d1cd`, `51622161106` at `bba6878`, `51643442784` at `c934dfc`), the P4
  prepared deployment assets and disposable PostgreSQL 16.16 PITR validation,
  and the named limits of each increment.
- The final audit confirms the five Modulith roots, single approved edge
  `access -> audit::attempt-admission`, permissions, audit, tenancy, RLS and
  manifest `0.1.0` unchanged; no backend/frontend source changed after P3
  commit `c934dfc`; no secret is present in repository, arguments or evidence;
  no server, shared workstation cluster, dedicated `authority-pro-postgres`
  container or other project container was touched; the main database
  `authority_pro` stays at V1 and was never opened; ADR-0015 option B remains
  in force and no production launcher/datasource activation exists.
- The release record is explicitly **BOUNDED RELEASE RECORD, NOT DEPLOYED and
  NOT PUBLISHED AS A PRODUCTION ARTIFACT**. It excludes H09, production
  deployment/installation/activation, production TLS/nginx/systemd/PostgreSQL
  or monitoring operation, real-volume acceptance and RTO/RPO proof, main
  database migration, separate COMMANDER PBC/UI, builders and business modules.
- Local verification: root `npm test` 428/428; local documentation validation
  0 errors (131 documents, 1754 links, 12 diagrams); P4 deploy-assets (9 tests)
  and PITR (6 tests) suites included; PITR validation output as in §11.
  Remote final CI evidence: Foundation run `51658848129` at `d774f82` passed
  all five jobs on 2026-12-24 (documentation, frontend, security, backend,
  migrations V1–V13/outbox/workflow and PITR); P4/PITR qualification run
  `51657387481` at `7ff5c2e` also passed all five jobs on 2026-12-24.
- Level D is recorded as exited at bounded-implementation level for P1–P5; Level
  E is not started or opened; any production move requires the G1–G8 gates of
  the [production hardening runbook](03-PRODUCTION-HARDENING-RUNBOOK.md) and a
  separate signed ADR-0015 reopening.

## Related documents

- [Architecture Decision Record 0006 — Durable internal event publication](../adr/ADR-0006-outbox.md)
- [Architecture Decision Record 0031 — COMMANDER, Runtime and durable publication](../adr/ADR-0031-commander-runtime-durable-publication.md)
- [Outbox, inbox and idempotency contract](../03-CORE/OUTBOX-INBOX-IDEMPOTENCY.md)
- [Outbox decision dossier](../03-CORE/OUTBOX-DECISION-DOSSIER.md)
- [ADR-0006 spike evidence record](01-ADR-0006-SPIKE-EVIDENCE-RECORD.md)
- [Level D entry decision brief](00-LEVEL-D-ENTRY-DECISION-BRIEF.md)
- [Closure decision brief](../15-FOUNDATION-9.5/CLOSURE-DECISION-BRIEF.md)
- [Current state](../15-FOUNDATION-9.5/CURRENT-STATE.md)
- [Implementation evidence matrix](../15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md)
- [ADR-0003 — Tenant-scoped transaction context](../adr/ADR-0003-multi-tenancy.md)
- [ADR-0007 — Schema migrations](../adr/ADR-0007-flyway.md)
- [ADR-0015 — Main database level](../adr/ADR-0015-main-database-level.md)
- [ADR-0016 — Backup and recovery targets](../adr/ADR-0016-backup-recovery-targets.md)
