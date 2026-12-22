# Level B — contract design package (design only)

**Decision status:** DESIGN BASELINE APPROVED (design only) 2026-12-17 — opened
2026-12-16 under the owner decisions recorded in the
[closure decision brief](../15-FOUNDATION-9.5/CLOSURE-DECISION-BRIEF.md) §5:
D5 option A (bounded closure, then Level B contract design only) and D1 option B
(H09 formally re-scoped). The owner approved this package (01–05) as design
baseline only on 2026-12-17; approval authorizes no code and no execution.
**Level B exit was recorded on 2026-12-17 at design level only
(owner-delegated)** — see §3 and §5; it authorizes no code and is not a
Level C implementation approval. Owner design decisions recorded on
2026-12-17 (design only): tightened identifier pattern, segment budget and
separate namespaces (01 §4), read-model storage, availability query contract,
freshness source, assembler placement and availability composition boundary
(03 §6.1–§6.5), the `AUTHORIZATION_DENIED` code (03 §4), the compatibility
tuple record format and the deprecation window with migration-plan record
(04 §4.1–§4.2), and the Level C contract design (design only, `docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md`).
**Level C executed 2026-12-17** under a
separate explicit owner go naming Level C: a test-only fail-closed validator,
inert fixture data and conformance tests exist under `tools/` only (05 §6).  
**Delivery status:** DESIGN DOCUMENTS PLUS TEST-ONLY LEVEL C TOOLING
(`tools/catalogue-record-validator.mjs`, `tools/level-c-fixtures.mjs`,
`tools/level-c-conformance.test.mjs`). No schema file, fixture file in
application paths, migration, endpoint, storage or runtime loading exists.
Amendment 2026-12-18/19: under separate explicit owner goes, Level C slice 0
(test-only tooling), slice 1 (fail-closed runtime catalogue-record validator,
startup classpath scan and single-writer registration projection inside the
existing `runtime` root), slice 2 (read-only dependency resolution,
lifecycle-plan evaluation and internal read-only query port inside the same
root) were executed on 2026-12-18, and slice 3 (read-only compatibility
evaluation and pure technical package validation inside the same root,
presence-only provenance, no wiring) and slice 4 (pure read-only provenance
verification inside the same root, no wiring, no trust anchor shipped) were
executed on 2026-12-19; see
`docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` §12. Level C was
still not exited at that point and no further implementation scope is
authorized; the owner decision of 2026-12-22 (option A of the exit decision
brief `docs/18-LEVEL-C-EXTENSIBILITY/01-LEVEL-C-EXIT-DECISION-BRIEF.md`) later
recorded Level C as exited at bounded-implementation level with the named
limits of the brief §3 and authorizes nothing further. The frozen eleven-field module
manifest `0.1.0` and its schema are untouched (schema SHA-256 unchanged).  
**Validation status:** `npm run check:docs` green and `npm test` 370/370
passing locally on 2026-12-17, including 33 Level C tests. All eight inert
fixtures produce their expected outcome and 12/12 register §11 conformance tests
pass (the test-only reference evaluator now reports `AUTHORIZATION_DENIED` for
an Access denial, §4 of 03). The bounded closure record is recorded 2026-12-17
in the closure decision brief §6.1; package approval is recorded (design only).
**Level B exit is recorded on 2026-12-17 at design level only
(owner-delegated)** — the exit evidence is met as design artifacts and
test-only validation, not as runtime implementation; remote CI result is
tracked on the commit and stays affected by the GitHub billing block of
2026-12-17.

## 1. Purpose and authority

The [global blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md)
§23 opens Level B under "A closed or owner-authorized contract-only work" with
the exit evidence: *approved catalogue schema, UCC, registry ownership,
dependency and compatibility rules; inert technical fixtures validated*.

The owner approved the boundary decisions on 2026-12-14
([ADR-0029](../adr/ADR-0029-registry-consolidation.md),
[ADR-0030](../adr/ADR-0030-catalogue-ucc-separation.md) to
[ADR-0034](../adr/ADR-0034-business-module-composition-root.md)) and recorded
the bounded closure and the Level B contract-design opening on 2026-12-16.
This package turns those decisions into the design artifacts Level B asks for.
It authorizes no implementation: Level C work and every code change need their
own explicit owner go.

## 2. Package map

| Document | Content | Status |
|---|---|---|
| [01 — Catalogue record dialect](01-CATALOGUE-RECORD-DIALECT.md) | Separate `authority-catalogue-record` dialect, closed envelope, fourteen metadata families, validation rules | DESIGN BASELINE APPROVED 2026-12-17 (design only) — no schema file; test-only validator exists (Level C 2026-12-17) |
| [02 — Universal Capability Contract](02-UNIVERSAL-CAPABILITY-CONTRACT.md) | UCC sixteen required facts, seven categories, kinds representable in manifest `0.1.0`, identifier rules | DESIGN BASELINE APPROVED 2026-12-17 (design only) — no schema file; mutation rules exercised by the test-only validator (Level C 2026-12-17) and enforced fail-closed by the runtime `CatalogueRecordValidator` (Level C slice 1, 2026-12-18) |
| [03 — Registry read model](03-REGISTRY-READ-MODEL.md) | One assembled read model, seven logical views, seven distinct states, failure vocabulary, freshness and conflict behavior | DESIGN BASELINE APPROVED 2026-12-17 (design only) within ADR-0029 boundary; storage, availability query contract, freshness source and assembler placement (option A) decided design-only (§6.1–§6.4); bounded slice 1 registration projection and bounded slice 2 internal read-only query port exist inside `runtime` (Level C 2026-12-18), no HTTP surface, availability service or other projection |
| [04 — Dependency and compatibility rules](04-DEPENDENCY-AND-COMPATIBILITY-RULES.md) | Independent version axes, exact-version rules, graph rules, compatibility states, change rules | DESIGN BASELINE APPROVED 2026-12-17 (design only) — bounded slice 2 read-only exact-only dependency resolution exists inside `runtime`; no solver; test-only validator and runtime `CatalogueRecordValidator` check identifier budget, version syntax, self-dependency and cycles |
| [05 — Inert fixtures](05-INERT-FIXTURES.md) | Inert illustrative records (valid and invalid) with expected outcomes and the twelve conformance tests | ILLUSTRATIVE DESIGN APPROVED 2026-12-17 (design only) — machine-validated 2026-12-17 as test-only Level C: F-01/F-02 PASS, F-03–F-08 REJECT, 12/12 register §11 tests pass locally; fixtures never loaded by runtime |

## 3. Level B exit criteria mapping

| Blueprint Level B exit item | Addressed in | Status on 2026-12-17 |
|---|---|---|
| Approved catalogue schema | 01, 05 | **MET AT DESIGN LEVEL** — design baseline approved 2026-12-17 (design only); no schema file exists; test-only validator exists (Level C 2026-12-17) |
| Approved UCC | 02 | **MET AT DESIGN LEVEL** — design baseline approved 2026-12-17 (design only); no schema file exists; mutation rules enforced by the test-only validator and, since the bounded Level C slice 1 execution of 2026-12-18, by the runtime `CatalogueRecordValidator` |
| Registry ownership | 03 (within ADR-0029) | **MET AT DESIGN LEVEL** — design baseline approved 2026-12-17 (design only) beyond ADR-0029; storage, availability query contract, freshness source, assembler placement and composition boundary decided design-only (§6.1–§6.5); bounded slice 1 registration projection and bounded slice 2 internal read-only query port exist inside `runtime` (2026-12-18), no HTTP surface, availability service or other projection |
| Dependency and compatibility rules | 04, 03 | **MET AT DESIGN LEVEL** — design baseline approved 2026-12-17 (design only), tuple format and deprecation window decided design-only (§4.1–§4.2); bounded slice 2 read-only exact-only dependency resolution exists inside `runtime`, no solver; test-only validator and runtime `CatalogueRecordValidator` check identifier budget, version syntax, self-dependency and cycles |
| Inert technical fixtures validated | 05 | **MET AT DESIGN LEVEL (test-only 2026-12-17)** — F-01/F-02 structure PASS, F-03–F-08 REJECT with the stated codes, 12/12 register §11 conformance tests pass locally |

**Level B exit record (owner-delegated, design level only, 2026-12-17):**
all five blueprint §23 Level B exit-evidence items are met as approved design
artifacts and test-only validation; Level B is recorded as **exited at design
level only**. The remaining design questions named earlier (compatibility
tuple format, deprecation window, how owner states reach an availability
evaluation, Access-denial code) were decided design-only the same day (§5).
This exit authorizes **no** schema file, runtime validator, projection,
assembler, registry code, endpoint, storage, migration or fixture in
application paths, and it is **not** an approval of Level C: Level C stays
NOT STARTED in code, with a design-only contract prepared in
`docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md`. Remote CI
remains billing-blocked on 2026-12-17; the validation stated here is local.
Later on 2026-12-18, under separate explicit owner goes naming slice 0 (test-only
tooling), slice 1 (bounded runtime catalogue-record validation and capability
registration inside the existing `runtime` root) and slice 2 (bounded read-only
dependency resolution, lifecycle-plan evaluation and internal read-only query
port inside the same root), those three slices were executed; on 2026-12-19,
under a separate explicit owner go naming slice 3, bounded read-only
compatibility evaluation and pure technical package validation were executed
inside the same root, followed on the same day, under a separate explicit
owner go naming slice 4, by bounded pure provenance verification inside the
same root. Level C was still not exited at that point (the owner decision of
2026-12-22, option A of the exit decision brief, later recorded it as exited at
bounded-implementation level with the named limits of the brief §3) and no
further implementation scope is authorized
(see `docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` §12).

## 4. Binding invariants (unchanged by this package)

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
8. A catalogue or registry entry never grants a permission, entitlement,
   installation, activation or execution right.
9. Status vocabulary: the four principal statuses `EXISTANT`, `DOCUMENTÉ`,
   `À CONCEVOIR`, `FUTUR`, plus the qualifier `UNKNOWN — REQUIRES VERIFICATION`;
   no new status is introduced by these documents.

## 5. Open items before Level B can be declared exited

All rows are resolved or decided as of 2026-12-17 (design only); the Level B
exit record is in §3.

| Item | Where | Status / owner action needed |
|---|---|---|
| Approval of this design package (01–05) | All | **APPROVED as design baseline only on 2026-12-17** |
| Catalogue dialect name and version number | 01 §2 | **Confirmed as design baseline 2026-12-17**: `authority-catalogue-record` and initial version `0.1.0` (proposed name/version) |
| Identifier-length spike (five-segment capability ID against the manifest `contractId` limit) | 01 §3, 02 §4 | **DECIDED (design only) 2026-12-17** after the measured spike (01 §4.1): catalogue pattern tightened to forbid trailing/doubled hyphens, variable-segment budget ≤ 115, namespaces kept separate with no 1:1 mapping; design rules only, no validator or dialect file |
| Physical storage of the read model and availability query contract | 03 §6 | **DECIDED (design only) 2026-12-17** in 03 §6.1–§6.3: in-memory projection only, internal read-only query port without HTTP, startup scan only; assembler placement decided in 03 §6.4 (option A, design only); any persistence would need its own approval |
| Machine validation of the inert fixtures | 05 | **EXECUTED 2026-12-17 (test-only, Level C)** under a separate explicit owner go: `tools/catalogue-record-validator.mjs`, `tools/level-c-fixtures.mjs` and `tools/level-c-conformance.test.mjs` (12 register §11 conformance tests + 8 fixture tests + 13 validator checks, 33 tests); `npm test` 370/370 local; manifest schema SHA-256 unchanged |
| Assembler placement of the read model | 03 §6.4 | **DECIDED (design only) 2026-12-17**: option A — inside the existing `runtime` root, adjacent to the L06 catalogue assembler, fed by compiled provider-owned declaration resources; no new root, edge, named export or manifest field |
| Availability composition boundary (how owner-established states reach an availability evaluation) | 03 §6.5 | **DECIDED (design only, owner-delegated) 2026-12-17**: the port returns projection facts only; `currently executable` is composed only at the enforcement point holding the caller's Access decision on the request path; missing owner input fails closed |
| Failure code for an Access denial ("entitled but not authorized") | 03 §4 | **DECIDED (design only, owner-delegated) 2026-12-17**: twelfth code `AUTHORIZATION_DENIED`, distinct from `ENTITLEMENT_MISSING`; exercised on the test-only reference evaluator |
| Compatibility tuple record format and evidence location | 04 §4.1 | **DECIDED (design only, owner-delegated) 2026-12-17**: immutable tuple record fields, exact versions only, conflicting records fail closed `CONTRACT_INCOMPATIBLE`, absence means untested; evidence stays in release evidence outside the record; read-only evaluation over caller-supplied tuple facts was executed in Level C slice 3 (2026-12-19), no tuple file or loader exists |
| Deprecation window and migration-plan record format | 04 §4.2 | **DECIDED (design only, owner-delegated) 2026-12-17**: at least 180 days and at least one providing-module minor release, whichever ends later; migration-plan record format fixed; removal only at the next major with a migration plan |
| Envelope refinement of ADR-0030 §5 (identity fields added) | 01 §3 | **Confirmed as design baseline 2026-12-17** (blueprint Identity fields added) |
| Level B exit | §3 | **RECORDED 2026-12-17 at design level only (owner-delegated)** — no code, no runtime artifact, no Level C implementation approval; bounded Level C slices 0–2 were later executed on 2026-12-18 and slices 3–4 on 2026-12-19 under separate explicit owner goes, Level C was still not exited at that date; the Level C exit was recorded 2026-12-22 at bounded-implementation level (owner decision, option A of the exit decision brief, named limits §3) |

Design-only preparation, measurement and decisions of 2026-12-17: the spike
was executed once as a local read-only measurement and its result recorded in
01 §4.1 and 02 §4; the owner then recorded the identifier decisions (01 §4) and
the read-model decisions (03 §6.1–§6.3) and later the assembler placement
decision (03 §6.4, option A). The Level C plan sketch (05 §6) remained a
written proposal; later on 2026-12-17 the owner gave the separate explicit go
naming Level C, and the test-only validator, inert fixtures and twelve
conformance tests were delivered under `tools/` and pass locally (05 §6). That
execution authorizes nothing beyond test-only tooling. Later on 2026-12-17
the owner delegated the next batch of recommended design decisions; recorded
design-only the same day: the read-model decisions (03 §6.1–§6.5), the
`AUTHORIZATION_DENIED` code (03 §4), the compatibility tuple record format
and the deprecation window with migration-plan record (04 §4.1–§4.2), the
component-type wording correction (01 §6.1, twenty-three types), and the
Level B exit at design level only (§3). That delegation authorizes design
records only, no code.

## 6. What this package does not authorize

Any code, schema file, validator, fixture runner, endpoint, storage, migration,
container, database, backup, drill, CI or deployment action; any change to
manifest `0.1.0`, the five roots, permissions, audit, tenancy or RLS. H09 stays
formally re-scoped (D1 option B); Standard/PITR stays inactive (D3 option A);
real-volume acceptance stays withheld (D2 option A); the main database stays V1
(D4 option A). The separately authorized Level C test-only tooling of
2026-12-17 (05 §6) changes none of these limits: it is never imported by
application runtime code and grants nothing. The Level B exit record of
2026-12-17 and the Level C design contract of
`docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` authorize
nothing either.

## Related documents

- [Closure decision brief](../15-FOUNDATION-9.5/CLOSURE-DECISION-BRIEF.md)
- [Current state](../15-FOUNDATION-9.5/CURRENT-STATE.md)
- [Global master blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md)
- [Extension contract register](../16-GLOBAL-PLATFORM-BLUEPRINT/EXTENSION-CONTRACT-REGISTER.md)
- [Platform ownership and dependency matrix](../16-GLOBAL-PLATFORM-BLUEPRINT/PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md)
- [Global capability status matrix](../16-GLOBAL-PLATFORM-BLUEPRINT/GLOBAL-CAPABILITY-STATUS-MATRIX.md)
- [ADR-0029 — Registry consolidation](../adr/ADR-0029-registry-consolidation.md)
- [ADR-0030 — Catalogue and UCC dialect](../adr/ADR-0030-catalogue-ucc-separation.md)
- [ADR-0032 — Entitlement, license, flag, permission](../adr/ADR-0032-entitlement-license-flag-permission.md)
- [ADR-0034 — Business module composition root](../adr/ADR-0034-business-module-composition-root.md)
- [Module manifest schema](../14-TEMPLATES/MODULE-MANIFEST.schema.json)
- [Phase 2 contract catalogue](../15-FOUNDATION-9.5/phase-2/02-CONTRACT-CATALOGUE.md)
- [Versioning and Compatibility](../00-GOVERNANCE/VERSIONING-AND-COMPATIBILITY.md)
