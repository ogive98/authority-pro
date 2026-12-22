# ADR-0035 — Level C extensibility contracts (design baseline only)

**Decision status:** ACCEPTED (design only) 2026-12-17 — owner-delegated
decision on 2026-12-17; acceptance authorizes no code, schema file or runtime
artifact.  
**Capability status:** PARTIALLY IMPLEMENTED BY BOUNDED SLICES 0, 1, 2, 3 AND
4 (2026-12-18/19) — slice 0 is test-only tooling under `tools/`; slice 1 adds,
inside the existing `runtime` root only, the fail-closed runtime validator of
catalogue records, the startup classpath scan and the single-writer capability
registration projection (`CatalogueRecordValidator`, `CapabilityRegistry`,
`CapabilityRegistryAssembler`, `ClasspathCapabilityRegistryLoader`,
`CapabilityRegistryConfiguration`); slice 2 adds, still inside the existing
`runtime` root only, read-only exact-only dependency evaluation
(`DependencyResolver`), closed-table lifecycle-plan evaluation
(`LifecyclePlanEvaluator`) and the internal read-only query port
(`CapabilityReadModel`, bean in `CapabilityRegistryConfiguration`); slice 3
adds, still inside the existing `runtime` root only and with no wiring,
read-only exact-only version compatibility evaluation over caller-supplied
tuple facts (`CompatibilityEvaluator`) and pure technical package validation
(`TechnicalPackageValidator`, presence-only provenance); slice 4
adds, still inside the existing `runtime` root only and with no wiring, pure
read-only provenance verification over caller-supplied facts
(`ProvenanceVerifier`: detached Ed25519 signature through the JDK,
caller-supplied trust anchors, none shipped). Post-sketch preparations P1–P10
were then executed or reaffirmed on 2026-12-21: offline release signing tool
and public verification vectors (P3), empty platform trust anchor file and
read-only anchor validator (P2), owner-run release verification gate outside
the application runtime path with owner approval records and release ledger
and bounded code `PROVENANCE_ROLLBACK` (P4, P5, P1, P6), third-party packages
reaffirmed not admitted (P7), test-only compiled-package contract test (P8),
startup compatibility tuple loader with no packaged tuple resource (P9) and
inert UI contribution projection with no loader (P10). No trust enforcement at
registration, real key, anchor, signature or signed artefact, UI route loader,
lifecycle executor, cache, grant or packaged catalogue record or compatibility
tuple resource exists; the anchor file, the approvals directory and the ledger
are committed empty; every slice of the plan sketch and every preparation
P1–P10 are executed or reaffirmed; all eight contracts stay `À CONCEVOIR` as
full contracts. Level C exit is recorded at bounded-implementation level on
2026-12-22 (owner decision, option A of
`docs/18-LEVEL-C-EXTENSIBILITY/01-LEVEL-C-EXIT-DECISION-BRIEF.md`) with the
named limits of that brief §3.  
**Proposal date:** 2026-12-17.  
**Proposal owner:** Architecture governance maintainers.  
**Decision authority:** Project owner (N1 architecture; owner-delegated
instruction of 2026-12-17 covering the next batch of recommended design
decisions).  
**Governance level:** N1.  
**Source principles:** [Global blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md) §23
(Level C exit evidence); [extension contract register](../16-GLOBAL-PLATFORM-BLUEPRINT/EXTENSION-CONTRACT-REGISTER.md) §11;
[Platform Constitution](../00-GOVERNANCE/PLATFORM-CONSTITUTION.md).  
**Related decisions:** [ADR-0029](ADR-0029-registry-consolidation.md) (single registry
authority); [ADR-0030](ADR-0030-catalogue-ucc-separation.md) (catalogue and UCC
dialect); [ADR-0032](ADR-0032-entitlement-license-flag-permission.md) (separate
entitlement, license, flag, permission gates);
[ADR-0034](ADR-0034-business-module-composition-root.md) (business composition
root); [ADR-0008](ADR-0008-plugin-runtime.md) (no hot-loaded code) and
[ADR-0009](ADR-0009-script-engine.md) (no script or DSL execution).  
**Dependencies:** Level B exit at design level only (2026-12-17,
[overview](../17-LEVEL-B-CONTRACTS/00-LEVEL-B-DESIGN-OVERVIEW.md) §3); the
test-only catalogue validator `tools/catalogue-record-validator.mjs` (2026-12-17).  
**Approval evidence:** Owner-delegated instruction of 2026-12-17 asking for the
next batch of recommended design decisions without blocking; recorded in the
[closure decision brief](../15-FOUNDATION-9.5/CLOSURE-DECISION-BRIEF.md) §6.1
item 12 and mirrored in the [Level C contract design](../18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md).

## 1. Context and problem

Blueprint §23 names the Level C exit evidence as eight items: governed
descriptors, capability registration, dependency resolution, lifecycle plan,
version compatibility, UI contribution, trust boundary and technical package
validation. Level B was recorded as exited at design level only on 2026-12-17.
A Level C implementation would touch descriptor loading, the registry writer,
dependency checks and trust decisions — all areas where the foundation's
closed rules (five roots, single edge, frozen manifest `0.1.0`, no hot-loaded
code, no DSL, Access as single authorization authority, main database at V1)
could be weakened if work started without a fixed design baseline. The
problem is therefore to fix the Level C contracts as a reviewable design
baseline before any implementation is considered, without authorizing any
code.

## 2. Decision

Accept, as **design baseline only**, the eight Level C contracts recorded in
the [Level C contract design](../18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md)
§2–§9:

| Contract | Reference |
|---|---|
| Governed descriptors | Level C contract design §2 |
| Capability registration | §3 |
| Dependency resolution | §4 |
| Lifecycle plan | §5 |
| Version compatibility | §6 |
| UI contribution | §7 |
| Trust boundary | §8 |
| Technical package validation | §9 |

Key design points accepted with the baseline:

1. Descriptors are static, build-time, closed-schema artefacts scanned from the
   classpath at startup; manifest `0.1.0` and the catalogue dialect
   `authority-catalogue-record` `0.1.0` are reused, never redefined.
2. Registration has one writer (Runtime) and three states
   (`declared -> validated -> registered`); it never is a grant and never
   proves an implemented handler.
3. Dependency resolution is `exact-only` on acyclic graphs with deterministic
   diagnostics; no live solver is authorized.
4. Lifecycle plans reuse the nine metadata lifecycle states of the dialect;
   transitions are metadata only and never delete data or activate a path.
5. Version compatibility applies the six states to recorded tuples only;
   untested tuples are not compatible.
6. The UI contribution contract reuses the frozen manifest
   `ui.contributions[]` entry: kind `navigation` only, `routeKey` a symbolic
   key of a statically compiled route, `permission` a declared permission that
   hides the entry when absent and never authorizes.
7. Trust is never self-granted by a descriptor or package; provenance comes
   from the platform release process and recorded owner approval; anything
   unverified fails closed.
8. Technical package validation is a build-time check yielding `PASS` or
   `REJECT` with codes; `PASS` never means installed, activated, authorized,
   entitled or executable.

## 3. Scope, non-scope and ownership

In scope: the design baseline of the eight contracts, their binding invariants
and their open items before any implementation. Out of scope: any code, schema
file, runtime validator, descriptor loader, registry writer, resolver,
lifecycle engine, compatibility checker, UI loader, trust verification,
package validator, endpoint, storage or migration; any change to manifest
`0.1.0`, the five roots, the single edge, permissions, audit, tenancy or RLS;
the main database (stays at V1); H09 (stays re-scoped); Standard/PITR (stays
inactive); real-volume acceptance (stays withheld). Access remains the single
authorization authority; Audit remains the single critical-audit owner.

## 4. Consequences

- Level C has an accepted design baseline to implement from when the owner
  gives a separate explicit go naming the Level C implementation scope.
- Until the owner decision of 2026-12-22 below, Level C remained **not exited**;
  nothing in this ADR or in the design document is exit evidence in code. Bounded slices 0 (test-only tooling), 1 (runtime
  catalogue-record validator and capability registration projection inside the
  existing `runtime` root), 2 (read-only dependency evaluation, lifecycle
  plan evaluation and internal read-only query port inside the existing
  `runtime` root) were executed on 2026-12-18, and slices 3 (read-only
  compatibility evaluation and pure package validation, provenance presence
  only, no wiring) and 4 (pure read-only provenance verification, no wiring,
  no anchor shipped, not enforced at registration) were executed on
  2026-12-19, each under separate explicit owner goes; no further
  implementation scope is authorized.
- **Amendment of §8 (2026-12-21, recorded in the explicit owner go of
  2026-12-21 that names P1):** for the single compiled deployable produced
  under ADR-0008, the §8 fail-closed words "not registered" are read as "not
  admitted into a releasable artefact". The authoritative enforcement point is
  the owner-run release verification gate (P4), run on the built artefact
  before it is recorded as releasable, not a startup registration gate; a
  startup gate is revisited only if separately delivered packages are ever
  admitted (Level H). No report-only mode, switch, property, environment
  variable or bypass is introduced, and a gate admission never means safe,
  registered, installed, activated, authorized, entitled or executable.
- Under the same explicit owner go of 2026-12-21 chaining P1–P7, the
  post-sketch preparations P4 (artefact digest observation and gate wiring),
  P5 (owner approval recording place), P1 (enforcement of `VERIFIED`, with the
  §8 amendment above) and P6 (rollback and downgrade detection with bounded
  code `PROVENANCE_ROLLBACK`) were executed in that order, and P7 (third-party
  packages) was reaffirmed as not admitted with nothing to implement.
- **Level C exit (owner decision 2026-12-22, option A of
  `docs/18-LEVEL-C-EXTENSIBILITY/01-LEVEL-C-EXIT-DECISION-BRIEF.md`):** Level C
  is recorded as exited at bounded-implementation level with the named limits of
  the brief §3: the eight blueprint §23 exit items are met as dated bounded
  implementations, offline tools and test-only validation; the eight contracts
  stay `À CONCEVOIR` as full contracts; no real key, anchor, signature or signed
  artefact exists (anchor file, approvals directory and ledger committed empty;
  no key ceremony; key custody open); no packaged catalogue record or
  compatibility tuple resource exists; the five frozen manifests carry empty
  `ui.contributions`; no build or CI wiring beyond the test-only P8 contract
  test; no startup registration gate; third-party packages not admitted (P7);
  nothing returns `executable: true`; validation is local only (remote CI
  billing-blocked, run `50984626379`). The exit authorizes no code, key, secret,
  ceremony, deployment, migration, manifest change, dependency, workflow or CI
  change and does not open Level D by itself (ADR-0006 durable mechanism
  unresolved).
- Any deviation from the baseline during a future implementation requires a
  new ADR or an explicit amendment recorded here.
- The design open items stay tracked in the Level C contract design §11 (owner
  go, runtime validator placement, provenance/signature mechanism,
  compatibility tuple and migration-plan record form as files or tooling),
  together with the post-sketch design preparations P1–P10 of its §12
  (2026-12-19, design only, not authorized).

## 5. Alternatives considered

- **Implement the Level C contracts directly now.** Rejected: no owner go
  names Level C implementation; descriptor loading, registry writing and trust
  decisions need a reviewed design first, and the remote CI is billing-blocked
  on 2026-12-17.
- **Defer Level C design until an implementation gate opens.** Rejected: the
  owner-delegated next design step is non-blocking and design-only work costs
  nothing to the foundation; a prepared baseline shortens a later gate.
- **Extend the Level B package instead of a separate Level C document.**
  Rejected: Level B is recorded exited at design level only; its dialect
  documents stay unchanged and Level C contracts are a separate concern.

## 6. Implementation gates before any code

1. Separate explicit owner go naming the Level C implementation scope and the
   first slice (proposed sketch in the Level C contract design §12).
2. Placement and form of a runtime validator for catalogue records (the
   startup-scan pattern of `03` §6.4 is the precedent), decided in its own
   design step.
3. Provenance and signature mechanism for the trust boundary, not decided; no
   key infrastructure action is authorized.
4. Frozen manifest `0.1.0`, five roots, single edge, Access/Audit ownership and
   main database at V1 unchanged in any slice.

## 7. Status and evidence

Design baseline accepted 2026-12-17 (design only, owner-delegated). The Level C
contract design document is `À CONCEVOIR` for the eight contracts; no runtime
artefact exists. Level B exit at design level only is recorded in the Level B
overview §3; the closure decision brief §6.1 item 12 records the delegated
decisions. Remote CI remains billing-blocked on 2026-12-17; validation stated
in this record is local.

Slice 0 of the Level C plan sketch was executed test-only on 2026-12-18 under a
separate explicit owner go: `tools/level-c-records-validator.mjs`,
`tools/level-c-slice0-fixtures.mjs` and `tools/level-c-slice0.test.mjs`
(13 tests; local tool suite 383/383). It adds no runtime code, no schema file
and no manifest change.

Slice 1 of the Level C plan sketch was executed on 2026-12-18 under a separate
explicit owner go: fail-closed runtime validator of catalogue records, startup
classpath scan of `classpath*:authority-pro/catalogue-records/*.json` and
single-writer capability registration projection inside the existing `runtime`
root (`runtime.application.CatalogueRecordValidator`, `CatalogueRecord`,
`CatalogueRecordException`, `CapabilityRegistry`, `CapabilityRegistryAssembler`;
`runtime.infrastructure.registry.ClasspathCapabilityRegistryLoader`,
`CapabilityRegistryConfiguration`). Declarations move `DECLARED -> VALIDATED ->
REGISTERED`; duplicate ids reject every declaration (`CAPABILITY_AMBIGUOUS`,
plus `OWNERSHIP_CONFLICT` when owners differ), undeclared permissions reject
(`PERMISSION_UNDECLARED`), UI contributions from frozen manifests are validated
and projected, and a registered entry is never a grant or proof of a handler.
It adds no new root, edge, named export, manifest field, HTTP endpoint, health
indicator, schema file, migration or packaged record resource; the packaged
scan is empty and healthy. Backend regression: 24 new tests, local
`check:backend` BUILD SUCCESS with 307 unit/architecture/contract checks and 8 packaged
tests, Spotless, JaCoCo and architecture tests green; validation is local only
(remote CI stays billing-blocked on 2026-12-18). Slices 2–4 remain not
authorized.

A slice 2 design preparation (design only, NOT AUTHORIZED) was recorded on
2026-12-18 in the Level C contract design §12: proposed read-only dependency
resolution and lifecycle-plan evaluation over registered entries inside the
existing `runtime` root, with proposed registered declaration facts, query
port, exact-only rules, cycle diagnostic, transition table and tests. It
authorizes no slice 2 code and no query port.

Slice 2 was then executed on 2026-12-18 under a separate explicit owner go
confirming the proposed decisions: `runtime.application.DependencyResolver`
(read-only exact-only resolution over registered entries, deterministic Kahn
order with lexicographic tie-break, `DEPENDENCY_CYCLE` diagnostics via
strongly connected components, degraded optional facts, sorted diagnostics),
`runtime.application.LifecyclePlanEvaluator` (closed nine-state transition
table, slice 0 shape codes, registered-state agreement, guards checked for
presence only) and `runtime.application.CapabilityReadModel` (internal
read-only query port resolving, explaining and listing the seven logical views;
`executable` always `false`, missing owner inputs `AUTHORIZATION_DENIED` and
`ENTITLEMENT_MISSING`; undeclared Contract/Policy/Connector/Tool views report
`VIEW_SOURCE_UNDECLARED`), wired as `@Bean capabilityReadModel` in
`CapabilityRegistryConfiguration`. `CatalogueRecord.DependencyFacts`,
`CatalogueRecordValidator`, `CapabilityRegistry` and
`CapabilityRegistryAssembler` were extended to retain validated dependency
facts and the validated `declaredId` on registration results without changing
any validation rule. No new root, edge, named export, manifest field, HTTP
endpoint, health indicator, schema file, migration, dependency or packaged
catalogue record resource; no solver, no activation, no data deletion, no
grant. Backend tests add 20 tests (`DependencyResolverTest` 8,
`LifecyclePlanEvaluatorTest` 6, `CapabilityReadModelTest` 6); local
`check:backend` BUILD SUCCESS with 327 unit/architecture/contract and 8
packaged tests, Spotless, JaCoCo and architecture tests green; validation is
local only (remote CI stays billing-blocked on 2026-12-18). Slices 3–4 remain
not authorized.

A slice 3 design preparation (design only, NOT AUTHORIZED) was recorded on
2026-12-18 in the Level C contract design §12: proposed read-only
compatibility evaluation over recorded tuple facts and technical package
validation logic returning `PASS`/`REJECT` with bounded codes inside the
existing `runtime` root, as pure classes with caller-supplied facts, no Spring
bean, no startup scan, no build or CI wiring and presence-only provenance. It
authorized no slice 3 code, no build wiring and no provenance verification; it
is superseded by the slice 3 execution below.

Slice 3 was then executed on 2026-12-19 under a separate explicit owner go
confirming the prepared decisions: `runtime.application.CompatibilityEvaluator`
(read-only exact-only lookup over caller-supplied `04` §4.1 tuple facts, the
six closed states, `COMPATIBILITY_UNTESTED` when no tuple matches,
`CONTRACT_INCOMPATIBLE` on conflicting outcomes, `INVALID_RECORD` on malformed
input, no seventh state, no cache and no grant) and
`runtime.application.TechnicalPackageValidator` (pure validation of
already-assembled package facts returning `PASS` with an empty code list or
`REJECT` with bounded sorted codes; reuses `CapabilityRegistry`,
`ModuleCatalogue` and `DependencyResolver`; presence-only provenance
`PROVENANCE_MISSING`; prohibited-content and size guards). No new root, edge,
named export, manifest field, HTTP endpoint, health indicator, schema file,
migration, dependency or packaged catalogue record resource; no Spring bean,
startup scan, classpath tuple loader, Maven plugin or CI wiring; no
`CapabilityReadModel` change and no compatibility view; evaluation never
returns `executable: true`. Backend tests add 11 tests
(`CompatibilityEvaluatorTest` 5, `TechnicalPackageValidatorTest` 6); local
`check:backend` BUILD SUCCESS with 338 unit/architecture/contract checks and 8
packaged tests, Spotless, JaCoCo and architecture tests green; validation is
local only (remote CI stays billing-blocked on 2026-12-19). Slice 4 remains
not authorized.

A slice 4 design preparation (design only, owner-delegated; superseded by the
slice 4 execution below) was recorded on 2026-12-19 in the Level C contract
design §12, under the owner's
standing delegation of recommended design decisions. It proposes, for gate 3 of
§6, a direction for the provenance and signature mechanism: a pure read-only
`runtime.application.ProvenanceVerifier` over caller-supplied facts, verifying
a detached Ed25519 signature (JDK provider, no new dependency) over a derived,
domain-separated canonical provenance statement against caller-supplied trust
anchors, with two closed trust levels, the outcomes `VERIFIED`/`UNTRUSTED` and a
closed code set; no Spring bean, no startup scan, no loader, no build or CI
wiring and no change to slices 1–3. No trust anchor is shipped and Level C
anchors are kept separate from the ADR-0027 backup provenance keys. The
direction is not binding until an owner go names slice 4. It authorizes no
slice 4 code, no verification, no registration gate and no key, secret or
credential action; trust anchor source and custody, the release signing
procedure, artefact digest observation, the owner approval recording place and
enforcement at registration stay undecided. Level C is not exited.

Slice 4 was then executed on 2026-12-19 under a separate explicit owner go
naming slice 4 and its ephemeral in-memory test keys, confirming the prepared
decisions without amendment: `runtime.application.ProvenanceVerifier` (pure
read-only verification over caller-supplied facts; re-runs
`TechnicalPackageValidator` and never accepts a claimed `PASS`; derives the
signed bytes from the statement fields under the domain tag
`authority-pro/level-c/provenance-statement/0.1.0`; binds the statement to the
package subject digest, the observed artefact digest, one admitted trust level
and exactly one caller-supplied trust anchor whose key id is recomputed;
verifies one detached Ed25519 signature through the JDK provider; requires a
matching owner approval fact for `approved-module-package`; returns `VERIFIED`
with an empty code list or `UNTRUSTED` with bounded sorted codes). This
answers gate 3 of §6 for the verification mechanism only: no key
infrastructure exists and none was authorized. No new root, edge, named
export, manifest field, HTTP endpoint, health indicator, schema file,
migration, dependency or packaged catalogue record resource; no Spring bean,
startup scan, loader, Maven plugin or CI wiring; no change to the slices 1–3
classes; no trust anchor shipped, so every verification outside tests is
`UNTRUSTED`; no real, release or drill key generated, imported, pinned or
used; no signing tool and no signed artefact; registration and startup are
gated on no verification result. Backend tests add 16 tests
(`ProvenanceVerifierTest`), with Ed25519 key pairs generated in JVM memory per
test and never written to disk; local `check:backend` BUILD SUCCESS with 354
unit/architecture/contract checks and 8 packaged tests, Spotless, JaCoCo and
architecture tests green; validation is local only (remote CI stays
billing-blocked on 2026-12-19). Every slice of the plan sketch is executed;
the eight contracts stay `À CONCEVOIR` as full contracts and Level C is not
exited. Trust anchor source and custody, the release signing procedure,
artefact digest observation, the owner approval recording place, enforcement
at registration, rollback detection and third-party packages remain separate
decisions.

Ten post-sketch design preparations (P1–P10, design only, owner-delegated, NOT
AUTHORIZED) were then recorded on 2026-12-19 in the Level C contract design
§12, under the owner instruction of 2026-12-19 to take the next ten
recommended decisions on the owner's behalf. They give a recommended
direction for the seven subjects above and for the three gaps of the design
§10: P1 enforcement of `VERIFIED` at a release verification gate on the built
artefact rather than a startup self-check; P2 trust anchors as public
material in one reviewed git-tracked platform file, private keys held offline
by the owner and separate from the ADR-0027 and ADR-0028 material; P3 an
owner-operated offline signing step, never in CI; P4 the artefact digest as
the SHA-256 of the built deployable computed by the gate, with the Java
verifier as single implementation; P5 owner approvals as static git-tracked
release evidence, without storage, so that ADR-0006 is not engaged; P6
rollback detection against a git-tracked release ledger at the gate, with the
proposed code `PROVENANCE_ROLLBACK`; P7 third-party packages not admitted;
P8 a contract test wiring package validation into the existing backend test
phase; P9 a startup classpath tuple loader on the slice 1 precedent; P10 no UI
loader, only a closed compiled route-key table. None is a slice of the plan
sketch and none is binding until a separate explicit owner go names it. P1
reads the fail-closed rule "not registered" of the design §8 as "not admitted
into a releasable artefact": that is a deviation in the sense of §4 and is
**not adopted** by this record — it requires an explicit amendment recorded
here in the go that names P1. The preparations authorize no code, tool, file,
key, secret or credential action, wiring, HTTP surface, schema file,
dependency, packaged resource, manifest change or database action. Level C is
not exited.

Later on 2026-12-19, under the owner instruction to audit everything, repair
and push, the executed slices 1–4 classes were audited and nine bounded
defects were fixed inside them with nine new tests (363
unit/architecture/contract checks and 8 packaged tests green locally,
Spotless, JaCoCo and architecture tests), recorded in the slice 1–4 audit
repair of the Level C contract design §12: claimed `REJECT` codes copied only
when they match the bounded uppercase grammar; catalogue-id length bounded
and checked before any regex; same-name classpath resources keyed by URL so
none hides another; null-tolerant immutable record copies with null elements
rejected by a bounded code; compatibility tuples validated by the package
validator; oversized reference lists rejected with `SIZE_LIMIT_EXCEEDED`
alone; Unicode-space trimming aligned with the test-only JavaScript
reference; iterative strongly connected components plus self-dependency
detection; strict three-part version grammar without leading zeros; null-safe
provenance subject digest. Two test-only fixture resources were added under
`backend/src/test/resources/authority-pro/`. This repair adds no scope, no
new root, edge, named export, manifest field, HTTP surface, health indicator,
schema file, migration, dependency, packaged resource, Spring bean, startup
scan, loader, Maven plugin, CI wiring, key or anchor, and it changes neither
the design baseline nor the Level C status.

Later on 2026-12-21, under a separate explicit owner go naming P8 of the
post-sketch preparations and nothing else, the build-wired package validation
contract test was delivered test-only: `CompiledPackageContractTest` in the
existing backend test phase assembles `PackageFacts` for each of the five
compiled first-party modules (`access`, `audit`, `identity`, `runtime`,
`tenancy`) from the compiled manifests and the packaged catalogue record scan
(available, empty), with no packaged compatibility tuple source and a blank
provenance reference, and asserts that `TechnicalPackageValidator` returns
`REJECT` with exactly `PROVENANCE_MISSING` alone for every module with the
package id echoed. It runs inside the existing backend test phase and CI job
with no workflow change, Maven plugin, dependency, package record file or
resource, production code, startup scan or wiring; P1 (and its §8 amendment),
P2–P7, P9 and P10 remain not adopted and not authorized; provenance stays
unverified and unenforced; local `check:backend`
364 unit/architecture/contract checks and 8 packaged tests green (Spotless,
JaCoCo, architecture tests); validation is local only (remote CI
billing-blocked on 2026-12-21); Level C is not exited.

Later on 2026-12-21, under a separate explicit owner go naming P9 of the
post-sketch preparations and nothing else, the compatibility tuple loader was
delivered inside the existing `runtime` root: `CompatibilityTupleRecordValidator`
(Java reading of the reference tuple dialect `authority-compatibility-tuple`
`0.1.0`, bounded codes in reference order), `CompatibilityTupleAssembler`
(per-record rejection with bounded codes, conflicting outcomes for the same
combination failing closed with `CONTRACT_INCOMPATIBLE` and no winner, ceiling
4096 accepted tuples with `TUPLE_LIMIT_EXCEEDED`), immutable
`CompatibilityTupleRegistry` and startup scan `ClasspathCompatibilityTupleLoader`
of `classpath*:authority-pro/compatibility-tuples/*.json` wired as `@Bean
compatibilityTupleRegistry` in `CapabilityRegistryConfiguration`; facts are
handed to `CompatibilityEvaluator` and nothing is installed, activated, granted
or executed. No tuple resource is packaged, so the packaged scan is available
and empty and every query stays `COMPATIBILITY_UNTESTED`; a drift guard test
reads `tools/level-c-records-validator.mjs` and fails on any divergence of the
tuple field lists, outcomes, format identity, size ceiling, identifier patterns,
prohibited-content patterns or bounded codes. No schema file, HTTP surface,
health indicator, cache, storage, grant, `CapabilityReadModel` change or
compatibility view, new root, edge, named export, manifest field, migration,
dependency, packaged resource, workflow change, Maven plugin, CI wiring, key or
anchor; P1 (and its §8 amendment), P2–P7 and P10 remain not adopted and not
authorized; local `check:backend` 385 unit/architecture/contract checks and 8
packaged tests green (Spotless, JaCoCo, architecture tests); validation is local
only (remote CI billing-blocked on 2026-12-21); Level C is not exited.

Later still on 2026-12-21, under a separate explicit owner go naming P10 of the
post-sketch preparations and nothing else, the inert UI contribution projection
was delivered without any loader: `InventoryController` reads the startup
`CapabilityRegistry` and exposes registered UI contributions as
`uiContributions` (`id`, `kind`, `routeKey`, `permission`, `moduleId`; no
digest, no URL) on the existing protected `GET /api/v1/platform/inventory`
response — the API contract change named by the go — and fails closed with the
existing `INVENTORY_UNAVAILABLE` 503 problem when the registry is unavailable;
the Angular frontend keeps its statically compiled routes and resolves
contributions only through a closed compiled key-to-route table
(`core/ui/ui-contributions.ts`), hides an entry whose permission is absent and
ignores and reports any other `routeKey` (`console.warn` and the
`Shell.ignoredRouteKeys` signal) without turning it into a route; nothing loads
code (ADR-0008). No manifest content changed, so the five manifests declare
empty contributions and the navigation is unchanged; no route guard or backend
authorization changed, no manifest change, new endpoint, schema file,
migration, dependency, packaged resource, key or anchor; P1 (and its §8
amendment) and P2–P7 remain not adopted and not authorized; local
`check:backend` 387 unit/architecture/contract checks and 8 packaged tests
green (Spotless, JaCoCo, architecture tests), frontend 124 unit tests across 17
files with ESLint and Prettier green; validation is local only (remote CI
billing-blocked on 2026-12-21); Level C is not exited.

Later still on 2026-12-21, under a separate explicit owner go naming P3 of the
post-sketch preparations and nothing else, the owner-operated offline release
signing tool was delivered under `tools/` on the `tools/backup-provenance.mjs`
precedent: `tools/release-provenance-sign.mjs`, import-free (Node built-ins
through `process.getBuiltinModule`) and invoked offline as `sign --request
<abs> --private-key <abs> --out-dir <abs>`. It reproduces the slice 4 derived
statement encoding (`authority-pro/level-c/provenance-statement/0.1.0` and
`authority-pro/level-c/package-subject/0.1.0` domains, length-prefixed fields,
sorted reference lists, `sha256:` subject digest, eleven statement fields in
verifier order); `statementVersion`, `statementRef` (= `provenanceRef`),
`subjectDigest` and `keyId` (SHA-256 hex of the SPKI DER public key) are
derived from a closed six-field request; the private key is Ed25519 only, read
from an operator-supplied absolute path outside the repository (regular file,
not a symbolic link, bounded), and the tool refuses under `CI`
(`CI_SIGNING_REFUSED`), refuses invalid input with bounded codes, never prints
or logs key or signature material (stdout one bounded `RELEASE_PROVENANCE_SIGNED`
line with paths, stderr `RELEASE_PROVENANCE_REFUSED <code>`, exit 2) and
writes `provenance-statement.json` and `provenance-signature.json` as release
evidence files outside the package with exclusive creation and no overwrite.
Drift guard: `tools/release-provenance-sign.test.mjs` (12 tests, local tool
suite 395/395, 383 before P3) and `ReleaseProvenanceSigningDriftGuardTest` (4
tests): committed public verification vectors under
`backend/src/test/resources/authority-pro/release-provenance-vectors/` produced
with discarded ephemeral keys generated in memory and never stored verify
`VERIFIED` under the Java `ProvenanceVerifier`, a tampered statement yields
`UNTRUSTED` with `SIGNATURE_INVALID`, and the tool domains, version, trust
levels, field lists and prohibited markers are compared to the Java verifier
source. No real key, anchor, signature or signed artefact, no key ceremony, no
anchor file, no release gate, no enforcement, no production code, endpoint,
health indicator, schema file, manifest change, migration, dependency,
packaged resource, workflow change, Maven plugin or CI wiring; P1 (and its §8
amendment), P2 and P4–P7 remain not adopted and not authorized; local
`check:backend` 391 unit/architecture/contract checks and 8 packaged tests
green (Spotless, JaCoCo, architecture tests); validation is local only (remote
CI billing-blocked on 2026-12-21); Level C is not exited.

Later still on 2026-12-21, under a separate explicit owner go naming P2 of
the post-sketch preparations and nothing else, the trust anchor source and
custody were delivered: one platform-owned, reviewed, git-tracked anchor file
`release/trust-anchors.json` at the repository root, outside every package and
not packaged as a runtime resource, committed with `trustAnchorsVersion`
`0.1.0` and an empty `anchors` list because no key ceremony was named and no
real anchor exists, and one import-free, read-only validator
`tools/release-trust-anchors.mjs` (`validate [--file <abs>]`) that fails
closed on a closed two-field document and closed seven-field `TrustAnchor`
entries (Ed25519 only, one trust level per anchor, status `active` or
`revoked`, keyId recomputed from the canonical base64 SPKI DER key, canonical
UTC-second windows, unique keys, continuous per-level rotation windows, no
configuration, environment, endpoint or runtime input adding an anchor). No
production code, startup read, release gate or enforcement: P1 and P4 are not
authorized. Drift guard: `tools/release-trust-anchors.test.mjs` (11 tests,
local tool suite 406/406, 395 before P2) and `ReleaseTrustAnchorsDriftGuardTest`
(6 tests): test-only public anchor fixtures under
`backend/src/test/resources/authority-pro/trust-anchor-fixtures/` reusing the
P3 public keys verify both P3 vectors `VERIFIED` under the Java
`ProvenanceVerifier`, a revoked fixture yields `TRUST_ANCHOR_REVOKED`, a
late-window fixture yields `TRUST_ANCHOR_OUT_OF_WINDOW`, four invalid fixtures
yield `TRUST_ANCHOR_INVALID`, and the tool vocabulary, statuses, shared codes,
prohibited markers and anchor fields are compared to the Java verifier source.
No real key, anchor, signature or signed artefact, no key ceremony, no
private key handling, no release gate, no enforcement, no production code,
endpoint, health indicator, schema file, manifest change, migration,
dependency, packaged resource, workflow change, Maven plugin or CI wiring; P1
and P4–P7 remain not adopted and not authorized; local `check:backend` 397
unit/architecture/contract checks and 8 packaged tests green (Spotless,
JaCoCo, architecture tests); validation is local only (remote CI
billing-blocked on 2026-12-21); Level C is not exited.

Later still on 2026-12-21, under one explicit owner go chaining P1–P7 and
following the prepared directions of the Level C contract design §12, the
remaining trust-chain preparations were executed in dependency order and the
third-party preparation was reaffirmed:

- **P4 — artefact digest observation and gate wiring.** The single Java
  `ProvenanceVerifier` stays the only verification implementation and is
  invoked by one owner-run, build-scoped release gate outside the application
  runtime path: `com.authoritypro.release.ReleaseVerificationGate` (backend
  module, plain `main`, no bean, no startup scan, no Spring context), launched
  with the built artefact on its classpath
  (`java -Dloader.main=com.authoritypro.release.ReleaseVerificationGate -cp
  <built jar> org.springframework.boot.loader.launch.PropertiesLauncher
  --repository <abs> --request <abs>`). The gate observes the artefact digest
  as the SHA-256 of the built file bytes (never taken from the artefact, a
  descriptor or the statement), reads the statement and detached signature
  evidence files, the platform anchor file (`release/trust-anchors.json`,
  read through `ReleaseAnchorFile` with the P2 rules including continuous
  rotation windows), the owner approval records (`ReleaseApprovalRecords`) and
  the release ledger (`ReleaseLedger`), loads the compiled module catalogue
  and registry scan of the artefact on its classpath and hands the caller
  supplied facts to `ProvenanceVerifier`. No Maven plugin, dependency, second
  verifier, workflow change or CI job; the gate is an owner-run release step.
- **P5 — owner approval recording place.** Owner approvals are static,
  reviewed, git-tracked release evidence records under `release/approvals/`
  (directory committed with `.gitkeep`), one immutable JSON record per
  approval reference with closed fields `approvalRef`, `packageId`,
  `moduleVersion`, `subjectDigest` and `approvedAt` (canonical UTC second,
  not after the evaluation instant), handed to the verifier as caller-supplied
  facts; a duplicate approval reference is refused `APPROVAL_DUPLICATE` and an
  invalid record `APPROVAL_INVALID`. No database table, event, outbox, log,
  endpoint or runtime authoring; a withdrawal is a new reviewed commit
  removing the record before the next release and history stays in git; an
  approval never grants a permission, entitlement or activation and never
  lives inside the package it approves.
- **P1 — enforcement of `VERIFIED` (with the §8 amendment recorded above).**
  The release verification gate is the single enforcement point: it admits
  the artefact (`RELEASE_ADMITTED packageId=... trustLevel=... keyId=...
  artefactDigest=sha256:...`, exit 0) only when the verifier returns
  `VERIFIED` with no code and no rollback code applies; any other outcome is
  refused on stderr (`RELEASE_REFUSED codes=<sorted bounded codes>`, exit 2)
  alongside bounded file and argument refusals. There is no report-only mode,
  switch, property, environment variable or bypass: the gate accepts only
  `--repository` and `--request` and reads no environment. No startup
  registration gate; nothing changes in the application runtime path, and an
  admission never means safe, registered, installed, activated, authorized,
  entitled or executable.
- **P6 — rollback and downgrade detection.** The gate reads the reviewed,
  git-tracked release ledger `release/release-ledger.json` at the repository
  root (closed fields `releaseLedgerVersion` `0.1.0` and `entries` of
  `packageId`, `moduleVersion`, `subjectDigest`, at most 256 entries, unique
  package ids, committed empty). When the ledger already records a released
  version for the statement's package id, a lower module version or the same
  version with another subject digest is refused with the new bounded code
  `PROVENANCE_ROLLBACK`, declared on `ProvenanceVerifier` beside the slice 4
  closed code set. Version ordering is used for this check only and never for
  dependency resolution, which stays exact-only. The ledger is updated by a
  reviewed commit after a release, not by the gate (read-only; no runtime
  detection and no storage). No external append-only reference is claimed.
- **P7 — third-party packages.** Reaffirmed not admitted: `TRUST_LEVEL_NOT_ADMITTED`
  stays the only answer, no third trust level, anchor class, upload,
  marketplace or installer is designed, and nothing is implemented; the
  subject stays Level H and reopens only by a new ADR.

Tests and local evidence: `ReleaseVerificationGateTest` (8 tests: admission of
a verified first-party artefact with the digest observed from its bytes;
refusal after the artefact bytes change; approved-module-package admission
only with a matching approval record and refusal after mismatch or
withdrawal; invalid anchor files `ANCHORS_VERSION_UNSUPPORTED`,
`ROTATION_GAP`, `UNKNOWN_FIELD`; ledger downgrade and changed-digest
`PROVENANCE_ROLLBACK` and forward admission; missing or invalid ledger
`LEDGER_MISSING`, `LEDGER_INVALID_JSON`; CLI exit codes, bounded output and no
public-key material printed; vocabulary drift against the Java verifier and
`tools/release-trust-anchors.mjs` plus no-bypass source checks). Local
`check:backend` 405 unit/architecture/contract checks and 8 packaged tests
green (397 before; 8 new; Spotless, JaCoCo, architecture tests), local tool
suite unchanged at 406/406; validation is local only (remote CI
billing-blocked on 2026-12-21). No real key, anchor, signature or signed
artefact, no key ceremony, no private key handling, no new dependency, HTTP
endpoint, health indicator, schema file, manifest change, migration, packaged
resource, workflow change, Maven plugin or CI wiring; the anchor file, the
approvals directory and the ledger stay outside the packaged artefact and
nothing reads them at startup; Level C is not exited and the eight contracts
stay `À CONCEVOIR` as full contracts.

**Level C exit decision (owner decision 2026-12-22, option A).** After the
Level C exit decision brief was prepared on 2026-12-22
(`docs/18-LEVEL-C-EXTENSIBILITY/01-LEVEL-C-EXIT-DECISION-BRIEF.md`), the owner
adopted its recommended option A: Level C is recorded as exited at
bounded-implementation level with the named limits of the brief §3 — the eight
blueprint §23 exit items are met as dated bounded implementations, offline
tools and test-only validation; every slice 0–4, the slice 1–4 audit repair and
the ten post-sketch preparations P1–P10 are executed or reaffirmed. Named
limits carried unchanged: the eight contracts stay `À CONCEVOIR` as full
contracts; no real key, anchor, signature or signed artefact exists (anchor
file `release/trust-anchors.json`, approvals directory `release/approvals/` and
ledger `release/release-ledger.json` committed empty; no key ceremony; key
custody stays open); no packaged catalogue record or compatibility tuple
resource exists; the five frozen manifests carry empty `ui.contributions`; no
build or CI wiring of package validation exists beyond the test-only P8
contract test; no startup registration gate exists; third-party packages are
not admitted (P7, Level H); nothing returns `executable: true` and an admission
never means safe, registered, installed, activated, authorized, entitled or
executable; validation is local only (remote CI billing-blocked, run
`50984626379`); and the gate has never admitted a real built artefact with real
trust material. The exit authorizes no code, key, secret, ceremony, deployment,
migration, manifest change, dependency, workflow or CI change and does not open
Level D by itself (blueprint §23 also requires C approved and an ADR-0006
durable mechanism selection, which is unresolved). Documentation only: no test
count changes; local documentation validation is green.
