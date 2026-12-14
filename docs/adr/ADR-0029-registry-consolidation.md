# ADR-0029 — Single registry authority: one read model with logical views

**Decision status:** APPROVED 2026-12-14 — the owner selected option A.  
**Capability status:** NOT IMPLEMENTED — this ADR records a decision, not a built
registry. No catalogue schema, availability service or registry code exists.  
**Proposal date:** 2026-12-14.  
**Proposal owner:** Architecture governance maintainers.  
**Decision authority:** Project owner (N1 architecture, owner-confirmed).  
**Governance level:** N1.  
**Source principles:** [Global blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md) §8 (registry
architecture) and §6.3 (seven registry states);
[ownership and dependency matrix](../16-GLOBAL-PLATFORM-BLUEPRINT/PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md) §3, §4.1 and §9;
[Architecture Governance](../00-GOVERNANCE/ARCHITECTURE-GOVERNANCE.md);
[Platform Constitution](../00-GOVERNANCE/PLATFORM-CONSTITUTION.md).  
**Related decisions:** [ADR-0002](ADR-0002-modular-monolith.md) (closed roots),
[ADR-0014](ADR-0014-named-module-exports.md) (named exports),
[ADR-0025](ADR-0025-bounded-attempt-admission.md) (single approved edge). This ADR
creates no new module edge and does not decide the durable-publication mechanism.  
**Dependencies:** Delivered static Runtime catalogue and manifest `0.1.0` (L06);
Phase 2 [contract catalogue](../15-FOUNDATION-9.5/phase-2/02-CONTRACT-CATALOGUE.md);
Access permission catalogue (L05). The separate catalogue-record dialect is
decided by the proposed ADR-0030 and is not a prerequisite of this boundary.  
**Approval evidence:** Owner selected "0029:A" in the working session on
2026-12-14 — one physical read model assembled by Runtime, with logical views.

## 1. Context and problem

The global blueprint names seven logical registries: Module, Capability,
Contract, Policy, Connector, UI and Agent/Tool. The repository has exactly one
static technical catalogue: the compiled descriptors and inventory delivered by
L06 against the frozen eleven-field manifest `0.1.0`. There is no capability
availability service, no connector registry, no UI extension registry and no
tool registry.

The target catalogue therefore creates a structural risk before any code is
written: six additional stores could each claim the same fact, several
components could validate the same descriptor, and a registry entry could be
mistaken for a permission, an entitlement or an installation right. The
foundation forbids duplicate writers and a second contract or authorization
mechanism. The owner must decide the physical shape and the write authority
before any Level B/C work starts.

## 2. Scope, non-scope and ownership

In scope: the registry read model's architecture, the authoritative writer of
each fact, the seven-view model, the distinct registry states, fail-closed
behavior on duplicates and conflicts, and the rule that registration grants
nothing.

Out of scope: any implementation, schema, migration, endpoint, availability
service, UI surface, installation or activation path, policy language,
entitlement logic, business data, credentials and third-party packages. This
ADR does not authorize code.

Ownership after approval:

- Runtime assembles the read model from provider-owned declarations; it is the
  single assembler and the owner of module identity, descriptor validation and
  lifecycle readiness.
- Contract owners own schemas and exact versions; Runtime indexes compatible
  tuples; the OpenAPI document remains the external HTTP view.
- Access owns policy references and every authorization decision.
- Audit owns audit records; the read model never stores them.
- Integration owns connector definitions and credential references (future).
- The UI platform owns approved navigation and extension slots.
- The future AI Platform owns tool declarations and bindings.
- A read model assembled by Runtime is not a writer of any owner's fact.

## 3. Options and trade-offs

### Option A — One physical read model assembled by Runtime, logical views (selected)

Seven logical views over one assembled projection, each with one writer or one
provider-owned source. Benefits: one place where duplicates are detected;
no six-way synchronization; discovery stays a projection and never becomes an
authority. Costs: a precise assembler contract, freshness semantics and
conflict tests are required; Runtime's assembly code must remain free of
business logic.

### Option B — Separate registries, each with its own store, federated at read time

Benefits: apparent modularity and independent ownership per registry. Costs:
six stores to synchronize, six opportunities for divergent truth, and a
federation layer that itself becomes a seventh authority. The same fact would
have multiple writers, which the ownership rule forbids.

### Option C — Keep the static L06 catalogue until Level C

Benefits: zero new architecture today. Costs: no capability discovery,
availability or connector/tool declarations; Level B and C work blocks. It is
a valid deferral but not a target architecture.

## 4. Proposed decision and reasons

Adopt **Option A**, with these binding constraints:

1. One physical read model, assembled by Runtime from provider-owned
   declarations. It is never hand-authored and never stores facts it does not
   own.
2. Seven logical views — module, capability, contract, policy, connector, UI
   and tool — each with exactly one writer or provider-owned source.
3. No view stores business payloads, secrets, credentials, tokens or tenant
   data. No view is runtime-loadable as code.
4. A registry entry never grants a permission, an entitlement, an installation,
   an activation or an execution right.
5. Duplicate declarations, ambiguous providers and undeclared permissions fail
   closed; the read model never picks a winner silently.
6. The seven states — declared, validated, registered, implemented handler,
   authorized, entitled, currently executable — remain distinct. Availability
   requires all seven; discovery alone proves none of them.
7. Access remains the single authorization authority; Audit remains the single
   critical-audit owner; contract owners remain the single schema authority.
8. Physical consolidation does not create a Java edge between the five closed
   roots. The assembler uses existing named exports only
   ([ADR-0014](ADR-0014-named-module-exports.md)).

Measurable disqualifiers: a second writable copy of a fact; a registry that
executes capabilities or returns a grant; a registry that stores credentials or
business data; registration treated as authorization; a design that requires a
new cross-root Java edge or a change to manifest `0.1.0`.

## 5. Interfaces, contracts and data impact

The read model is a projection. Its input is a set of validated declarations
and provider references; its output is discovery metadata. No manifest field is
added or reinterpreted; `0.1.0` stays frozen. Exact contract versions are
required, with no ranges. Candidate availability failure codes
(`CAPABILITY_UNKNOWN`, `CAPABILITY_STALE`, `CAPABILITY_AMBIGUOUS`,
`CONTRACT_INCOMPATIBLE`, `DEPENDENCY_UNSATISFIED`, `OWNERSHIP_CONFLICT`,
`PERMISSION_UNDECLARED`, `IMPLEMENTATION_ABSENT`, `COMPONENT_UNHEALTHY`,
`TENANT_CONTEXT_MISSING`, `ENTITLEMENT_MISSING`) are recorded as a proposal in
the [extension contract register](../16-GLOBAL-PLATFORM-BLUEPRINT/EXTENSION-CONTRACT-REGISTER.md) §8.1;
none exists in code. Any HTTP surface is a separate, later decision.

## 6. Security and privacy review

The primary abuse cases are shadowing (a duplicate declaration overriding a
legitimate provider), privilege confusion (treating discovery as a grant) and
exfiltration (storing payloads, secrets or tenant data in a catalogued fact).
Controls: fail closed on duplicates and conflicts; no execution authority in
the read model; no credentials or payloads; tenant scoping for any
tenant-visible projection; authorization always recomputed by Access; no
RLS bypass and no platform owner access to tenant data. A registry entry is not
a permission grant and this ADR does not grant any access.

## 7. Failure, recovery and operational consequences

A missing, stale, ambiguous, incompatible or unhealthy input never yields
"available" or "executable". The read model is rebuilt from provider sources,
so recovery is a rebuild, not a restore of an owned store. A degraded read
model must not degrade authorization: Access remains authoritative even when
discovery is unavailable. No data-loss surface is introduced because the model
owns no data.

## 8. Observability

Required signals: view freshness, duplicate declarations, ownership conflicts,
undeclared-permission rejections and assembly failures, distinguished from an
empty but healthy result. Logs never contain payloads, secrets, credentials or
tenant data. Label cardinality stays bounded; no user, tenant or correlation
identifier is used as a metric label.

## 9. Tests, acceptance criteria and evidence

Not executed — capability NOT IMPLEMENTED. Required before any Level C code:
architecture tests proving there is no second writer and no new cross-root edge;
contract tests rejecting duplicate declarations, ambiguous providers and
undeclared permissions; availability tests proving stale, ambiguous and
unhealthy inputs never report available; authorization tests proving a granted
entitlement or flag never bypasses Access; and a test proving the read model
cannot activate a runtime path. Each test must be recorded with its result
before any status claim.

## 10. Migration, rollout and reversal

No migration, schema or runtime change in this decision. Future work is
additive and behind a disabled flag, after Foundation 9.5 closure and an
explicit owner go. Manifest `0.1.0` and the L06 static catalogue are unchanged.
If this option is later reversed, the static catalogue remains the baseline and
no data is rewritten; the decision is documentation-only and reversible without
data impact.

## 11. Decision and approval record

- **Decision date:** 2026-12-14.
- **Approver:** Project owner (session instruction "0029:A").
- **Scope approved:** one physical read model assembled by Runtime with seven
  logical views; no new store per registry; registration grants nothing;
  Access, Audit and contract ownership unchanged.
- **Open items:** the catalogue-record dialect (proposed ADR-0030); the
  availability query contract; the physical storage choice, which is a Level B
  design detail within this boundary.
- **Not authorized by this record:** any implementation, schema, migration,
  endpoint, deployment or change to manifest `0.1.0`; any new module edge; any
  grant of permission, entitlement or installation right.

## Related documents

- [Global blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md)
- [Global capability status matrix](../16-GLOBAL-PLATFORM-BLUEPRINT/GLOBAL-CAPABILITY-STATUS-MATRIX.md)
- [Platform ownership and dependency matrix](../16-GLOBAL-PLATFORM-BLUEPRINT/PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md)
- [Extension contract register](../16-GLOBAL-PLATFORM-BLUEPRINT/EXTENSION-CONTRACT-REGISTER.md)
- [Module Runtime](../03-CORE/MODULE-RUNTIME.md)
- [Phase 2 contract catalogue](../15-FOUNDATION-9.5/phase-2/02-CONTRACT-CATALOGUE.md)
- [Architecture Governance](../00-GOVERNANCE/ARCHITECTURE-GOVERNANCE.md)
