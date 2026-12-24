# Phase 2 — Module Ownership Matrix

**Decision status:** PROPOSED ownership and dependency rules; existing boundaries are OBSERVED.
**Delivery status:** DESIGN ONLY. No module or export is added by this document.
**Document validation status:** DRAFT.

## 1. Observed state

**Observed 2026-12-04:** the five Modulith roots are `identity`, `tenancy`, `access`,
`audit` and `runtime`, all `CLOSED`; at that date every `allowedDependencies` array
was empty and there were no named exports. The bytecode test rejects cross-root Java
edges and implicit root-package APIs. Support code outside the roots includes
`persistence`, `openapi` (test scope) and `launch`, not `runtime`.

**Change since 2026-12-05:** ADR-0025 approves exactly one named export
(`audit::attempt-admission`) and one declared edge (`access -> audit`). Every other
root keeps an empty `allowedDependencies` array; the bytecode test asserts the exact
one-edge graph and refuses any additional edge.

A Java edge does not guarantee SQL ownership isolation. Composition-root wiring
and JDBC adapters still couple contexts through cross-schema SQL; for example,
Access's `JdbcAuthorizationCatalog` joins `tenancy.memberships` and `identity.users`
and reads Access grants. The owner-published contracts below otherwise describe a
proposed future boundary, not the observed implementation.

## 2. Logical contexts and ownership

| Context | Owns | Does not own | Current code |
|---|---|---|---|
| Identity | principals, credentials, factors, sessions, recovery | tenant permissions, business data | `identity` root, V3/V4/V6/V7/V8; factors remain future scope |
| Tenancy | tenant, company, site hierarchy; membership lifecycle | authorization decisions | `tenancy` root, V1 |
| Access | roles, permissions, scoped grants, decisions | identity of the caller, tenant data | `access` root, V3/V5; cross-schema reads observed |
| Audit | audit records, attempts, integrity, retention | business payloads | `audit` root, V2/V9/V10; bounded delivery, not full coverage |
| Technical inventory (Runtime capability) | compiled descriptor catalogue and protected read | stock/business inventory, executable installation | inside `runtime`; neither a separate nor a sixth root |
| Contracts | versioned schemas, error model, envelopes | storage | documents + test OpenAPI |
| Runtime | compiled descriptors, technical inventory and runtime validation; future dispatch/context contracts | business rules | `runtime` root |
| Durable work | outbox, inbox, jobs, retries | business effects | P1 implemented and remotely qualified on disposable databases 2026-12-24 (CI run `51605181175` at `c06d1cd`): explicit outbox/inbox schema V11, publisher, consumer inbox and dispatcher; P2 adds the single `JdbcRuntimeScheduler` owning `work_schedule`, `WorkerIdentity`, V12 command idempotency and bounded observability locally and remotely qualified on disposable databases 2026-12-24 (CI run `51622161106` at `bba6878`, all five jobs passed); P3 adds the Runtime-root durable workflow runtime (V13 six forced-RLS workflow tables, twelve runtime tables total; `JdbcWorkflowRuntime` sole writer; immutable versioned definitions, idempotent lifecycle commands, per-step authorization, transactional effects receipts, lease fencing and recovery, retries/backoff, approvals, suspend/resume, cancel, reverse compensation, history, safe lifecycle outbox events and simulation) implemented locally 2026-12-24 and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`; P4 production hardening prepared (not deployed) with disposable Standard/PITR validation remotely qualified in CI run `51657387481` at `7ff5c2e`, and P5 bounded Level D exit evidence and release record recorded 2026-12-24 (bounded exit, not a production release; H09 excluded; main database V1) |
| Configuration | typed scoped configuration and entitlements | secrets storage | PARTIAL (environment only) |
| Operations | health, logs, metrics, diagnostics, recovery | application data | PARTIAL (health, logs) |

## 3. Proposed dependency rules

1. Only the approved `access -> audit::attempt-admission` edge exists; any further
   edge needs an approved ADR, an explicit named export and a positive/negative
   ArchUnit fixture.
2. Allowed direction of a future edge: Access and Audit may read ownership data only
   through owner-published read contracts; Identity may ask Access for a decision but
   not for tenant data.
3. Tenancy never imports Access; Access consumes tenancy selectors as opaque,
   validated identifiers.
4. Technical inventory stays owned by Runtime and uses its metadata, not business
   contexts; this is not an inter-root dependency proposal.
5. Audit is write-oriented for other contexts; no context reads audit to make a
   business decision.
6. Shared code must be a published contract or a runtime primitive, never a hidden
   utility package.

## 4. Candidate named exports (PROPOSED, not implemented)

| Owner | Export | Consumer | Rationale | Gate |
|---|---|---|---|---|
| Tenancy | `MembershipLookup` (user → memberships with labels) | Access, Identity bootstrap | Avoid duplicating membership SQL | Phase 3 |
| Access | `AuthorizationDecision` (user + scope + permission → allow/deny) | Runtime technical inventory, Audit, future modules | Single decision point | Phase 3 |
| Audit | `AuditAppend` (command with envelope) | Access, Identity | Atomic critical action plus audit | Phase 3 |
| Identity | `SessionTermination` (user → terminate sessions) | Access (membership revocation) | Revocation needs deterministic session behaviour | Phase 3 |

Each export must carry a version, an owning contract test and a documented failure mode.
No export may expose a table or a raw `DataSource`.

## 5. Frontend ownership

| Area | Owns | Backend counterpart |
|---|---|---|
| `core/auth` | session state, CSRF handling | Identity auth endpoints |
| `core/scope` | selected tenant/company, stale-response protection | Access bootstrap |
| `core/inventory` | technical inventory read model | Runtime inventory endpoint |
| `core/audit` | audit page state and cursors | Audit endpoint |
| `features/*` | route-level composition and states | same endpoints |

The frontend never computes permissions from roles; it renders what the bootstrap
returns and still relies on backend denial.

## 6. Ownership tests to add

- A machine-readable table-ownership map checked against migration `GRANT` statements.
- An ArchUnit rule that a named export is only consumable by declared consumers.
- A test that a permission code used by a route exists in the access catalogue.

## Related documents

- [Target blueprint](00-TARGET-BLUEPRINT.md)
- [Contract catalogue](02-CONTRACT-CATALOGUE.md)
- [Database ownership map](03-DB-OWNERSHIP-AND-MIGRATION-MAP.md)
