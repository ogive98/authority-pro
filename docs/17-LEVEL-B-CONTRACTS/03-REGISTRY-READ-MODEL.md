# Registry read model — approved design baseline

**Decision status:** DESIGN BASELINE APPROVED (design only) 2026-12-17 —
detailed within the boundary approved by
[ADR-0029](../adr/ADR-0029-registry-consolidation.md) (approved 2026-12-14,
option A: one physical read model assembled by Runtime, seven logical views).
The design is approved as baseline only; owner design decisions were recorded
on 2026-12-17 for physical storage, availability query contract and freshness
signal source (§6.1–§6.3), while assembler placement (§6.4) remains open.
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

The codes are a proposal vocabulary; mapping a failure to an HTTP status or an
error body is part of the open availability query contract (§6) and is not
decided here.

Level C observation (2026-12-17): test 9 of the twelve conformance tests
reported in `05-INERT-FIXTURES.md` §5 exercises this vocabulary on a
test-only reference model and confirmed that the table has no code for an
Access denial ("entitled but not authorized"): the reference evaluation reports
state 4 `implemented handler` held, `executable: false`, missing state
`authorized` and `failure: null`, while "authorized but not entitled" is
`ENTITLEMENT_MISSING`. No code was invented; whether a distinct code is added
to the vocabulary stays an owner decision.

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

The read-model design is approved as design baseline only. Three owner design
decisions were recorded on 2026-12-17 (design only): physical storage (§6.1),
availability query contract (§6.2) and freshness signal source (§6.3).
Assembler placement (§6.4) remains open. None of these decisions authorizes
code, projection, storage, endpoint or persistence.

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

### 6.4 Assembler placement — OPEN

Where Runtime's assembler lives inside the closed roots without adding an edge
remains a Level C design question; no placement is decided here.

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

No assembler, projection, availability service, endpoint or registry code
exists. Under the separate Level C owner go of 2026-12-17, the twelve
conformance tests of the extension contract register §11 were written in
`tools/level-c-conformance.test.mjs` and pass locally; tests 9–12 use a
test-only reference model of §3–§4 inside the test file, not an implementation
of this read model. The read-model-specific tests listed in ADR-0029 §9 (no
second writer, no new cross-root edge, runtime availability, the read model
cannot activate a runtime path) remain `NOT WRITTEN` because no read model
exists. The read model design is `À CONCEVOIR`; nothing in this document is
implemented or accepted beyond the design-baseline approval and the §6.1–§6.3
design decisions of 2026-12-17, which authorize no code, projection, storage or
endpoint. Assembler placement (§6.4) remains open.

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
