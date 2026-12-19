# Foundation 9.5 closure — owner decision brief

**Decision status:** OWNER DECISIONS RECORDED 2026-12-16 — D1 option B (formal dated re-scope), D2 option A, D3 option A, D4 option A, D5 option A; **BOUNDED CLOSURE D5 APPROVED and Level B design package approved as design only on 2026-12-17** (see §5 and §6.1); no code or execution authorized.
**Delivery status:** PREPARED from dated evidence only. No database, container, backup, key, code, migration or CI action was performed for this brief. Closure record approved 2026-12-17 from executed G1–G3, G4 plan version 1 and the Level B design-only package.  
**Document validation status:** RECORDED — brief drafted 2026-12-14; owner decisions entered 2026-12-16 (§5); bounded closure and Level B design package approved 2026-12-17 (§6.1).

## 1. Purpose

The [global blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md) §23 makes Level A closing conditional on four items: H09 executed or formally re-scoped, real-volume acceptance, the Standard/PITR position, and X-01 resolution. This brief states what is already proven, what each decision means, its options and a recommendation. Nothing here authorizes an execution: each run still needs its own explicit owner go.

## 2. What is already established (dated)

| Area | State on 2026-12-14 | Evidence |
|---|---|---|
| Platform roots | Five closed Modulith roots; single approved `access -> audit::attempt-admission` edge | [CURRENT-STATE](CURRENT-STATE.md), [evidence matrix](IMPLEMENTATION-EVIDENCE-MATRIX.md) |
| L08 integrated qualification | Bounded acceptance recorded 2026-12-11 (option A); all fourteen items remain `NOT RUN` as full items, item 11 `ABSENT`, named exclusion for login/self-service audit | [decision dossier](phase-3/03-L08-DECISION-DOSSIER.md), [CURRENT-STATE](CURRENT-STATE.md) |
| H08 audit snapshot/dump | Executed 2026-12-12 at `8d710bb` on the disposable `authority_pro_l07_ui_test`; qualification-only | [adapted plan](FOUNDATION-9.5-ADAPTED-PLAN.md) |
| Recovery | Same-cluster V1 drill 2026-11-30; first main V1 archive 2026-12-07 (16,273 bytes, restore 232 ms); hash-equal off-site copy restored five times from the same host; first escrow recovery test passed | [ADR-0016](../adr/ADR-0016-backup-recovery-targets.md), [ADR-0028](../adr/ADR-0028-backup-passphrase-escrow.md) |
| H09 | D1–D6 decided option A on 2026-12-12, drill key pinned (keyId `b47869c4…`); execution DEFERRED 2026-12-12 — no machine-B restore, no negative run, no acceptance | [H09 dossier](phase-8/02-H09-MAIN-OFFSITE-RECOVERY-DOSSIER.md) |
| Main database | Still V1; ADR-0015 option B enforced by `MAIN_DATABASE_NOT_QUALIFIED` | [ADR-0015](../adr/ADR-0015-main-database-level.md) |
| Copy rehearsal (D4) | G1 restore, G2 migrate V2–V10 and G3 bounded security/qualification suite executed 2026-12-16 on the fixed copy `authority_pro_copy_rehearsal` (empty V1 skeleton); local copy qualification only, main stays V1 and unchanged; copy retained at V10 with marker, no drop | copy-rehearsal package §7 (ignored evidence under `tmp/`) |
| Rollback plan (G4) | Plan version 1 prepared 2026-12-16 as documentation only: scope, authority, six-step restore/cut-over, data-loss window and skeleton timings; no rollback executed, no timed rollback record | copy-rehearsal package §3 S4 |
| Level B contracts | Design-only package opened 2026-12-16: overview, catalogue record dialect, UCC, registry read model, dependency/compatibility rules, inert fixtures; prepared, approval pending, no code, machine validation `NOT RUN` | `docs/17-LEVEL-B-CONTRACTS` |
| Global blueprint decisions | ADR-0029 to ADR-0034 approved 2026-12-14 (option A); design only, no implementation | [ADR-0030](../adr/ADR-0030-catalogue-ucc-separation.md), [ADR-0034](../adr/ADR-0034-business-module-composition-root.md) |

## 3. Decisions at a glance

| ID | Question | Blueprint Level A exit wording | Status today |
|---|---|---|---|
| D1 | H09 off-site recovery: execute the bounded drill or formally re-scope it? | "H09 decision executed or formally re-scoped" | Formally re-scoped 2026-12-16 (option B): deferred until deployment or hosting, residual risk accepted |
| D2 | Real-volume acceptance: method and thresholds? | "real-volume acceptance" | Protocol and thresholds recorded 2026-12-16 (option A); acceptance withheld until a real-volume archive exists |
| D3 | Standard/PITR: which position for the Foundation? | "Standard/PITR position" | Lite is the only Foundation recovery target; Standard stays approved policy, inactive (option A, 2026-12-16) |
| D4 | X-01: keep the main database at V1 or reopen migration? | "X-01 resolution" | Option B kept (option A, 2026-12-16): main stays V1; copy-rehearsal package before any reopening |
| D5 | Closure record: what does Foundation 9.5 closure declare? | "Foundation closure" | Bounded closure APPROVED 2026-12-17 (option A) with the named limits of §6; Level B design package approved as design only 2026-12-17 (§6.1); Level B exit recorded at design level only 2026-12-17 (§6.1 item 12), no code authorized |

## 4. Decision details

### D1 — H09 off-site recovery

Facts: the off-site copy on `D:\AUTHORITY-BACKUPS` was only restored on the source host and container, so it is an off-site copy, not a host-loss proof. The H09 mechanics are decided and the drill key is pinned; the only missing element is a ready second machine.

- **Option A — execute the already-decided bounded drill.** On a ready isolated machine B, with a fresh archive under 24 h old, the owner-held drill key and the passphrase from the sealed envelope, run stages S0–S6 of the dossier. Closing requires `BACKUP_OK`, equal hashes on the medium, `BACKUP_VERIFY_OK` with `match.catalog/flyway/audit` true, every negative case refused or recorded, and preservation green. This is the only option that produces off-host evidence.
- **Option B — formal dated re-scope.** Record that H09 is deferred until deployment or hosting, with the residual risk explicitly accepted by the owner. The blueprint allows "executed or formally re-scoped", so Level A may close on that record; but no host-loss proof, no machine-B restore, Lite RPO/RTO unverified and ADR-0016 condition 3 unmet stay carried, and any production opening must still run the drill first.
- **Option C — close H09 on the existing restores.** Not supportable: same host, same container, no second machine, no drill signature. Rejected.

**Recommendation:** Option A if a second machine can be made ready; otherwise Option B, recorded as an accepted risk with the deployment gate carrying the drill. A deferred drill is not partial proof.

**Owner decision (2026-12-16): Option B — formal dated re-scope.** H09 is deferred until deployment or hosting; the residual risk is accepted by the owner and any production opening must still run the drill first. No host-loss proof, no machine-B restore, Lite RPO/RTO unverified and ADR-0016 condition 3 unmet are carried as named limits (§6). The drill kit and pinned key stay available for a later execution.

### D2 — Real-volume acceptance: method and thresholds

The Lite tier is RPO 24 h and RTO 4 h ([ADR-0016](../adr/ADR-0016-backup-recovery-targets.md)). Real volume means data created by actual use; a seeded or synthetic volume gives timing information only and never satisfies ADR-0016 condition 3.

Proposed method, to be recorded now and executed only later:

1. Source: the first archive of an operational database carrying real data, taken with the guarded tool as main source, passphrase typed at run time.
2. Destination: restore on an isolated machine (the machine-B contract of the [off-site drill plan](phase-8/01-OFFSITE-DRILL-PLAN.md)), never on the source host or its container.
3. Recorded measurements: archive bytes, dump and seal durations, restore duration, archive age at verify start, `match.catalog`, `match.flyway`, `match.audit`, `withinRpo`, `withinRto`, evidence identifier, owner acceptance.
4. Pass thresholds: archive age at verify start ≤ 24 h, restore duration ≤ 4 h, both within flags true, all matches true, provenance signature verified with the then-approved key.

Options:

- **Option A (recommended) — record the protocol and thresholds now; withhold acceptance until a real-volume archive exists.** The deployment gate carries the acceptance run. Costs nothing now and removes the undefined criterion from closure.
- **Option B — authorize a representative synthetic volume now** (for example 100 000 and 1 000 000 audit rows, DÉMO-marked) under a new provisioning package. Measures timing at scale, cannot satisfy condition 3, and adds a package; useful only if capacity timing is needed before go-live.
- **Option C — leave method and thresholds unrecorded.** Rejected: closure would carry an undefined criterion.

**Recommendation:** Option A. Option B only if the owner wants scaled timing evidence before go-live.

**Owner decision (2026-12-16): Option A — record the protocol and thresholds now; withhold acceptance until a real-volume archive exists.** The deployment gate carries the acceptance run.

### D3 — Standard/PITR position

ADR-0016 adopts two tiers: Lite (24 h / 4 h, dedicated single node) and Standard (15 min / 1 h, hosted, conditional on a WAL/PITR design and a hosting topology). The Standard tier is approved policy only; no WAL archiving, PITR, hosting or scheduler exists.

- **Option A (recommended) — Lite is the only recovery target under the Foundation; Standard stays approved policy, inactive until a WAL/PITR design and hosting decision.** No PITR work now. This states the position the blueprint asks for without creating a design obligation the Foundation does not need.
- **Option B — commission a design-only WAL/PITR ADR now** at Level B (no code, no hosting). Keeps Standard moving; costs a design cycle and can equally be done after closure.
- **Option C — withdraw Standard** through a successor ADR. Not recommended: it removes the target for a hosted tier without a need.

**Recommendation:** Option A; revisit at the hosting decision.

**Owner decision (2026-12-16): Option A — Lite is the only recovery target under the Foundation; Standard stays approved policy, inactive until a WAL/PITR design and a hosting decision.** No PITR work now.

### D4 — X-01 main database level

ADR-0015 option B keeps the main database at V1 and refuses data-capable modes with `MAIN_DATABASE_NOT_QUALIFIED` unless the disposable database is selected. The restore-drill trigger is met and the first sealed archive exists (2026-12-07). The five preconditions of a migration remain:

| Precondition (ADR-0015 §7) | State on 2026-12-14 |
|---|---|
| Restore drill | Same-cluster V1 drill and same-host off-site-copy restores done; machine-B drill deferred (D1) |
| Flyway `validate` and checksum audit | Green on disposable databases in CI; never run against the main database |
| Migration rehearsed on a copy, full security suite | Executed 2026-12-16: restore and V2–V10 migrate on the fixed copy, then bounded suite green (G1–G3) on the empty V1-skeleton copy only; not main, not real volume |
| Timed rollback plan | Plan version 1 prepared 2026-12-16 as documentation only; no rollback executed, no timed rollback record |
| Signed approval | Absent |

- **Option A (recommended) — keep option B.** Before any reopening, prepare a copy-rehearsal package: restore the sealed main V1 archive into a disposable copy, apply V2–V10 on that copy, run the full security and qualification suite on it, then write a timed rollback plan. This is the next logical step and touches no main data.
- **Option B — reopen and migrate the main database now.** Preconditions three, four and five are unmet and no deployment exists. Rejected as premature.
- **Option C — rebuild the main database as a fresh disposable copy.** Destructive, discards the V1 state. Rejected.

**Recommendation:** Option A; keep the main database at V1 until the copy-rehearsal package passes and the owner signs a reopening.

**Owner decision (2026-12-16): Option A — keep ADR-0015 option B.** The main database stays at V1; before any reopening, prepare the copy-rehearsal package (restore the sealed main V1 archive into a disposable copy, apply V2–V10 on that copy, run the full security and qualification suite, write a timed rollback plan), then a signed owner approval. The same-day G1–G3 execution and G4 plan preparation change nothing in D4: main stays V1; precondition 3 has local empty-skeleton-copy evidence only, and preconditions 4 and 5 remain unmet.

### D5 — Closure record

A bounded closure record would state: the G0 documentation pass at the closure commit (the [validation gates](../13-IMPLEMENTATION/VALIDATION-GATES.md) G0 checks documents, links, anchors, fixtures and diagrams only), the evidence inventory with its levels, and the named limits below. Level A closes only when D1 is resolved (executed or formally re-scoped with the risk recorded) and D2–D4 are recorded.

- **Option A (recommended) — bounded closure, then Level B contract design only.** Record closure with its named limits; open Level B work as already authorized by ADR-0030 and ADR-0034 (catalogue record dialect, UCC, registry read model, dependency and compatibility rules, inert fixtures). No runtime code before a separate approval.
- **Option B — keep Level A open until H09 is executed and real-volume acceptance exists.** The strict evidence-first path. Level B documentation may still proceed under "contracts first", with no code.
- **Option C — declare a broader closure (production readiness).** Rejected: the evidence does not support it (see §6).

**Recommendation:** Option A, conditional on D1–D4 being recorded.

**Owner decision (2026-12-16): Option A — bounded closure with the named limits of §6, then Level B contract design only** (catalogue record dialect, UCC, registry read model, dependency and compatibility rules, inert fixtures); no runtime code before a separate approval.

**Owner approval (2026-12-17): bounded closure D5 APPROVED as a design-only closure record, and the Level B design package 00–05 APPROVED as design baseline only** — no code, no schema file, no validator, no fixture runner, no runtime loading, no migration of the main database, no drop and no rollback. The named limits of §6 and the open items of §6.1 remain unchanged.

## 5. Decision sheet

| ID | Recommended | Owner choice | Date / evidence |
|---|---|---|---|
| D1 — H09 | A if machine B ready, else B | **B — formal dated re-scope** (deferred until deployment or hosting; residual risk accepted; deployment gate carries the drill) | 2026-12-16, this brief §4 D1 and §6 |
| D2 — Real-volume | A | **A — record protocol and thresholds now; acceptance withheld until a real-volume archive exists** | 2026-12-16, this brief §4 D2 |
| D3 — Standard/PITR | A | **A — Lite only under the Foundation; Standard approved policy, inactive** | 2026-12-16, this brief §4 D3 |
| D4 — X-01 | A | **A — keep option B; main stays V1; copy-rehearsal package before any reopening** | 2026-12-16, this brief §4 D4 |
| D5 — Closure | A, conditional on D1–D4 | **A — bounded closure with the named limits of §6; Level B contract design only** | 2026-12-16 decision; bounded closure and Level B design package approved 2026-12-17 (design only), this brief §4 D5 and §6.1 |

Owner instruction recorded on 2026-12-16: "go" given after presentation of the recommended set (D1 option B, D2–D4 option A, D5 option A). These decisions authorize no execution, migration, restore, drill, code or deployment by themselves.

## 6. Named limits a closure record must carry

- L08 bounded acceptance: no full fourteen-item PASS; items remain `NOT RUN`; item 11 `ABSENT`; item 13 browser-only; item 14 reused-draft PASS with limits; login and self-service audit absence is a named exclusion.
- H08 is qualification-only on the disposable database; no authenticity, main, off-site or production claim.
- H09 deferred: no host-loss or machine-B evidence, Lite RPO/RTO unverified, ADR-0016 condition 3 unmet.
- R-020: only the pinned drill key; no production key or signature; key custody open.
- R-019: the COMMIT-window fault and main-database scope remain unproven.
- R-025: runtime ownership and privilege proof pending; catalog fingerprints are partial.
- R-008: main-database audit scope, trusted reference custody and slices C, A and D remain open.
- X-02: no TLS/proxy deployment rehearsal; the production profile is tested at slice level only.
- U-08: no representative database-backed load, query counts or SLO; mutation testing absent; the ignore list is untested against a real finding.
- No production deployment, no main-database migration, no scheduler, no production signing key.

### 6.1 Bounded closure record — APPROVED 2026-12-17 (design-only limits)

This is the approved bounded closure record under D5 option A. D1 is resolved by its formal dated re-scope and D2–D5 are recorded (2026-12-16); on 2026-12-17 the owner approved the bounded closure and the Level B design package 00–05 as design baseline only. This approval authorizes no code and no execution: no migration, restore, rollback, drop, drill, container, database, backup or deployment action.

**Gate readiness**

- Copy rehearsal: G1 restore, G2 migrate V2–V10 and G3 bounded suite executed 2026-12-16 on the fixed copy `authority_pro_copy_rehearsal` (empty V1 skeleton); copy retained at V10 with its marker, no drop and no rollback; main canonical fingerprint unchanged at V1 (`b78ef7702dbacb57e1ec80d61fc20d98b86be5554cf511cc2fa099c57de1af41`, 18 entries, one V1 Flyway row); final `environment:verify` green with three protected containers unchanged. G4 rollback plan version 1 is documentation only, with no timed rollback record.
- Documentation gate: local `npm run check:docs` reports 0 errors, 122 documents, 1621 links, 12 diagrams; `npm test` 337 passing; local `check:backend` 283 unit/architecture/contract and 8 packaged tests with Spotless clean; local frontend coverage green. Before the approval edit, remote CI was 5/5 green at `1966f0d` (run 49982719568). The gates are re-run on the approval commit; its CI result is tracked in the remote workflow run.
- Evidence inventory by level: E5 local copy (G1–G3: L04 36 checks, L05 47, L06 19, L07 eleven journeys and verify, L08 252 checks PASS with `acceptance=false` and global items `NOT RUN`, item 11 `ABSENT`, lifecycle/reset/sessions/retention/integrity anchor-verify MATCH); E4 local/remote (packaged backend, frontend and tool suites, five CI jobs including V1–V10 on an empty disposable database); E4 qualification-only (H08 audit snapshot/dump on the disposable database); E1/E2 design and decision records (G4 plan v1, H09 dossier and D1 re-scope, ADR-0029–0034, Level B design package 00–05 approved as design baseline). The named limits of §6 remain part of this closure record unchanged.
- ADR-0015 §7 preconditions: 1 restore drill met as same-host evidence, machine-B/H09 deferred under D1 option B; 2 Flyway validate/checksum exercised on disposable databases and the copy, never on main; 3 local copy qualification executed on the empty V1 skeleton only; 4 timed rollback plan unmet (documentation version 1 only); 5 signed approval within this record covers bounded closure only, never a main-database migration. Main stays at V1 under D4 option A.

**Level B approval status (design-only; Level B exit recorded at design level only 2026-12-17)**

1. Owner reviewed the G4 plan version 1 and this closure record, and approved the bounded closure as closure commit candidate — **recorded 2026-12-17**.
2. Gates re-run on the approval commit (`npm run check:docs`, `npm test`, remote CI); commit and run identifiers tracked in git history and the remote workflow run — **re-run on the approval commit**.
3. Owner approval of the Level B design package 00–05 — **APPROVED as design baseline only 2026-12-17**.
4. Catalogue dialect name `authority-catalogue-record` and initial version `0.1.0` — **confirmed as design baseline 2026-12-17**.
5. Identifier-length spike and pattern decision — **MEASURED AND DECIDED (design only) 2026-12-17** (result in 01 §4.1): 7/7 illustrative IDs fit 3–128 and both patterns (lengths 30–45); decisions recorded: catalogue pattern tightened to forbid trailing/doubled hyphens (7/7 IDs still valid, both edge cases rejected), variable-segment budget ≤ 115, namespaces kept separate with no 1:1 mapping; design rules only, no validator.
6. Physical storage and availability query contract for the registry read model — **DECIDED (design only) 2026-12-17** in 03 §6.1–§6.3: in-memory projection only, internal read-only query port without HTTP, startup scan only; assembler placement decided separately in item 11 (03 §6.4); any persistence needs its own approval.
7. ADR-0030 §5 envelope refinement (identity fields) — **confirmed as design baseline 2026-12-17**.
8. Level C machine validation of the inert fixtures (validator and conformance tests) — **AUTHORIZED AND EXECUTED 2026-12-17 (test-only)** under a separate explicit owner go naming Level C: `tools/catalogue-record-validator.mjs`, `tools/level-c-fixtures.mjs`, `tools/level-c-conformance.test.mjs` (33 tests: 12 register §11 conformance, 8 fixtures, 13 validator checks); `npm test` 370/370 and `check:docs` green locally; manifest `0.1.0` schema SHA-256 unchanged; no runtime loading code, schema file, projection, storage, endpoint or database action.
9. Copy drop, G4 real-volume rollback timing, main migration/reopening and H09 execution — **still behind their own explicit owner go**; no production opening without H09.
10. Owner sign-off on this closure record — **recorded 2026-12-17**; final approval commit, CI run and remaining named limits carried as above.
11. Assembler placement of the registry read model (03 §6.4) — **DECIDED (design only) 2026-12-17**: option A — inside the existing `runtime` root, adjacent to the L06 catalogue assembler, fed by compiled provider-owned declaration resources at startup; no new root, edge, named export or manifest field; how owner-established states reach an availability evaluation was decided later the same day in item 12 (03 §6.5); no code authorized.
12. Owner-delegated design decisions of 2026-12-17 (next batch of recommended decisions, design only) — **RECORDED**: (a) availability composition boundary in 03 §6.5 — the read-model port returns projection facts only, `currently executable` is composed only at the enforcement point holding the caller's Access decision on the request path, missing owner input fails closed; (b) twelfth failure code `AUTHORIZATION_DENIED` in 03 §4, distinct from `ENTITLEMENT_MISSING`, exercised on the test-only reference evaluator (`tools/level-c-conformance.test.mjs`, still 33 tests, `npm test` 370/370 local); (c) compatibility tuple record format in 04 §4.1 and deprecation window with migration-plan record in 04 §4.2 (at least 180 days and at least one providing-module minor release, whichever ends later; removal only at the next major with a migration plan); (d) component-type wording corrected to twenty-three in 01 §6 (enumeration and dialect contents unchanged, test-only validator untouched); (e) **Level B exit recorded at design level only** (00 §3): exit evidence met as approved design artifacts plus test-only fixture validation, with no schema file, runtime validator, projection, assembler, endpoint, storage or registry code; (f) Level C contract design prepared design-only in `docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` — eight contracts (governed descriptors, capability registration, dependency resolution, lifecycle plan, version compatibility, UI contribution, trust boundary, technical package validation), all `À CONCEVOIR`, Level C not started in code; (g) ADR-0035 (`docs/adr/ADR-0035-level-c-extensibility-contracts.md`) accepted at design level only recording the Level C baseline, fixing the UI contribution shape on the frozen manifest `ui.contributions[]` entry (`navigation` only, symbolic `routeKey`, declared `permission`) and adding a Level C implementation plan sketch (slices 0–4, proposal only, NOT AUTHORIZED).
13. Level C slice 0 (test-only record validators and inert fixtures) — **AUTHORIZED AND EXECUTED TEST-ONLY 2026-12-18** under an explicit owner go naming slice 0 only: `tools/level-c-records-validator.mjs`, `tools/level-c-slice0-fixtures.mjs`, `tools/level-c-slice0.test.mjs` (13 tests; local `npm test` 383/383); six fail-closed validators (tuple record, tuple list conflict, migration plan, lifecycle transition, UI contribution, package record); manifest `0.1.0` and its schema untouched; no runtime code, schema file, migration or new dependency; slices 1–4 remain NOT AUTHORIZED.
14. Level C slice 1 (governed descriptors and capability registration inside the existing `runtime` root) — **AUTHORIZED AND EXECUTED 2026-12-18** under an explicit owner go naming slice 1 only: fail-closed runtime catalogue-record validator `CatalogueRecordValidator` (with `CatalogueRecord`, `CatalogueRecordException`), single-writer capability registration projection `CapabilityRegistry`/`CapabilityRegistryAssembler` (states `DECLARED -> VALIDATED -> REGISTERED`; duplicate ids reject every declaration with `CAPABILITY_AMBIGUOUS`, plus `OWNERSHIP_CONFLICT` when owners differ; undeclared permissions reject with `PERMISSION_UNDECLARED`), startup classpath scan `ClasspathCapabilityRegistryLoader` of `classpath*:authority-pro/catalogue-records/*.json` (no packaged record resource exists, so the packaged scan is empty and healthy) and bean wiring `CapabilityRegistryConfiguration`, all inside the existing `runtime` root; UI contributions from frozen manifests are shape- and permission-validated and projected; 24 new backend tests (12 registry, 9 validator, 3 loader); local `check:backend` 307 unit/architecture/contract at that slice (327 after slice 2) and 8 packaged tests with Spotless, JaCoCo and architecture tests green; manifest `0.1.0` and its schema untouched; no new root, edge, named export, manifest field, HTTP endpoint, health indicator, schema file, migration or new dependency; a registered entry never grants a permission, entitlement, installation, activation or execution right; slices 2–4 remain NOT AUTHORIZED at that point.
15. Level C slice 2 design preparation (design only) — **PREPARED 2026-12-18, NOT AUTHORIZED at preparation time**: proposed read-only dependency resolution and lifecycle-plan evaluation over registered entries inside the existing `runtime` root (registered declaration facts, three query kinds of the internal read-only port without HTTP, exact-only rules, `DEPENDENCY_CYCLE` diagnostic, proposed closed lifecycle transition table, planned tests), recorded in `docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` §12; superseded the same day by item 16.
16. Level C slice 2 (read-only dependency resolution, lifecycle-plan evaluation and internal read-only query port inside the existing `runtime` root) — **AUTHORIZED AND EXECUTED 2026-12-18** under an explicit owner go naming slice 2 and confirming the seven design preparation decisions of item 15: `runtime.application.DependencyResolver` (read-only exact-only resolution over registered entries, deterministic Kahn order with lexicographic tie-break, `DEPENDENCY_CYCLE` diagnostics via strongly connected components, degraded optional facts, sorted diagnostics), `runtime.application.LifecyclePlanEvaluator` (closed nine-state transition table, slice 0 shape codes, registered-state agreement, guards checked for presence only), `runtime.application.CapabilityReadModel` (internal read-only query port resolving, explaining and listing the seven logical views; `executable` always `false`, missing owner inputs `AUTHORIZATION_DENIED` and `ENTITLEMENT_MISSING`, undeclared views `VIEW_SOURCE_UNDECLARED`) wired as `@Bean capabilityReadModel` in `CapabilityRegistryConfiguration`; `CatalogueRecord`, `CatalogueRecordValidator`, `CapabilityRegistry` and `CapabilityRegistryAssembler` extended to retain validated dependency facts and the validated `declaredId` without changing any validation rule; 20 new backend tests (`DependencyResolverTest` 8, `LifecyclePlanEvaluatorTest` 6, `CapabilityReadModelTest` 6); local `check:backend` 327 unit/architecture/contract and 8 packaged tests with Spotless, JaCoCo and architecture tests green; manifest `0.1.0` and its schema untouched; no new root, edge, named export, manifest field, HTTP endpoint, health indicator, schema file, migration, new dependency or packaged catalogue record resource; no solver, no activation, no data deletion and no grant; slices 3–4 remain NOT AUTHORIZED and Level C is not exited.
17. Level C slice 3 design preparation (design only) — **PREPARED 2026-12-18, NOT AUTHORIZED; SUPERSEDED by item 18 on 2026-12-19**: proposed read-only compatibility evaluation over recorded tuple facts and technical package validation logic returning `PASS`/`REJECT` with bounded codes inside the existing `runtime` root (pure classes, caller-supplied immutable facts, no Spring bean, no startup scan, no build/CI wiring, presence-only provenance, no `CapabilityReadModel` change), recorded in `docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` §12.
18. Level C slice 3 (read-only compatibility evaluation and pure technical package validation inside the existing `runtime` root) — **AUTHORIZED AND EXECUTED 2026-12-19** under an explicit owner go naming slice 3 and confirming the item 17 decisions: `runtime.application.CompatibilityEvaluator` (exact-only lookup over caller-supplied `04` §4.1 tuple facts, six closed states, `COMPATIBILITY_UNTESTED` with no seventh state, `CONTRACT_INCOMPATIBLE` on conflicts, `INVALID_RECORD` on malformed input, deterministic and non-mutating, no cache and no grant) and `runtime.application.TechnicalPackageValidator` (pure validation of already-assembled package facts, `PASS` with an empty code list only when metadata is valid, otherwise `REJECT` with bounded sorted codes; reuses `CapabilityRegistry`, `ModuleCatalogue` and `DependencyResolver`; presence-only `PROVENANCE_MISSING`; prohibited-content and size guards; claimed-outcome consistency with `OUTCOME_CODE_CONFLICT`/`CODE_REQUIRED`); 11 new backend tests (`CompatibilityEvaluatorTest` 5, `TechnicalPackageValidatorTest` 6); local `check:backend` 338 unit/architecture/contract (up from 327 after slice 2, 307 after slice 1) and 8 packaged tests with Spotless, JaCoCo and architecture tests green; manifest `0.1.0` and its schema untouched; no new root, edge, named export, manifest field, HTTP endpoint, health indicator, schema file, migration, new dependency, packaged catalogue record resource, Spring bean, startup scan, classpath tuple loader, Maven plugin or CI wiring; no `CapabilityReadModel` change and no compatibility view; evaluation never returns `executable: true`; slice 4 remains NOT AUTHORIZED and Level C is not exited.
19. Level C slice 4 design preparation (design only, owner-delegated) — **PREPARED 2026-12-19, NOT AUTHORIZED; SUPERSEDED by item 20 on 2026-12-19**: proposed read-only provenance verification inside the existing `runtime` root (one pure class `runtime.application.ProvenanceVerifier` over caller-supplied immutable facts; detached Ed25519 signature through the JDK with no new dependency, over a derived domain-separated canonical provenance statement; caller-supplied trust anchors with none shipped; two closed trust levels; outcomes `VERIFIED`/`UNTRUSTED` with a closed code set; no Spring bean, startup scan, loader, build/CI wiring or change to slices 1–3), recorded in `docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` §12. It authorizes no code, no verification, no registration gate and no key, secret or credential action; trust anchor source and custody, release signing, artefact digest observation, owner approval recording and enforcement at registration stay undecided.
20. Level C slice 4 (pure read-only provenance verification inside the existing `runtime` root) — **AUTHORIZED AND EXECUTED 2026-12-19** under an explicit owner go naming slice 4 and its ephemeral in-memory test keys and confirming the item 19 decisions: `runtime.application.ProvenanceVerifier` (re-runs `TechnicalPackageValidator` and never accepts a claimed `PASS`; derives the signed bytes from the statement fields under a domain tag; binds the statement to the package subject digest, the observed artefact digest, one admitted trust level and exactly one caller-supplied trust anchor with a recomputed key id; verifies one detached Ed25519 signature through the JDK; requires a matching owner approval fact for `approved-module-package`; `VERIFIED` with an empty code list or `UNTRUSTED` with bounded sorted codes; deterministic and non-mutating); 16 new backend tests (`ProvenanceVerifierTest`) using Ed25519 key pairs generated in JVM memory per test and never written to disk; local `check:backend` 354 unit/architecture/contract (up from 338 after slice 3) and 8 packaged tests with Spotless, JaCoCo and architecture tests green; manifest `0.1.0` and its schema untouched; no new root, edge, named export, manifest field, HTTP endpoint, health indicator, schema file, migration, new dependency, packaged catalogue record resource, Spring bean, startup scan, loader, Maven plugin or CI wiring; no change to the slices 1–3 classes; no trust anchor shipped, no real, release or drill key, no signing tool and no signed artefact; registration is gated on no verification result; `VERIFIED` never means safe, registered, installed, activated, authorized, entitled or executable; every slice of the plan sketch is executed, no further implementation scope is authorized and Level C is not exited.

Later on 2026-12-17, under the separate explicit owner go naming Level C, item 8 was executed as test-only tooling under `tools/` (see `05-INERT-FIXTURES.md` §6 in `docs/17-LEVEL-B-CONTRACTS/`). That execution authorizes nothing beyond test-only tooling. Later still on 2026-12-17 the owner delegated the next batch of recommended design decisions (item 12): Level B exit is recorded at design level only and the Level C contract design is prepared design-only; that delegation authorizes no code, no runtime artifact and no description of Level C as started. Items 5–7 keep their design-only status, and items 9–10 are unchanged. On 2026-12-18 an explicit owner go naming slice 0 only led to item 13: test-only record validators and inert fixtures under `tools/`, recorded in `docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` §12; it authorizes no runtime code and no slice 1–4. A later explicit owner go on 2026-12-18 naming slice 1 only led to item 14: governed descriptors and capability registration inside the existing `runtime` root, recorded in `docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` §12 and `docs/adr/ADR-0035-level-c-extensibility-contracts.md` §7; it authorizes no slice 2–4 and Level C is not exited. On 2026-12-18 a slice 2 design preparation (design only, item 15) was recorded without any go: it authorizes no slice 2 code, query port or runtime evaluation. Later on 2026-12-18 an explicit owner go naming slice 2 and confirming the item 15 decisions led to item 16: read-only dependency resolution, lifecycle-plan evaluation and internal read-only query port inside the existing `runtime` root, recorded in `docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` §12 and `docs/adr/ADR-0035-level-c-extensibility-contracts.md` §7; it authorizes no slice 3–4 and Level C is not exited. Also on 2026-12-18 a slice 3 design preparation (design only, item 17) was recorded without any go: it authorizes no slice 3 code, no build wiring, no provenance verification and no `CapabilityReadModel` change. On 2026-12-19 an explicit owner go naming slice 3 and confirming the item 17 decisions led to item 18: read-only compatibility evaluation and pure technical package validation inside the existing `runtime` root, recorded in `docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` §12 and `docs/adr/ADR-0035-level-c-extensibility-contracts.md` §7; it authorizes no slice 4 and Level C is not exited. Later on 2026-12-19 a slice 4 design preparation (design only, owner-delegated, item 19) was recorded without any go: it authorized no slice 4 code, no provenance or signature verification, no registration gate, no wiring and no key, secret or credential action. Later still on 2026-12-19 an explicit owner go naming slice 4 and its ephemeral in-memory test keys, confirming the item 19 decisions, led to item 20: pure read-only provenance verification inside the existing `runtime` root, recorded in `docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` §12 and `docs/adr/ADR-0035-level-c-extensibility-contracts.md` §7; it ships no trust anchor, gates no registration, authorizes no real key, signing tool or signed artefact, and Level C is not exited.

## 7. What this brief does not authorize

Any H09 execution, backup, restore, key action, main-database migration, container or database action, code, migration, CI change, deployment or release. The owner approval of 2026-12-17 is design-only: it approves the bounded closure record and the Level B design baseline without authorizing any implementation, validator, storage, drop or rollback. The [open risks](OPEN-RISKS-AND-UNKNOWNs.md) and the [adapted plan](FOUNDATION-9.5-ADAPTED-PLAN.md) remain the tracking documents.

## Related documents

- [Current state](CURRENT-STATE.md)
- [Implementation evidence matrix](IMPLEMENTATION-EVIDENCE-MATRIX.md)
- [Open risks and unknowns](OPEN-RISKS-AND-UNKNOWNs.md)
- [Adapted Foundation 9.5 plan](FOUNDATION-9.5-ADAPTED-PLAN.md)
- [X-01 revisit brief](X-01-REVISIT-BRIEF.md)
- [H09 decision dossier](phase-8/02-H09-MAIN-OFFSITE-RECOVERY-DOSSIER.md)
- [Off-site drill plan](phase-8/01-OFFSITE-DRILL-PLAN.md)
- [Backup and restore runbook](phase-8/00-BACKUP-RESTORE-RUNBOOK.md)
- [ADR-0015 — Main database level](../adr/ADR-0015-main-database-level.md)
- [ADR-0016 — Backup and recovery targets](../adr/ADR-0016-backup-recovery-targets.md)
- [ADR-0027 — Authenticated manifest provenance](../adr/ADR-0027-authenticated-backup-manifest-provenance.md)
- [ADR-0028 — Backup passphrase escrow](../adr/ADR-0028-backup-passphrase-escrow.md)
- [Validation gates](../13-IMPLEMENTATION/VALIDATION-GATES.md)
- [Global master blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md)
