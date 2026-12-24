# Level D entry — owner decision brief

**Decision status:** PREPARED 2026-12-24, then **OWNER DECISION RECORDED
2026-12-24 — option A of §4** (owner instruction "option a , et fait le
necessaire pour cloturer le socle"): the bounded Level C exit is accepted as
"C approved", the bounded ADR-0006 spike tranche is authorized with its inputs
named in §4 and the Level A closure is recorded the same day
(`docs/15-FOUNDATION-9.5/CLOSURE-DECISION-BRIEF.md` §6.1 item 30). Level D is
OPEN at entry gate only ("OPEN — ADR-0006 spike authorized"); ADR-0006 stays
PROPOSED, no mechanism is selected, the spike is authorized and NOT executed,
and the exit evidence stays NOT MET. **Dated update — 2026-12-24 (spike
executed, no mechanism selected):** the authorized bounded ADR-0006 spike was executed the same day as one isolated run (`f89ac7af-7edf-4f48-892b-7214af01c209`) on the disposable database `authority_pro_ld_spike`, created and dropped by the guarded tool `npm run spike:adr0006`; the main database was never opened and stayed at V1, other databases and protected containers were unchanged; option 1 (Spring Modulith 2.1.3 JDBC registry with a spike-only `tenant_id`/RLS adapter) PASS rows 1–5, 11, 12 and FAIL rows 6–10, option 2 (spike-owned explicit outbox) PASS all 12 rows of the dossier §5 matrix (evidence record `docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`, which lists the retained test-only evidence); ADR-0006 stays PROPOSED, no mechanism is selected, Level D stays OPEN at entry gate only and the exit evidence stays NOT MET. **Dated update — 2026-12-24 (option 2 selected; production-readiness programme authorized):** under the owner instruction "fait tt apart le H09 pour passer a la production proproment" (answers: option 2 outbox explicite; valeurs du spike; préparer sans déployer; Standard/PITR maintenant, volumes réels reportés), the owner selected option 2 explicit transactional outbox in [`docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`](02-ADR-0006-DECISION-RECORD.md): ADR-0006 becomes ACCEPTED (option 2), the outbox/inbox contract §9 gates are decided with production parameters equal to the spike values, Level D moves to the authorized production-readiness programme (increments P1–P5, H09 excluded, prepare without deploying, Standard/PITR designed and validated on a disposable database with real-volume acceptance withheld); implementation is NOT IMPLEMENTED and the exit evidence stays NOT MET.
**Delivery status:** DOCUMENTATION ONLY. No code, dependency, pom change,
schema file, migration, worker, scheduler, service identity, container,
database, key, CI change or spike execution was performed for this brief or
for its decision record. **Dated update — 2026-12-24 (spike executed):** the
authorized spike was then executed the same day as one separate isolated lot
under the frame of §4; the execution and its retained test-only evidence are
recorded in `docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`.
**Dated update — 2026-12-24 (option 2 selected):** the dated ADR-0006 decision
record `docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md` is
documentation only and authorizes increments P1–P5 without deploying or
touching the main database (stays at V1).
**Document validation status:** local documentation validation green after this
brief was added (0 errors); the preparation commit `93212c2` was verified by
Foundation run 51519534664 (all five jobs, 2026-12-24); the decision-record
commit `2d0db4c` was verified by Foundation run 51526062946 (all five jobs,
2026-12-24). Local documentation validation after the spike evidence record
was added reports 0 errors (129 documents, 1691 links, 12 diagrams, 413 tool
tests); the spike evidence-record commit `6a958de` was verified by Foundation
run 51569324070 (all five jobs, 2026-12-24). Local documentation validation
after the ADR-0006 decision record was added reports 0 errors (129 documents,
1691 links, 12 diagrams, 413 tool tests); the ADR-0006 decision-record commit
`4befe6a` was verified by Foundation run 51581151348 (all five jobs,
2026-12-24).

## 1. Purpose

Blueprint §23 defines Level D as "Execution and COMMANDER". Its entry
condition is "C approved; ADR-0006 durable mechanism selected"; its exit
evidence is "Controlled orchestration, simulation, monitoring, recovery and
idempotency evidence"; its current state is NOT STARTED. The archived source
blueprint lists the Level D items as: select durable event publication
mechanism; define workflow ownership; define workflow persistence; implement
controlled orchestration; implement simulation; implement monitoring; validate
recovery and idempotency.

Three dated records frame the entry gate:

- **Level C exit — owner decision 2026-12-22, option A** of
  `docs/18-LEVEL-C-EXTENSIBILITY/01-LEVEL-C-EXIT-DECISION-BRIEF.md`: Level C is
  recorded as exited at bounded-implementation level with the ten named limits
  of the brief §3; the exit "authorizes no code, key, secret, ceremony,
  deployment, migration, manifest change, dependency, workflow or CI change
  and does not open Level D by itself (blueprint §23 also requires C approved
  and an ADR-0006 durable mechanism selection, which is unresolved)".
- **ADR-0031 — APPROVED 2026-12-14, option A** of
  `docs/adr/ADR-0031-commander-runtime-durable-publication.md`: one durable
  publication mechanism owned by Runtime, one scheduler primitive in Runtime,
  COMMANDER owns workflow definitions, orchestration and execution history,
  Audit keeps the critical-audit ledger and Access keeps authorization. §10:
  "Level D starts only after Levels A–C are approved." §11 open items:
  concrete mechanism (Level D spike), worker technology, state store schema,
  misfire policy.
- **ADR-0006 — owner decision 2026-12-22, option C (defer)** of
  `docs/03-CORE/OUTBOX-DECISION-DOSSIER.md` §4.2: ADR-0006 stays PROPOSED, no
  mechanism is selected, no spike is authorized or executed, and Level D is
  not opened. Re-examination is required before any durable publication work;
  a future option A "would need a separate explicit owner go naming the spike
  tranche, its scope and its inputs".

The owner instruction "LEVEL D" of 2026-12-24 makes that re-examination
necessary. This brief states what is established, what is missing, the options
open to the owner and a recommendation. It decides nothing and authorizes
nothing.

## 2. What is established (dated state, 2026-12-22/24)

**Entry condition 1 — "C approved".** Level C was recorded as exited at
bounded-implementation level on 2026-12-22 (option A) with the ten named limits
of the exit brief §3: the eight contracts stay `À CONCEVOIR` as full contracts;
no real key, anchor, signature or signed artefact exists; no packaged catalogue
record or compatibility tuple resource exists; the five frozen manifests carry
empty `ui.contributions`; no build or CI wiring of package validation exists
beyond the test-only P8 contract test; no startup registration gate exists;
third-party packages are not admitted; nothing returns `executable: true` and
an admission never means safe, registered, installed, activated, authorized,
entitled or executable; validation was recorded local only (remote CI was
billing-blocked on that date); the gate has never admitted a real built
artefact with real trust material. The blueprint §23 row keeps "not opened for
D", and the exit decision states it does not open Level D by itself.

**Entry condition 2 — "ADR-0006 durable mechanism selected".** Unresolved.
ADR-0006 is PROPOSED and deferred (option C, 2026-12-22). The dossier §4.1
leaves two candidates, neither selected, none disqualified on dated evidence:
option 1, Spring Modulith durable event publication registry (less custom
lifecycle code, but the persistence adapter is absent, `PackagedSkeletonIT`
forbids `spring-modulith-events-` and `spring-modulith-core-` in the packaged
artifact, and non-null `tenant_id` with forced RLS, per-consumer completion, no
global bypass scan, ordering, retention, crash and lease recovery are
unverified); option 2, explicit transactional outbox with a polling dispatcher
(direct control of schema, tenant keys, RLS, claims, retries and ordering, no
new framework dependency, but the team owns dispatcher, lease/fencing, retry,
ordering, retention, observability and their tests). Options 3 (in-memory) and
4 (external broker) are rejected as the durable mechanism. The dossier §4.2
records that direct selection without a spike (option B) is not supportable on
the dated evidence; the only supportable route to a selection is option A, a
bounded spike comparing both candidates under the same failure scenarios on
isolated disposable infrastructure, then a selection through an ADR-0006
decision record.

**Level A status.** OPEN: blueprint §23 exit evidence is "H09 decision executed
or formally re-scoped, real-volume acceptance, Standard/PITR position, X-01
resolution". Dated state: H09 was formally re-scoped as deferred on 2026-12-16
(D1 option B; the machine-B drill runner kit was committed unexecuted on
2026-12-23); X-01 was decided 2026-11-30 (ADR-0015 option B, main database
stays at V1) and revisited 2026-12-23 with no reopening requested; real-volume
acceptance is withheld until a real-volume archive exists; the Standard/PITR
position stays conditional on a WAL/PITR design and hosting decision.

**Repository and schema state (verified 2026-12-22, unchanged 2026-12-24).**
Five closed Modulith roots (`access`, `audit`, `identity`, `runtime`,
`tenancy`) and the single `access -> audit::attempt-admission` edge; manifest
`0.1.0` schema SHA-256
`58229fe2fd3699ed3dc278da55305417041494614068b4b7954522b49c56fce7`. Backend
parent Spring Boot 4.1.4, Spring Modulith 2.1.3; `spring-modulith-api` is the
only Modulith artifact on the runtime classpath and `spring-modulith-core` is
test scope; no `spring-modulith-events-*` adapter is declared. No outbox,
inbox, publication, delivery, dispatcher, worker, scheduler or idempotency code
exists in `backend/src/main` or `backend/src/test`. Flyway migrations V1–V10
exist in `backend/src/main/resources/db/migration/` and none defines a
publication, delivery, inbox, idempotency or schedule table. The main database
`authority_pro` stays at V1 with four empty technical tables; the
`MAIN_DATABASE_NOT_QUALIFIED` guard (ADR-0015) stays. The runtime role is a
non-owner `NOSUPERUSER NOBYPASSRLS` role without DDL; tenant context is
transaction-local (`set_config('app.tenant_id', ..., true)`); the migration
identity uses `SET ROLE authority_pro_owner`. The dedicated container is pinned
to `postgres:16.16-alpine` by digest.

**Recorded verification state.** Backend 405 unit/architecture/contract tests
and 8 packaged integration tests (local clean verify 2026-12-21); root tool
suite 406/406; frontend 152 tests across 21 files; documentation validation
0 errors locally. Remote CI is no longer billing-blocked: runs of 2026-12-22
and 2026-12-23 passed all five jobs, the latest recorded being 51357653288 at
`ec6cc79`.

**Capability and ownership state.** Global capability status matrix: FND-15
outbox, inbox and idempotency — level C row, "NOT IMPLEMENTED; mechanism
unselected; deferred 2026-12-22 (option C, ADR-0006 stays PROPOSED)"; FND-16
durable workflow runtime, `authority.engine.commander`,
`authority.engine.workflow-runtime` and `authority.engine.worker` and
`authority.engine.scheduler` and `authority.engine.compensation-recovery` —
level D rows, NOT IMPLEMENTED (event publication: selection unresolved).
Ownership matrix §4.2 leaves COMMANDER/workflow ownership, the scheduler
primitive, queue/worker and compensation/recovery gated by "Level D ADR" and
event publication by ADR-0006.

**Contract requirements that any Level D code must satisfy.** ADR-0031 §9
requires before Level D code: failure-injection across commit boundaries;
restart recovery; duplicate-effect prevention; exactly-one-producer
architecture test; scheduler uniqueness test; tenant-isolation and permission
tests; audit-correlation test. The outbox/inbox contract
(`docs/03-CORE/OUTBOX-INBOX-IDEMPOTENCY.md`) §3 lists seven required spike
evidence items, and §4 states that "until this authority model and RLS-safe
scanning are implemented, durable background processing remains unavailable".
Its §9 owner gates: durability ADR, framework versions, consumer authorization,
per-stream ordering needs, lease/deadline budgets, retry thresholds,
retention/replay windows and the implementation increment. Source blueprint
§38 (durable workflow requirements) and §90 (COMMANDER acceptance) add the
functional expectations: persisted execution state, restart recovery, bounded
retries, idempotent operations, timeout management, cancellation, human
approval suspension and resume, delay and scheduled resume, failure states,
compensation, tenant isolation, audit correlation, resource limits, version
compatibility, execution history, and no promise of exactly-once external
effects.

## 3. Gaps — what blocks "Level D opened" today

1. **"C approved" is recorded at bounded-implementation level only.** The
   2026-12-22 decision recorded the exit, not an approval that opens D; the
   owner must decide whether the bounded exit counts as "C approved" for the
   entry condition, with its ten named limits carried unchanged.
2. **"ADR-0006 durable mechanism selected" is not met.** The 2026-12-22 option
   C deferral is in force; no mechanism is selected and no spike is authorized.
   On the dated evidence the selection requires the bounded spike first, then a
   decision record (dossier §4.2 options A and B).
3. **Level A remains open.** ADR-0031 §10 requires Levels A–C approved; H09 is
   deferred, real-volume acceptance and the Standard/PITR position are open.
   Opening Level D either waits for Level A closure or records an explicit
   owner acceptance of that deviation as a named limit.
4. **No Level D design or ADR exists.** No workflow definition, validation or
   versioning model; no runtime state store schema proposal; no worker
   technology; no scheduler primitive design or misfire policy; no queue/worker
   fencing boundary; no execution recovery or compensation boundary; no
   simulation or monitoring design. Ownership matrix §4.2 assigns each of
   these to a "Level D ADR" that does not exist.
5. **Outbox contract §9 owner gates are unapproved**: consumer authorization
   model, per-stream ordering needs, lease/deadline budgets (proposed starting
   values only: 8 attempts, 1-second initial delay, 5-minute delay cap and a
   lease tied to the handler deadline), retry thresholds, retention/replay
   windows and the implementation increment.
6. **The spike is not authorized and its inputs are unnamed** (dossier §5):
   location of the spike code without touching the five closed roots, the
   single edge, permissions, audit, tenancy, RLS rules or manifest `0.1.0`;
   whether option 1 may add its persistence adapter dependency and how the
   packaged-artifact forbidden-library guard is treated for that scope (option
   2 adds no framework dependency); disposable database name and migration
   numbering after V10; retry, lease and retention values used as spike
   parameters only; expected tooling and test counts, time and scope limits,
   and whether any file survives the spike.
7. **Nothing Level D-specific exists in code or data**: no COMMANDER or
   workflow runtime code, no durable publication mechanism, no scheduler, no
   worker identity, no execution history, no simulation, no monitoring.

## 4. Options open to the owner

### Option A — open the entry gate with the bounded ADR-0006 spike only (recommended)

1. Record that the 2026-12-22 bounded Level C exit satisfies "C approved" for
   the blueprint §23 entry condition, with its ten named limits unchanged, and
   record the Level A openness (H09 deferred; real-volume acceptance;
   Standard/PITR position) as a named limit of the opening unless Level A is
   closed first.
2. Authorize the bounded ADR-0006 spike tranche of
   `docs/03-CORE/OUTBOX-DECISION-DOSSIER.md` §5, naming its scope and inputs
   (spike location, option 1 adapter and packaged-guard treatment, disposable
   database name and migration numbering after V10, spike parameters, limits,
   and whether any file survives — none by default). The spike runs on isolated
   disposable infrastructure only, with the production-equivalent runtime role,
   the technical tenant-settings-change scenario and no business module, HTTP
   endpoint, UI, worker or scheduler technology decision.
3. ADR-0006 stays PROPOSED; the mechanism is selected only from dated spike
   results through an ADR-0006 decision record. Level D status becomes "OPEN —
   ADR-0006 spike authorized" (or "in progress" while it runs), the exit
   evidence stays NOT MET, and every later Level D increment (design dossier,
   runtime durable publication and inbox, scheduler primitive, COMMANDER
   workflow model and orchestration, monitoring, recovery, idempotency)
   requires its own explicit owner go.

This is the smallest bounded step that can actually resolve the blocking entry
condition, and its protocol and evidence matrix are already prepared (dossier
§5: twelve testable checks, fixed conditions, explicit non-goals).

### Option B — design-first opening (no spike, no code)

1. Record the entry conditions as in option A steps 1 and 3.
2. Authorize a design-only Level D preparation: COMMANDER workflow model,
   validation and versioning; the runtime durable publication boundary under
   ADR-0031 and the outbox contract; the scheduler primitive and misfire
   policy; the runtime state store schema proposal; simulation, monitoring,
   recovery and idempotency mapping; the Level D acceptance and test matrix.
3. Keep the spike deferred under the 2026-12-22 option C until a later
   explicit go. No code, dependency, schema, migration, container or database
   action.

A design dossier alone cannot satisfy "ADR-0006 durable mechanism selected";
it can precede or accompany option A.

### Option C — keep the 2026-12-22 deferral (no change)

ADR-0006 stays PROPOSED, no spike is authorized, Level D stays NOT STARTED and
not opened, and the 2026-12-22 option C record stays in force.

**Recommendation:** Option A if the owner's "LEVEL D" instruction means
starting execution work: the spike is the only supportable route to the
missing entry condition on the dated evidence. Option B if the owner prefers
design first; Option C if the deferral is kept. Nothing starts from this
brief.

**Owner decision — 2026-12-24 (option A).** Owner instruction: "option a , et
fait le necessaire pour cloturer le socle". Recorded as follows; options B and
C are not selected.

1. **"C approved" — accepted at the bounded level.** The 2026-12-22 bounded
   Level C exit record counts as "C approved" for the blueprint §23 entry
   condition, with its ten named limits unchanged (see §5). Level B stands at
   its design-level exit of 2026-12-17. Level A is recorded closed the same day
   at bounded-closure level (`docs/15-FOUNDATION-9.5/CLOSURE-DECISION-BRIEF.md`
   §6.1 item 30) with the D1–D5 decisions and named limits of 2026-12-16/17
   unchanged; the Level A openness named in §2 and §3 item 3 is superseded by
   that closure record only, its limits being carried unchanged. ADR-0031 §10
   ("Level D starts only after Levels A–C are approved") is therefore satisfied
   at the recorded bounded/design levels, and nothing beyond those levels is
   claimed.
2. **Bounded ADR-0006 spike tranche — authorized with inputs named.** The
   spike protocol outline of `docs/03-CORE/OUTBOX-DECISION-DOSSIER.md` §5 is
   authorized as one bounded isolated execution lot with these inputs
   (owner-delegated: the instruction "fait le necessaire" covers these details;
   every one is recorded here so the execution lot has a fixed frame):
   - **code location:** test scope only — a new test-only package
     `com.authoritypro.spike` under `backend/src/test/java/` (outside
     `com.authoritypro.platform` and the five closed roots), with its fixtures
     and spike-only migrations under `backend/src/test/resources/db/spike/`;
     never `backend/src/main`; the five roots, the single
     `access -> audit::attempt-admission` edge, permissions, audit, tenancy,
     RLS rules and manifest `0.1.0` (schema SHA-256 unchanged) are untouched.
   - **dependency:** option 1 may add `spring-modulith-events-jdbc` in test
     scope only, version-managed by the existing `${spring-modulith.version}`
     (2.1.3), with no change to the runtime classpath; the
     `PackagedSkeletonIT` forbidden-library guard (`spring-modulith-events-`,
     `spring-modulith-core-` in the packaged artifact) stays unchanged and is
     not weakened (test-scoped libraries do not enter the packaged artifact).
     Option 2 adds no framework dependency. No other dependency is added.
   - **database:** one new isolated disposable database
     `authority_pro_ld_spike` on the dedicated `authority-pro-postgres`
     container, created and dropped by the spike's own guarded tooling only;
     the main database `authority_pro` is never opened, its V1 state and the
     `MAIN_DATABASE_NOT_QUALIFIED` guard are unchanged. Spike migrations are
     numbered after V10 (V11+) and live only in the spike-only test location;
     `backend/src/main/resources/db/migration/` V1–V10 are unchanged.
   - **spike parameters (spike-only, never operational defaults):** 8 attempts,
     1-second initial delay, 5-minute delay cap, lease tied to the handler
     deadline (the outbox contract §6 starting values); retention/replay
     window as a spike-only parameter recorded at execution.
   - **scenario and topology:** the technical tenant-settings-change scenario
     only; at least two workers and two independent consumers; the
     production-equivalent runtime role (non-owner, `NOSUPERUSER NOBYPASSRLS`,
     transaction-local tenant context); the twelve evidence rows of dossier §5
     are the acceptance matrix; exact versions are recorded at execution with
     the repository pins of that date (Spring Boot 4.1.4, Spring Modulith
     2.1.3, PostgreSQL 16.16) — the dossier's 2026-12-22 text names its
     then-observed 4.1.2 / 2.1.2 / 16.15 and is superseded by the pins at
     execution.
   - **scope, limits and survival:** one bounded execution lot; expected
     tooling and test counts, time and scope limits recorded in the spike
     evidence record; nothing is kept in production paths by default — the
     test-scoped spike code and spike tooling may remain only if green,
     reviewed and explicitly listed in the spike evidence record as retained
     test-only evidence; no file is kept against this default without that
     listing.
   - **out of scope (unchanged from dossier §5):** final worker or scheduler
     technology, production defaults or budgets, command idempotency beyond
     evidence, business events, HTTP endpoint, UI, release or deployment.
3. **Status and sequencing.** ADR-0006 stays PROPOSED; no mechanism is
   selected until an ADR-0006 decision record is taken from dated spike
   results and separately approved by the owner. Level D status becomes "OPEN —
   ADR-0006 spike authorized"; the exit evidence stays NOT MET; every later
   Level D increment (ADR-0006 selection record, runtime durable publication
   and inbox, scheduler primitive, COMMANDER workflow model and orchestration,
   simulation, monitoring, recovery, idempotency) requires its own explicit
   owner go. This record itself executes no spike and authorizes no other
   work.

## 5. Named limits any opening carries

- The ten named limits of the Level C exit brief §3 stay unchanged; the exit
  itself authorizes no code, key, secret, ceremony, deployment, migration,
  manifest change, dependency, workflow or CI change.
- Level A stays open (H09 deferred under D1 option B; real-volume acceptance;
  Standard/PITR position) unless separately closed or explicitly deviated.
- ADR-0006 stays PROPOSED and no mechanism is selected until the spike result
  and a decision record; ADR-0031 §11 open items stay open until their own
  ADRs (worker technology, state store schema, misfire policy).
- The main database stays at V1 (four empty technical tables; no V11 or other
  migration on main without a separate decision); V1–V10 exist only for
  isolated qualification databases.
- No durable delivery, queue, broker, worker, scheduler, service identity or
  business event exists; L08 decision D2 keeps event delivery ABSENT as a
  named limitation; no exactly-once external effect is promised.
- Manifest `0.1.0`, the five closed roots, the single
  `access -> audit::attempt-admission` edge, permissions, audit, tenancy and
  RLS rules are unchanged; no business module, HTTP surface or UI is opened by
  this brief.
- Operational settings (retry thresholds, lease/deadline budgets,
  retention/replay windows, ordering needs) remain separately gated by the
  outbox contract §9.
- No real key, anchor, signature or signed artefact is involved.

**Dated note — 2026-12-24 (after the owner decision of §4):** the Level A
openness named above is superseded by the closure record of 2026-12-24
(`docs/15-FOUNDATION-9.5/CLOSURE-DECISION-BRIEF.md` §6.1 item 30): Level A is
closed at bounded-closure level on the basis of the bounded closure record
approved 2026-12-17, with the D1–D5 decisions unchanged (H09 formally
re-scoped and deferred, required before any production opening; real-volume
acceptance withheld until a real-volume archive exists; Lite only, Standard
approved policy inactive; main database at V1 under ADR-0015 option B). Those
limits and all the limits listed above stay unchanged as named limits of the
closure, of the Level D entry and of the authorized spike. The spike is
authorized and not executed; no mechanism is selected.

**Dated note — 2026-12-24 (option 2 selected, production-readiness programme
authorized):** the ADR-0006, ordering, operational-settings and "no durable
delivery" limits named above are superseded only in the respects recorded in
`docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`: option 2 explicit
transactional outbox is selected (ADR-0006 ACCEPTED), the contract §9 gates
and production parameters are decided, and increments P1–P5 of the
production-readiness programme are authorized (H09 excluded; prepare without
deploying; Standard/PITR designed and validated on a disposable database with
real-volume acceptance withheld until a real archive exists). The main
database stays at V1; no production code, schema or migration exists yet; the
Level D exit evidence stays NOT MET.

## 6. What this brief does not authorize

No code, dependency, pom change, schema file, migration, worker, scheduler,
dispatcher, service identity, container, database, backup, key, secret,
ceremony, manifest change, workflow change or CI change. No spike is
authorized or executed by this brief; no mechanism is selected; no level is
opened or exited.

## 7. Where an entry decision would be recorded

If the owner decides, the dated decision would be recorded in the header and
§4 of this brief, ADR-0006, ADR-0031 §11, the outbox dossier §4.3, the
decision register (`docs/00-GOVERNANCE/DECISION-MANAGEMENT.md`), the blueprint
§23 row and narrative, `README.md`, `docs/README.md`,
`docs/15-FOUNDATION-9.5/CURRENT-STATE.md` and
`docs/15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md`. Before that
decision this brief changes no status: Level D stays NOT STARTED and not
opened and the 2026-12-22 option C record stays in force.

**Dated note — 2026-12-24:** the owner decided option A; the decision is
recorded in the header and §4 of this brief, and its status effects are
propagated in `docs/adr/ADR-0006-outbox.md`, `docs/adr/ADR-0031-commander-runtime-durable-publication.md`,
`docs/03-CORE/OUTBOX-DECISION-DOSSIER.md`, `docs/03-CORE/OUTBOX-INBOX-IDEMPOTENCY.md`,
`docs/15-FOUNDATION-9.5/CLOSURE-DECISION-BRIEF.md` §6.1 item 30, the
decision register (`docs/00-GOVERNANCE/DECISION-MANAGEMENT.md`), the blueprint
§23 row and narrative, the capability and ownership matrices, `README.md`,
`docs/README.md`, `docs/15-FOUNDATION-9.5/CURRENT-STATE.md` and
`docs/15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md`. Level D is OPEN at
entry gate only, the bounded ADR-0006 spike is authorized and not executed,
and the 2026-12-22 option C record is superseded by this decision only; its
named limits stay in force.

**Dated note — 2026-12-24 (spike executed, no mechanism selected):** the authorized bounded ADR-0006 spike was executed the same day as one isolated run (`f89ac7af-7edf-4f48-892b-7214af01c209`) on the disposable database `authority_pro_ld_spike`, created and dropped by the guarded tool `npm run spike:adr0006`; the main database was never opened and stayed at V1, other databases and protected containers were unchanged; option 1 (Spring Modulith 2.1.3 JDBC registry with a spike-only `tenant_id`/RLS adapter) PASS rows 1–5, 11, 12 and FAIL rows 6–10, option 2 (spike-owned explicit outbox) PASS all 12 rows of the dossier §5 matrix (evidence record `docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`, which lists the retained test-only evidence); ADR-0006 stays PROPOSED, no mechanism is selected, Level D stays OPEN at entry gate only and the exit evidence stays NOT MET.
This brief's decision record is unchanged and the spike adds no authorization
beyond the lot of §4.

**Dated note — 2026-12-24 (option 2 selected):** the owner then selected
option 2 and authorized the production-readiness programme (H09 excluded) in
`docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`, with dated status
propagated to ADR-0006 (ACCEPTED), ADR-0031 §11, the outbox dossier §4.3, the
outbox/inbox contract (§2, §9), this brief, the spike evidence record, the
decision register, the blueprint §23 and product rows, the capability and
ownership matrices, `README.md`, `docs/README.md`,
`docs/15-FOUNDATION-9.5/CURRENT-STATE.md` and
`docs/15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md`. Level D is in the
authorized production-readiness programme with exit evidence NOT MET; H09
stays excluded and deferred; the main database stays at V1.

**Dated note — 2026-12-24 (P1 durable publication runtime implemented and
remotely qualified):** increment P1 adds the V11 forced-RLS `runtime` schema,
allowlisted transactional publisher, consumer inbox, token-fenced dispatcher,
audited replay and retention sweep; local `check:backend` is green with 420
unit/architecture/contract and 8 packaged tests, Spotless clean and JaCoCo met;
remote Foundation CI run `51605181175` at commit `c06d1cd` passed all five jobs
on 2026-12-24, including V1–V11 migration qualification and the 12-test
`OutboxQualification` on disposable `authority_pro_ci` (the first P1 run
`51604289681` at `3ba8388` exposed the V11 `chr(0)` payload check defect fixed
in `c06d1cd`). P2–P5 are not started; main database stays at V1; H09 stays
excluded; Level D exit evidence stays NOT MET.

**Dated note — 2026-12-24 (P2 scheduler, worker identity, command
idempotency and observability implemented locally and remotely qualified on
disposable databases):** increment P2 adds V12 forced-RLS `runtime.command_idempotency`,
`JdbcCommandIdempotency` (authorization before every lookup and replay, unique
tenant/actor/contract/key claim, atomic effects/audit/publication/minimal
result, replay, conflict on differing version/scope/fingerprint, fail-closed
unavailable, rollback release, 24 h retention), the single
`JdbcRuntimeScheduler` owning `runtime.work_schedule`, `WorkerIdentity` bound to
the technical scheduler actor, `SchedulerPolicy.PRODUCTION` (1 s tick,
coalescing misfire policy), and bounded `RuntimeMetrics` (7 counters, 5 gauges,
no tenant labels) with ten runtime alert rules (16 total). Local
`check:backend` is green with 440 unit/architecture/contract and 8 packaged
tests, Spotless clean and JaCoCo met; guarded `OutboxQualification` (16 tests)
and `CiMigrationQualification` (V1–V12) passed in remote Foundation CI run
`51622161106` at commit `bba6878` on 2026-12-24 (all five jobs passed), after
two fixture-only failures fixed in `62bf480` and `bba6878` (runs
`51620424987` and `51621403220`). P4–P5 are
not started; main database stays at V1; H09 stays excluded; Level D exit
evidence stays NOT MET.

**Dated note — 2026-12-24 (P3 Runtime-root durable workflow runtime implemented
locally and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`):** increment P3 adds V13 with six
owner-owned forced-RLS workflow tables (`workflow_definition`,
`workflow_definition_step`, `workflow_instance`, `workflow_history`,
`workflow_compensation`, `workflow_step_receipt`; twelve runtime tables total)
and least-privilege runtime grants; `JdbcWorkflowRuntime` is the sole durable
workflow-state writer with immutable versioned definitions and handler coverage,
idempotent lifecycle commands through `CommandIdempotency`, per-step
authorization, transactional effects receipts and duplicate-effect skip,
bounded retries/backoff, lease/token fencing and recovery, approval gates,
suspend/resume, cancel, reverse-order compensation, persistent history, nine
safe lifecycle outbox events without payload/secrets, and side-effect-free
simulation; `RuntimeMetrics` adds workflow failure/resume counters (9 counters,
5 gauges) and two alerts (18 total). Local `check:backend` is green with 446
unit/architecture/contract and 8 packaged tests, Spotless clean and JaCoCo met;
guarded `WorkflowQualification` (12 tests), updated `OutboxQualification`,
`CiMigrationQualification` V1–V13 and `OutboxArchitectureTest` workflow write
confinement are wired into the CI migrations job, remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`.
A separate COMMANDER PBC/UI and P4–P5 are not started; main database stays at
V1; H09 stays excluded; Level D exit evidence stays NOT MET.

## Related documents

- [ADR-0006 decision record 2026-12-24](02-ADR-0006-DECISION-RECORD.md)
- [ADR-0006 spike evidence record 2026-12-24](01-ADR-0006-SPIKE-EVIDENCE-RECORD.md)
- `docs/16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md` (§23)
- `docs/16-GLOBAL-PLATFORM-BLUEPRINT/SOURCES/GLOBAL-BLUEPRINT-2026-12-12.md` (§34–§38, §90)
- `docs/16-GLOBAL-PLATFORM-BLUEPRINT/GLOBAL-CAPABILITY-STATUS-MATRIX.md` (FND-15, FND-16)
- `docs/16-GLOBAL-PLATFORM-BLUEPRINT/PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md` (§4.2)
- `docs/adr/ADR-0006-outbox.md`, `docs/adr/ADR-0031-commander-runtime-durable-publication.md`
- `docs/03-CORE/OUTBOX-DECISION-DOSSIER.md` (§4, §5, §6)
- `docs/03-CORE/OUTBOX-INBOX-IDEMPOTENCY.md` (§2, §3, §4, §9)
- `docs/18-LEVEL-C-EXTENSIBILITY/01-LEVEL-C-EXIT-DECISION-BRIEF.md` (§3)
- `docs/00-GOVERNANCE/DECISION-MANAGEMENT.md`
- `docs/15-FOUNDATION-9.5/CURRENT-STATE.md`, `docs/15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md`
- `docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`
