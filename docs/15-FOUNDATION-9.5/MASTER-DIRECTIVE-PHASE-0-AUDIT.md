# Phase 0 audit and progressive roadmap (master directive v1.0)

- **Date:** 2026-12-02 (historical audit; evidence annotations through 2026-12-04).
- **Baseline:** `3d945f1` (T6), five Foundation jobs green in run 46841513686.
- **Method:** the directive's Phase 0. Evidence comes from the repository, not
  from documents alone: migrations V1–V10, the five closed Modulith roots,
  `check:backend` (245 unit, 8 packaged after the metadata redaction and operator global session
  revocation; 204/8 at the T6 baseline), 163 tooling checks at the initial slice-B
  qualification, the guarded environment, qualification scripts L03–L06, the L07
  browser harness and CI. The subsequent local integrity/backup corrections pass
  174 tooling checks but are not PostgreSQL- or remote-CI-qualified; current
  delivery and open gates are tracked in Current State.
- **Rule:** a capability is only IMPLEMENTED when code and tests prove it. It is
  PARTIALLY IMPLEMENTED when a bounded slice is proven; DOCUMENTED ONLY when a
  document describes it; ABSENT when nothing exists; OWNER DECISION when the
  next step needs a product, legal or operational choice.

**Reading rule — 2026-12-04:** Sections 1–8 retain the earlier N0–N7 vision and
G1–G13 roadmap, not a newly approved schedule. Section 9 reconciles the subsequent
FOUNDATION HARDENING + UNIVERSAL PLATFORM ARCHITECTURE mission against current
source. Its seven exact status labels supersede broader historical ABSENT/IMPLEMENTED
claims. In particular, static dependency resolution exists, RFC 9457 and audit cursor
paging exist, and AI/ecosystem/cloud targets are documented even when their code is
absent. No historical score or test count substitutes for current evidence.

## 1. What the repository really contains

| Area | Evidence | Status |
|---|---|---|
| Backend | Spring Boot 4.1.2, Java 21, five Modulith roots (`access`, `audit`, `identity`, `runtime`, `tenancy`) with exactly one approved inter-module edge, `access -> audit::attempt-admission` (ADR-0025, `PlatformArchitectureTest`) | IMPLEMENTED |
| Data | PostgreSQL 16.15, V1–V10 on disposable databases only; forced RLS on five tenant tables; roles operator/owner/migrator/runtime/provisioner | IMPLEMENTED (disposable scope) |
| Identity | Login, CSRF, Spring Session JDBC, atomic session cap, scoped permissions, durable per-source throttle, plan-mode refusal on main | IMPLEMENTED (bounded) |
| Audit | Atomic tenant/control-plane/attempt records, read API, 90-day retention policy with a disabled guarded tool (ADR-0018) | IMPLEMENTED (bounded) |
| Module catalogue | Compiled first-party manifests, digests, dependencies, permissions and data ownership; protected inventory endpoint; all five descriptors declare zero provided capabilities | IMPLEMENTED (read-only) |
| Frontend | Angular application, 113 unit tests after G2b (100 at the T6 baseline), login, scope selection, overview, inventory, audit, preferences, FR/EN/IT/AR with RTL | IMPLEMENTED (L07) |
| Operability | Loopback metrics, six alert rules, liveness/readiness, guarded environment, backup tool with DÉMO source, same-cluster restore drill | PARTIALLY IMPLEMENTED |
| CI | Documentation, frontend, backend, security, migrations; V1–V10 qualified locally and remotely on disposable pinned databases (run 47155535863 at `2511ec9`) | IMPLEMENTED |
| Delivery | No deployment, installer, Runtime Manager or cloud environment exists | ABSENT |

## 2. Layer classification (N0–N7)

### N0 — Core foundation

| Capability | Classification | Evidence / gap |
|---|---|---|
| Tenant, company, site identity and isolation | IMPLEMENTED | V1, forced RLS, L03/L05 qualification |
| User identity, sessions, CSRF, scoped authorization | IMPLEMENTED | L05, `checks=47` |
| Login throttling | IMPLEMENTED | V6, JDBC store, two-instance test |
| Audit foundation | IMPLEMENTED | L04, `checks=36` |
| Identity lifecycle: invitations, enable/disable, password reset, MFA, session revocation endpoint, devices | PARTIAL / ABSENT | Self-service revocation of the other sessions is delivered (G2a); guarded operator disable/enable with forced purge and audit is delivered (2026-12-03, command only); guarded global session revocation is delivered (2026-12-03, command only); invitations, MFA, an administrative HTTP surface and devices are absent |
| Application identity and principals | ABSENT | No registry, scopes or grants |
| Installation identity, device identity | ABSENT | No installer or device registry |
| Permission contracts and policy model | IMPLEMENTED (bounded) | `access` module, database catalogue |

### N1 — Platform services

| Capability | Classification | Gap |
|---|---|---|
| Observability | PARTIAL | Metrics, rules and probes; no traces, no worker/outbox/backup-state signals |
| Durable events, outbox/inbox, idempotency | DOCUMENTED ONLY | ADR proposed, no tables or worker |
| Background jobs, retries, dead letters | ABSENT | No job model |
| Configuration and secret management | PARTIAL | Local DPAPI credentials and sanitized environment; no provider abstraction, rotation or revocation |
| Storage abstraction | ABSENT | No port or adapter |
| Backup and recovery | PARTIAL | Guarded tool, DÉMO archive, same-cluster drill; no sealed main archive, off-site copy or PITR |
| Rate limiting | PARTIAL | Authentication throttle only; no API-wide limiter |
| Notifications, resilience policies | ABSENT | — |

### N2 — Runtime and lifecycle

| Capability | Classification | Gap |
|---|---|---|
| Module descriptors and catalogue | IMPLEMENTED (read-only) | `ModuleManifest`, `ModuleCatalogue`, inventory API |
| Module install, activate, deactivate, upgrade, rollback | ABSENT | Lifecycle strings are static (`REGISTERED`) |
| Compatibility and dependency resolution | PARTIAL | Dependencies are declared, not resolved against a running set |
| Runtime registration and extension lifecycle | ABSENT | — |

### N3 — Data platform

| Capability | Classification | Gap |
|---|---|---|
| Migration governance and qualification | IMPLEMENTED (disposable) | V1–V6, CI job, refusal of main |
| Retention | PARTIAL | Audit only; the guarded tool now enumerates tenants and audit tenant identifiers through V10, executes on disposable databases including orphan-tenant rows and records `audit.retention.executed`; activation and main-database scope remain open (dated update 2026-12-23: the owner-delegated U-04 decision, option A, keeps the bounded state — no scheduler, no broader activation, main scope deferred until an X-01 reopening or a deployment decision; see `docs/15-FOUNDATION-9.5/CURRENT-STATE.md` section 5) |
| Metadata engine, data contracts, sync journals, change cursors, conflict policies, export/import | ABSENT | — |

### N4 — Integration platform

| Capability | Classification | Gap |
|---|---|---|
| API contract | IMPLEMENTED (7 operations at audit time, 10 after G2b) | Drift gate compares paths and methods only |
| API governance | PARTIAL | No pagination, error envelope, deprecation, N/N-1 policy or quotas |
| Application registry, CONNECT agent, webhooks, SDK | ABSENT | — |
| Licensing and entitlements | DOCUMENTED ONLY | No evaluation code |

### N5 — Experience platform

| Capability | Classification | Gap |
|---|---|---|
| Web application foundation, localization, accessibility, dark/light direction | IMPLEMENTED (bounded) | L07 shell and 100 tests |
| Command palette, global search, favourites, notifications | PARTIAL / ABSENT | Preferences exist; palette and search absent |
| Website builder, CMS, portals, PWA builder, theme engine, publishing | ABSENT | — |

### N6 — Intelligence platform, N7 — Ecosystem

Everything in N6 (provider abstraction, orchestrator, quotas, AI audit) and N7
(Studio, Marketplace, signing, developer console) is **ABSENT**. The directive
describes them; the repository contains no implementation.

## 2.5 Transversal mechanisms

The constitution asks for eleven shared mechanisms. Four are partially
implemented, two are documented only and five are absent.

| Mechanism | Classification | Evidence / gap |
|---|---|---|
| Capability Registry | ABSENT (structure only) | `ModuleManifest.capabilities` exists in the frozen `0.1.0` dialect but every descriptor declares empty lists; adding status or content needs a schema decision under the versioning rules |
| Module Registry | PARTIAL | `ModuleCatalogue` with digests; read-only, compiled first-party only |
| Feature Registry | ABSENT | No feature flags or feature contracts |
| Dependency Resolver | PARTIAL | Dependencies are declared and displayed; nothing resolves, orders or blocks activation |
| Configuration Engine | PARTIAL | Spring profiles, sanitized environment, validated options; no versioned configuration with plan/preview/apply |
| Policy Engine | PARTIAL | Permission checks, access filters and RLS; no general policy model shared by modules |
| Entitlement Engine | DOCUMENTED ONLY | Licensing is described; no evaluation code |
| Workflow Engine | ABSENT | No workflow model or execution |
| Event Engine | DOCUMENTED ONLY | Outbox ADR proposed; no tables, publisher or consumer |
| Metadata Engine | ABSENT | No custom attributes or metadata model |
| Extension Engine | ABSENT | Closed Modulith roots; no extension loading model |

The Core/métier boundary is respected today: the five roots contain no
accounting, HR, stock, production or commercial rule. Business modules are
therefore correctly absent, not missing.

## 3. Deployment modes

| Mode | Classification | Gap |
|---|---|---|
| Local | PARTIAL | Backend runs independently and tools are guarded; no installer, Runtime Manager, service management, update/rollback or uninstall |
| Cloud | ABSENT | No hosting, stateless multi-instance deployment, load tests or capacity evidence |
| Hybrid / CONNECT | ABSENT | No installation registration, pairing, outbound agent or synchronization |

## 4. Owner decisions still required

1. Main database level and migration authorization (X-01/ADR-0015) — unchanged.
2. Production TLS, secure cookies, HSTS and proxy activation (ADR-0013).
3. Audit retention activation and main-database scope (ADR-0018).
4. Off-site backup destination and PITR expectations (ADR-0016).
5. Scope and priority of T11–T18; every label is an owner decision.
6. AI providers, models, cost ceilings and data-processing constraints.
7. Licensing, payment provider and Marketplace trust model.
8. Studio execution sandbox and third-party extension trust model.
9. Cloud hosting provider and capacity targets.

Dated update — 2026-12-23 (documentation only): item 3 is bounded by the
90-day policy of ADR-0018 and the guarded tool delivered disabled; the
owner-delegated U-04 decision of 2026-12-23 (option A) keeps that bounded
state. Scheduling, broader activation and main-database scope stay deferred
until the X-01 reopening or a deployment decision; any activation requires a
separate explicit owner go, and the other items above are unchanged. Item 1 is
likewise unchanged in substance: the X-01 revisit update of 2026-12-23 restates
the five ADR-0015 preconditions with their dated state (same-cluster/same-host
restore evidence only, host-loss drill deferred; Flyway `validate` evidence on
disposable databases only; migration on an empty V1-skeleton copy only;
rollback plan documented but untimed; no owner-signed approval for a main
migration) and explicitly requests no reopening — ADR-0015 option B stays in
force and the main database stays at V1.

## 5. Progressive roadmap

Each increment is reversible, uses disposable databases, adds negative tests
first and keeps the main database at V1 until an explicit owner authorization.

| Increment | Scope | Directive phase | Gate |
|---|---|---|---|
| G1 Capability registry | Machine-readable capability status per module, compatibility metadata, contract tests, inventory exposure | Phase 2 | Owner approval of a `0.2.0` dialect or of a separate registry; `0.1.0` stays frozen until then |
| G2 Identity lifecycle (T11) | Invitations, enable/disable, password reset, global session revocation, audit of each transition | Phase 1/Phase 2 | Disposable migration, negative tests |
| G3 Execution foundation (T13) | Outbox, inbox, idempotency keys, durable jobs with bounded retries and dead letters | Phase 3 | Migration + worker tests |
| G4 API platform (T15) | Error envelope, pagination, filtering, versioning policy, API rate limiting | Phase 4 | Contract gate extended |
| G5 Local readiness | Installer design, Runtime Manager, service lifecycle, update/rollback, repair | Phase 5 | Owner decisions on packaging |
| G6 Installation identity and CONNECT | Registration, device credentials, pairing, revocation, outbound-only transport | Phase 6 | Owner decision on cloud endpoint |
| G7 Sync engine | Entity ownership matrix, cursors, idempotency, conflict policies, resume | Phase 6 | Needs G3 and G6 |
| G8 AI foundation | Provider abstraction, orchestrator, tool governance, quotas, AI audit | Phase 7 | Owner decision on providers |
| G9 AI Configurator | Onboarding state machine, business profile, capability discovery from G1, plan/preview/apply/versioning | Phase 8 | Needs G1, G2, G8 |
| G10 Studio | Workflow model, validation, sandbox, approval, publication | Phase 9 | Needs G8; sandbox decision |
| G11 Website, CMS, portals, PWA | Publishing model, application registration from G6, offline policy per feature | Phase 10 | Needs G4, G6 |
| G12 Marketplace, licensing, payments | Developer identity, signing, compatibility, entitlements, payment adapters | Phase 11 | Owner decisions |
| G13 Scale | Read replicas, partitioning, caching, load tests | Phase 12 | Only with measurements |

## 6. Recommended first increment

G1 (capability registry) needs an owner decision on the manifest dialect, so the
first executable slices come from G2, which uses ordinary API and data contracts
and needs no manifest change. G2 started with self-service revocation of the
other sessions: it removes standing access without adding a permission. The
guarded operator disable/enable command followed on 2026-12-03 (V7) as the
command-only slice; the guarded operator password reset (V8) closes the
credential-recovery slice without email; the guarded operator global session
revocation closes the remaining administrative session slice without a
migration; the administrative HTTP surface still waits for its permission
contract review.

## 7. Traceability of the final-socle vision

Every element supplied by the owner is mapped here so nothing is silently
dropped.

| Owner element | Where it is handled | State |
|---|---|---|
| "Universal engine, not a business ERP" | Introduction, §2.5 boundary, §8 | Respected; no domain rule in the five roots |
| N0–N7 layers | §2 and §3 | Classified capability by capability |
| Eleven transversal mechanisms | §2.5 | Four partial, two documented only, five absent |
| Cloud, Local, Hybrid modes | §3, G5–G7 | Local partial; Cloud and Hybrid absent |
| Shared sessions and horizontal readiness | N0/N1, G13 | Sessions are JDBC-shared; horizontal topology and load evidence absent |
| Local install, Runtime Manager, services, update/rollback | G5 | Absent; owner packaging decisions listed in §4 |
| CONNECT, installation identity, pairing, outbound agent | G6 | Absent; owner decision listed in §4 |
| Bidirectional sync, conflicts, resume, tombstones | G7 | Absent; depends on G3 and G6 |
| Offline operation where possible | G11 | Deferred per published feature; no blanket claim |
| Growth to hundreds of thousands of accounts without premature guarantee | G13 | Only measured increments, no capacity promise |
| AI Configurator steps 1–5 (activity, country/tax, currency/languages, visual identity, organisation) | G9 onboarding profile | Absent; needs G8 |
| AI Configurator steps 6–8 (modules needed, available features, dependencies) | G1 + G9 | Absent; the capability registry is the prerequisite |
| AI Configurator steps 9–11 (prepare, present for validation, apply authorized configuration) | G9 plan/preview/apply/versioning | Absent; no silent application |
| AI Configurator step 12 (continue assistance) and Studio proposal for missing features | G8, G9, G10 | Absent |
| Studio contracts, permissions, lifecycle, compatibility, security | G10; §4 decisions 5, 8 | Absent |
| Marketplace discovery, purchase, install, update, distribution | G12; §4 decisions 7, 8 | Absent |
| What must not live in the Core: national accounting, HR rules, stock, production, commercial management, sector rules, client-specific workflows, business integrations | §2.5 boundary and §8 | Correctly absent; these belong to future modules or adapters |
| Final layers: stable Foundation, Universal Engines, Intelligence, Creation and Ecosystem, Deployment, Business Modules | §1–§3 and G1–G13 grouping | Foundation is the only implemented layer |
| Compact, robust Core with contracts and an extensible ecosystem | §2.5, §8, G1–G3 | Direction fixed; contracts await the schema decision |

The audit deliberately does not duplicate the existing system and dependency
map, evidence matrix or per-phase packs; it references their facts and records
only the gaps. Implementation reports are produced as each increment completes,
not pre-written as if the work existed.

## 8. Explicit non-goals at this revision

No second backend, database, authentication system or frontend; no microservice
split, Kafka, Kubernetes or Redis without measured need; no main-database
migration; no cloud deployment; no placeholder business modules without real
implementation or an explicit development status.

## 9. Foundation hardening alignment report — 2026-12-04

This is the consolidated A–H audit report for the supplied 1,010-line mission
(`4eb5f342-14c1-4f96-be88-3db2ac4d1c8f.txt`), not another architecture pack.
Canonical repository: `C:/Users/admin/Documents/authority-pro`; Desktop is an archive.
Observed HEAD: `7e93b02a325a5031e504fab1a30e547f28625cb5`. Thirteen modified files
already existed before this audit; their integrity/snapshot/document changes were
preserved. New executable edits are confined to backup rotation/date validation and
its tests. No database, container, key, migration, backend/frontend implementation,
workflow, release or Git publication was changed by this audit.

### A. Actual foundation and historical provenance

Five relevant conversations were recovered through supported session history:
`bc3bbce6-4ad4-4efd-84c3-f8576f0af59f` (prior audit and slice B),
`ae28064b-32b0-4fcd-87aa-45232465a1b4` (local snapshot/serialization fixes),
`4af06edb-f228-4ca5-acef-660d82fc408c` (pre-publication audit),
`047bf596-a061-4fbd-8003-df66b73f825b` (Foundation programme), and
`6fb918d8-67a7-4148-8df9-911d29d728d3` (earlier resumption).
Some windows were truncated or had older turns remaining: this is not an exhaustive
archive reconstruction. Old 95/100/200 counters and percentage estimates are not
current proof. Source, tests and recorded approvals take precedence over summaries.

The real platform is one Java/Spring Boot backend, Angular client and dedicated
PostgreSQL boundary with five closed roots: Identity, Tenancy, Access, Audit and
Runtime. Technical inventory belongs to Runtime; no business stock module exists.
Bounded L04/L05/L06 qualification and L07 screens exist, but integrated L08, release
readiness and production do not follow from their separate tests. Main remains V1;
V2–V10 evidence is disposable-only. No second backend, universal data model or new
root is warranted.

Fresh local evidence: 174 tooling cases before the fix, 178 after it (22 backup);
113 Angular cases with lint, formatting and coverage passing. Exact HEAD CI run
47289429609 was confirmed with `gh run watch`: five jobs, backend 245 unit/architecture/
contract and eight packaged tests without failure or skips. That remote result does
not qualify uncommitted changes. No new browser, PostgreSQL, recovery or integrity
anchor run occurred here. A follow-up local clean verify on 2026-12-05 then passed 251
unit/architecture/contract and 8 packaged tests with the five session-lifetime
regressions and the capability-type fixture; that local result is also not a remote
qualification. See the
[evidence matrix](IMPLEMENTATION-EVIDENCE-MATRIX.md) for commands, scope and limits.

### B. Confirmed problems and severity

| Priority | Confirmed defect | Minimal disposition |
|---|---|---|
| P1 | Eight-hour session expiration was enforced only in `/auth/me`, common session repository delegated unchanged | R-018: common lookup now deletes and refuses absolute-expired sessions (fixed locally 2026-12-05, five unit tests); every protected JDBC/filter chain still needs proof |
| P1 | Retention deletes committed before aggregate audit proof | R-019: purge and proof now share one transaction with the evidence run ID as record ID (fixed locally 2026-12-05; the ten-test retention suite covers the transaction ordering); PostgreSQL fault/interruption proof remains pending |
| P1 | Plaintext backup sidecar does not authenticate source/date/audit metadata | R-020: decide cryptographic binding and independent reference/key custody; no hash-as-WORM claim |
| P1 | Incomplete archive could count toward retention and evict a complete older pair | R-021: fixed locally by complete-series prevalidation before removal, with refusal regressions; crash/concurrency qualification remains |
| P2 | Attempt limiter unused on real access/inventory denial paths; login/self-service revoke audit gaps | R-022 corrected locally: ADR-0025 approved option A; both access policies admit through `audit.admission`, the direct denial SQL is removed, and `access -> audit::attempt-admission` is the only Java edge. Unit/architecture/packaged tests pass; isolated JDBC/store-outage proof remains in L08. Login/self-service audit gaps remain separate |
| P2 | Capability provider resolution ignores command/query/event type | R-023: fixed locally 2026-12-05; provider keeps `contractType`, mismatches are refused, positive/negative fixtures pass. Compiled capability lists remain empty |
| P3 | Identity resource descriptor omits V6 `login_throttle` | R-024: fixed locally 2026-12-05; descriptor declares the relation and `ModuleCatalogueTest` pins it. Duplicate ownership was already rejected; no live schema comparison |
| P2 | Java graph does not enforce SQL ownership; backup fingerprints omit complete schema/checksums | R-025: formal owner-contract and schema-integrity qualification, not automatic module rewiring |

Addendum 2026-12-11 (additive; rows above preserved as at the audit revision):
R-018's all-route JDBC/filter matrix and R-022's repeated-denial/store-outage runs
were executed as L08 item-3 and item-12 subchecks under the bounded acceptance
recorded that day; both items remain `NOT RUN` as full protocol items. R-019's
PostgreSQL fault/interruption proof was executed on the disposable target on
2026-12-07 and the item-10 COMMIT-phase subchecks on 2026-12-11, except the exact
COMMIT-window injection and main scope.

Evidence and closure criteria are in the [risk register](OPEN-RISKS-AND-UNKNOWNs.md).
These are source observations with high confidence, not exploited incidents or a
claim that every possible defect has been found.

### C. Documentary reconciliation

Current boundary maps now name Runtime correctly. Active constitution/security/roadmap
summaries no longer freeze delivery at L03. Browser coverage is one anonymous journey
plus one authenticated journey, not two authenticated journeys. ADR-0024 B is accepted;
A/C/D remain deferred. Main V1, later isolated migrations, historical demo V9 backup,
current V10 qualification and local uncommitted fixes are distinct facts.

CURRENT-STATE is the working dated index; the evidence matrix describes proof;
PACK-INVENTORY retains target/history; explicit decisions and ADRs govern authority.
No inspected record establishes blanket G0 acceptance. Old dated evidence is preserved,
not overwritten as if rerun. [Drift D-15–D-22](DOCUMENTATION-DRIFT-REPORT.md) tracks these
corrections and the validator's semantic limits.

### D. Architectural risks

Preserve Modular Monolith + DDD + Hexagonal + PBC. Twelve layers, seven N0 and nine
N1 mission responsibilities are views, not twelve or sixteen deployables. Java
single-edge Java validation (`access -> audit::attempt-admission`) does not erase
composition-root and SQL coupling. Contracts,
registry facts, UAM semantics, provider data and runtime progress need distinct owners;
UI, AI and Marketplace must never create a competing authority or confer permissions.
Static declaration, installation, activation, entitlement, health and availability
are separate. Core must remain independent of business modules, AI and an online
control plane for explicitly local operations. Do not add Kafka, Redis, Kubernetes,
engine frameworks or universal repositories without a measured consumer need.

### E. Minimal changes and what was actually done

The local fix validates every retained/removable pair before retention acts and rejects
invalid/future backup dates. Four additional tests cover interrupted publication,
corrupt/unsafe pairs, separate series and date validation; these do not authenticate
metadata or prove real restore. Existing shared-snapshot and JSONB fixes were preserved,
not claimed as newly produced here. No live backup or purge ran.

Existing documentation was consolidated instead of generating fourteen duplicates.
Constitution/architecture/contract/registry refinements are design proposals only.
The remaining P1 security/integrity changes need their scoped implementation review
and fault qualification; do not widen this audit into an unreviewed N0 rewrite.

### F. Phases and dependencies

Mission P0 audit/reconciliation precedes P1 L08/E2E, P2 backup/DR, P3 audit integrity,
P4 production/capacity and P5 reviewed common contracts/registry. P6 selected engines
and P7 AI/ecosystem remain blocked until their contracts, owners and prerequisite
qualification are sufficient. Low-cost design mapping can be prepared now without
starting engine implementation. Repair relevant P1 defects before running acceptance
that assumes their guarantees. Main migration is never an implicit dependency: use
explicitly authorized isolated environments and keep ADR-0015 B.

The [adapted remediation plan](FOUNDATION-9.5-ADAPTED-PLAN.md) prioritizes repairs;
[implementation phases](../13-IMPLEMENTATION/IMPLEMENTATION-PHASES.md) preserve the
existing lots rather than create a parallel schedule. A missing event engine must be
an explicit L08 scope decision, not a skipped case relabelled passed.

### G. Decisions that remain with the owner

G0 acceptance, N0 repair scope, isolated L08/E2E runner activation, trusted manifest
provenance/key custody, off-host destination, production rehearsal and workload budgets,
registry dialect/export changes, AI data/provider policy and extension/CONNECT trust
remain bounded decisions. Recommendations are recorded in
[Decision Management](../00-GOVERNANCE/DECISION-MANAGEMENT.md#autonomous-audit-alignment-scope--2026-12-04).
Do not reopen already approved B/90-day/HTTP/CI/RPO-RTO decisions merely because their
implementation or operational proof is incomplete. No commit/push/deployment follows
from the autonomous local mandate.

### H. Good, repair, build and qualify matrix

Each label applies to the stated scope, not the entire product: IMPLEMENTED means
code plus relevant bounded test evidence; PARTIAL means an incomplete guarantee;
DOCUMENTED ONLY means target text without execution; PROPOSED means an unadopted
refinement; ABSENT means no implementation in the named scope; UNVERIFIED means
required runtime proof missing; OWNER DECISION REQUIRED means an unresolved gate.

| Capability / scope | Classification | Keep / repair / build / qualify |
|---|---|---|
| Five-root Java boundary and bounded CI | IMPLEMENTED | Keep architecture fixtures and five-job checks; no inference of SQL independence |
| Tenancy/RLS and identity/access slices | PARTIAL | Keep isolated evidence; repair universal session expiry and close integrated negative paths |
| Critical audit and maintenance | PARTIAL | Keep append-only restricted-role and atomic operator paths; purge/proof ordering is corrected locally, while audit coverage/admission and PostgreSQL fault proof remain open |
| Static manifest catalogue | PARTIAL | Keep structural/graph validation; repair type/ownership defects; availability/lifecycle not delivered |
| Angular shell and locales | IMPLEMENTED (bounded L07) | Keep; qualify authenticated edge cases and E2E CI separately |
| Local backup rotation/date guard | IMPLEMENTED (E3 only) | Keep tested fix; qualify interruption and real restore; provenance remains partial |
| Same-cluster/demo recovery | PARTIAL | Existing narrow evidence; main/off-host RPO/RTO UNVERIFIED |
| Integrated L08 and TLS/proxy capacity | UNVERIFIED | Plans ready, no acceptance or real environment run |
| Thirteen specialized common contracts | PROPOSED refinements | Frozen descriptor and bounded HTTP exist; future executable contracts require review |
| Durable events/jobs/lifecycle execution | ABSENT implementation | Target contracts DOCUMENTED ONLY; build only for a reviewed technical consumer |
| Data/workflow/integration/configuration/policy/experience engines | PARTIAL or DOCUMENTED ONLY by the architecture crosswalk | Existing slices reused, no parallel engine construction |
| AI/ecosystem/Cloud/Hybrid targets | DOCUMENTED ONLY | Detailed target retained; execution/trust/provider decisions required |
| CONNECT implementation | ABSENT | Proposed outbound installation/device authority; no agent or network deployed |
| G0, new exports, off-host/key trust, deployment | OWNER DECISION REQUIRED | Preserve gates, do not infer from green tests |
| Business modules | ABSENT, intentionally out of scope | Do not build ERP/stock/finance as a foundation demonstration |

### Fourteen deliverables mapped to existing authorities

| Requested deliverable | Canonical support and actual delivery |
|---|---|
| D1 FOUNDATION-REALITY-REPORT | [Current State](CURRENT-STATE.md) and this A–H synthesis: audited, bounded evidence |
| D2 FOUNDATION-REMEDIATION-PLAN | [Adapted Plan](FOUNDATION-9.5-ADAPTED-PLAN.md): priorities, dependencies and closure tests; not all repairs implemented |
| D3 ARCHITECTURE-CONSTITUTION | [Platform Constitution](../00-GOVERNANCE/PLATFORM-CONSTITUTION.md): approved principles preserved, refinements proposed |
| D4 UNIVERSAL-PLATFORM-ARCHITECTURE | [Target Architecture](../02-ARCHITECTURE/TARGET-ARCHITECTURE.md): N0/N1/AI/ecosystem/profile crosswalk, no new roots |
| D5 PLATFORM-CONTRACTS-SPECIFICATION | [Contract Catalogue](phase-2/02-CONTRACT-CATALOGUE.md): thirteen specialized minimums, common validation/evolution rules; future schemas not implemented |
| D6 MODULE-BOUNDARY-MATRIX | [Ownership Matrix](phase-2/01-MODULE-OWNERSHIP-MATRIX.md): current Java boundaries and SQL/contract exceptions distinguished |
| D7 CAPABILITY-REGISTRY-SPECIFICATION | [Module Runtime](../03-CORE/MODULE-RUNTIME.md): static reality and proposed availability/freshness protocol |
| D8 L08-INTEGRATED-QUALIFICATION | [Test Strategy](../11-QUALITY-AND-TESTING/TEST-STRATEGY.md): fourteen-scenario plan only; execution report absent, qualification UNVERIFIED |
| D9 BACKUP-DISASTER-RECOVERY-PLAN | [Runbook](phase-8/00-BACKUP-RESTORE-RUNBOOK.md): interruption/snapshot/off-host/RPO-RTO protocol, trust limitations explicit |
| D10 AUDIT-INTEGRITY-PLAN | [Audit Engine](../04-PLATFORM-ENGINES/AUDIT-ENGINE.md) under unchanged ADR-0024 B: limits and pending proof |
| D11 PRODUCTION-READINESS-REPORT | [Current State](CURRENT-STATE.md): per-control readiness disposition; no production acceptance |
| D12 PERFORMANCE-BASELINE-PLAN | [Performance Baseline](phase-10/00-PERFORMANCE-BASELINE.md): historical smoke plus proposed authenticated protocol; no capacity promise |
| D13 IMPLEMENTATION-ROADMAP | [Implementation Phases](../13-IMPLEMENTATION/IMPLEMENTATION-PHASES.md): mission P0–P7 crosswalk to existing lots/gates |
| D14 OWNER-DECISIONS-REQUIRED | [Decision Management](../00-GOVERNANCE/DECISION-MANAGEMENT.md): recommendations, existing approvals and remaining authority separated |

The eight autonomous audit/alignment work steps do not constitute delivery of all
mission runtime phases. Integrated tests, disaster recovery, production qualification
and engines remain open exactly where recorded; no numerical quality score is assigned.
