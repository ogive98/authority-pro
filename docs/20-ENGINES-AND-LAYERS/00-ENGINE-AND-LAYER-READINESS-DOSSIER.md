# Engine and layer readiness dossier — what is missing, what remains and the first executable increments

**Decision status:** PREPARATION ONLY, except owner decisions D-01 and D-02
recorded on 2026-12-31 in the
[command, query and event engine](../03-CORE/COMMAND-QUERY-EVENT-ENGINE.md)
for the single bounded FND-14 first increment of section 9, owner decision
D-03 recorded on 2026-12-31 in the
[configuration engine](../03-CORE/CONFIGURATION-ENGINE.md) for the single
bounded FND-18 read-only increment, and owner decision D-04 recorded on
2026-12-31 in section 12 of `docs/03-CORE/MODULE-RUNTIME.md` for the single
bounded FND-13 read-only availability projection increment, and owner decision
D-05 recorded on 2026-12-31 in section 11 of
`docs/04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md` for the single bounded
FND-19 pure policy contract increment. This document
proposes a dependency order, an owner decision queue and one bounded first-lot
scope. Apart from those four bounded lots, no ADR, contract, scope or
increment becomes authorized by this dossier; every other increment needs a
separate explicit owner go, and an owner decision where listed.

**Delivery status:** The readiness dossier itself is DOCUMENTATION ONLY,
prepared 2026-12-31, and created no code. Separately, the single bounded FND-14
first increment recorded in section 9 was authorized by D-01/D-02 on
2026-12-31, implemented locally and remotely qualified (E1 and E3; Foundation
run `52932054203` at `1e3d23e`, all five jobs green), the single bounded
FND-18 read-only configuration increment was authorized by D-03 on 2026-12-31
and implemented locally and remotely qualified (E1 and E3; Foundation run
`52935419524` at `90546d6`, all five jobs green on attempt 2 after a transient
Maven wrapper download failure on attempt 1), and the single bounded FND-13
read-only availability projection increment was authorized by D-04 on
2026-12-31, implemented locally at E1 and remotely qualified at E3 (Foundation
run `52941533104` at `bbcdf04`, all five jobs green on attempt 1), and the single
bounded FND-19 pure policy contract increment was authorized by D-05 on
2026-12-31 and implemented locally at E1 and remotely qualified at E3 in Foundation run `52968441335` at `de70d4d` on attempt 1: no
schema, migration, dependency, manifest, configuration key, HTTP route,
scheduler, worker, container, database, secret, key, CI workflow, deployment or
staging action was created, modified or executed for any of those lots.
Production deployment remains NOT APPROVED, gates S0–S5 and hardening gate G2
remain NOT MET, hosted staging execution remains NOT EXECUTED,
[ADR-0015](../adr/ADR-0015-main-database-level.md) option B stays in force
(`authority_pro` stays at V1, `authority_cc` stays untouched), and no
capability-matrix status value changes.

**Document validation status:** local validation of the documentation after
this dossier and the bounded FND-14, FND-18, FND-13 and FND-19 implementation
records reports `npm run check:docs` 0 errors (138 documents, 1959 links, 13
diagrams) and the root tool suite 458/458; local backend validation reports
`npm run check:backend` `BUILD SUCCESS` with 681 unit/architecture/contract tests
and 8 packaged integration tests, Spotless 466 files clean and JaCoCo coverage
checks met. The remote CI result (E3) and the committed evidence are recorded
in the
[implementation evidence matrix](../15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md)
and the [current state](../15-FOUNDATION-9.5/CURRENT-STATE.md) after push and
remote observation; the bounded FND-14 lot is remotely qualified at E3 in
Foundation run `52932054203` at `1e3d23e` (all five jobs green). The bounded
FND-18 lot is remotely qualified at E3 in Foundation run `52935419524` at
`90546d6` (all five jobs green on attempt 2 after a transient Maven wrapper
download failure on attempt 1). The bounded FND-13 read-only availability
projection lot is remotely qualified at E3 in Foundation run `52941533104` at
`bbcdf04` (all five jobs green on attempt 1). The bounded FND-19 pure policy
contract lot is implemented locally at E1 and remotely qualified at E3 in Foundation run `52968441335` at `de70d4d` (all five jobs green on attempt 1; remote backend 681 unit, architecture and contract tests and 8 packaged integration tests, documentation 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests, frontend 174 tests across 23 files, security and migrations passed).

## 1. Purpose

The owner asked what is missing and what remains to be done, and to prepare the
ground for the engine and layer targets. The
[global capability status matrix](../16-GLOBAL-PLATFORM-BLUEPRINT/GLOBAL-CAPABILITY-STATUS-MATRIX.md)
stays the authoritative status source; the
[target architecture](../02-ARCHITECTURE/TARGET-ARCHITECTURE.md) stays the
authoritative layer definition. This dossier answers three questions without
duplicating either:

1. given the verified state of 2026-12-31, which platform engines and logical
   layers have working capability, which have documentary or partial capability
   only, and which are absent;
2. for each missing capability that can reasonably be prepared now, what exists
   already, what is missing, which owner decision or ADR blocks it, and what
   evidence level a bounded increment could reach;
3. what the recommended first executable increment would be, what it would
   exclude, and what must not be started yet.

## 2. Scope and non-scope

In scope: readiness synthesis across the 13 foundation/platform rows
(FND-12 to FND-24), the 64 engine targets of the matrix section 5, the 12
logical layers, and the non-engine blockers that gate them (staging S0–S5,
Control Center runtime-bootstrap activation, main-database level, production
approval).

Out of scope and not authorized: restating or changing a matrix row; creating
an ADR file; approving a contract; selecting a policy or expression language;
choosing an AI provider; estimating effort or dates; promising a gate closure;
starting any W-series activation step; starting any business module, builder or
studio.

## 3. Verified baseline (2026-12-31)

Every statement below is traceable to the linked repository evidence; nothing is
inferred from memory or from a document claim alone.

| Fact | Verified state | Evidence |
|---|---|---|
| Repository baseline | `main` at `3638c4d`; latest qualified status snapshot run `52919350403` at `6ebdc35` (documentation, frontend, backend, security and migrations); the status snapshot is recorded in CURRENT-STATE | [CURRENT-STATE](../15-FOUNDATION-9.5/CURRENT-STATE.md), [evidence matrix](../15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md) |
| Modular monolith structure | Five closed Modulith roots (`access`, `audit`, `identity`, `runtime`, `tenancy`); one approved edge `access -> audit::attempt-admission` | [ADR-0002](../adr/ADR-0002-modular-monolith.md), [ADR-0025](../adr/ADR-0025-bounded-attempt-admission.md), [dependency map](../15-FOUNDATION-9.5/DEPENDENCY-AND-BOUNDARY-MAP.md) |
| Executable execution primitives | V11 runtime outbox/inbox/dispatcher/replay/retention (P1); V12 command idempotency, single `JdbcRuntimeScheduler`, `WorkerIdentity`, runtime metrics and alerts (P2); V13 six workflow tables and `JdbcWorkflowRuntime` (P3). All three increments are implemented and remotely qualified on disposable databases only; none is activated | [ADR-0006](../adr/ADR-0006-outbox.md), [ADR-0006 decision record](../19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md), [Level D exit record](../19-LEVEL-D-EXECUTION/04-LEVEL-D-EXIT-EVIDENCE-AND-RELEASE-RECORD.md) |
| Registry and extensibility contracts | Manifest `0.1.0` frozen; one registry read model; catalogue and UCC dialects separated; static catalogue-record validation, registration projection, dependency/lifecycle/compatibility evaluation, package validation and provenance verification exist in bounded slices only | [ADR-0029](../adr/ADR-0029-registry-consolidation.md), [ADR-0030](../adr/ADR-0030-catalogue-ucc-separation.md), [ADR-0035](../adr/ADR-0035-level-c-extensibility-contracts.md), [Level B overview](../17-LEVEL-B-CONTRACTS/00-LEVEL-B-DESIGN-OVERVIEW.md), [Level C design](../18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md) |
| Level C limits | Exited at bounded-implementation level only (option A, 2026-12-22) with ten named limits: the eight contracts stay `À CONCEVOIR` as full contracts; trust material is empty; no packaged catalogue record or compatibility tuple exists; no UI contribution loader; no startup registration gate; third-party packages not admitted; nothing grants execution | [Level C exit brief](../18-LEVEL-C-EXTENSIBILITY/01-LEVEL-C-EXIT-DECISION-BRIEF.md) |
| Boundary decisions in force | No hot-loading or dynamic package loading; no script/DSL execution engine; no new publication mechanism competing with the outbox; no second scheduler; runtime owns lifecycle and discovery records while providers own capability contracts | [ADR-0008](../adr/ADR-0008-plugin-runtime.md), [ADR-0009](../adr/ADR-0009-script-engine.md), [ADR-0031](../adr/ADR-0031-commander-runtime-durable-publication.md) |
| Control Center runtime bootstrap | W1–W7 are implemented as an inert library and slices inside `runtime` (settings, key provider, refresh policy, command processor, scheduler bean, observability, alert rules, offline alert-chain qualification). No activation, startup caller, poller, enrollment, OS keystore/TPM custody, key rotation, audit writer, ADR-0032 gate mapping or production launcher exists | [ADR-0036](../adr/ADR-0036-control-center-runtime-bootstrap-client.md), [ADR-0038](../adr/ADR-0038-control-center-runtime-bootstrap-production-operations.md) |
| OIDC federation | ADR-0037 implemented locally; V14 `identity.oidc_identities` exists in migrations; local staging S1/S2 launcher and client-secret file implemented and tested locally; no hosted staging execution | [ADR-0037](../adr/ADR-0037-identity-oidc-federation.md), [OIDC runbook](../19-LEVEL-D-EXECUTION/05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md) |
| Hosted staging preparation | S0 dossier prepared but unsigned; S1–S5 NOT MET; database bootstrap procedure and host provisioning templates are static/fake-tool tested only and NOT EXECUTED; no host, DNS, TLS, secret, staging database or purchase exists | [S0 dossier](../19-LEVEL-D-EXECUTION/06-STAGING-S0-OWNER-DECISION-BRIEF.md), [hosted staging runbook](../19-LEVEL-D-EXECUTION/07-HOSTED-STAGING-PREPARATION-RUNBOOK.md) |
| Production | NOT APPROVED; `AUTHORITY_PRO_MODE=production` fails closed with `MODE_INVALID`; main database stays at V1; H09 excluded and deferred | [ADR-0013](../adr/ADR-0013-production-http-profile.md), [ADR-0015](../adr/ADR-0015-main-database-level.md), [CURRENT-STATE](../15-FOUNDATION-9.5/CURRENT-STATE.md) |

**Dated observation of the capability matrix (2026-12-31, not a matrix
change):** of the 64 targets in matrix section 5, 9 are `EXISTANT`, 36 are
`DOCUMENTÉ`, 12 are `À CONCEVOIR` and 7 are `FUTUR`. None of the 52 business
modules, builders, studios or portals has code.

## 4. How readiness is assessed

This dossier reuses the evidence hierarchy of the
[implementation evidence matrix](../15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md)
and adds only the delivery scope each level proves:

| Level | Scope of the evidence | What it does not prove |
|---|---|---|
| E0 | Documentary design or contract | Any implementation |
| E1 | Local build, unit, architecture and contract tests (`npm run check:backend`, frontend and root tool suites) | A database-backed behaviour or remote green |
| E2 | Guarded integration qualification on a disposable database, locally | Remote reproducibility or hosted behaviour |
| E3 | Remote Foundation CI, five jobs, run identifier and commit recorded | Staging qualification, activation or deployment |
| E4 | Hosted staging qualification (gates S0–S5) | Production readiness |
| E5 | Production release approval and deployment | — |

E4 and E5 are NOT MET / NOT APPROVED for the whole platform. Any future claim
about an engine must name the level reached and the commit; a level E0–E3
result is never converted into staging, activation or production acceptance.

## 5. What is missing by platform engine (FND-12 to FND-24)

The matrix stays authoritative for status values. The table names, for each
engine that can be prepared now, the blocking decision and a bounded first
increment. "E1/E3" means the increment is schema-free and should reach local
tests plus remote CI; "E2" is added only when a schema or database-backed
behaviour is in scope.

| Engine | Current state and existing evidence | What is missing | Blocking owner decision / ADR | Proposed first executable increment (not authorized) | Target evidence |
|---|---|---|---|---|---|
| FND-12 contract catalogue | `DOCUMENTÉ`; phase 2 contract catalogue and the committed OpenAPI drift gate exist for the observed `/api/v1` surface | The observed endpoint table predates later slices; there is no versioned contract registry service | Decision on whether the registry stays a documentation and drift artefact or becomes an engine (same question as FND-13) | None separately; keep the OpenAPI drift gate authoritative and refresh it alongside FND-14 | E0 maintained |
| FND-13 capability registry availability projection | `À CONCEVOIR`; static catalogue, exact-root/dependency/type compatibility checks and read-only query projection exist in `runtime`; bounded read-only availability projection socle implemented locally 2026-12-31 under D-04 (16 new types in the existing `runtime` domain and application packages; separately versioned projection `1.0.0` over provider-owned declarations and an injected observation source; E1 local and remote E3 qualified in Foundation run `52941533104` at `bbcdf04`); five manifests publish no capabilities | Live health, schema or package admission checks; entitlement and configuration stores; HTTP query; startup wiring; provider implementations and signature verification; discovery must stay distinct from authorization | D-04 closed 2026-12-31 for the bounded read-only lot only; any further increment needs a separate owner decision (ADR-0029 read model, manifest `0.1.0` frozen under ADR-0030) | None now: the bounded read-only projection socle is delivered locally; any next increment requires a separate explicit owner go | E1 recorded locally; E3 recorded (run `52941533104` at `bbcdf04`) |
| FND-14 command, query and event engine | `DOCUMENTÉ`; bounded typed contract socle implemented locally 2026-12-31 under D-01/D-02 (13 new types in the existing `runtime` domain and application packages; [COMMAND-QUERY-EVENT-ENGINE](../03-CORE/COMMAND-QUERY-EVENT-ENGINE.md) updated; E1 local and remote E3 qualified in Foundation run `52932054203` at `1e3d23e`); runtime root already owns durable publication, command idempotency and workflow primitives | Event registry, consumer and durable event (not approved); generic dispatcher (not approved); command idempotency activation; deadline enforcement, metrics and tracing; HTTP exposure; provider contracts beyond the inert socle; build-time shape validation demonstrated on fixture records only | D-01/D-02 closed 2026-12-31 for the bounded section 9 lot only; event consumer, deadlines, idempotency rollout, generic dispatcher and any further increment need a separate owner decision | None now: the bounded contract socle of section 9 is delivered locally; any next increment requires a separate explicit owner go | E1 recorded locally; E3 recorded (run `52932054203` at `1e3d23e`) |
| FND-15 outbox, inbox and idempotency | `DOCUMENTÉ`; mechanism ACCEPTED 2026-12-24 (ADR-0006 option 2); P1–P3 implemented and remotely qualified on disposable databases | A separate COMMANDER PBC/UI, activation, production operation; no competing publication mechanism is allowed | No new engine lot; activation depends on D-08 and D-09 | None as an engine lot; FND-14 consumes the existing `JdbcCommandIdempotency` and, once approved, the existing publisher only | E2/E3 already recorded |
| FND-16 durable workflow runtime | `DOCUMENTÉ`; P3 runtime-root durable workflow runtime (V13) implemented and remotely qualified on disposable databases | Separate COMMANDER PBC/UI, operational activation, approved consumers | No new engine lot now; PBC/UI entry is a later owner decision under ADR-0031 | None; keep the runtime-root implementation as the single execution authority | E2/E3 already recorded |
| FND-17 UAM and visual composition | `DOCUMENTÉ` NOT IMPLEMENTED; Level B/C contracts stay `À CONCEVOIR` as full contracts | Approved UAM dialect and field ownership, persistence and revision model, publication flow, UI contribution projection and loader (absent by ADR-0008) | Owner decision on the UAM/metadata contract and its storage owner; Level C trust and package prerequisites stay open | None executable before the contract decision; prepare a bounded decision brief if the owner opens the subject | E0 only |
| FND-18 configuration engine | `DOCUMENTÉ`; bounded read-only configuration socle implemented locally 2026-12-31 under D-03 (13 new types in the existing `runtime` domain and application packages; four declared runtime-owned non-secret deployment keys; [CONFIGURATION-ENGINE](../03-CORE/CONFIGURATION-ENGINE.md) updated; E1 local and remote E3 qualified in Foundation run `52935419524` at `90546d6`); typed Spring environment validation also exists | Scoped tenant/company settings; persistence, RLS schema and revisions; write path with atomic critical audit; hot-change lifecycle; drift detection; HTTP status report; startup wiring and caches; secrets or sensitive values; no generic key/value store and no secrets in metadata | D-03 closed 2026-12-31 for the bounded read-only lot only; scoped settings, persistence, write path, audit, HTTP or any further increment need a separate owner decision | None now: the bounded read-only deployment socle is delivered locally; any next increment requires a separate explicit owner go | E1 recorded locally; E3 recorded (run `52935419524` at `90546d6`) |
| FND-19 policy engine and ABAC | `À CONCEVOIR`; RBAC decisions, permission catalogue and deny-by-default checks exist in `access`; D-05 recorded 2026-12-31 in `IDENTITY-AND-ACCESS.md` section 11 and bounded pure policy contract `1.0.0` implemented locally at E1 (four new types in existing `access` domain and application packages; revisioned fail-closed `ALLOW`/`DENY` decision with bounded safe reasons behind existing `AccessDecision`/`PermissionEvaluator`, no contextual attributes, no expression language, no wiring; E3 passed in Foundation run `52968441335` at `de70d4d`) | Expression language, general ABAC and contextual attributes, policy persistence or decision history, policy UI, route rewiring, cache, decision audit, activation; discovery and entitlements must not bypass provider checks | D-05 closed 2026-12-31 for the bounded pure contract lot only; any further increment needs a separate owner decision | None now beyond the delivered bounded pure decision contract; any next increment requires a separate explicit owner go | E1 recorded locally and E3 passed in Foundation run `52968441335` at `de70d4d` |
| FND-20 feature flags and entitlements | `À CONCEVOIR`; [ADR-0032](../adr/ADR-0032-entitlement-license-flag-permission.md) accepted four independent gates but none is implemented; licence and entitlement facts from the inert bootstrap library are informational only | Flag and entitlement definitions, sources, evaluation boundary, explicit rule that a flag or entitlement never grants a permission | Owner decision on the first gate only and its source; licensing stays deferred (D-06) | Deployment-level flag gate evaluator, default off, evaluated separately from permission, licence and entitlement, inert tests only, no schema, no HTTP | E1/E3 |
| FND-21 observability, health and diagnostics | `EXISTANT` bounded: probes, bounded runtime and bootstrap metrics, 27 alert rules, offline-qualified W7 alert chain, structured logs; no full tracing | Tracing is not implemented; alert delivery is offline-checked only | No engine lot; any future increment extends bounded metrics without tenant labels and rules only for existing metric families | None | Existing E3 |
| FND-22 AI platform, gateway and agent runtime | `DOCUMENTÉ` NOT IMPLEMENTED; [ADR-0033](../adr/ADR-0033-ai-gateway-tool-authorization.md) accepted the boundary only | Provider selection, gateway, tool registry, agent runtime, governance, metering, evaluation; Core must work without AI | Owner decision selecting a provider and authorizing a bounded gateway contract; not prepared in this wave | None now | E0 only |
| FND-23 marketplace and package distribution | `DOCUMENTÉ` NOT IMPLEMENTED; Level C trust material is empty and third-party packages are not admitted | Trust anchors, key ceremony, release signing, package admission, installer, registry publication | Separate ADR and owner decision for the trust ceremony and package admission; reopens the closed first-party trust levels | None now | E0 only |
| FND-24 licensing and commercial metering | `FUTUR` NOT IMPLEMENTED; billing stays outside Core | Licence and entitlement contracts, metering; depends on FND-20 | Owner decision deferred; no proposal in this wave | None now | E0 only |

**Engine targets outside FND-12 to FND-24.** The remaining 64-target rows in
matrix section 5 need no separate preparation now: 9 are `EXISTANT` bounded
(module runtime, module registry, API boundary, observability, health, backup,
recovery, deployment, diagnostics); the execution rows are either the same
runtime-root primitives as FND-15/FND-16 (event publication, workflow runtime,
compensation/recovery) or not implemented beyond them (COMMANDER, worker
infrastructure, scheduler as a product); all others are `DOCUMENTÉ`, `À
CONCEVOIR` or `FUTUR` without code and depend on the decisions above or on a
later level. The matrix section 5 is the row-level authority.

## 6. What is missing by logical layer

Layer labels are the twelve logical responsibility layers of the
[target architecture](../02-ARCHITECTURE/TARGET-ARCHITECTURE.md), not delivery
levels. "Assessment" is this dossier's reading of the evidence; it is not a
matrix status value.

| Layer | Assessment | Existing evidence | Main missing capability | Prerequisite / blocker |
|---|---|---|---|---|
| 1 — Infrastructure and deployment | PARTIAL | Pinned PostgreSQL 16.16 container, local profiles, backup/restore tooling, prepared production templates and hosted staging templates | Hosted staging executed environment (S0–S5), production deployment, off-host recovery (H09), update/rollback | S0 signature and B1–B8 owner values; production approval; H09 reopening |
| 2 — Core platform runtime | PARTIAL | Five closed roots, static catalogue, V11–V13 runtime primitives, inert W1–W7 bootstrap slices | Availability projection, configuration engine, command/query contract, flag gate, policy boundary | D-01 to D-06; ADR-0031/0032 boundaries |
| 3 — Security and governance | PARTIAL | Identity, sessions, RBAC, tenancy and RLS, audit, OIDC federation (local), guarded CLI tooling | Policy engine/ABAC, entitlements and flags, real trust anchors and signing, MFA, audit writer for bootstrap events, ADR-0032 gate mapping, activation | FND-19/FND-20 decisions; trust ceremony ADR; D-08 |
| 4 — Platform services | ABSENT | Documentary contracts only (documents, templates, notifications, communication, media, search, import/export, reporting as catalogue rows) | Every service engine and its owned contracts | FND-14/FND-18 first; each service needs its own owner decision and cannot add a competing scheduler |
| 5 — Integration and connectivity | ABSENT | Only the bounded `/api/v1` HTTP boundary exists; connectors, webhooks, event bridge, protocol adapters, synchronization, hardware gateway are not implemented | Connector framework, webhook and event bridge contracts, outbound rules, credential references | Existing outbox primitive plus ADR-0031; an integration decision and effect/limits contract |
| 6 — Data platform | ABSENT | Owner-owned schemas, Flyway V1–V14, RLS; metadata, catalog, lineage, MDM, data quality, analytics and reporting engines are not implemented | UAM/metadata dialect, data owner contracts, lineage and quality standards | FND-17 decision; future data owner modules (Layer 7) |
| 7 — Business capability platform | ABSENT | 52 business modules are `FUTUR`; no business code, table, seed or API exists; composition boundary accepted in [ADR-0034](../adr/ADR-0034-business-module-composition-root.md) | Every business module and its 25-field module specification | Level G entry and a separate explicit owner authorization per module |
| 8 — Execution and orchestration | PARTIAL | Runtime-root outbox, scheduler, idempotency, durable workflow runtime with retries, approvals, compensation, history and simulation (P1–P3) | COMMANDER PBC/UI, operational activation, worker infrastructure as a separated capability, execution monitoring in a deployed environment | FND-14 for command invocation; D-08 activation; D-09 for any hosted operation |
| 9 — Application model and metadata | ABSENT | Level B/C bounded validators and read-only projections exist; UAM definitions, revisions and publication do not | UAM engine, metadata engine, versioned publication | FND-17 owner decision; trust and package prerequisites |
| 10 — Developer and AI platform | ABSENT | Builders and studios are `DOCUMENTÉ` only; AI platform is `DOCUMENTÉ` with no provider selected | Builders, SDK/CLI, model/prompt/provider registries, AI gateway and agent runtime | FND-22 provider decision; FND-17; later levels |
| 11 — Visual composition and application design | ABSENT | Studio views are `DOCUMENTÉ` only; no loader or dynamic route exists (ADR-0008) | Composition canvas, typed nodes, bindings, simulation, version diff | Layer 9 first; no hot-loading |
| 12 — Experience and user interaction | PARTIAL | Angular shell (login, scope, overview, inventory, audit, preferences), OIDC login entry, 174 frontend tests across 23 files, local browser journeys; Control Center UI is a separate repository | Global UI platform, portals, PWA, mobile, i18n/RTL breadth, rendering of future engine states | Contracts from Layers 2 and 3; server authorization remains authoritative |

## 7. Recommended dependency order (proposal only)

```mermaid
flowchart LR
    A[Wave A - owner decisions only] --> B[Wave B - runtime and governance contracts]
    B --> C[Wave C - execution convergence and activation]
    B --> D[Wave D - model and data platform]
    D --> E[Wave E - business, integration, AI and marketplace]
    A -. separate gates .-> S[Staging S0-S5 and production approval]
    C -. requires .-> S
```

- **Wave A — decisions only (no code).** The owner answers the decision queue
  of section 8. No engine lot starts before D-01 at minimum.
- **Wave B — platform runtime and governance contracts.** In order: FND-14
  (first bounded lot delivered 2026-12-31 as an E1 contract socle and remotely
  qualified at E3 in Foundation run `52932054203` at `1e3d23e`), then FND-18
  (first bounded read-only lot delivered 2026-12-31 as an E1 socle and remotely
  qualified at E3 in Foundation run `52935419524` at `90546d6`), then FND-13
  (first bounded read-only availability projection lot delivered 2026-12-31 as
  an E1 socle and remotely qualified at E3 in Foundation run `52941533104` at
  `bbcdf04`), then FND-19 (first bounded pure policy decision contract lot
  delivered 2026-12-31 as an E1 socle and remotely qualified at E3 in Foundation run `52968441335` at `de70d4d` on attempt 1), then
  FND-20. Each stays inside
  the existing five roots, introduces no new Maven module or dependency, no
  manifest dialect change, no hot-loading and no new schema unless a separate
  owner go names a migration. Expected evidence: E1 and E3 per lot.
- **Wave C — execution convergence and activation.** Bind approved FND-14
  contracts to the existing outbox, scheduler and workflow primitives; W-series
  activation and ADR-0032 gate mapping remain separate decisions (D-08); any
  staging claim needs S0–S5 and the hosted environment (separate track).
- **Wave D — model and data platform.** FND-17 UAM/metadata and the Level C
  full-contract, trust and package prerequisites. Nothing executable before
  the owner decision and a new ADR where required.
- **Wave E — business capability platform and the rest.** Business modules,
  integration, platform services, builders, AI, marketplace and licensing.
  Each requires its own level entry, ADR and explicit owner authorization.

## 8. Owner decision queue (D-01, D-02, D-03, D-04 and D-05 recorded 2026-12-31; others unrecorded)

| Ref | Question for the owner | Blocks | Recommended option (proposal only) | Evidence needed to close |
|---|---|---|---|---|
| D-01 | Authorize a first bounded engine lot, and confirm its scope and limits | Any Wave B implementation | Yes, FND-14 bounded scope of section 9; nothing else starts in the same go | Closed 2026-12-31: dated owner go "premier incrément borné FND-14" naming only the bounded section 9 lot and its limits; recorded in the engine document |
| D-02 | Approve the FND-14 contract items left open by the engine document: naming/versioning, direct typed APIs versus generic dispatcher, payload/deadline limits, command idempotency rollout, consumer authority | FND-14 implementation | Direct typed APIs first without a generic dispatcher; `runtime` owns catalogue and dispatch metadata; no event consumer; idempotency reuse only for declared commands with approved limits | Closed 2026-12-31 for the bounded lot: direct typed APIs without a generic dispatcher, runtime-owned catalogue metadata, no event consumer, idempotency rollout not activated (deferred to a separate decision with disposable-database evidence); recorded in the engine document; deadlines and any asynchronous consumer authority remain open |
| D-03 | Approve FND-18 accepted definition contract, smallest key set and runtime versus tenancy ownership | Configuration engine | Read-only typed definitions for a small non-secret key set; `runtime` owns deployment keys, `tenancy` owns future tenant settings | Closed 2026-12-31 for the bounded lot: read-only typed definitions for four declared runtime-owned non-secret deployment keys (`authority.http.hsts-max-age`, `authority.session.cookie-name`, `authority.session.secure`, `authority.runtime.worker-id`); `tenancy` keeps future tenant settings; no schema, no write path before audit-in-transaction is approved, no HTTP; scoped settings, persistence, write path, audit, startup wiring and any further increment remain open and need a separate decision |
| D-04 | Approve FND-13 availability projection: vocabulary, freshness bound, fact ownership; manifest `0.1.0` remains frozen | Capability registry | Separate versioned read-only projection; discovery never grants permission; missing or stale facts yield unavailable/unknown | Closed 2026-12-31 for the bounded lot: separately versioned read-only projection `1.0.0` with bounded `AVAILABLE`, `DEGRADED`, `UNAVAILABLE` and `UNKNOWN` states and one-state bounded reasons; freshness bound from one second up to five minutes; provider-owned capability declarations and injected observation port owned by the projection in `runtime`; manifest `0.1.0` frozen; discovery never grants permission and returns no executable reference; missing, stale, ambiguous, incompatible, disabled, unconfigured, unentitled or unhealthy inputs yield unavailable or unknown; no HTTP, schema, persisted store, entitlement store, live health or schema check, package admission, dynamic loader, signature verification, provider implementation, startup wiring, manifest change or capability-matrix status change; any further increment needs a separate decision |
| D-05 | Approve FND-19 bounded policy contract and attributes | Policy engine | Fail-closed revisioned decision contract behind existing `access` checks; no expression language and no new root; decision note prepared 2026-12-31 in `IDENTITY-AND-ACCESS.md` section 11 (recommended option A: no contextual attributes, contract `1.0.0` plus pinned `authorizationRevision`, bounded safe reasons, E1/E3 pure socle) | Closed 2026-12-31 for the bounded lot: option A recorded under owner instruction "continue"; policy contract `1.0.0` owned by `access`; no contextual attribute admitted and general ABAC deferred; revision identity as contract version plus pinned `authorizationRevision`; bounded reasons `PERMITTED`, `INVALID_REQUEST`, `SCOPE_UNRESOLVED`, `PERMISSION_DENIED`, `CONTEXT_NOT_SUPPORTED`; only `PERMITTED` yields `ALLOW`; no expression language, UI, schema, persistence, new root, dependency, manifest change, route rewiring, cache, audit writer or activation; pure E1/E3 socle only; recorded in section 11 of `IDENTITY-AND-ACCESS.md` and implemented locally at E1 and remotely qualified at E3 in Foundation run `52968441335` at `de70d4d` on attempt 1 |
| D-06 | Approve FND-20 first gate and its source, keeping the four ADR-0032 gates independent | Feature flag gate | Deployment-level flag only, default off, never grants a permission; licensing deferred | Dated decision under ADR-0032 |
| D-07 | Complete and sign the hosted staging S0 dossier (B1–B8 values) | S1–S5, hosted staging execution, E4 evidence for any engine | No recommendation made here; owner supplies the values | Dated S0 decision with every field completed |
| D-08 | Decide Control Center runtime-bootstrap activation (startup caller, poller, enrollment, keystore/TPM custody, key rotation, audit writer, ADR-0032 gate mapping, production launcher) | W-series beyond inert slices, execution activation | Keep W1–W7 inert until production and staging conditions are decided | Separate dated owner decision; each named activation subject closed on its own evidence |
| D-09 | Reopen or keep the main-database level (X-01) and authorize production release | Production E5 evidence; `authority_pro` stays at V1 today | Keep ADR-0015 option B until the five preconditions are met | Signed decision satisfying the five X-01 preconditions |

## 9. Recommended first executable increment — FND-14 bounded scope (authorized 2026-12-31 for this bounded lot; socle implemented and remotely qualified at E3)

**Status:** AUTHORIZED by D-01 and D-02 on 2026-12-31 for the bounded lot below
only, implemented locally as an E1 socle and remotely qualified at E3 in
Foundation run `52932054203` at `1e3d23e` (all five jobs green). This
authorization does not extend to any other increment in this
dossier. It is recommended because the contract is already documented, the
execution primitives already exist in the runtime root, and it needs no new
root, module, dependency, manifest change, trust material or migration.

**Rationale.** The engine document already states that the first runnable
socle may use direct typed application interfaces and that no generic bus or
durable event engine is a prerequisite merely because the document defines
their contracts. The runtime root already owns the durable publication,
command-idempotency, scheduler and workflow primitives, so FND-14 is the
contract layer those primitives lack, and FND-18, FND-19 and FND-20 each assume
typed command or query contracts.

**Scope in (proposed).**

- Typed command and query contract declarations owned by the provider, inside
  an existing closed root, with explicit stable contract identifier and
  version, bounded immutable payload shape, and server-constructed scope and
  actor context (never supplied from a request body).
- Runtime-owned catalogue and dispatch metadata only; provider semantics, DTOs
  and version compatibility stay with the provider.
- Build-time validation (unit and architecture tests) proving that every
  declared command or query maps to exactly one typed implementation, that
  unsupported versions and undeclared providers are rejected, and that
  contracts expose no JPA entity, repository, mutable internal object or
  framework session type.
- In-process direct typed calls for the exercised paths; contract tests with
  inert handlers proving that absent scope or membership fails closed and that
  the existing named-export and Modulith boundary rules stay green.
- Reuse of the existing `JdbcCommandIdempotency` contract only if the owner
  approves idempotency rollout in D-02 and a declared command is exercised on a
  disposable database.

**Scope out (named limits).**

- No new Maven module, Java package root, Modulith root or cross-root edge; the
  five closed roots and the single approved edge stay unchanged.
- No HTTP route, controller, OpenAPI change, frontend change or UI exposure.
- No new migration, table or schema unless a separate explicit owner go names
  it; with no schema the target evidence is E1 plus E3 only.
- No generic reflective dispatcher unless D-02 approves one; no event
  consumer; no new publication mechanism, broker or scheduler.
- No manifest `0.1.0` change, no packaged catalogue record, no trust anchor, no
  package admission and no third-party package.
- No COMMANDER PBC/UI, no activation, no feature flag, no ADR-0032 gate
  mapping, no staging or production action.

**Acceptance criteria for the lot (if authorized).**

1. Every declared command or query resolves to one typed implementation; an
   unknown version, undeclared provider or duplicate declaration fails a test.
2. Contracts contain no entity, repository, internal mutable object or
   framework session type; boundary and named-export architecture tests stay
   green.
3. Missing scope, missing membership or insufficient permission fails closed
   before mutation; actor and scope metadata from a body are ignored.
4. A query path performs no write and publishes no event; a failing handler
   leaves no partial state; a stale expected revision or replayed key follows
   the approved D-02 behaviour.
5. `npm run check:backend` is green and the change is remotely qualified at E3
   with the run identifier and commit recorded.
6. The dossier and status documents record the named limits; no other engine
   or layer status advances.

**Implementation record — 2026-12-31 (local E1 and remote E3 qualified in Foundation run `52932054203` at `1e3d23e`).**
Thirteen production types live only in the existing
`com.authoritypro.platform.runtime.domain` and
`com.authoritypro.platform.runtime.application` packages: contract kind,
descriptor, scope, server-constructed context, rules, bounded error codes,
immutable payload and result markers, typed command and query interfaces,
explicit registration, runtime-owned catalogue and guarded direct-call
boundary. No dispatcher resolves by name, no reflection or Spring annotation is
used, and no existing production file was modified. Three test classes were
added: `ContractEngineTest` (6 tests), `ContractPayloadShapeTest` (4 tests) and
`ContractArchitectureTest` (1 test). Payload shape rules are demonstrated by
`ContractPayloadShapeTest` on representative fixture records only: no
production provider contract exists yet, no runtime serializer or production
payload validator is added, and each future provider contract must be covered
by the same build-time shape test. `npm run check:backend` passes locally with
654 unit/architecture/contract tests and 8 packaged integration tests, Spotless
check and JaCoCo thresholds met. The existing `JdbcCommandIdempotency` contract
was not reused or activated because D-02 did not approve idempotency rollout
and no disposable-database E2 command was exercised; replayed-key behavior is
deferred, while stale expected revision fails closed with `REVISION_CONFLICT`
before mutation. Named limits of this lot: no generic dispatcher or reflection;
no event registry, consumer, broker, scheduler or durable event; no
idempotency activation; no HTTP, OpenAPI, frontend or UI; no schema, migration
or table; no manifest, package catalogue, trust anchor, admission, dependency
or configuration key change; no new Maven module, package root, Modulith root
or cross-root edge; no deadline enforcement, metrics or tracing; mutation
atomicity, rollback and persistence remain provider-owned, and the lot
exercises inert in-memory handlers only; no COMMANDER PBC/UI, activation,
feature flag, ADR-0032 gate mapping, staging or production action. Only the
bounded FND-14 socle advances; no other engine or layer status changes. Remote
E3: commit `1e3d23e` pushed to `origin main`; Foundation run `52932054203`
passed all five jobs on 2026-12-31 (confirmed with `gh run watch --exit-status`;
remote backend 654 unit/architecture/contract tests and 8 packaged integration
tests with BUILD SUCCESS, remote documentation 0 errors with 138 documents,
1958 links, 13 diagrams and 458/458 tooling tests, remote frontend 174 tests
across 23 files, remote security and migrations passed).

**Bounded FND-18 read-only configuration increment — 2026-12-31 (D-03 recorded; E1 local and remote E3 qualified in Foundation run `52935419524` at `90546d6`).**
Under the owner instruction "suivant" continuing the announced Wave B order,
D-03 approves the recommended options for this single bounded lot only:
read-only typed definitions for a small non-secret deployment key set,
`runtime` owning deployment keys and `tenancy` reserved for future tenant
settings, with no schema, no write path before audit-in-transaction is
approved and no HTTP. Scope in: typed definitions with key, one declared
owner, type and bounded validation, allowed and override scopes, exact
default-or-required declaration, sensitivity, mutability, read and write
permissions and definition version; explicit runtime-owned catalogue of four
declared non-secret deployment keys (`authority.http.hsts-max-age`,
`authority.session.cookie-name`, `authority.session.secure`,
`authority.runtime.worker-id`); guarded read resolving the explicit deployment
override or the declared default with value type, source, definition version
and mutability; build-time validation with unit and architecture tests; named
build-time shape validation confined to the existing `runtime` packages. Scope
out (named limits): no Spring or startup wiring (existing `@Value` bindings and
launcher validation remain authoritative), no schema, migration, table or
persisted override store, no write path, revisioned write or audit, no HTTP
route, OpenAPI change, frontend or UI, no cache, no tenant or company
resolution, no secret or sensitive values returned, no new Maven module,
package root, Modulith root, cross-root edge, dependency, configuration key,
manifest change, activation, feature flag or ADR-0032 gate mapping, and no
staging or production action.

**Implementation record — 2026-12-31 (E1 local and remote E3 qualified in Foundation run `52935419524` at `90546d6`).**
Thirteen production types live only in the existing
`com.authoritypro.platform.runtime.domain` and
`com.authoritypro.platform.runtime.application` packages: configuration scope,
value type, sensitivity, mutability, constraints, typed definition, bounded
rejection codes, rules, server-constructed read context, explicit catalogue,
resolution, guarded read boundary and declared runtime deployment settings. No
existing production file was modified, no reflection or Spring annotation is
used, and no startup behavior changes. Two test classes were added:
`ConfigurationEngineTest` (6 tests) and `ConfigurationArchitectureTest`
(1 test). Definitions fail closed on unknown or invalid keys, undeclared
owners, duplicate keys, malformed constraints and contradictory default or
required declarations; tenant or company contexts, secret or sensitive
definitions and missing read permission are refused before resolution; unknown
or missing required keys and malformed stored overrides fail closed and are
never silently replaced by defaults; a resolution is deterministic and
performs no write, event or audit. `npm run check:backend` passes locally with
661 unit/architecture/contract tests and 8 packaged integration tests, Spotless
check (442 Java files) and JaCoCo thresholds met. Named limits: no Spring or
startup wiring; no schema, migration or persisted store; no write path,
revisioned write or audit; no HTTP, OpenAPI, frontend or UI; no cache; no
tenant or company settings resolution; no secrets or sensitive values; no new
Maven module, package root, Modulith root, cross-root edge, dependency,
configuration key or manifest change; no activation, gate mapping, staging or
production action. Only the bounded FND-18 read-only socle advances; no other
engine or layer status changes. Remote E3: commit `90546d6` pushed to
`origin main`; Foundation run `52935419524` passed all five jobs on 2026-12-31
on attempt 2 (attempt 1 failed only the backend job on a transient Maven
wrapper download `wget` failure; confirmed with `gh run watch --exit-status`;
remote backend 661 unit/architecture/contract tests and 8 packaged integration
tests with BUILD SUCCESS, remote documentation 0 errors with 138 documents,
1959 links, 13 diagrams and 458/458 tooling tests, remote frontend 174 tests
across 23 files, remote security and migrations passed).

**Bounded FND-13 read-only availability projection — 2026-12-31 (D-04 recorded; E1 local and remote E3 qualified in Foundation run `52941533104` at `bbcdf04`).**
Under the owner instruction "go" continuing the announced Wave B order, D-04
approves the recommended options for this single bounded lot only: a
separately versioned read-only availability projection with bounded state and
reason vocabulary, an explicit freshness bound of at most five minutes,
runtime-owned projection over provider-owned declarations and an injected
observation port, manifest `0.1.0` frozen, discovery never granting permission
and missing or stale facts yielding unavailable or unknown. Scope in:
projection version `1.0.0`; states `AVAILABLE`, `DEGRADED`, `UNAVAILABLE` and
`UNKNOWN` with bounded reasons mapped to one state each; provider-owned
capability declaration carrying provider, capability, contract version and
type, schema references, module id and version, artifact digest, supported
profile and required permissions; injected provider-owned observation facts
carrying installed version and digest, observed profile, activation, health,
dependency readiness, configuration readiness, entitlement eligibility,
revision and observed-at instant; read-only query over capability, actor,
profile, permissions and evaluation time; deterministic precedence refusing
before or after observation; unit and architecture tests with inert
declarations and test observation sources only. Scope out (named limits): no
HTTP route, OpenAPI change, frontend or UI, no schema, migration or persisted
store, no entitlement store, no live health or schema check, no package
admission or dynamic loader, no signature verification or trust ceremony, no
provider implementation, no Spring or startup wiring, no cache, no new Maven
module, package root, Modulith root, cross-root edge, dependency, configuration
key, manifest `0.1.0` change, capability-matrix status change, activation, gate
mapping, staging or production action.

**Implementation record — 2026-12-31 (E1 local and remote E3 qualified in Foundation run `52941533104` at `bbcdf04`).**
Sixteen production types live only in the existing
`com.authoritypro.platform.runtime.domain` and
`com.authoritypro.platform.runtime.application` packages: bounded availability
state and reason vocabulary, contract type, five observed fact enums
(activation, health, dependencies, configuration and entitlement), fail-closed
exception and rules, provider-owned capability declaration, provider-owned
observation, read-only query, injected observation source port, bounded
decision and pure projection. No existing production file was modified, no
reflection or Spring annotation is used, and no startup behavior changes. Two
test classes were added: `AvailabilityProjectionTest` (9 tests) and
`AvailabilityArchitectureTest` (1 test). A valid active healthy configured
entitled provider with a fresh matching observation yields `AVAILABLE` without
ever becoming executable; unknown, ambiguous, version-, type-, profile- and
observation-mismatched capabilities refuse; missing actor or required
permission refuses before calling the observation source and leaks no provider
metadata; missing, failed, stale or future observations and disabled, draining,
unhealthy, degraded, unconfigured, unentitled, unready or unknown facts never
yield `AVAILABLE`; invalid declarations, observations, queries and freshness
bounds fail closed. `npm run check:backend` passes locally with 671
unit/architecture/contract tests and 8 packaged integration tests, Spotless
check (460 Java files) and JaCoCo thresholds met. Named limits: no HTTP,
OpenAPI, frontend or UI; no schema, migration or persisted store; no
entitlement store; no live health, schema or package admission check; no
dynamic loader, signature verification, provider implementation, Spring or
startup wiring, cache, dependency, manifest or capability-matrix status change;
no activation, gate mapping, staging or production action. Only the bounded
FND-13 read-only socle advances; no other engine or layer status changes.
Remote E3: commit `bbcdf04` pushed to `origin main`; Foundation run
`52941533104` passed all five jobs on 2026-12-31 on attempt 1 (confirmed with
`gh run watch --exit-status`; remote backend 671 unit, architecture and
contract tests and 8 packaged integration tests with BUILD SUCCESS, remote
documentation 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458
tooling tests, remote frontend 174 tests across 23 files, remote security and
migrations passed).

**Bounded FND-19 pure policy contract — 2026-12-31 (D-05 recorded; E1 local complete; remote E3 qualification passed in Foundation run `52968441335` at `de70d4d`).**
Under the owner instruction "continue" continuing the announced Wave B order,
D-05 approves option A for this single bounded lot only: policy contract
`1.0.0` owned by `access`, no contextual attribute admitted, decision revision
identity as contract version plus pinned positive `authorizationRevision`,
immutable revisioned `ALLOW`/`DENY` decision with bounded safe reasons and
non-enumerating denial, evaluation pure and fail-closed behind existing
`AccessDecision` and `PermissionEvaluator`, discovery, flags and future
entitlements never granting a permission or bypassing provider checks, and
only inert tests. Scope out (named limits): no expression language, DSL, rule
interpreter or authoring, no general ABAC or contextual, resource, ownership,
time or device attribute, no wildcard, inheritance, delegation, impersonation
or support access, no policy persistence, schema, table, migration or decision
history, no policy UI, no HTTP/OpenAPI/frontend change, no startup wiring,
filter, controller or existing route rewrite, no cache or cross-node
distribution, no new audit writer or `security_attempts` change, no change to
`Permission`, `RoleCode` or `authorizationRevision` semantics, no new Maven
module, package root, Modulith root, cross-root edge, dependency, configuration
key or manifest change, no activation, gate mapping, staging or production
action.

**Implementation record — 2026-12-31 (E1 local and remote E3 complete in Foundation run `52968441335` at `de70d4d` on attempt 1).**
Four production types live only in the existing
`com.authoritypro.platform.access.domain` and
`com.authoritypro.platform.access.application` packages: `PolicyOutcome`,
`PolicyReason`, immutable `PolicyDecision` and pure `PolicyEvaluator`. The
decision carries policy version `1.0.0`, the pinned `authorizationRevision`
(zero only when invalid input cannot supply a valid one), one outcome and one
bounded reason; `ALLOW` requires `PERMITTED` and a positive revision, while
`PERMITTED` is rejected on `DENY`. The evaluator delegates effective role and
grant resolution to the existing `AccessDecision` and `PermissionEvaluator`,
refuses any non-empty contextual attribute with `CONTEXT_NOT_SUPPORTED`,
copies the selection revision without minting or relaxing it, returns
`SCOPE_UNRESOLVED` for absent, foreign, stale, out-of-subtree or unknown-role
grants, `PERMISSION_DENIED` when a resolved role lacks the explicit permission,
`INVALID_REQUEST` for absent or malformed inputs, and converts runtime
evaluation failure into a denial. No existing production file was modified,
so existing HTTP and JDBC policies are unchanged. Two test classes were added:
`PolicyEvaluatorTest` (9 tests) and `PolicyArchitectureTest` (1 test). `npm run
check:backend` passes locally with 681 unit/architecture/contract tests and 8
packaged integration tests, Spotless check (466 Java files) and JaCoCo
thresholds met. Named limits: no expression language, ABAC or attributes; no
persistence, decision history, UI or audit; no HTTP, route wiring, cache or
startup wiring; no new root, module, dependency, manifest or configuration key;
no activation, gate mapping, staging or production action. Only the bounded
FND-19 pure decision contract advances; no other engine or layer status changes.
Remote E3 qualification: commit `de70d4d` pushed to `origin main`; Foundation run `52968441335` passed all five jobs on 2026-12-31 on attempt 1 (confirmed with `gh run watch --exit-status`; remote backend 681 unit/architecture/contract tests and 8 packaged integration tests with BUILD SUCCESS, remote documentation 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests, remote frontend 174 tests across 23 files, remote security and migrations passed). E1 and E3 validate the bounded socle only.

## 10. What must not be started yet

- Any of the 52 business modules, builders, studios, portals, PWA or mobile app.
- Any further FND-14 increment beyond the bounded section 9 socle: no generic
  dispatcher, event registry or consumer, durable event, command-idempotency
  activation, deadline enforcement, HTTP exposure or schema without a separate
  explicit owner go.
- Any further FND-18 increment beyond the bounded read-only deployment socle:
  no tenant or company settings, persisted override store, schema or migration,
  write path, revisioned write, atomic audit, hot-change lifecycle, drift
  detection, HTTP status report, cache or startup wiring without a separate
  explicit owner go.
- Any further FND-13 increment beyond the bounded read-only availability
  projection: no HTTP query surface, schema, migration or persisted store, no
  entitlement store, live health or schema check, package admission, dynamic
  loader, signature verification, provider implementation, startup wiring or
  manifest `0.1.0` change without a separate explicit owner go.
- Any further FND-19 increment beyond the bounded pure policy decision contract:
  no expression language, DSL or rule authoring, general ABAC or contextual
  attributes, policy persistence or decision history, policy UI, route
  rewiring, cache, decision audit or activation without a separate explicit
  owner go.
- AI platform, provider integration, marketplace, licensing or commercial
  metering.
- A new Modulith root, Maven module, shared kernel or dependency; hot-loading
  or dynamic package loading (ADR-0008); a script or expression engine
  (ADR-0009).
- A second durable publication mechanism, broker, scheduler or workflow
  authority (ADR-0006, ADR-0031).
- Any W-series activation, caller, poller, enrollment, OS keystore/TPM key
  custody, key rotation, bootstrap audit writer, ADR-0032 gate mapping or
  production launcher without a separate explicit owner decision.
- Any hosted staging execution, purchase, DNS, TLS or secret action before a
  signed S0 decision.
- Any main-database migration or production deployment under ADR-0015 option B
  and the current NOT APPROVED status.

## 11. Security considerations

The boundaries below are already accepted and apply to every proposed
increment; none is waived by an engine lot.

- Authorization is evaluated by the owning module before execution and repeated
  at invocation; discovery, a registry declaration, a flag, an entitlement or a
  UI route never grants a permission.
- Tenant context and membership are verified server-side; absent scope fails
  closed; RLS remains mandatory defense in depth.
- Critical audit is an in-transaction append on the owner's write path, never a
  best-effort event listener.
- Payloads, metrics, logs and audit records carry no secret, credential,
  tenant identifier label or raw key material; configuration metadata never
  carries secrets and cannot disable authentication, RLS or audit.
- Executable state remains false or absent: no provenance or admission result
  grants execution; the trust anchor file stays empty until a trust ceremony is
  separately authorized.
- Production mode fails closed and the main database stays at V1.

## 12. Failure modes

| Wrong interpretation to refuse | Verified reality |
|---|---|
| "An engine is documented, so it exists" | FND-17, FND-22 and FND-23 are `DOCUMENTÉ` and NOT IMPLEMENTED; FND-13 has only a bounded read-only availability projection socle (E1 local and E3 remote, Foundation run `52941533104` at `bbcdf04`) over inert declarations and an injected observation port, with no live state, entitlement store, HTTP, schema, package admission or startup wiring; FND-18 has only a bounded read-only deployment configuration socle (E1 local and E3 remote, Foundation run `52935419524` at `90546d6`) with no scoped settings, persistence, write path, audit, HTTP or startup wiring; FND-14 has only a bounded typed contract socle (E1 local and E3 remote, Foundation run `52932054203` at `1e3d23e`) with no dispatcher, event consumer, durable event, HTTP exposure or idempotency activation |
| "The static catalogue is live availability" | FND-13's bounded read-only projection answers from provider-owned declarations and an injected observation source with explicit unavailable/degraded/unknown reasons and a bounded freshness; it never returns executable authority, has no live health or schema source, no entitlement store and no package admission, and the five manifests publish no capabilities |
| "The bounded FND-13 lot authorizes live availability, entitlement lookup, package admission or manifest changes" | D-04 was recorded on 2026-12-31 only for the bounded read-only projection socle (E1 local and E3 remote, Foundation run `52941533104` at `bbcdf04`); HTTP, schema, persisted store, entitlement store, live health or schema check, package admission, dynamic loader, signature verification, provider implementation, startup wiring and manifest `0.1.0` changes need a separate explicit owner decision and remain not authorized |
| "Outbox and workflow qualified on disposable databases are activated" | P1–P3 are not activated; main database is at V1; activation needs D-08 and D-09 |
| "Local tests or CI green qualify a staging or production capability" | E1–E3 never become E4 or E5; S0–S5 and G2 are NOT MET and production is NOT APPROVED |
| "The bounded Level C exit exercised the trust boundary" | Trust material is empty; no real key, anchor, signature or admitted package exists |
| "A flag or entitlement is a permission" | ADR-0032 keeps four independent gates; none is implemented and none widens authorization |
| "The bounded FND-14 lot authorizes the rest of the engine wave" | D-01 and D-02 were recorded on 2026-12-31 only for the bounded section 9 FND-14 socle (local E1 and remote E3, run `52932054203` at `1e3d23e`); no other engine, layer or increment is authorized |
| "The bounded FND-18 lot authorizes configuration persistence, scoped settings or a write path" | D-03 was recorded on 2026-12-31 only for the bounded read-only deployment socle (E1 local and E3 remote, Foundation run `52935419524` at `90546d6`); tenant or company settings, persisted overrides, write path, atomic audit, HTTP, cache and startup wiring need a separate explicit owner decision and remain not authorized |
| "The bounded FND-19 lot authorizes ABAC, an expression language or route rewiring" | D-05 was recorded on 2026-12-31 only for the bounded pure policy contract `1.0.0` socle (E1 local and remote E3 complete in Foundation run `52968441335` at `de70d4d`); contextual or resource attributes, general ABAC, expression language or DSL, policy persistence, UI, decision history, route or policy rewiring, cache, decision audit and activation need a separate explicit owner decision and remain not authorized |

## 13. Observability

No runtime observability change is made by this dossier. Any future increment
that adds metrics must use the existing bounded-label runtime observability
pattern without tenant identifiers and may add alert rules only for metric
families that exist in the loopback scrape; deployment of monitoring remains
out of scope.

## 14. Tests

No test was added or executed for this dossier itself. For the bounded FND-14
lot authorized on 2026-12-31, the three test classes listed in the section 9
implementation record were added (11 tests); local `npm run check:backend`
reports 661 unit/architecture/contract tests and 8 packaged integration
tests, Spotless check and JaCoCo met, and remote E3 qualification passed in
Foundation run `52932054203` at `1e3d23e` (all five jobs green). For the
bounded read-only FND-18 lot recorded in section 9 under D-03, two test
classes were added (7 tests: `ConfigurationEngineTest` 6 and
`ConfigurationArchitectureTest` 1); local `npm run check:backend` passes with
661 unit/architecture/contract tests and 8 packaged integration tests,
Spotless check and JaCoCo met, and remote E3 qualification passed in
Foundation run `52935419524` at `90546d6` (all five jobs green on attempt 2
after a transient Maven wrapper download failure on attempt 1). For the
bounded read-only FND-13 lot recorded in section 9 under D-04, two test
classes were added (10 tests: `AvailabilityProjectionTest` 9 and
`AvailabilityArchitectureTest` 1); local `npm run check:backend` passes with
671 unit/architecture/contract tests and 8 packaged integration tests,
Spotless check (460 Java files) and JaCoCo met, and remote E3 qualification
passed in Foundation run `52941533104` at `bbcdf04` (all five jobs green on
attempt 1). For the bounded FND-19 lot recorded in section 9 under D-05, two
test classes were added (10 tests: `PolicyEvaluatorTest` 9 and
`PolicyArchitectureTest` 1); local `npm run check:backend` reports 681
unit/architecture/contract tests and 8 packaged integration tests, Spotless
check (466 Java files) and JaCoCo met; remote E3 qualification passed in Foundation run `52968441335` at `de70d4d` (all five jobs green on attempt 1; remote backend 681 unit/architecture/contract tests and 8 packaged integration tests, documentation 0 errors with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests, frontend 174 tests across 23 files, security and migrations passed). No
test exists for any other proposed increment.

## 15. Acceptance criteria for this dossier

1. It is indexed in the [documentation index](../README.md) and every link
   resolves.
2. Its preparation changed no capability-matrix status value, ADR, plan gate,
   code, schema, dependency or configuration; the separate bounded FND-14,
   FND-18, FND-13 and FND-19 lots recorded in section 9 after D-01/D-02, D-03,
   D-04 and D-05 keep the matrix status value and add no schema, dependency or
   configuration.
3. Every status statement is traceable to a linked repository document, ADR or
   evidence record, and the matrix and target architecture remain the single
   authorities they link to.
4. The first increment is bounded by recorded D-01 and D-02 decisions
   (2026-12-31) with explicit in-scope, out-of-scope and acceptance criteria;
   every other increment remains not authorized.

## 16. Related documents

- [Global capability status matrix](../16-GLOBAL-PLATFORM-BLUEPRINT/GLOBAL-CAPABILITY-STATUS-MATRIX.md)
- [Platform ownership and dependency matrix](../16-GLOBAL-PLATFORM-BLUEPRINT/PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md)
- [Blueprint governance and change process](../16-GLOBAL-PLATFORM-BLUEPRINT/BLUEPRINT-GOVERNANCE-AND-CHANGE-PROCESS.md)
- [Global master blueprint — documentary consolidation](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md)
- [Target architecture](../02-ARCHITECTURE/TARGET-ARCHITECTURE.md)
- [Module runtime](../03-CORE/MODULE-RUNTIME.md)
- [Command, query and event engine](../03-CORE/COMMAND-QUERY-EVENT-ENGINE.md)
- [Configuration engine](../03-CORE/CONFIGURATION-ENGINE.md)
- [Outbox, inbox and idempotency](../03-CORE/OUTBOX-INBOX-IDEMPOTENCY.md)
- [ADR-0006](../adr/ADR-0006-outbox.md) · [ADR-0008](../adr/ADR-0008-plugin-runtime.md) · [ADR-0009](../adr/ADR-0009-script-engine.md) · [ADR-0014](../adr/ADR-0014-named-module-exports.md) · [ADR-0015](../adr/ADR-0015-main-database-level.md)
- [ADR-0025](../adr/ADR-0025-bounded-attempt-admission.md) · [ADR-0029](../adr/ADR-0029-registry-consolidation.md) · [ADR-0030](../adr/ADR-0030-catalogue-ucc-separation.md) · [ADR-0031](../adr/ADR-0031-commander-runtime-durable-publication.md)
- [ADR-0032](../adr/ADR-0032-entitlement-license-flag-permission.md) · [ADR-0033](../adr/ADR-0033-ai-gateway-tool-authorization.md) · [ADR-0034](../adr/ADR-0034-business-module-composition-root.md) · [ADR-0035](../adr/ADR-0035-level-c-extensibility-contracts.md)
- [ADR-0036](../adr/ADR-0036-control-center-runtime-bootstrap-client.md) · [ADR-0037](../adr/ADR-0037-identity-oidc-federation.md) · [ADR-0038](../adr/ADR-0038-control-center-runtime-bootstrap-production-operations.md)
- [Current state](../15-FOUNDATION-9.5/CURRENT-STATE.md)
- [Implementation evidence matrix](../15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md)
- [Master directive Phase 0 audit and roadmap](../15-FOUNDATION-9.5/MASTER-DIRECTIVE-PHASE-0-AUDIT.md)
- [Dependency and boundary map](../15-FOUNDATION-9.5/DEPENDENCY-AND-BOUNDARY-MAP.md)
- [Level B design overview](../17-LEVEL-B-CONTRACTS/00-LEVEL-B-DESIGN-OVERVIEW.md)
- [Level C contract design](../18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md)
- [Level C exit decision brief](../18-LEVEL-C-EXTENSIBILITY/01-LEVEL-C-EXIT-DECISION-BRIEF.md)
- [Level D entry decision brief](../19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md)
- [ADR-0006 decision record](../19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md)
- [Level D exit evidence and release record](../19-LEVEL-D-EXECUTION/04-LEVEL-D-EXIT-EVIDENCE-AND-RELEASE-RECORD.md)
- [Staging S0 owner decision dossier](../19-LEVEL-D-EXECUTION/06-STAGING-S0-OWNER-DECISION-BRIEF.md)
- [Hosted staging pre-purchase preparation runbook](../19-LEVEL-D-EXECUTION/07-HOSTED-STAGING-PREPARATION-RUNBOOK.md)
- [Documentation standards](../00-GOVERNANCE/DOCUMENTATION-STANDARDS.md)
