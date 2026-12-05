# Documentation Drift Report

**Decision status:** N/A — read-only audit output.
**Delivery status:** Historical Phase 0 findings with dated correction records below; the 2026-12-04 local reconciliation does not approve G0 or qualify runtime behavior.
**Document validation status:** DRAFT — awaiting Gate G0 owner approval.

## 1. Purpose

The repository currently contains more working capability than its normative documents
describe. This report lists every contradiction found between documentation and the
code at revision `27e9b14`, with the exact location and the intended correction. No
file was edited in Phase 0. Corrections must preserve historical evidence and mark
superseded claims instead of deleting them.

## 2. Drift register

| ID | Document and location | Contradiction | Evidence of truth | Severity | Phase 1 correction |
|---|---|---|---|---|---|
| D-01 | `docs/MASTER-BLUEPRINT.md` title and lines 5, 32, 38, 2217 | Project identified as "AUTHORITY ONLINE" | Owner renamed the project Authority Pro on 2026-11-17; root `README.md`, code packages and repository name | Critical | Add an identity correction block at the top; keep the immutable original title marked as historical source |
| D-02 | `README.md` line 12 | "No frontend ... exists" | 77 tracked frontend files, 16 spec files, 100 passing tests | High | Replace with the actual L07 state and link the current-state document |
| D-03 | `README.md` line 64, `docs/README.md` line 9, `docs/PACK-INVENTORY.md` line 34, `docs/13-IMPLEMENTATION/IMPLEMENTATION-PHASES.md` line 4 | Test counts of 65 unit / 4 integration, "69 passing L02 tests" | Latest verified counts: 180 unit and 7 packaged integration tests | High | Update counts with date and command; keep the earlier counts as dated historical evidence |
| D-04 | `IMPLEMENTATION-PHASES.md` line 4 | "frontend and business features remain unimplemented" | L07 screens and tests exist; business modules genuinely absent | High | Separate frontend state from business-module state |
| D-05 | `docs/adr/ADR-0005-sessions.md` line 3 | "no implementation exists" | L05 implementation qualified in isolation; code and migrations V3/V4 present | Medium | Add an implementation note without rewriting the original approval text |
| D-06 | `docs/adr/ADR-0010-java-spring-versions.md` and `README.md` L01 section | Angular 22 strict resolution failed; Angular 21 probe only | `frontend/package.json` pins Angular 22.3.0; build and tests pass | Medium | Record the later Angular 22 decision with evidence; keep the earlier probe as history |
| D-07 | `README.md` lines 12–13 | "main-database V2–V4 migration" | Five migrations exist (V1–V5); main database remains at V1 | Low | State V1–V5 and the actual main-database level |
| D-08 | `docs/PACK-INVENTORY.md` | No L07 evidence section despite commits `7e3a348` to `131823a` | Frontend commits and test evidence | High | Add a dated L07 evidence section; do not rewrite earlier sections |
| D-09 | `docs/13-IMPLEMENTATION/VALIDATION-GATES.md` line 4 | Runtime status stops at L03 | L04, L05, L06 isolated qualification passed; L07 implemented | Medium | Extend the runtime status with evidence links |
| D-10 | `.github/workflows/foundation.yml` lines 15, 16, 28, 29 | `checkout@v4` and `setup-node@v4` not pinned; no frontend/security/migration jobs | Workflow inspection; only `setup-java` is pinned by SHA | High | Separate CI package (DEC-007), not a Phase 1 edit |
| D-11 | `docs/13-IMPLEMENTATION/RISK-REGISTER.md` | Register header says NOT IMPLEMENTED for mitigations, while R01/R05/R06 have partial code | Code and isolated tests | Medium | Add per-risk implementation status without closing any risk prematurely |
| D-12 | Pack baseline `131823a` | Pack documents describe a baseline one commit behind HEAD | `27e9b14` adds the disposable database gate | Informational | Record the delta in the baseline inventory (done) |

## 3. Root causes

1. **Status is duplicated across documents.** README, docs index, pack inventory,
   phases and gates each restate delivery state, so each must be edited to stay true.
2. **No machine check of status claims.** The validator proves links, index coverage,
   Mermaid syntax and schema fixtures, but not that "65 tests" matches the build.
3. **Evidence and claim are separated.** Test counts live in prose while the real
   numbers live in build reports; nothing reconciles them.
4. **Approval text is frozen but implementation moved.** ADR status lines record the
   moment of decision, not later delivery.

## 4. Phase 1 scope (executed 2026-11-28, except CI)

- Correct D-01 to D-09 and D-11 in the listed files, preserving historical statements
  with dated supersession notes.
- Introduce `CURRENT-STATE.md` as the single authoritative status document and reduce
  duplicated status prose elsewhere to links.
- Extend `tools/validate-docs.mjs` with status-metadata and count-consistency checks.
- Re-run `npm run check:docs` and `npm test`; zero errors required before Gate G1.
- Do not modify application code, tests, migrations, manifests, lockfiles or CI.

## 5. Resolution status — 2026-11-28

| ID | Resolution |
|---|---|
| D-01 | Identity correction banner added to the blueprint; original title preserved |
| D-02, D-03, D-07 | README current-state paragraph and L02 historical counts corrected; V2–V5 stated |
| D-04 | Frontend state separated from unimplemented business modules in the phases document |
| D-05 | Implementation note added to ADR-0005 without rewriting the approval record |
| D-06 | Frontend note added to ADR-0010 and the README L01 section |
| D-08 | L07 evidence section added to the Pack Inventory |
| D-09 | Validation-gates runtime status extended with L04–L07 |
| D-11 | Implementation delta section added to the risk register |
| D-10 | Resolved 2026-11-28 at `841914b`: frontend job added (100 tests and build green remotely), `checkout`/`setup-node` pinned to commit SHAs, weekly Dependabot configured. Security scans, SBOM and migration qualification remain pending under DEC-007 |
| D-12 | Baseline delta recorded in the baseline inventory |

`npm run check:docs` reports 0 errors and `npm test` 67/67 after the corrections.
Historical counts and approval texts remain in place with dated notes; nothing was
deleted.

### Dated note — 2026-11-30

D-10 is further advanced, not rewritten: the `security` job (gitleaks, Trivy
dependency scan blocking on fixable HIGH and CRITICAL, non-blocking license
report, CycloneDX SBOM kept 90 days) is delivered under DEC-007
([ADR-0017](../adr/ADR-0017-ci-security-gates.md)) and green remotely at
`8160d1e` (run 46399265373). A second date closes it: the `migrations` job
qualifies V1–V5 on an empty disposable PostgreSQL 16.15 pinned by digest, and
run 46406852281 at `a25c42a` is green with all five jobs. D-10 is closed;
residual limits are the unproven upgrade path from existing data and the absent
branch-protection policy.


### Dated note — 2026-12-01

T0 re-audited the two status documents at `755c680` and found two stale claims, now
corrected without deleting history:

| ID | Drift | Correction |
|---|---|---|
| D-13 | `CURRENT-STATE.md` declared `a25c42a` as the latest green CI run while later commits and a green five-job run qualified the tree further | The "latest" claim was replaced by a dated snapshot anchor (`58dac9b`, run 46584192039); both status documents cite it and historical delivery notes are kept |
| D-14 | `IMPLEMENTATION-EVIDENCE-MATRIX.md` recorded 93 tooling tests while the same document recorded 95 | Both status documents now record the observed 102; the frozen baseline count of 67 stays as history |

`tools/validate-docs.mjs` now rejects disagreeing tooling test counts across the two
status documents and a CI anchor that contradicts the declared qualified snapshot
revision. It still cannot prove remote greenness; that remains a `gh run` step.

### Mission reconciliation — 2026-12-04

| ID | Confirmed contradiction | Disposition |
|---|---|---|
| D-15 | Inventory named a sixth/root module while Runtime treated as support | Correct current boundary/ownership maps; dated erratum preserves baseline observations. Actual roots are identity, tenancy, access, audit, runtime |
| D-16 | Constitution, security, target/product roadmap and implementation sequence still announce identity/audit/Angular absent or L04 next | Replace active summaries with bounded L04–L07 delivery and current evidence links; historical snapshots remain dated |
| D-17 | Docs index calls 204 backend / 100 frontend current; backup/tool counters drift after local fixes | Correct current totals to verified 251+8 local (2026-12-05; the remote run at `7e93b02` remains 245+8), 113 frontend local and 178 tools local, keeping older counts as history |
| D-18 | Two authenticated browser journeys claimed | Actual spec contains one anonymous redirect/CSP journey and one authenticated journey; correct current summaries, no browser rerun claimed |
| D-19 | Audit text still calls ADR-0024 B proposed and implies all retention forbidden | B accepted 2026-12-04; other slices deferred. Approved 90-day isolated executions remain distinct from broader activation/main purge |
| D-20 | G0 awaiting approval conflicts with an unqualified authoritative-status label | Working status index, historical requirements, evidence and approval authority separated; no inspected explicit G0 acceptance, no inferred approval |
| D-21 | Static resolver/capability contracts or AI/Cloud design described as wholly absent | Static resolution exists with a contract-type defect; distinguish executable absence from documented targets and operational availability |
| D-22 | Hash/manifest/source checks imply sealed provenance or verified recovery objectives | Dump GCM authentication does not seal JSON metadata; local age/restore timings are not measured end-to-end RPO/RTO |

The validator detects links/counter/anchor drift, not all semantic contradictions.
Known implementation exceptions and unresolved historical/G0 evidence are explicitly
recorded in the current state and risk register; this is not a claim of a completely
contradiction-free archive or a production qualification. The immutable blueprint,
470-entry target catalogue and approved decisions are preserved.

## Related documents

- [Current state](CURRENT-STATE.md)
- [Implementation evidence matrix](IMPLEMENTATION-EVIDENCE-MATRIX.md)
- [Foundation 9.5 adapted plan](FOUNDATION-9.5-ADAPTED-PLAN.md)
