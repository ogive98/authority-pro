# ADR-0031 — COMMANDER, Runtime and one durable publication boundary

**Decision status:** APPROVED 2026-12-14 — the owner selected option A. This ADR
answers the question left open by [ADR-0006](ADR-0006-outbox.md); ADR-0006 keeps
its history and is not rewritten.  
**Capability status:** PARTIAL — P1 durable publication runtime (outbox, inbox, token-fenced dispatcher, audited replay, retention sweep) implemented and remotely qualified on disposable databases 2026-12-24 (CI run `51605181175` at `c06d1cd`); P2 single Runtime scheduler primitive, worker identity, command idempotency and bounded runtime observability implemented locally and remotely qualified on disposable databases 2026-12-24 (CI run `51622161106` at `bba6878`); P3 Runtime-root durable workflow runtime implemented locally on the selected outbox/inbox and scheduler, and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`; P4 production hardening is prepared (not deployed) with disposable Standard/PITR validation remotely qualified in CI run `51657387481` at `7ff5c2e`, and P5 bounded Level D exit evidence and release record is recorded 2026-12-24; a separate COMMANDER PBC/UI remains NOT IMPLEMENTED.
**Proposal date:** 2026-12-14.  
**Proposal owner:** Architecture governance maintainers.  
**Decision authority:** Project owner (N1; approved 2026-12-14 with explicit
confirmation for the event and audit chain).  
**Governance level:** N1.  
**Source principles:** [Global blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md) §12 and §20;
[ownership and dependency matrix](../16-GLOBAL-PLATFORM-BLUEPRINT/PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md) §4.2 and §5.3;
[Outbox, Inbox and Idempotency](../03-CORE/OUTBOX-INBOX-IDEMPOTENCY.md).  
**Related decisions:** [ADR-0006](ADR-0006-outbox.md) (ACCEPTED 2026-12-24 — option 2 explicit transactional outbox; P1 implemented and remotely qualified on disposable databases; P2 scheduler/worker/command idempotency/observability implemented and remotely qualified on disposable databases in CI run `51622161106` at `bba6878`; P3 workflow runtime implemented and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`); [ADR-0025](ADR-0025-bounded-attempt-admission.md)
(single approved edge, unaffected).  
**Dependencies:** ADR-0030 catalogue/UCC dialect (workflow contracts reference
capabilities); selection of the concrete durable mechanism remains a Level D spike.  
**Approval evidence:** Owner selected option A in the working session on 2026-12-14
(explicit confirmation of ADR-0030–ADR-0034 as a set, including the event and
audit chain).

## 1. Context and problem

The global blueprint introduces COMMANDER as the universal automation and
orchestration PBC. The repository has neither a workflow runtime nor a durable
publication mechanism; ADR-0006 remains an open proposal for exactly one
mechanism. The existing outbox contract already forbids running a custom outbox
and a framework durable-publication registry for the same event path. Without
an explicit boundary, COMMANDER, the workflow runtime, the scheduler, the event
bridge and the worker infrastructure could each become a producer or a timer
store. The owner must fix who owns definitions, execution primitives and the
single producer log before any Level D work.

## 2. Scope, non-scope and ownership

In scope: the responsibility boundary between COMMANDER and Runtime; the rule
of one durable mechanism and one scheduler primitive; the prohibition of a
second producer log or timer store; the durability requirements a workflow
runtime must meet.

Out of scope: selecting the concrete mechanism (Spring Modulith durable
publications versus a custom outbox versus any other framework-native option);
implementing workflows; UI; business rules; AI orchestration. The mechanism
selection is a named Level D spike under this boundary.

Owners after approval: COMMANDER owns workflow definitions, composition,
validation, orchestration and execution-history semantics; Runtime owns the
durable publication mechanism, workers, leases, fencing, scheduling primitives
and execution recovery; Audit keeps the critical-audit ledger; Access keeps
authorization; the selected mechanism is the only producer log for a given
event path.

## 3. Options and trade-offs

### Option A — One framework-native durable mechanism owned by Runtime (recommended)

COMMANDER consumes the single mechanism and the single scheduler primitive;
Runtime owns worker/lease/scheduling primitives. Benefits: one producer log,
one timer store, one recovery path; COMMANDER stays a workflow orchestrator.
Costs: the mechanism must be verified against restart, idempotency and tenant
isolation; COMMANDER depends on Runtime primitives through named exports.

### Option B — Custom outbox as the chosen mechanism

Benefits: full control and explicit SQL. Costs: a second in-house durability
stack to build, test and operate; higher risk of divergence from the existing
outbox contract; not warranted before a measured need.

### Option C — COMMANDER owns its publication and scheduling

Benefits: apparent autonomy. Costs: a second producer log and a second scheduler
store, both forbidden; audit correlation fragments. Rejected.

## 4. Proposed decision and reasons

Adopt **Option A** as the boundary, with the concrete mechanism chosen at Level
D entry:

1. Exactly one durable publication mechanism exists; it is the only producer
   log for a given event path. COMMANDER, the event bridge and any integration
   consumer use it and never publish in parallel.
2. Exactly one scheduler primitive exists in Runtime. COMMANDER schedules
   functional workflows through it; no second timer table or misfire policy.
3. Workflow definitions, validation, orchestration and execution history belong
   to COMMANDER. Workers, leases, fencing, retries at infrastructure level and
   execution recovery belong to Runtime.
4. A workflow step calls provider capabilities through their contracts; it never
   writes a private table or bypasses Access or Audit.
5. Durable executions preserve persisted state, restart recovery, bounded
   retries, idempotent operations, timeouts, cancellation, approval suspension
   and resume, compensation, tenant isolation, audit correlation, resource
   limits, version compatibility and execution history.
6. Exactly-once external effects are not promised; downstream operations need
   idempotency or compensation.
7. This ADR records the resolution of ADR-0006's question; ADR-0006 remains an
   immutable historical record.

Measurable disqualifiers: a second producer log; a second scheduler store;
workflow steps with direct database access; audit correlation replaced by a
projection; a mechanism without a restart and idempotency test plan.

## 5. Interfaces, contracts and data impact

COMMANDER consumes named exports from Runtime for publication, scheduling,
leases and recovery. Workflow contracts reference capability records by exact
version. No manifest field changes. No migration is defined here; any runtime
state store is a Level D decision with its own schema review. Audit rows are not
duplicated into workflow state; execution history is a projection owned by
COMMANDER.

## 6. Security and privacy review

Threats: unauthorized workflow actions, tenant crossing through shared queues,
audit gaps, event replay, privilege escalation through scheduled tasks.
Controls: every step authorized by Access with tenant context; RLS enforced on
runtime state; approval gates for sensitive steps; replay protection; bounded
payloads; no credentials in workflow definitions; audit correlation on
sensitive effects; no RLS bypass and no operator backdoor. This ADR grants no
permission.

## 7. Failure, recovery and operational consequences

Crash before commit leaves no effect; crash after commit resumes from persisted
state; retries are bounded and idempotent; unknown external outcomes use
reconciliation or compensation; poison messages are parked without infinite
loops. A publication or scheduler outage degrades workflows but never
authorization. Recovery is testable by restart and fault injection; no
data-destructive rollback is promised.

## 8. Observability

Required signals: publication lag, retry counts, parked messages, scheduler
misfires, workflow failures and resume events, all tenant-safe and free of
payloads or secrets. Label cardinality stays bounded; no user or tenant as a
metric label.

## 9. Tests, acceptance criteria and evidence

Not executed — capability NOT IMPLEMENTED. Required before Level D code:
failure-injection across commit boundaries; restart recovery; duplicate-effect
prevention; exactly-one-producer architecture test; scheduler uniqueness test;
tenant-isolation and permission tests; audit-correlation test. Results recorded
before any status claim.

## 10. Migration, rollout and reversal

No migration now. Level D starts only after Levels A–C are approved. If the
boundary is rejected, ADR-0006 stays open and no orchestration work starts.
Reversal before implementation leaves the current no-outbox baseline intact.

**Dated note — 2026-12-24:** Levels A–C are approved or closed at their
recorded bounded/design levels only (Level A closed at bounded-closure level on
2026-12-24, `docs/15-FOUNDATION-9.5/CLOSURE-DECISION-BRIEF.md` §6.1 item 30;
Level B design-level exit 2026-12-17; Level C bounded exit of 2026-12-22
accepted as "C approved" on 2026-12-24). Level D is OPEN at entry gate only
under the owner decision option A of
`docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md` §4: the bounded
ADR-0006 spike tranche is authorized (test-scoped code only, disposable
database `authority_pro_ld_spike`, never the main database) and not executed.
No migration is defined, the main database stays at V1 and every later Level D
increment needs its own explicit owner go.

## 11. Decision and approval record

- **Decision date:** 2026-12-14.
- **Approver:** Project owner (session instruction "Option A partout").
- **Scope approved:** option A — one durable mechanism owned by Runtime, one
  scheduler primitive, COMMANDER owns definitions, orchestration and execution
  history; resolves ADR-0006's question at the boundary level.
- **Open items:** concrete mechanism (Level D spike), worker technology, state
  store schema, misfire policy. **Dated note — 2026-12-24:** all four remain
  open; only the bounded ADR-0006 spike tranche comparing the two candidate
  mechanisms is authorized (owner option A of the Level D entry decision
  brief) and not executed. The spike's parameters are spike-only and are not
  operational defaults; the worker technology, state store schema and misfire
  policy remain undecided and separately gated. **Dated note — 2026-12-24
  (spike executed):** the authorized bounded ADR-0006 spike was executed the same day as one isolated run (`f89ac7af-7edf-4f48-892b-7214af01c209`) on the disposable database `authority_pro_ld_spike`, created and dropped by the guarded tool `npm run spike:adr0006`; the main database was never opened and stayed at V1, other databases and protected containers were unchanged; option 1 (Spring Modulith 2.1.3 JDBC registry with a spike-only `tenant_id`/RLS adapter) PASS rows 1–5, 11, 12 and FAIL rows 6–10, option 2 (spike-owned explicit outbox) PASS all 12 rows of the dossier §5 matrix (evidence record `docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`, which lists the retained test-only evidence); ADR-0006 stays PROPOSED, no mechanism is selected, Level D stays OPEN at entry gate only and the exit evidence stays NOT MET. All four open items remain open: no mechanism
  is selected and ADR-0006 stays PROPOSED. **Dated note — 2026-12-24 (option 2
  selected):** the concrete mechanism open item is resolved — ADR-0006 is
  ACCEPTED with **option 2 explicit transactional outbox**, owned by Runtime,
  by the dated decision record
  `docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`; production
  parameters and the outbox contract §9 gates are decided there and the
  production-readiness programme increments P1–P5 are authorized (H09
  excluded, prepare without deploying, Standard/PITR on a disposable database
  with real-volume acceptance withheld). The remaining open items — worker
  technology, concrete worker identity and misfire policy — stay open for P2;
  at the time of selection implementation was NOT IMPLEMENTED, the main database
  stays at V1 and no migration is applied to it. P1 durable publication runtime
  has since landed and been remotely qualified (next dated note).
- **Dated note — 2026-12-24 (P1 implemented locally and remotely qualified on disposable databases):** the state store schema
  open item is now implemented for the selected explicit outbox (V11 `runtime`
  schema with forced RLS and least-privilege runtime grants, plus the transactional
  publisher, consumer inbox and token-fenced dispatcher); worker technology,
  concrete worker identity and misfire policy remain open for P2. Local
  `check:backend` is green with 420 unit/architecture/contract and 8 packaged
  tests; the guarded 12-test disposable qualification and V1–V11 migration
  qualification passed in Foundation CI run `51605181175` at commit `c06d1cd`
  (all five jobs green on 2026-12-24), after the first P1 run `51604289681` at
  `3ba8388` exposed the V11 `chr(0)` check defect fixed in `c06d1cd`. Main
  database stays at V1; H09 excluded; P2–P5 not started; Level D exit evidence
  stays NOT MET.
- **Not authorized by this record:** any implementation, schema, migration,
  deployment or second producer log.

- **Dated note — 2026-12-24 (P2 scheduler primitive, worker identity, command idempotency and observability implemented and remotely qualified on disposable databases):** the single scheduler primitive open item is now implemented as `JdbcRuntimeScheduler` owning `runtime.work_schedule` (metadata-only due-tenant enumeration, per-tenant `FOR UPDATE SKIP LOCKED`, publication upsert, budget/replay/blocked-head-aware refresh); `WorkerIdentity` binds the technical scheduler actor `00000000-0000-4000-8000-000000000001` with configured worker id, and `SchedulerPolicy.PRODUCTION` fixes the 1 s tick and `COALESCE_RUN_ONCE_ON_RECOVERY` misfire policy. `JdbcCommandIdempotency` and V12 `runtime.command_idempotency` implement the §7 command idempotency boundary: authorization before every lookup/replay, unique tenant/actor/contract/key claim, effects/audit/publication/minimal result in one transaction, replay, conflict on differing version/scope/fingerprint, fail-closed unavailable, rollback release and 24 h retention. `RuntimeMetrics` exposes the ADR-0031 required signals (pending age, consumer lag, retry/parked counts via pending/parked/attempt gauges, misfires, lease reclaims, stale completions, duplicate hits, idempotency conflicts, saturation and per-stream blocking) with bounded `consumer`/`contract` labels only and no tenant or payload labels; ten runtime alert rules bring the total to sixteen and all families appear in the loopback scrape. Local `check:backend` is green with 440 unit/architecture/contract and 8 packaged tests, Spotless clean and JaCoCo met; guarded 16-test `OutboxQualification` and V1–V12 `CiMigrationQualification` passed in remote Foundation CI run `51622161106` at commit `bba6878` on 2026-12-24 (all five jobs passed), after two fixture-only failures fixed in `62bf480` and `bba6878` (runs `51620424987` and `51621403220`). Workflow runtime and COMMANDER remain NOT IMPLEMENTED until P3; `OutboxArchitectureTest` pins one scheduler primitive and one idempotency implementation; main database stays at V1; H09 excluded; P4–P5 not started; Level D exit evidence stays NOT MET.

- **Dated note — 2026-12-24 (P3 Runtime-root durable workflow runtime implemented locally and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`):** the remaining Level D workflow decisions are exercised in production code inside the existing `runtime` root, with no sixth root, new export, HTTP surface, permission or manifest field. `V13__runtime_workflow_runtime.sql` adds six owner-owned forced-RLS tables (`workflow_definition`, `workflow_definition_step`, `workflow_instance`, `workflow_history`, `workflow_compensation`, `workflow_step_receipt`; twelve runtime tables and thirteen policies in total) with `tenant_scope` policies and least-privilege `authority_pro_runtime` grants. `JdbcWorkflowRuntime` is the sole durable workflow-state writer and preserves the ADR-0031 boundary: one durable mechanism (the option 2 outbox/inbox), one scheduler primitive (`JdbcRuntimeScheduler` refresh now includes workflow `next_action_at` through `LEAST`), and `CommandIdempotency` for lifecycle commands (`workflow.definition.publish`, `workflow.instance.start|suspend|resume|approve|reject|cancel`, version 1). Immutable versioned definitions carry publication-time handler coverage (1–64 steps, NORMAL/APPROVAL, normal optional compensation, payload 1–65536 bytes); each step is authorized by a per-step callback and fails closed (`WORKFLOW_AUTHORIZATION_DENIED`; unregistered handler `WORKFLOW_STEP_UNREGISTERED`); handler effects and a `workflow_step_receipt` commit in the handler transaction so retries and recovered workers skip an already committed effect; bounded retries/backoff reuse the production policy (8 attempts, 1 s initial delay, 5 min cap, 30 s lease) with `HANDLER_TRANSIENT`, `ATTEMPTS_EXHAUSTED` and `LEASE_EXHAUSTED`, lease tokens, expiry, recovery and stale-worker fencing, including fenced compensation completion. Lifecycle supports approval gates, suspend/resume with attempt reset, cancel, deterministic reverse-order compensation of registered normal steps (exhaustion ends as `COMPENSATION_FAILED`), persistent history and nine safe lifecycle outbox events (producer `runtime`, aggregate `workflow-instance`, payload keys `workflowKey`, `definitionVersion`, `instanceId`, `state`, optional `stepOrder` and `detail` only; no input payload or secrets). Side-effect-free simulation checks coverage, authorization and tenant isolation. `RuntimeMetrics` adds eager workflow failure and resume counters (9 counters, 5 gauges, bounded labels only, no tenant labels) and two alert rules (`AuthorityProRuntimeWorkflowFailures`, `AuthorityProRuntimeWorkflowResumes`) for eighteen total, all present in the loopback scrape. Local `check:backend` clean verify on 2026-12-24 passes 446 unit/architecture/contract tests (6 new `WorkflowDomainTest` tests plus updated `RuntimeMetricsTest`, `RuntimeP2JdbcContractTest` and `OutboxArchitectureTest` workflow write-token confinement) and 8 packaged tests, Spotless clean and JaCoCo met. Guarded `WorkflowQualification` (12 tests covering schema/RLS/grants, definition coverage/immutability/versioning, start idempotency and safe events, transient retry/exhaustion/compensation, reverse compensation, approvals/reject/cancel, suspend/resume, expired lease exhaustion, stale-worker fencing and committed-effect duplicate skip, compensation retry exhaustion, simulation isolation and authorization denial) and updated `OutboxQualification`, `CiMigrationQualification` V1–V13 and `LocalDatabase` V13 verification are wired into the CI migrations job; remote qualification passed in CI run `51643442784` at `c934dfc`. Local qualification was not executed against the shared workstation cluster; main `authority_pro` stays at V1 and was never opened; H09 stays excluded; P4–P5 are not started; no deployment occurs; real-volume acceptance stays withheld; Level D exit evidence stays NOT MET.

## Related documents

- [ADR-0006 decision record 2026-12-24](../19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md)
- [Outbox, Inbox and Idempotency](../03-CORE/OUTBOX-INBOX-IDEMPOTENCY.md)
- [Global blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md)
- [Platform ownership and dependency matrix](../16-GLOBAL-PLATFORM-BLUEPRINT/PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md)
- [ADR-0006 — Durable publication selection](ADR-0006-outbox.md)
- [ADR-0029 — Registry consolidation](ADR-0029-registry-consolidation.md)
- [ADR-0030 — Catalogue and UCC dialect](ADR-0030-catalogue-ucc-separation.md)
- [Module Runtime](../03-CORE/MODULE-RUNTIME.md)
