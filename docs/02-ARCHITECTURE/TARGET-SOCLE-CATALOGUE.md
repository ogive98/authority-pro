# Target Socle Catalogue and Reinforcement Additions

**Decision status:** PROPOSED catalogue complement supplied by the owner on 2026-12-01. The ten reinforcement capabilities, the health addendum, the N0–N7 allocation, the three corrections and the reinforcement order are retained as target guidance; none is authorized for implementation without an owner go and, where protected areas change, an ADR.
**Delivery status:** DOCUMENTED ONLY except rows that cite dated evidence. This document authorizes no code, migration, CI edit, database action or deployment.
**Scope:** complements the [required target catalogue](../PACK-INVENTORY.md), whose UC01–UC20 tracing is unchanged. It adds the foundation reinforcement capabilities the first analysis left out, allocates them to the socle levels, records three corrections to that analysis, and ties each one to the active tranche sequence T0–T10 or to a proposed later label.

## 1. Status vocabulary

| Status | Meaning |
|---|---|
| IMPLEMENTED | Delivered in the repository and covered by passing tests at the cited evidence. |
| PARTIAL | A verified slice exists, but part of the named capability is absent. |
| DOCUMENTED ONLY | Described in documents or ADRs; no executable slice exists. |
| ABSENT | Neither documented design nor executable slice exists at the named boundary. |
| UNVERIFIED | Code or configuration claims the capability, but no dated evidence proves it. |
| OWNER DECISION | Awaiting an explicit owner ruling or an ADR before any work starts. |

All rows below are OWNER DECISION for implementation. The "Status today" column records the position at Foundation 9.5, revision-independent; dated evidence stays in [CURRENT-STATE](../15-FOUNDATION-9.5/CURRENT-STATE.md).

## 2. Ten reinforcement capabilities

| Priority | Capability | Why it matters | Target home | Status today | Proposed tranche |
|---|---|---|---|---|---|
| P0 | Backup and restore reliability | Protect data and make recovery real, not declared | N1 Platform Services / Operations | PARTIAL: guarded backup tool unit-tested with DÉMO source, P4 restore drill passed 2026-11-30 within R-011 scope; first sealed main archive, off-site proof and PITR open | T7 |
| P0 | Production HTTP security | Secure future external connections | N0 Core Foundation / N1 | PARTIAL: local CSRF and session cookie discipline verified; TLS, HSTS, `__Host-` cookies, forwarded-header trust absent | T9 |
| P0 | Identity lifecycle | Manage users, sessions and account recovery beyond login/logout | N0 Core Foundation | PARTIAL: local login, logout, session and CSRF IMPLEMENTED; self-service session revocation, a guarded operator enable/disable with forced purge, a guarded operator password reset (BCrypt rewrite, revision bump, session purge, atomic audit) and guarded operator global session revocation IMPLEMENTED; email self-service reset, MFA, invitations, an administrative HTTP lifecycle surface, devices and recovery absent | T11 |
| P0 | Application identity | Identify and authorize applications independently of users | N4 Integration Platform (Connect) | ABSENT: no Application Registry, application principal, scopes, grants or revocation | T12 |
| P0 | Durable event processing | Execute events and background work with restartable progress | N1 Platform Services | DOCUMENTED ONLY: outbox/inbox documented and deliberately deferred; no worker, idempotency store, DLQ or webhooks | T13 |
| P1 | Configuration and secrets management | Manage secrets, keys, environments and provider configuration centrally | N1 Platform Services | PARTIAL: local DPAPI credentials, sanitized environment allowlist and documented variables; no provider abstraction, rotation or revocation | T14 |
| P1 | API governance | Keep contracts stable and compatible across releases | N4 Integration Platform / quality | PARTIAL: committed OpenAPI with a mechanical path/method drift gate (T10, ten operations); deprecation policy, N/N-1 compatibility, pagination, error envelope, rate limiting and quotas absent | T10 delivered, T15 extends |
| P1 | Entitlements and quotas | Control which features and resources are actually authorized, distinct from what was purchased | N4 Integration Platform | ABSENT: licensing is DOCUMENTED ONLY; no centralized entitlement or quota evaluation | T16 |
| P1 | File storage abstraction | One storage foundation so no engine reimplements storage | N3 Data Platform | ABSENT: media and asset target exists; no storage port, S3-compatible adapter, integrity or quota enforcement | T17 |
| P1 | Background job management | Manage long tasks, retries and failures with a real lifecycle | N1 Platform Services | ABSENT: no job states, priorities, concurrency, timeout, progress or history | T13 shares the lifecycle core |
| Addendum 2.10 | Platform health and recovery | Know whether services are actually operational, not only instrumented | N2 Runtime and Lifecycle / Operations | PARTIAL: loopback metrics, six alert rules and local health verified (A7); no worker, outbox, backup-state or restore-verification signals | T18 |

## 3. Capability notes and design constraints

These constraints come from the owner review and bind any future implementation proposal.

### 3.1 Durable event processing

Transactional PostgreSQL outbox, durable worker, inbox for inbound events, idempotency, retry with backoff, dead-letter queue, stuck-event handling and processing observability. No Kafka and no microservice split are needed to start; a correctly designed worker inside the modular monolith is acceptable. Each execution fact keeps one authority, consistent with logical layer 8 in the [target architecture](TARGET-ARCHITECTURE.md#architectural-foundations-and-logical-layers).

### 3.2 Application permissions

The future Application Registry must not merely register an application. It must state what the application may read, modify, grant, and for which tenants, operations and resources. Authorization combines application scopes, user permissions, tenant scopes, resource policies and explicit grants. Application permissions must never become user permissions implicitly.

### 3.3 Configuration and secrets

Functional configuration is separate from sensitive secrets. The layer covers API keys, OAuth secrets, certificates, signing keys, SMTP and storage credentials, provider configuration, per-environment variables, and rotation and revocation. The abstraction must work with the local protected store and with external secret managers; it must not degenerate into a single oversized configuration file.

### 3.4 Storage foundation versus media engine

Two responsibilities, not one. Storage Foundation owns local and object storage, S3-compatible adapters, file handling, permissions, integrity, quotas, lifecycle and deletion/retention. Media and Asset Engine owns images, video, transformations, thumbnails, optimization, the media library and web asset handling. This split prevents every engine from reimplementing storage.

### 3.5 Job lifecycle

States: pending, running, completed, failed, retrying, cancelled, scheduled. Controls: priorities, concurrency limits, timeout, retry, progress, history and diagnostics. Consumers include exports, imports, backups, web publication, synchronizations and AI generation.

### 3.6 Audit integrity and retention

The atomic audit contract exists and stays. Reinforcement adds configurable retention, sensitive-data masking, access tracing, application origin, request correlation, tamper protection, log export and retention policies. An action performed from a PWA must be traceable to its application, its user and its tenant.

### 3.7 API governance

Versioned contracts, deprecation policy, N and N-1 compatibility, input/output validation, JSON schemas, uniform error handling, standard pagination and filters, rate limiting, quotas, an API changelog and contract testing. The goal is that a PWA created today still works after several AUTHORITY PRO releases. T10 delivered the first mechanical control; the rest remains ABSENT.

### 3.8 Entitlements and quotas

Licensing states what the customer purchased; entitlements state what is actually authorized. Examples: three web sites, five PWAs, ten thousand API calls per month, twenty gigabytes of storage, five hundred AI generations, fifteen users. The rules are centralized so Web Builder, PWA, Marketplace, AI and other engines consume the same authority.

### 3.9 Platform health and recovery

Add detection of stuck workers, unprocessed events, external connection state, storage health, synchronization health, repetitive errors, migration diagnostics, backup state, restore verification and incident correlation.

### 3.10 Identity lifecycle

Secure password reset, MFA, invitations, activation and deactivation, global session revocation, device management, account recovery, lockout policy and external identity management. These features are added without replacing the verified local authentication.

## 4. N0–N7 allocation complement

The twelve logical responsibility layers in the [target architecture](TARGET-ARCHITECTURE.md#architectural-foundations-and-logical-layers) remain authoritative. The N0–N7 grouping below is a socle allocation for these additions only; it is neither a new dependency permission nor a governance level, and no new top-level root is created by naming a responsibility.

| Socle level | Retained responsibilities | Added by this catalogue |
|---|---|---|
| N0 Core Foundation | Identity, tenancy, access, audit, runtime | Identity Lifecycle, Application Principal Contracts, Security Policies, Tenant Context, Audit Integrity |
| N1 Platform Services | Observability, notifications targets | Durable Event Processing, Job Management, Configuration, Secrets, Storage Abstraction, Notifications |
| N2 Runtime and Lifecycle | Application lifecycle, compatibility | Module Compatibility, Extension Isolation, Runtime Health |
| N3 Data Platform | Data contracts, metadata | JSON Schema, Sync, Metadata, Storage, Data Retention |
| N4 Integration Platform | Integration targets | Application Registry, Identity Bridge, API Governance, SDK, Webhooks, Licensing, Entitlements |
| N5 Web and Experience Platform | Web experience targets | Web Builder, CMS, PWA, Forms, Hosting, Analytics, Media Experience |
| N6 Intelligence Platform | AI targets | AI Provider Management, AI Generation, AI Permissions, Usage Quotas, AI Validation |
| N7 Ecosystem Platform | Ecosystem targets | Developer Console, Studio, Marketplace, Extension Management |

## 5. Three corrections to the first analysis

| Item | Correction retained | Consequence |
|---|---|---|
| A. "The Core and its contracts do not change" | Not validated as stated. The Core stays independent of the Web engines, but application identity, new scopes and an application context will likely require minimal, compatible extensions of transversal contracts. | No Core rewrite, no Core dependency towards engines, minimal compatible contract extension only, and an ADR validates each contract change before it is made. |
| B. "Spring Authorization Server recommended" | A serious option to study, not a decision. | Any decision must check fit with the existing Spring Security chains, OIDC needs, sessions, revocation, tenants and long-term maintenance. Status: OWNER DECISION, no ruling taken. |
| C. "Two or three contexts are added" | A reasonable simplicity target, never imposed artificially. | Real boundaries must follow data ownership, contracts and dependencies; transversal services may stay inside existing roots. Minimum domains to examine: Connect, Platform Services, Web and Experience. Status: guidance only. |

## 6. Reinforcement order and tranche map

Owner review priorities the foundation reinforcement before any Web Builder work. Order and mapping to the active programme:

| Step | Reinforcement | Tranche | Position |
|---|---|---|---|
| 1 | Operational reliability: sealed backup, off-site restore, PITR, restore rehearsal and recovery procedure | T7 | Open: first sealed main archive, off-site proof and timing remain |
| 2 | Production security: TLS, CSP, HSTS, secure configuration and secrets, request limiting, security tests | T9 with T14 | T9 rehearsal next; T14 covers secrets and configuration |
| 3 | Durable services: real outbox, durable worker, jobs, idempotency, error handling | T13, rate limiting complements in T5 | After T4 and T9 |
| 4 | Application identity: registry, application principal, scopes, grants, revocation, Identity Bridge | T12, entitlements in T16 | Identity workstream with T11 |
| 5 | API platform: stable contracts, governance, versioning, SDK, webhooks | T15 extends T10 | T10 drift gate delivered |
| 6 | Data and storage: abstract storage, metadata, sync, conflict policies | T17, retention with T6 | Later |
| 7 | Web and PWA: Web Builder, publication, CMS, PWA, portals, application administration | Outside the foundation programme | Not started by this catalogue |

T11 (identity lifecycle) and T18 (platform health and recovery) run inside the identity and operations workstreams respectively: T11 after T9, T18 after T13. T4 authenticated browser journeys and T9 TLS rehearsal remain exactly as previously scoped; this catalogue changes neither.

## 7. Non-goals

No Kafka, no microservice split, no Kubernetes, no second backend, no second database, no hot loading of extensions and no Core rewrite. Spring Authorization Server, the number of future bounded contexts and every tranche label T11–T18 are OWNER DECISION items, not delivery promises.

## 8. Governance

Every row is catalogue coverage, not a delivery commitment. An implementation proposal must name its tranche, cite an ADR where a protected area changes, and produce dated evidence at the required E-level before any status claim changes in [CURRENT-STATE](../15-FOUNDATION-9.5/CURRENT-STATE.md). The programme remains [Foundation 9.5](../15-FOUNDATION-9.5/FOUNDATION-9.5-ADAPTED-PLAN.md) plus these owner-gated extensions.

## Related

- [Target architecture](TARGET-ARCHITECTURE.md)
- [Required target catalogue](../PACK-INVENTORY.md)
- [Foundation 9.5 adapted plan](../15-FOUNDATION-9.5/FOUNDATION-9.5-ADAPTED-PLAN.md)
- [Current state](../15-FOUNDATION-9.5/CURRENT-STATE.md)
- [Open risks and unknowns](../15-FOUNDATION-9.5/OPEN-RISKS-AND-UNKNOWNs.md)
- [Decision management](../00-GOVERNANCE/DECISION-MANAGEMENT.md)
- [Identity and access](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md)
- [Audit engine](../04-PLATFORM-ENGINES/AUDIT-ENGINE.md)
