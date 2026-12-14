# ADR-0034 — Business-module composition root and manifest dialect

**Decision status:** APPROVED 2026-12-14 — the owner selected option A, in two
steps: the root direction is decided now, the dialect is written at Level G.  
**Capability status:** NOT IMPLEMENTED — no business root, business module, schema or
seed exists.  
**Proposal date:** 2026-12-14.  
**Proposal owner:** Architecture governance maintainers.  
**Decision authority:** Project owner (N1 architecture, approved 2026-12-14 with
explicit confirmation for the module graph).  
**Governance level:** N1.  
**Source principles:** [Global blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md) §11 and §20;
[ownership and dependency matrix](../16-GLOBAL-PLATFORM-BLUEPRINT/PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md) §6.2 and §10;
[Platform Constitution](../00-GOVERNANCE/PLATFORM-CONSTITUTION.md).  
**Related decisions:** [ADR-0002](ADR-0002-modular-monolith.md) (closed roots),
[ADR-0014](ADR-0014-named-module-exports.md) (named exports),
[ADR-0025](ADR-0025-bounded-attempt-admission.md) (single platform edge),
[ADR-0029](ADR-0029-registry-consolidation.md) and
[ADR-0030](ADR-0030-catalogue-ucc-separation.md) (catalogue dialect).  
**Dependencies:** Foundation 9.5 closure (Level A) before any business code; the
catalogue record dialect before a business module descriptor; the first module scope
approved separately.  
**Approval evidence:** Owner selected option A in the working session on 2026-12-14
(explicit confirmation of ADR-0030–ADR-0034 as a set).

## 1. Context and problem

The blueprint names 52 business modules outside Thunder Core. The repository has
five closed platform roots and exactly one approved inter-root edge
(`access -> audit::attempt-admission`). There is no business composition root
and no manifest kind for business modules: the frozen schema accepts only
`kind: platform-module`. The owner must decide where future business modules
live and how they are declared, without opening the platform roots, creating a
sixth uncontrolled root, or smuggling business work into `0.1.0`.

## 2. Scope, non-scope and ownership

In scope: the existence and direction of a dedicated business composition root;
its dependency direction; the rule that business modules consume published
platform capabilities and never the reverse; the declaration dialect decision,
in two steps; the architecture-test consequences.

Out of scope: approving any of the 52 modules; choosing the first module;
writing code, schema, migration, seed or API; UI; marketplace. The first module
requires its own 25-field specification, catalogue record, contracts,
permissions, data ownership and acceptance.

Owners after approval: each business module owns its domain rules and data;
Runtime owns module identity, validation and lifecycle; Access owns permissions;
Audit owns audit records; Tenancy owns tenant context; the composition root
only wires approved modules and holds no business rule.

## 3. Options and trade-offs

### Option A — Dedicated business root outside the five platform roots; new dialect at Level G (recommended)

A separate Modulith root (for example `modules`) that depends only on published
platform named exports; platform code never depends on it. Business module
descriptors use a new, additive manifest version (0.2.0) with
`kind: business-module`, decided and written only when the first module is
authorized. `0.1.0` stays frozen.

Benefits: preserves closed platform roots and the single-edge rule; keeps
business code clearly outside Thunder Core; allows a precise architecture test
that forbids reverse edges. Costs: a new root needs explicit architecture-test
changes and owner confirmation; two manifest dialects coexist until the
platform schema is re-versioned.

### Option B — Reuse manifest `0.1.0` with `kind: platform-module` for business modules

Benefits: no new dialect. Costs: conflates platform and business identity;
falsifies the trace; blocks separate trust, lifecycle and ownership rules for
business modules. Rejected as a target.

### Option C — Defer both decisions

Benefits: nothing changes today. Costs: the first business module stays
blocked without a criterion; the pressure to improvise a root grows.

## 4. Proposed decision and reasons

Adopt **Option A**, in two steps:

1. **Root now:** a single business composition root, separate from the five
   platform roots, may be introduced only after Foundation 9.5 closure and an
   explicit owner go, with architecture tests asserting: platform roots remain
   closed; no `platform.* -> modules.*` edge; business modules depend only on
   published platform capabilities; no cycles; no cross-module table access.
2. **Dialect at Level G:** a new additive manifest version (0.2.0) with
   `kind: business-module` is written only when the first module is approved,
   with schema, valid and invalid fixtures and tests updated together.
   Manifest `0.1.0` keeps its exact eleven fields and is never reinterpreted.
3. A business module never receives a private platform edge, a second
   authorization path, a shared table or a direct read of another module's
   schema. Cross-module communication uses published commands, queries, events
   or capability interfaces with exact versions.
4. The composition root contains wiring only. It is not a module, owns no
   business rule, exposes no capability and holds no data.
5. The first module is approved separately with its 25-field specification,
   catalogue record, ownership, contracts, permissions, data ownership and
   tests. This ADR authorizes none of that.

Measurable disqualifiers: a sixth root that platform code imports; any
`platform.* -> modules.*` edge; business logic in the composition root; a
business module bypassing Access, Audit or RLS; manifest `0.1.0` edited in
place.

## 5. Interfaces, contracts and data impact

Business modules consume platform named exports only. Each module owns its
schema and migrations; no cross-owner join. The catalogue record (ADR-0030)
carries discovery metadata; the manifest carries installation identity. The
composition root wires modules and reads no business data. No migration is
defined here; any business schema is a later, separately approved decision.

## 6. Security and privacy review

Threats: business code reaching platform internals; a second authorization or
audit path; cross-tenant joins; RLS bypass from a privileged wiring path.
Controls: direction tests and boundary rules; Access decision per protected
action; Audit append per sensitive write; RLS per module schema; tenant-local
transaction context; no owner backdoor; no global bypass. This ADR grants no
data access and approves no module.

## 7. Failure, recovery and operational consequences

A miswired edge fails architecture verification before runtime. Module failure
degrades that module's capabilities, not authorization. Each module's migrations
are forward-only and its restore follows the approved backup path. No
destructive rollback. The composition root has no state to recover.

## 8. Observability

Per-module health and readiness through platform contracts; failures
distinguishable from empty results. No business payloads or tenant data in
logs or metric labels; bounded cardinality.

## 9. Tests, acceptance criteria and evidence

Not executed — capability NOT IMPLEMENTED. Required before Level G code:
architecture tests (no reverse edge, no cycles, closed platform roots); contract
tests for the 0.2.0 dialect with valid and invalid fixtures; RLS tests on the
real runtime role; permission and audit tests on the first module. Results
recorded before any status claim.

## 10. Migration, rollout and reversal

No migration now. The root and the first module are introduced behind a
disabled flag after Level A closure. Reversal removes the root and wiring with
no data impact, because nothing is created before approval. Manifest `0.1.0`
remains untouched in every case.

## 11. Decision and approval record

- **Decision date:** 2026-12-14.
- **Approver:** Project owner (session instruction "Option A partout").
- **Scope approved:** option A — one business composition root outside the five
  platform roots; a new additive dialect 0.2.0 decided at Level G. Introducing
  the root still requires Foundation 9.5 closure and an explicit owner go.
- **Open items:** root name and package; architecture-rule update; 0.2.0 dialect
  content; first module choice and scope.
- **Not authorized by this record:** any implementation, schema, migration,
  seed, deployment or business module.

## Related documents

- [Global blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md)
- [Platform ownership and dependency matrix](../16-GLOBAL-PLATFORM-BLUEPRINT/PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md)
- [ADR-0002 — Modular monolith](ADR-0002-modular-monolith.md)
- [ADR-0014 — Named exports](ADR-0014-named-module-exports.md)
- [ADR-0029 — Registry consolidation](ADR-0029-registry-consolidation.md)
- [ADR-0030 — Catalogue and UCC dialect](ADR-0030-catalogue-ucc-separation.md)
- [Module Runtime](../03-CORE/MODULE-RUNTIME.md)
- [Platform Constitution](../00-GOVERNANCE/PLATFORM-CONSTITUTION.md)
