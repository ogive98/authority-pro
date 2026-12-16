# Foundation 9.5 closure — owner decision brief

**Decision status:** OWNER DECISIONS RECORDED 2026-12-16 — D1 option B (formal dated re-scope), D2 option A, D3 option A, D4 option A, D5 option A; see §5.
**Delivery status:** PREPARED from dated evidence only. No database, container, backup, key, code, migration or CI action was performed for this brief.
**Document validation status:** RECORDED — brief drafted 2026-12-14; owner decisions entered 2026-12-16 (§5).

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
| Global blueprint decisions | ADR-0029 to ADR-0034 approved 2026-12-14 (option A); design only, no implementation | [ADR-0030](../adr/ADR-0030-catalogue-ucc-separation.md), [ADR-0034](../adr/ADR-0034-business-module-composition-root.md) |

## 3. Decisions at a glance

| ID | Question | Blueprint Level A exit wording | Status today |
|---|---|---|---|
| D1 | H09 off-site recovery: execute the bounded drill or formally re-scope it? | "H09 decision executed or formally re-scoped" | Formally re-scoped 2026-12-16 (option B): deferred until deployment or hosting, residual risk accepted |
| D2 | Real-volume acceptance: method and thresholds? | "real-volume acceptance" | Protocol and thresholds recorded 2026-12-16 (option A); acceptance withheld until a real-volume archive exists |
| D3 | Standard/PITR: which position for the Foundation? | "Standard/PITR position" | Lite is the only Foundation recovery target; Standard stays approved policy, inactive (option A, 2026-12-16) |
| D4 | X-01: keep the main database at V1 or reopen migration? | "X-01 resolution" | Option B kept (option A, 2026-12-16): main stays V1; copy-rehearsal package before any reopening |
| D5 | Closure record: what does Foundation 9.5 closure declare? | "Foundation closure" | Bounded closure recorded 2026-12-16 (option A) with the named limits of §6; Level B contract design only |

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
| Migration rehearsed on a copy, full security suite | Not done: no V1 archive copy has been migrated and qualified |
| Timed rollback plan | Not done |
| Signed approval | Absent |

- **Option A (recommended) — keep option B.** Before any reopening, prepare a copy-rehearsal package: restore the sealed main V1 archive into a disposable copy, apply V2–V10 on that copy, run the full security and qualification suite on it, then write a timed rollback plan. This is the next logical step and touches no main data.
- **Option B — reopen and migrate the main database now.** Preconditions three, four and five are unmet and no deployment exists. Rejected as premature.
- **Option C — rebuild the main database as a fresh disposable copy.** Destructive, discards the V1 state. Rejected.

**Recommendation:** Option A; keep the main database at V1 until the copy-rehearsal package passes and the owner signs a reopening.

**Owner decision (2026-12-16): Option A — keep ADR-0015 option B.** The main database stays at V1; before any reopening, prepare the copy-rehearsal package (restore the sealed main V1 archive into a disposable copy, apply V2–V10 on that copy, run the full security and qualification suite, write a timed rollback plan), then a signed owner approval.

### D5 — Closure record

A bounded closure record would state: the G0 documentation pass at the closure commit (the [validation gates](../13-IMPLEMENTATION/VALIDATION-GATES.md) G0 checks documents, links, anchors, fixtures and diagrams only), the evidence inventory with its levels, and the named limits below. Level A closes only when D1 is resolved (executed or formally re-scoped with the risk recorded) and D2–D4 are recorded.

- **Option A (recommended) — bounded closure, then Level B contract design only.** Record closure with its named limits; open Level B work as already authorized by ADR-0030 and ADR-0034 (catalogue record dialect, UCC, registry read model, dependency and compatibility rules, inert fixtures). No runtime code before a separate approval.
- **Option B — keep Level A open until H09 is executed and real-volume acceptance exists.** The strict evidence-first path. Level B documentation may still proceed under "contracts first", with no code.
- **Option C — declare a broader closure (production readiness).** Rejected: the evidence does not support it (see §6).

**Recommendation:** Option A, conditional on D1–D4 being recorded.

**Owner decision (2026-12-16): Option A — bounded closure with the named limits of §6, then Level B contract design only** (catalogue record dialect, UCC, registry read model, dependency and compatibility rules, inert fixtures); no runtime code before a separate approval.

## 5. Decision sheet

| ID | Recommended | Owner choice | Date / evidence |
|---|---|---|---|
| D1 — H09 | A if machine B ready, else B | **B — formal dated re-scope** (deferred until deployment or hosting; residual risk accepted; deployment gate carries the drill) | 2026-12-16, this brief §4 D1 and §6 |
| D2 — Real-volume | A | **A — record protocol and thresholds now; acceptance withheld until a real-volume archive exists** | 2026-12-16, this brief §4 D2 |
| D3 — Standard/PITR | A | **A — Lite only under the Foundation; Standard approved policy, inactive** | 2026-12-16, this brief §4 D3 |
| D4 — X-01 | A | **A — keep option B; main stays V1; copy-rehearsal package before any reopening** | 2026-12-16, this brief §4 D4 |
| D5 — Closure | A, conditional on D1–D4 | **A — bounded closure with the named limits of §6; Level B contract design only** | 2026-12-16, this brief §4 D5 |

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

## 7. What this brief does not authorize

Any H09 execution, backup, restore, key action, main-database migration, container or database action, code, migration, CI change, deployment or release. The [open risks](OPEN-RISKS-AND-UNKNOWNs.md) and the [adapted plan](FOUNDATION-9.5-ADAPTED-PLAN.md) remain the tracking documents.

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
