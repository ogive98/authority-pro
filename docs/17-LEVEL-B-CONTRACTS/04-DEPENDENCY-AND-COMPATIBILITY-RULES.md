# Dependency and compatibility rules — approved design baseline

**Decision status:** DESIGN BASELINE APPROVED (design only) 2026-12-17 —
prepared 2026-12-16 under
[ADR-0029](../adr/ADR-0029-registry-consolidation.md) and
[ADR-0030](../adr/ADR-0030-catalogue-ucc-separation.md). The approval covers
the design only and authorizes no code. Owner design decisions were recorded
on 2026-12-17 (design only): compatibility tuple record format (§4.1) and
deprecation window with migration-plan record (§4.2).  
**Delivery status:** DESIGN DOCUMENT PLUS TEST-ONLY VALIDATOR AND BOUNDED
RUNTIME RECORD CHECK AND READ-ONLY EVALUATION. No solver, schema, migration or
compatibility-tuple file exists. Record-level version syntax, self-dependency
and identifier budget are checked by the test-only validator and, since the
Level C slice 1 execution of 2026-12-18, by the fail-closed runtime
`CatalogueRecordValidator` inside the existing `runtime` root. Since the
bounded slice 2 execution of 2026-12-18, `DependencyResolver` evaluates
exact-only dependency resolution read-only over registered entries and
`LifecyclePlanEvaluator` evaluates lifecycle plans against a closed table; no
solver, activation, deletion or grant is involved. Since the bounded slice 3
execution of 2026-12-19, `CompatibilityEvaluator` evaluates recorded tuple
facts read-only and exactly, and `TechnicalPackageValidator` checks assembled
package facts; there is no tuple loader, no tuple file, no deprecation clock
and no live dependency resolution. The bounded slice 4 execution of
2026-12-19 adds pure provenance verification (`ProvenanceVerifier`) and
changes no dependency or compatibility rule. Deprecation windows and any migration-plan
record remain design-only and `À CONCEVOIR`.  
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
4. The compatibility tuple record format and where evidence lives are decided
   in §4.1 (design only).

### 4.1 Compatibility tuple record format — DECIDED (design only) 2026-12-17

**Decision (design only, owner-delegated) 2026-12-17:** a compatibility tuple
is recorded as one immutable design record with the fields below. The format
is a design contract only — no file, schema, validator or storage exists.
Since Level C slice 3 (2026-12-19, separate explicit owner go), the immutable
tuple fields are evaluated read-only and exactly by
`runtime.application.CompatibilityEvaluator` over caller-supplied facts; no
tuple file, loader, cache or seventh state exists.

| Field | Type / rule |
|---|---|
| `tupleVersion` | Exact three-part version of this record format; initial value `0.1.0` (proposal) |
| `capabilityId` | Catalogue identifier of the provided capability, exact as declared |
| `capabilityContractVersion` | Exact three-part version on the capability contract axis (§2) |
| `platformVersion` | Exact three-part platform version |
| `moduleVersion` | Exact three-part version of the providing module release (`releaseVersion`) |
| `manifestSchemaVersion` | Exact value of the frozen manifest schema the module declares (`0.1.0` today) |
| `catalogueDialectVersion` | Exact three-part dialect version of the declaration (`catalogueVersion`) |
| `dataSchemaVersion` | Optional exact reference to the forward-only migration set when the capability touches data; omitted when not applicable |
| `outcome` | One closed value of the six states of §4 (`compatible`, `compatible with warnings`, `requires migration`, `incompatible`, `deprecated`, `unsupported`) |
| `evidenceRefs` | Non-empty list of evidence references (concrete artefact or record identifiers, never secrets); required for `compatible`, `compatible with warnings`, `requires migration` and `deprecated` |
| `recordedAt` | Date the tuple was recorded |

Rules:

1. Exact versions only; ranges, wildcards or "latest" are rejected.
2. One tuple record per combination of the listed axes; two records for the
   same combination with different outcomes are a conflict and fail closed
   with `CONTRACT_INCOMPATIBLE`, never last-writer-wins.
3. Absence of a tuple record means untested, therefore not compatible (§4
   rule 1); it never defaults to `compatible`.
4. Where evidence lives: evidence stays in release evidence documents and
   commit-referenced artefacts outside the catalogue record and outside
   manifest `0.1.0`; the tuple record carries references only, never evidence
   content, secrets or tenant data.
5. A tuple record is a technical compatibility fact: it never grants a
   permission, entitlement, installation, activation or execution right and
   never changes a runtime path.

### 4.2 Deprecation window and migration-plan record — DECIDED (design only) 2026-12-17

**Decision (design only, owner-delegated) 2026-12-17:**

- **Deprecation window:** a deprecated capability contract version stays in
  the `deprecated` state for at least **180 days and at least one minor
  release of the providing module, whichever ends later**, counted from the
  deprecation declaration. During the window the version remains honoured for
  existing pinned consumers and new use is discouraged. Removal happens only
  at the next major contract version and only with a migration plan; it never
  alters manifest `0.1.0`.
- **Migration-plan record format:** a migration plan is one immutable design
  record with the fields below; it authorizes nothing by itself.

| Field | Type / rule |
|---|---|
| `planVersion` | Exact three-part version of this record format; initial value `0.1.0` (proposal) |
| `capabilityId` | Catalogue identifier of the capability |
| `fromVersion` | Exact three-part contract version being left |
| `toVersion` | Exact three-part contract version being adopted |
| `consumerActions[]` | Ordered list of declared actions a consumer must take before switching; empty only when the change is purely additive and the record states why |
| `dataSteps[]` | Ordered references to separately approved forward-only Flyway migrations (never inline SQL, never a down migration, never a destructive step without its own approval) |
| `verificationEvidenceRefs[]` | Non-empty list of references to the evidence proving the migrated state |
| `ownerApprovalRef` | Reference to the recorded owner approval of the plan |
| `deprecationDeclaredAt` | Date the deprecation was declared; the window starts here |
| `windowEndsAt` | Earliest date the window can end (at least 180 days after `deprecationDeclaredAt` and after at least one providing-module minor release); removal is allowed only after the later of the two |

Rules: changing a version pointer is not a migration (§4 rule 3); a migration
plan never deletes data as a side effect and never reopens the main database
(D4 option A); the plan is documentation until its own implementation is
separately authorized.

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

1. Compatibility tuple record format and where evidence lives (design only)
   were decided on 2026-12-17 (§4.1); no schema file, validator or storage
   exists.
2. No live dependency solver is designed, approved or authorized; resolution is
   described as a future read-model behaviour only.
3. Deprecation window (at least 180 days and at least one providing-module
   minor release, whichever ends later) and migration-plan record format were
   decided on 2026-12-17, design only (§4.2); no migration, removal or removal
   date is authorized.
4. The five-segment catalogue ID vs manifest `contractId` limit was measured
   on 2026-12-17 ([01](01-CATALOGUE-RECORD-DIALECT.md) §4.1) and owner design
   decisions were recorded the same day (design only): the catalogue pattern
   is tightened to forbid trailing and doubled hyphens, the variable-segment
   budget ≤ 115 is adopted, and the catalogue and manifest namespaces stay
   separate with no 1:1 mapping. Under the separate Level C go of 2026-12-17
   the test-only validator enforces the tightened pattern and budget
   (`INVALID_IDENTIFIER`), exact three-part versions (`INVALID_VERSION`),
   self-dependencies (`SELF_DEPENDENCY`) and capability dependency cycles
   (`DEPENDENCY_CYCLE`); since Level C slice 1 (2026-12-18) the runtime
   `CatalogueRecordValidator` enforces the record-level rules at startup and,
   since slice 2, `DependencyResolver` evaluates registered graphs read-only.
   No live solver or runtime migration enforcement exists, and the graph rules
   above stay `À CONCEVOIR` beyond the bounded slice 1–3 execution.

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
