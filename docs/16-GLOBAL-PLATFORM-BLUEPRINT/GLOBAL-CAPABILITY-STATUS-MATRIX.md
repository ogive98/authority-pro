# Global Capability Status Matrix

**Decision status:** EVIDENCE INVENTORY ONLY. This matrix approves nothing and
authorizes no implementation. It classifies the global target against the
repository observed at `main` / `49d7973` on 2026-12-12.

**Delivery status:** The Foundation is bounded. L02–L07 are implemented and
qualified in bounded scopes, L08 has a bounded acceptance record, H09 is
deferred, and the main database is at V1. No business module, builder,
COMMANDER runtime, AI service, marketplace or universal capability registry is
implemented.

**Dated update — 2026-12-22:** the baseline remains the repository observed at
`49d7973` on 2026-12-12. On 2026-12-22 the owner deferred durable publication
(option C of `docs/03-CORE/OUTBOX-DECISION-DOSSIER.md`): ADR-0006 stays
PROPOSED, no mechanism is selected, no spike is authorized and Level D is not
opened (see the FND-15 note).

**Dated update — 2026-12-24:** the owner recorded option A of the Level D
entry decision brief (`docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md`
§4): the bounded Level C exit is accepted as "C approved", Level A is closed
at bounded-closure level (`docs/15-FOUNDATION-9.5/CLOSURE-DECISION-BRIEF.md`
§6.1 item 30) with its named limits unchanged, and the bounded ADR-0006 spike
tranche is authorized as one isolated execution lot on a disposable database
(`authority_pro_ld_spike`) and not executed. ADR-0006 stays PROPOSED, no
mechanism is selected, Level D is OPEN at entry gate only ("OPEN — ADR-0006
spike authorized") and its exit evidence stays NOT MET; no capability row
becomes implemented and every FND-15, FND-16 and Level D row keeps its status
below (see the FND-15 note).

**Dated update — 2026-12-24 (spike executed):** the authorized bounded ADR-0006 spike was executed the same day as one isolated run (`f89ac7af-7edf-4f48-892b-7214af01c209`) on the disposable database `authority_pro_ld_spike`, created and dropped by the guarded tool `npm run spike:adr0006`; the main database was never opened and stayed at V1, other databases and protected containers were unchanged; option 1 (Spring Modulith 2.1.3 JDBC registry with a spike-only `tenant_id`/RLS adapter) PASS rows 1–5, 11, 12 and FAIL rows 6–10, option 2 (spike-owned explicit outbox) PASS all 12 rows of the dossier §5 matrix (evidence record `docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`, which lists the retained test-only evidence); ADR-0006 stays PROPOSED, no mechanism is selected, Level D stays OPEN at entry gate only and the exit evidence stays NOT MET. No capability row
becomes implemented; FND-15 stays `DOCUMENTÉ` / NOT IMPLEMENTED and the Level D
rows below keep their status.

**Dated update — 2026-12-24 (option 2 selected; production-readiness programme
authorized):** the owner selected option 2 explicit transactional outbox for
ADR-0006 (ACCEPTED; decision record
`docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`) and authorized
production-readiness increments P1–P5 under the instruction "fait tt apart le
H09 pour passer a la production proproment" (prepare without deploying;
Standard/PITR designed and validated on a disposable database with
real-volume acceptance withheld; H09 excluded). No capability row becomes
implemented: FND-15 stays `DOCUMENTÉ` / NOT IMPLEMENTED with a selected
mechanism and increment P1 authorized, and the Level D rows below keep their
status.

**Dated update — 2026-12-24 (P4 production hardening prepared, not deployed; P5 bounded Level D exit recorded):** P4 prepares template-only nginx/systemd/PostgreSQL deployment assets, secrets contract, gates and Standard/PITR design, validated only on disposable PostgreSQL 16.16 containers; P5 records the bounded Level D exit evidence, final audit and release record in `docs/19-LEVEL-D-EXECUTION/04-LEVEL-D-EXIT-EVIDENCE-AND-RELEASE-RECORD.md`. No capability row changes its principal vocabulary value; FND-15, FND-16, workflow-runtime and compensation rows keep their P3 notes while a separate COMMANDER PBC/UI, FND-14 and builders remain NOT IMPLEMENTED. No production deployment, activation, secret, real-volume acceptance or main-database move exists; main database stays at V1; H09 excluded; exit evidence bounded, not a production release.

**Dated update — 2026-12-24 (P3 Runtime-root durable workflow runtime implemented locally and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`):** increment P3 adds schema V13 with six owner-owned forced-RLS workflow tables (`workflow_definition`, `workflow_definition_step`, `workflow_instance`, `workflow_history`, `workflow_compensation`, `workflow_step_receipt`; twelve runtime tables in total) and least-privilege runtime grants; `JdbcWorkflowRuntime` is the sole durable workflow-state writer with immutable versioned definitions and handler coverage, idempotent lifecycle commands, per-step authorization, transactional effects receipts and duplicate-effect skip, bounded retries/backoff, lease/token fencing and recovery, approval gates, suspend/resume, cancel, reverse-order compensation, persistent history, nine safe lifecycle outbox events without payload/secrets, and side-effect-free simulation; `RuntimeMetrics` adds workflow failure/resume counters (9 counters, 5 gauges) and two alerts (18 total, all in the loopback scrape). Local `check:backend` is green with 446 unit/architecture/contract and 8 packaged tests, Spotless clean and JaCoCo met; guarded `WorkflowQualification` (12 tests), updated `OutboxQualification`, `CiMigrationQualification` V1–V13 and `OutboxArchitectureTest` workflow write confinement are wired into the CI migrations job, remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`. No capability row changes its vocabulary value; FND-16, the workflow-runtime row and the compensation-recovery row record the P3 Runtime-root implementation while a separate COMMANDER PBC/UI, FND-14 and builders remain NOT IMPLEMENTED; main database stays at V1; H09 excluded; P4–P5 not started; exit evidence NOT MET.

**Dated update — 2026-12-24 (P2 scheduler, worker identity, command idempotency and runtime observability implemented and remotely qualified on disposable databases):** increment P2 adds schema V12 `runtime.command_idempotency`, the single `JdbcRuntimeScheduler` owning `work_schedule`, `WorkerIdentity` and `SchedulerPolicy.PRODUCTION`, `JdbcCommandIdempotency` (authorization before lookup/replay, unique key claim, atomic minimal result, conflict/fail-closed/rollback/retention) and bounded `RuntimeMetrics` without tenant labels plus ten runtime alert rules (16 total, all in the loopback scrape). Local `check:backend` is green with 440 unit/architecture/contract and 8 packaged tests, Spotless clean and JaCoCo met; guarded `OutboxQualification` (16 tests) and `CiMigrationQualification` (V1–V12) passed in remote Foundation CI run `51622161106` at commit `bba6878` on 2026-12-24 (all five jobs passed, after two fixture-only failures fixed in `62bf480` and `bba6878`). No capability row changes its vocabulary value; FND-15 and the event-publication row record P2 locally and remotely while COMMANDER, workflow runtime, worker infrastructure and scheduler capability remain NOT IMPLEMENTED beyond the Runtime outbox primitive; main database stays at V1; H09 excluded; P4–P5 not started; exit evidence NOT MET.

**Dated update — 2026-12-24 (P1 durable publication runtime implemented and remotely qualified):** increment P1 adds V11 `runtime` schema, forced-RLS tables, allowlisted transactional publisher, consumer inbox, token-fenced dispatcher, audited replay and retention sweep; local `check:backend` is green with 420 unit/architecture/contract and 8 packaged tests, Spotless clean and JaCoCo met; remote Foundation CI run `51605181175` at commit `c06d1cd` passed all five jobs on 2026-12-24, including V1–V11 migration qualification and the 12-test `OutboxQualification` on disposable `authority_pro_ci` (the first P1 run `51604289681` at `3ba8388` exposed the V11 `chr(0)` payload check defect fixed in `c06d1cd`). No capability row changes its `DOCUMENTÉ` vocabulary value, while FND-15 and the event-publication row now record the P1 implementation; P2 worker identity, scheduler primitive, command idempotency and observability remain NOT IMPLEMENTED; main database stays at V1; H09 excluded; P4–P5 not started; exit evidence NOT MET.

**Status vocabulary:** exactly one of `EXISTANT`, `DOCUMENTÉ`, `À CONCEVOIR` or
`FUTUR`. A qualifier such as "bounded", "isolated" or "not implemented" belongs
in Notes and never replaces the principal status.

**Evidence rule:** a link to a source, test, ADR, architecture document or
validation report is required. A name, package, class or heading is not proof of
working functionality. Where evidence is unavailable, the row says
`UNKNOWN — REQUIRES VERIFICATION`.

## 1. How to read the matrix

Abbreviations used in the tables:

- `T+R` = tenant context, backend permission and RLS are mandatory.
- `PB` = PBC module manifest plus the Universal Capability Contract record.
- `RAA` = Runtime, Access and Audit contracts.
- `Fam` = one of the twelve families in the
  [global blueprint](MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md).
- `Lvl` = target evolution level A–I, not a delivery date or a current lot.

Owner names are responsibility owners, not assignments to named people. A future
business module has a "future owner" because no business ownership is approved
today. A `FUTUR` module does not become authorized because it appears here.

## 2. Foundation and platform baseline

| ID | Name | Fam | Type | Owner | Status | Evidence | Depends | Contract | Security | Lvl | Notes |
|---|---|---|---|---|---|---|---|---|---|---|---|
| FND-01 | Five closed Modulith roots and empty graph | F01 | Foundation | Runtime / architecture | EXISTANT | L02 boundary tests; [ADR-0002](../adr/ADR-0002-modular-monolith.md) | — | Modulith/ArchUnit | Server-side only | A | Bounded skeleton; one approved edge `access -> audit::attempt-admission` |
| FND-02 | Local HTTP probes and RFC 9457 errors | F01 | Foundation | Runtime | EXISTANT | L02 evidence; [API architecture](../02-ARCHITECTURE/API-ARCHITECTURE.md) | FND-01 | `/api/v1`, problem+json | Loopback, deny by default | A | Not a hosted service |
| FND-03 | Dedicated PostgreSQL, RLS and restricted role | F01 | Foundation | Tenancy / Runtime | EXISTANT | L03 isolated and main recovery evidence | FND-01 | V1–V10 migrations | Runtime `NOBYPASSRLS`; no owner bypass | A | Main database at V1 only |
| FND-04 | Critical audit, retention and tamper evidence | F01 | Foundation | Audit | EXISTANT | L04; [ADR-0018](../adr/ADR-0018-audit-retention.md); [ADR-0024](../adr/ADR-0024-audit-tamper-evidence.md); H08 | FND-03 | Audit append/read and integrity anchor | Atomic with sensitive writes; 90-day retention | A | Coverage gaps; detection is anchor-to-anchor |
| FND-05 | Identity, login, sessions, reset, lifecycle | F01 | Foundation | Identity | EXISTANT | L05; [ADR-0005](../adr/ADR-0005-sessions.md); ADR-0019–0021 | FND-03, FND-04 | Cookie session, CSRF, operator CLI | 30 min idle, 8 h absolute, 3 sessions | A | MFA, federation and social login not delivered |
| FND-06 | Access decisions, RBAC and permission catalogue | F01 | Foundation | Access | EXISTANT | L05; Access catalogue tests | FND-03, FND-05 | Permission codes, bootstrap | Deny by default; server-side | A | No full ABAC or policy engine |
| FND-07 | Tenant, company and site context | F01 | Foundation | Tenancy | EXISTANT | L03/L05; V1 | FND-03 | Tenant/company/site selectors | Membership-bound; no owner bypass | A | Site selectors not exposed by HTTP |
| FND-08 | Protected technical inventory and descriptors | F01 | Foundation | Runtime | EXISTANT | L06; manifest `0.1.0` | FND-01, FND-06 | Eleven-field manifest | Read-only; permission required | A | Static compiled catalogue; no installation or activation |
| FND-09 | Angular shell, login, scope, overview, inventory, audit, preferences | F07 | Foundation | UI platform | EXISTANT | L07; 113 tests; 11 browser journeys | FND-02, FND-05, FND-06 | `/api/v1` | Route visibility is not authorization | A | Bounded screens; not the global UI platform |
| FND-10 | Local environment, backup/restore and CI gates | F11 | Foundation | Operations | EXISTANT | L08; [ADR-0016](../adr/ADR-0016-backup-recovery-targets.md); [ADR-0017](../adr/ADR-0017-ci-security-gates.md); [ADR-0028](../adr/ADR-0028-backup-passphrase-escrow.md) | FND-03 | Backup manifest, CI jobs | Guarded operator paths | A | Same-cluster drill; H09 off-site deferred |
| FND-11 | Documentation, link, diagram and counter validation | F01 | Foundation | Documentation | EXISTANT | `npm run check:docs`; 314 tool tests | — | `validate-docs.mjs` | No secrets in docs | A | Counters updated by this addition |
| FND-12 | Contract catalogue and test OpenAPI | F01 | Documentation | Runtime / contract owners | DOCUMENTÉ | [Contract catalogue](../15-FOUNDATION-9.5/phase-2/02-CONTRACT-CATALOGUE.md) | FND-02 | 13 contract minimums | Permission and audit fields required | B | Observed endpoint table predates later slices; verify before reuse |
| FND-13 | Capability registry availability projection | F01 | Engine | Runtime + providers | À CONCEVOIR | [Module Runtime](../03-CORE/MODULE-RUNTIME.md) §12 | FND-08, FND-12 | Availability query | Discovery is not authorization | B | Bounded read-only availability projection socle implemented locally 2026-12-31 under D-04 (projection version `1.0.0`, bounded states and reasons, freshness bound up to five minutes, provider-owned declarations plus injected observation port, E1 local 671 tests + 8 IT and remote E3 in Foundation run `52941533104` at `bbcdf04`); no HTTP, schema, live health, entitlement store, package admission, startup wiring or manifest `0.1.0` change |
| FND-14 | Command, query and event engine | F01 | Engine | Runtime / providers | DOCUMENTÉ | [Command/query/event contract](../03-CORE/COMMAND-QUERY-EVENT-ENGINE.md) | FND-12 | Typed envelopes | Permission and tenant context | C | Bounded typed contract socle implemented locally 2026-12-31 (D-01/D-02; runtime domain/application only): typed command/query contracts, runtime-owned catalogue metadata, server-verified scope/actor/membership/permission/revision guards, inert tests with 654 unit/architecture/contract tests local; no generic dispatcher/reflection, no event consumer or durable event, no idempotency rollout, no HTTP/schema/manifest/dependency change, no activation or gate mapping; remotely qualified at E3 in Foundation run `52932054203` at `1e3d23e` (all five jobs green) |
| FND-15 | Outbox, inbox and idempotency | F01 | Engine | Runtime | DOCUMENTÉ | [Outbox contract](../03-CORE/OUTBOX-INBOX-IDEMPOTENCY.md); [ADR-0006](../adr/ADR-0006-outbox.md); [spike evidence record](../19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md); [ADR-0006 decision record](../19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md) | FND-14 | One durable mechanism | Tenant-scoped; no platform bypass | C | P1 implemented and remotely qualified on disposable databases 2026-12-24 (CI run `51605181175` at `c06d1cd`): V11 schema, publisher, inbox, dispatcher, replay, retention; P2 scheduler primitive, worker identity, V12 command idempotency and observability implemented locally 2026-12-24 (remotely qualified on disposable databases in CI run `51622161106` at `bba6878`); P3 Runtime-root durable workflow runtime implemented locally 2026-12-24 (V13 six workflow tables; remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`); mechanism ACCEPTED 2026-12-24 — option 2 explicit transactional outbox; §9 owner gates decided with spike values; a separate COMMANDER PBC/UI remains NOT IMPLEMENTED |
| FND-16 | Durable workflow runtime | F03 | Engine | Runtime / future COMMANDER | DOCUMENTÉ | Outbox and module-runtime contracts | FND-15 | Workflow state contract | Tenant isolation; audit correlation | D | P3 Runtime-root durable workflow runtime implemented locally 2026-12-24 (V13 schema, immutable definitions, idempotent commands, per-step authorization, effects receipts, lease fencing, approvals, suspend/resume, cancel, reverse compensation, history, safe outbox events, simulation; remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`); separate COMMANDER PBC/UI not implemented |
| FND-17 | Universal Application Model and visual composition | F01 | Model | Runtime / UI | DOCUMENTÉ | Module Runtime §10; UAM proposals | FND-12 | UAM dialect | Single authority per fact | B | NOT IMPLEMENTED |
| FND-18 | Configuration engine | F01 | Engine | Runtime / tenancy owner | DOCUMENTÉ | Configuration Engine document | FND-03 | Typed scoped configuration | No secrets in metadata | B | Bounded read-only deployment configuration socle implemented 2026-12-31 (D-03; runtime domain/application only): typed definitions, constraints, server-constructed context, explicit catalogue and guarded read for four declared runtime-owned non-secret deployment keys (`authority.http.hsts-max-age`, `authority.session.cookie-name`, `authority.session.secure`, `authority.runtime.worker-id`); fail-closed on unknown or invalid keys, tenant or company scopes, secret or sensitive definitions, missing permission, missing required values and malformed overrides; local E1 with 661 unit/architecture/contract tests and 8 packaged integration tests; no Spring or startup wiring, schema, persistence, write path, audit, HTTP/UI, cache, tenant or company settings resolution, secrets or activation; remotely qualified at E3 in Foundation run `52935419524` at `90546d6` (attempt 2 after a transient Maven wrapper download failure; remote backend 661 unit/architecture/contract tests and 8 packaged integration tests) |
| FND-19 | Policy engine and ABAC | F01 | Engine | Access | À CONCEVOIR | Access RBAC exists; policy proposals | FND-06 | Policy contract | Fail closed; no entitlement bypass | C | Bounded pure policy decision contract `1.0.0` implemented locally 2026-12-31 (D-05; access domain/application only): four new types (`PolicyDecision`, `PolicyEvaluator`, `PolicyOutcome`, `PolicyReason`); revisioned fail-closed `ALLOW`/`DENY` with bounded safe reasons behind existing `AccessDecision`/`PermissionEvaluator`; no contextual attributes, expression language, persistence, UI, route rewiring or activation; local E1 with 681 unit/architecture/contract tests and 8 packaged integration tests; remote E3 qualification passed 2026-12-31 in Foundation run `52968441335` at `de70d4d` (remote backend 681 unit, architecture and contract tests and 8 packaged integration tests, documentation 0 errors / 458 tooling tests, frontend 174 tests) |
| FND-20 | Feature flags and entitlements | F12 | Engine | Runtime + future Licensing | À CONCEVOIR | Global blueprint §5, §10.9, §33 | FND-06, FND-21 | Flag/entitlement contract | Never grants permission | H | Commercial state is distinct from authorization |
| FND-21 | Observability, health and diagnostics | F11 | Engine | Operations | EXISTANT | L02 probes; observability gate; logs | FND-02 | Health/metrics | Protected detail; no secrets | A | Health and logs only; no full tracing |
| FND-22 | AI Platform, Gateway and Agent Runtime | F04 | Platform | Future AI Platform | DOCUMENTÉ | Global blueprint §39–43 | FND-06, FND-21 | AI tool contract | Same permissions; no bypass | F | NOT IMPLEMENTED; no provider selected |
| FND-23 | Marketplace and package distribution | F10 | Platform | Future distribution platform | DOCUMENTÉ | Global blueprint §69–72 | FND-08, FND-20 | Package metadata, trust | Signature is not safety | H | NOT IMPLEMENTED |
| FND-24 | Licensing and commercial metering | F12 | Platform | Future Licensing | FUTUR | Global blueprint §72, §10.9 | FND-20 | License/entitlement contract | No privilege widening | H | NOT IMPLEMENTED; billing outside Core |

## 3. Business modules — 52 target modules

Common profile for every row unless the row overrides it: `Fam F02`, `Type
Module`, `Owner future business owner`, `Status FUTUR`, `Evidence global §45
(target only)`, `Depends RAA, PB`, `Contract PB`, `Security T+R`, `Lvl G`,
`Notes outside Core; no code, table, seed or API; 25-field module spec required`.

| ID | Name | Fam | Type | Owner | Status | Evidence | Depends | Contract | Security | Lvl | Notes |
|---|---|---|---|---|---|---|---|---|---|---|---|
| authority.business.sales | Sales | F02 | Module | Future sales owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.crm | CRM | F02 | Module | Future CRM owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.customer-management | Customer Management | F02 | Module | Future customer owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.quotation-management | Quotation Management | F02 | Module | Future sales owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.order-management | Order Management | F02 | Module | Future sales owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.contract-management | Contract Management | F02 | Module | Future contract owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.subscription-management | Subscription Management | F02 | Module | Future subscription owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Business ownership must be justified |
| authority.business.purchasing | Purchasing | F02 | Module | Future purchasing owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.supplier-management | Supplier Management | F02 | Module | Future supplier owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.procurement | Procurement | F02 | Module | Future procurement owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.receiving | Receiving | F02 | Module | Future purchasing owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.supplier-evaluation | Supplier Evaluation | F02 | Module | Future supplier owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.inventory | Inventory | F02 | Module | Future inventory owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.warehouse-management | Warehouse Management | F02 | Module | Future warehouse owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.stock-movement | Stock Movement | F02 | Module | Future inventory owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.reservation-management | Reservation Management | F02 | Module | Future inventory owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.logistics | Logistics | F02 | Module | Future logistics owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.shipping | Shipping | F02 | Module | Future logistics owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.delivery-management | Delivery Management | F02 | Module | Future logistics owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.fleet-management | Fleet Management | F02 | Module | Future fleet owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.accounting | Accounting | F02 | Module | Future accounting owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | No accounting rules in Core |
| authority.business.finance | Finance | F02 | Module | Future finance owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.cash-management | Cash Management | F02 | Module | Future finance owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.banking | Banking | F02 | Module | Future finance owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.budget-management | Budget Management | F02 | Module | Future finance owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.expense-management | Expense Management | F02 | Module | Future finance owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.fixed-asset-management | Fixed Asset Management | F02 | Module | Future finance owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.cost-accounting | Cost Accounting | F02 | Module | Future finance owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.hr | HR | F02 | Module | Future HR owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.employee-management | Employee Management | F02 | Module | Future HR owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.recruitment | Recruitment | F02 | Module | Future HR owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.leave-and-absence | Leave and Absence | F02 | Module | Future HR owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.time-and-attendance | Time and Attendance | F02 | Module | Future HR owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.payroll | Payroll | F02 | Module | Future payroll owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | No payroll rules in Core |
| authority.business.training-and-skills | Training and Skills | F02 | Module | Future HR owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.production | Production | F02 | Module | Future production owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.manufacturing | Manufacturing | F02 | Module | Future manufacturing owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.bill-of-materials | Bill of Materials | F02 | Module | Future production owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.production-planning | Production Planning | F02 | Module | Future production owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.quality-management | Quality Management | F02 | Module | Future quality owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.maintenance | Maintenance | F02 | Module | Future maintenance owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.equipment-management | Equipment Management | F02 | Module | Future maintenance owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.pos | POS | F02 | Module | Future POS owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.project-management | Project Management | F02 | Module | Future project owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.service-management | Service Management | F02 | Module | Future service owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.helpdesk | Helpdesk | F02 | Module | Future support owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.marketing | Marketing | F02 | Module | Future marketing owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.e-commerce | E-commerce | F02 | Module | Future commerce owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.rental-management | Rental Management | F02 | Module | Future rental owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.asset-management | Asset Management | F02 | Module | Future asset owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |
| authority.business.document-centric-business-management | Document-centric business management | F02 | Module | Future document owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Distinct from a document engine |
| authority.business.customer-support | Customer Support | F02 | Module | Future support owner | FUTUR | Global §45 | RAA, PB | PB | T+R | G | Common profile |

## 4. Builders and studio views

Common profile for primary builders: `Fam F05`, `Type Builder`, `Owner future
developer platform`, `Status DOCUMENTÉ`, `Evidence global §17–31`, `Depends
Runtime, UI, Access`, `Contract PB + UCC`, `Security permission + no auto-exec`,
`Lvl E`, `Notes creates governed artifacts only; no production approval`.

| ID | Name | Fam | Type | Owner | Status | Evidence | Depends | Contract | Security | Lvl | Notes |
|---|---|---|---|---|---|---|---|---|---|---|---|
| authority.builder.authority-studio | Authority Studio | F05 | Studio | Future developer platform | DOCUMENTÉ | Global §17 | Runtime, UI | PB + UCC | No unrestricted code exec | E | Integrated workspace; not a runtime |
| authority.builder.website | Website Builder | F05 | Builder | Future builder platform | DOCUMENTÉ | Global §18 | UI, CRM/Sales contracts | PB + UCC | Consumes modules, no duplication | E | NOT IMPLEMENTED |
| authority.builder.application | Application Builder | F05 | Builder | Future builder platform | DOCUMENTÉ | Global §19 | UI, Runtime | PB + UCC | Permission-aware navigation | E | NOT IMPLEMENTED |
| authority.builder.module | Module Builder | F05 | Builder | Future developer platform | DOCUMENTÉ | Global §20 | Runtime | PB | Enforces boundaries | E | NOT IMPLEMENTED |
| authority.builder.functionality | Functionality Builder | F05 | Builder | Future developer platform | DOCUMENTÉ | Global §21 | Runtime, UI | PB + UCC | Declares owner and permissions | E | NOT IMPLEMENTED |
| authority.builder.data-entity | Data and Entity Builder | F05 | Builder | Future developer platform + data owners | DOCUMENTÉ | Global §22 | Runtime, data owners | Data contract | No automatic migration | E | NOT IMPLEMENTED |
| authority.builder.api-backend | API and Backend Builder | F05 | Builder | Future developer platform | DOCUMENTÉ | Global §23 | Runtime, Access | OpenAPI + UCC | No unprotected admin API | E | NOT IMPLEMENTED |
| authority.builder.form-survey | Form and Survey Builder | F05 | Builder | UI platform + future builder | DOCUMENTÉ | Global §24 | UI | UI schema | Server validation | E | NOT IMPLEMENTED |
| authority.builder.workflow | Workflow Builder | F05 | Builder | Future COMMANDER owner | DOCUMENTÉ | Global §25 | COMMANDER | Workflow contract | No generic event/security ownership | E | NOT IMPLEMENTED |
| authority.builder.ai-agent | AI Agent Builder | F05 | Builder | Future AI Platform | DOCUMENTÉ | Global §26 | AI Gateway | Agent contract | Explicit tools and budget | F | NOT IMPLEMENTED |
| authority.builder.dashboard-report | Dashboard and Report Builder | F05 | Builder | Future reporting/UI owners | DOCUMENTÉ | Global §27 | Data owners, UI | Report contract | Tenant-aware views | E | NOT IMPLEMENTED |
| authority.builder.document-template | Document and Template Builder | F05 | Builder | Future document/template owners | DOCUMENTÉ | Global §28 | Document/template engines | Template contract | No embedded secrets | E | NOT IMPLEMENTED |
| authority.builder.ui-design-system | UI and Design System Builder | F05 | Builder | UI platform | DOCUMENTÉ | Global §29 | UI | UI token/schema | Accessibility and RTL | E | NOT IMPLEMENTED |
| authority.builder.integration | Integration Builder | F05 | Builder | Future Integration Platform | DOCUMENTÉ | Global §30 | Integration | Connector contract | Credential references only | E | NOT IMPLEMENTED |
| authority.builder.test-simulation | Test and Simulation Builder | F05 | Builder | Future Quality platform | DOCUMENTÉ | Global §31 | Quality, Runtime | Test evidence contract | Isolated test data | E | NOT IMPLEMENTED |
| authority.studio.application | Application Studio view | F05 | Studio view | Future developer platform | DOCUMENTÉ | A-STUDIOS trace | Same model | UAM | Same validators | E | View, not a separate runtime |
| authority.studio.data | Data Studio view | F08 | Studio view | Future developer platform | DOCUMENTÉ | A-STUDIOS trace | Same model | UAM | Data ownership | E | View, not a separate runtime |
| authority.studio.process | Process Studio view | F03 | Studio view | Future COMMANDER | DOCUMENTÉ | A-STUDIOS trace | COMMANDER | Workflow contract | No direct DB | E | View, not a separate runtime |
| authority.studio.interface | Interface Studio view | F07 | Studio view | UI platform | DOCUMENTÉ | A-STUDIOS trace | UI | UI schema | Server authorization | E | View, not a separate runtime |
| authority.studio.integration | Integration Studio view | F06 | Studio view | Future Integration | DOCUMENTÉ | A-STUDIOS trace | Integration | Connector contract | Scoped credentials | E | View, not a separate runtime |
| authority.studio.intelligence | Intelligence Studio view | F08 | Studio view | Future Data/AI | DOCUMENTÉ | A-STUDIOS trace | Analytics/AI | Analytics/AI contract | Privacy and evaluation | F | View, not a separate runtime |

## 5. Engine responsibilities — 64 targets

Statuses with a bounded slice remain `EXISTANT`; the target remains documented
in Notes. `À CONCEVOIR` means the target exists but approved design, ownership or
contract is insufficient. `FUTUR` means deferred.

| ID | Name | Fam | Type | Owner | Status | Evidence | Depends | Contract | Security | Lvl | Notes |
|---|---|---|---|---|---|---|---|---|---|---|---|
| authority.engine.module-runtime | Module Runtime | F01 | Engine | Runtime | EXISTANT | L02/L06 | — | Manifest `0.1.0` | Compiled first-party | A | Bounded static catalogue |
| authority.engine.module-registry | Module Registry | F01 | Engine | Runtime | EXISTANT | L06 inventory | Runtime | Manifest `0.1.0` | Read-only | A | Static projection |
| authority.engine.capability-registry | Capability Registry | F01 | Engine | Runtime + providers | À CONCEVOIR | Module Runtime §12 | FND-08 | Availability query | Discovery is not grant | B | No live availability |
| authority.engine.contract-registry | Contract Registry | F01 | Engine | Runtime + contract owners | DOCUMENTÉ | Contract catalogue | FND-12 | Contract schemas | Versioned | B | No registry service |
| authority.engine.metadata | Metadata Engine | F01 | Engine | Runtime | DOCUMENTÉ | UAM/metadata proposals | FND-17 | Catalogue record | No hidden executable payload | B | No field approval yet |
| authority.engine.configuration | Configuration Engine | F01 | Engine | Runtime / tenancy | DOCUMENTÉ | Configuration Engine | FND-03 | Typed scoped config | No secrets in metadata | B | Environment only |
| authority.engine.policy | Policy Engine | F01 | Engine | Access | DOCUMENTÉ | Access/Policy proposals | FND-06 | Policy contract | Fail closed | C | RBAC only now |
| authority.engine.feature-entitlement | Feature Flag and Entitlement | F12 | Engine | Runtime + future Licensing | À CONCEVOIR | Global §5, §15 | FND-20 | Flag/entitlement | Never grants permission | H | No implementation |
| authority.engine.version-compatibility | Version and Compatibility Manager | F01 | Engine | Runtime | DOCUMENTÉ | Module Runtime §7 | FND-08 | Exact versions | Fail closed | B | Exact-version checks only |
| authority.engine.dependency-resolver | Dependency Resolver | F01 | Engine | Runtime | DOCUMENTÉ | Module Runtime §7 | FND-08 | Dependency descriptor | No auto-install | B | Static validation only |
| authority.engine.lifecycle | Lifecycle Manager | F01 | Engine | Runtime | DOCUMENTÉ | Module Runtime §9 | FND-08 | Lifecycle contract | No silent deletion | C | No transitions |
| authority.engine.commander | COMMANDER | F03 | Engine | Future COMMANDER | DOCUMENTÉ | Global §34–38 | FND-15, FND-16 | Workflow contract | Tenant/audit/permission | D | NOT IMPLEMENTED — no separate COMMANDER PBC/UI; the Runtime-root durable workflow runtime is implemented locally under P3 |
| authority.engine.workflow-runtime | Durable Workflow Runtime | F03 | Engine | Runtime execution | DOCUMENTÉ | Outbox; Global §38 | FND-15 | Execution state | Tenant isolation | D | P3 Runtime-root durable workflow runtime implemented locally 2026-12-24 and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`: V13 six forced-RLS tables, immutable versioned definitions, idempotent lifecycle commands, per-step authorization, transactional effects receipts, lease fencing and recovery, retries/backoff, approvals, suspend/resume, cancel, reverse compensation, history, safe outbox events and simulation |
| authority.engine.event-publication | Event Publication Infrastructure | F01 | Engine | Runtime | DOCUMENTÉ | Outbox; ADR-0006 | FND-15 | One mechanism | No competing log | D | Mechanism ACCEPTED 2026-12-24 — option 2 explicit transactional outbox (ADR-0006 ACCEPTED; spike 2026-12-24 evidence only); P1 durable publication runtime implemented and remotely qualified on disposable databases 2026-12-24 (CI run `51605181175` at `c06d1cd`); P2 worker identity, single scheduler primitive, V12 command idempotency and bounded observability implemented locally 2026-12-24 (remotely qualified on disposable databases in CI run `51622161106` at `bba6878`); P3 workflow runtime built on it locally 2026-12-24 (remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`) |
| authority.engine.worker | Worker Infrastructure | F01 | Engine | Runtime | À CONCEVOIR | Outbox proposals | FND-15 | Worker lease/fence | No platform bypass | D | NOT IMPLEMENTED as a separate capability; P2 `WorkerIdentity` and token-fenced worker execution exist inside the Runtime outbox primitive (locally and remotely qualified 2026-12-24) |
| authority.engine.scheduler | Scheduler | F01 | Engine | Runtime | À CONCEVOIR | Outbox proposals | FND-15 | Schedule contract | Tenant-scoped | D | No duplicate scheduler; P2 `JdbcRuntimeScheduler` single primitive exists inside Runtime (locally and remotely qualified 2026-12-24), P3 refresh covers workflow next actions |
| authority.engine.rules | Rules Engine | F03 | Engine | Future rule owners | FUTUR | Global §33 | Business owners | Rule contract | No direct DB | G | Business rules stay in modules |
| authority.engine.formula | Formula Engine | F03 | Engine | Future shared engine | À CONCEVOIR | Global §33 | UCC | Formula contract | Bounded expression | C | No expression language selected |
| authority.engine.data-transformation | Data Transformation Engine | F03 | Engine | Data owners / Runtime | DOCUMENTÉ | Global §33 | UCC | Transform contract | Bounded input/output | C | NOT IMPLEMENTED |
| authority.engine.compensation-recovery | Compensation and Recovery | F03 | Engine | Runtime execution | DOCUMENTÉ | Outbox; Global §38 | FND-15 | Compensation contract | No false rollback | D | NOT IMPLEMENTED as a separate capability; P3 Runtime-root workflow runtime implements deterministic reverse-order compensation of registered normal steps, retry exhaustion (`COMPENSATION_FAILED`), lease fencing and crash/recovery locally 2026-12-24 (remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`) |
| authority.engine.document | Document Engine | F03 | Engine | Future document owner | DOCUMENTÉ | Global §33 | Storage/Integration | Document contract | Scoped documents | E | NOT IMPLEMENTED |
| authority.engine.template | Template Engine | F03 | Engine | Future template owner | DOCUMENTÉ | Global §33 | Document | Template contract | Escaping, no secrets | E | NOT IMPLEMENTED |
| authority.engine.notification | Notification Engine | F03 | Engine | Future notification owner | DOCUMENTÉ | Global §33 | Communication | Notification contract | Permission-filtered | E | NOT IMPLEMENTED |
| authority.engine.communication | Communication Engine | F03 | Engine | Future communication owner | À CONCEVOIR | Global §33 | Adapters | Channel contract | Bounded recipients | E | NOT IMPLEMENTED |
| authority.engine.media | Media Engine | F03 | Engine | Future media owner | À CONCEVOIR | Global §33 | Storage | Media contract | Classification | E | NOT IMPLEMENTED |
| authority.engine.signature | Signature Engine | F03 | Engine | Future signature owner | FUTUR | Global §33 | Document/Audit | Signature contract | Provenance not safety | H | NOT IMPLEMENTED |
| authority.engine.print-hardware | Print and Hardware Integration | F06 | Engine | Integration/device owner | DOCUMENTÉ | Global §33, §51 | Hardware gateway | Device contract | Authorized devices | E | NOT IMPLEMENTED |
| authority.engine.search | Search Engine | F08 | Engine | Search provider + data owners | DOCUMENTÉ | Global §33 | Data owners | Search contract | Permission-filtered index | C | NOT IMPLEMENTED |
| authority.engine.data-catalog | Data Catalog | F08 | Engine | Future Data Platform | DOCUMENTÉ | Global §54 | Data owners | Catalog contract | No raw data copy | I | NOT IMPLEMENTED |
| authority.engine.data-quality | Data Quality Engine | F08 | Engine | Data owners | À CONCEVOIR | Global §54 | Data owners | Quality contract | Scoped checks | I | NOT IMPLEMENTED |
| authority.engine.data-lineage | Data Lineage | F08 | Engine | Data owners | DOCUMENTÉ | Global §56 | Data owners | Lineage contract | Metadata only | I | NOT IMPLEMENTED |
| authority.engine.mdm | Master Data Management | F08 | Engine | Future Data Platform | DOCUMENTÉ | Global §54 | Data owners | MDM contract | Ownership conflicts | I | NOT IMPLEMENTED |
| authority.engine.import-export | Import/Export Engine | F08 | Engine | Data owners | DOCUMENTÉ | Global §54 | UCC | Portability contract | No secrets, validation | E | NOT IMPLEMENTED |
| authority.engine.analytics | Analytics Engine | F08 | Engine | Future analytics owner | À CONCEVOIR | Global §57 | Data owners | Analytics contract | Aggregated access | I | NOT IMPLEMENTED |
| authority.engine.reporting | Reporting Engine | F08 | Engine | Future reporting owner | DOCUMENTÉ | Global §33 | Data owners | Report contract | Tenant-aware | E | NOT IMPLEMENTED |
| authority.engine.knowledge-graph | Knowledge Graph | F08 | Engine | Future knowledge owner | FUTUR | Global §57 | Data/AI | Graph contract | Scoped retrieval | I | NOT IMPLEMENTED |
| authority.engine.predictive | Predictive Engine | F08 | Engine | Future AI/data owner | FUTUR | Global §57 | AI Gateway | Prediction contract | Not an action | I | NOT IMPLEMENTED |
| authority.engine.api-gateway | API Gateway | F06 | Engine | Platform HTTP boundary / future gateway | EXISTANT | Spring HTTP boundary | FND-02 | `/api/v1` | Auth, CSRF, headers | A | Bounded boundary, not a gateway product |
| authority.engine.connector-framework | Connector Framework | F06 | Engine | Future Integration | DOCUMENTÉ | Global §51 | Integration | Connector contract | Allowlist, secrets | C | NOT IMPLEMENTED |
| authority.engine.webhook | Webhook Management | F06 | Engine | Future Integration | DOCUMENTÉ | Global §51 | Integration | Webhook contract | Authenticity, replay | C | NOT IMPLEMENTED |
| authority.engine.event-bridge | Event Bridge | F06 | Engine | Runtime + Integration | DOCUMENTÉ | Global §51 | FND-15 | Event contract | No new producer log | D | NOT IMPLEMENTED |
| authority.engine.protocol-adapters | Protocol Adapters | F06 | Engine | Integration | DOCUMENTÉ | Global §51; A-PROTOCOLS | Integration | Adapter contract | Bounded XML/JSON | C | NOT IMPLEMENTED |
| authority.engine.synchronization | Synchronization Engine | F06 | Engine | Integration + data owners | DOCUMENTÉ | Global §53 | Data owners | Sync contract | Per-resource conflicts | I | NOT IMPLEMENTED |
| authority.engine.hardware-gateway | Hardware Gateway | F06 | Engine | Integration/device owner | DOCUMENTÉ | Global §51 | Integration | Device contract | Local agent trust | E | NOT IMPLEMENTED |
| authority.engine.external-app-registry | External Application Registry | F06 | Engine | Integration | À CONCEVOIR | Global §51 | Integration | External app contract | Scoped credentials | C | NOT IMPLEMENTED |
| authority.engine.ai-gateway | AI Gateway | F04 | Engine | Future AI Platform | DOCUMENTÉ | Global §39 | Access/Audit | AI tool contract | No bypass; quotas | F | NOT IMPLEMENTED |
| authority.engine.model-registry | Model Registry | F04 | Engine | Future AI Platform | DOCUMENTÉ | Global §39 | AI Gateway | Model contract | Provider credentials | F | NOT IMPLEMENTED |
| authority.engine.ai-context | AI Context Manager | F04 | Engine | Future AI Platform | DOCUMENTÉ | Global §39 | AI Gateway | Context contract | Data classification | F | NOT IMPLEMENTED |
| authority.engine.ai-tool-registry | AI Tool Registry | F04 | Engine | Future AI Platform | DOCUMENTÉ | Global §39, §42 | UCC | Tool contract | Same permissions | F | NOT IMPLEMENTED |
| authority.engine.agent-runtime | Agent Runtime | F04 | Engine | Future AI Platform | DOCUMENTÉ | Global §42 | AI Gateway | Agent contract | Autonomy/budget/audit | F | NOT IMPLEMENTED |
| authority.engine.ai-governance | AI Governance | F04 | Engine | Future AI Platform + Security | DOCUMENTÉ | Global §39 | AI Gateway | Governance contract | Evaluation/privacy | F | NOT IMPLEMENTED |
| authority.engine.ai-metering | AI Cost and Usage Metering | F04 | Engine | Future AI + Operations | À CONCEVOIR | Global §39 | AI Gateway | Metering contract | Privacy-safe labels | F | NOT IMPLEMENTED |
| authority.engine.knowledge-retrieval | Knowledge Retrieval | F04 | Engine | Future AI/data owner | DOCUMENTÉ | Global §39 | Data owners | Retrieval contract | Authorized context | F | NOT IMPLEMENTED |
| authority.engine.ai-evaluation | AI Evaluation and Testing | F04 | Engine | Future AI/Quality | DOCUMENTÉ | Global §39 | AI Gateway | Evaluation contract | Adversarial tests | F | NOT IMPLEMENTED |
| authority.engine.observability | Observability | F11 | Engine | Operations | EXISTANT | Health/logs; observability gate | FND-02 | Metrics/logs | Redaction | A | No full tracing |
| authority.engine.health | Health Management | F11 | Engine | Operations | EXISTANT | L02 probes | FND-02 | Health contract | Protected detail | A | Probes only |
| authority.engine.backup-restore | Backup and Restore | F11 | Engine | Operations | EXISTANT | L08; ADR-0016/0028 | FND-03 | Backup manifest | Sealed passphrase | A | Demo/same-cluster; H09 deferred |
| authority.engine.recovery | Recovery | F11 | Engine | Operations | EXISTANT | Restore drill | Backup | Recovery procedure | Guarded operator | A | Same-cluster only |
| authority.engine.deployment | Deployment | F11 | Engine | Operations | EXISTANT | Local profiles; ADR-0013 | FND-02 | Profile contract | No production claim | A | Local profiles only |
| authority.engine.update-management | Update Management | F11 | Engine | Operations | FUTUR | Global §66 | Deployment | Update contract | Signed/provenanced | H | NOT IMPLEMENTED |
| authority.engine.resource-governance | Resource Governance | F11 | Engine | Operations | À CONCEVOIR | Global §68 | Runtime | Budget contract | Bounded execution | C | No budgets implemented |
| authority.engine.diagnostics | Diagnostics | F11 | Engine | Operations | EXISTANT | Health/logs | FND-02 | Diagnostic contract | Redaction | A | Bounded; no forensics |
| authority.engine.incident | Incident Management | F11 | Engine | Operations | FUTUR | Global §33 | Diagnostics | Incident contract | Evidence handling | I | NOT IMPLEMENTED |
| authority.engine.controlled-repair | Controlled Repair | F11 | Engine | Operations + Security | FUTUR | Global §63 | Diagnostics | Repair contract | Approval required | I | NOT IMPLEMENTED |

## 6. Applications, portals, sector packs and country packs

Common profile for applications and portals: family F07; type Application or
Portal; owner future product owner; status FUTUR except the bounded main shell;
evidence global §48–49; depends on FND-05, FND-06, FND-09; contract `/api/v1`
plus UCC; security T+R; level E; notes: consumes capabilities, owns no business
rule.

| ID | Name | Fam | Type | Owner | Status | Evidence | Depends | Contract | Security | Lvl | Notes |
|---|---|---|---|---|---|---|---|---|---|---|---|
| authority.application.main | Main Authority Pro application | F07 | Application | Product/UI | EXISTANT | L07 bounded shell | FND-05, FND-06, FND-09 | `/api/v1` | T+R | A | Bounded; not global UI |
| authority.application.pwa | PWA | F07 | Application | Future product | FUTUR | Global §48 | Main app | `/api/v1` | T+R | E | NOT IMPLEMENTED |
| authority.application.mobile | Mobile application | F07 | Application | Future product | FUTUR | Global §48 | Main app | `/api/v1` | T+R | E | NOT IMPLEMENTED |
| authority.portal.customer | Customer Portal | F07 | Portal | Future product | FUTUR | Global §49 | Identity/Access | `/api/v1` + UCC | T+R | E | NOT IMPLEMENTED |
| authority.portal.supplier | Supplier Portal | F07 | Portal | Future product | FUTUR | Global §49 | Identity/Access | `/api/v1` + UCC | T+R | E | NOT IMPLEMENTED |
| authority.portal.employee | Employee Portal | F07 | Portal | Future product | FUTUR | Global §49 | Identity/Access | `/api/v1` + UCC | T+R | E | NOT IMPLEMENTED |
| authority.portal.partner | Partner Portal | F07 | Portal | Future product | FUTUR | Global §49 | Identity/Access | `/api/v1` + UCC | T+R | E | NOT IMPLEMENTED |
| authority.portal.distributor | Distributor Portal | F07 | Portal | Future product | FUTUR | Global §49 | Identity/Access | `/api/v1` + UCC | T+R | E | NOT IMPLEMENTED |
| authority.portal.reseller | Reseller Portal | F07 | Portal | Future product | FUTUR | Global §49 | Identity/Access | `/api/v1` + UCC | T+R | E | NOT IMPLEMENTED |

Sector packs (`Fam F09`, `Type Industry Pack`, `Owner future pack owner`,
`Status FUTUR`, `Evidence global §46`, `Depends generic modules`, `Contract pack
manifest`, `Security T+R`, `Lvl G`, `Notes reuse generic modules; no duplicate
domain`): `authority.pack.sector.food-manufacturing` (Food Manufacturing),
`authority.pack.sector.dairy-cheese` (Dairy and Cheese Production),
`authority.pack.sector.restaurant` (Restaurant), `authority.pack.sector.retail`
(Retail), `authority.pack.sector.garage` (Garage),
`authority.pack.sector.automotive-services` (Automotive Services),
`authority.pack.sector.marine` (Marine), `authority.pack.sector.fishing`
(Fishing), `authority.pack.sector.boat-management` (Boat Management),
`authority.pack.sector.manufacturing` (Manufacturing),
`authority.pack.sector.construction` (Construction),
`authority.pack.sector.healthcare-administration` (Healthcare Administration),
`authority.pack.sector.professional-services` (Professional Services),
`authority.pack.sector.distribution` (Distribution),
`authority.pack.sector.agriculture` (Agriculture),
`authority.pack.sector.hospitality` (Hospitality),
`authority.pack.sector.rental-equipment-services` (Rental and Equipment
Services). All are `FUTUR`; no pack is authorized.

Country packs (`Fam F09`, `Type Country Pack`, `Owner future pack owner`,
`Status FUTUR`, `Evidence global §47`, `Depends generic modules + localization`,
`Contract pack manifest`, `Security T+R`, `Lvl G`, `Notes requires expert
validation; localization is not legal compliance`):
`authority.pack.country.tunisia` (Tunisia),
`authority.pack.country.france` (France),
`authority.pack.country.italy` (Italy),
`authority.pack.country.germany` (Germany),
`authority.pack.country.spain` (Spain),
`authority.pack.country.united-states` (United States), and a future
`authority.pack.country.other` placeholder for other supported jurisdictions.
All are `FUTUR`.

## 7. Counting and known gaps

| Count | Value | Source |
|---|---:|---|
| Foundation rows | 24 | Section 2 |
| Business modules | 52 | Section 3 |
| Primary builders | 15 | Section 4 |
| Supplemental studio views | 6 | Section 4 |
| Engine responsibilities | 64 | Section 5 |
| Applications | 3 | Section 6 |
| Portals | 6 | Section 6 |
| Sector packs | 17 | Section 6 |
| Country packs | 6 named plus 1 placeholder | Section 6 |
| Total classified items | 194 (170 table rows plus 24 pack entries) | Sum of the above |
| `EXISTANT` | 22 | 170 table rows |
| `DOCUMENTÉ` | 65 | 170 table rows |
| `À CONCEVOIR` | 15 | 170 table rows |
| `FUTUR` | 92 | 68 table rows plus 24 packs |

Known gaps: no approved catalogue schema, no capability availability service, no
UCC implementation, no separate COMMANDER PBC/UI, no builder runtime, no AI
provider, no marketplace, no business module and no production deployment; the
durable event mechanism is P1/P2 remotely qualified on disposable databases and
the P3 Workflow Runtime is implemented locally and remotely qualified on
disposable databases (CI run `51643442784` at `c934dfc`); P4 prepared the
deployment templates and disposable Standard/PITR validation and P5 recorded
the bounded Level D exit evidence and release record (not deployed, not a
production release; main database V1). `UNKNOWN — REQUIRES VERIFICATION` applies to any future claim that
is not backed by a source, test, ADR or validation report.

## 8. Related documents

- [Global blueprint](MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md)
- [Ownership and dependency matrix](PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md)
- [Governance and change process](BLUEPRINT-GOVERNANCE-AND-CHANGE-PROCESS.md)
- [Extension contract register](EXTENSION-CONTRACT-REGISTER.md)
- [Current State](../15-FOUNDATION-9.5/CURRENT-STATE.md)
- [Implementation evidence matrix](../15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md)
- [Global blueprint source](SOURCES/GLOBAL-BLUEPRINT-2026-12-12.md)
