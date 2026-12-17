# Level B — contract design package (design only)

**Decision status:** DESIGN BASELINE APPROVED (design only) 2026-12-17 — opened
2026-12-16 under the owner decisions recorded in the
[closure decision brief](../15-FOUNDATION-9.5/CLOSURE-DECISION-BRIEF.md) §5:
D5 option A (bounded closure, then Level B contract design only) and D1 option B
(H09 formally re-scoped). The owner approved this package (01–05) as design
baseline only on 2026-12-17; approval authorizes no code and no execution, and
Level B exit remains a separate question. Owner design decisions recorded on
2026-12-17 (design only): tightened identifier pattern, segment budget and
separate namespaces (01 §4), read-model storage, availability query contract
and freshness source (03 §6.1–§6.3).  
**Delivery status:** DESIGN DOCUMENT ONLY. No code, schema file, validator,
fixture runner, migration, endpoint, registry or runtime loading exists. The
frozen eleven-field module manifest `0.1.0` is untouched.  
**Validation status:** documentation checks only (`npm run check:docs`). No
catalogue fixture has been machine-validated; no validator is authorized. The
bounded closure record is recorded 2026-12-17 in the closure decision brief §6.1;
package approval is recorded (design only) and Level B exit remains open.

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
| [01 — Catalogue record dialect](01-CATALOGUE-RECORD-DIALECT.md) | Separate `authority-catalogue-record` dialect, closed envelope, fourteen metadata families, validation rules | DESIGN BASELINE APPROVED 2026-12-17 (design only) — no schema file |
| [02 — Universal Capability Contract](02-UNIVERSAL-CAPABILITY-CONTRACT.md) | UCC sixteen required facts, seven categories, kinds representable in manifest `0.1.0`, identifier rules | DESIGN BASELINE APPROVED 2026-12-17 (design only) — no code |
| [03 — Registry read model](03-REGISTRY-READ-MODEL.md) | One assembled read model, seven logical views, seven distinct states, failure vocabulary, freshness and conflict behavior | DESIGN BASELINE APPROVED 2026-12-17 (design only) within ADR-0029 boundary; storage and availability query contract remain open |
| [04 — Dependency and compatibility rules](04-DEPENDENCY-AND-COMPATIBILITY-RULES.md) | Independent version axes, exact-version rules, graph rules, compatibility states, change rules | DESIGN BASELINE APPROVED 2026-12-17 (design only) — rules stay `À CONCEVOIR` |
| [05 — Inert fixtures](05-INERT-FIXTURES.md) | Inert illustrative records (valid and invalid) with expected outcomes and the twelve conformance tests | ILLUSTRATIVE DESIGN APPROVED 2026-12-17 (design only) — manually reviewed only, NOT machine-validated |

## 3. Level B exit criteria mapping

| Blueprint Level B exit item | Addressed in | Status on 2026-12-16 |
|---|---|---|
| Approved catalogue schema | 01, 05 | Design baseline **approved 2026-12-17 (design only)**; no schema file exists |
| Approved UCC | 02 | Design baseline **approved 2026-12-17 (design only)**; no code exists |
| Registry ownership | 03 (within ADR-0029) | Design baseline **approved 2026-12-17 (design only)** beyond ADR-0029; storage and availability query contract open |
| Dependency and compatibility rules | 04, 03 | Design baseline **approved 2026-12-17 (design only)**; rules stay `À CONCEVOIR` |
| Inert technical fixtures validated | 05 | Eight illustrative fixtures drafted and approved as design only 2026-12-17; manual rule check only; machine validation `NOT RUN` (no validator authorized) |

Level B is therefore **approved as design baseline, not exited**. The open
items in §5 still must be closed: the identifier-length spike and read-model
storage, availability query and freshness decisions are recorded as design-only
decisions on 2026-12-17, while assembler placement remains open and machine
validation needs a separately approved Level C step.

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

| Item | Where | Status / owner action needed |
|---|---|---|
| Approval of this design package (01–05) | All | **APPROVED as design baseline only on 2026-12-17** |
| Catalogue dialect name and version number | 01 §2 | **Confirmed as design baseline 2026-12-17**: `authority-catalogue-record` and initial version `0.1.0` (proposed name/version) |
| Identifier-length spike (five-segment capability ID against the manifest `contractId` limit) | 01 §3, 02 §4 | **DECIDED (design only) 2026-12-17** after the measured spike (01 §4.1): catalogue pattern tightened to forbid trailing/doubled hyphens, variable-segment budget ≤ 115, namespaces kept separate with no 1:1 mapping; design rules only, no validator or dialect file |
| Physical storage of the read model and availability query contract | 03 §6 | **DECIDED (design only) 2026-12-17** in 03 §6.1–§6.3: in-memory projection only, internal read-only query port without HTTP, startup scan only; assembler placement (03 §6.4) remains open Level C; any persistence would need its own approval |
| Machine validation of the inert fixtures | 05 | **OPEN — NOT AUTHORIZED**; Level C plan sketch prepared 2026-12-17 in 05 §6; Level C authorization (validator and conformance tests) is still needed |
| Envelope refinement of ADR-0030 §5 (identity fields added) | 01 §3 | **Confirmed as design baseline 2026-12-17** (blueprint Identity fields added) |

Design-only preparation, measurement and decisions of 2026-12-17: the spike
was executed once as a local read-only measurement and its result recorded in
01 §4.1 and 02 §4; the owner then recorded the identifier decisions (01 §4) and
the read-model decisions (03 §6.1–§6.3). The Level C plan sketch (05 §6) and
assembler placement (03 §6.4) remain written proposals; nothing is executed as
code or authorized. Level B stays approved as design baseline, not exited.

## 6. What this package does not authorize

Any code, schema file, validator, fixture runner, endpoint, storage, migration,
container, database, backup, drill, CI or deployment action; any change to
manifest `0.1.0`, the five roots, permissions, audit, tenancy or RLS. H09 stays
formally re-scoped (D1 option B); Standard/PITR stays inactive (D3 option A);
real-volume acceptance stays withheld (D2 option A); the main database stays V1
(D4 option A).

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
