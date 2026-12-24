# Level C — extensibility contract design (design only)

**Decision status:** DESIGN BASELINE PREPARED 2026-12-17 (owner-delegated,
design only) — opened after the Level B exit record (`00-LEVEL-B-DESIGN-OVERVIEW.md`
§3, §5); recorded as accepted design baseline in `docs/adr/ADR-0035-level-c-extensibility-contracts.md`.
The owner-delegated instruction of 2026-12-17 asked for the next batch of
recommended design steps to be decided without blocking; it authorizes no
code and no execution, and the Level C implementation entry remains a separate
owner decision.
**Level C exit:** OWNER DECISION RECORDED 2026-12-22 — option A of
`docs/18-LEVEL-C-EXTENSIBILITY/01-LEVEL-C-EXIT-DECISION-BRIEF.md`: Level C is
recorded as exited at bounded-implementation level with the named limits of
that brief §3 (§10); no code, key, secret, ceremony, deployment, migration,
manifest change or CI change is authorized and Level D is not opened.
**Dated update 2026-12-24:** the owner accepted this bounded exit as
"C approved" for the blueprint §23 Level D entry condition (option A of
`docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md` §4); Level D is
open at entry gate only, the ten named limits above stay unchanged and nothing
else is authorized.
**Delivery status:** DESIGN DOCUMENT WITH EVERY SLICE OF THE §12 SKETCH
EXECUTED (0–4). Slice 0 of
§12 was executed on 2026-12-18 as test-only tooling under `tools/` (validators
and inert fixtures, never imported by application code). Slice 1 of §12 was
executed on 2026-12-18 under a separate explicit owner go inside the existing
`runtime` root: fail-closed runtime validator of catalogue records, startup
classpath scan and single-writer capability registration projection
(`CatalogueRecordValidator`, `CapabilityRegistry`, `CapabilityRegistryAssembler`,
`ClasspathCapabilityRegistryLoader`, `CapabilityRegistryConfiguration`). Slice 2
of §12 was executed on 2026-12-18 under a separate explicit owner go, still
inside the existing `runtime` root: read-only exact-only dependency evaluation
(`DependencyResolver`), closed-table lifecycle-plan evaluation
(`LifecyclePlanEvaluator`) and the internal read-only query port
(`CapabilityReadModel`, bean in `CapabilityRegistryConfiguration`). Slice 3
of §12 was executed on 2026-12-19 under a separate explicit owner go, still
inside the existing `runtime` root: read-only exact-only version compatibility
evaluation over caller-supplied tuple facts (`CompatibilityEvaluator`) and
pure technical package validation with bounded codes
(`TechnicalPackageValidator`, presence-only provenance). Slice 4
of §12 was executed on 2026-12-19 under a separate explicit owner go, still
inside the existing `runtime` root: pure read-only provenance verification
over caller-supplied facts (`ProvenanceVerifier`: detached Ed25519 signature
through the JDK over a derived domain-separated statement, caller-supplied
trust anchors, outcomes `VERIFIED`/`UNTRUSTED`), with no wiring. No trust
anchor, real key, signing tool, signed artefact, registration gate, UI route
loader, tuple loader, build or CI wiring, endpoint, storage, migration, schema
file, packaged catalogue record resource or grant exists: the trust boundary
is not enforced at registration and is enforced only by the owner-run release
verification gate outside the application runtime path (P1, §12). The slice 4
design preparation of 2026-12-19 in §12 is superseded by its execution record.
Ten post-sketch design preparations (P1–P10, design only, owner-delegated,
NOT AUTHORIZED) were recorded on 2026-12-19 in §12 for the subjects left open
by slice 4 decision 12 and by §10; they authorize no code, tool, key or
wiring. P8 was executed later on 2026-12-21 under a separate explicit owner go
naming it: a test-only contract test in the existing backend test phase
(`CompiledPackageContractTest`), with no production code, wiring, workflow
change or packaged resource. P9 was executed later on 2026-12-21 under its own
explicit owner go: the compatibility tuple loader inside the existing `runtime`
root (record validator, assembler, immutable registry, startup classpath scan,
bean and drift guard test), with no packaged tuple resource, schema file, HTTP
surface, cache, storage or grant. P10 was executed later on 2026-12-21 under
its own explicit owner go: the inert UI contribution projection without any
loader (the `uiContributions` field on the existing protected inventory
response and a closed compiled key-to-route table in the frontend), with no
manifest content change, route opening, schema file or authorization change.
P3 was executed later on 2026-12-21 under its own explicit owner go: the
offline release signing tool under `tools/` and its drift guard over public
verification vectors produced with discarded ephemeral keys, with no real
key, anchor, signature or signed artefact. P2 was executed later on
2026-12-21 under its own explicit owner go: one reviewed, git-tracked
platform anchor file outside every package and the offline read-only anchor
validator under `tools/` with its Node tests and Java drift guard, holding no
real anchor and no key ceremony. Later still on 2026-12-21, under one explicit
owner go chaining P1–P7, P4 (artefact digest observation and gate wiring), P5
(owner approval recording place), P1 (enforcement of `VERIFIED`, with the §8
amendment recorded in ADR-0035 §4) and P6 (rollback and downgrade detection
with bounded code `PROVENANCE_ROLLBACK`) were executed in that order as one
owner-run release verification gate outside the application runtime path, and
P7 (third-party packages) was reaffirmed as not admitted with nothing to
implement; see the P4, P5, P1, P6 and P7 execution records after the P2
record. No further preparation remains: the ten post-sketch preparations
P1–P10 are executed or reaffirmed; the exit decision brief of 2026-12-22
(`docs/18-LEVEL-C-EXTENSIBILITY/01-LEVEL-C-EXIT-DECISION-BRIEF.md`) records
the owner decision of the same day (option A: bounded-implementation exit with
the named limits of that brief §3).
**Status:** `À CONCEVOIR` for every contract below except the bounded slices 1,
2, 3 and 4 implementation of §2, §3 (registration and read-only query port),
§4, §5, §6 (read-only compatibility evaluation), §8 (pure provenance
verification, not enforced at registration and enforced only by the owner-run
release verification gate of §12), §9 (pure package validation) and the startup
validation and bounded inert projection of §7; nothing in this document is
`EXISTANT` or
`DOCUMENTÉ` beyond this design text. Level C exit is recorded on 2026-12-22 at
bounded-implementation level with the named limits of the exit decision brief
§3 (owner decision, option A; §10), and the eight contracts stay `À CONCEVOIR`
as full contracts.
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
  record. Since slice 1 (2026-12-18, separate explicit owner go) a fail-closed
  runtime port validates records at startup from
  `classpath*:authority-pro/catalogue-records/*.json`; no record resource is
  packaged yet, so the packaged scan yields an empty healthy registry, and
  startup is never partial.
- **Ownership:** the provider owns its descriptor content; the platform owns
  the schema. Neither side edits the other; a descriptor never changes the
  schema it is validated against.
- **Never:** execute, instantiate a class, open a route, load code, grant a
  permission, entitlement or activation.
- **Status:** `À CONCEVOIR` as full contract; **slice 1 executed 2026-12-18**
  (§12): runtime validator and startup scan inside the `runtime` root, bounded
  codes, no schema file, no packaged record resource, no validation HTTP
  surface.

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
- **Status:** `À CONCEVOIR` as full registry read model; **slices 1–2 executed
  2026-12-18** (§12): single writer `CapabilityRegistryAssembler` builds the
  immutable in-memory registration projection (`DECLARED -> VALIDATED ->
  REGISTERED`) at startup, rejects per declaration with bounded codes, and
  slice 2 adds the internal read-only query port `CapabilityReadModel` (resolve,
  explain, list views) over registered facts with `executable` always `false`;
  no HTTP surface, no cache and no grant.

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
- **No live solver:** resolution is described as a read-model query behaviour
  only; no live solver exists.
- **Status:** `À CONCEVOIR` as full contract; **slice 2 executed 2026-12-18**
  (§12): read-only `DependencyResolver` over registered entries — exact-only
  edges, required/optional/mismatch/ambiguity/incompatibility diagnostics,
  module checks, unresolved platform facts, deterministic Kahn ordering and
  cycle diagnostics; no solver, no activation, no grant.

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
- **Status:** `À CONCEVOIR` as full contract; **slice 2 executed 2026-12-18**
  (§12): read-only `LifecyclePlanEvaluator` over the nine metadata states — a
  closed transition table, guard/evidence/owner-approval/planned-date shape
  checks, agreement with the registered authoritative state, and metadata
  decision only; no state mutation, data deletion, migration reversal,
  activation or grant.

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
- **Status:** `À CONCEVOIR` as full contract; **slice 3 executed 2026-12-19**
  (§12): read-only exact-only `CompatibilityEvaluator` over caller-supplied
  tuple facts, six closed states, `COMPATIBILITY_UNTESTED` for absence and
  `CONTRACT_INCOMPATIBLE` for conflicting outcomes. Later on 2026-12-21, under
  the P9 owner go, a startup classpath tuple loader was added inside `runtime`
  (§12): no tuple resource is packaged, so the scan stays empty and every
  query stays `COMPATIBILITY_UNTESTED`; no cache, storage, grant or
  `CapabilityReadModel` compatibility view exists.

## 7. UI contribution

**Purpose.** Let a provider declare which user-interface contribution it
offers, within its declared permissions, as inert metadata. **Decided shape
(design only, 2026-12-17): no second descriptor family is invented — the UI
contribution contract reuses the entry shape already frozen in manifest
`0.1.0` (`ui.contributions[]`).**

- **Frozen entry shape:** `{ id, kind, routeKey, permission }`; all four
  fields required; unknown fields rejected by the frozen schema.
- **Closed kind enum:** `navigation` only today. No other kind is admitted;
  adding a kind would require a separate approved schema change, never a
  silent extension of `0.1.0`.
- **`routeKey`:** a symbolic key of a statically compiled Angular route — not
  a URL and not an executable expression; it never opens a dynamic route.
- **`permission`:** an existing declared permission ID; it must resolve to a
  declared permission, otherwise the descriptor is rejected
  (`PERMISSION_UNDECLARED`); declaring it never grants it. An unauthorized
  caller's entry is hidden by the UI route guard and never authorized; backend
  authorization is unchanged.
- **Data rule:** a UI contribution owns no data; data ownership stays with the
  capability and its declared data ownership rules.
- **View:** the UI view of the read model lists only approved contributions
  with their permission references; it is not a route registry and never loads
  code (ADR-0008).
- **Conformance:** a UI contribution never widens permissions or data
  ownership (conformance tests 4 and 12).
- **Status:** `À CONCEVOIR` as full UI contract; **slice 1 executed 2026-12-18**
  (§12): manifest `ui.contributions[]` entries are re-validated for shape
  (`navigation` only, symbolic `routeKey`, permission ID format), resolved
  against declared permissions (`PERMISSION_UNDECLARED` otherwise) and
  projected into the registration projection; no UI loader, no route opening
  and no authorization exists. **P10 executed 2026-12-21** (§12): registered
  contributions are projected as `uiContributions` (`id`, `kind`, `routeKey`,
  `permission`, `moduleId`) on the existing protected
  `GET /api/v1/platform/inventory` response — the API contract change named
  by the P10 go — and the Angular shell resolves them only through a closed
  compiled key-to-route table: an entry whose permission is absent is hidden,
  an unknown `routeKey` is ignored and reported and never becomes a route; no
  loader, no dynamic route and no authorization change exists; the full UI
  contract stays `À CONCEVOIR`.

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
- **Status:** `À CONCEVOIR` as full contract; **slice 4 executed 2026-12-19**
  (§12): pure `ProvenanceVerifier` over caller-supplied facts, returning
  `VERIFIED` or `UNTRUSTED` with bounded codes. Nothing above is changed and
  nothing is enforced: no trust anchor is shipped, no real key exists, the
  verifier is wired nowhere and the "not registered" rule of the fail-closed
  bullet is applied by no runtime path; `VERIFIED` never means safe,
  registered, installed, activated, authorized, entitled or executable.
  Later on 2026-12-21 the trust chain was completed as an owner-run release
  step: P2 anchor file (empty) and P3 offline signing tool; then P4, P5, P1
  and P6 under the chained owner go — the §8 words "not registered" are
  amended to "not admitted into a releasable artefact" for the single compiled
  deployable (ADR-0035 §4) and the enforcement point is the owner-run release
  verification gate outside the application runtime path (see §12). No startup
  registration gate exists, the anchor file, approvals and ledger stay outside
  the packaged artefact, and a gate admission never means safe, registered,
  installed, activated, authorized, entitled or executable.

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
  `validationOutcome`, `codeList[]`, `validatedAt`; the outcome is `PASS` or
  `REJECT`; a `PASS` carries an empty code list and a `REJECT` at least one
  uppercase code (`OUTCOME_CODE_CONFLICT`, `CODE_REQUIRED`).
- **Meaning of PASS:** structurally valid and consistent metadata only — never
  installed, activated, authorized, entitled or executable.
- **Ownership:** technical package management belongs to Runtime; commercial
  licensing belongs to the future Licensing owner (blueprint §16); a package
  never carries a commercial entitlement or bypasses lifecycle.
- **Where:** build and CI validation and the controlled startup scan only; no
  package upload endpoint, no marketplace installer (Level H, out of scope).
- **Status:** `À CONCEVOIR` as full contract; **slice 3 executed 2026-12-19**
  (§12): pure `TechnicalPackageValidator` over caller-supplied already-assembled
  package facts, returning `PASS`/`REJECT` with bounded codes; no build or CI
  wiring, no file or storage read, no installation, activation, entitlement or
  grant follows from a `PASS`. Later on 2026-12-21, under the P8 owner go, a test-only contract
  test (`CompiledPackageContractTest`) in the existing backend test phase
  runs the validator over facts assembled for the five compiled first-party
  modules and expects `REJECT` with `PROVENANCE_MISSING` alone; no package
  record file, packaged resource, workflow change or production code is added.

## 10. Level C exit criteria mapping

| Blueprint §23 Level C exit item | Contract section | Status on 2026-12-19 (baseline of 2026-12-17) |
|---|---|---|
| Governed descriptors | §2 | SLICE 1 BOUNDED IMPLEMENTATION 2026-12-18 — runtime validator and startup scan exist; no schema file, no packaged record resource; full contract `À CONCEVOIR` |
| Capability registration | §3 | SLICES 1–2 BOUNDED IMPLEMENTATION 2026-12-18 — single-writer registration projection (`DECLARED -> VALIDATED -> REGISTERED`) and internal read-only query port (`executable` always `false`); no endpoint, cache or grant; full read model `À CONCEVOIR` |
| Dependency resolution | §4 | SLICE 2 BOUNDED EVALUATION 2026-12-18 — read-only exact-only `DependencyResolver` over registered entries; no solver; full contract `À CONCEVOIR` |
| Lifecycle plan | §5 | SLICE 2 BOUNDED EVALUATION 2026-12-18 — read-only `LifecyclePlanEvaluator` with closed transition table; metadata only; full contract `À CONCEVOIR` |
| Version compatibility | §6 | SLICE 3 BOUNDED EVALUATION 2026-12-19 — read-only exact-only `CompatibilityEvaluator` over caller-supplied tuple facts; P9 startup classpath tuple loader executed 2026-12-21 (§12) with a Java record validator and drift guard, packaged scan empty; no packaged tuple resource, cache or grant; full contract `À CONCEVOIR` |
| UI contribution | §7 | SLICE 1 STARTUP VALIDATION 2026-12-18 — manifest entries validated and projected at registration; P10 INERT PROJECTION 2026-12-21 (§12) — registered contributions exposed through the existing protected inventory response field `uiContributions` and resolved only through a closed compiled key-to-route table in the frontend (entries hidden without permission, unknown keys ignored and reported); no UI loader or route opening; full contract `À CONCEVOIR` |
| Trust boundary | §8 | SLICE 4 BOUNDED VERIFICATION 2026-12-19 — pure read-only `ProvenanceVerifier` over caller-supplied facts (detached Ed25519 through the JDK, derived domain-separated statement, caller-supplied anchors); P3 offline release signing tool executed 2026-12-21 (§12) with public verification vectors checked by the Java verifier; P2 platform anchor file and offline anchor validator executed 2026-12-21 (§12) with the committed anchor file empty; P4, P5, P1 and P6 executed 2026-12-21 (§12) as one owner-run release verification gate (`com.authoritypro.release.ReleaseVerificationGate`) outside the application runtime path that observes the artefact digest from its bytes and admits a releasable artefact only on `VERIFIED` with no `PROVENANCE_ROLLBACK`, with §8 amended in ADR-0035 §4 ("not registered" read as "not admitted into a releasable artefact"); no real anchor, no real key, no signature, no startup wiring; full contract `À CONCEVOIR` |
| Technical package validation | §9 | SLICE 3 BOUNDED VALIDATOR 2026-12-19 — pure `TechnicalPackageValidator` returning `PASS`/`REJECT` with bounded codes; no build/CI wiring, no installation, activation or grant; P8 test-only compiled-manifest contract test executed 2026-12-21 (§12); full contract `À CONCEVOIR` |

**Level C exit record (owner decision 2026-12-22, option A of
`docs/18-LEVEL-C-EXTENSIBILITY/01-LEVEL-C-EXIT-DECISION-BRIEF.md`): Level C is
recorded as exited at bounded-implementation level with the named limits of the
exit decision brief §3.** The eight blueprint §23 exit items are met as dated
bounded implementations, offline tools and test-only validation: slice 0
(test-only tooling) and slices 1–2 (bounded descriptors/registration and
read-only dependency/lifecycle evaluation inside `runtime`) exist since
2026-12-18; slices 3 (read-only compatibility evaluation and technical package
validation logic inside `runtime`) and 4 (pure provenance verification logic
inside `runtime`) exist since 2026-12-19; the slice 1–4 audit repair was
executed on 2026-12-19; and the ten post-sketch preparations P1–P10 were
executed or reaffirmed on 2026-12-21 (P8 test-only compiled-manifest contract
test; P9 startup compatibility tuple loader with no packaged tuple resource;
P10 inert UI contribution projection with no loader and no route opening; P3
offline release signing tool with no real key, anchor, signature or signed
artefact; P2 platform anchor file deliberately empty with its offline validator
and no key ceremony; P4, P5, P1 and P6 owner-run release verification gate
`com.authoritypro.release.ReleaseVerificationGate` outside the application
runtime path, observing the artefact digest and admitting only a `VERIFIED`
statement with no rollback against the ledger, with owner approval records
under `release/approvals/`, and no startup registration gate; P7 third-party
packages reaffirmed not admitted). The named limits carried by the exit are
unchanged from the exit decision brief §3: trust enforcement at registration, a
wired trust anchor source with real material, a build/CI-wired package check
beyond the test-only P8 contract test, a packaged tuple or record resource, and
real keys, anchors, signatures and signed artefacts do not exist; the anchor
file, the approvals directory and the ledger are committed empty; the five
frozen manifests carry empty `ui.contributions`; validation is local only
(remote CI billing-blocked, run `50984626379`); nothing returns
`executable: true`; an admission never means safe, registered, installed,
activated, authorized, entitled or executable; the exit authorizes no code,
key, secret, ceremony, deployment, migration, manifest change, dependency,
workflow or CI change and does not open Level D by itself (blueprint §23 also
requires C approved and an ADR-0006 durable mechanism selection, which is
unresolved). The eight contracts stay `À CONCEVOIR` as full contracts.

## 11. Open items before any Level C implementation

| Item | Status / owner action needed |
|---|---|
| Explicit owner go naming the Level C implementation scope (which contract first) | **GIVEN 2026-12-18 FOR SLICES 0 (test-only tooling), 1 (bounded runtime descriptors and registration) AND 2 (bounded read-only dependency and lifecycle evaluation, §12); GIVEN 2026-12-19 FOR SLICE 3 (bounded read-only compatibility evaluation and pure package validation, §12) AND FOR SLICE 4 (bounded pure provenance verification with ephemeral in-memory test keys only, §12); GIVEN 2026-12-21 FOR P8 (test-only contract test), P9 (bounded runtime tuple loader), P10 (inert UI contribution projection without loader), P3 (offline release signing tool with public verification vectors) AND P2 (platform trust anchor file and offline anchor validator), each under its own explicit owner go, AND GIVEN 2026-12-21 IN ONE CHAINED OWNER GO FOR P4 (artefact digest observation and gate wiring), P5 (owner approval recording place), P1 (enforcement of `VERIFIED`, with the §8 amendment recorded in ADR-0035 §4), P6 (rollback and downgrade detection with bounded code `PROVENANCE_ROLLBACK`) AND P7 (third-party packages reaffirmed not admitted, nothing to implement), §12**; no further implementation scope is authorized. The Level C exit decision was recorded on 2026-12-22 (exit decision brief, option A: bounded-implementation exit with the named limits of that brief §3); it authorizes no code, key or ceremony and no further implementation scope |
| ADR for the Level C contracts before any implementation | **WRITTEN AND ACCEPTED (design only) 2026-12-17** — `docs/adr/ADR-0035-level-c-extensibility-contracts.md` |
| Placement and form of a runtime validator for catalogue records (03 §6.4 startup-scan pattern is the precedent) | **DECIDED AND EXECUTED 2026-12-18 (slice 1)** — `runtime.application.CatalogueRecordValidator` (fail-closed port of the reference rules), fed by `runtime.infrastructure.registry.ClasspathCapabilityRegistryLoader` scanning `classpath*:authority-pro/catalogue-records/*.json` and wired by `CapabilityRegistryConfiguration`; no schema file, no packaged record resource |
| Placement and form of the read-only availability query port (03 §6.2) | **DECIDED AND EXECUTED 2026-12-18 (slice 2)** — internal Java-level port `runtime.application.CapabilityReadModel` (resolve, explain, list views) wired as `@Bean capabilityReadModel` in `CapabilityRegistryConfiguration`; no HTTP endpoint, no cache, no grant |
| Placement and form of the slice 3 compatibility evaluator and technical package validator | **DECIDED AND EXECUTED 2026-12-19 (slice 3)** — pure `runtime.application.CompatibilityEvaluator` and `TechnicalPackageValidator`, caller-supplied immutable facts, no bean, no startup scan, no build/CI wiring, presence-only provenance |
| Provenance and signature mechanism for the trust boundary | **DECIDED AND EXECUTED 2026-12-19 (slice 4)** — pure `runtime.application.ProvenanceVerifier`: detached Ed25519 signature through the JDK over a derived, domain-separated canonical provenance statement, verified against caller-supplied trust anchors; no bean, no startup scan, no loader, no build/CI wiring, no anchor shipped and no key infrastructure action. Trust anchor source and custody, release signing procedure, artefact digest observation, owner approval recording place and enforcement at registration remain open: the release signing procedure P3 was executed on 2026-12-21 as an offline tool under `tools/` with public verification vectors produced with discarded ephemeral keys and no real key, anchor, signature or signed artefact (§12), and the trust anchor source and custody P2 was executed on 2026-12-21 as one reviewed, git-tracked platform anchor file outside every package (deliberately empty) with an offline read-only validator under `tools/` and a Java drift guard, with no real anchor and no key ceremony (§12); later still on 2026-12-21 under the chained owner go, artefact digest observation and gate wiring P4, the owner approval recording place P5, the enforcement of `VERIFIED` P1 (with the §8 amendment recorded in ADR-0035 §4) and rollback and downgrade detection P6 were executed as one owner-run release verification gate outside the application runtime path (§12), and P7 was reaffirmed as not admitted; no real anchor, key, signature or signed artefact exists |
| Post-sketch subjects: enforcement of `VERIFIED`, trust anchors, release signing, artefact digest observation, owner approval records, rollback detection, third-party packages, build-wired package validation, tuple loader, UI contribution loading | **DESIGN DIRECTIONS PREPARED 2026-12-19 (P1–P10, §12), owner-delegated, design only, then each executed or reaffirmed on 2026-12-21 under an explicit owner go naming it (the §8 amendment for P1 recorded in ADR-0035 §4)** — P8 executed 2026-12-21 as a test-only contract test, P9 executed 2026-12-21 as the bounded runtime tuple loader, P10 executed 2026-12-21 as the inert UI contribution projection without loader (inventory field `uiContributions` and closed compiled key-to-route table), P3 executed 2026-12-21 as the offline release signing tool under `tools/` with its public verification drift guard and P2 executed 2026-12-21 as the reviewed platform trust anchor file (`release/trust-anchors.json`, deliberately empty) with its offline anchor validator and Java drift guard, each under its own explicit owner go, and P4, P5, P1 and P6 executed 2026-12-21 under one chained owner go as the owner-run release verification gate (`com.authoritypro.release`, artefact digest observed from file bytes, git-tracked approval records under `release/approvals/`, admission only on `VERIFIED`, release ledger with `PROVENANCE_ROLLBACK`), with P7 reaffirmed not admitted and nothing to implement (§12); all ten preparations P1–P10 are executed or reaffirmed |
| UI contribution descriptor schema (closed kind enum) | **FIXED (design only) 2026-12-17** (§7): reuses the frozen manifest `ui.contributions[]` entry; kind `navigation` only; `routeKey` symbolic; `permission` declared |
| Compatibility tuple and migration-plan records as files or tooling | Test-only validators and inert fixtures under `tools/` executed 2026-12-18 (slice 0); formats fixed in `04` §4.1–§4.2, no schema file exists |

## 12. Level C implementation plan sketch (slices 0–2 executed 2026-12-18, slices 3–4 executed 2026-12-19)

Prepared 2026-12-17 as a written proposal, on the model of the Level B Level C
plan sketch that only became executable after a separate explicit owner go.
Slice 0 was executed on 2026-12-18 under an explicit owner go naming it; slice
1 was executed later on 2026-12-18 under a separate explicit owner go naming
it; slice 2 was executed later on 2026-12-18 under a separate explicit owner go
naming it. A slice 3 design preparation (design only, NOT AUTHORIZED) was
recorded on 2026-12-18 and slice 3 was executed on 2026-12-19 under a separate
explicit owner go naming it. A slice 4 design preparation (design only,
owner-delegated) was recorded on 2026-12-19 after the slice 3 execution, and
slice 4 was executed later on 2026-12-19 under a separate explicit owner go
naming it and its ephemeral in-memory test keys. Every slice of the sketch is
now executed; nothing beyond the execution records below is authorized. Ten
post-sketch design preparations (P1–P10, 2026-12-19) follow the slice 4
records; they are not slices of this sketch and authorize nothing. Under the
owner instruction of 2026-12-19 to audit everything and repair it, a minute
audit of the executed slices 1–4 followed; its bounded repair record closes
this section. Later on 2026-12-21, under a separate explicit owner go naming
P8 only, the P8 build-wired package validation contract test was executed
(see the P8 execution record inside the P1–P10 block); P1–P7, P9 and P10
remained recommended directions only and not authorized at that point. Later
still on 2026-12-21, under a separate explicit owner go naming P9 only, the P9
compatibility tuple loader was executed inside the existing `runtime` root
(see the P9 execution record after the P8 one); P1–P7 and P10 remained
recommended directions only and not authorized at that point. Later still on
2026-12-21, under a separate explicit owner go naming P10 only, the inert UI
contribution projection was executed without any loader (see the P10 execution
record after the P9 one); P1–P7 remained recommended directions only and not
authorized at that point. Later still on 2026-12-21, under a separate explicit
owner go naming P3 only, the offline release signing tool was executed under
`tools/` with its Node tests and a Java drift guard over public verification
vectors produced with discarded ephemeral keys (see the P3 execution record
after the P10 one); P1, P2 and P4–P7 remained recommended directions only and
not authorized at that point. Later still on 2026-12-21, under a separate
explicit owner go naming P2 only, the platform trust anchor file and its
offline read-only validator were executed with their Node tests and a Java
drift guard over public anchor fixtures, holding no real anchor and no key
ceremony (see the P2 execution record after the P3 one); P1 and P4–P7 remained
recommended directions only and not authorized at that point. Later still on
2026-12-21, under one explicit owner go chaining P1–P7, an owner-run release
verification gate outside the application runtime path was executed for P4,
P5, P1 (with its §8 amendment recorded in ADR-0035 §4) and P6 in that
dependency order, and P7 was reaffirmed not admitted with nothing to implement
(see the P4, P5, P1, P6 and P7 execution records after the P2 one). All ten
preparations P1–P10 are now executed or reaffirmed; Level C was still not
exited at that point and the eight contracts stay `À CONCEVOIR` as full
contracts. The owner decision of 2026-12-22 (option A of the exit decision
brief) then recorded Level C as exited at bounded-implementation level with
the named limits of the brief §3 (see the exit record in §10).

| Slice | Scope | Notes |
|---|---|---|
| 0 | Test-only inert fixtures and checks for the Level C records (tuple record, migration-plan record, lifecycle transition, UI contribution entry, package record) under `tools/` | **EXECUTED TEST-ONLY 2026-12-18** under explicit owner go — `tools/level-c-records-validator.mjs`, `tools/level-c-slice0-fixtures.mjs`, `tools/level-c-slice0.test.mjs`; never imported by application code |
| 1 | Governed descriptors and capability registration inside the existing `runtime` root: validate catalogue records and UI contributions at startup, single registry writer, `declared -> validated -> registered`, duplicates fail closed (`CAPABILITY_AMBIGUOUS`, `OWNERSHIP_CONFLICT`) | **EXECUTED 2026-12-18** under explicit owner go — runtime validator, startup classpath scan and single-writer registration projection inside `runtime`; no new root, edge, named export, manifest field, HTTP surface, packaged record resource or grant (execution record below) |
| 2 | Read-only dependency resolution and lifecycle-plan evaluation over registered entries: exact-only, DAG, deterministic diagnostics, nine metadata states | **EXECUTED 2026-12-18** under explicit owner go — read-only `DependencyResolver`, `LifecyclePlanEvaluator` and internal query port `CapabilityReadModel` inside `runtime`; no solver, no activation, no data deletion, no HTTP surface, no grant (execution record below) |
| 3 | Version compatibility over recorded tuples and technical package validation at build time (`PASS`/`REJECT` with codes) | **EXECUTED 2026-12-19** under explicit owner go — read-only `CompatibilityEvaluator` and pure `TechnicalPackageValidator` inside `runtime`; untested tuple not compatible; `PASS` is never install, activation or entitlement; no build/CI wiring yet (execution record below) |
| 4 | Trust boundary provenance and signature checks | **EXECUTED 2026-12-19** under explicit owner go — pure read-only `ProvenanceVerifier` inside `runtime` over caller-supplied facts; detached Ed25519 through the JDK; `VERIFIED` is never safe, registered, installed, activated or entitled; no wiring, no anchor shipped, no real key, not enforced at registration (execution record below) |

- **Slice 0 execution record (2026-12-18, explicit owner go):**
  `tools/level-c-records-validator.mjs` (import-free, Fail-closed, `{ ok, errors }`
  result, 64 KiB cap, prohibited-content scan, six validators and two format
  constants); `tools/level-c-slice0-fixtures.mjs` (35 frozen inert fixtures,
  data only); `tools/level-c-slice0.test.mjs` (13 tests, including the drift
  guard against the frozen manifest schema `uiContribution` entry and an
  application-code isolation scan). The tool suite passes 383/383 locally on
  2026-12-18 (370 + 13). Manifest `0.1.0` and its schema are untouched
  (SHA-256 `58229fe2fd3699ed3dc278da55305417041494614068b4b7954522b49c56fce7`),
  no runtime code, no schema file, no migration, no new dependency.
- **Slice 0 observations for later slices:** a migration plan always requires at
  least one consumer action (the formats of `04` §4.2 carry no purely additive
  justification field); the "at least one minor release of the providing
  module" part of the deprecation window (04 §4.2) is not checkable from
  `deprecationDeclaredAt` and `windowEndsAt` alone and stays an owner
  verification duty; `consumerActions[]` entries are prose (max 512
  characters) while every other reference field is a single token.
- **Slice 1 execution record (2026-12-18, explicit owner go):**
  `backend/src/main/java/com/authoritypro/platform/runtime/application/`:
  `CatalogueRecordValidator` (fail-closed port of the reference dialect: closed
  16-field envelope, 13 closed extension blocks, identifier pattern and segment
  budget, exact three-part versions, evidence and lifecycle agreement,
  mutation declaration rules, prohibited-content scan; bounded codes, record
  content never echoed), `CatalogueRecord` and `CatalogueRecordException`;
  `CapabilityRegistry` (immutable projection with `CapabilityEntry`,
  `UiContributionEntry`, `RegistrationResult`, `RegistrationState`,
  `DescriptorFamily`, `Outcome`) and `CapabilityRegistryAssembler` (single
  writer: per-record rejection, duplicate ids reject every declaration with
  `CAPABILITY_AMBIGUOUS` and add `OWNERSHIP_CONFLICT` when owners differ,
  undeclared permissions reject with `PERMISSION_UNDECLARED`, UI contributions
  from the frozen manifests are validated for shape and declared permission
  and projected). `backend/src/main/java/com/authoritypro/platform/runtime/infrastructure/registry/`:
  `ClasspathCapabilityRegistryLoader` (default scan
  `classpath*:authority-pro/catalogue-records/*.json`, bounded 64 KiB + 1 read
  so over-limit records are per-record `RECORD_OVERSIZED` rejections, unreadable
  resource set yields `DESCRIPTORS_UNREADABLE`, unavailable module catalogue
  yields `MODULE_CATALOGUE_UNAVAILABLE`) and `CapabilityRegistryConfiguration`
  (`@Bean capabilityRegistry`). No new root, edge, named export, manifest
  field, HTTP endpoint, health indicator, schema file, migration, dependency or
  packaged catalogue record resource: the packaged scan is empty and healthy;
  record content remains provider-owned. Backend tests
  `backend/src/test/java/com/authoritypro/registry/` add `CatalogueRecordValidatorTest`
  (9), `CapabilityRegistryTest` (12) and `ClasspathCapabilityRegistryLoaderTest`
  (3), with a test-only fixture resource under
  `backend/src/test/resources/authority-pro/registry-fixtures/`. Local
  `node tools/check-backend.mjs --offline` with the portable Temurin 21.0.13+9
  JDK is BUILD SUCCESS at that slice: 307 unit/architecture/contract checks
  plus 8 packaged tests, Spotless, JaCoCo gate and the five-roots/one-edge
  architecture test green. The tool suite is unchanged (383/383). Manifest
  `0.1.0` and its schema are untouched (SHA-256
  `58229fe2fd3699ed3dc278da55305417041494614068b4b7954522b49c56fce7`).
  Validation is local only; remote CI stays billing-blocked.
- **Slice 1 observations for later slices:** UI contribution permissions are
  resolved against the union of permission ids declared across the compiled
  manifests, not only the owning manifest; shape failures stop a declaration at
  `DECLARED`, registration failures (duplicate ids, undeclared permission) at
  `VALIDATED`; records are grouped for duplicate detection only after individual
  validation, so an invalid duplicate reports its validation code only; an
  unavailable module catalogue makes the whole registry unavailable and empty,
  never partial; results are sorted by family, source and entry reference and
  entries by id for deterministic equality. The runtime validator is an
  independent Java port of the reference dialect — no cross-language drift test
  exists yet and remains a concern for slices 2–3.
- **Slice 2 execution record (2026-12-18, explicit owner go):** the owner gave
  an explicit « go » confirming the slice 2 design preparation decisions 1–7
  recorded here on 2026-12-18. Executed inside the existing `runtime` root:
  - `runtime.application.CatalogueRecord.DependencyFacts` / `DependencyRef`:
    validated dependency facts retained from `extensions.dependency`
    (`requiredCapabilities`, `optionalCapabilities`, `requiredModules`,
    `platformVersions`, `incompatibilities`, `constraints`,
    `resolutionPolicy`); `CatalogueRecordValidator` collects them during
    validation without changing any validation rule; `CapabilityEntry` carries
    the facts and `RegistrationResult` retains the validated `declaredId`
    (including later validation-stage rejections) so duplicate rejections stay
    traceable without a winner.
  - `runtime.application.DependencyResolver`: read-only exact-only evaluation
    over registered entries. Required capability absent ->
    `DEPENDENCY_UNSATISFIED`; registered with a different `contractVersion` ->
    `CONTRACT_INCOMPATIBLE`; identifier rejected as duplicate ->
    `CAPABILITY_AMBIGUOUS` (plus `OWNERSHIP_CONFLICT`) with no winner; optional
    absent -> explicit degraded fact (`OptionalDependency`), optional present at
    a wrong exact version -> `CONTRACT_INCOMPATIBLE`; declared incompatibility
    matching a present registered contract version -> `CONTRACT_INCOMPATIBLE`;
    `requiredModules[]` checked against compiled module manifest id and
    `version` (`DEPENDENCY_UNSATISFIED` / `CONTRACT_INCOMPATIBLE`);
    `platformVersions[]` reported unresolved (`DEPENDENCY_UNSATISFIED`);
    `constraints[]` carried only. Cycles are detected by strongly connected
    components and reported once as `DEPENDENCY_CYCLE` (thirteenth failure code
    of the query vocabulary, distinct from the twelve of `03` §4), propagated
    to required dependents as `DEPENDENCY_CYCLE` or `DEPENDENCY_UNSATISFIED`;
    affected entries are excluded from availability and from the order;
    unblocked entries get a deterministic Kahn topological order, providers
    before dependents, lexicographic tie-break on `catalogueId`; diagnostics
    sorted by (`capabilityId`, code, reference), degraded optional facts sorted
    by (`capabilityId`, dependencyId, version); unavailable registry or module
    catalogue yields an unavailable empty evaluation.
  - `runtime.application.LifecyclePlanEvaluator`: read-only evaluation of the
    slice 0 transition request shape against the closed nine-state table
    (`Draft -> Validated | Archived`; `Validated -> Approved | Draft |
    Archived`; `Approved -> Available | Disabled | Archived`;
    `Available -> Enabled | Disabled | Deprecated | Archived`;
    `Enabled -> Disabled | Deprecated`;
    `Disabled -> Enabled | Available | Deprecated | Retired | Archived`;
    `Deprecated -> Retired | Archived`; `Retired -> Archived`; `Archived`
    terminal). Shape rules reuse the slice 0 codes (`INVALID_RECORD`,
    `MISSING_FIELD`, `INVALID_IDENTIFIER`, `INVALID_ENUM`, `INVALID_TRANSITION`,
    `GUARD_REQUIRED`, `EVIDENCE_REQUIRED`, `INVALID_REFERENCE`, `INVALID_DATE`);
    semantic checks require a registered component (`CAPABILITY_UNKNOWN`) and
    `fromState` equal to the registered authoritative state
    (`LIFECYCLE_STATE_CONFLICT`); guards and evidence are references checked
    for presence and shape only, never executed; evaluation changes no state,
    deletes no data, reverses no migration, activates no path and grants
    nothing.
  - `runtime.application.CapabilityReadModel`: internal Java-level query port
    owned by Runtime, wired as `@Bean capabilityReadModel` in
    `CapabilityRegistryConfiguration`. `resolve` and `explain` answer one
    capability (`heldStates = declared, validated, registered` for a registered
    entry, conflicts from dependency diagnostics, `executable` always `false`,
    failure `AUTHORIZATION_DENIED` when no conflict, missing inputs
    `AUTHORIZATION_DENIED` and `ENTITLEMENT_MISSING` because no Access decision
    and no entitlement owner input exist); unknown ids return
    `CAPABILITY_UNKNOWN` or `CAPABILITY_AMBIGUOUS` for rejected duplicates.
    `list` answers the seven logical views deterministically: `module`
    (`validated` entries from compiled manifests), `capability` (`registered`
    entries with per-entry failure code), `ui` (registered contributions), and
    `contract`, `policy`, `connector`, `tool` which stay undeclared and return
    empty entries with the explicit `VIEW_SOURCE_UNDECLARED` missing-input fact;
    unknown or null views return `INVALID_FIELD`; missing caller context
    returns `TENANT_CONTEXT_MISSING`; unavailable inputs fail closed. Freshness
    states `startup-scan`, optional as-of echoed, `stale` always `false`; no
    cache and no grant. `resolveDependencies()` and
    `evaluateLifecycleTransition(...)` delegate to the pure evaluators.
  - Tests added under `backend/src/test/java/com/authoritypro/registry/`:
    `DependencyResolverTest` (8), `LifecyclePlanEvaluatorTest` (6),
    `CapabilityReadModelTest` (6) — 20 new tests. Local
    `node tools/check-backend.mjs --offline` with the portable Temurin 21.0.13+9
    JDK is BUILD SUCCESS at that slice: 327 unit/architecture/contract checks
    and 8 packaged tests, Spotless, JaCoCo gate and the five-roots/one-edge
    architecture test green. The tool suite is unchanged (383/383). Manifest `0.1.0` and its
    schema are untouched (SHA-256
    `58229fe2fd3699ed3dc278da55305417041494614068b4b7954522b49c56fce7`). No
    new root, edge, named export, manifest field, HTTP endpoint, health
    indicator, schema file, migration, dependency or packaged catalogue record
    resource. Validation is local only; remote CI stays billing-blocked.
- **Slice 2 observations for later slices:** `resolve` and `explain` currently
  share the same envelope shape; `VIEW_SOURCE_UNDECLARED` and
  `REGISTRY_UNAVAILABLE` are bounded slice 2 read-model facts outside the
  twelve `03` §4 codes; optional exact-match present edges participate in
  ordering, optional absent facts are degraded, and an optional id rejected as
  duplicate yields duplicate diagnostics instead of a degraded fact;
  `requiredModules[]` matches the manifest `version` field of the compiled
  catalogue (the design wording `releaseVersion` has no separate field in
  manifest `0.1.0`); `platformVersions[]` stays unresolved until an owner input
  exists, and `constraints[]` are carried only; the JavaScript/Java drift guard
  noted in slice 1 remains absent and is not added by slice 2; the closed
  transition table is a slice 2 decision and any future change requires an
  explicit amendment.
- **Slice 3 design preparation (design only, NOT AUTHORIZED, 2026-12-18;
  SUPERSEDED by the slice 3 execution of 2026-12-19 below):**
  recorded on the owner's request to continue the logical sequence after slice
  2; it authorized no code, no build wiring and no provenance verification.
  Proposed decisions for a future owner go naming slice 3:
  1. **Scope split.** (a) read-only version compatibility evaluation over
     already-recorded compatibility tuple facts (§6, `04` §4.1); (b) technical
     package validation logic producing `PASS`/`REJECT` with bounded codes
     (§9). Both stay inside the existing `runtime` root, in
     `runtime.application`; no new root, edge, named export, manifest field,
     HTTP surface, health indicator, schema file, migration, dependency or
     packaged resource.
  2. **Compatibility evaluator.** A pure `CompatibilityEvaluator` class; the
     caller supplies immutable tuple facts and a query (capability id plus the
     exact axes of `04` §4.1). Exact lookups only — no ranges, wildcards,
     `latest` or solver; no caching, no storage, no state mutation and never a
     grant.
  3. **Compatibility results.** Only the six closed states of §6 are returned
     (`compatible`, `compatible with warnings`, `requires migration`,
     `incompatible`, `deprecated`, `unsupported`). An absent tuple returns
     `compatible=false`, `state=null` and the bounded read-only code
     `COMPATIBILITY_UNTESTED` — no seventh public state is invented.
     Conflicting tuples for one axis combination fail closed with
     `CONTRACT_INCOMPATIBLE`; malformed facts return `INVALID_RECORD`;
     results are deterministic and equal on equal input.
  4. **Technical package validator.** A pure `TechnicalPackageValidator` class
     over already-assembled facts (the package record shape of §9, manifest
     reference, catalogue records, dependency references, compatibility tuple
     references, UI contribution references and provenance reference). It
     reuses `CatalogueRecordValidator`, `CapabilityRegistry` and
     `DependencyResolver` outcomes instead of re-implementing their rules and
     returns `PASS` with an empty code list or `REJECT` with at least one
     bounded code.
  5. **Package codes (proposed closed set).** `MANIFEST_REF_MISSING`,
     `CATALOGUE_RECORD_UNKNOWN`, `COMPATIBILITY_TUPLE_UNKNOWN`,
     `UI_CONTRIBUTION_UNKNOWN`, `CAPABILITY_AMBIGUOUS`, `CAPABILITY_UNKNOWN`,
     `DEPENDENCY_UNSATISFIED`, `CONTRACT_INCOMPATIBLE`, `PROVENANCE_MISSING`,
     `UNSUPPORTED_PACKAGE_CONTENT`, `SIZE_LIMIT_EXCEEDED`, plus the slice 0
     `OUTCOME_CODE_CONFLICT` and `CODE_REQUIRED`; no free-form code.
  6. **Meaning boundaries.** `PASS` is metadata validity only — never
     installed, activated, authorized, entitled or executable. Provenance is
     checked for presence only and never verified in slice 3; unverified or
     missing provenance stays untrusted and signature/provenance verification
     remains slice 4. No key, secret or credential action is implied.
  7. **Placement and wiring.** Pure classes only: no Spring bean, no startup
     scan, no classpath tuple loader, no Maven plugin or CI change in slice 3;
     tests invoke the classes directly. Wiring package validation into a
     build/CI step and loading tuple files are separate decisions and require
     their own explicit go. `CapabilityReadModel` is not modified and no
     compatibility view is added.
  8. **Planned tests.** `CompatibilityEvaluatorTest` and
     `TechnicalPackageValidatorTest` under
     `backend/src/test/java/com/authoritypro/registry/`, fixtures in test
     resources only, covering the six states, untested/conflict/malformed
     refusals, deterministic equality and non-mutation; local
     `check:backend` only, remote CI stays billing-blocked.
- **Slice 3 observations for the owner go:** the owner should confirm (a) both
  classes stay in `runtime.application` with no build wiring, (b) the
  `COMPATIBILITY_UNTESTED` code and the package code set, (c) presence-only
  provenance, and (d) no `CapabilityReadModel` change. Any amendment is
  recorded before execution; slice 3 stays NOT AUTHORIZED until a separate
  explicit go names it.
- **Slice 3 execution — compatibility evaluation and package validation
  (EXECUTED 2026-12-19, read-only, inside `runtime.application`):** executed
  on the owner's explicit go naming slice 3, with the design preparation above
  confirmed unchanged. No new root, edge, named export, manifest field, HTTP
  surface, health indicator, schema file, migration, dependency, packaged
  resource, Spring bean or startup scan.
  - `runtime.application.CompatibilityEvaluator`: read-only evaluation of the
    `04` §4.1 tuple facts against a `CompatibilityQuery`. Exact matching on the
    full tuple key (capability id, contract version, platform version, module
    version, manifest schema version, catalogue dialect version, optional data
    schema version); no range, wildcard, `latest`, solver or cache. The six
    closed states are returned only when exactly one distinct outcome matches;
    `compatible` is true only for `compatible` and `compatible with warnings`.
    An absent combination returns `state=null`, `compatible=false` and
    `COMPATIBILITY_UNTESTED` — no seventh public state; conflicting outcomes
    for one key fail closed with `CONTRACT_INCOMPATIBLE`; identical duplicates
    are tolerated; any null or malformed query/tuple returns `INVALID_RECORD`.
    Tuple shape rules: `TUPLE_VERSION` `0.1.0`, catalogue id, five exact
    versions plus optional data schema version, closed outcome, non-null
    evidence references (non-empty for `compatible`, `compatible with
    warnings`, `requires migration`, `deprecated`), valid ISO `recordedAt`,
    cap `4096` tuples, `64` evidence refs per tuple, `256` characters per
    reference. Nothing is cached, mutated or granted; evaluation never returns
    `executable: true`.
  - `runtime.application.TechnicalPackageValidator`: pure validation of
    already-assembled `PackageFacts` (package id, module version, manifest
    reference, catalogue record refs, dependency refs, compatibility tuple
    refs, UI contribution refs, provenance ref, optional claimed outcome and
    claimed codes) against a `CapabilityRegistry`, a `ModuleCatalogue` and the
    caller-supplied tuple facts. `PASS` is returned only when the code list is
    empty and means metadata validity only — never installed, activated,
    authorized, entitled or executable. Shape checks enforce catalogue ids,
    exact versions, `id@version` dependency refs, reference grammar, `256`-char
    references, `256` refs per list, `64 KiB` total, manifest and provenance
    presence, and a prohibited-content scan (`<script`, `javascript:`,
    `data:text/html`, `eval(`, `new function`, `class:`, `jar:`, `password=`,
    `secret=`, `token=`, `-----begin`, `bearer `). Reference checks reuse the
    registry, module catalogue and `DependencyResolver`: unknown manifest
    (`MANIFEST_REF_MISSING`), unknown catalogue record
    (`CATALOGUE_RECORD_UNKNOWN`), unknown/ambiguous dependency
    (`CAPABILITY_UNKNOWN` / `CAPABILITY_AMBIGUOUS`), contract mismatch
    (`CONTRACT_INCOMPATIBLE`), resolver diagnostics whose capability is
    referenced (including `OWNERSHIP_CONFLICT`, `DEPENDENCY_CYCLE`,
    `DEPENDENCY_UNSATISFIED`), unknown UI contribution
    (`UI_CONTRIBUTION_UNKNOWN`), unknown tuple reference
    (`COMPATIBILITY_TUPLE_UNKNOWN`), and a blank provenance
    (`PROVENANCE_MISSING`, presence only, never verified). Claimed outcomes
    must be `PASS`/`REJECT`; `PASS` with codes is `OUTCOME_CODE_CONFLICT`;
    `REJECT` without codes is `CODE_REQUIRED`; `REJECT` with codes adds them;
    codes without an outcome are `INVALID_RECORD`. An unavailable registry
    contributes its `unavailableReason()` (for example `OVERSIZED`), an
    unavailable module catalogue contributes
    `MODULE_CATALOGUE_UNAVAILABLE`; codes are a bounded sorted set, `PASS`
    always has an empty list.
  - Tests added under `backend/src/test/java/com/authoritypro/registry/`:
    `CompatibilityEvaluatorTest` (5), `TechnicalPackageValidatorTest` (6) — 11
    new tests covering the six states, untested/conflict/malformed refusals,
    determinism and non-mutation, unknown/banned references, prohibited
    content and size limits, claimed-outcome consistency, and unavailable or
    malformed inputs. Local `node tools/check-backend.mjs --offline` with the
    portable Temurin 21.0.13+9 JDK is BUILD SUCCESS at this slice: 338
    unit/architecture/contract checks and 8 packaged tests, Spotless, JaCoCo
    gate and the five-roots/one-edge architecture test green. The tool suite
    is unchanged (383/383). Manifest `0.1.0` and its schema are untouched
    (SHA-256
    `58229fe2fd3699ed3dc278da55305417041494614068b4b7954522b49c56fce7`). No
    new root, edge, named export, manifest field, HTTP endpoint, health
    indicator, schema file, migration, dependency or packaged catalogue record
    resource; no bean, startup scan, classpath tuple loader, Maven plugin or CI
    wiring; no `CapabilityReadModel` change and no compatibility view.
    Validation is local only; remote CI stays billing-blocked.
- **Slice 3 observations for later slices:** the runtime code for missing
  provenance is `PROVENANCE_MISSING`, distinct from the slice 0
  `PROVENANCE_REQUIRED`; the registry unavailable reason is propagated as-is
  (for example `OVERSIZED`) while the module catalogue uses the fixed
  `MODULE_CATALOGUE_UNAVAILABLE`; resolver diagnostics such as
  `OWNERSHIP_CONFLICT` and `DEPENDENCY_CYCLE` pass through when their
  capability is referenced; a dependency that is directly absent yields
  `CAPABILITY_UNKNOWN`, a missing catalogue record yields
  `CATALOGUE_RECORD_UNKNOWN`, and `INVALID_RECORD` is reused for malformed
  facts and claims; a claimed `REJECT` carrying codes forces `REJECT`; tuple
  facts are caller-supplied and package validation is not wired into any
  build/CI step, both separate decisions that require their own explicit go.
- **Slice 4 design preparation (design only, owner-delegated, 2026-12-19;
  SUPERSEDED BY THE EXECUTION RECORD BELOW):** kept as the record of what was
  proposed before the go. Recorded on the owner's request to continue the logical
  sequence after slice 3, under the owner's standing delegation of recommended
  design decisions (2026-12-19). It authorizes no code, no wiring, no
  registration gate and no key, secret or credential action. Proposed
  decisions for a future owner go naming slice 4:
  1. **Scope and placement.** One pure class
     `runtime.application.ProvenanceVerifier`, inside the existing `runtime`
     root, working on caller-supplied immutable facts only. No new root, edge,
     named export, manifest field, HTTP surface, health indicator, schema
     file, migration, dependency, packaged resource, Spring bean, startup
     scan, file or classpath loader, Maven plugin or CI change.
     `TechnicalPackageValidator`, `CapabilityRegistry`,
     `CapabilityRegistryAssembler` and `CapabilityReadModel` are not modified;
     `PROVENANCE_MISSING` stays the presence-only code of slice 3.
  2. **Inputs.** (a) the slice 3 `PackageFacts` with the registry, module
     catalogue and tuple facts, so that the verifier re-runs
     `TechnicalPackageValidator` itself and never accepts a caller-claimed
     `PASS`; (b) one provenance statement; (c) one detached signature;
     (d) a set of trust anchor facts; (e) a set of recorded owner approval
     facts; (f) the artefact digest observed by the caller; (g) an
     `evaluatedAt` instant. The verifier reads no clock, file, environment
     variable, classpath resource, network or storage.
  3. **Provenance statement (design shape, no schema file).**
     `statementVersion` (`0.1.0`), `statementRef`, `packageId`,
     `moduleVersion`, `trustLevel`, `subjectDigest`, `artefactDigest`,
     `releaseEvidenceRef`, `ownerApprovalRef`, `keyId`, `issuedAt`. The
     statement is produced by the platform release process, outside the
     package and its descriptors (§8 no self-grant): no descriptor, catalogue
     record, registry entry, tuple or package carries or produces it.
     `statementRef` must equal the `provenanceRef` of the package facts.
  4. **Canonical signed payload: derived, never parsed.** The verifier builds
     the signed bytes itself from the statement fields: the domain-separation
     tag `authority-pro/level-c/provenance-statement/0.1.0`, then every field
     of decision 3 in that fixed order, each as a four-byte big-endian length
     followed by its UTF-8 bytes (an absent optional field has length zero).
     No JSON re-serialization, no field-order ambiguity and no delimiter
     injection. `subjectDigest` is `sha256:` plus the lowercase hexadecimal
     SHA-256 of the same length-prefixed encoding, under the tag
     `authority-pro/level-c/package-subject/0.1.0`, of the package id, module
     version, manifest reference and the four reference lists (catalogue
     records, dependencies, compatibility tuples, UI contributions), each list
     as a count followed by its entries in lexicographic order; the
     provenance reference and the claimed outcome and codes are not part of
     the subject.
  5. **Signature.** Ed25519 only, through the JDK provider (`java.security`,
     already used in `runtime.application` by `ModuleCatalogueAssembler` for
     SHA-256); a closed algorithm enum of one value; the detached signature is
     base64 and decodes to exactly 64 bytes. No new dependency, certificate
     chain, X.509 PKI, timestamp authority or transparency log.
  6. **Trust anchors.** Caller-supplied immutable facts: `keyId` (lowercase
     hexadecimal SHA-256 of the encoded public key, recomputed and compared),
     `algorithm`, `publicKey` (base64 X.509 `SubjectPublicKeyInfo`),
     `trustLevel`, `status` (`active` or `revoked`), `notBefore` and optional
     `notAfter`. One anchor vouches for exactly one trust level. Public
     material only. Slice 4 ships **no** anchor: no anchor file, classpath
     resource, configuration property or pinned key. Without wiring, the
     anchor set outside tests is empty and every verification is `UNTRUSTED`
     with `TRUST_ANCHOR_UNKNOWN`. Level C anchors are a separate purpose from
     the backup provenance keys of ADR-0027: `tools/backup-provenance-keys.json`
     and the H09 drill key are never accepted or reused, and the domain tag
     makes a signature from another domain invalid even if a key were reused.
  7. **Trust levels (closed, §8).** `platform-first-party`: a valid signature
     from a first-party anchor and a release evidence reference.
     `approved-module-package`: a valid signature from an approved-package
     anchor, a release evidence reference and a matching recorded owner
     approval fact (same approval reference, package id, module version and
     subject digest, `approvedAt` not after `evaluatedAt`). Any other level,
     third-party included, is `TRUST_LEVEL_NOT_ADMITTED` (Level H, out of
     scope). Owner approval facts are caller-supplied; where they are recorded
     is not decided and no storage is created (ADR-0006).
  8. **Results.** `VERIFIED` with an empty code list, the trust level and the
     key id; or `UNTRUSTED` with at least one bounded code and no trust level.
     Every applicable code is reported, sorted; results are deterministic and
     equal on equal input; inputs are never mutated; statement, signature and
     key content are never echoed in a result or message; nothing is cached.
     `VERIFIED` means that provenance was verified against the supplied
     anchors at `evaluatedAt` only — never safe, registered, installed,
     activated, authorized, entitled or executable; no result carries
     `executable: true`.
  9. **Codes (proposed closed set).** `PACKAGE_NOT_VALIDATED`,
     `PROVENANCE_STATEMENT_MISSING`, `PROVENANCE_REF_MISMATCH`,
     `SUBJECT_DIGEST_MISMATCH`, `ARTEFACT_DIGEST_UNOBSERVED`,
     `ARTEFACT_DIGEST_MISMATCH`, `SIGNATURE_MISSING`,
     `SIGNATURE_ALGORITHM_UNSUPPORTED`, `SIGNATURE_INVALID`,
     `TRUST_ANCHOR_UNKNOWN`, `TRUST_ANCHOR_INVALID`, `TRUST_ANCHOR_REVOKED`,
     `TRUST_ANCHOR_OUT_OF_WINDOW`, `TRUST_LEVEL_NOT_ADMITTED`,
     `TRUST_LEVEL_MISMATCH`, `OWNER_APPROVAL_MISSING`,
     `OWNER_APPROVAL_MISMATCH`, `STATEMENT_DATE_FUTURE`, plus the reused
     `INVALID_RECORD`, `SIZE_LIMIT_EXCEEDED` and
     `UNSUPPORTED_PACKAGE_CONTENT`; no free-form code. Fail-closed rules: a
     revoked anchor verifies nothing whatever the dates; `issuedAt` after
     `evaluatedAt` is `STATEMENT_DATE_FUTURE`; `issuedAt` outside the anchor
     window is `TRUST_ANCHOR_OUT_OF_WINDOW`; an anchor whose level differs
     from the statement level is `TRUST_LEVEL_MISMATCH`; a missing observed
     artefact digest is `ARTEFACT_DIGEST_UNOBSERVED`. The anchor codes are
     deliberately `TRUST_ANCHOR_*` and not the `KEY_*` codes of the backup
     tool, so that the two domains cannot be confused.
  10. **Key and secret boundary.** Application code handles public material
      only. No production, release or drill key is generated, imported,
      pinned, rotated, escrowed or used; no signing tool or signing command is
      created; no real artefact or release is signed; no private key enters
      the repository, test resources, logs, evidence or command output. Tests
      would generate ephemeral Ed25519 key pairs in JVM memory, per test and
      never written to disk (precedent: ADR-0027 §4 item 5 and §5). That
      ephemeral test material is the only key material slice 4 would touch and
      the single point where it meets the standing "no key action" rule; it
      must therefore be named in the owner go.
  11. **Planned tests.** `ProvenanceVerifierTest` under
      `backend/src/test/java/com/authoritypro/registry/`, with no test
      resource holding key material: both trust levels verified; missing
      statement; one altered field (signature no longer valid); wrong key;
      empty and unknown anchor sets; revoked anchor; anchor window; level
      mismatch; non-admitted level; subject and artefact digest mismatches and
      unobserved artefact digest; missing and mismatching owner approval;
      future date; package that is not `PASS`; a signature valid under another
      domain tag; malformed, oversized and prohibited content; determinism,
      non-mutation and absence of any `executable: true`. Local
      `check:backend` only; the coverage gate and the five-roots/one-edge
      architecture test must stay green; remote CI stays billing-blocked.
  12. **Not in slice 4 — separate decisions, each with its own explicit go.**
      (a) enforcement: gating registration or startup on a `VERIFIED` result
      would change the slice 1 behaviour, so the §8 sentence "not registered"
      is not enforced by slice 4; (b) trust anchor source and custody (file,
      resource or configuration; rotation, revocation and escrow procedures);
      (c) the release signing procedure and any signing tool; (d) observing
      the artefact digest from a build output, and any build or CI wiring;
      (e) where owner approvals are recorded; (f) rollback and downgrade
      detection; (g) any third-party package.
- **Slice 4 residual limits (stated before any go):** a holder of a signing
  key can forge a statement; replacing a package by an older validly signed
  version is not detected (same residual as ADR-0027 without its option C);
  `evaluatedAt` is trusted from the caller, so date rules are only as good as
  the caller's clock; artefact binding is only as good as the caller's
  observation of the digest; and because nothing is wired, slice 4 would
  deliver verification logic, not a trust boundary enforced at registration.
  After slice 4 every one of the eight contracts would have a bounded
  implementation, but each stays `À CONCEVOIR` as a full contract: slice 4
  does not exit Level C, and the exit stays a separate owner decision.
- **Slice 4 observations for the owner go:** the owner should confirm (a) one
  pure class in `runtime.application` with no wiring and no change to slices
  1–3; (b) Ed25519 only through the JDK, with no new dependency; (c) the
  derived canonical payload and its two domain tags; (d) the two outcomes and
  the closed code set; (e) ephemeral in-memory test key pairs as the only key
  material, with no real key, anchor, signing tool or signed artefact; (f) the
  seven items of decision 12 staying out of scope. Any amendment is recorded
  before execution. The owner gave that go on 2026-12-19, confirming (a)–(f)
  without amendment.
- **Slice 4 execution — provenance verification (EXECUTED 2026-12-19,
  read-only, inside `runtime.application`):** executed on the owner's explicit
  go naming slice 4 and its ephemeral in-memory test keys, with the design
  preparation above confirmed unchanged. No new root, edge, named export,
  manifest field, HTTP surface, health indicator, schema file, migration,
  dependency, packaged resource, Spring bean, startup scan, loader, Maven
  plugin or CI wiring; the slices 1–3 classes are not modified.
  - `runtime.application.ProvenanceVerifier`: one pure class with a single
    entry point `verify(VerificationInput)` returning a `ProvenanceResult`
    (package id, outcome, trust level, key id, sorted codes). Inputs are the
    nested immutable records `VerificationInput` (slice 3 `PackageFacts`,
    registry, module catalogue, tuple facts, statement, detached signature,
    trust anchors, owner approvals, observed artefact digest, `evaluatedAt`),
    `ProvenanceStatement` (the eleven fields of decision 3),
    `DetachedSignature`, `TrustAnchor` and `OwnerApproval`, plus the closed
    one-value enum `SignatureAlgorithm` (`Ed25519`). It reads no clock, file,
    environment variable, classpath resource, network or storage and caches
    nothing.
  - Verification rules, all fail-closed: package validation is re-run through
    `TechnicalPackageValidator` and a non-`PASS` result adds
    `PACKAGE_NOT_VALIDATED`; a claimed `PASS` is never accepted. The statement
    shape is validated first (version `0.1.0`, reference grammar, catalogue
    id, exact version, `sha256:` digests, 64-hex key id, canonical
    `YYYY-MM-DDThh:mm:ssZ` instant). The statement is then bound to the
    package (`PROVENANCE_REF_MISMATCH`, `SUBJECT_DIGEST_MISMATCH`), to the
    observed artefact (`ARTEFACT_DIGEST_UNOBSERVED`,
    `ARTEFACT_DIGEST_MISMATCH`), to an admitted level
    (`TRUST_LEVEL_NOT_ADMITTED`), to the evaluation instant
    (`STATEMENT_DATE_FUTURE`) and to exactly one supplied anchor
    (`TRUST_ANCHOR_UNKNOWN`, `TRUST_ANCHOR_INVALID`, `TRUST_ANCHOR_REVOKED`,
    `TRUST_LEVEL_MISMATCH`, `TRUST_ANCHOR_OUT_OF_WINDOW`); the anchor key id
    is recomputed as the SHA-256 of the encoded public key and compared. The
    Ed25519 signature is verified over the payload derived by the verifier
    (`SIGNATURE_MISSING`, `SIGNATURE_ALGORITHM_UNSUPPORTED`,
    `SIGNATURE_INVALID`). `approved-module-package` additionally requires one
    matching owner approval fact (`OWNER_APPROVAL_MISSING`,
    `OWNER_APPROVAL_MISMATCH`). `VERIFIED` is returned only when the code list
    is empty and the signature was actually verified; every other result is
    `UNTRUSTED` with no trust level and no key id. With an empty anchor set —
    the only state outside tests, since no anchor is shipped — every
    verification is `UNTRUSTED` with `TRUST_ANCHOR_UNKNOWN`.
  - Tests added under `backend/src/test/java/com/authoritypro/registry/`:
    `ProvenanceVerifierTest` (16) — both trust levels verified; missing
    statement and signature; every signed field altered; wrong key and foreign
    domain tag; malformed signatures; empty, unknown, invalid, conflicting,
    revoked and out-of-window anchors; level binding and non-admitted levels;
    subject, reference and artefact binding; future and non-canonical dates;
    package not passing validation and claimed `PASS`; malformed, oversized
    and prohibited content; determinism, non-mutation and absence of any
    executable right. Key pairs are generated with the JDK `KeyPairGenerator`
    in JVM memory per test and never written to disk; no test resource holds
    key material, and the test re-implements the payload and subject encodings
    as an independent oracle. Local `node tools/check-backend.mjs --offline`
    with the portable Temurin 21.0.13+9 JDK is BUILD SUCCESS at this slice:
    354 unit/architecture/contract checks and 8 packaged tests, Spotless,
    JaCoCo gate and the five-roots/one-edge architecture test green. The tool
    suite is unchanged (383/383). Manifest `0.1.0` and its schema are
    untouched (SHA-256
    `58229fe2fd3699ed3dc278da55305417041494614068b4b7954522b49c56fce7`). No
    real, release or drill key was generated, imported, pinned or used; no
    anchor file, signing tool or signed artefact exists; no secret or
    credential was read or written. Validation is local only; remote CI stays
    billing-blocked.
- **Slice 4 observations for later decisions:** (1) the domain tag is itself
  length-prefixed in both encodings; (2) a statement whose package id or
  module version differs from the package facts reports
  `SUBJECT_DIGEST_MISMATCH`, with no additional code; (3) a missing
  `releaseEvidenceRef`, like any malformed statement field, is
  `INVALID_RECORD`, and the semantic checks of a malformed statement are
  skipped; (4) an invalid anchor (unsupported algorithm, non-canonical or
  unparseable key, key id not matching the key, non-admitted level, unknown
  status, invalid window) is `TRUST_ANCHOR_INVALID` and no signature is
  checked against it; (5) two different anchors with the same key id are
  `TRUST_ANCHOR_INVALID` and two different approvals with the same reference
  are `OWNER_APPROVAL_MISMATCH`, while identical duplicates are tolerated;
  only the anchor named by the statement is validated; (6) base64 values must
  be canonical and instants must use the canonical UTC second spelling —
  `24:00:00`, a leap second or an impossible date is `INVALID_RECORD`;
  (7) `PACKAGE_NOT_VALIDATED` is reported alone, without copying the slice 3
  codes, which a caller obtains from `TechnicalPackageValidator`; (8) the
  prohibited-content and size guards apply to textual fields, not to the
  base64 key and signature values, which are bounded by length and decoding;
  (9) the anchor window bounds `issuedAt`, not `evaluatedAt`: a statement
  issued inside the window stays verifiable after `notAfter`, so the holder
  of an expired key can backdate a statement and revocation is the control;
  (10) the result carries the package id only when it is a valid catalogue
  id; (11) the encoding stays private to the class — a future signing tool
  must reproduce it from decision 4 and be tested against this verifier.
- **Slice 4 residual limits after execution:** the limits stated before the
  go stand unchanged. Trust is enforced nowhere: registration and startup
  behave exactly as after slice 1 and consult no provenance result. Every one
  of the eight contracts now has a bounded implementation and each stays
  `À CONCEVOIR` as a full contract; Level C is not exited.
- **Post-sketch design preparations P1–P10 (design only, owner-delegated,
  recorded 2026-12-19, NOT AUTHORIZED):** recorded under the owner
  instruction of 2026-12-19 to take the next ten recommended decisions on the
  owner's behalf. They cover the seven subjects of slice 4 decision 12 (P1–P7)
  and the three gaps named in §10 (P8–P10). Each one is a recommended design
  direction only: it is not a slice of the sketch above, it authorizes no
  code, tool, file, key, wiring or runtime behaviour, and it becomes binding
  only when a separate explicit owner go names it. Facts observed in the
  repository on 2026-12-19 and used below: the backend is one Maven module
  producing one Spring Boot artefact; the five compiled manifests under
  `backend/src/main/resources/authority-pro/modules/` declare empty
  `ui.contributions`; no catalogue record resource is packaged; the Angular
  navigation is static (`frontend/src/app/features/shell/shell.html`,
  `frontend/src/app/app.routes.ts`) and reads no `routeKey`.
  - **P1 — enforcement of `VERIFIED` (decision 12 a) — EXECUTED 2026-12-21, see the P1 execution record after the P5 record.** Recommended: the
    authoritative enforcement point is a release verification gate run on the
    built artefact before it is recorded as releasable, not a startup
    self-check. Reason: under ADR-0008 every module is compiled into the
    single deployable; a statement that binds the artefact digest cannot be
    carried inside that artefact, and a digest computed by an artefact over
    itself proves nothing once the artefact is altered. A startup
    registration gate is therefore not recommended now; it is revisited only
    if separately delivered packages are ever admitted (Level H). No
    report-only mode, switch, property or bypass is introduced. Reading the
    §8 words "not registered" as "not admitted into a releasable artefact" is
    an interpretation of the baseline: adopting it requires an explicit
    amendment of §8 recorded in ADR-0035 (ADR-0035 §4) in the go that names
    P1. Prerequisites: P2, P3, P4 and, for `approved-module-package`, P5.
    Until then nothing is enforced anywhere.
  - **P2 — trust anchor source and custody (decision 12 b) — EXECUTED 2026-12-21, see the P2 execution record after the P3 record.** Recommended:
    anchors are public material only, kept in one platform-owned, reviewed,
    git-tracked file read by the release verification gate, outside every
    package and not packaged as a runtime resource while P1 keeps enforcement
    out of startup; no configuration property, environment variable, endpoint
    or runtime input can add an anchor. One anchor vouches for one trust
    level; rotation adds the new anchor before the old one's `notAfter`;
    revocation is `status: revoked` in a reviewed commit (the control named
    by slice 4 observation 9). Private keys are generated and held offline by
    the owner, never in the repository, CI secrets, the application host,
    logs or evidence, on a medium and under an escrow record separate from
    the ADR-0028 backup passphrase and from the ADR-0027 backup provenance
    keys, which are never reused. Generating a key is a key action: a go must
    name the key ceremony explicitly, and none is authorized; the P2 go named
    no key ceremony and the committed anchor file stays empty.
  - **P3 — release signing procedure (decision 12 c) — EXECUTED 2026-12-21, see the P3 execution record after the P10 record.** Recommended: an
    owner-operated offline step after the build, outside CI and outside the
    application host, using one import-free tool under `tools/` on the
    precedent of `tools/backup-provenance.mjs`. The tool reproduces the
    decision 4 encoding (slice 4 observation 11), reads the private key from
    an operator-supplied path outside the repository, never prints or logs
    key or signature material, and writes the statement and the detached
    signature as release evidence files outside the package. Drift guard:
    vectors holding public material and signatures only, produced with
    discarded ephemeral keys, must verify under the Java `ProvenanceVerifier`.
    CI never signs. No real key, anchor, signature or signed artefact exists
    and none is authorized.
  - **P4 — artefact digest observation and gate wiring (decision 12 d) — EXECUTED 2026-12-21, see the P4 execution record after the P2 record.**
    Recommended: the artefact digest is the SHA-256 of the built deployable
    file, computed by the release verification gate from the file bytes after
    packaging and never taken from the artefact, a descriptor or the
    statement alone. Because all modules are compiled into one artefact, the
    `artefactDigest` of every statement binds to that platform deployable;
    per-module artefacts do not exist. Verification keeps one implementation,
    the Java `ProvenanceVerifier`, invoked by the gate through a build-scoped
    entry point outside the application runtime path (form fixed in the go);
    no Maven plugin, dependency or second verifier in another language. The
    gate is an owner-run release step, not a CI job: signing is offline (P3),
    so CI holds no statement for the artefact it has just built, and no
    workflow file changes.
  - **P5 — owner approval recording place (decision 12 e) — EXECUTED 2026-12-21, see the P5 execution record after the P4 record.** Recommended:
    owner approvals are static, git-tracked release evidence records in the
    platform repository, one immutable record per approval reference, package
    id, module version and subject digest, added by reviewed commit and
    handed to the verifier by the gate as caller-supplied facts. No database
    table, event, outbox, log, endpoint or runtime authoring: nothing is
    written at runtime, so ADR-0006 stays unresolved and is not engaged, and
    Audit ownership is unchanged. An approval is never inside the package it
    approves (§8 no self-grant) and never grants a permission, entitlement or
    activation. A withdrawal is a new reviewed commit before the next
    release; history stays in git.
  - **P6 — rollback and downgrade detection (decision 12 f) — EXECUTED 2026-12-21, see the P6 execution record after the P1 record.** Recommended:
    detection at the release verification gate only, against a git-tracked
    release ledger recording, per package id, the highest module version and
    subject digest already released; a statement for a lower version, or for
    the same version with another subject digest, is refused with a new
    bounded code (proposed `PROVENANCE_ROLLBACK`). Version ordering is used
    for this check only and never for dependency resolution, which stays
    exact-only. The ledger is a reviewed file, not an external append-only
    reference: whoever can rewrite the repository history can rewrite it (the
    residual of ADR-0027 without its option C). No runtime detection and no
    storage. The new code extends the slice 4 closed code set and must be
    named in the go.
  - **P7 — third-party packages (decision 12 g) — REAFFIRMED 2026-12-21 as not admitted, nothing to implement, see the P7 record after the P6 record.** Recommended: not admitted.
    `TRUST_LEVEL_NOT_ADMITTED` stays the only answer; no third trust level,
    anchor class, upload, marketplace or installer is designed. The subject
    belongs to Level H and is reopened only by a new ADR. Nothing to
    implement.
  - **P8 — build wiring of technical package validation (§9 "Where") — EXECUTED 2026-12-21 (test-only), see the P8 execution record after this block.**
    Recommended: a contract test in the existing backend test phase that
    assembles `PackageFacts` for each compiled first-party module from the
    compiled manifests and the packaged catalogue record scan and asserts on
    `TechnicalPackageValidator`. It runs inside the existing `check:backend`
    and the existing `backend` CI job, with no workflow change, Maven plugin
    or dependency, and creates no package record file or resource. Open point
    for the go: `PASS` requires a provenance reference and none exists before
    P3, so the expected outcome until then is `REJECT` with at least
    `PROVENANCE_MISSING`; the exact expected code list must be established
    and named in the go, never silently accepted.
  - **P9 — compatibility tuple loader — EXECUTED 2026-12-21, see the P9 execution record after the P8 record.** Recommended: the slice 1 loader
    precedent — a startup scan of
    `classpath*:authority-pro/compatibility-tuples/*.json` inside
    `runtime.infrastructure.registry`, bounded read, per-record rejection
    with bounded codes, immutable in-memory facts handed to
    `CompatibilityEvaluator`, conflicting records failing closed. No tuple
    resource is packaged, so the packaged scan stays empty and every query
    stays `COMPATIBILITY_UNTESTED`. No schema file, HTTP surface, cache,
    storage or grant; whether `CapabilityReadModel` gains a compatibility
    view stays a separate decision (slice 3 left it out). The Java reading of
    the tuple record needs a drift guard against
    `tools/level-c-records-validator.mjs` (slice 1 observation).
  - **P10 — UI contribution loading — EXECUTED 2026-12-21, see the P10 execution record after the P9 record.** Recommended: no loader. Angular routes
    stay statically compiled; a contribution may only name a `routeKey`
    present in a closed, compiled key-to-route table in the frontend, and an
    unknown key is ignored and reported, never turned into a route.
    Registered contributions would reach the frontend through the existing
    authenticated inventory surface of the Runtime root rather than a new
    endpoint; adding a field to that response is an API contract change that
    the go must name. An entry is hidden by the existing route guard when the
    permission is absent; backend authorization is unchanged and nothing
    loads code (ADR-0008). With five manifests declaring empty contributions
    the navigation would be unchanged; a first real contribution needs a
    manifest content change, which stays forbidden until an explicit
    decision.
  - **Recommended order (not a schedule):** P7 needed no work; P8, P9 and
    P10 were independent of the trust chain and of each other and were
    executed on 2026-12-21; with P3 and P2 executed on 2026-12-21, the trust
    chain continued, under one chained owner go, with P4, P5, then P1, then
    P6, all executed on 2026-12-21, and P7 reaffirmed not admitted.
    No preparation changes the Level C status: the eight contracts stay
    `À CONCEVOIR` as full contracts and the exit stays a separate owner
    decision.
- **P8 execution — build-wired package validation contract test (EXECUTED
  2026-12-21, test-only, no new scope):** executed under a separate explicit
  owner go naming P8 only. `CompiledPackageContractTest` in the existing
  backend test phase (package `com.authoritypro.registry`) loads the compiled
  module catalogue through `ClasspathModuleCatalogueLoader` and the packaged
  catalogue record scan through `ClasspathCapabilityRegistryLoader`
  (`classpath*:authority-pro/catalogue-records/*.json`; available, empty: no
  catalogue record resource is packaged) and, for each of the five compiled
  first-party modules (`access`, `audit`, `identity`, `runtime`, `tenancy`),
  assembles the slice 3 `PackageFacts` from the compiled manifest and the
  scan: `packageId` `authority.f01.platform.<module>.package`,
  `moduleVersion` = manifest version, `manifestRef` = module id,
  `catalogueRecordRefs` = the registered catalogue ids of the scan under the
  module prefix (empty), `dependencyRefs` from `capabilities.requires`
  (`id@version`, empty), `compatibilityTupleRefs` empty (no packaged tuple
  source exists before P9), `uiContributionRefs` from `ui.contributions`
  (empty), `provenanceRef` blank (no provenance reference exists before P3),
  no claimed outcome or codes. The go fixes the exact expected code list:
  every module yields `REJECT` with the code list `PROVENANCE_MISSING` alone
  and the package id echoed (deterministic on repeat). It runs in the
  existing `check:backend` and the existing `backend` CI job: no workflow
  change, Maven plugin, dependency, package record file or resource,
  production code, Spring bean, startup scan, wiring, key or anchor;
  `TechnicalPackageValidator` is invoked directly by the test. Provenance
  stays unverified and unenforced and nothing is installed, activated,
  authorized, entitled or executed. Local `check:backend` passed on
  2026-12-21 with 364 unit/architecture/contract and 8 packaged tests (363
  before P8), Spotless, JaCoCo and architecture tests green; validation is
  local only (remote CI billing-blocked on 2026-12-21). P1–P7, P9 and P10
  remain recommended directions only, not authorized, and Level C is not
  exited.
- **P9 execution — compatibility tuple loader (EXECUTED 2026-12-21, bounded
  runtime implementation inside the existing `runtime` root):** executed under
  a separate explicit owner go naming P9 only and following the prepared P9
  direction. Delivered classes: `runtime.application.CompatibilityTupleRecordValidator`
  (pure fail-closed Java reading of the reference record dialect
  `authority-compatibility-tuple` `0.1.0` of `tools/level-c-records-validator.mjs`;
  collects bounded codes in reference order: `INVALID_RECORD`,
  `RECORD_OVERSIZED`, `PROHIBITED_CONTENT`, `UNKNOWN_FIELD`, `MISSING_FIELD`,
  `RECORD_VERSION_UNSUPPORTED`, `INVALID_VERSION`, `INVALID_IDENTIFIER`,
  `INVALID_ENUM`, `INVALID_FIELD`, `INVALID_REFERENCE`, `EVIDENCE_REQUIRED`,
  `INVALID_DATE`; required fields `tupleVersion`, `capabilityId`,
  `capabilityContractVersion`, `platformVersion`, `moduleVersion`,
  `manifestSchemaVersion`, `catalogueDialectVersion`, `outcome`, `evidenceRefs`
  and `recordedAt`, optional `dataSchemaVersion`; the six closed outcomes;
  evidence required for the four positive outcomes; identifier, version,
  reference and calendar-date grammar identical to the reference);
  `runtime.application.CompatibilityTupleAssembler` (single writer; entries
  sorted by source; raw bytes over 64 KiB rejected `RECORD_OVERSIZED`;
  malformed JSON, duplicate keys, trailing tokens and empty content rejected
  `MALFORMED_JSON`; non-object roots rejected `INVALID_RECORD`; conflicting
  outcomes for the same tuple combination reject every record of the group
  with `CONTRACT_INCOMPATIBLE` and no winner; identical combinations with the
  same outcome stay accepted; more than 4096 accepted tuples make the registry
  unavailable with `TUPLE_LIMIT_EXCEEDED`); immutable
  `runtime.application.CompatibilityTupleRegistry` (`tuples`, `results`,
  `unavailableReason`); `runtime.infrastructure.registry.ClasspathCompatibilityTupleLoader`
  scanning `classpath*:authority-pro/compatibility-tuples/*.json` (bounded read
  64 KiB + 1, strict duplicate detection, fail on trailing tokens, same-name
  resources keyed by URL so none hides another, unreadable set
  `TUPLES_UNREADABLE`, no partial fallback), wired as `@Bean
  compatibilityTupleRegistry` in `CapabilityRegistryConfiguration`. Facts are
  handed to `CompatibilityEvaluator`; nothing is installed, activated,
  authorized, entitled or executed. No tuple resource is packaged, so the
  packaged scan is available and empty and every query stays
  `COMPATIBILITY_UNTESTED`. Drift guard: `CompatibilityTupleDriftGuardTest`
  reads `tools/level-c-records-validator.mjs` and fails if the tuple field
  lists, outcome lists, format identity, size ceiling, identifier, version,
  reference and date patterns, prohibited-content patterns or bounded codes
  diverge from the Java reading; reference fixtures and edge cases are compared
  to the JS outputs. Test-only fixture resources under
  `backend/src/test/resources/authority-pro/compat-tuple-fixtures` and
  `compat-tuple-collision-a` / `compat-tuple-collision-b`. No schema file, HTTP
  surface, health indicator, cache, storage, grant, `CapabilityReadModel`
  change or compatibility view, new root, edge, named export, manifest field,
  migration, dependency, packaged resource, workflow change, Maven plugin, CI
  wiring, key or anchor; no key, secret or credential action. Local
  `check:backend` passed on 2026-12-21 with 385 unit/architecture/contract and
  8 packaged tests (364 before P9; 21 new: 8 record validator, 6 assembler, 3
  loader, 4 drift guard), Spotless, JaCoCo and architecture tests green;
  validation is local only (remote CI billing-blocked on 2026-12-21). P1–P7 and
  P10 remain recommended directions only, not authorized, and Level C is not
  exited.
- **P10 execution — inert UI contribution projection without any loader
  (EXECUTED 2026-12-21, owner-delegated design decisions):** executed under a
  separate explicit owner go naming P10 only. Backend: `InventoryController`
  now also reads the startup `CapabilityRegistry` and exposes registered
  contributions as `uiContributions` (`id`, `kind`, `routeKey`, `permission`,
  `moduleId`; no digest, no URL) on the existing protected
  `GET /api/v1/platform/inventory` response — the API contract change named by
  the go; an unavailable capability registry fails closed with the existing
  `INVENTORY_UNAVAILABLE` 503 problem, never a partial payload. Frontend:
  Angular routes stay statically compiled; a closed compiled key-to-route table
  (`core/ui/ui-contributions.ts`) maps the five shell route keys `overview`,
  `inventory`, `audit`, `tenants` and `preferences` to their compiled paths; a
  navigation contribution with a known key and a granted permission renders its
  compiled entry, an entry whose permission is absent is hidden, any other key
  is ignored and reported (bounded `console.warn` plus the
  `Shell.ignoredRouteKeys` signal) and never becomes a route; nothing loads
  code (ADR-0008); `InventoryService.ensureLoaded` loads the inventory once per
  active scope for the shell, the overview uses it and the inventory page keeps
  its explicit refresh. With the five manifests declaring empty contributions
  the navigation is unchanged; no manifest content changed, no route guard or
  backend authorization changed. Decisions taken owner-delegated on 2026-12-21:
  field name `uiContributions` on the existing response; minimal projection
  without digest; fail-closed 503 when the registry is unavailable; the five
  route keys above; unknown keys reported through `console.warn` and the shell
  signal. Tests: backend `InventoryControllerTest` 5 tests (3 existing updated,
  2 new); frontend new `ui-contributions.spec.ts` (5 tests) plus
  `shell.spec.ts` (8), `inventory.service.spec.ts` (9) and `overview.spec.ts`
  (7) updated; the OpenAPI payload schema is updated. No new HTTP endpoint,
  health indicator, schema file, migration, dependency, packaged resource,
  manifest field, route, loader, script/DSL execution or grant; local
  `check:backend` 387 unit/architecture/contract and 8 packaged tests green,
  frontend 124 unit tests across 17 files with lint and format green;
  validation is local only (remote CI billing-blocked on 2026-12-21);
  P1–P7 remain recommended directions only, not authorized, and Level C is not
  exited.
- **P3 execution — release signing procedure (EXECUTED 2026-12-21, offline
  tool and public-vector drift guard):** executed under a separate explicit
  owner go naming P3 only and following the prepared P3 direction. Delivered
  `tools/release-provenance-sign.mjs`, import-free (Node built-ins through
  `process.getBuiltinModule`, no dependency), invoked offline as `node
  tools/release-provenance-sign.mjs sign --request <abs> --private-key <abs>
  --out-dir <abs>`. It reproduces the slice 4 decision 4 encoding
  (length-prefixed fields, domain tags `authority-pro/level-c/provenance-statement/0.1.0`
  and `authority-pro/level-c/package-subject/0.1.0`, sorted reference lists,
  `sha256:` subject digest, statement payload of eleven fields in verifier
  order). The request file is a closed six-field record (`packageFacts` with
  the eight package fact fields, `trustLevel`, `artefactDigest`,
  `releaseEvidenceRef`, optional `ownerApprovalRef` required for
  `approved-module-package`, `issuedAt` canonical UTC seconds not in the
  future); `statementVersion` `0.1.0`, `statementRef` = `provenanceRef`,
  `subjectDigest` and `keyId` (SHA-256 hex of the SPKI DER public key) are
  derived, never taken from the request. The private key is Ed25519 only,
  read from an operator-supplied absolute path outside the repository
  (regular file, not a symbolic link, bounded 16 KiB); any other algorithm is
  refused `KEY_ALGORITHM`. The tool refuses when `CI` is set
  (`CI_SIGNING_REFUSED`), refuses malformed, unknown, incomplete,
  prohibited-content or oversized inputs with bounded codes, and never
  prints or logs key or signature material: stdout is one bounded line
  `RELEASE_PROVENANCE_SIGNED packageId=... keyId=... trustLevel=...
  statement=<path> signature=<path>`, stderr only `RELEASE_PROVENANCE_REFUSED
  <bounded code>`, exit 2 on refusal. It writes two witness files outside the
  package, `provenance-statement.json` and `provenance-signature.json`
  (`algorithm` `Ed25519`, base64 `value`), into an existing absolute output
  directory with exclusive creation and no overwrite (`OUTPUT_EXISTS`),
  removing a partial first file if the second write fails; the tool never
  touches the package, the application host or CI. Drift guard:
  `tools/release-provenance-sign.test.mjs` (12 tests: independent encoding
  oracle, deterministic signing, approval rule, closed-shape and date
  refusals, prohibited content and size ceilings, key path and type refusals,
  exclusive witness writing, CLI and CI refusal with no key or signature
  material printed, import-free source check, committed vectors) and
  `ReleaseProvenanceSigningDriftGuardTest` (4 tests, package
  `com.authoritypro.registry`). The committed vectors under
  `backend/src/test/resources/authority-pro/release-provenance-vectors/`
  (`platform-first-party.json`, `approved-module-package.json`, test
  resources only, never packaged) hold public material, signature, package
  facts, anchor and approval only and were produced with discarded ephemeral
  keys generated in memory and never stored; they verify `VERIFIED` under the
  Java `ProvenanceVerifier` (deterministically on repeat), a tampered
  statement yields `UNTRUSTED` with `SIGNATURE_INVALID`, and the tool's
  domains, version, trust levels, field lists and prohibited markers are
  compared to the Java verifier source. Decisions taken owner-delegated on
  2026-12-21: CLI `sign` with the three absolute path flags; closed request
  field set with derived statement identity fields; witness file names
  `provenance-statement.json` and `provenance-signature.json`; public
  verification vectors shipped as backend test resources only. No real key,
  anchor, signature or signed artefact, no key ceremony, no anchor file, no
  release gate, no production code, endpoint, health indicator, schema file,
  migration, dependency, packaged resource, workflow change, Maven plugin or
  CI wiring; no key, secret or credential action. Local `npm test` passed on
  2026-12-21 with 395/395 tool tests (383 before P3; 12 new) and local
  `check:backend` with 391 unit/architecture/contract and 8 packaged tests
  (387 before P3; 4 new), Spotless, JaCoCo and architecture tests green;
  validation is local only (remote CI billing-blocked on 2026-12-21). P1, P2
  and P4–P7 remain recommended directions only, not authorized, and Level C
  is not exited.
- **P2 execution — trust anchor source and custody (EXECUTED 2026-12-21,
  platform anchor file, offline validator and public-anchor drift guard):**
  executed under a separate explicit owner go naming P2 only and following
  the prepared P2 direction. Delivered one platform-owned, reviewed,
  git-tracked anchor file `release/trust-anchors.json` at the repository
  root, outside every package and not packaged as a runtime resource
  (committed with `trustAnchorsVersion` `0.1.0` and an empty `anchors` list:
  no key ceremony is authorized and no real anchor exists), and one
  import-free, read-only validator `tools/release-trust-anchors.mjs` invoked
  offline as `node tools/release-trust-anchors.mjs validate [--file <abs>]`
  (default target the platform file). The document is a closed two-field
  record (`trustAnchorsVersion`, `anchors`); each anchor is the closed
  seven-field `TrustAnchor` fact (`keyId`, `algorithm`, `publicKey`,
  `trustLevel`, `status`, `notBefore`, `notAfter`) in the Java record
  component order. The validator is fail-closed with bounded codes: version
  mismatch `ANCHORS_VERSION_UNSUPPORTED`; closed root or anchor fields
  `UNKNOWN_FIELD` / `MISSING_FIELD` / `INVALID_RECORD`; up to 256 anchors
  (`SIZE_LIMIT_EXCEEDED`); prohibited markers on the textual anchor fields
  (`UNSUPPORTED_PACKAGE_CONTENT`); anchor algorithm `Ed25519` only, trust
  level `platform-first-party` or `approved-module-package` (one anchor
  vouches for exactly one level), status `active` or `revoked`, keyId lower
  hex SHA-256 recomputed from the canonical base64 SubjectPublicKeyInfo DER
  of an Ed25519 key, canonical UTC-second `notBefore`, optional `notAfter`
  not before `notBefore` — each violation `TRUST_ANCHOR_INVALID`; each keyId
  appears once in the file (`TRUST_ANCHOR_INVALID` on any duplicate); and
  per trust level consecutive anchor windows must overlap or touch, so a
  rotation adds the new anchor before the old one's `notAfter`
  (`ROTATION_GAP`). Revocation is a reviewed commit setting `status:
  revoked` (slice 4 observation 9); no configuration property, environment
  variable, endpoint or runtime input adds an anchor, and the tool accepts
  only an absolute regular file inside the repository (bounded 64 KiB). It
  is read-only and prints one bounded line `RELEASE_TRUST_ANCHORS_VALID
  version=... anchors=N active=A revoked=R file=<abs>`, stderr only
  `RELEASE_TRUST_ANCHORS_REFUSED <bounded code>`, exit 2 on refusal. Nothing
  reads the file at startup: enforcement, gate wiring and runtime loading
  remain out of scope (P1 and P4 not authorized). Drift guard:
  `tools/release-trust-anchors.test.mjs` (11 tests: platform file empty and
  public-only, fixtures coherent with the P3 vectors, closed shape and
  bounds, fail-closed anchor facts, prohibited content and size ceilings,
  unique keys and continuous rotation windows, shared invalid fixtures, file
  path containment, CLI read-only output and refusals, import-free and
  read-only source check, public-only committed fixtures) and
  `ReleaseTrustAnchorsDriftGuardTest` (6 tests, package
  `com.authoritypro.registry`). Test-only fixture resources under
  `backend/src/test/resources/authority-pro/trust-anchor-fixtures/` hold
  public anchor material only, reusing the public keys of the P3 vectors:
  `valid-two-levels.json` verifies both P3 vectors `VERIFIED` under the Java
  `ProvenanceVerifier`, `revoked.json` yields `UNTRUSTED` with
  `TRUST_ANCHOR_REVOKED`, `out-of-window.json` yields
  `TRUST_ANCHOR_OUT_OF_WINDOW`, and `invalid-public-key-mismatch.json`,
  `invalid-algorithm.json`, `invalid-base64.json` and `invalid-window.json`
  each yield `TRUST_ANCHOR_INVALID` in Java and are refused
  `TRUST_ANCHOR_INVALID` by the tool. Decisions taken owner-delegated on
  2026-12-21: file path `release/trust-anchors.json` with closed fields
  `trustAnchorsVersion` and `anchors`; anchor entry shape equal to the Java
  `TrustAnchor` record; duplicate keyIds refused in the canonical file;
  continuous per-level rotation windows (`ROTATION_GAP`); public anchor
  fixtures shipped as backend test resources only. No real key, anchor,
  signature or signed artefact, no key ceremony, no private key handling, no
  release gate, no runtime or startup wiring, no production code, endpoint,
  health indicator, schema file, migration, dependency, packaged resource,
  workflow change, Maven plugin or CI wiring; no key, secret or credential
  action. Local `npm test` passed on 2026-12-21 with 406/406 tool tests (395
  before P2; 11 new) and local `check:backend` with 397
  unit/architecture/contract and 8 packaged tests (391 before P2; 6 new),
  Spotless, JaCoCo and architecture tests green; validation is local only
  (remote CI billing-blocked on 2026-12-21). P1 and P4–P7 remain recommended
  directions only, not authorized, and Level C is not exited.
- **P4 execution — artefact digest observation and gate wiring (EXECUTED
  2026-12-21, owner-run release verification gate outside the application
  runtime path):** executed under one explicit owner go of 2026-12-21
  chaining P1–P7, in the dependency order P4, P5, P1, P6, P7. Delivered one
  owner-run release gate, `com.authoritypro.release.ReleaseVerificationGate`,
  in the backend main sources under a root-level package outside
  `com.authoritypro.platform` (so invisible to the Modulith and ArchUnit scans
  over `com.authoritypro.platform`), a plain `main` without Spring — no bean,
  no startup scan, no Spring context, no property, no environment variable, no
  bypass and no report-only mode — read-only and launched with the built
  artefact on its classpath: `java
  -Dloader.main=com.authoritypro.release.ReleaseVerificationGate -cp <built
  jar> org.springframework.boot.loader.launch.PropertiesLauncher --repository
  <abs> --request <abs>` (CLI accepts only `--repository` and `--request`,
  exactly four arguments in any order; checked from the built jar on
  2026-12-21: `RELEASE_REFUSED ARGUMENTS_INVALID`, exit 2). The artefact digest
  is the SHA-256 of the built artefact file bytes, streamed by the gate from
  the file inside a 512 MiB bound, and is never taken from the artefact, a
  descriptor or the statement. The gate reads one closed request record
  (`requestVersion` `0.1.0`, the eight-field `packageFacts`, absolute regular
  `artefactFile`, `statementFile` and `signatureFile` paths read strict JSON,
  canonical UTC-second `evaluatedAt`), loads the compiled module catalogue
  (`ClasspathModuleCatalogueLoader`) and the available registry scan
  (`ClasspathCapabilityRegistryLoader`) from the artefact on its classpath,
  and hands the caller-supplied facts to the single Java `ProvenanceVerifier`
  as `VerificationInput`; no second verifier, Maven plugin, dependency,
  workflow change or CI job. Supporting readers live beside the gate:
  `ReleaseAnchorFile` (the P2 anchor rules, including continuous rotation
  windows `ROTATION_GAP`), `ReleaseApprovalRecords` (P5) and `ReleaseLedger`
  (P6); refusals carry bounded uppercase codes (`ReleaseGateException`).
- **P5 execution — owner approval recording place (EXECUTED 2026-12-21,
  static git-tracked evidence):** delivered the reviewed, git-tracked
  directory `release/approvals/` at the repository root (committed with
  `.gitkeep` only; no approval record exists). `ReleaseApprovalRecords` reads
  its `*.json` files (`APPROVALS_DIR_NOT_A_DIRECTORY`, `APPROVALS_DIR_UNREADABLE`,
  at most 256 records `SIZE_LIMIT_EXCEEDED`, each regular non-symlink file
  bounded 16 KiB `APPROVAL_FILE_NOT_A_FILE` / `APPROVAL_FILE_BOUNDS` /
  `APPROVAL_FILE_UNREADABLE`, strict JSON `APPROVAL_INVALID_JSON`, closed
  fields `UNKNOWN_FIELD` / `MISSING_FIELD` / `INVALID_RECORD`): one immutable
  record per `approvalRef`, `packageId` (catalogue id) `moduleVersion`
  (three-part version) `subjectDigest` (`sha256:` plus 64 lowercase hex) and
  `approvedAt` (canonical UTC second), each violation `APPROVAL_INVALID`, a
  duplicate `approvalRef` `APPROVAL_DUPLICATE`. The records are handed to the
  verifier as caller-supplied facts; an absent directory yields no approval
  and the verifier then answers `OWNER_APPROVAL_MISSING`. Nothing is written at
  runtime — no database table, event, outbox, log, endpoint or runtime
  authoring — so ADR-0006 stays unresolved and is not engaged and Audit
  ownership is unchanged. A withdrawal is a reviewed commit removing the
  record before the next release; history stays in git. An approval never
  lives inside the package it approves and never grants a permission,
  entitlement or activation.
- **P1 execution — enforcement of `VERIFIED` (EXECUTED 2026-12-21, with the
  §8 amendment recorded in ADR-0035 §4):** the release verification gate is
  the single enforcement point and admits only when `ProvenanceVerifier`
  returns `VERIFIED` with no code and no rollback code applies: stdout
  `RELEASE_ADMITTED packageId=... trustLevel=... keyId=... artefactDigest=sha256:...`
  and exit 0; any refusal prints `RELEASE_REFUSED codes=<sorted bounded codes,
  CSV>` on stderr and exits 2, and invalid arguments or unreadable or
  malformed request, statement, signature, anchor, approval or ledger files
  print `RELEASE_REFUSED <bounded code>` on stderr and exit 2 (any unexpected
  runtime failure `INTERNAL_ERROR`). The §8 words "not registered" are amended
  for the single compiled deployable to "not admitted into a releasable
  artefact", recorded in ADR-0035 §4 under the explicit owner go of 2026-12-21
  that names P1: the enforcement point is the owner-run release verification
  gate, outside the application runtime path; no startup registration gate
  exists and nothing changes in the application path, revisited only if
  separately delivered packages are ever admitted (Level H); no report-only
  mode, switch, property, environment variable or bypass. An admission never
  means safe, registered, installed, activated, authorized, entitled or
  executable. Code is `backend/src/main/java/com/authoritypro/release/ReleaseGateException.java`
  and `ReleaseVerificationGate.java`.
- **P6 execution — rollback and downgrade detection (EXECUTED 2026-12-21,
  release ledger and bounded code `PROVENANCE_ROLLBACK`):** delivered the
  reviewed, git-tracked release ledger `release/release-ledger.json` at the
  repository root (committed with `releaseLedgerVersion` `0.1.0` and an empty
  `entries` list; no package has been released). `ReleaseLedger` reads it
  fail-closed (`LEDGER_MISSING`, `LEDGER_NOT_A_FILE`, `LEDGER_BOUNDS`,
  `LEDGER_INVALID_JSON`, `LEDGER_INVALID`, `LEDGER_VERSION_UNSUPPORTED`,
  closed root fields `releaseLedgerVersion` and `entries`, closed entry fields
  `packageId`, `moduleVersion`, `subjectDigest` in the closed-field vocabulary
  `UNKNOWN_FIELD` / `MISSING_FIELD` / `INVALID_RECORD`, at most 256 entries
  `SIZE_LIMIT_EXCEEDED`, unique package ids). When the ledger records a
  released version for the statement's package id, a lower module version, or
  the same version with another subject digest, is refused
  `PROVENANCE_ROLLBACK`: a new bounded code declared on `ProvenanceVerifier`
  beside the slice 4 closed code set and added by the gate from
  `ReleaseLedger.rollbackCodes`; the pure verifier reads no ledger. Version
  ordering compares the three numeric components for this check only and is
  never used for dependency resolution, which stays exact-only. The ledger is
  updated by a reviewed commit after a release; the gate is read-only, and no
  runtime detection, storage or external append-only reference is claimed.
- **P7 record — third-party packages (REAFFIRMED NOT ADMITTED 2026-12-21,
  nothing implemented):** reaffirmed under the same owner go; no third trust
  level, anchor class, upload, marketplace or installer is designed or
  implemented. `TRUST_LEVEL_NOT_ADMITTED` stays the only answer; the subject
  belongs to Level H and reopens only by a new ADR.
- **P4, P5, P1, P6 and P7 tests and local evidence (2026-12-21):**
  `ReleaseVerificationGateTest` in package `com.authoritypro.registry`
  (8 tests, ephemeral test key pair and temporary repository only): (1)
  admission of a verified `platform-first-party` artefact with the digest
  observed from its bytes and an exact `RELEASE_ADMITTED` line, re-run equal;
  (2) refusal `ARTEFACT_DIGEST_MISMATCH` after the artefact bytes change after
  signing; (3) `approved-module-package` refused `OWNER_APPROVAL_MISSING`,
  admitted with a matching approval record, refused `OWNER_APPROVAL_MISMATCH`
  with another subject, refused `OWNER_APPROVAL_MISSING` after withdrawal;
  (4) invalid anchor files `ANCHORS_VERSION_UNSUPPORTED`, `ROTATION_GAP` and
  `UNKNOWN_FIELD`; (5) ledger downgrade `PROVENANCE_ROLLBACK`, same version
  with another digest `PROVENANCE_ROLLBACK`, higher version admitted; (6)
  `LEDGER_MISSING` and `LEDGER_INVALID_JSON`; (7) CLI exit codes, bounded
  stdout/stderr and no public-key material printed; (8) vocabulary drift
  against the Java verifier and `tools/release-trust-anchors.mjs`, gate
  package outside `com.authoritypro.platform`, and source checks for no
  `getenv`, no `System.getProperty`, no `@Component` or `@Bean`, no `--force`
  or `--report` option and no packaged runtime anchor resource. Decisions
  taken owner-delegated on 2026-12-21: gate package
  `com.authoritypro.release` outside the five roots; request record shape and
  bounded codes; approvals directory `release/approvals/` with one closed
  five-field record per file; ledger path `release/release-ledger.json`
  committed empty; rollback code name `PROVENANCE_ROLLBACK`; fail-closed
  reading when the ledger file is missing or invalid. No real key, anchor,
  signature or signed artefact, no key ceremony, no private key handling, no
  startup read, no production runtime wiring, no new dependency, HTTP
  endpoint, health indicator, schema file, manifest change, migration,
  packaged resource, workflow change, Maven plugin or CI wiring; the anchor
  file, the approvals directory and the ledger stay outside the packaged
  artefact. Local `check:backend` passed on 2026-12-21 with 405
  unit/architecture/contract tests (397 before; 8 new) and 8 packaged tests,
  Spotless, JaCoCo and architecture tests green; the local tool suite stays
  406/406 tool tests (no `tools/` change); validation is local only (remote
  CI billing-blocked on 2026-12-21). Level C exit was recorded on 2026-12-22
  (owner decision, option A of the exit decision brief: bounded-implementation
  level with the named limits of that brief §3), and the eight contracts stay
  `À CONCEVOIR` as full contracts.
- **Forbidden in every slice:** hot-loaded code (ADR-0008), script or DSL
  execution (ADR-0009), a second durable mechanism while ADR-0006 is
  unresolved, any change to manifest `0.1.0`, the five roots, the single edge,
  permissions, audit, tenancy or RLS, any main-database migration (main stays
  at V1), and any grant from a record, registry entry or package.
- **Gate per slice:** separate explicit owner go naming the slice; local
  evidence recorded before the next slice is proposed.
- **Exit:** blueprint §23 Level C exit evidence stayed unmet until the owner
  decision of 2026-12-22 recorded the exit at bounded-implementation level with
  the named limits of the exit decision brief §3 (§10); this sketch is not
  exit evidence.

**Slice 1–4 audit repair (owner instruction 2026-12-19, no new scope).** Under
the owner instruction to audit everything, fix and repair it, the classes of
the executed slices 1–4 were reviewed line by line and nine bounded defects
were fixed inside those classes, with nine new tests (two in
`TechnicalPackageValidatorTest`, one in `CompatibilityEvaluatorTest`, one in
`LifecyclePlanEvaluatorTest`, one in `CatalogueRecordValidatorTest`, two in
`DependencyResolverTest`, one in `ClasspathCapabilityRegistryLoaderTest`, one
in `ProvenanceVerifierTest`): (1) a claimed `REJECT` code list is copied only
for entries matching the bounded uppercase code grammar, anything else stays
`INVALID_RECORD`; (2) catalogue-id length is bounded (128, the maximum valid
id) and checked before any regex runs, so a long id can no longer exhaust the
stack in the validator, compatibility evaluator, lifecycle evaluator, package
validator or provenance verifier; (3) the classpath registry loader keys
same-name resources by URL instead of silently overwriting one with the
other, so two records sharing a file name both reach the assembler and are
rejected `CAPABILITY_AMBIGUOUS`; (4) public records accept null list elements
in their immutable copies and the validators reject them with a bounded code
instead of throwing (`List.copyOf` threw); (5) the package validator
validates tuple facts with the evaluator's own tuple rule, so a malformed
tuple cannot satisfy a tuple reference; (6) a reference list longer than 256
entries is rejected with `SIZE_LIMIT_EXCEEDED` alone and its entries are not
iterated by the grammar checks; (7) the validator's blank check strips the
Unicode spaces and BOM that the test-only JavaScript reference strips, so
both agree; (8) dependency cycle detection no longer recurses (iterative
Kosaraju over strongly connected components) and a self-dependency is
reported as `DEPENDENCY_CYCLE`; (9) the version grammar shared by the package
validator, compatibility evaluator and provenance verifier rejects leading
zeros like the JavaScript reference, and the provenance subject digest
returns `null` on a null reference element (`SUBJECT_DIGEST_MISMATCH`) instead
of throwing. Two test-only fixture resources (`registry-collision-a/same.json`
and `registry-collision-b/same.json` under
`backend/src/test/resources/authority-pro/`) support the loader test. Left as
designed: compatibility and lifecycle results echo the request identifier;
registries may be built by hand for internal evaluation; duplicate detection
considers only records that passed validation (slice 1); the package
validator does not compare the package `moduleVersion` to a catalogue record
(no slice 3 rule). Local `check:backend` then passed with 363
unit/architecture/contract and 8 packaged tests, Spotless, JaCoCo and
architecture tests green; validation is local only (remote CI stays
billing-blocked on 2026-12-19). The repair adds no scope, no root, edge, named
export, manifest field, HTTP surface, health indicator, schema file,
migration, dependency, packaged resource, Spring bean, startup scan, wiring,
key or anchor; the design baseline and the Level C status are unchanged.

## 13. What this document does not authorize

No code, schema file, runtime validator, descriptor loader, registry writer,
resolver, lifecycle engine, compatibility checker, UI contribution loader,
trust verification, package validator, endpoint, storage, migration, container,
database, backup, drill, CI or deployment action. Manifest `0.1.0`, the five
roots, permissions, audit, tenancy and RLS are unchanged. The main database
stays at V1 (D4 option A); H09 stays formally re-scoped (D1 option B);
Standard/PITR stays inactive (D3 option A); real-volume acceptance stays
withheld (D2 option A). The test-only Level C tooling of 2026-12-17 under
`tools/` is not extended, imported or authorized for runtime use by this
document; slice 0 of §12 (2026-12-18) stays test-only under `tools/` and
authorizes nothing beyond the explicit owner go that named it. Slice 1 of §12
(2026-12-18) stays bounded to the startup validation and registration
projection inside the existing `runtime` root described in its execution
record; slice 2 of §12 (2026-12-18) stays bounded to the read-only dependency
resolution, lifecycle-plan evaluation and internal query port inside the
existing `runtime` root described in its execution record; slice 3 of §12
(2026-12-19) stays bounded to the read-only compatibility evaluation and pure
package validation inside the existing `runtime` root described in its
execution record, with provenance presence only and no build/CI wiring; slice
4 of §12 (2026-12-19) stays bounded to the pure provenance verification inside
the existing `runtime` root described in its execution record: it ships no
trust anchor, signing tool or signed artefact, gates no registration, is wired
nowhere and authorizes no key, secret or credential action of any kind beyond
the ephemeral in-memory test key pairs named in its go. The post-sketch design
preparations P1–P10 of §12 (2026-12-19) were recommended directions only: by
themselves they authorize no release gate, trust anchor file, key ceremony,
signing tool, approval record, release ledger, contract test, tuple loader,
frontend change or manifest content change; each was later executed or
reaffirmed under a separate or chained explicit owner go recorded in §12. The
slice 1–4 audit repair of §12 (2026-12-19)
touches only the classes, tests and test-only fixture resources of the
executed slices and authorizes no further scope. The P8 execution record of
§12 (2026-12-21) stays test-only: one test class in the existing backend test
phase, with no production code, dependency, workflow change, package record
file or resource. The P9 execution record of §12 (2026-12-21) stays bounded to
the tuple loader inside the existing `runtime` root: record validator,
assembler, immutable registry, startup classpath scan, bean and drift guard
test, with no packaged tuple resource, schema file, HTTP surface, health
indicator, cache, storage, grant or `CapabilityReadModel` compatibility view;
P1–P7 and P10 remain recommended directions only and authorize nothing at that
point. The P10 execution record of §12 (2026-12-21) stays bounded to the inert
UI contribution projection: the `uiContributions` field on the existing
protected inventory response and the closed compiled key-to-route table in the
Angular frontend, with no loader, no dynamic route, no route opening, no
manifest content change and no authorization change; P1–P7 remained
recommended directions only and authorized nothing at that point. The P3
execution record of §12 (2026-12-21) stays bounded to the offline release
signing tool under `tools/`, its Node tests and the Java drift guard over
public verification vectors produced with discarded ephemeral keys: no real
key, anchor, signature or signed artefact, no release gate, no enforcement,
no CI signing, no key ceremony, no production code, no packaged resource and
no manifest content change; P1, P2 and P4–P7 remained recommended directions
only and authorized nothing at that point. The P2 execution record of §12
(2026-12-21) stays bounded to the platform trust anchor file
`release/trust-anchors.json` (committed empty), the offline read-only anchor
validator under `tools/`, its Node tests and the Java drift guard over
public anchor fixtures reusing the P3 public keys: no real anchor, no key
ceremony, no private key handling, no runtime loading, no release gate, no
enforcement, no production code, no packaged resource and no manifest
content change; P1 and P4–P7 remained recommended directions only and
authorized nothing at that point. The P4, P5, P1, P6 and P7 execution records
of §12 (2026-12-21) stay bounded to the owner-run release verification gate
outside the application runtime path: `com.authoritypro.release` readers and
gate, the §8 amendment recorded in ADR-0035 §4, the bounded
`PROVENANCE_ROLLBACK` code added to the verifier vocabulary, the empty
committed anchor file still read only by the gate, the empty committed
approvals directory, the empty committed release ledger, one backend test
class and its temporary fixtures; no real key, anchor, signature or signed
artefact, no key ceremony, no private key handling, no startup registration
gate, no runtime enforcement, no runtime writing, no new dependency, HTTP
endpoint, health indicator, schema file, migration, packaged resource,
workflow change, Maven plugin or CI wiring, and no manifest content change.
The Level C exit (owner decision 2026-12-22, option A of
`docs/18-LEVEL-C-EXTENSIBILITY/01-LEVEL-C-EXIT-DECISION-BRIEF.md`) is recorded
at bounded-implementation level with the named limits of that brief §3; it
authorizes no code, key, secret, ceremony, deployment, migration, manifest
change or CI change and does not open Level D by itself. The eight contracts
stay `À CONCEVOIR` as full contracts.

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
- `docs/adr/ADR-0035-level-c-extensibility-contracts.md`
