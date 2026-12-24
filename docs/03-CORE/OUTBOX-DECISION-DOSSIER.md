# ADR-0006 — Durable publication mechanism decision dossier

**Decision status:** PREPARED 2026-12-22 — verified evidence, gaps, candidate
mechanisms, spike protocol outline and a recommendation only. No mechanism is
selected and ADR-0006 stays PROPOSED. **Dated update 2026-12-24:** the owner
recorded option A of
`docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md` §4 — the bounded
spike tranche outlined in §5 is authorized as one isolated execution lot with
its inputs named in that brief §4 (test-scoped code only, disposable database
`authority_pro_ld_spike`, option 1 adapter test scope only, spike-only
parameters); the spike is authorized and NOT executed; no mechanism is
selected; Level D is OPEN at entry gate only. **Dated update 2026-12-24 (spike
executed):** the authorized bounded ADR-0006 spike was executed the same day as one isolated run (`f89ac7af-7edf-4f48-892b-7214af01c209`) on the disposable database `authority_pro_ld_spike`, created and dropped by the guarded tool `npm run spike:adr0006`; the main database was never opened and stayed at V1, other databases and protected containers were unchanged; option 1 (Spring Modulith 2.1.3 JDBC registry with a spike-only `tenant_id`/RLS adapter) PASS rows 1–5, 11, 12 and FAIL rows 6–10, option 2 (spike-owned explicit outbox) PASS all 12 rows of the dossier §5 matrix (evidence record `docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`, which lists the retained test-only evidence); ADR-0006 stays PROPOSED, no mechanism is selected, Level D stays OPEN at entry gate only and the exit evidence stays NOT MET. **Dated update 2026-12-24 (option 2 selected):** under the owner instruction "fait tt apart le H09 pour passer a la production proproment" (answers: option 2 outbox explicite; valeurs du spike; préparer sans déployer; Standard/PITR maintenant, volumes réels reportés), the owner selected **option 2 explicit transactional outbox** in the dated decision record [`docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`](../19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md); ADR-0006 becomes ACCEPTED (option 2), the §9 owner gates are decided with production parameters and Level D moves to the authorized production-readiness programme (increments P1–P5, H09 excluded; implementation was NOT IMPLEMENTED at the time of selection, main database at V1; P1 implementation and remote disposable qualification followed later on 2026-12-24 in CI run `51605181175` at `c06d1cd`; P2 followed and was remotely qualified in CI run `51622161106` at `bba6878`; **dated update 2026-12-24 (P3 local):** increment P3 implements the Runtime-root durable workflow runtime on the selected outbox/inbox and scheduler — V13 six forced-RLS workflow tables, immutable versioned definitions, idempotent lifecycle commands, per-step authorization, transactional effects receipts, lease fencing and recovery, retries/backoff, approvals, suspend/resume, cancel, reverse compensation, history, safe lifecycle outbox events and simulation — locally and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`; P4–P5 not started).
**Outcome:** owner decision 2026-12-22 — option C (defer) was recorded in
§4.3; it is superseded in part on 2026-12-24 by the option A decision above
(bounded spike authorized), by the spike execution of 2026-12-24 and by the
option 2 selection of 2026-12-24 recorded in §4.3 and in
`docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`. ADR-0006 is
ACCEPTED (option 2 explicit transactional outbox); implementation is PARTIAL —
P1, P2 and P3 are implemented and remotely qualified on disposable databases, P3
adds the Runtime-root durable workflow runtime on the selected mechanism; P4
prepares production hardening (not deployed) with disposable Standard/PITR
validation remotely qualified in CI run `51657387481` at `7ff5c2e`, and P5
records the bounded Level D exit evidence and release record (2026-12-24); a
separate COMMANDER PBC/UI remains not implemented; main database stays at V1.
**Delivery status:** DOCUMENTATION ONLY. No code, dependency, schema, migration,
worker, container, database, key or CI action was performed for this dossier.
**Dated update 2026-12-24 (spike executed):** the authorized spike was executed
as one separate test-scoped isolated lot, recorded in
`docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`.
**Document validation status:** local documentation validation green after this
dossier was added (0 errors); validation is local only and the remote CI stays
billing-blocked (run `50984626379`, recorded in the Level C exit decision
brief).

## 1. Purpose

ADR-0006 (`docs/adr/ADR-0006-outbox.md`, PROPOSED, reviewed 2026-11-17 — not an
approval date) states the requirements of durable internal event publication
and leaves exactly one choice open: the single producer durability mechanism.
ADR-0031 (`docs/adr/ADR-0031-commander-runtime-durable-publication.md`, APPROVED
2026-12-14, option A) decided the boundary — one durable mechanism owned by
Runtime, one scheduler primitive, COMMANDER owns workflow definitions,
orchestration and execution history — and names the concrete mechanism choice
as "a Level D spike under this boundary". The global blueprint §23 makes an
ADR-0006 durable mechanism selection an entry condition of Level D, beside
"C approved". This dossier restates the dated evidence, lists the gaps, sets
out the candidate mechanisms, outlines the spike any selection requires and
states the options open to the owner. It decides nothing and authorizes
nothing.

## 2. What is established (dated evidence, verified 2026-12-22)

- **ADR-0006 requirements** (`docs/adr/ADR-0006-outbox.md`, PROPOSED): atomic
  production with the protecting state change; at-least-once delivery with no
  exactly-once promise; atomic consumer effects through a unique inbox receipt
  keyed by tenant, consumer and event; completion only after consumer commit;
  concurrent claims with leases or fencing and crash recovery; bounded retries
  with observable failure/quarantine and authorized replay; per-aggregate order
  from a sequence allocated in the producer transaction and no global order;
  external HTTP, email or other non-transactional effects excluded from the
  inbox atomicity claim; tenant-scoped records under ADR-0003 with no global
  polling role and no `app.platform_scope`. "Selection remains unresolved until
  the spike meets these requirements, including recovery under concurrency."
- **ADR-0006 spike gate**: evaluate the framework registry (option 1) and the
  explicit outbox (option 2) with the same failure scenarios and
  production-equivalent RLS roles; prefer a verified framework registry only
  if it meets all requirements without bypasses or an additional competing
  publication ledger; otherwise select an explicit outbox; never persist every
  event to both; a consumer inbox is a deduplication receipt, not a second
  producer durability store.
- **ADR-0006 validation plan** (planned, not executed): crash before/after
  producer commit, during claim, before consumer commit and after effects
  commit but before acknowledgement; simultaneous duplicate delivery; rollback
  of effects and inbox together; expired leases; stale completion; retry
  exhaustion; poison-event ordering and replay; at least two workers;
  per-aggregate order; cross-tenant denial with the actual runtime roles;
  retention not permitting duplicate effects within the supported replay
  window; no business event module required.
- **ADR-0031 boundary** (APPROVED 2026-12-14, option A): one durable
  publication mechanism owned by Runtime, one scheduler primitive, single
  producer log per event path; §2 out of scope: "selecting the concrete
  mechanism ... is a named Level D spike under this boundary"; §10: "Level D
  starts only after Levels A–C are approved"; §11 open items: concrete
  mechanism (Level D spike), worker technology, state store schema, misfire
  policy.
- **Outbox/inbox contract** (`docs/03-CORE/OUTBOX-INBOX-IDEMPOTENCY.md`,
  PROPOSED): §2 exactly one durable mechanism after a spike and owner-approved
  ADR, evaluate the Spring Modulith option first but select it only if the
  spike proves all N0 invariants, else a custom outbox, never both; §3 seven
  required spike evidence items — atomic commit with state and critical audit;
  crash after commit and after consumer commit; two independent consumers with
  separate completion state; the runtime non-owner, non-superuser,
  `NOBYPASSRLS` role processes an authorized tenant while absent or wrong
  context fails closed and no startup replay or global scan requires a tenant
  bypass; concurrency, lease expiry, stale completion, retry exhaustion,
  per-aggregate order, unknown schema and restart recovery; publication
  retention cannot outrun inbox retention or delete pending or parked
  deliveries and upgrade/restore preserves IDs and recovery state; compatibility
  with the chosen Spring Boot, Spring Modulith, JDBC transaction management and
  PostgreSQL versions recorded with reproducible tests; §4 logical records and
  tenant-safe storage (non-null `tenant_id`, forced RLS, logical inbox
  uniqueness `(tenant, consumer, eventId)`, minimal approved work-scheduling
  metadata enumeration then a fresh transaction per authorized tenant;
  "Until this authority model and RLS-safe scanning are implemented, durable
  background processing remains unavailable"); §6 proposed starting limits 8
  attempts, 1-second initial delay, 5-minute delay cap and a lease tied to the
  handler deadline ("not operational defaults until approved and
  load-tested"); §9 owner gates: durability ADR, framework versions, consumer
  authorization, per-stream ordering needs, lease/deadline budgets, retry
  thresholds, retention/replay windows and the implementation increment.
- **Decision register** (`docs/00-GOVERNANCE/DECISION-MANAGEMENT.md`): the
  ADR-0006 row reads PROPOSED, PLANNED / NOT IMPLEMENTED.
- **Blueprint entry condition**
  (`docs/16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md`
  §23): Level D entry condition "C approved; ADR-0006 durable mechanism
  selected"; Level A "OPEN; H09 deferred". Level C exit was recorded
  2026-12-22 at bounded-implementation level (option A of
  `docs/18-LEVEL-C-EXTENSIBILITY/01-LEVEL-C-EXIT-DECISION-BRIEF.md`) and
  "does not open Level D by itself".
- **Backend dependency state** (`backend/pom.xml`, verified 2026-12-22):
  Spring Boot parent 4.1.2, Java 21, `spring-modulith.version` 2.1.2;
  `spring-modulith-api` is the only Modulith artifact on the runtime classpath
  and `spring-modulith-core` is test scope; no `spring-modulith-events-*`
  persistence adapter is declared.
  `backend/src/test/java/com/authoritypro/launch/PackagedSkeletonIT.java`
  forbids `spring-modulith-events-` and `spring-modulith-core-` in the packaged
  artifact (forbidden-library prefixes).
- **Repository code and schema state** (verified 2026-12-22): no outbox, inbox,
  publication, dispatcher, worker or idempotency code exists in
  `backend/src/main` or `backend/src/test`; migration files V1–V10 exist in
  `backend/src/main/resources/db/migration/` and none defines a publication,
  delivery, inbox or idempotency table; the main database stays at V1 with four
  empty technical tables and the database modes refuse it with
  `MAIN_DATABASE_NOT_QUALIFIED` (ADR-0015); the runtime role is a non-owner
  `NOSUPERUSER NOBYPASSRLS` role without DDL, context is transaction-local
  (`set_config('app.tenant_id', ..., true)`; policies read
  `current_setting('app.tenant_id', true)`), and the migration identity uses
  `SET ROLE authority_pro_owner`.
- **Existing exclusions and risks**: L08 decision D2 excludes event delivery
  from the bounded L08 acceptance as a named limitation (ABSENT, never PASS);
  risk register R-009 "Outbox ADR is PROPOSED; no worker code" is confirmed
  from source; `docs/15-FOUNDATION-9.5/FOUNDATION-9.5-ADAPTED-PLAN.md` keeps
  outbox/worker deferred (PostgreSQL candidate only, no asynchronous use case
  today); no business module exists.
- **Validation posture**: local only; remote CI is billing-blocked (run
  `50984626379`, recorded 2026-12-22); manifest `0.1.0` schema SHA-256
  `58229fe2fd3699ed3dc278da55305417041494614068b4b7954522b49c56fce7`
  untouched; five closed Modulith roots and the single
  `access -> audit::attempt-admission` edge unchanged.

## 3. Gaps — what does not exist before any selection

1. **No spike executed**: neither candidate has a dated result on any of the
   seven §3 evidence items of the outbox contract or on the ADR-0006
   validation matrix; every crash, race, lease, retry, ordering, retention and
   restore scenario is unproven.
2. **No durable schema**: no publication record, per-event per-consumer
   delivery state, inbox receipt or command idempotency store exists; any
   schema is added only after selection through ADR-0007 and applies to
   isolated disposable databases only until a separate migration decision.
3. **Option 1 open unknowns**: the persistence adapter
   (`spring-modulith-events-jdbc` or equivalent) is absent from the build and
   explicitly forbidden in the packaged artifact by `PackagedSkeletonIT`;
   compatibility of an adapter with Spring Boot 4.1.2, Spring Modulith 2.1.2,
   the JDBC transaction manager and PostgreSQL 16.15 is unverified; whether a
   framework registry can carry non-null `tenant_id` with forced RLS, whether
   completion state is per event and consumer, whether startup replay or global
   completion scans need a tenant bypass, and whether per-aggregate ordering,
   bounded retention and claim fencing are available without unsupported
   internals are all unverified; ADR-0010 defers ADR-0006's durability spike to
   L10 and selects no mechanism.
4. **Option 2 cost**: dispatcher, claims/leases/fencing, retry and backoff,
   parking, per-aggregate ordering, retention and observability would be
   designed, migrated, owned and tested in-house; no design or table exists.
5. **Worker and scheduler authority**: no scheduler primitive, worker service
   identity or scheduler authority model exists; the outbox contract requires
   separate owner approval for any scheduler authority and service identity and
   keeps durable background processing unavailable until the authority model
   and RLS-safe scanning exist.
6. **Event contracts**: event payload schema versioning, allowlisting and
   consumer compatibility rules are proposed only (command/query/event envelope
   in `docs/03-CORE/COMMAND-QUERY-EVENT-ENGINE.md`; ADR-0011: HTTP URI
   versions do not version events); no event exists. The spike uses the
   technical tenant-settings-change scenario only.
7. **Operational settings unapproved**: retry thresholds, lease deadlines and
   renewal, retention and replay windows, per-stream ordering requirements and
   backlog/backpressure policy are proposed starting values only.
8. **Level D entry not met**: the blueprint §23 condition also lists
   "C approved" (the recorded Level C exit does not open Level D by itself),
   ADR-0031 §10 requires Levels A–C approved, and Level A remains open (H09
   deferred 2026-12-12; real-volume acceptance and Standard/PITR position
   open).

## 4. Options

### 4.1 Candidate mechanisms (the choice ADR-0006 records)

| Option | Description | Strength | Required proof / cost |
|---|---|---|---|
| 1 — Spring Modulith durable event publication registry | Transactional publication tracking with framework completion state | Less custom lifecycle code | Must prove every §3 item: persistence adapter compatibility, non-null `tenant_id` with forced RLS, per-consumer completion, no global bypass scan, ordering, retention, crash and lease recovery; currently blocked by the absent adapter and the packaged forbidden-library guard; no requirement is waived by the framework name |
| 2 — Explicit transactional outbox with a polling dispatcher | Publication record stored with the state change in one PostgreSQL transaction; per-consumer delivery tracking | Direct control of schema, tenant keys, RLS, claims, retries and ordering; no new framework dependency | Team owns dispatcher, lease/fencing, retry, ordering, retention, observability and their tests |
| 3 — In-memory application events only | No durable record across the commit/crash window | Synchronous calls remain acceptable for immediate work | Rejected as the durable mechanism (ADR-0006) |
| 4 — External broker or database notifications | Broker adds infrastructure; a database change and its publication are not made atomic by it | None for durability storage | Notifications are not durable publication storage; outside the current non-scope (no Kafka/RabbitMQ deployment); not a candidate for the single producer log |

Rule unchanged: exactly one mechanism; both candidates are evaluated with the
same failure scenarios and production-equivalent RLS roles; a framework
registry is preferred only if verified without bypasses; otherwise the explicit
outbox; never two producer logs; a consumer inbox is compatible with either
choice and is not a producer log. Neither option is selected by this dossier,
and no option is disqualified on dated evidence yet: option 1 has unverified
criteria and a present packaging obstacle, option 2 an unmeasured build cost.

### 4.2 What the owner is asked to decide

- **Option A — keep ADR-0006 PROPOSED and authorize, by a separate explicit
  go naming the spike tranche, a bounded spike** comparing the two candidate
  mechanisms under the same failure scenarios on isolated disposable
  infrastructure, then select the mechanism from dated results through an
  ADR-0006 decision record. Recommended if Level D is to proceed: it is the
  only route consistent with ADR-0006 ("Selection remains unresolved until the
  spike meets these requirements") and the outbox contract §2 ("select it only
  if the spike proves all N0 invariants").
- **Option B — select a mechanism now, without a spike.** Not supportable on
  the dated evidence: no option 1 or 2 evidence exists and the ADR-0006 and
  outbox contract gates are explicit. Rejected.
- **Option C — defer ADR-0006 and Level D.** Valid: no mechanism, no schema
  and no worker until a later owner decision; nothing in the current foundation
  or in the recorded Level C exit and its named limits changes.

**Recommendation:** Option A (the bounded spike) if Level D is to be pursued;
Option C otherwise. Nothing starts from this dossier; the spike would need its
own explicit owner go naming the tranche, its scope and its inputs.

### 4.3 Recorded outcome — owner decision 2026-12-22 (option C, defer)

The owner chose option C: ADR-0006 and Level D are deferred. No mechanism is
selected, no spike is authorized or executed, and no durable schema,
dependency, worker, scheduler, service identity or code is added. ADR-0006
stays PROPOSED; the main database stays at V1 and the recorded Level C exit and
its named limits are unchanged. The evidence, gaps, candidate comparison, spike
protocol outline and inputs above remain the reference for a later decision;
re-examination is required before any durable publication work, when the Level
D entry conditions (blueprint §23, ADR-0031 §10) are considered. Option A would
then need a separate explicit owner go naming the spike tranche, its scope and
its inputs.

**Dated note — 2026-12-24:** following the owner instruction "LEVEL D", a
Level D entry decision brief was prepared
(`docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md`); it restates
this dossier's options and evidence and records no decision and authorizes
nothing. The recorded option C outcome of §4.3 stays in force until the owner
decides.

**Recorded outcome — owner decision 2026-12-24 (option A, bounded spike
authorized, not executed).** Owner instruction: "option a , et fait le
necessaire pour cloturer le socle". The owner chose option A of the Level D
entry decision brief (`docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md`
§4): the bounded Level C exit was accepted as "C approved", Level A was closed
the same day at bounded-closure level, and the bounded ADR-0006 spike tranche
outlined in §5 is authorized as one isolated execution lot with these inputs
named in that brief §4 — test-scoped spike code only (`com.authoritypro.spike`
under `backend/src/test/java/`, spike-only migrations numbered after V10 under
`backend/src/test/resources/db/spike/`, never `backend/src/main`); option 1
may add `spring-modulith-events-jdbc` in test scope only (version-managed by
`${spring-modulith.version}`, 2.1.3) with the packaged-artifact
forbidden-library guard unchanged, option 2 adds no framework dependency; one
disposable database `authority_pro_ld_spike` on the dedicated container, never
the main database; spike-only parameters (8 attempts, 1-second initial delay,
5-minute delay cap, lease tied to the handler deadline); the technical
tenant-settings-change scenario only, at least two workers and two independent
consumers, the production-equivalent runtime role, the twelve evidence rows of
§5; nothing is kept by default and retained test-only evidence must be listed
in the spike evidence record. ADR-0006 stays PROPOSED and no mechanism is
selected until a separate decision record taken from dated spike results is
approved by the owner. Level D is OPEN at entry gate only ("OPEN — ADR-0006
spike authorized"); the spike is authorized and not executed; the main database
stays at V1; the named limits of §6 and of the entry brief §5 carry unchanged.

**Dated outcome — 2026-12-24 (spike executed, no mechanism selected):** the authorized bounded ADR-0006 spike was executed the same day as one isolated run (`f89ac7af-7edf-4f48-892b-7214af01c209`) on the disposable database `authority_pro_ld_spike`, created and dropped by the guarded tool `npm run spike:adr0006`; the main database was never opened and stayed at V1, other databases and protected containers were unchanged; option 1 (Spring Modulith 2.1.3 JDBC registry with a spike-only `tenant_id`/RLS adapter) PASS rows 1–5, 11, 12 and FAIL rows 6–10, option 2 (spike-owned explicit outbox) PASS all 12 rows of the dossier §5 matrix (evidence record `docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`, which lists the retained test-only evidence); ADR-0006 stays PROPOSED, no mechanism is selected, Level D stays OPEN at entry gate only and the exit evidence stays NOT MET.
The twelve evidence rows of §5 are answered for both options in the evidence
record; the protocol outline, the named limits of §6 and the owner gates of
the outbox contract §9 are unchanged.

**Dated note — 2026-12-24 (after the option A decision):** the §5 heading
"(prepared only; not authorized)" and the version references inside §5
(Spring Boot 4.1.2, Spring Modulith 2.1.2, PostgreSQL 16.15) are historical
2026-12-22 preparation text: the spike tranche is now authorized as recorded
above, and the exact versions recorded at execution are the repository pins of
that date (Spring Boot 4.1.4, Spring Modulith 2.1.3, PostgreSQL 16.16). No
spike was executed on 2026-12-24.

**Dated note — 2026-12-24 (corrigendum after execution):** the last sentence
above ("No spike was executed on 2026-12-24.") recorded the state after the
option A decision record only. The authorized spike was then executed the same
day as one isolated run (`f89ac7af-7edf-4f48-892b-7214af01c209`) on the
disposable database `authority_pro_ld_spike`, created and dropped by the
guarded tool, the main database never opened and unchanged at V1; option 1
(Spring Modulith 2.1.3 JDBC registry with a spike-only `tenant_id`/RLS adapter)
PASS rows 1–5, 11, 12 and FAIL rows 6–10, option 2 (spike-owned explicit
outbox) PASS all 12 rows. Evidence record:
`docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`. ADR-0006
stays PROPOSED and no mechanism is selected.

**Recorded outcome — owner decision 2026-12-24 (option 2 selected).** Owner
instruction "fait tt apart le H09 pour passer a la production proproment" with
the recorded answers (option 2 outbox explicite; valeurs du spike; préparer
sans déployer; Standard/PITR maintenant, volumes réels reportés). The owner
selected **option 2 — explicit transactional outbox with a polling
dispatcher**, the single durable publication mechanism; option 1 is rejected
on the spike evidence of rows 1–12. Production parameters and the §9 owner
gates are decided in
[`docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`](../19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md):
8 attempts, 1 s initial delay, 5 min delay cap, 30 s lease, 1 h publication
retention, 24 h inbox retention, 1 h replay window, replay budget
`MAX_ATTEMPTS × (replay_count + 1)`, explicit allowlisted consumers with
independent completion state, per-tenant/aggregate/consumer ordering, token
fencing and audited replay. ADR-0006 becomes ACCEPTED (option 2); the contract
becomes ACCEPTED; increment P1 implements and remotely qualifies the durable
publication runtime on disposable databases (CI run `51605181175` at
`c06d1cd` on 2026-12-24); increment P2 then implements the single scheduler
primitive, worker identity, V12 command idempotency and bounded runtime
observability locally and remotely qualified on disposable databases on
2026-12-24 (CI run `51622161106` at `bba6878`, all five jobs passed); increment
P3 then implements the Runtime-root durable workflow runtime (V13 six forced-RLS
workflow tables, twelve runtime tables total; immutable versioned definitions,
idempotent lifecycle commands, per-step authorization, transactional effects
receipts, lease fencing and recovery, retries/backoff, approvals,
suspend/resume, cancel, reverse compensation, history, safe lifecycle outbox
events and side-effect-free simulation; 9 counters, 5 gauges, 18 alerts) locally
on 2026-12-24 and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`; the
production-readiness programme increments P1–P5 are authorized (H09 excluded); the main database
stays at V1; real-volume acceptance stays withheld until a real archive
exists; no deployment or installation is authorized.

## 5. Spike protocol outline (prepared only; not authorized)

Purpose: dated, reproducible, comparable evidence for options 1 and 2 against
the same scenarios and production-equivalent RLS roles, judged criterion by
criterion with pass/fail results.

Fixed conditions:

- Technical tenant-settings-change scenario only; no business module, business
  event, HTTP endpoint or UI.
- One isolated disposable database only; the main database stays at V1 and the
  `MAIN_DATABASE_NOT_QUALIFIED` guard stays; any spike schema through Flyway
  under ADR-0007 with the migrator identity on that disposable database only.
- Production-equivalent runtime role (non-owner, `NOSUPERUSER NOBYPASSRLS`, no
  DDL, transaction-local tenant context); at least two workers and two
  independent consumers with separate completion state; cross-tenant denial
  must fail closed.
- Same scenario matrix for both options; a framework candidate that needs a
  tenant bypass, an unsupported internal or two producer logs fails.

Evidence matrix (drawn from ADR-0006 and the outbox contract; each row one
testable check):

1. Atomic production: state change, critical audit if applicable and durable
   publication record commit or roll back together (fault before commit).
2. Crash after producer commit and before dispatch: the event is not lost.
3. Crash after consumer commit and before publisher acknowledgement: harmless
   duplicate, one effect only through the inbox.
4. Consumer rollback: inbox receipt and effects absent together; the delivery
   remains eligible.
5. Two independent consumers: separate completion state; one consumer's success
   hides no failure of the other.
6. Runtime role: authorized tenant processed; absent or wrong tenant context
   fails closed; startup replay and global scans do not need a bypass; a
   candidate requiring unrestricted registry reads fails.
7. Concurrent claims, lease expiry and stale-worker completion: fencing or
   conditional completion refuses a stale acknowledgement.
8. Retry: bounded backoff with jitter, attempt tracking, park/quarantine on
   deterministic errors and exhaustion, authorized replay retains event
   identity.
9. Per-aggregate order: a later sequence is never dispatched while an earlier
   one is pending, retrying or leased; a parked head blocks only its stream; no
   global order promised.
10. Retention and restore: publication retention cannot outrun inbox retention
    or delete pending or parked deliveries; upgrade or restore preserves IDs
    and recovery state; no duplicate effect within the replay window.
11. Compatibility: exact versions recorded (Spring Boot 4.1.2, Spring Modulith
    2.1.2 or the separately approved adapter version, JDBC transaction
    manager, PostgreSQL 16.15) with reproducible tests.
12. Two-tenant isolation and permission tests with the actual runtime roles on
    both options.

Inputs the owner go would still have to name (none is decided here):

- Location of the spike code without touching the five closed roots, the single
  edge, permissions, audit, tenancy or RLS rules, or manifest `0.1.0` (for
  example test-scoped fixtures or a separately reviewed disposable location).
- Whether option 1 may add its persistence adapter dependency to the spike
  scope and how the packaged-artifact forbidden-library guard is treated for
  that scope; option 2 adds no framework dependency.
- Disposable database name and migration numbering after V10; the retry,
  lease and retention values used as spike parameters only.
- Expected tooling/test counts, time and scope limits, and whether any file
  survives the spike.

Explicitly out of the spike: final worker or scheduler technology; production
defaults for retries, leases and retention; command idempotency beyond what the
evidence requires; business events; HTTP or UI; release or deployment.

## 6. Named limits any selection or outcome carries

- A selection resolves the mechanism only; worker technology, scheduler
  primitive authority and service identity, state store schema review and
  misfire policy stay open (ADR-0031 §11).
- A selection does not open Level D by itself: blueprint §23 also lists
  "C approved"; ADR-0031 §10 requires Levels A–C approved; Level A remains open
  (H09 deferred 2026-12-12; real-volume acceptance and Standard/PITR position
  open).
- The main database stays at V1; no V11 or other migration on main without a
  separate decision; V1–V10 exist only for isolated databases.
- No durable delivery, queue, broker, worker or business event exists; L08 D2
  keeps event delivery ABSENT as a named limitation.
- Operational settings (retry thresholds, lease/deadline budgets,
  retention/replay windows, ordering needs) remain separately gated (outbox
  contract §9).
- Validation is local only; remote CI is billing-blocked (run `50984626379`).
- No real key, anchor, signature or signed artefact is involved in this
  dossier; the recorded Level C exit and its named limits are unchanged by it.

## 7. What this dossier does not authorize

No code, dependency, pom change, schema file, migration, worker, scheduler,
service identity, HTTP endpoint, health indicator, new root, edge, named export
or manifest field, packaged resource, key or secret action, container or
database action, workflow or CI change. No spike is executed. ADR-0006 stays
PROPOSED, no mechanism is selected, the recorded Level C exit and its named
limits are unchanged and Level D is not opened.

## Related documents

- [ADR-0006 decision record 2026-12-24](../19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md)
- `docs/adr/ADR-0006-outbox.md`
- `docs/adr/ADR-0031-commander-runtime-durable-publication.md`
- `docs/03-CORE/OUTBOX-INBOX-IDEMPOTENCY.md`
- `docs/03-CORE/COMMAND-QUERY-EVENT-ENGINE.md`
- `docs/adr/ADR-0003-multi-tenancy.md`
- `docs/adr/ADR-0007-flyway.md`
- `docs/adr/ADR-0010-java-spring-versions.md`
- `docs/adr/ADR-0011-api-versioning.md`
- `docs/13-IMPLEMENTATION/IMPLEMENTATION-PHASES.md` (L09, L10)
- `docs/13-IMPLEMENTATION/MVP-BOUNDARIES.md`
- `docs/00-GOVERNANCE/DECISION-MANAGEMENT.md`
- `docs/15-FOUNDATION-9.5/CURRENT-STATE.md`
- `docs/15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md`
- `docs/15-FOUNDATION-9.5/CLOSURE-DECISION-BRIEF.md`
- `docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`
- `docs/16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md` §23
- `docs/18-LEVEL-C-EXTENSIBILITY/01-LEVEL-C-EXIT-DECISION-BRIEF.md`
- `backend/pom.xml`
- `backend/src/test/java/com/authoritypro/launch/PackagedSkeletonIT.java`
