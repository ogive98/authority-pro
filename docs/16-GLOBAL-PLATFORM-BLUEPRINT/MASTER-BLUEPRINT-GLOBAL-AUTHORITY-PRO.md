# Authority Pro — Global Platform Blueprint (Target)

**Decision status:** DOCUMENTARY CONSOLIDATION ONLY. This document records the
global product target supplied on 2026-12-12 and reconciles it with the existing
repository. It approves no architecture change, module, engine, builder, schema,
contract dialect, dependency, deployment or business rule. The binding sources
remain owner decisions, ADRs, the Platform Constitution and the
[immutable founding blueprint](../MASTER-BLUEPRINT.md).

**Delivery status:** The Foundation 9.5 baseline is bounded, not complete. L02–L07
have bounded implementations and isolated qualification evidence; L08 has a
bounded acceptance record; H09 execution is deferred by the owner. The main
database remains at V1 under [ADR-0015](../adr/ADR-0015-main-database-level.md).
No business module, builder, COMMANDER runtime, AI service, marketplace or
universal capability registry is implemented.

**Scope:** The twelve global product families, canonical taxonomy, metadata
families, Universal Capability Contract (UCC), registry architecture, 52 business
modules, 15 primary builders plus six named studio views, 64 engine
responsibilities, COMMANDER, AI and agentic platform, applications and portals,
connectivity, data platform, marketplace, operations, security, ownership,
dependency and versioning models, status vocabulary and evolution levels A–I.

**Non-scope:** Application code, tests, database schemas, migrations,
dependencies, Docker resources, permissions, runtime behavior, deployment,
release, commit or push. No business fixture, demo data or executable plugin is
authorized. A catalogue entry is never implementation evidence.

**Source of record:** [Global blueprint source](SOURCES/GLOBAL-BLUEPRINT-2026-12-12.md),
SHA-256 `c1a98acce380fcf3e2f1a4cc8edb25e3e40bfa555286faf427259d98969513bc`.
Provenance and the two received prompts are recorded in the
[source register](SOURCES/SOURCE-REGISTER.md).

## 1. Purpose and precedence

This document answers one question: what is the target platform, and how does it
fit the already approved foundation without forcing a rewrite?

It is deliberately subordinate. When two records disagree, apply this order:

| Priority | Authority | Effect |
|---:|---|---|
| 1 | Explicit owner decisions and approved ADRs | Binding approval or refusal |
| 2 | [Platform Constitution](../00-GOVERNANCE/PLATFORM-CONSTITUTION.md) and governance rules | Binding principles and change control |
| 3 | [Immutable founding blueprint](../MASTER-BLUEPRINT.md) | Historical source principles; not rewritten |
| 4 | [Current State](../15-FOUNDATION-9.5/CURRENT-STATE.md) and evidence matrix | Evidence-based delivery status |
| 5 | This global blueprint and its matrices | Target catalogue and traceability |

A conflict must be reported, not resolved by editing code. The more restrictive
approved record prevails. A proposal in this document never grants itself
approval, and a status in this document never overrides a missing test, ADR or
owner decision.

## 2. Repository baseline inspected

The audit was read-only against branch `main`, commit
`49d797368ddf58be957a0f3d4431aa8d92e9fc4f` (2026-12-12). The working tree was
clean before this documentation addition.

| Fact | Observed baseline | Limit |
|---|---|---|
| Backend | Spring Boot 4.1.2, Java 21, one executable | Bounded foundation, no business module |
| Modulith roots | `identity`, `tenancy`, `access`, `audit`, `runtime`, all closed | Exactly one approved edge: `access -> audit::attempt-admission` |
| Backend tests | 281 unit/architecture/contract plus 8 packaged integration | Local clean verify 2026-12-05; remote CI separately anchored |
| Frontend | Angular 22.3.0, 113 unit tests, public screens checked | Bounded shell, not full product UI |
| Tooling | 314 tool tests; documentation, frontend, backend, security, migrations jobs | CI green at `058bedd`, not the current HEAD |
| Database | PostgreSQL 16.15; V1–V10 qualified in isolation or disposable databases | Main database at V1 only |
| Foundation | L02–L07 bounded; L08 bounded acceptance 2026-12-11; H08 executed; H09 deferred | No production readiness, no full G2–G5 |
| Business scope | None | No business table, rule, API, screen or seed |

This baseline is the anchor for every status in the
[global capability status matrix](GLOBAL-CAPABILITY-STATUS-MATRIX.md). The
counters in the Foundation status documents are updated when this documentation
set is added; the test and CI anchors above are not re-run by this task.

## 3. The twelve global product families

The families are logical product groupings. They are not twelve microservices,
twelve deployments, twelve databases or twelve mandatory modules.

| ID | Family | Primary responsibilities | Accountable owner | Current status |
|---|---|---|---|---|
| F01 | Platform Foundation | Core runtime, identity, tenancy, access, audit, contracts, metadata, registries, configuration, compatibility, security boundaries | Five closed platform roots and operator tooling | `EXISTANT — bounded` |
| F02 | Business Modules | Sales, CRM, purchasing, inventory, finance, HR, payroll, production, quality, logistics, POS, maintenance and other domains | Future approved business owners | `FUTUR` |
| F03 | Platform Engines | COMMANDER, rules, formulas, documents, notifications, search, scheduling, import/export, reporting, data processing, communication and other shared technical capabilities | Runtime and future engine owners | `DOCUMENTÉ` / `À CONCEVOIR` |
| F04 | AI and Agentic Platform | AI Gateway, model management, assistant, configurator, agent builder/runtime, knowledge, tool discovery, AI-assisted construction, governance and metering | Future AI Platform | `DOCUMENTÉ` |
| F05 | Builders and Studios | Website, application, module, functionality, form, API, data, workflow, agent, dashboard, document, UI, integration, test and simulation builders; Authority Studio | Future developer platform | `DOCUMENTÉ` / `À CONCEVOIR` |
| F06 | Universal Connectivity | API gateway, connector registry/SDK, webhooks, event bridges, protocol adapters, data mapping, synchronization, hardware, federation, integration monitoring | Future Integration Platform | `DOCUMENTÉ` |
| F07 | Applications and Portals | Main application, web/PWA/mobile, customer, supplier, employee, partner, distributor and reseller portals | UI platform and product owners | `EXISTANT — bounded` (shell) / `FUTUR` (portals) |
| F08 | Data and Intelligence | Data catalog, master data, quality, lineage, transformation, analytics, BI, warehouse, knowledge graph, predictive analytics, governance, retention, privacy | Data owners and future Data Platform | `DOCUMENTÉ` / `À CONCEVOIR` |
| F09 | Industry and Country Packs | Sector configurations, country localization, tax/fiscal packs, regulatory packs, templates and specialized workflows | Future pack owners | `FUTUR` |
| F10 | Marketplace and Ecosystem | Module/extension/connector/workflow/agent/template/application marketplaces, publishing, provenance, licensing integration | Future distribution platform | `DOCUMENTÉ` / `FUTUR` |
| F11 | Operations and Infrastructure | Deployment, environments, monitoring, diagnostics, backup/restore, recovery, updates, resource governance, incidents, health, repair, profiles | Operations | `EXISTANT — bounded` (local tooling, backup demo) / `À CONCEVOIR` |
| F12 | Commercial and Licensing | Plans, subscriptions, licenses, entitlements, feature access, metering, quotas, trials, renewals, marketplace purchases, billing integration | Future Licensing owner | `FUTUR` |

Commercial billing must not enter Thunder Core. Entitlement, license, feature
flag and permission are four distinct checks; none substitutes for another.

## 4. What is already real

Only the following capabilities have repository evidence. Each is bounded and
must not be presented as a complete engine.

| Capability | Evidence | Exact limit |
|---|---|---|
| Five closed Modulith roots and empty intermodule graph | L02 architecture and boundary tests; ADR-0002 | One approved edge only; no functional business API |
| Local HTTP probes, readiness 503, RFC 9457 errors | L02 evidence; API architecture | Loopback skeleton; not a hosted service |
| Dedicated PostgreSQL, RLS, restricted runtime role | L03 isolated qualification and main recovery evidence | Main database at V1; no production migration |
| Critical audit, retention, tamper-evidence anchor | L04, ADR-0018, ADR-0024, H08 | Coverage gaps remain; detection is anchor-to-anchor |
| Identity, login, sessions, reset, lifecycle | L05, ADR-0005, ADR-0019–0021 | Isolated qualification; MFA and federation are not delivered |
| Access decisions, RBAC, permission catalogue | L05; Access catalogue tests | Some cross-schema reads remain; no full ABAC |
| Tenancy/company/site schema and selectors | L03/L05; V1 | Site selectors are not exposed by HTTP |
| Protected technical inventory and compiled descriptors | L06; manifest `0.1.0` | Static read-only catalogue; no installation |
| Angular shell, login, scope, overview, inventory, audit, preferences | L07; 113 tests; 11 browser journeys | Bounded screens; not the global UI platform |
| Local environment, backup/restore demonstration, CI gates | L08, ADR-0016, ADR-0017, ADR-0028 | Same-cluster drill; off-site H09 deferred |

Everything else in this blueprint is target, design, deferral or documentation.
The matrix distinguishes `DOCUMENTÉ`, `À CONCEVOIR` and `FUTUR` rather than
inflating `EXISTANT`.

## 5. Canonical taxonomy and identifiers

### 5.1 Component types

Every registered element has one primary type:

`Platform Foundation`, `Platform Engine`, `Business Module`, `Submodule`,
`Capability`, `Functionality`, `Builder`, `Studio`, `Application`, `Portal`,
`Connector`, `Extension`, `Workflow`, `Agent`, `Template`, `Industry Pack`,
`Country Pack`, `Data Entity`, `Event`, `Command`, `Query`, `Policy`, `Resource`.

A component may expose many capabilities but has one declared owner and one
primary type. A node, screen or operation is not automatically a new engine or
module.

### 5.2 Hierarchy

`Platform → Family → Domain → Product → Module → Submodule → Capability → Functionality`

Additional classifications are independent dimensions: industry, country,
deployment profile, persona, technical layer, security classification,
commercial category, lifecycle state and compatibility range. They are governed
metadata, not hard-coded application logic.

### 5.3 Three identifier namespaces

| Namespace | Example | Owner | Purpose |
|---|---|---|---|
| Catalogue ID | `authority.business.sales.orders.confirm` | Catalogue/registry | Stable global discovery, independent of display language and route |
| Manifest ID | `sales` | Runtime descriptor | Exact compiled module identity accepted by the `0.1.0` schema |
| Trace ID | `UC05.4`, `C19`, `VC10` | Existing catalogue | Preserves the source capability and acceptance trace |

Rules: globally unique within the namespace; stable across compatible releases;
never reused for a different semantic capability; versioned by an explicit
contract version; independent of a UI route. The map between the three
namespaces is mandatory for every future module; a module that cannot be traced
to a UC/C/VC row and a catalogue record is not ready for approval.

## 6. Universal metadata architecture

### 6.1 Fourteen metadata families

| Family | Minimum content |
|---|---|
| Identity | Unique ID, technical/display name, description, publisher, owner, type, family, domain, version, contract version, lifecycle state |
| Taxonomy | Category, subcategory, parent, industry/country/functional/technical tags, persona, application context |
| Functional | Purpose, use cases, preconditions/postconditions, operations, limitations, outcomes |
| Input | Identifier, type, required/optional, validation, safe default, constraints, sensitivity, schema reference |
| Output | Identifier, type, schema, success/error conditions, result semantics, sensitivity |
| Connectivity | Commands, queries, published/consumed events, API operations, webhooks, protocols, connectors, triggers/actions, external dependencies |
| Automation | COMMANDER compatibility, trigger/action types, conditions, mappings, retry, idempotency, timeout, compensation, approval, execution restrictions |
| AI | Semantic description, supported tasks, authorized tools, context, schemas, confidence, human review, prohibited operations, exposure class, model constraints, cost class, agent compatibility |
| Security | Required permissions/policy scopes, tenant/organization context, data classification, sensitive handling, audit, trust level, network, resource limits, approvals |
| Dependency | Required/optional capabilities and modules, platform/contract versions, incompatibilities, constraints, resolution policy |
| UI | Navigation, screens, forms, tables, components, menus, actions, widgets, localization, accessibility, responsive behavior, compatibility |
| Lifecycle | Draft, validated, approved, available, enabled, disabled, deprecated, retired, archived |
| Commercial | Category, free/paid, license model, subscription compatibility, entitlement, metering, quotas, trial, marketplace state |
| Operational | Health, metrics, logs, tracing, resources, execution limits, recovery, backup, availability, operational dependencies |

### 6.2 Inheritance and override

`Platform → Environment → Tenant → Organization → Company → Site → User`

Every field declares one override policy: immutable, platform-controlled,
tenant-configurable, organization-configurable, company-configurable,
site-configurable or user-configurable. Security requirements, ownership and
trust declarations must never be weakened by a lower level.

### 6.3 Validation and registry states

A descriptor is validated for schema, unique identity, supported contract
version, declared ownership, dependency consistency, permission declarations,
compatibility, supported capability kinds, absence of undeclared executable
payloads or remote code references, absence of conflicting declarations and
absence of unknown fields. Invalid or unknown capabilities fail closed.

The registry must distinguish seven states that are often wrongly collapsed:
`declared`, `validated`, `registered`, `implemented handler`, `authorized`,
`entitled` and `currently executable`. A catalogue entry is not proof of any
later state.

### 6.4 Binding rule for the current manifest

The delivered module manifest is frozen at schema `0.1.0` with exactly eleven
fields. The fourteen metadata families above are a **catalogue model**, not new
manifest fields. Adding a field to `0.1.0` is prohibited without a new schema
version, owner approval, migration plan and compatibility evidence. The
[extension contract register](EXTENSION-CONTRACT-REGISTER.md) defines the
separate catalogue and capability records.

## 7. Universal Capability Contract

### 7.1 Required fields

Every executable capability must define: stable capability ID; owner module or
platform component; contract version; operation kind; input schema; output
schema; error model; required permissions; tenant-context requirements; audit
requirements; idempotency semantics; timeout/resource limits; retry
compatibility; compatibility policy; implementation binding; observability.

The implementation binding is a provider-owned reference, not an executable
class name exposed to callers, a UI route or a bearer authority.

### 7.2 Capability categories

Read, mutation, event, trigger, condition, transformation, AI tool. API
operations, UI contributions, connectors and resources are discovery surfaces
around those categories, not additional execution authorities.

Mutation capabilities require explicit authorization and defined audit
behavior. Events are facts, not instructions to execute arbitrary code. AI tools
use the same permissions and contracts as any other caller.

### 7.3 What the current manifest can represent

| UCC kind | Representable in manifest `0.1.0`? | Consequence |
|---|---|---|
| Command | Yes, `contractType: command` | Exact version, no range |
| Query | Yes, `contractType: query` | Exact version, no range |
| Event | Yes, `contractType: event` | Exact version, no range |
| Action, trigger, condition, transformation | No | Catalogue-only until a new dialect is approved |
| API operation, UI contribution, AI tool, connector, resource | Partly, as separate metadata | Never smuggled into `capabilities.provides` |

There is no second contract engine. The existing
[contract catalogue](../15-FOUNDATION-9.5/phase-2/02-CONTRACT-CATALOGUE.md)
owns the minimums for module, capability, extension, command, query, event,
policy, configuration, data, lifecycle, integration, health and compatibility
contracts. This blueprint binds the global target to those minimums rather than
renaming them.

## 8. Registry architecture

| Logical registry | Authoritative fact | Accountable owner | Current state |
|---|---|---|---|
| Module Registry | Module identity, version, descriptor digest, lifecycle metadata | Runtime | `EXISTANT — bounded` static catalogue |
| Capability Registry | Capability declarations, availability projection, freshness | Runtime, with provider contracts | `DOCUMENTÉ` / `À CONCEVOIR` |
| Contract Registry | Contract schemas, versions, compatibility tuples | Runtime / contract owners | `DOCUMENTÉ`; manifest schema exists |
| Policy Registry | References to authorization policies | Access | `DOCUMENTÉ`; access catalogue exists |
| Connector Registry | External integration definitions and scoped credential references | Future Integration Platform | `DOCUMENTÉ` |
| UI Registry | Approved navigation, forms, tables, widgets and extension slots | UI platform | `DOCUMENTÉ`; static Angular routes now |
| Agent/Tool Registry | AI tool declarations and bindings | Future AI Platform | `DOCUMENTÉ` |

These are logical views. The platform must not create competing copies of the
same fact. Physical consolidation is a decision for an ADR; the default proposal
is one read model assembled by Runtime from provider-owned declarations, with
Access retaining policy authority and no registry retaining business data,
credentials or tenant payloads. A registry entry never grants a permission,
entitlement or installation right.

## 9. Engine catalogue — 64 target responsibilities

The founding blueprint lists 42 engines. The global blueprint expands the target
into 64 named responsibilities in six groups. This is not permission to create
64 Java modules, services or databases. The 42-item list remains the approved
reference; the 64 names refine responsibilities and must be mapped to one
accountable owner each.

| # | Engine responsibility | Group | Accountable owner | Status |
|---:|---|---|---|---|
| 1 | Module Runtime | Core/governance | Runtime | `EXISTANT — bounded` |
| 2 | Module Registry | Core/governance | Runtime | `EXISTANT — bounded` (static) |
| 3 | Capability Registry | Core/governance | Runtime + providers | `À CONCEVOIR` |
| 4 | Contract Registry | Core/governance | Runtime + contract owners | `DOCUMENTÉ` |
| 5 | Metadata Engine | Core/governance | Runtime | `DOCUMENTÉ` |
| 6 | Configuration Engine | Core/governance | Runtime / tenancy owner | `DOCUMENTÉ`; environment only |
| 7 | Policy Engine | Core/governance | Access | `DOCUMENTÉ`; RBAC exists, policy engine not |
| 8 | Feature Flag and Entitlement | Core/governance | Runtime + future Licensing | `À CONCEVOIR` |
| 9 | Version and Compatibility Manager | Core/governance | Runtime | `DOCUMENTÉ`; exact versions only |
| 10 | Dependency Resolver | Core/governance | Runtime | `DOCUMENTÉ`; static validation only |
| 11 | Lifecycle Manager | Core/governance | Runtime | `DOCUMENTÉ`; no lifecycle transitions |
| 12 | COMMANDER | Execution/automation | Future COMMANDER owner | `DOCUMENTÉ`; no separate PBC/UI |
| 13 | Durable Workflow Runtime | Execution/automation | Runtime execution | `DOCUMENTÉ`; P3 Runtime-root durable workflow runtime implemented locally 2026-12-24 (V13 six forced-RLS tables, twelve runtime tables total; immutable definitions, idempotent commands, per-step authorization, effects receipts, lease fencing, retries/backoff, approvals, suspend/resume, cancel, reverse compensation, history, safe outbox events, simulation; remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`) |
| 14 | Event Publication Infrastructure | Execution/automation | Runtime | `DOCUMENTÉ`; ADR-0006 ACCEPTED 2026-12-24 — option 2 explicit transactional outbox (spike executed 2026-12-24; decision record `docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`); P1 durable publication runtime implemented and remotely qualified on disposable databases 2026-12-24 (CI run `51605181175` at `c06d1cd`); P2 scheduler primitive, worker identity, V12 command idempotency and bounded observability implemented locally 2026-12-24 (remotely qualified on disposable databases in CI run `51622161106` at `bba6878`); P3 workflow runtime built on it locally 2026-12-24 (remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`); P4 production hardening prepared, not deployed (templates, runbook, disposable Standard/PITR validation), and P5 bounded Level D exit evidence and release record recorded 2026-12-24 (bounded exit, not a production release; H09 excluded; main database V1) |
| 15 | Worker Infrastructure | Execution/automation | Runtime | `À CONCEVOIR` |
| 16 | Scheduler | Execution/automation | Runtime | `À CONCEVOIR` |
| 17 | Rules Engine | Execution/automation | Future business/rule owners | `FUTUR` |
| 18 | Formula Engine | Execution/automation | Future shared engine | `À CONCEVOIR` |
| 19 | Data Transformation Engine | Execution/automation | Data owners / runtime | `DOCUMENTÉ` |
| 20 | Compensation and Recovery | Execution/automation | Runtime execution | `DOCUMENTÉ` |
| 21 | Document Engine | Communication/content | Future document owner | `DOCUMENTÉ` |
| 22 | Template Engine | Communication/content | Future template owner | `DOCUMENTÉ` |
| 23 | Notification Engine | Communication/content | Future notification owner | `DOCUMENTÉ` |
| 24 | Communication Engine | Communication/content | Future communication owner | `À CONCEVOIR` |
| 25 | Media Engine | Communication/content | Future media owner | `À CONCEVOIR` |
| 26 | Signature Engine | Communication/content | Future signature owner | `FUTUR` |
| 27 | Print and Hardware Integration | Communication/content | Integration/device owner | `DOCUMENTÉ` |
| 28 | Search Engine | Data/discovery | UI/search owner with data providers | `DOCUMENTÉ` |
| 29 | Data Catalog | Data/discovery | Future Data Platform | `DOCUMENTÉ` |
| 30 | Data Quality Engine | Data/discovery | Data owners | `À CONCEVOIR` |
| 31 | Data Lineage | Data/discovery | Data owners | `DOCUMENTÉ` |
| 32 | Master Data Management | Data/discovery | Future Data Platform | `DOCUMENTÉ` |
| 33 | Import/Export Engine | Data/discovery | Data owners | `DOCUMENTÉ` |
| 34 | Analytics Engine | Data/discovery | Future analytics owner | `À CONCEVOIR` |
| 35 | Reporting Engine | Data/discovery | Future reporting owner | `DOCUMENTÉ` |
| 36 | Knowledge Graph | Data/discovery | Future knowledge owner | `FUTUR` |
| 37 | Predictive Engine | Data/discovery | Future AI/data owner | `FUTUR` |
| 38 | API Gateway | Integration | Platform HTTP boundary / future gateway | `EXISTANT — bounded` |
| 39 | Connector Framework | Integration | Future Integration Platform | `DOCUMENTÉ` |
| 40 | Webhook Management | Integration | Future Integration Platform | `DOCUMENTÉ` |
| 41 | Event Bridge | Integration | Runtime + Integration | `DOCUMENTÉ` |
| 42 | Protocol Adapters | Integration | Integration | `DOCUMENTÉ` |
| 43 | Synchronization Engine | Integration | Integration + data owners | `DOCUMENTÉ` |
| 44 | Hardware Gateway | Integration | Integration/device owner | `DOCUMENTÉ` |
| 45 | External Application Registry | Integration | Integration | `À CONCEVOIR` |
| 46 | AI Gateway | AI | Future AI Platform | `DOCUMENTÉ` |
| 47 | Model Registry | AI | Future AI Platform | `DOCUMENTÉ` |
| 48 | AI Context Manager | AI | Future AI Platform | `DOCUMENTÉ` |
| 49 | AI Tool Registry | AI | Future AI Platform | `DOCUMENTÉ` |
| 50 | Agent Runtime | AI | Future AI Platform | `DOCUMENTÉ` |
| 51 | AI Governance | AI | Future AI Platform + Security | `DOCUMENTÉ` |
| 52 | AI Cost and Usage Metering | AI | Future AI Platform + Operations | `À CONCEVOIR` |
| 53 | Knowledge Retrieval | AI | Future AI/data owner | `DOCUMENTÉ` |
| 54 | AI Evaluation and Testing | AI | Future AI/Quality | `DOCUMENTÉ` |
| 55 | Observability | Operations | Operations | `EXISTANT — bounded` (health/logs) |
| 56 | Health Management | Operations | Operations | `EXISTANT — bounded` (probes) |
| 57 | Backup and Restore | Operations | Operations | `EXISTANT — bounded` (demo/tooling) |
| 58 | Recovery | Operations | Operations | `EXISTANT — bounded` (same-cluster) |
| 59 | Deployment | Operations | Operations | `EXISTANT — bounded` (local profiles) |
| 60 | Update Management | Operations | Operations | `FUTUR` |
| 61 | Resource Governance | Operations | Operations | `À CONCEVOIR` |
| 62 | Diagnostics | Operations | Operations | `EXISTANT — bounded` |
| 63 | Incident Management | Operations | Operations | `FUTUR` |
| 64 | Controlled Repair | Operations | Operations + Security | `FUTUR` |

The status words above are qualifiers on the four principal statuses in section
22; they do not create a fifth status. A bounded delivery is written
`EXISTANT — bounded`, and any remaining target is a separate `DOCUMENTÉ`,
`À CONCEVOIR` or `FUTUR` row. `PARTIAL` is not used as a principal status.

## 10. Builders and studios

### 10.1 Fifteen primary builders

| # | Builder/Studio | Governed output | Accountable owner | Status |
|---:|---|---|---|---|
| 1 | Authority Studio | Integrated design, composition, testing and release workspace | Future developer platform | `DOCUMENTÉ` |
| 2 | Website Builder | Websites, landing pages, content, themes, publication | Future builder platform | `DOCUMENTÉ` |
| 3 | Application Builder | Web/PWA/mobile/portal application composition | Future builder platform | `DOCUMENTÉ` |
| 4 | Module Builder | Module descriptor, domain, contracts, data ownership, UI contributions | Future developer platform | `DOCUMENTÉ` |
| 5 | Functionality Builder | Actions, queries, forms, tables, widgets, rules, permissions, events | Future developer platform | `DOCUMENTÉ` |
| 6 | Data and Entity Builder | Entities, attributes, relations, constraints, indexes, migrations plan | Future developer platform + data owners | `DOCUMENTÉ` |
| 7 | API and Backend Builder | API contracts, schemas, validation, auth requirements, tests | Future developer platform | `DOCUMENTÉ` |
| 8 | Form and Survey Builder | Dynamic forms, conditional fields, approvals, submissions | UI platform + future builder | `DOCUMENTÉ` |
| 9 | Workflow Builder | COMMANDER workflow definitions, simulation, publication | Future COMMANDER owner | `DOCUMENTÉ` |
| 10 | AI Agent Builder | Agent identity, tools, memory, permissions, autonomy, budget | Future AI Platform | `DOCUMENTÉ` |
| 11 | Dashboard and Report Builder | KPIs, charts, tables, filters, drill-down, scheduled reports | Future reporting/UI owners | `DOCUMENTÉ` |
| 12 | Document and Template Builder | Invoices, quotes, contracts, labels, PDF/email/print templates | Future document/template owners | `DOCUMENTÉ` |
| 13 | UI and Design System Builder | Tokens, components, themes, layouts, accessibility, RTL | UI platform | `DOCUMENTÉ` |
| 14 | Integration Builder | Connectors, auth, mappings, sync, retries, monitoring | Future Integration Platform | `DOCUMENTÉ` |
| 15 | Test and Simulation Builder | Scenarios, contract/workflow/compatibility tests, evidence | Future Quality platform | `DOCUMENTÉ` |

### 10.2 Six supplemental studio views

The existing catalogue also retains `Application Studio`, `Data Studio`,
`Process Studio`, `Interface Studio`, `Integration Studio` and `Intelligence
Studio` as named views. They are not six additional runtimes or six additional
builders; they are workspace views over the same model, validators and
registries. The count is therefore 15 primary builders plus 6 supplemental
views, not 20 independent engines. The owner's approximate "~20 builders" is
reconciled here without inventing components.

Builders create governed artifacts. They do not gain execution authority,
permission grants, migration rights or production approval. AI-assisted
construction uses the same validators and remains a draft until reviewed.

## 11. Business module catalogue — 52 modules

All 52 modules are `FUTUR`. None is approved, implemented or authorized for the
current Foundation. They must remain outside Thunder Core and outside the five
platform roots. Each future module requires the 25-field module specification in
the founding blueprint, a catalogue record, explicit ownership, contracts,
permissions, data ownership, tests and an N0/N1/N2 classification before any
code.

| Domain | Modules |
|---|---|
| Commercial and customer | Sales; CRM; Customer Management; Quotation Management; Order Management; Contract Management; Subscription Management |
| Purchasing and supply | Purchasing; Supplier Management; Procurement; Receiving; Supplier Evaluation |
| Inventory and logistics | Inventory; Warehouse Management; Stock Movement; Reservation Management; Logistics; Shipping; Delivery Management; Fleet Management |
| Finance and accounting | Accounting; Finance; Cash Management; Banking; Budget Management; Expense Management; Fixed Asset Management; Cost Accounting |
| Human resources | HR; Employee Management; Recruitment; Leave and Absence; Time and Attendance; Payroll; Training and Skills |
| Production and quality | Production; Manufacturing; Bill of Materials; Production Planning; Quality Management; Maintenance; Equipment Management |
| Other business domains | POS; Project Management; Service Management; Helpdesk; Marketing; E-commerce; Rental Management; Asset Management; Document-centric business management; Customer Support |

Sector packs (17 named): Food Manufacturing; Dairy and Cheese Production;
Restaurant; Retail; Garage; Automotive Services; Marine; Fishing; Boat
Management; Manufacturing; Construction; Healthcare Administration; Professional
Services; Distribution; Agriculture; Hospitality; Rental and Equipment Services.
A sector pack reuses generic modules and does not duplicate Sales, Inventory,
Accounting or HR.

Country packs (6 named plus one placeholder for "other supported
jurisdictions"): Tunisia; France;
Italy; Germany; Spain; United States. Country packs may provide currency,
language, tax, fiscal, invoice, regulatory, reporting, legal-template and
validation content. Localization alone is not legal compliance; country-specific
legal and fiscal rules require expert validation and versioned updates.

Portals (6): Customer, Supplier, Employee, Partner, Distributor, Reseller. Each
must use the same identity, access, API and module contracts. A portal is an
experience, not a second owner of business rules.

## 12. COMMANDER

COMMANDER is the target universal automation and orchestration PBC. It is not a
business module, a second Module Runtime, a second Capability Registry, a
replacement for the event infrastructure, a replacement for Access/Policy or the
AI Gateway, and not a direct database automation layer.

| Responsibility | Authoritative owner |
|---|---|
| Workflow definitions, composition and visual workflow design | COMMANDER / Workflow Builder |
| Capability declarations | Capability Registry |
| Module declarations | Module Registry / Runtime |
| Authorization | Access / Policy |
| Audit records | Audit |
| Durable event publication | One approved shared mechanism (ADR-0006) |
| Generic worker infrastructure | Runtime |
| AI model access | AI Gateway |
| Connector definitions and credentials | Integration Platform |
| Business rules and business data | Owning business module |

Workflow initiation categories: event-driven, scheduled, user-driven,
API-driven, webhook-driven, goal-driven and agent-assisted. Node categories:
trigger, action, query, condition, branch, transformation, delay, approval,
notification, sub-workflow, AI tool, connector, error handler and compensation.

Durable workflows require persisted state, restart recovery, bounded retries,
idempotent operations, timeouts, cancellation, human approval suspension and
resume, delayed resume, failure states, compensation, tenant isolation, audit
correlation, resource limits, version compatibility and execution history.
Exactly-once external effects are not promised. External operations require
downstream idempotency or compensation.

The [outbox/inbox contract](../03-CORE/OUTBOX-INBOX-IDEMPOTENCY.md) already
forbids running a custom outbox and a framework durable-publication registry for
the same event path. COMMANDER must consume the one selected durable mechanism;
it must not become a second producer log or a second scheduler store.

## 13. AI and agentic platform

The target AI Platform provides provider abstraction, multiple models, provider
configuration, credential references, model selection, cost estimation, token
and usage metering, rate limits, quotas, context management, tool discovery,
prompt/instruction versioning, evaluation, observability, safety policies and
data access controls. It must not be tightly coupled to one provider.

`AI Configurator` collects requirements, identifies missing information,
proposes a configuration, resolves module/capability dependencies, validates
compatibility, calculates resource and licensing implications, shows impact,
requests approval and applies only approved changes. It never silently enables
dangerous permissions, installs untrusted code or runs unapproved migrations.

`AI Assistant` provides assistance, retrieval, guided configuration, report and
workflow suggestions, interpretation, documentation and authorized actions
through tools. `Agent Runtime` gives an agent stable identity, objective,
authorized tools, explicit permissions, execution budget, resource limits,
autonomy level, approval rules, audit, lifecycle, version and failure handling.
Autonomy levels are assisted, supervised and controlled autonomous. No agent
receives unrestricted platform or database access.

AI-assisted construction may draft modules, functionalities, applications,
websites, forms, API contracts, workflows, reports, dashboards, templates, tests,
documentation and connectors. Every artifact must pass schema, dependency,
contract, permission, security and quality validation plus human approval where
required. AI generation is not production approval.

Ownership: AI Gateway owns model access; business/data owners own their facts;
Access owns permissions; Audit owns audit; Operations owns usage and quotas.
AI metadata never grants authorization.

## 14. Universal connectivity

Target responsibilities: API Gateway, Connector Registry, Connector SDK,
Webhooks, Event Bridge, Protocol Adapters, Data Mapping, Synchronization,
Hardware Gateway and External Application Registry.

Rules: versioned inbound and outbound contracts; typed mappings; allowlisted
protocols and destinations; scoped credential references; bounded payloads;
authenticated webhooks; replay protection; provider-specific error and retry
handling; health and reconciliation. Connectors never receive private-table
access and never become a second owner of business rules. SOAP, REST, GraphQL
and file protocols are adapters, not new domain models.

## 15. Data platform

Target components: Data Catalog, Master Data Management, Data Quality, Data
Lineage, Data Transformation, Analytics, Business Intelligence, Data Warehouse,
Knowledge Graph, Predictive Analytics, Data Governance, Data Retention, Privacy
and Consent.

Each data owner remains authoritative for its schema, invariants and contracts.
Shared access standards do not become a universal private repository. A
universal EAV model or table-per-node design is prohibited. Cross-module reads
use published contracts; cross-module SQL joins remain forbidden. Field-level
lineage, retention, legal holds, archiving and deletion require explicit
ownership. Activity timelines are projections, not a second audit ledger.

## 16. Marketplace and commercial ecosystem

Marketplace categories: modules, extensions, connectors, workflows, agents,
templates, applications, industry packs and country packs. Package metadata
includes provenance, trust, compatibility, permissions, commercial terms and
publication state. Publisher verification, signatures and reviews identify
provenance; they do not prove safety or grant permission.

Package installation, activation, entitlement and authorization are separate.
A marketplace cannot silently install code, run migrations, grant permissions or
bypass lifecycle. Technical package management belongs to Runtime; commercial
licensing belongs to the future Licensing owner. Commerce, payments and billing
stay outside Thunder Core.

## 17. Deployment and operations

Target deployment profiles include local, private, cloud, hybrid, distributed,
edge and offline. A profile declares identity, data, installation, update,
connectivity and resource boundaries; not every feature runs on every profile.
The current Foundation supports local `skeleton-local` and `data-local` profiles
plus a proposed production profile; production is not approved.

Operations target: deployment studio, environment management, monitoring,
diagnostics, backup/restore, recovery, update management, resource governance,
performance, incidents, health, repair and installation profiles. The current
evidence is bounded: local tooling, health/log probes, backup/restore
demonstration, same-cluster restore and CI gates. H09 off-site recovery is
deferred; no production RPO/RTO, PITR, tenant-selective restore or self-healing
claim is established.

## 18. Security and governance

Universal requirements: identity, tenant isolation, organization context,
authorization, policy enforcement, audit, classification, secure credentials,
input/output validation, resource limits, dependency/contract validation and
version compatibility.

No implicit trust: being registered, visible, installed, enabled, paid,
AI-generated, vendor-published or signed is not authorization. Every operation
passes the actual authorization boundary.

Generated and extension code is classified as declarative configuration, typed
contract definition, allowlisted expression, reviewed generated source, trusted
compiled code or isolated third-party execution. A declarative format is not
automatically safe. Expressions require strict grammar, allowed operations,
resource limits, no unrestricted reflection, filesystem, network or database
access, and an explicit evaluation context. Third-party executable extensions
remain deferred under [ADR-0008](../adr/ADR-0008-plugin-runtime.md) and
[ADR-0009](../adr/ADR-0009-script-engine.md).

Sensitive operations preserve actor, tenant, component, capability, correlation,
execution, operation, outcome, timestamp, approval reference, relevant version
and safe failure reason. Secrets and sensitive payloads are never copied into
logs, metadata, manifests or exports. Frontend hiding is never a security
control; server denial and RLS remain mandatory.

## 19. Ownership model

One responsibility has one authoritative owner. Multiple consumers are allowed;
competing implementations are not. The full register, conflict audit and
dependency map are in the
[platform ownership and dependency matrix](PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md).

Summary:

| Responsibility | Authoritative owner |
|---|---|
| Identity, credentials, sessions | Identity |
| Tenant/company/site context and membership | Tenancy |
| Authorization decisions and grants | Access |
| Security and critical audit records | Audit |
| Module/capability/contract compilation and lifecycle | Runtime |
| Workflow definitions and orchestration | COMMANDER (future) |
| Durable event transport | One approved mechanism (ADR-0006) |
| AI model access | AI Gateway (future) |
| Connector credentials and external definitions | Integration Platform (future) |
| Business rules and data | Owning business module (future) |
| UI presentation and application composition | UI platform |
| Licensing and entitlements | Licensing owner (future) |

If a document assigns the same responsibility to multiple owners, report an
architecture conflict. Do not resolve it by creating a second implementation.

## 20. Dependency model

Every component declares dependencies. The platform detects missing
dependencies, incompatible versions, cycles, conflicting providers, unsupported
profiles, missing permissions or entitlements, incompatible contracts,
deprecated dependencies and resource conflicts. A dependency declaration does
not authorize installation or activation.

Rules:

1. The five platform roots remain closed; only the approved
   `access -> audit::attempt-admission` edge exists.
2. Future cross-module contracts use named exports and explicitly approved
   consumers. No module reads another module's tables, repositories or entities.
3. No `platform.*` dependency on `modules.*`; inversion is through governed
   extension points only.
4. No hidden shared utility that accumulates business logic.
5. Business modules depend on published platform capabilities, never the
   reverse. A future business composition root is designed only after approval.
6. A component becomes an independent service only for a measured reason:
   scaling, lifecycle, isolation, release cadence, network boundary, clear data
   ownership or measured performance. Many logical components do not require
   distributed infrastructure.

## 21. Versioning and compatibility

Independent versions: modules, capabilities, contracts, events, workflows,
applications, builders, templates, connectors, agents, marketplace packages and
metadata schemas. A module version is not a contract version and not a manifest
schema version.

The delivered manifest remains `0.1.0`, exact three-part versions, no ranges,
no prereleases and no build metadata. Unknown fields are rejected. A future
range/dialect negotiation is a separately approved contract, not an implicit
extension. The catalogue and UCC records have their own versions and do not
silently alter `0.1.0`.

Compatibility states: compatible, compatible with warnings, requires migration,
incompatible, deprecated, unsupported. An untested tuple is not compatible by
default. Breaking changes require a new major version, deprecation window and
migration plan. Published workflows and applications keep pinned capability
versions; changing a version pointer is not a migration.

Database changes remain forward-only Flyway migrations with expand-and-contract,
a tested restore path and owner review. A disabled component does not delete its
data; an uninstalled component does not reverse shared migrations.

## 22. Status vocabulary and evidence

Every row uses one of four principal statuses:

| Status | Meaning |
|---|---|
| `EXISTANT` | Repository implementation evidence exists; code location, contracts, tests, scope and limits are stated |
| `DOCUMENTÉ` | Explicitly described, but implementation is not established by evidence |
| `À CONCEVOIR` | Target architecture exists, but approved design, ownership or contracts are insufficient |
| `FUTUR` | Intentionally deferred to a later product or implementation phase |

Allowed qualifiers include implemented, tested locally, tested in isolation,
integrated, accepted with limits, approved, proposed, not implemented, not
qualified and deprecated. A qualifier never replaces the principal status. A
partial capability is split: the implemented slice is `EXISTANT`, the remaining
target is `DOCUMENTÉ`, `À CONCEVOIR` or `FUTUR`.

Evidence must link to a source file, test file, test result, ADR, architecture
document, implementation evidence or validation report. A filename, package,
class or heading is not proof of working functionality. When evidence is
unavailable, use `UNKNOWN — REQUIRES VERIFICATION`.

Count reconciliation for the received source:

| Item | Received wording | Exact reconciled count |
|---|---|---|
| Business modules | 52 | 52 (section 11) |
| Builders | approximately 20 | 15 primary builders plus 6 named studio views |
| Engines | approximately 60 | 64 named engine responsibilities in 6 groups |
| Product families | 12 | 12 |
| Portals | Not fixed | 6 named portals |
| Sector packs | Not fixed | 17 named |
| Country packs | Not fixed | 6 named plus one other-jurisdictions placeholder |

The owner's approximate counts were directionally correct; this document uses
the exact names and avoids inventing components to reach a round number.

## 23. Evolution levels A–I

The levels are a dependency model, not an automatic schedule. "Contracts first"
means Levels A and B may be prepared now; implementation code starts only after
the owner declares Level A closed.

| Level | Purpose | Entry condition | Exit evidence | Current |
|---|---|---|---|---|
| A | Protect and qualify the Foundation | Existing approvals | Foundation closure: H09 decision executed or formally re-scoped, real-volume acceptance, Standard/PITR position, X-01 resolution | CLOSED AT BOUNDED-CLOSURE LEVEL 2026-12-24 (owner declaration; D1–D5 of 2026-12-16/17 and §6 named limits unchanged); H09 deferred, real-volume acceptance and Standard/PITR position open as named limits |
| B | Universal contracts and metadata | A closed or owner-authorized contract-only work | Approved catalogue schema, UCC, registry ownership, dependency and compatibility rules; inert technical fixtures validated | EXIT RECORDED AT DESIGN LEVEL ONLY (2026-12-17, owner-delegated); no code authorized |
| C | Extensibility foundations | B approved | Governed descriptors, capability registration, dependency resolution, lifecycle plan, version compatibility, UI contribution, trust boundary, technical package validation | BOUNDED SLICES 0–4 AND P1–P10 EXECUTED (2026-12-18/21); EXIT RECORDED 2026-12-22 AT BOUNDED-IMPLEMENTATION LEVEL (owner decision, option A of the exit decision brief); the eight contracts stay full-contract to be designed, no real trust material; accepted as "C approved" for the Level D entry 2026-12-24 with its ten named limits unchanged |
| D | Execution and COMMANDER | C approved; ADR-0006 durable mechanism selected | Controlled orchestration, simulation, monitoring, recovery and idempotency evidence | IN PROGRESS 2026-12-24 — production-readiness programme authorized (H09 excluded): ADR-0006 ACCEPTED option 2 explicit transactional outbox (owner decision record `docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`; spike run `f89ac7af-7edf-4f48-892b-7214af01c209`, option 1 PASS rows 1–5, 11, 12 / FAIL rows 6–10, option 2 PASS all 12 rows); increments P1–P5 authorized (prepare without deploying; Standard/PITR on a disposable database with real-volume acceptance withheld); P1 durable publication runtime implemented and remotely qualified on disposable databases 2026-12-24 (CI run `51605181175` at `c06d1cd`); P2 scheduler primitive, worker identity, V12 command idempotency and bounded observability implemented locally 2026-12-24 (remotely qualified on disposable databases in CI run `51622161106` at `bba6878`); P3 Runtime-root durable workflow runtime implemented locally 2026-12-24 and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`; P4 production hardening prepared, not deployed, with disposable Standard/PITR validation; P5 Level D exit evidence and release record recorded 2026-12-24 at bounded-implementation level ([record](../19-LEVEL-D-EXECUTION/04-LEVEL-D-EXIT-EVIDENCE-AND-RELEASE-RECORD.md)); exit evidence bounded, not production acceptance or a production release; H09 excluded; main database V1 |
| E | Authority Studio and builders | D approved | Valid artifact generation, validation, preview/simulation, publication approval, traceability | NOT STARTED |
| F | AI and agents | E approved; AI Gateway and tool authorization contracts | Provider abstraction, tool discovery, configurator, agent builder/runtime, governance and metering | NOT STARTED |
| G | Business ecosystem | F approved; business scope explicitly authorized | First approved modules with contracts, data ownership, tests and acceptance | NOT STARTED |
| H | Marketplace and distribution | G approved | Provenance, commercial metadata, entitlements, marketplace, publishing and controlled third-party strategy | NOT STARTED |
| I | Advanced intelligence and operations | H approved | Lineage, process mining, digital twin, what-if, predictive, advanced offline/hybrid, controlled self-healing, advanced recovery | NOT STARTED |

Level A is not closed. The H09 off-site drill was deferred by the owner on
2026-12-12; a deferred drill is not partial proof. Real-volume acceptance,
Standard/PITR and X-01 remain open. **Dated update — 2026-12-24:** the owner
recorded Level A closed at bounded-closure level
(`docs/15-FOUNDATION-9.5/CLOSURE-DECISION-BRIEF.md` §6.1 item 30) with the
D1–D5 decisions and named limits unchanged: H09 stays deferred and is required
before any production opening, real-volume acceptance stays withheld until a
real-volume archive exists, the Standard/PITR position stays conditional, and
the main database stays at V1; the declaration authorizes no execution and
closes no risk. Level B documentation proceeded because
the owner selected "contracts first"; that is not permission to implement the
contracts in code. On 2026-12-17 the owner delegated the next batch of
recommended design decisions: Level B is recorded as exited at design level
only (approved catalogue schema, UCC, registry ownership, dependency and
compatibility rules, inert technical fixtures validated by test-only tooling
under `tools/`), with no runtime artifact and no code authorized; a Level C
contract design is prepared design-only under `docs/18-LEVEL-C-EXTENSIBILITY/`.
On 2026-12-18 three bounded Level C slices were executed under separate explicit
owner goes: slice 0 (test-only tooling under `tools/`), slice 1 (fail-closed
runtime catalogue-record validator, startup classpath scan and single-writer
capability registration projection inside the existing `runtime` root; no HTTP
surface, no packaged record resource, no grant) and slice 2 (read-only
exact-only dependency resolution, closed-table lifecycle-plan evaluation and an
internal read-only query port over registered entries inside the same root; no
solver, no activation, no data deletion, no grant). On 2026-12-19 slice 3 was
executed under a separate explicit owner go: read-only exact-only version
compatibility evaluation over caller-supplied tuple facts and pure technical
package validation with bounded codes inside the same root, with presence-only
provenance, no tuple loader, no build or CI wiring and no grant. Also on
2026-12-19 slice 4 was executed under a separate explicit owner go: pure
read-only provenance verification over caller-supplied facts inside the same
root (detached Ed25519 signature through the JDK, caller-supplied trust
anchors, none shipped), with no wiring, no real key, no signing tool and no
grant. Level C was still not exited at that point; trust enforcement at
registration, the trust anchor source, UI contribution loading, the tuple
loader and build or CI wiring remained not started and not authorized. The
owner decision of 2026-12-22 (option A of
`docs/18-LEVEL-C-EXTENSIBILITY/01-LEVEL-C-EXIT-DECISION-BRIEF.md`) later
recorded Level C as exited at bounded-implementation level with the named
limits of the brief §3: the eight contracts stay `À CONCEVOIR` as full
contracts, no real key, anchor, signature or signed artefact exists, the exit
authorizes no code, key, ceremony, deployment, migration, manifest change or
CI change, and Level D is not opened by it. On 2026-12-24 a Level D entry
decision brief was prepared
(`docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md`): it restates
the entry conditions of the table row above, the dated state of Levels A–C and
the ADR-0006 option C deferral, and lists three options with a recommendation
only; it decides nothing and authorizes nothing, so Level D stays NOT STARTED
and not opened and both entry conditions remain unmet.

**Dated update — 2026-12-24 (owner decisions, documentation only):** on the
owner instruction "option a , et fait le necessaire pour cloturer le socle",
the owner recorded (1) option A of the Level D entry decision brief
(`docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md` §4): the
bounded Level C exit is accepted as "C approved" with its ten named limits
unchanged; Level A is closed the same day at bounded-closure level with its
named limits unchanged; the bounded ADR-0006 spike tranche of
`docs/03-CORE/OUTBOX-DECISION-DOSSIER.md` §5 is authorized as one isolated
execution lot on a disposable database (`authority_pro_ld_spike`) with its
scope and inputs named in the brief §4; ADR-0006 stays PROPOSED, no mechanism
is selected, and the spike is authorized and not executed; (2) Level D status
becomes "OPEN — ADR-0006 spike authorized", the exit evidence stays NOT MET,
and every later Level D increment (ADR-0006 selection record, runtime durable
publication and inbox, scheduler primitive, COMMANDER workflow model and
orchestration, simulation, monitoring, recovery, idempotency) requires its own
explicit owner go. Levels A–C are approved or closed at their recorded
bounded/design levels only (ADR-0031 §10), the main database stays at V1, and
nothing beyond the authorized spike lot is opened by this record.

**Dated update — 2026-12-24 (spike executed, no mechanism selected):** the authorized bounded ADR-0006 spike was executed the same day as one isolated run (`f89ac7af-7edf-4f48-892b-7214af01c209`) on the disposable database `authority_pro_ld_spike`, created and dropped by the guarded tool `npm run spike:adr0006`; the main database was never opened and stayed at V1, other databases and protected containers were unchanged; option 1 (Spring Modulith 2.1.3 JDBC registry with a spike-only `tenant_id`/RLS adapter) PASS rows 1–5, 11, 12 and FAIL rows 6–10, option 2 (spike-owned explicit outbox) PASS all 12 rows of the dossier §5 matrix (evidence record `docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`, which lists the retained test-only evidence); ADR-0006 stays PROPOSED, no mechanism is selected, Level D stays OPEN at entry gate only and the exit evidence stays NOT MET.
The Level D row above stays OPEN at entry gate only, ADR-0006 stays PROPOSED
and every later Level D increment requires its own explicit owner go.

**Dated update — 2026-12-24 (option 2 selected; production-readiness
programme authorized):** on the owner instruction "fait tt apart le H09 pour
passer a la production proproment" and recorded answers (option 2 outbox
explicite; valeurs du spike; préparer sans déployer; Standard/PITR maintenant,
volumes réels reportés), the owner selected **option 2 explicit transactional
outbox** as the single durable publication mechanism (ADR-0006 ACCEPTED,
decision record `docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`),
decided the outbox/inbox contract §9 gates with production parameters equal to
the spike values (8 attempts, 1 s initial delay, 5 min delay cap, 30 s lease,
1 h publication retention, 24 h inbox retention, 1 h replay window, replay
budget `MAX_ATTEMPTS × (replay_count + 1)`), and authorized the
production-readiness programme increments P1–P5 (durable publication runtime;
scheduler primitive, worker identity, command idempotency and observability;
COMMANDER and workflow runtime; production hardening with Standard/PITR design
and disposable-database validation and no deployment; Level D exit evidence
and final review). Level D moves to "IN PROGRESS — production-readiness
programme authorized" with implementation NOT IMPLEMENTED and exit evidence
NOT MET; H09 stays excluded and deferred; the main database stays at V1; no
deployment or installation is authorized; real-volume acceptance stays
withheld until a real archive exists.

**Dated update — 2026-12-24 (P3 Runtime-root durable workflow runtime implemented locally and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`):** increment P3 adds V13
with six owner-owned forced-RLS workflow tables (`workflow_definition`,
`workflow_definition_step`, `workflow_instance`, `workflow_history`,
`workflow_compensation`, `workflow_step_receipt`; twelve runtime tables total)
and least-privilege runtime grants; `JdbcWorkflowRuntime` is the sole durable
workflow-state writer with immutable versioned definitions and handler
coverage, idempotent lifecycle commands through `CommandIdempotency`, per-step
authorization, transactional effects receipts and duplicate-effect skip,
bounded retries/backoff, lease/token fencing and recovery, approval gates,
suspend/resume, cancel, reverse-order compensation, persistent history, nine
safe lifecycle outbox events without payload/secrets, and side-effect-free
simulation; the scheduler refresh includes workflow `next_action_at`;
`RuntimeMetrics` adds workflow failure/resume counters (9 counters, 5 gauges)
and two alert rules (18 total). Local `check:backend` is green with 446
unit/architecture/contract and 8 packaged tests, Spotless clean and JaCoCo met;
guarded `WorkflowQualification` (12 tests), updated `OutboxQualification`,
`CiMigrationQualification` V1–V13 and `OutboxArchitectureTest` workflow write
confinement are wired into the CI migrations job, remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`.
Level D remains IN PROGRESS with a separate COMMANDER PBC/UI and P4–P5 not
implemented, main database at V1, H09 excluded and exit evidence NOT MET.

**Dated update — 2026-12-24 (P2 scheduler, worker identity, command idempotency
and runtime observability implemented and remotely qualified on disposable
databases):** increment P2 adds V12
`runtime.command_idempotency`, the single `JdbcRuntimeScheduler` owning
`work_schedule`, `WorkerIdentity` with the technical scheduler actor,
`JdbcCommandIdempotency` (authorization before lookup/replay, unique key claim,
atomic minimal result, conflict/fail-closed/rollback/retention) and bounded
`RuntimeMetrics` without tenant labels plus ten runtime alert rules (16 total).
Local `check:backend` is green with 440 unit/architecture/contract and 8
packaged tests, Spotless clean and JaCoCo met; guarded `OutboxQualification`
(16 tests) and `CiMigrationQualification` (V1–V12) passed in remote Foundation
CI run `51622161106` at commit `bba6878` on 2026-12-24 (all five jobs passed,
after two fixture-only failures fixed in `62bf480` and `bba6878`). Level D
remains IN PROGRESS with P4–P5 not
started, main database at V1, H09 excluded and exit evidence NOT MET.

**Dated update — 2026-12-24 (P1 durable publication runtime implemented and
remotely qualified):** increment P1 adds the V11 forced-RLS `runtime` schema,
allowlisted transactional publisher, consumer inbox, token-fenced dispatcher,
audited replay and retention sweep; local `check:backend` is green with 420
unit/architecture/contract and 8 packaged tests, Spotless clean and JaCoCo met.
Remote Foundation CI run `51605181175` at commit `c06d1cd` passed all five jobs
on 2026-12-24, including V1–V11 migration qualification and the 12-test
`OutboxQualification` on disposable `authority_pro_ci` (the first P1 run
`51604289681` at `3ba8388` exposed the V11 `chr(0)` payload check defect fixed
in `c06d1cd`). Level D remains IN PROGRESS with P1 implemented and qualified,
P2–P5 not started, main database at V1, H09 excluded and exit evidence NOT MET.

**Dated update — 2026-12-24 (P4 production hardening prepared and P5 Level D bounded exit recorded):** P4 adds
template-only deployment assets, a secret contract, deployment gates G1–G8 and
a Standard/PITR design validated only on disposable PostgreSQL 16.16 containers
(`PITR_VALIDATION_OK`, markers `A,B`, missing/corrupt WAL blocked promotion),
with no deployment, installation, activation, production WAL archive or host
change. P5 records the Level D exit evidence, final audit and release record in
`docs/19-LEVEL-D-EXECUTION/04-LEVEL-D-EXIT-EVIDENCE-AND-RELEASE-RECORD.md`:
the blueprint §23 exit items (controlled orchestration, simulation, monitoring,
recovery and idempotency) are evidenced at bounded-implementation level by the
P1–P3 runtime work qualified on disposable databases and the P4 disposable PITR
validation. Level D is exited at bounded-implementation level only, with the
release record explicitly not deployed and not a published production artifact;
the main database stays at V1, ADR-0015 option B remains in force, H09 stays
excluded and deferred, real-volume acceptance and RTO/RPO proof are withheld,
no separate COMMANDER PBC/UI or builder exists, and Level E is not started or
opened.

## 24. Acceptance criteria

### 24.1 Global acceptance

1. Every product family has defined responsibilities.
2. Every module has one ownership category.
3. Every capability has a stable identity.
4. Metadata is standardized and validated.
5. Capability contracts are versioned.
6. Discovery is centralized.
7. Permissions remain centralized.
8. Audit ownership remains centralized.
9. Module dependencies are explicit.
10. COMMANDER does not duplicate Runtime responsibilities.
11. AI cannot bypass platform security.
12. Builders produce governed artifacts.
13. Applications consume capabilities without owning their business logic.
14. Marketplace packages have explicit trust and compatibility metadata.
15. Business modules remain outside Thunder Core.
16. Existing project scope restrictions remain intact.
17. All statuses are evidence-based.
18. Deferred capabilities remain visible.
19. No component has ambiguous ownership.
20. No implementation is authorized implicitly.

### 24.2 Capability and engine acceptance

A future capability system must demonstrate stable identifiers, valid metadata,
schema validation, contract discovery, permission resolution, dependency
validation, compatibility checking, handler existence, tenant isolation, audit
correlation, failure handling and version compatibility.

### 24.3 COMMANDER acceptance

COMMANDER must discover authorized capabilities, build workflows only from valid
declarations, reject unknown or unauthorized actions, validate inputs/outputs,
preserve tenant context, recover persisted executions, prevent duplicate internal
effects through idempotency, respect retry/timeout, record history, require
approval where configured and operate without direct private database access.

### 24.4 Builder acceptance

Each builder must demonstrate valid artifact generation, metadata generation,
contract/dependency validation, permission declaration, versioning, test
generation or integration, preview/simulation where applicable, publication
approval and traceability.

No acceptance criterion above is claimed as passed. The current evidence is the
bounded Foundation baseline in section 2.

## 25. Risks and open decisions

| Risk or decision | Consequence | Owner | Gate |
|---|---|---|---|
| H09 off-site drill deferred | No off-site recovery proof; RPO/RTO not demonstrated | Owner | Level A |
| X-01 main database at V1 | Broader schema not qualified on main | Owner / architecture | Level A |
| Real-volume acceptance absent | Capacity and operational behavior unproven | Owner / Operations | Level A |
| Standard/PITR position open | Backup/recovery target incomplete | Owner | Level A |
| 64 engine names vs 42 founding engines | Duplicate or ambiguous ownership | Architecture | Level B |
| Registry consolidation | Competing module/capability/contract registries | Architecture | Proposed ADR |
| Manifest `0.1.0` vs 14 metadata families | Temptation to add fields or smuggle metadata | Runtime / architecture | Level B |
| COMMANDER vs Runtime vs outbox | Duplicate scheduler, worker or event log | Architecture | ADR-0006 and Level D |
| AI Gateway and tool authorization | AI bypass or data leakage | Security / AI Platform | Level F |
| Business module composition root | Sixth Core root or cross-module SQL | Architecture | Level G |
| Entitlement vs permission vs feature flag | Commercial state mistaken for authorization | Access / Licensing | Level B/C |
| Marketplace trust | Signature mistaken for safety | Security / Distribution | Level H |
| 12 families vs 12 logical layers | Conceptual conflation | Architecture | Documentation |
| Documentation growth and status drift | Stale or duplicated truth | Documentation owner | Every change |

## 26. Related documents

- [Global capability status matrix](GLOBAL-CAPABILITY-STATUS-MATRIX.md)
- [Platform ownership and dependency matrix](PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md)
- [Blueprint governance and change process](BLUEPRINT-GOVERNANCE-AND-CHANGE-PROCESS.md)
- [Extension contract register](EXTENSION-CONTRACT-REGISTER.md)
- [Source register](SOURCES/SOURCE-REGISTER.md)
- [Current State](../15-FOUNDATION-9.5/CURRENT-STATE.md)
- [Implementation evidence matrix](../15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md)
- [Platform Constitution](../00-GOVERNANCE/PLATFORM-CONSTITUTION.md)
- [Architecture Governance](../00-GOVERNANCE/ARCHITECTURE-GOVERNANCE.md)
- [Module Runtime](../03-CORE/MODULE-RUNTIME.md)
- [Outbox, Inbox and Idempotency](../03-CORE/OUTBOX-INBOX-IDEMPOTENCY.md)
- [Contract catalogue](../15-FOUNDATION-9.5/phase-2/02-CONTRACT-CATALOGUE.md)
- [Immutable founding blueprint](../MASTER-BLUEPRINT.md)
