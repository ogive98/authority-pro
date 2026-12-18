# Registry read model — approved design baseline

**Decision status:** DESIGN BASELINE APPROVED (design only) 2026-12-17 —
detailed within the boundary approved by
[ADR-0029](../adr/ADR-0029-registry-consolidation.md) (approved 2026-12-14,
option A: one physical read model assembled by Runtime, seven logical views).
The design is approved as baseline only; owner design decisions were recorded
on 2026-12-17 for physical storage, availability query contract, freshness
signal source, assembler placement and availability composition boundary
(§6.1–§6.5), plus the `AUTHORIZATION_DENIED` vocabulary code (§4).
No code is authorized.  
**Delivery status:** DESIGN DOCUMENT ONLY. No projection, storage, assembler,
endpoint, availability service or registry code exists. The read model is never
written to by any runtime path today.  
**Authority:** [ADR-0029](../adr/ADR-0029-registry-consolidation.md),
[ADR-0030](../adr/ADR-0030-catalogue-ucc-separation.md),
[ADR-0032](../adr/ADR-0032-entitlement-license-flag-permission.md).

## 1. One read model, seven logical views

The registry is a **single projection assembled by Runtime** from
provider-owned declarations; it owns no fact and is never hand-authored
(ADR-0029 §4 constraint 1 and 2). It answers discovery and availability
questions and nothing else. It is not an installation descriptor, not an
authorization source, not an entitlement and not a loader.

| # | Logical view | Provider-owned source | Proposed primary reader | Facts it does not own |
|---|---|---|---|---|
| 1 | Module | Validated manifests `0.1.0` and lifecycle records | UI inventory, operators | Lifecycle transitions (Lifecycle contract) |
| 2 | Capability | Provider declarations (catalogue records + UCC facts) | UI, COMMANDER, AI tools | Handler implementation (provider code) |
| 3 | Contract | Contract owners' exact schema versions | Providers, consumers | External HTTP view (OpenAPI) |
| 4 | Policy | Access-owned policy and permission references | Consumers of decisions | Every authorization decision (Access) |
| 5 | Connector | Integration-owned definitions and credential references | COMMANDER, UI | Credentials themselves (never in a view) |
| 6 | UI | Approved UI contributions and extension slots | UI route registry | Route guards and visibility decisions |
| 7 | Tool | Provider-backed tool declarations (future AI Platform) | AI Gateway | Tool authorization (Access + AI Gateway) |

The seven views are logical projections over one physical assembly point; they
are **not** seven stores and create no Java edge between the five closed
Modulith roots. The assembler uses existing named exports only
([ADR-0014](../adr/ADR-0014-named-module-exports.md)).

## 2. Binding rules (ADR-0029 §4)

1. One physical read model, assembled by Runtime; never hand-authored; a view
   never writes a fact owned by another view.
2. Each view has exactly one writer or provider-owned source; the read model is
   not a writer of any owner's fact.
3. No view stores business payloads, secrets, credentials, tokens, tenant data
   or runtime-loadable code.
4. An entry never grants a permission, an entitlement, an installation, an
   activation or an execution right.
5. Duplicate declarations, ambiguous providers, conflicting owners and
   undeclared permissions fail closed; the read model never picks a winner
   silently.
6. The seven states of §3 remain distinct; discovery alone proves none of them.
7. Access remains the single authorization authority; Audit the single
   critical-audit owner; contract owners the single schema authority.
8. Physical consolidation adds no Java edge between the closed roots.

## 3. The seven distinct states (blueprint §6.3)

| # | State | Meaning | Who can establish it | Proved by a catalogue record? |
|---|---|---|---|---|
| 1 | `declared` | A provider declares the capability in a validated record | Provider declaration | At most this one |
| 2 | `validated` | The declaration passed the fail-closed validator | Validator | No |
| 3 | `registered` | Present in the assembled read model | Runtime assembler | No |
| 4 | `implemented handler` | A provider-owned handler exists and is bound | Provider implementation + binding evidence | No |
| 5 | `authorized` | Access allowed this caller, this action, this context | Access decision (recomputed) | No |
| 6 | `entitled` | Tenant plan includes the capability | Future Licensing/entitlement source | No |
| 7 | `currently executable` | All seven hold at this moment, component healthy, tenant context valid | Runtime availability evaluation | No |

A capability is **currently executable** only when all seven hold. A stale,
ambiguous, unhealthy, unauthorized, unentitled or unbound input never yields
"available" or "executable" (ADR-0029 §7).

## 4. Failure vocabulary (ADR-0029 §5, register §8.1)

Proposed codes for a future availability query. **None exists in code today.**
Every code must stay distinguishable from "authorized but not entitled" and
from "entitled but not authorized".

| Code | Meaning | Triggering input |
|---|---|---|
| `CAPABILITY_UNKNOWN` | No declaration for the ID | Missing record |
| `CAPABILITY_STALE` | Declaration exists but its evidence or version is stale | Stale evidence or version |
| `CAPABILITY_AMBIGUOUS` | More than one provider declares the same ID | Duplicate declaration |
| `CONTRACT_INCOMPATIBLE` | Required and provided versions are not compatible | Version tuple mismatch |
| `DEPENDENCY_UNSATISFIED` | A required capability or version is missing | Dependency graph |
| `OWNERSHIP_CONFLICT` | Two owners claim the same fact | Ownership matrix check |
| `PERMISSION_UNDECLARED` | A required permission is not declared | Security block |
| `IMPLEMENTATION_ABSENT` | Declared but no implemented handler | Missing binding evidence |
| `COMPONENT_UNHEALTHY` | Health or readiness failed | Health signal |
| `TENANT_CONTEXT_MISSING` | No valid tenant scope for a tenant capability | Tenant context |
| `ENTITLEMENT_MISSING` | Not included in the tenant plan | Entitlement source |
| `AUTHORIZATION_DENIED` | Access refused this caller, this action or this context | Access decision (recomputed) |

The codes are the failure vocabulary carried by the §6.2 output envelope
(`failure`, always present when `executable` is false). With the query contract
decided as an internal read-only port without HTTP surface, no HTTP status
mapping is introduced.

**Decision (design only) 2026-12-17, owner-delegated:** the gap observed in
Level C is closed by adding a twelfth code, `AUTHORIZATION_DENIED`, distinct
from `ENTITLEMENT_MISSING` (authorized but not entitled) and from
`PERMISSION_UNDECLARED` (permission not declared). On the test-only reference
evaluator of `tools/level-c-conformance.test.mjs`, an Access denial reports
state 4 `implemented handler` held, missing state `authorized`,
`executable: false` and `failure: AUTHORIZATION_DENIED`, while "authorized but
not entitled" stays `ENTITLEMENT_MISSING`. This extends the design vocabulary
only: no runtime code, endpoint or HTTP mapping exists, and the table keeps its
proposal status until a read model is implemented.

## 5. Freshness, conflicts and rebuild

- **Freshness:** a view's freshness is a property of its source. An entry whose
  declaration, evidence, version or health is stale is reported
  `CAPABILITY_STALE` (or `COMPONENT_UNHEALTHY`) and never as available.
  Freshness is evaluated at query time, not cached as a grant.
- **Conflicts:** duplicate declarations (`CAPABILITY_AMBIGUOUS`), conflicting
  owners (`OWNERSHIP_CONFLICT`) and undeclared permissions
  (`PERMISSION_UNDECLARED`) reject the affected entry; no winner is chosen.
  A conflict is reported as a failure, not hidden.
- **Rebuild, not restore:** the read model owns no data. Recovery is a rebuild
  from provider sources; there is no owned store to restore and no data-loss
  surface (ADR-0029 §7).
- **Degraded discovery never degrades authorization:** Access remains
  authoritative even when the read model is unavailable; an empty but healthy
  result is distinguishable from an assembly failure.

## 6. Design decisions and open items

The read-model design is approved as design baseline only. Five owner design
decisions were recorded on 2026-12-17 (design only): physical storage (§6.1),
availability query contract (§6.2), freshness signal source (§6.3),
assembler placement (§6.4, option A) and availability composition boundary
(§6.5). None of these decisions authorizes code, projection, storage, endpoint
or persistence.

### 6.1 Physical storage / assembly form — DECIDED (design only) 2026-12-17

The read model is an **in-memory projection only**, configured in Runtime and
assembled at startup from provider sources; no owned database table, no
persistence, no migration, no snapshot, no backup surface. Recovery is
rebuild, never restore (ADR-0029 §7; §5 above). No storage engine, cache or
file format is chosen. Any persistence would need its own approval.

### 6.2 Availability query contract — DECIDED (design only) 2026-12-17

An internal read-only query port owned by Runtime, with no HTTP surface,
endpoint, route or transport envelope decided (ADR-0029 §5).

- **Query kinds:** (a) resolve one capability by its symbolic ID;
  (b) list the entries of one logical view with state and failure code;
  (c) explain one capability — which of the seven states hold and which input
  fails. Every query is side-effect free and never triggers a state change.
- **Inputs:** view or target ID; caller context reference (tenant or
  organization identifier only — never credentials, tokens or payloads);
  optional as-of request for freshness reporting.
- **Output envelope:** `capabilityId` or entry reference; `view`;
  the highest state among the seven that currently holds; `executable`
  (boolean, true only when all seven hold); `failure` (one code of the §4
  vocabulary or null, always present when `executable` is false); `freshness`
  (source, evaluation time, stale flag); `entries` (metadata references only);
  `conflicts` (conflict list, never hidden). An empty healthy result and an
  assembly failure are distinguishable by the presence of a failure code.
- **Determinism and isolation:** availability is computed at query time,
  never cached as a grant; the response never grants a permission,
  entitlement, activation or handler binding. Access remains authoritative
  even if this port fails; the port returns metadata and states only, never
  secrets or tenant payloads.

### 6.3 Freshness signal source — DECIDED (design only) 2026-12-17

Startup scan only for the design baseline; change notification is
deferred until a transport or mechanism is separately authorized (ADR-0006
unresolved — no event bus, second log or polling scheduler is introduced).
Freshness is evaluated at query time; stale evidence is reported
`CAPABILITY_STALE` and never available.

### 6.4 Assembler placement — DECIDED (design only) 2026-12-17

**Owner decision (design only) 2026-12-17:** option A is selected — the
assembler lives inside the existing `runtime` root, adjacent to the L06
catalogue assembler, fed by compiled provider-owned declaration resources at
startup. No code, assembler, projection or endpoint is authorized by this
decision; the consequences below stay recorded and open. Amendment 2026-12-18:
under a separate explicit owner go, Level C slice 1 implemented option A for
registration only (startup scan, runtime validator, single-writer registration
projection in `runtime`; see
`docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` §12); no read
query port or endpoint exists.

**Proposal record (prepared and decided 2026-12-17 — authorizes no code).**
The proposal is grounded in the delivered architecture: the five roots
`com.authoritypro.platform.identity`, `tenancy`, `access`, `audit` and `runtime`
are all `CLOSED` with empty `allowedDependencies` except
`access -> audit::attempt-admission`; `audit.admission` (`attempt-admission`)
is the only named interface; the architecture tests enforce exactly five
roots, one edge and that single named export; Runtime already owns catalogue,
descriptor validation, readiness and lifecycle coordination and hosts the L06
assembly split (`runtime/application/ModuleCatalogueAssembler` and
`runtime/infrastructure/manifest/ClasspathModuleCatalogueLoader` over compiled
`authority-pro/modules/*.json` resources) without any cross-root edge.

| Option | Placement | Verdict |
|---|---|---|
| A | Inside the existing `runtime` root, adjacent to the L06 catalogue assembler: a pure projection/assembler in `runtime/application` and a startup scan of compiled provider-owned declaration resources in `runtime/infrastructure`, wired like `ModuleCatalogueConfiguration` | **Selected by the owner 2026-12-17 (design only)** |
| B | A new root or package outside the five roots | Rejected: a sixth root or unapproved package fails the immediate-roots architecture rule and contradicts the five closed roots (ADR-0002) |
| C | Each view fragment assembled in its provider root and merged by Runtime | Rejected: needs new named exports and new Runtime-to-provider edges, forbidden by ADR-0029 §4 constraint 8; no provider export is approved |
| D | Spring events, bean lookups or polling between roots | Rejected/deferred: §6.3 decided startup scan only; ADR-0006 is unresolved (no event bus) and dynamic bean or class resolution is forbidden by Module Runtime §2 |

**Option A in detail.** Runtime never imports provider code and providers never
import Runtime: the read model's inputs are provider-owned declaration
resources compiled onto the classpath (the same controlled build/classpath
pattern as the compiled module descriptors), validated fail-closed at startup
by the runtime-owned assembler together with the already validated manifests.
No root, edge, named export or manifest field changes; the architecture tests
stay as they are. Consequences that remain explicit and open: states owned
outside Runtime cannot be established by the assembler — `authorized` stays an
Access decision recomputed on the caller's request path (as Access's
authorization chain already guards Runtime's inventory endpoint today without
an edge), `entitled` belongs to a future entitlement owner (none exists), and
`implemented handler` binding evidence is provider metadata only. The §6.2
output envelope stays as designed and stays fail-closed: when an owner-owned
state is not established, the evaluation names it as missing and returns
`executable: false` rather than assuming a decision; `executable: true` cannot
be produced by the port alone while `authorized` or `entitled` lack an
owner-supplied input. How owner decisions reach an availability evaluation is
decided in §6.5 (owner-delegated, design only). The Access-denial vocabulary
gap noted in §4 is closed in §4 (design only).

### 6.5 Availability composition boundary — DECIDED (design only) 2026-12-17

**Owner decision (design only, owner-delegated) 2026-12-17:**

- The Runtime query port of §6.2 returns **projection facts only**: the states
  the projector can establish from compiled declarations, health and freshness
  signals (states 1–4, handler evidence, freshness, conflicts) and the list
  of owner-owned states that no input established.
- The port never establishes `authorized` or `entitled` itself and never
  returns `executable: true` on its own while those owner states have no
  owner-supplied input. Missing owner input fails closed with the matching
  code of §4: `AUTHORIZATION_DENIED` when Access did not authorize the
  caller, action or context; `ENTITLEMENT_MISSING` when no entitlement owner
  confirmed the tenant plan.
- **Currently executable** is composed only at the enforcement point that
  holds the caller's Access decision on the request path (the caller context
  of §6.2 carries the tenant or organization identifier only, never a
  credential, token or decision). Access applies its decision as it already
  guards Runtime's inventory endpoint today — from its own request path,
  without a Runtime-to-Access edge in either direction.
- No new root, manifest field, named export, credential, token cache, HTTP
  surface or cached grant is introduced. A cached or precomputed "executable"
  value is never returned as a grant.
- Entitlement stays a future owner (none exists); until such an owner supplies
  entitlement facts, every capability stays `ENTITLEMENT_MISSING` for the
  composition, never available.
- If a later design wants owner states delivered to Runtime through a
  mechanism (for example a named export or an approved event mechanism), that
  is a separate owner decision with its own architecture review — it does not
  follow from this boundary.

Consequence: the §6.2 envelope keeps `executable` and `failure`; the port
fills `executable: false` with the missing owner state named when owner input
is absent, and only the enforcement point that holds both the port answer and
the Access decision may treat a capability as currently executable.

## 7. Security review

| Abuse case | Control |
|---|---|
| Shadowing a legitimate provider | Unique declaration per ID; duplicates fail closed; no silent winner |
| Treating discovery as a grant | Read model returns metadata only; Access recomputes every decision |
| Storing secrets, credentials or tenant payloads in a view | Structural prohibition (rule 3); no such field in the dialect |
| Cross-view write / second writer | One writer or provider-owned source per view; rule 1 and 2 |
| Degraded discovery weakening authorization | Authorization never depends on the read model |
| Using a view to activate a runtime path | Read model is not runtime-loadable; no field selects a loader (§ rule 3) |

## 8. Status and evidence

Under the separate Level C owner go of 2026-12-17, the twelve conformance tests
of the extension contract register §11 were written in
`tools/level-c-conformance.test.mjs` and pass locally; tests 9–12 use a
test-only reference model of §3–§4 inside the test file, not an implementation
of this read model. Since Level C slice 1 (2026-12-18, separate explicit owner
go), a bounded registration projection exists inside the `runtime` root:
`CapabilityRegistryAssembler` (single writer) and
`ClasspathCapabilityRegistryLoader` produce the immutable in-memory
registration facts (registered capability entries, registered UI contributions
and bounded per-declaration results with states `DECLARED -> VALIDATED ->
REGISTERED`) from compiled catalogue records and frozen manifests. No
availability service, read query port (§6.2), dependency-resolution view,
lifecycle view, compatibility view, endpoint or storage exists at slice 1, and no
second writer or cross-root edge was added. On 2026-12-18 a slice 2 design
preparation (design only, NOT AUTHORIZED) was recorded in
`docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` §12 proposing to
extend the registered entry with bounded dependency and lifecycle metadata and
an internal read-only query port over registered entries. Later the same day,
under a separate explicit owner go naming slice 2, that slice was executed
inside the existing `runtime` root: `DependencyResolver` (read-only exact-only
resolution over registered entries), `LifecyclePlanEvaluator` (closed nine-state
transition table) and `CapabilityReadModel` (internal read-only query port
resolving, explaining and listing the seven logical views, wired as
`@Bean capabilityReadModel`); `executable` is always `false`, missing owner
inputs report `AUTHORIZATION_DENIED` and `ENTITLEMENT_MISSING`, undeclared
Contract/Policy/Connector/Tool views report `VIEW_SOURCE_UNDECLARED`, and no
HTTP surface, cache, persistence, availability service or grant exists. The
read-model-specific tests listed in ADR-0029 §9 remain `NOT WRITTEN` beyond the
slice 1 and slice 2 unit tests because no HTTP read surface exists. The read
model design is `À CONCEVOIR` beyond the bounded slices 1–2; nothing in this
document is implemented or accepted beyond the design-baseline approval, the
§6.1–§6.5 design decisions of 2026-12-17 and the bounded slice 1–2 execution
records of `docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` §12.
The §4 failure vocabulary is extended by `AUTHORIZATION_DENIED` and how
owner-established states reach an availability evaluation is decided in §6.5 —
both design only, owner-delegated on 2026-12-17; slice 2 adds the
read-model-execution codes `VIEW_SOURCE_UNDECLARED`, `REGISTRY_UNAVAILABLE` and
`TENANT_CONTEXT_MISSING` outside the original twelve (recorded in the Level C
contract design §12).

## Related documents

- [Level B design overview](00-LEVEL-B-DESIGN-OVERVIEW.md)
- [Catalogue record dialect](01-CATALOGUE-RECORD-DIALECT.md)
- [Universal Capability Contract](02-UNIVERSAL-CAPABILITY-CONTRACT.md)
- [Dependency and compatibility rules](04-DEPENDENCY-AND-COMPATIBILITY-RULES.md)
- [Inert fixtures](05-INERT-FIXTURES.md)
- [Global master blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md) §6.3, §8, §21
- [Extension contract register](../16-GLOBAL-PLATFORM-BLUEPRINT/EXTENSION-CONTRACT-REGISTER.md) §8, §8.1, §11
- [Platform ownership and dependency matrix](../16-GLOBAL-PLATFORM-BLUEPRINT/PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md)
- [ADR-0029 — Registry consolidation](../adr/ADR-0029-registry-consolidation.md)
- [ADR-0030 — Catalogue and UCC dialect](../adr/ADR-0030-catalogue-ucc-separation.md)
- [ADR-0032 — Entitlement, license, flag, permission](../adr/ADR-0032-entitlement-license-flag-permission.md)
- [ADR-0014 — Named module exports](../adr/ADR-0014-named-module-exports.md)
- [Module Runtime](../03-CORE/MODULE-RUNTIME.md)
