# Level C — extensibility contract design (design only)

**Decision status:** DESIGN BASELINE PREPARED 2026-12-17 (owner-delegated,
design only) — opened after the Level B exit record (`00-LEVEL-B-DESIGN-OVERVIEW.md`
§3, §5). The owner-delegated instruction of 2026-12-17 asked for the next batch
of recommended design steps to be decided without blocking; it authorizes no
code and no execution, and the Level C implementation entry remains a separate
owner decision.
**Delivery status:** DESIGN DOCUMENT ONLY. No descriptor family, registration
code, resolver, lifecycle engine, compatibility checker, UI contribution
loader, trust verification, package validator, endpoint, storage, migration or
runtime loading exists.
**Status:** `À CONCEVOIR` for every contract below; nothing in this document is
`EXISTANT` or `DOCUMENTÉ` beyond this design text.
**Authority:** ADR-0029, ADR-0030, ADR-0032, ADR-0034, blueprint §23,
extension contract register §11.

## 1. Scope and binding invariants

Level B was recorded as exited at design level only on 2026-12-17
(`00-LEVEL-B-DESIGN-OVERVIEW.md` §3). Blueprint §23 names the Level C exit
evidence as: *governed descriptors, capability registration, dependency
resolution, lifecycle plan, version compatibility, UI contribution, trust
boundary, technical package validation*. This document turns those eight items
into design contracts, one section each (§3–§9 and §2 for governed
descriptors), so that a future Level C implementation has an approved design
baseline to work from. It implements nothing.

Binding invariants (unchanged by this document, identical to the Level B
package):

1. Manifest `0.1.0`: exact eleven fields, exact three-part versions, unknown
   fields rejected, fixtures untouched.
2. Five closed platform Modulith roots and the single approved edge
   `access -> audit::attempt-admission`; named exports only (ADR-0014).
3. Permission, tenancy, audit, session and RLS rules unchanged; Access remains
   the single authorization authority; Audit remains the single critical-audit
   owner.
4. One durable mechanism rule (ADR-0006 unresolved); no second log.
5. No hot-loaded code (ADR-0008) and no script or DSL execution (ADR-0009).
6. Main database stays at V1 (ADR-0015, closure decision D4 option A).
7. The thirteen Phase 2 contract minimums are reused, never redefined.
8. A catalogue, registry, tuple, lifecycle or package entry never grants a
   permission, entitlement, installation, activation or execution right.
9. Status vocabulary: `EXISTANT`, `DOCUMENTÉ`, `À CONCEVOIR`, `FUTUR`, plus the
   qualifier `UNKNOWN — REQUIRES VERIFICATION`; no new status is introduced.

Every contract below follows the same shape: purpose, inputs and facts, rules,
failure behaviour (fail closed, reusing the twelve-code vocabulary of
`03-REGISTRY-READ-MODEL.md` §4), what it never does, and status.

## 2. Governed descriptors

**Purpose.** Every machine-readable declaration the platform accepts stays a
static, build-time governed descriptor under a closed schema owned by the
platform.

- **Families reused, not redefined:** the frozen module manifest schema
  `0.1.0`; the catalogue record dialect `authority-catalogue-record` `0.1.0`
  (design baseline approved 2026-12-17); the UI contribution descriptor and
  the technical package descriptor defined here as design shapes only.
- **Build-time only:** descriptors are compiled and packaged with the artefact
  that carries them and scanned from the classpath at startup (the same
  controlled pattern as the L06 compiled module descriptors and the 03 §6.4
  assembler placement). No upload, no runtime authoring, no hot loading, no
  remote fetch.
- **Closed schema:** closed root and nested field sets, closed enums, exact
  three-part versions, identifier pattern and budget of `01` §4, 64 KiB cap
  for catalogue records; unknown fields and unknown families reject the whole
  descriptor; no partial acceptance.
- **Single validation reference:** `tools/catalogue-record-validator.mjs`
  (test-only, Level C 2026-12-17) remains the reference for the catalogue
  record; a runtime validator is not authorized by this document.
- **Ownership:** the provider owns its descriptor content; the platform owns
  the schema. Neither side edits the other; a descriptor never changes the
  schema it is validated against.
- **Never:** execute, instantiate a class, open a route, load code, grant a
  permission, entitlement or activation.
- **Status:** `À CONCEVOIR` (design prepared 2026-12-17).

## 3. Capability registration

**Purpose.** Register a validated capability declaration into the single
registry projection without ever turning registration into a grant.

- **States:** `declared -> validated -> registered`. A transition requires the
  previous state; validation is never skipped; registration never precedes
  validation.
- **Single writer:** Runtime is the only registry writer (ADR-0029); no
  provider, module or caller writes the registry directly.
- **Uniqueness:** one provider per capability ID. A duplicate declaration is
  refused with `CAPABILITY_AMBIGUOUS`; conflicting owners are refused with
  `OWNERSHIP_CONFLICT`; no silent winner and no last-writer-wins.
- **Result envelope:** `accepted` with the registered entry reference, or
  `rejected` with one or more codes of the `03` §4 vocabulary. The envelope
  never carries a grant, token, entitlement, feature flag or permission.
- **Registered is not implemented:** `implemented handler` needs separate
  binding evidence (provider metadata only, `03` §6.4); registration never
  proves a handler exists.
- **Form:** in-memory projection, startup scan only (`03` §6.1, §6.3, §6.4).
  No registration HTTP endpoint, no runtime unregister or swap in the design
  baseline.
- **Never:** authorize, entitle, activate, install or execute a capability.
- **Status:** `À CONCEVOIR` (design prepared 2026-12-17).

## 4. Dependency resolution

**Purpose.** Describe how declared dependencies are checked and ordered
deterministically without executing anything.

- **Policy:** `exact-only` on exact three-part versions (`04` §2, §5); no
  ranges, no wildcards, no "latest compatible".
- **Graph rules:** direction one-way; no self-dependency
  (`SELF_DEPENDENCY`); no cycles (`DEPENDENCY_CYCLE`, acyclic graph required);
  unique provider per capability (`CAPABILITY_AMBIGUOUS`); a missing required
  dependency or version is `DEPENDENCY_UNSATISFIED`; an incompatible tuple is
  `CONTRACT_INCOMPATIBLE` (`04` §3, §4.1).
- **Determinism:** the same validated input set always yields the same
  ordering and the same diagnostic list; output is a topological ordering plus
  diagnostics, never a permission or activation.
- **Optional dependencies** degrade explicitly when absent, never fail
  silently; **incompatibilities** are declared facts, never solver
  instructions.
- **No live solver:** resolution is described as a future read-model query
  behaviour only; the graph rules stay `À CONCEVOIR` at runtime.
- **Status:** `À CONCEVOIR` (design prepared 2026-12-17).

## 5. Lifecycle plan

**Purpose.** Govern the metadata life cycle of a registered component with a
closed state set and guarded transitions that never touch data or execution.

- **States:** the nine metadata lifecycle states of `01` §9 — `Draft`,
  `Validated`, `Approved`, `Available`, `Enabled`, `Disabled`, `Deprecated`,
  `Retired`, `Archived` — no new state is introduced. A lifecycle state is
  metadata only; it never means authorized, entitled or executable.
- **Plan record (design shape):** `componentId`, `fromState`, `toState`,
  `guardRefs[]` (what must hold before the transition), `evidenceRefs[]`,
  `ownerApprovalRef`, `plannedAt`. A transition is valid only when every guard
  holds; otherwise it is refused with the matching `03` §4 code
  (`DEPENDENCY_UNSATISFIED`, `CONTRACT_INCOMPATIBLE`, `AUTHORIZATION_DENIED`
  for an operator action Access refused, and so on).
- **Deprecation:** follows `04` §4.2 — at least 180 days and at least one
  minor release of the providing module, whichever ends later; removal only at
  the next major contract version and only with a migration-plan record.
- **Data:** `Disabled` hides a component without deleting its data; `Retired`
  and `Archived` never reverse shared forward-only migrations; no transition
  deletes data as a side effect and none reopens the main database.
- **Never:** install, activate, enable a runtime path, execute or delete data.
- **Status:** `À CONCEVOIR` (design prepared 2026-12-17).

## 6. Version compatibility

**Purpose.** Apply the six compatibility states to recorded tuples only.

- **Axes:** the independent axes of `04` §2 stay independent; one never
  implies another.
- **Tuple records:** format and evidence location of `04` §4.1; one immutable
  record per combination of axes; conflicting records for the same
  combination fail closed with `CONTRACT_INCOMPATIBLE`.
- **States:** `compatible`, `compatible with warnings`, `requires migration`,
  `incompatible`, `deprecated`, `unsupported` (`04` §4).
- **Absence:** an untested tuple is not compatible; no implicit resolution to
  the latest version.
- **Evaluation:** a deterministic query over recorded tuples, computed at
  query time and never cached as a grant.
- **Status:** `À CONCEVOIR` (design prepared 2026-12-17).

## 7. UI contribution

**Purpose.** Let a provider declare which user-interface contribution it
offers, within its declared permissions, as inert metadata.

- **Descriptor (design shape):** contribution identifier, contribution kind
  (closed enum, to be fixed before implementation), declaring capability ID,
  `requiredPermissions[]`, tenant scope, and a reference to the build-time
  artefact that renders it. No executable payload, no inline script, no DSL,
  no remote code URL, no class name, no credential.
- **Permission rule:** every `requiredPermissions` entry must be declared by
  the providing capability; an undeclared permission rejects the descriptor
  (`PERMISSION_UNDECLARED`) and declaring it never grants it. A UI
  contribution never widens permissions or data ownership (conformance tests 4
  and 12).
- **Data rule:** a UI contribution owns no data; data ownership stays with the
  capability and its declared resources.
- **Loading rule:** contributions are consulted at build time; the platform
  does not load code dynamically at runtime (ADR-0008) and metadata never
  activates a route on its own.
- **Failure:** unknown field, unknown contribution kind, undeclared permission
  or prohibited content rejects the whole descriptor.
- **Status:** `À CONCEVOIR` (design prepared 2026-12-17; descriptor schema not
  yet fixed).

## 8. Trust boundary

**Purpose.** State who may be trusted to declare what, and keep every trust
decision outside the declarations themselves.

- **Trust levels:** platform first-party (trusted by the platform release
  process); approved module package (declared, validated, owner-approved, with
  recorded provenance); third-party packages are not admitted — that belongs
  to a later level and is explicitly out of scope here.
- **No self-grant:** no descriptor, catalogue record, registry entry, tuple or
  package grants trust to itself; provenance is established by the platform
  release process (build, signature and artefact references recorded in
  release evidence) and by recorded owner approval, both outside the record.
- **Fail closed:** unverified or missing provenance means untrusted — the
  package is not registered, not activated and not executed.
- **No secrets:** descriptors never contain secrets, credentials, tokens or
  keys (structural prohibition, `01` §9 rule 10); no credential or key action
  follows from this contract.
- **No grant:** trust in provenance never replaces a permission, entitlement,
  activation or Access decision.
- **Status:** `À CONCEVOIR` (design prepared 2026-12-17).

## 9. Technical package validation

**Purpose.** Define what a future build-time validation of a technical package
checks, and what a successful validation does not mean.

- **Scope of a package:** the build artefact carrying a module — frozen
  manifest `0.1.0`, catalogue records of dialect `0.1.0`, dependency graph
  declarations, compatibility tuple references, UI contribution descriptors,
  provenance reference.
- **Checks:** manifest schema; catalogue record rules of `01` §9; identifier
  pattern and budget; exact versions; dependency graph rules (self-dependency,
  cycles, duplicates); declared permissions; prohibited content (no script, no
  DSL, no hot-loaded class name, no secret); size caps; provenance presence.
- **Package record (design shape):** `packageId`, `moduleVersion`,
  `manifestRef`, `catalogueRecordRefs[]`, `dependencyRefs[]`,
  `compatibilityTupleRefs[]`, `uiContributionRefs[]`, `provenanceRef`,
  `validationOutcome`, `validatedAt`; the outcome is `PASS` or `REJECT` with a
  code list.
- **Meaning of PASS:** structurally valid and consistent metadata only — never
  installed, activated, authorized, entitled or executable.
- **Where:** build and CI validation and the controlled startup scan only; no
  package upload endpoint, no marketplace installer (Level H, out of scope).
- **Status:** `À CONCEVOIR` (design prepared 2026-12-17).

## 10. Level C exit criteria mapping

| Blueprint §23 Level C exit item | Contract section | Status on 2026-12-17 |
|---|---|---|
| Governed descriptors | §2 | DESIGN PREPARED (design only) — `À CONCEVOIR`, no code |
| Capability registration | §3 | DESIGN PREPARED (design only) — `À CONCEVOIR`, no code |
| Dependency resolution | §4 | DESIGN PREPARED (design only) — `À CONCEVOIR`, no code |
| Lifecycle plan | §5 | DESIGN PREPARED (design only) — `À CONCEVOIR`, no code |
| Version compatibility | §6 | DESIGN PREPARED (design only) — `À CONCEVOIR`, no code |
| UI contribution | §7 | DESIGN PREPARED (design only) — `À CONCEVOIR`, no code |
| Trust boundary | §8 | DESIGN PREPARED (design only) — `À CONCEVOIR`, no code |
| Technical package validation | §9 | DESIGN PREPARED (design only) — `À CONCEVOIR`, no code |

Level C is **designed, not started**: no exit evidence exists in code and
Level C is not exited.

## 11. Open items before any Level C implementation

| Item | Status / owner action needed |
|---|---|
| Explicit owner go naming the Level C implementation scope (which contract first) | NOT GIVEN — separate decision |
| ADR for the Level C contracts before any implementation | NOT WRITTEN — expected as ADR-0035 or later |
| Placement and form of a runtime validator for catalogue records (03 §6.4 startup-scan pattern is the precedent) | NOT DECIDED — separate design decision |
| Provenance and signature mechanism for the trust boundary | NOT DECIDED — no key infrastructure action authorized |
| UI contribution descriptor schema (closed kind enum) | NOT FIXED — design before implementation |
| Compatibility tuple and migration-plan records as files or tooling | NOT DECIDED — formats fixed in `04` §4.1–§4.2, no schema file exists |

## 12. What this document does not authorize

No code, schema file, runtime validator, descriptor loader, registry writer,
resolver, lifecycle engine, compatibility checker, UI contribution loader,
trust verification, package validator, endpoint, storage, migration, container,
database, backup, drill, CI or deployment action. Manifest `0.1.0`, the five
roots, permissions, audit, tenancy and RLS are unchanged. The main database
stays at V1 (D4 option A); H09 stays formally re-scoped (D1 option B);
Standard/PITR stays inactive (D3 option A); real-volume acceptance stays
withheld (D2 option A). The test-only Level C tooling of 2026-12-17 under
`tools/` is not extended, imported or authorized for runtime use by this
document.

## Related documents

- `docs/17-LEVEL-B-CONTRACTS/00-LEVEL-B-DESIGN-OVERVIEW.md`
- `docs/17-LEVEL-B-CONTRACTS/01-CATALOGUE-RECORD-DIALECT.md`
- `docs/17-LEVEL-B-CONTRACTS/02-UNIVERSAL-CAPABILITY-CONTRACT.md`
- `docs/17-LEVEL-B-CONTRACTS/03-REGISTRY-READ-MODEL.md`
- `docs/17-LEVEL-B-CONTRACTS/04-DEPENDENCY-AND-COMPATIBILITY-RULES.md`
- `docs/17-LEVEL-B-CONTRACTS/05-INERT-FIXTURES.md`
- `docs/16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md` §23
- `docs/16-GLOBAL-PLATFORM-BLUEPRINT/EXTENSION-CONTRACT-REGISTER.md` §11
- `docs/adr/ADR-0029-registry-consolidation.md`
- `docs/adr/ADR-0030-catalogue-ucc-separation.md`
- `docs/adr/ADR-0032-entitlement-license-flag-permission.md`
- `docs/adr/ADR-0034-business-module-composition-root.md`
