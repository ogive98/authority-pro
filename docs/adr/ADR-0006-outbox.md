# ADR-0006 — Durable internal event publication

- **Status:** **ACCEPTED 2026-12-24 — option 2 (explicit transactional outbox with a polling dispatcher) selected** by the dated owner decision record [`docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`](../19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md) under the production-readiness programme (H09 excluded); production parameters and the outbox/inbox contract §9 gates are decided there, P1 durable publication runtime is implemented and remotely qualified on disposable databases (CI run `51605181175` at `c06d1cd`); P2 scheduler primitive, worker identity, command idempotency and observability are implemented and remotely qualified on disposable databases (CI run `51622161106` at `bba6878`); P3 Runtime-root durable workflow runtime is implemented locally on the selected mechanism and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`; P4 production hardening is prepared (not deployed) with disposable Standard/PITR validation remotely qualified in CI run `51657387481` at `7ff5c2e`, and P5 bounded Level D exit evidence and release record is recorded 2026-12-24; the main database stays at V1. Earlier status history preserved: PROPOSED — durable delivery requirements and candidate mechanisms; no implementation selected or owner approval claimed. Deferred by owner decision 2026-12-22 (option C of `docs/03-CORE/OUTBOX-DECISION-DOSSIER.md`): the choice remains unresolved, no spike is authorized and no durable publication mechanism is implemented; re-examination is required before any durable publication work. Superseded in part on 2026-12-24 (owner decision, option A of `docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md` §4): the bounded ADR-0006 spike tranche is authorized with its inputs named in that brief (test-scoped spike code only, disposable database `authority_pro_ld_spike`, option 1 adapter in test scope only); this ADR remains PROPOSED, no mechanism is selected, the spike is not executed, and any selection requires a separate dated decision record taken from the spike results.
- **Decision gate:** Satisfied 2026-12-24 — option 2 selected (one durability mechanism; no parallel publication store).
- **Record reviewed:** 2026-11-17; this is not an approval date.
- **Accountable owner / approval authority:** Project owner.
- **Application delivery:** PARTIAL — P1 durable publication runtime (V11 schema, transactional publisher, consumer inbox, token-fenced dispatcher, audited replay and retention sweep) implemented and remotely qualified on disposable databases 2026-12-24 (CI run `51605181175` at `c06d1cd`); P2 scheduler primitive (single `JdbcRuntimeScheduler` owning `work_schedule`), worker identity, V12 command idempotency and bounded runtime metrics with alert rules implemented locally and remotely qualified on disposable databases 2026-12-24 (CI run `51622161106` at `bba6878`); P3 Runtime-root durable workflow runtime (V13 six workflow tables, immutable versioned definitions, idempotent lifecycle commands, per-step authorization, transactional effects receipts, lease fencing, retries/backoff, approvals, suspend/resume, cancel, reverse compensation, history, safe lifecycle outbox events, simulation; 9 counters, 5 gauges, 18 alerts) implemented locally 2026-12-24 and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`; P4 production hardening is prepared (not deployed) with disposable Standard/PITR validation remotely qualified in CI run `51657387481` at `7ff5c2e` and P5 bounded Level D exit evidence and release record is recorded 2026-12-24; a separate COMMANDER PBC/UI remains not implemented; no production deployment.

## Context

Future component events must survive a crash between committing state and
notifying listeners. The approved deployment is a modular monolith backed by
PostgreSQL. No event code or business modules exist; only a technical spike is
in scope for evaluating this proposal.

## Options considered

1. **Spring Modulith durable event publication registry.**
   Could record publications transactionally and track listener completion with
   less custom infrastructure. Verify the selected version's persistence adapter,
   transaction semantics, resubmission, concurrent delivery, retention and tenant
   isolation. Ordering and inbox idempotency must not be assumed to be automatic.
2. **Explicit transactional outbox with a polling dispatcher.**
   Store each event with its state change in one PostgreSQL transaction. Gives
   direct control over RLS, claims, retry and ordering, but requires maintaining
   dispatcher, recovery, retention and observability code.
3. **In-memory application events only.**
   Simple but not durable across commit/crash windows; unsuitable when delivery
   is required. Synchronous calls can still be appropriate for immediate work.
4. **External broker or database notifications.**
   A broker adds infrastructure and does not alone make a database change and
   publish atomic. Notifications alone are not durable publication storage.

## Proposed decision and spike gate

Evaluate options 1 and 2 with the same failure scenarios and production-equivalent
RLS roles. Prefer a verified framework registry if it meets all requirements
without bypasses or an additional competing publication ledger; otherwise select
an explicit outbox. Record and approve exactly one result before implementation.
Do not persist every event to both a Modulith registry and a custom outbox. A
consumer inbox is a deduplication receipt, not a second producer durability store.

The spike must demonstrate these shared requirements:

- **Atomic production:** state change and durable publication record commit or
  roll back in the same local transaction. Publishing only after commit without
  a durable record is insufficient.
- **At-least-once delivery:** retries and crashes may cause duplicates; do not
  promise end-to-end exactly-once execution.
- **Atomic consumer effects:** assign stable event and consumer IDs. Insert a
  unique inbox receipt keyed by tenant, consumer and event, and apply that
  consumer's database side effects in the same transaction. A duplicate must
  skip effects only after the original transaction committed. Failure rolls
  back receipt and effects together; never mark the inbox complete first.
- **Completion:** acknowledge the publication only after consumer commit, or
  atomically with it if supported on the same transaction/connection. A crash
  before acknowledgement causes safe redelivery and inbox deduplication.
- **Concurrent claims and recovery:** evaluate short transactional row claims
  (for example `FOR UPDATE SKIP LOCKED`) and explicit processing leases for work
  performed after releasing locks. Persist claim owner/attempt and expiry; use
  fencing or conditional completion to prevent stale workers from acknowledging
  reclaimed work. Locks alone do not survive crashes, and lease expiry can
  produce concurrent attempts, so inbox uniqueness remains necessary.
- **Retries:** bounded exponential backoff with jitter, attempt tracking,
  observable failure/quarantine state and authorized replay. A poison message
  must not retry indefinitely without operational visibility.
- **Aggregate order:** define ordering per tenant and aggregate with a sequence
  allocated in the producer transaction. Do not dispatch a later sequence while
  an earlier event is pending, retrying or leased. `SKIP LOCKED` alone does not
  ensure this. A quarantined event blocks that aggregate unless an explicit,
  audited resolution permits progress; no global order is promised.

External HTTP calls, email or other non-transactional effects cannot share the
inbox/database atomicity guarantee. Defer such integrations until downstream
idempotency keys or a separately reviewed durable egress design closes that gap;
do not label a database receipt as proof of exactly-once external effects.

## Consequences

Delivery becomes eventually consistent, with operational work for lag, retries,
quarantine and retention. Event payloads need independent schema versions and
consumer compatibility rules; HTTP URI versions do not version events. Receipt
retention must cover the replay/deduplication horizon. Selection remains unresolved
until the spike meets these requirements, including recovery under concurrency.

## Security considerations

Publication records, inbox rows and payloads are tenant-scoped and subject to
ADR-0003. Dispatch must use explicitly authorized per-tenant work scopes and
initialize context on each real transaction; do not introduce a global polling
role, `app.platform_scope`, or owner access to scan all tenant rows. Prove a
bounded per-tenant scheduling approach during the spike; a candidate requiring
unrestricted registry reads does not pass. Validate payload type/version, avoid
unsafe polymorphic deserialization and exclude secrets from events and logs.

## Validation and tests

Planned, not executed: crash before/after producer commit, during claim, before
consumer commit and after effects commit but before acknowledgement. Test
simultaneous duplicate delivery, rollback of effects and inbox together, expired
leases, stale completion, retry exhaustion, poison-event ordering and replay.
Use at least two workers and test per-aggregate order and cross-tenant denial
with the actual runtime roles. Verify retention does not permit duplicate effects
within the supported replay window. No business event module is required.

## Migration implications

No publication tables exist. After selection and approval, add only the chosen
producer persistence and needed inbox schema through ADR-0007. Changing mechanisms
later requires draining or mapping pending publications while retaining event IDs
and deduplication receipts; do not run both as independent publishers.

## Owner decision — 2026-12-22

Owner decision: option C (defer) of the prepared decision dossier
`docs/03-CORE/OUTBOX-DECISION-DOSSIER.md` §4.2, taken without opening Level D.
This ADR remains PROPOSED and no mechanism is selected: neither the Spring
Modulith registry, the explicit outbox, in-memory events nor an external broker
is adopted. No spike is authorized or executed, no durable schema (publication,
delivery, inbox or idempotency table), dependency, worker, scheduler, service
identity, HTTP endpoint or business event is added, and the main database stays
at V1. The requirements, spike gate and consequences above remain the
references for any future selection. Re-examination is required before any
durable publication work: the blueprint §23 Level D entry conditions ("C
approved; ADR-0006 durable mechanism selected") and ADR-0031 §10 (Levels A–C
approved) remain unmet, Level A is open (H09 deferred), and there is no
asynchronous use case in the foundation today. A future option A would need a
separate explicit owner go naming the spike tranche, its scope and its inputs.

**Dated note — 2026-12-24:** a Level D entry decision brief was prepared
(`docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md`) restating the
dated state and the options open to the owner. It records no decision and
authorizes nothing: this ADR remains PROPOSED, the 2026-12-22 option C
deferral stays in force, no mechanism is selected, no spike is authorized and
Level D is not opened.

**Owner decision — 2026-12-24 (option A of the Level D entry decision brief).**
Owner instruction: "option a , et fait le necessaire pour cloturer le socle".
The 2026-12-22 option C deferral is superseded in that one respect: the
bounded spike tranche of `docs/03-CORE/OUTBOX-DECISION-DOSSIER.md` §5 is
authorized as one isolated execution lot, with inputs named in the entry brief
§4 — test-scoped spike code only (`com.authoritypro.spike` under
`backend/src/test/java/`, spike-only migrations numbered after V10 under
`backend/src/test/resources/db/spike/`, never `backend/src/main`); option 1
may add `spring-modulith-events-jdbc` in test scope only (version-managed by
`${spring-modulith.version}`, 2.1.3), with the packaged-artifact
forbidden-library guard unchanged, option 2 adds no framework dependency; one
disposable database `authority_pro_ld_spike` on the dedicated container,
never the main database; spike-only parameters (8 attempts, 1-second initial
delay, 5-minute delay cap, lease tied to the handler deadline); the technical
tenant-settings-change scenario only, at least two workers and two independent
consumers, production-equivalent runtime role, the twelve evidence rows of the
dossier §5. This ADR remains PROPOSED and no mechanism is selected: the
selection is a later separate decision record taken from dated spike results
and approved by the owner. The requirements and selection gate above stay
unchanged; the main database stays at V1; Level D is OPEN at entry gate only,
and the spike is authorized and not executed.

**Dated note — 2026-12-24 (spike executed, no mechanism selected).** the authorized bounded ADR-0006 spike was executed the same day as one isolated run (`f89ac7af-7edf-4f48-892b-7214af01c209`) on the disposable database `authority_pro_ld_spike`, created and dropped by the guarded tool `npm run spike:adr0006`; the main database was never opened and stayed at V1, other databases and protected containers were unchanged; option 1 (Spring Modulith 2.1.3 JDBC registry with a spike-only `tenant_id`/RLS adapter) PASS rows 1–5, 11, 12 and FAIL rows 6–10, option 2 (spike-owned explicit outbox) PASS all 12 rows of the dossier §5 matrix (evidence record `docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`, which lists the retained test-only evidence); ADR-0006 stays PROPOSED, no mechanism is selected, Level D stays OPEN at entry gate only and the exit evidence stays NOT MET.
This ADR remains PROPOSED: no mechanism is selected by the spike or by this
note, the requirements and selection gate above stay unchanged, the main
database stays at V1, and any selection requires a separate dated ADR-0006
decision record approved by the owner.

## Owner decision — 2026-12-24 (option 2 selected)

Owner instruction "fait tt apart le H09 pour passer a la production proproment"
with the recorded answers: ADR-0006 mechanism = "Option 2 — outbox explicite";
production parameters = "Valeurs du spike"; deployment extent = "Préparer sans
déployer"; Standard/PITR = "Standard/PITR maintenant, volumes réels reportés".
**ADR-0006 is ACCEPTED with option 2 — explicit transactional outbox with a
polling dispatcher, owned by Runtime.** Option 1 (Spring Modulith JDBC event
publication registry) is rejected on the 2026-12-24 spike evidence (PASS rows
1–5, 11, 12; FAIL rows 6–10); option 2 passed all twelve rows. No framework
registry runs on a production event path; the consumer inbox remains a
deduplication receipt. Production parameters, the decided §9 owner gates,
the authorized production-readiness increments (P1 durable publication
runtime, P2 scheduler/worker/idempotency/observability, P3 COMMANDER and
workflow runtime, P4 production hardening with Standard/PITR on a disposable
database and no deployment, P5 Level D exit evidence) and the recorded limits
are written in the dated decision record
[`docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`](../19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md).
Implementation was NOT IMPLEMENTED until increment P1 landed (see the P1 dated
note below); the main database stays at V1; the spike test-scoped evidence stays test-only; H09 stays
excluded and deferred; real-volume acceptance stays withheld until a real
archive exists.

## Dated note — 2026-12-24 (P1 production runtime implemented locally; disposable qualification passed in remote CI)

Increment P1 lands the selected option 2 in production code and schema scope:
`V11__runtime_durable_publication.sql` adds the forced-RLS `runtime` schema and
least-privilege `authority_pro_runtime` grants; `com.authoritypro.platform.runtime`
adds the domain contract, allowlisted registry, transactional publisher,
transactional consumer inbox and token-fenced JDBC dispatcher with audited replay
and retention sweep. Local `check:backend` clean verify is green with 420
unit/architecture/contract and 8 packaged tests, Spotless clean and JaCoCo met.
The guarded 12-test `OutboxQualification` and V1–V11 `CiMigrationQualification`
passed in the CI migrations job against a disposable database in Foundation CI
run `51605181175` at commit `c06d1cd` (all five jobs green on 2026-12-24); the
first P1 run `51604289681` at `3ba8388` failed on the V11 payload check's
`chr(0)` evaluation (`null character not permitted`), fixed in `c06d1cd`.
Local qualification was not executed against the shared cluster. Five roots, the
single edge, permissions, audit, tenancy, manifest
`0.1.0` and packaged forbidden-library guard are unchanged; main `authority_pro`
stays at V1; H09 remains excluded; P2–P5 are not started; Level D exit evidence
stays NOT MET.

## Dated note — 2026-12-24 (P2 scheduler, worker identity, command idempotency and observability implemented and remotely qualified on disposable databases)

Increment P2 lands the Runtime control-plane primitives on option 2. `JdbcRuntimeScheduler` becomes the single primitive owning `runtime.work_schedule` with metadata-only due-tenant scanning, per-tenant `FOR UPDATE SKIP LOCKED`, publication upsert and budget/blocking-aware refresh; `WorkerIdentity` binds the technical scheduler actor `00000000-0000-4000-8000-000000000001` with configured `authority.runtime.worker-id`, and `SchedulerPolicy` fixes the 1 s tick and `COALESCE_RUN_ONCE_ON_RECOVERY` misfire policy. `V12__runtime_command_idempotency.sql` adds the forced-RLS owner-owned `runtime.command_idempotency` table; `JdbcCommandIdempotency` authorizes before every lookup and replay, claims one key per tenant/actor/contract/key in a fresh tenant transaction, applies effects, audit and publication with the minimal committed result atomically, replays equal requests, conflicts on version/scope/fingerprint mismatch, fails closed when unavailable and releases the rollback attempt; only fingerprint, opaque result reference/revision and lifecycle metadata are stored under 24 h retention. `RuntimeMetrics` exposes 7 counters and 5 gauges with bounded `consumer`/`contract` labels only and no tenant labels, aggregates per-tenant snapshots, and ten runtime alert rules bring the rule set to sixteen. Local `check:backend` clean verify is green with 440 unit/architecture/contract tests (20 new P2 tests) and 8 packaged tests, Spotless clean and JaCoCo met; guarded `OutboxQualification` (16 tests) and `CiMigrationQualification` (V1–V12) passed in remote Foundation CI run `51622161106` at commit `bba6878` on 2026-12-24 (all five jobs passed), after two fixture-only failures fixed in `62bf480` and `bba6878` (runs `51620424987` and `51621403220`). Local qualification was not run against the shared cluster; main `authority_pro` stays at V1; one scheduler primitive and one idempotency implementation are pinned by `OutboxArchitectureTest`; H09 stays excluded; P4–P5 are not started; Level D exit evidence stays NOT MET.

## Dated note — 2026-12-24 (P3 durable workflow runtime implemented locally on the selected outbox/inbox and scheduler; remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`)

Increment P3 lands the Runtime-root durable workflow runtime on the selected option 2 mechanism, with no second producer log, no second scheduler store and no new framework dependency. `V13__runtime_workflow_runtime.sql` adds six owner-owned forced-RLS tables (`workflow_definition`, `workflow_definition_step`, `workflow_instance`, `workflow_history`, `workflow_compensation`, `workflow_step_receipt`; twelve runtime tables in total) with `tenant_scope` policies and least-privilege grants to `authority_pro_runtime`. `JdbcWorkflowRuntime` is the sole durable workflow-state writer: immutable versioned definitions with handler coverage, idempotent lifecycle commands through `CommandIdempotency`, per-step authorization, transactionally committed handler effects receipts that skip duplicate effects on retry or lease recovery, bounded retries/backoff with lease tokens/fencing/recovery, approval gates, suspend/resume, cancel, reverse-order compensation, persistent history, side-effect-free simulation, and nine safe lifecycle outbox events (no step input payload or secrets). `JdbcRuntimeScheduler` refresh includes workflow minimum `next_action_at` through `LEAST`; `RuntimeMetrics` adds workflow failure and resume counters (9 counters, 5 gauges) and two alert rules (18 total). Local `check:backend` clean verify is green with 446 unit/architecture/contract tests (6 new `WorkflowDomainTest` tests plus updated metric/contract/architecture tests) and 8 packaged tests, Spotless clean and JaCoCo met; guarded `WorkflowQualification` (12 tests), updated `OutboxQualification`, `CiMigrationQualification` V1–V13 and `OutboxArchitectureTest` workflow write confinement are wired into the CI migrations job and remote qualification passed in CI run `51643442784` at `c934dfc`. Local qualification was not executed against the shared cluster; main `authority_pro` stays at V1 and was never opened; five roots, single edge, permissions, audit, tenancy and manifest `0.1.0` are unchanged; H09 stays excluded; P4–P5 are not started; no deployment occurs; real-volume acceptance stays withheld; Level D exit evidence stays NOT MET.

## Related

- [ADR-0006 decision record 2026-12-24](../19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md)
- [ADR-0006 spike evidence record 2026-12-24](../19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md)

- [ADR-0002 — Component contracts](ADR-0002-modular-monolith.md)
- [ADR-0003 — Tenant-scoped transaction context](ADR-0003-multi-tenancy.md)
- [ADR-0007 — Schema migrations](ADR-0007-flyway.md)
- [ADR-0010 — Modulith compatibility verification](ADR-0010-java-spring-versions.md)
