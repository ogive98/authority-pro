# Outbox, Inbox and Idempotency

**Document status: ACCEPTED 2026-12-24** — mechanism selected: **option 2, explicit transactional outbox with a polling dispatcher** (owner decision record [`docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`](../19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md)); the §9 owner gates are decided there in production parameters.  
**Capability status: PARTIAL — increment P1 implements the explicit durable outbox, consumer inbox, token-fenced dispatcher, audited replay and retention sweep, locally verified and remotely qualified on disposable databases; increment P2 implements the single Runtime scheduler primitive, worker identity, command idempotency and runtime observability locally and remotely qualified on disposable databases (CI run `51622161106` at `bba6878`); increment P3 implements the Runtime-root durable workflow runtime on the selected outbox/inbox and scheduler locally and remotely qualifies it on disposable databases in CI run `51643442784` at `c934dfc`; P4 production hardening is prepared (not deployed) with disposable Standard/PITR validation remotely qualified in CI run `51657387481` at `7ff5c2e`, and P5 records the bounded Level D exit evidence and release record 2026-12-24; a separate COMMANDER PBC remains NOT IMPLEMENTED; no production deployment.** The production-readiness programme (H09 excluded) authorizes increments P1–P5; the spike remains test-scoped evidence only.
**Governance: N0, approved by owner decision 2026-12-24.** Owners: runtime/persistence maintainers and reliability lead; approval authority: project owner.

## 1. Purpose, source, scope and non-scope

Specify recoverable module event delivery and duplicate-safe platform operations without promising exactly-once transport or adding unnecessary infrastructure. Locked source principles are [MASTER-BLUEPRINT](../MASTER-BLUEPRINT.md), sections 5, 6.1, 10, 22–27 and 29–30. All mechanisms are proposed under the [Core status convention](THUNDER-CORE.md), pending owner approval.

Scope: one durable publication mechanism in PostgreSQL, at-least-once delivery, tenant-safe consumers, consumer inbox transactions, command idempotency, bounded retries and recovery. This is a follow-on platform capability, not a claim that the first runnable socle already needs or contains workers.

Non-scope: business event examples, event sourcing, Kafka/RabbitMQ deployment, distributed transactions, cross-tenant fan-out, arbitrary message scripts, a global RLS bypass, a generic scheduler product, or exactly-once delivery. External irreversible side effects need their own future idempotency/reconciliation contracts.

## 2. Ownership and the unresolved durability choice

A publishing module owns event semantics and the protected state change. Runtime owns dispatch/recovery infrastructure. Each consumer owns its inbox and resulting local effects. Audit owns critical audit records and remains in the protected transaction; it is not a durable publication mechanism.

Exactly **one durable publication mechanism** must be selected after a spike and owner-approved ADR:

| Option | Strength | Required proof / cost |
|---|---|---|
| Spring Modulith durable event publications | Framework-supported transactional publication tracking may reduce custom lifecycle code | Verify selected version, persistent registry behavior, listener transaction/recovery semantics, per-consumer completion, tenant context, RLS, retries, ordering and retention; do not assume framework defaults satisfy these requirements |
| Custom transactional outbox with per-consumer delivery tracking | Explicit ownership of schema, tenant keys, claim/lease rules and operational lifecycle | Team owns race conditions, recovery, schema migrations, dispatcher correctness, duplicate handling, retention and test burden |

Recommendation: evaluate the Spring Modulith option first to minimize custom infrastructure, but select it **only if the spike proves all N0 invariants**. Otherwise propose a custom outbox and document the failed criteria and maintenance cost. This recommendation is not a selection. A plain in-memory application event publisher is not a durable alternative.

Do not run a custom outbox and Spring Modulith durable publication registry for the same event path. Double durability creates competing acknowledgements, duplicate retention and unclear recovery. A consumer inbox is compatible with either choice because it protects local effects rather than serving as a second producer publication log. A broker, if ever added, does not replace the producer's atomic write boundary.

[ADR-0006](../adr/ADR-0006-outbox.md) records this unresolved choice as PROPOSED. The spike and explicit owner decision are implementation prerequisites. A decision dossier prepared 2026-12-22 (`docs/03-CORE/OUTBOX-DECISION-DOSSIER.md`) restates these requirements, the gaps and the spike protocol outline; it selects nothing and authorizes nothing. Owner decision 2026-12-22 (option C of that dossier, §4.3): ADR-0006 and Level D are deferred; the mechanism remains unselected, no spike is authorized and no durable storage is created. **Dated update — 2026-12-24:** the owner recorded option A of `docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md` §4 — the bounded ADR-0006 spike tranche is authorized as one isolated execution lot on a disposable database (`authority_pro_ld_spike`, never the main database) and not executed; this contract stays PROPOSED and NOT IMPLEMENTED, ADR-0006 stays PROPOSED, no mechanism is selected, no durable storage or code is created by this record, and the §9 owner gates remain open (the §6 starting values are used as spike-only parameters, never as operational defaults). **Dated update — 2026-12-24 (spike executed, no mechanism selected):** the authorized bounded ADR-0006 spike was executed the same day as one isolated run (`f89ac7af-7edf-4f48-892b-7214af01c209`) on the disposable database `authority_pro_ld_spike`, created and dropped by the guarded tool `npm run spike:adr0006`; the main database was never opened and stayed at V1, other databases and protected containers were unchanged; option 1 (Spring Modulith 2.1.3 JDBC registry with a spike-only `tenant_id`/RLS adapter) PASS rows 1–5, 11, 12 and FAIL rows 6–10, option 2 (spike-owned explicit outbox) PASS all 12 rows of the dossier §5 matrix (evidence record `docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`, which lists the retained test-only evidence); ADR-0006 stays PROPOSED, no mechanism is selected, Level D stays OPEN at entry gate only and the exit evidence stays NOT MET; this contract stays PROPOSED and NOT IMPLEMENTED, no durable storage or production code exists, all §9 owner gates remain open and the spike evidence is not acceptance. **Dated update — 2026-12-24 (mechanism selected, gates decided):** under the owner instruction "fait tt apart le H09 pour passer a la production proproment" (owner answers: option 2 outbox explicite, valeurs du spike, préparer sans déployer, Standard/PITR maintenant avec volumes réels reportés), the owner selected **option 2 explicit transactional outbox** and decided the §9 owner gates in [`docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`](../19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md): production parameters 8 attempts, 1 s initial delay, 5 min delay cap, 30 s lease, 1 h publication retention, 24 h inbox retention, 1 h replay window, replay budget `MAX_ATTEMPTS × (replay_count + 1)`; explicit allowlisted consumers with independent completion state; per-tenant/aggregate/consumer ordering; audited replay; retention guards. ADR-0006 becomes ACCEPTED (option 2); this contract becomes ACCEPTED, remains NOT IMPLEMENTED, increment P1 is authorized and the main database stays at V1; H09 stays excluded.

## 3. Required spike and decision evidence

Use a technical tenant-settings-change scenario only. The spike must demonstrate:

1. Source state, critical audit and durable publication intent commit or roll back together in one PostgreSQL transaction.
2. Crash after commit and before dispatch does not lose the event; crash after consumer commit and before publisher acknowledgement causes a harmless duplicate.
3. At least two independent consumers maintain separate completion state; one consumer's success does not hide another's failure.
4. The runtime non-owner, non-superuser, `NOBYPASSRLS` role can process an authorized tenant while absent/wrong tenant context fails closed. Framework startup replay/global scans must not require a tenant bypass.
5. Concurrent workers, claim expiry, stale-worker completion, retry exhaustion, per-aggregate ordering, unknown schema handling and restart recovery satisfy sections 4–7.
6. Publication retention cannot outrun inbox retention or delete pending/parked deliveries. An upgrade/restore preserves IDs and recovery state.
7. Compatibility with chosen Spring Boot, Spring Modulith, JDBC transaction management and supported PostgreSQL versions is recorded with reproducible tests.

If a framework cannot expose safe per-tenant recovery or required ordering without unsupported internals, that is decision evidence against it, not permission to weaken RLS. No framework guarantee is assumed solely from its name.

## 4. Logical contracts and tenant-safe storage

Durable records need logical publication ID, event contract/version, publisher, verified tenant context, aggregate type/ID/sequence, server occurrence time, causation/correlation IDs and a bounded allowlisted payload. Delivery state is **per event and consumer** and includes attempt count, next eligible time, lease/fencing identity, last bounded error code and completion/parked status. These are requirements, not an instruction to create half-defined tables.

Tenant publications, delivery state, inbox and idempotency records require non-null `tenant_id`, forced RLS and appropriate tenant-qualified uniqueness. Logical inbox uniqueness is `(tenant, consumer, eventId)`. Tenant command idempotency uniqueness is `(tenant, authenticated actor, command contract, key)` plus stored company/site scope and canonical request fingerprint. Separate control-plane streams/stores require explicit authorization policy; a nullable tenant ID must not create an unrestricted stream.

Workers cannot sweep all tenant payloads using `app.platform_scope`. Proposed recovery enumerates only minimal approved work-scheduling metadata through a control-plane scheduler contract, then opens a fresh transaction for **one authorized tenant**. Any scheduler authority and service identity require separate owner approval; enumerating tenant IDs is not authorization to read their data. Until this authority model and RLS-safe scanning are implemented, durable background processing remains unavailable.

A consumer receives historical actor metadata for attribution but executes under its own approved current scope/permission policy. It validates the event schema, tenant, destination and aggregate identity before installing database context. It must not deserialize trusted classes or set tenant/user context directly from arbitrary payload text.

## 5. Producer and consumer transaction protocol

```mermaid
sequenceDiagram
    participant P as Authorized producer
    participant DB as PostgreSQL
    participant W as Tenant-scoped dispatcher
    participant C as Consumer
    P->>DB: One transaction: state + audit + durable intent
    DB-->>P: Commit
    W->>DB: Claim eligible tenant delivery with lease
    DB-->>W: Event and current claim identity
    W->>C: Deliver event at least once
    C->>DB: Begin authorized tenant transaction
    C->>DB: Claim unique inbox identity
    alt First committed consumption
        C->>DB: Apply local effects and critical audit if required
        C->>DB: Commit inbox and effects together
    else Inbox already committed
        C->>DB: No duplicate effect
    end
    C-->>W: Success after consumer commit
    W->>DB: Complete delivery only for current claim
```

For each consumer, insertion/claim of the inbox identity and all local effects must share one database transaction. A concurrent duplicate must serialize on uniqueness or an equivalent proven atomic mechanism. A rollback leaves no successful inbox marker and no effects. A previously committed marker permits a safe no-op acknowledgement, not replay of the side effect.

Do not mark the inbox complete before the effect commits or use an independent transaction for the inbox. Do not acknowledge producer delivery before consumer success is committed. A crash between consumer commit and delivery completion is expected to redeliver; this is why the inbox exists.

Delivery is **at least once**. The inbox can make a defined transactional database effect occur once within its retained deduplication scope; this is not an exactly-once delivery guarantee and does not cover an email, remote API or file write outside the transaction. Future external effects must use an idempotent destination or an additional explicitly owned delivery workflow with reconciliation.

### Boundary with future workflow engines

The [deferred workflow contracts](MODULE-RUNTIME.md#9-deferred-workflow-and-automation-contracts) build on these delivery guarantees; they do not turn an inbox, outbox or worker into a process engine. Definition versions, human tasks, timers, cancellation and compensation require their own state and ownership rules.

If an external engine is later selected, provider state and outgoing command intent commit locally before dispatch; authenticated engine notifications return through duplicate-safe owning contracts. Specify which system owns each execution fact and which local records are projections. A lost acknowledgement requires reconciliation under the same operation identity, not a second start or unreviewed compensation. The engine's history and a local read model are not two independent authorities for the same transition. This does not select a distributed transaction or introduce a second competing publication mechanism for one event path.

Engine/task identifiers, callback authentication, current worker authority, retention and recovery must preserve tenant boundaries. External completion cannot be inferred from local queue acceptance, and an external side effect cannot be rolled back by deleting a local record. The engine adapter and its recovery protocol need a separately approved spike using isolated technical fixtures; no additional service or database connection is authorized here.

## 6. Retry, lease recovery and ordering

The exact mechanism may differ by selected option, but required behavior is:

- Claim only bounded batches of eligible work. Keep claim transactions short; do not hold database locks while performing slow external work.
- A delivery has one active lease/claim identity and deadline. A worker crash allows recovery after expiry. Completion/retry updates must compare the current lease identity (or equivalent fencing/version) so a stale worker cannot acknowledge a reassigned delivery.
- Consumer inbox uniqueness remains the final protection if an expired worker and its replacement both run. Limit concurrency by tenant and consumer; a noisy tenant must not occupy every slot.
- Retry transient failures with bounded exponential backoff and jitter. Proposed starting limits for evaluation are 8 attempts, 1-second initial delay, 5-minute delay cap and a lease tied to the handler deadline. These are **not operational defaults until approved and load-tested**. Leases must be renewable/fenced if the handler can exceed their duration.
- Invalid schemas, missing consumers/permissions and deterministic contract errors are not retried indefinitely. Park the delivery with a safe reason for authorized inspection.
- Exhausted deliveries enter a durable parked/dead-letter state. Recovery requires an authorized audited action, retains the original event identity, and must not silently reset attempt history or change payload meaning.

Ordering is only **per tenant, aggregate and consumer**, where promised by the contract. The producer assigns a monotonic aggregate sequence atomically with its state revision; timestamps are not an ordering mechanism. A later sequence cannot overtake an unresolved earlier delivery for that ordered stream. A retry or parked head blocks that stream until reviewed resolution; other aggregates may proceed. A skipped message requires an explicit audited policy and must not quietly violate a consumer invariant.

No global order across aggregates, tenants or different consumers is promised. New consumer registration needs an explicit starting-position/replay policy so it does not wait forever for historical sequences it was never assigned. The spike must prove whichever ordering primitive the chosen mechanism provides or the design must reject that option.

## 7. Command idempotency

For commands that opt into idempotency, authenticate and authorize **before every first execution and replay**. A cached result is not permission to access a previously available tenant after revocation.

The client provides a bounded opaque key; the server binds it to the logical identity in section 4 and a canonical request fingerprint including scope, contract version and allowed input. Same key/same request returns a minimal committed result; same key/different request is a conflict. Concurrent equal requests must not both mutate state. The winning command writes its effect, critical audit and committed idempotency result atomically. A database rollback releases the attempt; a timeout after commit can be resolved by replay.

Do not store full sensitive requests/responses. Store only the fingerprint, safe result reference/revision and lifecycle metadata required by the contract. A completed replay still uses the current user's permissions. A command requiring external work cannot claim transactional completion merely by persisting an in-progress marker; it needs a distinct asynchronous operation contract.

Key retention and client retry windows must be approved together. After expiration, duplicates may no longer be detectable; do not imply infinite deduplication. The API must document expiration behavior. Consumer inbox retention must exceed every allowed event redelivery/replay window, including restore and manual replay; pruning requires proof that producer state and recovery policy cannot resurrect the event without a reviewed plan.

## 8. Failure, security and observability

| Failure | Required result |
|---|---|
| Producer audit/publication write fails | Roll back source change |
| Dispatcher dies before delivery | Lease expiry makes pending delivery recoverable |
| Consumer rolls back | Inbox and effects absent; eligible retry remains |
| Consumer commits but acknowledgement is lost | Redelivery produces no duplicate local effect |
| Wrong/missing tenant or worker permission | Fail closed and park/alert as appropriate; no bypass scan |
| Poison message or unsupported version | Park safely; retain minimal evidence without raw payload logs |
| Backlog grows beyond budget | Apply admission/backpressure policy and alert; never silently drop durable facts |
| Restore reintroduces old deliveries | Inbox/retention recovery plan prevents duplicate effects or requires controlled reconciliation |

Observe pending count, oldest pending age, per-consumer lag, attempts, parked count, lease expiry/reclaim, stale completion rejection, inbox duplicate hits, idempotency conflicts, dispatcher saturation and per-aggregate blocking. Use bounded contract/consumer labels. Detailed tenant investigations require authorized views, not tenant IDs as unbounded metric labels or raw payload copies in logs.

## 9. Tests, acceptance and owner gates

Required future tests are the spike matrix plus concurrent idempotent commands, equal/different payload replays, expired keys, current-permission replay denial, two-tenant RLS tests, ordering under retries, poison-head behavior, fair scheduling, inbox-retention safety, upgrades and restore fault injection.

Acceptance requires: one approved durability mechanism and no competing producer log; an approved service/scheduler authority model; complete role/table/policy design; reproducible crash/race tests; bounded retry/retention settings; safe operational recovery; and truthful at-least-once API documentation. A successful happy-path event is insufficient.

Owner gates remain the durability ADR, framework versions, consumer authorization, per-stream ordering needs, lease/deadline budgets, retry thresholds, retention/replay windows and the increment in which this capability is implemented. No code, schema migration or worker is authorized by this document alone.

**Dated note — 2026-12-24:** the twelve-row spike matrix of
`docs/03-CORE/OUTBOX-DECISION-DOSSIER.md` §5 was executed once on the
disposable database as test-scoped evidence only (record
`docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`). It does not
satisfy this section's acceptance criteria: no mechanism is selected, no
durable mechanism, worker or scheduler exists, and the required tests, owner
gates and implementation increment remain open.

**Dated note — 2026-12-24 (mechanism selected, gates decided):** the owner
selected option 2 (explicit transactional outbox) and decided the §9 gates in
`docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`: durability ADR
(ADR-0006 ACCEPTED, option 2, one mechanism, no competing log), framework
versions (unchanged pinned stack, no new framework dependency), scheduler /
service authority (tenant-safe work-scheduling metadata only, no
`app.platform_scope`; worker technology and identity decided in increment P2),
consumer authorization (explicit allowlisted consumers, current permissions,
independent per-consumer completion), per-stream ordering (tenant, aggregate
type/id, consumer), lease/deadline (30 s lease, token fencing), retry
thresholds (8 attempts, 1 s initial, 5 min cap, bounded exponential backoff
with jitter, park and audited replay with budget `MAX_ATTEMPTS × (replay_count
+ 1)`), retention/replay windows (1 h / 24 h / 1 h with inverted-window
guards), and implementation increment (production-readiness programme P1–P5,
H09 excluded; P1 implemented and remotely qualified on a disposable database).
This contract is ACCEPTED; P1 evidence exists for the publication runtime and
its disposable qualification, and P2 records the single scheduler primitive,
worker identity, command idempotency and runtime observability locally and
remotely qualified on disposable databases (CI run `51622161106` at
`bba6878`); P3 implements the Runtime-root durable workflow runtime locally on
this outbox/inbox and scheduler, remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`; P4 prepares deployment templates, secret contract, gates and disposable Standard/PITR validation (not deployed), remotely qualified in CI run `51657387481` at `7ff5c2e`; P5 records the bounded Level D exit evidence and release record while a
separate COMMANDER PBC remains NOT IMPLEMENTED; the
acceptance criteria of this section still require reproducible
crash/race tests on the production code, complete role/table/policy design and
truthful at-least-once documentation.

**Dated note — 2026-12-24 (P1 implementation recorded locally; disposable qualification passed in remote CI):** increment P1 implements this contract in production code and schema scope: `V11__runtime_durable_publication.sql` creates the owner-owned `runtime` schema (`outbox_event`, `outbox_delivery`, `inbox`, `replay_audit`, `work_schedule`) under forced RLS with least-privilege `authority_pro_runtime` grants; production code under `com.authoritypro.platform.runtime` adds the framework-free domain contract, explicit allowlisted consumer registry, transactional publisher, transactional consumer inbox and token-fenced JDBC dispatcher with head-of-stream ordering, bounded jittered backoff, deterministic and exhausted-lease parking, active-membership audited replay raising the budget without resetting attempts, and strict-cutoff retention sweep deleting only completed deliveries and orphan events. Local `check:backend` clean verify on 2026-12-24 is green with 420 unit/architecture/contract tests (15 new: `OutboxArchitectureTest` 2, `OutboxDomainTest` 5, `OutboxJdbcContractTest` 8) and 8 packaged tests, Spotless clean and JaCoCo met. Remote qualification passed on 2026-12-24 in Foundation CI run `51605181175` at commit `c06d1cd`: all five jobs green, and the CI migrations job applied and validated V1–V11 then passed the guarded 12-test `OutboxQualification` on disposable `authority_pro_ci`. The first P1 run `51604289681` at `3ba8388` failed because the V11 payload check evaluated `chr(0)` (`null character not permitted`); `c06d1cd` removed that expression since PostgreSQL text cannot contain NUL. Local qualification was not executed against the shared workstation cluster. Main `authority_pro` stays at V1 and was never opened; no framework registry runs on the production event path; H09 stays excluded; P2–P5 are not started; no deployment occurs; real-volume acceptance stays withheld; Level D exit evidence stays NOT MET.

**Dated note — 2026-12-24 (P3 durable workflow runtime implemented locally and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc` on this outbox/inbox and scheduler):** increment P3 adds the Runtime-root durable workflow runtime under ADR-0031 without changing the selected option 2 mechanism: one explicit outbox, one `JdbcRuntimeScheduler` (its refresh schedule now includes workflow minimum `next_action_at` through `LEAST`) and `CommandIdempotency` for lifecycle commands. `V13__runtime_workflow_runtime.sql` adds six owner-owned forced-RLS tables (`workflow_definition`, `workflow_definition_step`, `workflow_instance`, `workflow_history`, `workflow_compensation`, `workflow_step_receipt`; twelve runtime tables and thirteen policies in total) with `tenant_scope` policies and least-privilege `authority_pro_runtime` grants. `JdbcWorkflowRuntime` is the sole durable workflow-state writer: immutable versioned definitions with publication-time handler coverage (1–64 steps, NORMAL/APPROVAL, normal optional compensation, payload 1–65536 bytes); idempotent commands (`workflow.definition.publish`, `workflow.instance.start|suspend|resume|approve|reject|cancel`, version 1); per-step authorization callback with fail-closed denial; handler effects plus `workflow_step_receipt` in the handler transaction so retries and recovered workers skip duplicate effects; bounded retries and backoff with lease tokens, expiry, recovery and stale-worker fencing; approval gates, suspend/resume, cancel and reverse-order compensation; persistent history and nine safe lifecycle outbox events (producer `runtime`, aggregate `workflow-instance`, payload keys `workflowKey`, `definitionVersion`, `instanceId`, `state`, optional `stepOrder` and `detail` only — no step input payload or secrets); side-effect-free simulation with coverage, authorization and tenant isolation. `RuntimeMetrics` adds eager workflow-failure and workflow-resume counters (9 counters, 5 gauges, bounded labels only) and two alert rules (18 total). Local `check:backend` clean verify on 2026-12-24 passes 446 unit/architecture/contract tests (6 new `WorkflowDomainTest` tests plus updated metric/contract/architecture tests) and 8 packaged tests, Spotless clean and JaCoCo met; guarded `WorkflowQualification` (12 tests), updated `OutboxQualification`, `CiMigrationQualification` V1–V13 and `OutboxArchitectureTest` workflow write confinement are wired into the CI migrations job. Remote qualification passed on 2026-12-24 in Foundation CI run `51643442784` at `c934dfc`: all five jobs green, with the migrations job applying and validating V1–V13 and passing `CiMigrationQualification`, `OutboxQualification` and `WorkflowQualification` on disposable `authority_pro_ci`. Local qualification was not executed against the shared workstation cluster; main `authority_pro` stays at V1 and was never opened; H09 stays excluded; P4–P5 are not started; no deployment occurs; real-volume acceptance stays withheld; Level D exit evidence stays NOT MET.

**Dated note — 2026-12-24 (P2 scheduler, worker identity, command idempotency and observability implemented and remotely qualified on disposable databases):** increment P2 implements the §4/§7/§8 controls on top of P1. `V12__runtime_command_idempotency.sql` adds the owner-owned forced-RLS `runtime.command_idempotency` table keyed by `(tenant_id, actor_id, command_contract, idempotency_key)` with scope/version/fingerprint/status/retention constraints, the `tenant_scope` policy and least-privilege `SELECT/INSERT/UPDATE/DELETE` to `authority_pro_runtime`; no request or response body is stored, only the SHA-256 request fingerprint over scope, logical identity, contract, version and canonical input, an opaque result reference/revision and lifecycle metadata. `JdbcCommandIdempotency` runs one fresh tenant transaction with RLS context, calls `CommandAuthorization` before every lookup and replay (so cache never outranks revocation), claims the key atomically, applies effects, critical audit and publication plus the minimal committed result in the same transaction, replays the committed result for equal requests, rejects same-key differing version/scope/fingerprint as `IDEMPOTENCY_CONFLICT`, fails closed as `IDEMPOTENCY_RESULT_UNAVAILABLE` when missing or in-progress, releases the attempt on rollback, and deletes expired keys lazily under 24 h retention (expired keys are no longer detectable). `JdbcRuntimeScheduler` is the single scheduled primitive and sole reader/writer of `runtime.work_schedule`: metadata-only due-tenant scanning (`tenant_id`, `next_due_at`, no `app.platform_scope`), per-tenant `FOR UPDATE SKIP LOCKED`, publication upsert and budget/replay/blocked-head-aware refresh; `WorkerIdentity` binds the technical scheduler actor `00000000-0000-4000-8000-000000000001` and `SchedulerPolicy` fixes the 1 s tick and `COALESCE_RUN_ONCE_ON_RECOVERY` misfire policy. `RuntimeMetrics` exposes 7 counters (attempts, lease reclaims, stale completions, inbox duplicates, idempotency conflicts, scheduler misfires, dispatcher saturation) and 5 gauges (pending deliveries, parked deliveries, oldest pending age, consumer lag, blocked streams) with bounded `consumer`/`contract` labels and a `none` sentinel only, aggregates per-tenant snapshots and never uses a tenant identifier as a label; ten runtime alert rules were added (16 total) and `HttpBoundaryTest` verifies every family in the loopback scrape. Local `check:backend` clean verify on 2026-12-24 passes 440 unit/architecture/contract tests (20 new P2 tests: `CommandIdempotencyDomainTest` 6, `RuntimeMetricsTest` 3, `RuntimeP2JdbcContractTest` 10 and one new sampler in `OutboxArchitectureTest`) and 8 packaged tests with Spotless and JaCoCo met. Guarded `OutboxQualification` now has 16 tests and `CiMigrationQualification` validates V1–V12; both passed in the CI migrations job on disposable `authority_pro_ci` in Foundation CI run `51622161106` at commit `bba6878` on 2026-12-24 (all five jobs passed), after two fixture-only failures fixed in `62bf480` and `bba6878`. Local qualification was not executed against the shared workstation cluster; main `authority_pro` stays at V1 and was never opened; one scheduler primitive and one idempotency implementation are enforced by `OutboxArchitectureTest`; H09 stays excluded; P4–P5 are not started; no deployment occurs; real-volume acceptance stays withheld; Level D exit evidence stays NOT MET.

## Related contracts

- [Thunder Core](THUNDER-CORE.md)
- [Module Runtime](MODULE-RUNTIME.md)
- [Command, Query and Event Engine](COMMAND-QUERY-EVENT-ENGINE.md)
- [Identity and Access](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md)
- [Audit Engine](../04-PLATFORM-ENGINES/AUDIT-ENGINE.md)
- [ADR-0006 decision record 2026-12-24](../19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md)
- [ADR Template](../14-TEMPLATES/ADR-TEMPLATE.md)
