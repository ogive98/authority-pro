# Platform Ownership and Dependency Matrix

**Decision status:** PROPOSED ownership and consolidation decisions. The
observed boundaries are evidence; every proposed decision below requires an ADR
and owner approval. This document resolves nothing by code.

**Delivery status:** Documentation and read-only audit only. No module, registry,
engine, dependency or schema is changed. The observed baseline is `main` /
`49d7973` (2026-12-12).

**Dated update — 2026-12-22:** the owner deferred durable publication (option C
of `docs/03-CORE/OUTBOX-DECISION-DOSSIER.md`); ADR-0006 stays PROPOSED, no
mechanism is selected, no spike is authorized and Level D is not opened.

**Dated update — 2026-12-24:** the owner recorded option A of the Level D
entry decision brief
(`docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md` §4): Level A
closed at bounded-closure level, the bounded Level C exit accepted as
"C approved", the bounded ADR-0006 spike tranche authorized (not executed) and
Level D OPEN at entry gate only. The §4.2 rows and their gates below stay
unchanged: the spike is evidence only and selects no authority; the Level D
ADRs (COMMANDER and workflow ownership, scheduler primitive, queue/worker,
compensation/recovery) and the ADR-0006 selection record remain open.

**Dated update — 2026-12-24 (spike executed):** the authorized bounded ADR-0006 spike was executed the same day as one isolated run (`f89ac7af-7edf-4f48-892b-7214af01c209`) on the disposable database `authority_pro_ld_spike`, created and dropped by the guarded tool `npm run spike:adr0006`; the main database was never opened and stayed at V1, other databases and protected containers were unchanged; option 1 (Spring Modulith 2.1.3 JDBC registry with a spike-only `tenant_id`/RLS adapter) PASS rows 1–5, 11, 12 and FAIL rows 6–10, option 2 (spike-owned explicit outbox) PASS all 12 rows of the dossier §5 matrix (evidence record `docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`, which lists the retained test-only evidence); ADR-0006 stays PROPOSED, no mechanism is selected, Level D stays OPEN at entry gate only and the exit evidence stays NOT MET. The rows and gates
below stay unchanged: the spike is evidence only and selects no authority.

**Dated update — 2026-12-24 (option 2 selected; production-readiness programme
authorized):** the owner selected option 2 explicit transactional outbox for
ADR-0006 (ACCEPTED; decision record
`docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`): Runtime owns the
single durable publication log, per-consumer delivery state, work schedule and
dispatcher, with an explicit consumer inbox for local effects; no framework
registry and no competing producer log. The production-readiness increments
P1–P5 are authorized (H09 excluded; prepare without deploying; Standard/PITR
designed and validated on a disposable database with real-volume acceptance
withheld). The rows below record the selected mechanism; implementation is NOT
IMPLEMENTED and the Level D ADRs for worker technology, state store schema,
misfire policy, COMMANDER and workflow ownership, queue/worker and
compensation/recovery remain to be recorded in their increments.

**Dated update — 2026-12-24 (P4 production hardening prepared and P5 bounded Level D exit recorded):** P4 and P5 add no root, export, scheduler, event log or ownership change. Prepared deployment templates, the secret contract, gates G1–G8 and the disposable Standard/PITR validation stay operational preparation inside the existing ownership boundaries; P5 records the bounded Level D exit evidence, final audit and release record (`docs/19-LEVEL-D-EXECUTION/04-LEVEL-D-EXIT-EVIDENCE-AND-RELEASE-RECORD.md`) with no production deployment or activation, main database at V1 and H09 excluded. A separate COMMANDER PBC/UI and builders remain future.

**Dated update — 2026-12-24 (P3 Runtime-root durable workflow runtime implemented locally and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`):** P3 records the remaining Level D workflow decisions in production code inside the existing Runtime root rather than a new root: V13 adds six owner-owned forced-RLS workflow tables (twelve runtime tables total), `JdbcWorkflowRuntime` is the sole durable workflow-state writer, the selected outbox/inbox remains the only publication mechanism and `JdbcRuntimeScheduler` remains the only scheduler primitive (its refresh now covers workflow `next_action_at`). Workflow definitions, versioning, commands, per-step authorization, transactional effects receipts, lease fencing/recovery, retries, approvals, suspend/resume, cancel, reverse compensation, history, safe lifecycle outbox events and simulation are implemented locally 2026-12-24 and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`; a separate COMMANDER PBC/UI and P4–P5 are not implemented.

**Scope:** Duplicate registries, metadata ownership, execution engines, workflow
and scheduling responsibilities, event infrastructure, authorization
mechanisms, AI model access, connector management, data ownership, lifecycle
responsibilities, and the boundaries between Thunder Core, Thunder Control,
Module Runtime, Capability Registry, contract infrastructure, COMMANDER, AI
Gateway, Integration and the UI platform.

## 1. Method

1. Read the observed code boundaries, migrations, descriptors, frontend modules
   and existing evidence. A Java package name is not ownership evidence; a table,
   migration, descriptor and test together are.
2. Read the target documents and the global blueprint. Repeated labels such as
   `Engine`, `Registry`, `Manager` and `Builder` are treated as candidate
   responsibilities until an owner and contract are assigned.
3. Report a conflict when the same responsibility has two independent owners or
   when one component is described as both authority and projection.
4. Propose a single authority and the required ADR. Do not implement it.
5. Preserve historical evidence. A newer target does not erase a bounded
   delivery record.

## 2. Observed ownership

| Context | Owns | Does not own | Current evidence |
|---|---|---|---|
| Identity | Principals, credentials, factors, sessions, recovery | Tenant permissions, business data | `identity` root; V3/V4/V6/V7/V8 |
| Tenancy | Tenant, company, site hierarchy; membership lifecycle | Authorization decisions | `tenancy` root; V1 |
| Access | Roles, permissions, scoped grants, decisions | Caller identity, tenant business data | `access` root; V3/V5 |
| Audit | Critical audit records, attempts, integrity, retention | Business payloads | `audit` root; V2/V9/V10; H08 |
| Runtime | Compiled descriptors, technical inventory, validation, readiness; proposed dispatch/context | Business rules, installation | `runtime` root; L02/L06 |
| Contracts | Versioned schemas, error model, envelopes | Storage | Manifest `0.1.0`; test OpenAPI; contract catalogue |
| Durable work | Outbox, inbox, jobs, retries | Business effects | Runtime owns the selected explicit outbox/inbox; consumers own inbox effects | P1 implemented and remotely qualified on disposable databases 2026-12-24 (CI run `51605181175` at `c06d1cd`): V11 forced-RLS `runtime` schema, allowlisted transactional publisher, transactional consumer inbox and token-fenced dispatcher; P2 adds the single `JdbcRuntimeScheduler` owning `work_schedule`, `WorkerIdentity`, V12 command idempotency and bounded runtime observability locally and remotely qualified on disposable databases 2026-12-24 (CI run `51622161106` at `bba6878`, all five jobs passed); P3 adds the Runtime-root durable workflow runtime (V13 six workflow tables, twelve runtime tables total; immutable versioned definitions, idempotent commands, per-step authorization, transactional effects receipts, lease fencing/recovery, retries/backoff, approvals, suspend/resume, cancel, reverse compensation, history, safe lifecycle outbox events, simulation) implemented locally 2026-12-24 and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`; P4 production hardening prepared (not deployed) with disposable Standard/PITR validation and P5 bounded Level D exit evidence and release record recorded 2026-12-24 (bounded exit, not a production release; H09 excluded; main database V1) |
| Configuration | Typed scoped configuration and entitlements | Secret storage | PARTIAL: environment only |
| Operations | Health, logs, metrics, diagnostics, recovery | Application data | PARTIAL: local tooling, health, backup demo |
| Frontend | Session state, scope, inventory/audit read models, route composition | Permissions or business rules | Angular `core/*`, `features/*` |

The observed Java graph has exactly one cross-root edge:
`access -> audit::attempt-admission`. This is a bounded exception approved by
[ADR-0025](../adr/ADR-0025-bounded-attempt-admission.md), not a general
permission to open modules.

## 3. Single-owner register

The "Consumers" column lists allowed readers or callers, not co-owners. A
consumer cannot independently implement the same responsibility.

| Responsibility | Authoritative owner | Consumers | Current evidence | Conflict risk |
|---|---|---|---|---|
| Identity of a person or service account | Identity | Access, tenancy, UI | V3/V7 | Medium: AI agents need identities |
| Credentials, password reset and sessions | Identity | UI, operator tools | V4/V6/V8 | Low |
| Tenant/company/site hierarchy | Tenancy | Access, UI, future modules | V1 | Medium: site selectors not exposed |
| Membership lifecycle | Tenancy | Identity bootstrap, Access | V1 | Medium: cross-schema reads exist |
| Permission definitions and grants | Access | Runtime, UI, future modules | V3/V5 | High: entitlement and license can be mistaken for permission |
| Authorization decision | Access | Every protected route and provider | L05 | High: any new engine could reimplement checks |
| Critical audit append and read | Audit | Access, Identity, provider write paths | V2/V9/V10 | High: activity timeline and execution history can look like audit |
| Audit retention and integrity | Audit | Operations | V9/V10; ADR-0018/0024 | Medium: retention tool is not a scheduler |
| Module descriptor and boundary validation | Runtime | Build, UI inventory, operators | L02/L06 | High: Module Registry/Module Builder could become second validators |
| Capability declaration and availability | Runtime + provider contracts | UI, AI, COMMANDER, marketplace | Module Runtime §12 proposal | High: six registries could store the same declaration |
| Contract schema and compatibility | Contract owners; Runtime indexes | All consumers | Manifest `0.1.0`; contract catalogue | High: UCC could become a second contract engine |
| Configuration and feature state | Runtime / tenancy owner for values; Access for authorization | UI, modules | Environment-level only | High: feature flag could be treated as permission |
| Entitlement and license | Future Licensing | Runtime, marketplace, UI | Target only | High: entitlement could bypass Access |
| Durable event publication | Runtime, one selected mechanism | COMMANDER, consumers, Integration | ADR-0006 ACCEPTED 2026-12-24 — option 2 explicit transactional outbox owned by Runtime; P1 implemented and remotely qualified on disposable databases 2026-12-24 (V11 `runtime` schema, allowlisted publisher, inbox, dispatcher, replay, retention; CI run `51605181175` at `c06d1cd`); P2 scheduler primitive, worker identity, V12 command idempotency and bounded observability implemented locally and remotely qualified on disposable databases 2026-12-24 (CI run `51622161106` at `bba6878`, all five jobs passed); P3 workflow runtime built on it locally 2026-12-24 (remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`); P4 production hardening prepared (not deployed) and P5 bounded Level D exit evidence and release record recorded 2026-12-24 (bounded exit, not a production release; H09 excluded; main database V1) | High: COMMANDER, outbox and event bridge could each publish |
| Workflow definitions and orchestration | COMMANDER (future); Runtime-root workflow execution (P3 local) | UI, agents, marketplace | Target only | High: Workflow Runtime/Scheduler could become a second COMMANDER | P3 implements the durable workflow runtime inside Runtime (definitions, immutable versions, commands, authorization, history, compensation, simulation) locally 2026-12-24 and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`; no separate COMMANDER PBC/UI exists and definitions/orchestration UI remain future |
| Generic worker and scheduler primitives | Runtime (future) | COMMANDER, jobs | Target only | High: duplicate scheduling stores | P2 delivers the single `JdbcRuntimeScheduler` and `WorkerIdentity` inside Runtime (locally and remotely qualified 2026-12-24); standalone worker/scheduler products remain not implemented |
| Business rules | Owning business module (future) | COMMANDER, AI, UI | No business module | High: a generic Rules Engine could absorb domain rules |
| Business data | Owning business module (future) | Authorized contracts | No business data | High: cross-module SQL, data catalog or analytics could copy authority |
| AI model access | AI Gateway (future) | Assistant, agents, builders | Target only | High: each builder or agent could call providers directly |
| Connector definitions and credentials | Integration (future) | COMMANDER, AI, UI | Target only | High: Connector Registry and Integration Builder could duplicate |
| UI presentation and navigation | UI platform | Applications, builders | L07 bounded | High: Website/Application Builder could become a second UI runtime |
| Marketplace publication and trust | Future distribution platform | Customers, Runtime | Target only | High: signature could be treated as trust |
| Package installation and lifecycle | Runtime (future) | Marketplace, operators | Manifest static only | High: Marketplace could install directly |
| License/commercial metering | Future Licensing | Marketplace, Operations | Target only | High: metering could become authorization |
| Data catalog, quality and lineage | Data owners; future Data Platform coordinates | Analytics, AI | Target only | High: catalog could become a second data owner |

## 4. Duplication audit

Each row states the competing names, why the overlap matters, the proposed
decision and its gate. Every proposed decision is `PROPOSED — NOT APPROVED`.

### 4.1 Registries and metadata

| Competing names | Conflict | Proposed single authority | Gate |
|---|---|---|---|
| Module Registry, Module Runtime, Application Registry, Module Builder | Four labels can each claim module identity, descriptor validation and lifecycle | Runtime owns descriptor validation, immutable catalogue and lifecycle readiness; Module Registry is its read projection; Module Builder only drafts artifacts | Level B ADR |
| Capability Registry, Capability Engine, Application Discovery Engine, Capability Explorer | Discovery, availability and execution can be conflated | Runtime assembles one capability read model from provider declarations; Access retains authorization; no registry executes | Level B ADR |
| Contract Registry, Contract Engine, Schema Registry, OpenAPI document | Contract schemas, compatibility and endpoint docs can become competing sources | Contract owners own schemas; Runtime indexes exact versions; OpenAPI is the external HTTP view; no runtime database of executable contracts | Level B ADR |
| Metadata Engine, UAM, Application Metadata Engine, Feature Registry | One composition model can fracture into several metadata stores | One catalogue metadata model with provider-owned facts; UAM is the composition model, not a second registry | Level B ADR |
| Policy Registry, Policy Engine, Security Policy Engine | Policy definitions and authorization decisions can split | Access owns policy references and decisions; other components consume decisions only | Level C ADR |
| Connector Registry, External Application Registry, Integration Registry | External definitions can be duplicated | Integration owns connector definitions and credential references; no other registry stores credentials | Level C ADR |
| UI Registry, UI Extension Engine, Feature Registry | Navigation and extension slots can have several writers | UI platform owns approved contributions; builders propose, never write directly | Level E ADR |
| Agent/Tool Registry, AI Tool Registry, AI Model Registry | Tools, models and agents are different facts | AI Gateway owns model access; a single tool catalogue owns tool declarations; agent definitions have their own lifecycle | Level F ADR |

**Proposed consolidation:** one physical read model assembled by Runtime, with
logical views for module, capability, contract, policy, connector, UI and tool
facts. Each view has one writer or one provider-owned source. No view stores
business payloads, secrets or tenant data. A registry entry is never a
permission, entitlement, installation or execution grant.

### 4.2 Execution, workflow and scheduling

| Competing names | Conflict | Proposed single authority | Gate |
|---|---|---|---|
| COMMANDER, Workflow Engine, Workflow Runtime, Automation Engine | Definition, orchestration and generic execution can each claim workflow ownership | COMMANDER owns workflow definitions, composition, validation and orchestration; Runtime owns durable execution primitives | Level D ADR |
| Scheduler, Scheduling Engine, COMMANDER schedule trigger, Background Job Manager | Several timer stores and misfire policies | One scheduler primitive in Runtime; COMMANDER schedules functional workflows through it; no second timer table | Level D ADR |
| Event Engine, Event Bus, Event Publication Infrastructure, Event Bridge, Outbox | One fact can be published by several logs | One durable publication mechanism selected by ADR-0006; Event Bridge and COMMANDER consume it; no competing producer log | ADR-0006 |
| Queue Engine, Worker Infrastructure, Async Execution Engine | Queue and worker responsibilities can split between COMMANDER and Runtime | Runtime owns worker/lease/fencing primitives; COMMANDER owns workflow state and task semantics | Level D ADR |
| Rules Engine, Formula Engine, Policy Engine, Business Rule Designer | Authorization policy, calculation and business rules are three different things | Access owns authorization policy; Formula Engine owns bounded computation; business rules stay in the owning module | Level C/D ADR |
| Compensation Engine, Recovery Engine, Execution Recovery | Compensation, crash recovery and restore are different | Runtime owns execution recovery; compensation is an explicit provider-owned action; database restore remains Operations | Level D ADR |

**Proposed boundary:** COMMANDER is a workflow PBC, not the event transport, not
the worker runtime, not the scheduler store and not the authorization engine.
It consumes one durable mechanism, one scheduler primitive and the provider
contracts. The
[outbox contract](../03-CORE/OUTBOX-INBOX-IDEMPOTENCY.md) already forbids two
producer logs for one event path.

### 4.3 AI, integration and UI

| Competing names | Conflict | Proposed single authority | Gate |
|---|---|---|---|
| AI Gateway, AI Platform, AI Provider Abstraction, Model Registry | Model access, provider configuration and model metadata can split | AI Gateway owns all model access and provider credentials; Model Registry is its metadata projection | Level F ADR |
| Agent Runtime, AI Agent Builder, AI Assistant | Authoring, assistance and autonomous execution can blur | Builder drafts agents; Assistant proposes; Agent Runtime executes under explicit tools, permissions, budget and approval | Level F ADR |
| AI Tool Registry, Universal Action Registry, Capability Registry | The same authorized action can be declared three times | One provider capability declaration; AI tools and UI actions are filtered views with the same permission checks | Level F ADR |
| API Gateway, Platform HTTP boundary, Integration API Gateway | Inbound application API and outbound integration gateway are different | Platform HTTP boundary owns inbound `/api/v1`; Integration owns outbound connectors and external gateways | Level C ADR |
| Connector Framework, Integration Builder, Event Bridge | Authoring, credential storage and runtime event routing can overlap | Integration owns connector definitions, credentials and adapters; Event Bridge routes approved events; the Builder only drafts | Level C/E ADR |
| UI Platform, UI Runtime, Application Builder, Website Builder, Dynamic Component Engine | Rendering, authoring and runtime component loading can compete | UI platform owns the compiled renderer, design system and route registry; builders produce artifacts; no arbitrary runtime UI code | Level E ADR |
| UI Permission Engine, Access, Feature Flag/Entitlement | Three different gates can be collapsed into "visible" | Access decides permission; entitlement gates availability; feature flag gates exposure; UI hiding is never authorization | Level B/C ADR |

### 4.4 Data, audit and documents

| Competing names | Conflict | Proposed single authority | Gate |
|---|---|---|---|
| Audit Engine, Universal Audit Timeline, Activity Timeline, Execution History, Logs | Five records can be presented as one audit | Audit owns the append-only security ledger; activity, execution history and logs are separate projections with provenance and retention | Level B ADR |
| Data Catalog, MDM, Data Lineage, Knowledge Graph, Data Quality | Several catalogs can claim the same metadata | Each data owner owns its schema and facts; Data Platform coordinates catalog/lineage/quality views without copying authority | Level I ADR |
| Document Engine, Template Engine, Reporting Engine, Document-centric business module | Rendering, templates, reports and a business document domain are different | Document owns document lifecycle; Template owns rendering; Reporting owns report definitions; the business module owns its document-centric domain rules | Level E/G ADR |
| Notification Engine, Communication Engine, Email/SMS adapters | Delivery channels and user notifications can overlap | Communication owns channels/adapters; Notification owns user notification state and preferences | Level E ADR |
| Search Engine, Universal Search Index, Knowledge Retrieval | Three indexes may expose different authorization | Data owners publish scoped projections; Search and Retrieval consume them with permission filters; no private-table crawl | Level C/F ADR |
| Marketplace, Package Management, Module Lifecycle, Licensing | Distribution, installation, lifecycle and entitlement can be conflated | Marketplace distributes; Runtime installs/activates; Licensing grants entitlement; none bypasses Access | Level H ADR |

## 5. Special boundary statements

### 5.1 Thunder Core and Thunder Control

Thunder Core is the business-neutral technical foundation. Thunder Control is
the management and administration experience over approved runtime facts. It is
not a backdoor: it cannot bypass module contracts, authorization, RLS or audit.
Thunder Control reads status, inventory, dependencies, health, configuration and
audit through authorized projections; it does not become a second writer of
module state.

### 5.2 Module Runtime, Module Registry and Contract Registry

Runtime owns descriptor validation, immutable catalogue assembly, duplicate and
cycle detection, readiness and the proposed availability projection. A Module
Registry is a read view over those facts, not a second validator. Contract
owners own schemas and versions; Runtime indexes exact tuples and compatibility;
a Contract Registry does not execute contracts.

### 5.3 COMMANDER, Runtime and the durable mechanism

COMMANDER owns workflow definitions, composition, validation, orchestration and
execution history semantics. Runtime owns durable publication, worker leases,
scheduling primitives and recovery. The selected durable mechanism is the only
producer log for a given event path. A workflow step calls provider capabilities
through their contracts; it never writes a private table.

### 5.4 AI Gateway and provider data

AI Gateway owns model access, provider credentials, quotas, cost and usage
accounting. It does not own business data, permissions or audit. Providers own
their data and invariants. An AI tool is a thin, authorized capability view; it
uses the same permission and tenant checks as any caller. An agent cannot hold a
universal database credential or a platform bypass.

### 5.5 Integration and connectors

Integration owns connector definitions, scoped credential references, protocol
adapters and external application registries. It does not own business rules or
private module tables. Connectors use allowlisted destinations, bounded
payloads, authenticated callbacks and reconciliation for unknown outcomes.

### 5.6 UI platform and builders

The UI platform owns the compiled renderer, design system, route registry,
navigation, accessibility and localization. Builders produce governed artifacts
that pass the same validators. The UI platform does not own business rules or
permissions, and builders do not gain runtime execution rights.

### 5.7 Licensing, entitlement, feature flag and permission

| Gate | Question | Owner | Not allowed |
|---|---|---|---|
| Permission | May this actor perform this action on this resource? | Access | License or UI visibility |
| Entitlement | Is this capability included in the purchased plan? | Future Licensing | Granting a permission |
| Feature flag | Is this capability exposed for this scope? | Runtime/configuration | Replacing authorization |
| Installation | Is the code present and validated? | Runtime | Granting entitlement |
| Activation | Is the component enabled for this scope? | Runtime/tenancy | Granting permission |

All five checks are separate. A paid, installed, enabled and visible capability
can still be denied by Access.

### 5.8 Audit, activity, execution history and logs

Audit is the append-only security ledger with atomic sensitive-write behavior.
An activity timeline is a user-facing projection. Execution history belongs to
the execution owner (COMMANDER or Runtime). Technical logs are operational.
They may correlate by IDs but never become interchangeable ledgers. Dismissing
an activity item never edits audit.

## 6. Dependency map

### 6.1 Current allowed graph

```
UI/HTTP adapter
  -> Identity (authentication)
  -> Tenancy (membership and scope)
  -> Access (authorization decision)
  -> Runtime (published inventory/capability read contracts)
  -> Audit (critical append through the owning contract)
  -> PostgreSQL (RLS, tenant-local transaction)
```

The only Java edge between the five roots is
`access -> audit::attempt-admission`. The diagram is a logical flow, not
permission to add imports.

### 6.2 Future allowed direction

```
Business module A --published command/query/event--> Business module B
        |                                                   |
        +--> Runtime metadata/availability                  +--> Access decision
        +--> Audit append                                   +--> Audit append
        +--> Integration connector                          +--> one durable event mechanism
```

Rules:

1. No module reads or writes another module's tables, repositories or entities.
2. Cross-module communication uses published commands, queries, events or
   capability interfaces with exact versions.
3. `platform.*` never depends on `modules.*`. Inversion is through governed
   extension points only.
4. No circular dependencies. A cycle is rejected before activation.
5. No shared "utils" package accumulating business logic.
6. No hidden global state or static mutable singleton carrying tenant data.
7. No framework annotation from one module's internals leaking into another.
8. Frontend filtering is never a security control.

### 6.3 Extraction rule

A logical component becomes an independent service only for a measured reason:
independent scaling, independent operational lifecycle, strong isolation,
separate release cadence, network or infrastructure boundary, clear data
ownership or measured performance. The default remains one modular monolith.

## 7. Data and schema ownership

The existing
[database and migration map](../15-FOUNDATION-9.5/phase-2/03-DB-OWNERSHIP-AND-MIGRATION-MAP.md)
owns the detailed V1–V11 map. Summary:

| Migration | Owner | Content | Main database |
|---|---|---|---|
| V1 | Tenancy | Tenant/company/site/membership foundation | Applied |
| V2 | Audit | Audit records and attempts | Isolated/disposable only |
| V3 | Identity/Access | Accounts, roles, permissions, grants | Isolated/disposable only |
| V4 | Identity | Session store and provisioning | Isolated/disposable only |
| V5 | Access/Runtime | Platform inventory permission | Isolated/disposable only |
| V6 | Identity | Durable login throttle | Isolated/disposable only |
| V7 | Identity | Account lifecycle grants | Isolated/disposable only |
| V8 | Identity | Password reset grants | Isolated/disposable only |
| V9 | Audit | Retention tenant enumeration | Isolated/disposable only |
| V10 | Audit | Orphan-tenant enumeration | Isolated/disposable only |
| V11 | Runtime | Durable publication outbox/inbox, replay audit and work schedule | Isolated/disposable only (P1; remote qualification passed in CI run `51605181175` at `c06d1cd`) |

The main database remains at V1 under ADR-0015 option B. Future business schemas
are owned by their module; no cross-owner join, shared table or second writable
authority. A data catalog or analytics projection must not copy authority.

## 8. Lifecycle ownership

| State | Who changes it | Required check | Must not |
|---|---|---|---|
| Draft | Authoring owner | Schema and ownership draft | Claim availability |
| Validated | Runtime validator | Structural and semantic validation | Grant permission |
| Approved | Owner/authority | Review, ADR/N-level, evidence | Install code |
| Available | Runtime | Compatibility, health, exact version | Grant entitlement |
| Enabled | Tenant/company administrator | Entitlement and scope | Bypass Access |
| Disabled | Administrator/operator | Drain and audit | Delete data |
| Deprecated | Owner | Replacement, migration, window | Remove immediately |
| Retired | Owner/operator | Consumer drain, data policy | Reverse migrations silently |
| Archived | Records owner | Retention/legal hold | Become executable |

Installation, activation, entitlement, authorization and execution are five
distinct conditions. A component can be installed but not activated, activated
but not entitled, entitled but not authorized for a specific action.

## 9. Proposed ADR queue

No ADR file is created by this documentation task. Each item is a proposal for a
future owner decision.

| Proposed ADR | Decision needed | Blocks | Level |
|---|---|---|---|
| Registry consolidation and single authority | One read model versus separate registries; who writes each fact | Capability registry, module registry, contract registry | B |
| Catalogue metadata and UCC separation from manifest `0.1.0` | Catalogue schema version, field ownership, unknown-field policy | Metadata, UCC, capability descriptors | B |
| COMMANDER, Runtime and durable publication boundary | Workflow state owner, worker/scheduler owner, one producer log | COMMANDER, workflow runtime, scheduler | D |
| Entitlement, license, feature flag and permission | Four independent gates and their contracts | Licensing, feature flags, marketplace | B/H |
| AI Gateway and tool authorization boundary | Model access, tool registry, agent permissions, data exposure | AI platform, agents, builders | F |
| Business module composition root and manifest dialect | Where future modules live; whether a new manifest schema is needed | First business module | G |

As of 2026-12-14 these decisions are recorded: [ADR-0029](../adr/ADR-0029-registry-consolidation.md) (approved) and
[ADR-0030](../adr/ADR-0030-catalogue-ucc-separation.md),
[ADR-0031](../adr/ADR-0031-commander-runtime-durable-publication.md),
[ADR-0032](../adr/ADR-0032-entitlement-license-flag-permission.md),
[ADR-0033](../adr/ADR-0033-ai-gateway-tool-authorization.md) and
[ADR-0034](../adr/ADR-0034-business-module-composition-root.md) (approved the
same day). Approval authorizes design work only: implementation remains
unauthorized until Foundation 9.5 closure and each level gate.

## 10. Open conflicts requiring owner decision

1. The global blueprint names 64 engine responsibilities; the founding blueprint
   names 42 engines. The difference is refinement, not 22 new services, but the
   owner must approve the consolidated engine register.
2. The global blueprint names seven logical registries; the repository has one
   static Runtime catalogue. The owner must decide whether one physical read
   model with logical views is acceptable.
3. The global blueprint's 14 metadata families cannot be represented in the
   frozen eleven-field manifest. The owner must decide when a new catalogue
   dialect is approved, without changing `0.1.0` retroactively.
4. The global blueprint assigns workflow scheduling to COMMANDER and generic
   scheduling to the platform; the repository has no scheduler. The owner must
   decide one scheduler primitive before COMMANDER implementation.
5. The global blueprint assigns model access to AI Gateway; no provider,
   credential or egress policy is approved.
6. The global blueprint's 52 business modules are outside Core, but the
   repository has no business composition root. The owner must approve the root
   and the first module scope separately.

## 11. Related documents

- [Global blueprint](MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md)
- [Global capability status matrix](GLOBAL-CAPABILITY-STATUS-MATRIX.md)
- [Governance and change process](BLUEPRINT-GOVERNANCE-AND-CHANGE-PROCESS.md)
- [Extension contract register](EXTENSION-CONTRACT-REGISTER.md)
- [Phase 2 module ownership matrix](../15-FOUNDATION-9.5/phase-2/01-MODULE-OWNERSHIP-MATRIX.md)
- [Phase 2 database ownership map](../15-FOUNDATION-9.5/phase-2/03-DB-OWNERSHIP-AND-MIGRATION-MAP.md)
- [Thunder Core](../03-CORE/THUNDER-CORE.md)
- [Thunder Control](../03-CORE/THUNDER-CONTROL.md)
- [Module Runtime](../03-CORE/MODULE-RUNTIME.md)
- [Outbox contract](../03-CORE/OUTBOX-INBOX-IDEMPOTENCY.md)
- [Contract catalogue](../15-FOUNDATION-9.5/phase-2/02-CONTRACT-CATALOGUE.md)
