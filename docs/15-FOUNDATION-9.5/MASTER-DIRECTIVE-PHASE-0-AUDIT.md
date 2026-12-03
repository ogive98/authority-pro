# Phase 0 audit and progressive roadmap (master directive v1.0)

- **Date:** 2026-12-02.
- **Baseline:** `3d945f1` (T6), five Foundation jobs green in run 46841513686.
- **Method:** the directive's Phase 0. Evidence comes from the repository, not
  from documents alone: migrations V1–V10, the five closed Modulith roots,
  `check:backend` (245 unit, 8 packaged after the metadata redaction and operator global session
  revocation; 204/8 at the T6 baseline), 152 tool tests, the guarded environment, qualification
  scripts L03–L06, the L07 browser harness and CI.
- **Rule:** a capability is only IMPLEMENTED when code and tests prove it. It is
  PARTIALLY IMPLEMENTED when a bounded slice is proven; DOCUMENTED ONLY when a
  document describes it; ABSENT when nothing exists; OWNER DECISION when the
  next step needs a product, legal or operational choice.

## 1. What the repository really contains

| Area | Evidence | Status |
|---|---|---|
| Backend | Spring Boot 4.1.2, Java 21, five Modulith roots (`access`, `audit`, `identity`, `runtime`, `tenancy`) with zero inter-module edges (`PlatformArchitectureTest`) | IMPLEMENTED |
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
| Retention | PARTIAL | Audit only; the guarded tool now enumerates tenants and audit tenant identifiers through V10, executes on disposable databases including orphan-tenant rows and records `audit.retention.executed`; activation and main-database scope remain open |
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
