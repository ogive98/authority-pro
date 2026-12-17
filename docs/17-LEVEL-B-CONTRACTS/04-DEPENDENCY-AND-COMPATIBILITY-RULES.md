# Dependency and compatibility rules — approved design baseline

**Decision status:** DESIGN BASELINE APPROVED (design only) 2026-12-17 —
prepared 2026-12-16 under
[ADR-0029](../adr/ADR-0029-registry-consolidation.md) and
[ADR-0030](../adr/ADR-0030-catalogue-ucc-separation.md). The approval covers
the design only and authorizes no code.  
**Delivery status:** DESIGN DOCUMENT ONLY. No solver, resolver, validator,
schema, migration or runtime check exists.  
**Status:** `À CONCEVOIR` for every rule below.

## 1. Scope

These rules fix how versions on independent axes are declared, compared and
resolved for the future catalogue and read model. They restate blueprint §21
and register §9.2 as catalogue-record constraints and grant nothing. No live
dependency resolution is implemented or authorized.

## 2. Independent version axes

Each axis is versioned independently; one never implies another
(blueprint §21).

| Axis | Carrier | Syntax | Governed by |
|---|---|---|---|
| Module version | Manifest `releaseVersion` | Exact three-part `MAJOR.MINOR.PATCH` | Frozen manifest `0.1.0` |
| Capability contract version | Catalogue `contractVersion`; manifest capability entries | Exact three-part | Contract owner |
| Catalogue dialect version | Record `catalogueVersion` | Exact three-part | [01](01-CATALOGUE-RECORD-DIALECT.md) §2 |
| Manifest schema version | Manifest `schemaVersion` (`0.1.0`) | Frozen | L06 baseline; untouched |
| Platform version | Platform release | Exact three-part | Platform release process |
| Data schema version | Flyway migrations | Forward-only ordered set | Database governance (ADR-0015) |
| External API version | `/api/v1` | Major segment | OpenAPI as external HTTP view |

Rules:

1. Exact three-part versions only: no ranges, no prereleases, no build
   metadata, no floating specifiers in any declaration.
2. A version on one axis never substitutes for another; a module release does
   not bump a capability contract version and vice versa.
3. Any future range or dialect negotiation is a separately approved contract,
   not an implicit extension of `0.1.0` (blueprint §21).

## 3. Dependency graph rules (register §9.2)

| Rule | Consequence when violated |
|---|---|
| Exact versions only | Declaration rejected |
| No cycles | Validation error; activation blocked |
| No self-dependency | Validation error |
| Unique provider per capability | Duplicate declaration blocked (`CAPABILITY_AMBIGUOUS`) |
| Direction one-way | Reverse edge rejected |
| Optional dependencies declared | Missing optional degrades explicitly, never fails silently |
| Incompatibility declared | Explicit conflict (`CONTRACT_INCOMPATIBLE`) |
| No cross-module table access | Data only through published contracts |

Additional structural rules inherited from the foundation:

- Closed Modulith roots and named exports only (ADR-0014); dependency
  declarations never imply a new Java edge.
- Business modules depend only on published platform capabilities; the business
  composition root wires, it never adds business logic (ADR-0034).
- Declared dependencies are metadata: a satisfied dependency never authorizes,
  entitles or activates anything (ADR-0029).

## 4. Compatibility states (blueprint §21)

| State | Meaning |
|---|---|
| `compatible` | The exact tuple is declared and tested |
| `compatible with warnings` | Usable with a recorded, non-blocking limit |
| `requires migration` | Usable only after a declared migration plan executes |
| `incompatible` | Tuple rejected |
| `deprecated` | Still honoured during the deprecation window; new use discouraged |
| `unsupported` | Not honoured |

Rules:

1. **An untested tuple is not compatible by default.** No implicit "latest
   compatible" resolution exists.
2. A breaking change requires a new major version, a deprecation window and a
   migration plan; it never alters manifest `0.1.0`.
3. Published workflows and applications keep pinned capability versions;
   changing a version pointer is **not** a migration.
4. The compatibility tuple record format (which tuple was tested, by which
   evidence) is an open design item and not defined here.

## 5. Resolution policy in the catalogue record

- `extensions.dependency.resolutionPolicy` accepts `exact-only` (proposed
  value, [01](01-CATALOGUE-RECORD-DIALECT.md) §8.1). No other policy exists.
- `requiredCapabilities[]`, `optionalCapabilities[]`, `requiredModules[]` and
  `platformVersions[]` each carry `{id, version}` with exact versions.
- `incompatibilities[]` and `constraints[]` declare explicit conflicts and
  limits; they are facts, not solver instructions.
- Nominal provider: the read model reports `DEPENDENCY_UNSATISFIED` when a
  required dependency or version is missing and `CONTRACT_INCOMPATIBLE` when a
  tuple is not compatible ([03](03-REGISTRY-READ-MODEL.md) §4).

## 6. Data and migration consequences

- Database changes remain forward-only Flyway migrations with
  expand-and-contract, a tested restore path and owner review (blueprint §21).
- A disabled component does not delete its data; an uninstalled component does
  not reverse shared migrations.
- The main database stays at V1 under the recorded closure decision D4 option
  A ([ADR-0015](../adr/ADR-0015-main-database-level.md)); nothing in this
  document reopens it.

## 7. Open items

1. Compatibility tuple record format and where evidence lives (Level C design).
2. No live dependency solver is designed, approved or authorized; resolution is
   described as a future read-model behaviour only.
3. Deprecation window length and migration-plan format are undecided.
4. The five-segment catalogue ID vs manifest `contractId` limit was measured
   on 2026-12-17 ([01](01-CATALOGUE-RECORD-DIALECT.md) §4.1) and owner design
   decisions were recorded the same day (design only): the catalogue pattern
   is tightened to forbid trailing and doubled hyphens, the variable-segment
   budget ≤ 115 is adopted, and the catalogue and manifest namespaces stay
   separate with no 1:1 mapping. Under the separate Level C go of 2026-12-17
   the test-only validator enforces the tightened pattern and budget
   (`INVALID_IDENTIFIER`), exact three-part versions (`INVALID_VERSION`),
   self-dependencies (`SELF_DEPENDENCY`) and capability dependency cycles
   (`DEPENDENCY_CYCLE`); no runtime validator or solver exists and the graph
   rules above stay `À CONCEVOIR` at runtime.

## Related documents

- [Level B design overview](00-LEVEL-B-DESIGN-OVERVIEW.md)
- [Catalogue record dialect](01-CATALOGUE-RECORD-DIALECT.md)
- [Universal Capability Contract](02-UNIVERSAL-CAPABILITY-CONTRACT.md)
- [Registry read model](03-REGISTRY-READ-MODEL.md)
- [Inert fixtures](05-INERT-FIXTURES.md)
- [Global master blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md) §20, §21
- [Extension contract register](../16-GLOBAL-PLATFORM-BLUEPRINT/EXTENSION-CONTRACT-REGISTER.md) §9.2
- [Versioning and Compatibility](../00-GOVERNANCE/VERSIONING-AND-COMPATIBILITY.md)
- [Module manifest schema](../14-TEMPLATES/MODULE-MANIFEST.schema.json)
- [ADR-0015 — Main database level](../adr/ADR-0015-main-database-level.md)
- [ADR-0029 — Registry consolidation](../adr/ADR-0029-registry-consolidation.md)
- [ADR-0030 — Catalogue and UCC dialect](../adr/ADR-0030-catalogue-ucc-separation.md)
- [ADR-0034 — Business module composition root](../adr/ADR-0034-business-module-composition-root.md)
