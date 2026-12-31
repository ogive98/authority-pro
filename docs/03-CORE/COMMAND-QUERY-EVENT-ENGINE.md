# Command, Query and Event Engine

**Document status: PROPOSED — owner decisions D-01 and D-02 recorded 2026-12-31; bounded FND-14 socle implemented locally and remotely qualified at E3 (Foundation run `52932054203` at `1e3d23e`).**
**Capability status: PARTIALLY IMPLEMENTED — bounded typed contract socle only (runtime domain and application layers); no generic dispatcher, no event consumer, no durable events, no HTTP exposure and no idempotency rollout.**
**Governance: N0 for contracts and transaction boundaries. Proposed owner: platform contract maintainer; approval authority: project owner.**

**Dated owner decisions and bounded implementation — 2026-12-31 (D-01 and D-02):** under the owner instruction "premier incrément borné FND-14", D-01 authorizes only the bounded FND-14 lot defined in §9 of the readiness dossier, and D-02 approves the recommended options: direct typed command and query APIs without a generic reflective dispatcher; `runtime` owns only the catalogue and dispatch metadata while providers own semantics, payloads, results and version compatibility; no event consumer and no durable event engine; command idempotency rollout is not activated in this lot. The bounded socle uses only the existing `com.authoritypro.platform.runtime.domain` and `com.authoritypro.platform.runtime.application` packages: contract kind, descriptor, scope, server-constructed context, rules, bounded error codes, immutable payload and result markers, typed command and query interfaces, explicit registration, runtime-owned catalogue and a guarded direct-call boundary. Contract payloads and results are immutable records with bounded scalar or nested contract fields; build-time shape tests over representative fixture records reject mutable types, collections, entities, repositories, framework authentication/session/data types and storage types, and the architecture test rejects reflection and Spring wiring on the engine types; no production provider contract exists yet, so each future provider contract must be covered by the same build-time shape tests. Context carries a server-verified scope, actor, membership flag, permissions, request and correlation identifiers and optional expected revision; missing scope or actor or membership, absent permission, invalid contract, duplicate or unknown or unsupported contract, descriptor mismatch and stale expected revision fail closed before any handler mutation, and scope or actor fields supplied in a payload are ignored. The query path performs no write and emits no event. Named limits: no generic dispatcher or reflection; no event registry, broker, scheduler, event consumer or durable event; no command idempotency activation (the existing `JdbcCommandIdempotency` contract is untouched and replayed-key behavior is deferred to a separate owner decision with disposable-database evidence); no HTTP route, controller, OpenAPI, frontend or UI; no schema, migration or table; no manifest, package catalogue, trust anchor or admission change; no new Maven module, package root, Modulith root, cross-root edge, dependency or configuration key; no deadline enforcement, metrics or tracing; mutation atomicity, rollback and persistence remain provider-owned and this lot exercises inert in-memory handlers only; no COMMANDER PBC/UI, activation, feature flag or ADR-0032 gate mapping. Local evidence E1: `npm run check:backend` reports 654 unit, architecture and contract tests and 8 packaged integration tests with Spotless and JaCoCo met. Remote evidence E3: commit `1e3d23e` pushed to `origin main`; Foundation run `52932054203` passed all five jobs on 2026-12-31 (confirmed with `gh run watch --exit-status`; remote backend 654 unit, architecture and contract tests and 8 packaged integration tests with BUILD SUCCESS, remote documentation 0 errors with 138 documents, 1958 links, 13 diagrams and 458/458 tooling tests, remote frontend 174 tests across 23 files, remote security and migrations passed), recorded in the evidence matrix and current state. E1 and E3 validate this bounded socle only.

## 1. Purpose, source, scope and non-scope

Define the three communication semantics used by Authority Pro modules without introducing a universal service bus or business behavior. Locked principles derive from [MASTER-BLUEPRINT](../MASTER-BLUEPRINT.md), sections 2, 5, 6.1, 10, 24–26 and 29–30. Proposed mechanisms require owner approval under the [Core status convention](THUNDER-CORE.md).

Scope: in-process named application APIs, typed command/query contracts, versioned event facts and explicit transaction/error semantics. The first runnable socle may use direct typed application interfaces. A generic command bus or durable event engine is not a prerequisite merely because this document defines their contracts.

Non-scope: business commands, event sourcing, a broker deployment, remote RPC, distributed transactions, automatic dependency discovery by class name, reflective generic dispatch, or exposing module repositories through a query bus. Durable dispatch is gated by [Outbox, Inbox and Idempotency](OUTBOX-INBOX-IDEMPOTENCY.md).

## 2. Ownership and interaction model

| Message | Meaning | Owner / effect |
|---|---|---|
| Command | Request to perform an authorized change | Exactly one declared handler; may reject; commits owned state and critical audit atomically |
| Query | Request for an authorized view | Exactly one declared provider; no domain/configuration mutation or hidden event publication |
| Event | Versioned fact about a committed change | Publishing module owns schema; declared consumers may eventually react |

The provider owns semantics, DTOs and version compatibility. The runtime owns only the catalogue/dispatch metadata. Access evaluation belongs to the guarded application boundary. The audit module owns recording, not command execution. Each consumer owns its inbox/effect transaction.

Cross-module interaction uses explicitly named API exports from [Module Runtime](MODULE-RUNTIME.md). Contracts MUST NOT expose JPA entities, repositories, mutable internal objects or framework authentication/session classes. A registry declaration is not proof that a handler exists and does not grant authorization. Build-time validation must connect every provided command/query to one typed implementation and every required capability to a declared dependency.

Prefer direct typed calls for simple synchronous collaboration in the modular monolith. Do not add an extra dispatcher layer unless it provides approved validation, version routing or observability. Do not use events to enforce invariants that require a synchronous decision before commit. Critical audit is an in-transaction append, not a best-effort event listener.

## 3. Contract envelope and trust

The proposed logical envelope is a specification, not an implemented serializer:

| Element | Rule |
|---|---|
| Contract ID and version | Stable provider-owned name and explicit major-compatible schema; dispatch only known versions |
| Request/event ID | Server-controlled opaque identity, stable across retry where required |
| Correlation and causation IDs | Trace relationships; not permission or deduplication proof |
| Scope | Explicit control-plane or tenant; tenant context is verified by the server |
| Actor metadata | Derived from authenticated identity or approved service authority, never trusted from a body |
| Payload | Bounded allowlisted immutable schema; no credentials or arbitrary object/class serialization |
| Deadline / expected revision | Command/query admission and concurrency constraints where declared |
| Event aggregate identity / sequence | Required for streams that promise per-aggregate order |

HTTP clients may submit a scope selector, expected revision and, for supported commands, an idempotency key. They MUST NOT supply authoritative actor IDs, granted permissions or trusted execution scope. Adapters authenticate, validate CSRF for unsafe browser requests, resolve membership, authorize the resource and construct internal context before calling a handler.

An event's actor is historical attribution, not authority to impersonate that user later. A consumer must obtain its own current approved tenant-scoped execution authorization; a deserialized event cannot establish database privileges.

## 4. Concrete technical example: tenant settings

These are proposed contracts, not routes, business features or executable code:

| Contract | Input | Result / invariant |
|---|---|---|
| `platform.tenancy.settings.update`, command v1 | Authorized tenant, allowed typed setting changes, expected revision; optional idempotency key only once supported | New revision; applies only tenancy-owned permitted keys; critical audit joins the write transaction |
| `platform.tenancy.settings.get`, query v1 | Authorized tenant/company selector, allowed key set | Effective non-secret values, source scope and revision; no mutation |
| `platform.tenancy.settings.changed`, event v1 | Server-produced tenant/settings aggregate ID, committed revision, changed key names, event ID and sequence | Announces a fact; contains no settings values or session/PII copies |

The event is emitted only when durability is implemented and approved. Until then, the initial synchronous settings path MUST NOT claim durable publication or run a lossy event publisher as a substitute. Consumers read current authorized state through the owner API if needed, rather than importing the settings repository. An HTTP response from a successful command describes committed source state, not completion by asynchronous consumers.

```mermaid
flowchart LR
    R[Authenticated request] --> V[Validate scope permission and schema]
    V --> Q{Contract type}
    Q -->|Query| READ[Owner read API under tenant transaction]
    Q -->|Command| TX[Owner write transaction]
    TX --> S[Protected setting change]
    TX --> A[Critical audit append]
    TX --> D[Durable intent only after durability gate]
    S --> C[Commit together]
    A --> C
    D --> C
    C --> RESP[Return committed revision]
    C --> ASYNC[Later authorized at-least-once consumers]
```

The durable-intent branch is a future dependency, not a requirement to implement two durability systems or to defer critical audit outside the transaction.

## 5. Dispatch, transactions and compatibility

Commands validate shape and authorization before mutation, then recheck revision/critical authorization as required inside the transaction. A transaction must carry verified tenant/user context on its actual database connection. Absent scope fails closed. Nested owner APIs must not silently switch tenant or open unguarded autonomous transactions.

Queries use read-only application semantics, bounded pagination and allowlisted filters/sorts. They must not perform hidden writes such as changing user preferences or publishing domain events. Security-attempt telemetry is a separate controlled path, not query semantics. Views assembled from several modules use their published read APIs and document snapshot/consistency limitations; no cross-module repository joins.

Each public contract has a documented compatibility policy. Additive fields are allowed only when consumers demonstrably tolerate them; tightening required fields, changing meaning or exposing new data is not automatically backward-compatible. Unknown commands/versions are rejected; unknown durable event versions are parked for review rather than deserialized into arbitrary classes. Provider removal/deprecation needs dependent impact analysis and an approved migration window, not a promised universal current-and-previous-version guarantee.

## 6. Failure and security behavior

| Condition | Required behavior |
|---|---|
| Invalid payload or unsupported version | Reject with safe stable code and correlation ID |
| Unauthenticated, missing tenant or insufficient permission | Deny; do not probe alternate tenants or fall back to platform scope |
| Expected revision stale | Conflict; no partial write or success audit |
| Same idempotency key with different request | Conflict once idempotency is supported; never treat as successful replay |
| Handler/dependency/audit failure | Roll back protected transaction; no partial success response |
| Request timeout | Outcome may be unknown; resolve using operation identity, not blind retry of unsafe commands |
| Consumer failure after producer commit | Keep producer success; retry/park durable delivery according to its own contract |

Proposed HTTP mapping is 400 for invalid input, 401 for missing/expired authentication, a consistent non-enumerating 403/404 policy for denied resources, 409 for revision/key conflicts, 429 for admission limits and 503 for unavailable dependencies. Exact mapping belongs in approved OpenAPI schemas. Stack traces, SQL messages, internal class names and secrets are never response payloads.

Retry only operations whose contract supports it. Do not retry an entire non-idempotent command merely because a socket closed. Bound payload sizes, execution deadlines and query limits; enforce backend permissions even for internal trusted callers. RLS is mandatory defense in depth, not permission evaluation.

## 7. Observability, tests and acceptance

Metrics: per-contract/version latency, success/rejection/failure counts, revision conflicts and bounded timeout rates. Events additionally expose publish lag, consumer lag and retries as defined by the durability contract. Use bounded contract names as labels; no actor/tenant IDs or payloads in metrics. Restricted traces carry opaque operation/correlation identifiers and safe scope references.

Required future tests:

- Contract-schema and named-export tests reject unsupported versions, undeclared providers and entity/repository leakage.
- A tenant settings command commits state and audit together; stale revisions and audit faults leave no changes.
- Two-tenant and same-tenant company tests reject forged scope/actor metadata and absent membership.
- Queries cannot invoke write repositories or create events; pagination/filter limits are enforced.
- Timeout/retry tests prove declared idempotency semantics, not accidental duplicate mutation.
- Event commit/rollback, duplicate delivery and unknown-version behavior pass only after the durability engine is implemented.

Acceptance requires owner-approved command/query schemas, permission bindings, transaction boundaries, error mapping and version policy. The minimal runnable socle may accept direct typed APIs without a generic dispatcher; durable events must remain explicitly NOT IMPLEMENTED until their gate passes.

## Related contracts and gates

- [Thunder Core](THUNDER-CORE.md)
- [Module Runtime](MODULE-RUNTIME.md)
- [Outbox, Inbox and Idempotency](OUTBOX-INBOX-IDEMPOTENCY.md)
- [Configuration Engine](CONFIGURATION-ENGINE.md)
- [Identity and Access](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md)
- [Audit Engine](../04-PLATFORM-ENGINES/AUDIT-ENGINE.md)

D-02 settled on 2026-12-31 the direct typed API model, the runtime-owned catalogue metadata, the absence of an event consumer and the deferred command idempotency rollout. Contract naming and versioning follow stable lowercase identifiers with an explicit positive version as implemented by the bounded socle; the build-time shape test bounds representative records at 16 components per record (constant `ContractRules.MAX_PAYLOAD_COMPONENTS`) and nesting depth 4, without a runtime serializer, and future provider contracts must be covered by the same test; deadlines remain unimplemented; and any asynchronous consumer authority remains open. Durable events remain NOT IMPLEMENTED and this document selects no durable publication implementation.
