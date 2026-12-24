# X-01 revisit brief — main database level

**Status:** DECISION SUPPORT ONLY — 2026-11-30. No decision is taken or implied;
[ADR-0015](../adr/ADR-0015-main-database-level.md) option B stays in force until
the owner explicitly reopens it. This document records what changed since the ADR
and what each option would require. **Dated revisit update — 2026-12-23:**
section 7 restates the five ADR-0015 preconditions and their dated state; no
reopening is requested and option B stays in force. **Dated P4 update - 2026-12-24:**
production hardening preparation landed as templates and a runbook (not deployed,
not activated) with a disposable Standard/PITR validation; this does not reopen
ADR-0015, does not satisfy any of the five preconditions and leaves option B,
the V1 guard and the launcher production-mode refusal unchanged.

## 1. Why the decision is due for review

ADR-0015 makes a successful restore drill of the current database the first
revisit trigger. That drill passed on 2026-11-30: `authority_pro` (V1) was dumped
read-only (16,223 bytes, 282 ms), restored into `authority_pro_restore_drill`
(199 ms) and the 18 catalog entries and Flyway history compared equal. The
trigger is met; reopening remains an owner choice.

What has not changed:

- The main database is still at V1; V2–V5 exist only as migrations and inside
  disposable CI/qualification databases.
- The guarded backup tool (`backup:run`, `backup:verify`) exists and is
  unit-tested but has never been executed; no sealed archive of any database
  exists.
- The destination is deferred, so no archive can be called off-host and no
  timed off-site drill has run. The synthetic DÉMO source is prepared but its
  database does not exist.
- No deployment exists, so the second ADR-0015 trigger (a deployment decision)
  is not active.

## 2. ADR-0015 §7 preconditions, mapped

| Precondition | State on 2026-11-30 |
|---|---|
| Restore drill | Done, but same-cluster and on an empty V1 dataset; no off-host copy, no real volume, no timing against a target |
| Flyway `validate` and checksum audit | Done on disposable databases (CI applies V1–V5, validates checksums, no-op rerun); never against the main database |
| Migration rehearsed on a copy, full security suite | Not done: no copy of the main database exists and no archive was produced |
| Timed rollback plan | Not done: no rollback rehearsal, and rollback after a main migration is not designed |
| Signed approval | Absent |

Three of the five preconditions depend on backup capability that has not yet
been exercised even once.

## 3. Options

**A. Reopen now and migrate the main database to V5.**
Requires, in order: a sealed archive of the main database, a rehearsal on a
restored copy, a rollback plan with timing, the full security suite on the
migrated copy, then a signed decision. The main database is the only V1
instance; a failed migration without a verified archive has no recovery path.
This option cannot be executed safely today.

**B. Keep option B — strict disposable-database operation (recommended).**
No main-database contact; all migration, security and UI evidence keeps running
on disposable databases; the launcher keeps refusing `data-local`,
`migrate-local` and `provision-local` against the main database. Cost: no
persistent application environment and no deployment, since both require the
migration.

**C. Intermediate step: exercise the backup path without migrating.**
Authorize `npm run backup:run` against the main database, read-only, into an
owner-supplied absolute destination, then `npm run backup:verify`. This creates
the first real sealed archive, proves dump/encryption/retention on real
metadata, and feeds precondition 3. It requires an off-host-or-accepted
destination and a passphrase typed at run time; it touches no schema and
decides nothing about the migration.

## 4. Recommendation

Stay on B. The next gate is C: produce and verify one sealed archive of the main
database, then decide whether the remaining preconditions (copy rehearsal,
rollback timing, security suite) are sufficient to open A. A synthetic DÉMO drill
does not substitute for this step and does not close
[ADR-0016](../adr/ADR-0016-backup-recovery-targets.md) condition 3.

## 5. Owner questions (each unlocks one action)

1. Do you keep option B until a sealed archive of the main database exists and
   verifies? (Recommended.)
2. If yes, do you supply the absolute destination for that first archive, and
   is it off-host or a local folder accepted as test-only?
3. When archive verification passes, do you want the copy rehearsal and rollback
   timing prepared as the next package, or does the decision wait for real data?

## 6. Not decided, not proven

- No main-database migration, archive, copy rehearsal or rollback plan exists.
- This brief takes no decision; only an owner decision recorded in
  [ADR-0015](../adr/ADR-0015-main-database-level.md) or a successor ADR can
  change the main database level.

## 7. Dated revisit update — 2026-12-23 (documentation only, no reopening requested)

This is a read-only status restatement prepared on 2026-12-23 from dated
evidence already in the repository. **No reopening of X-01 is requested or
implied:** [ADR-0015](../adr/ADR-0015-main-database-level.md) option B stays in
force, the main database stays at V1, and `data-local`, `migrate-local` and
`provision-local` keep refusing it with `MAIN_DATABASE_NOT_QUALIFIED` unless
the disposable database is selected. Nothing here is a signed approval, a
migration, a backup, a restore, a drop or a container/database action, and no
main-database contact was made for it.

### 7.1 The five ADR-0015 preconditions, cited

ADR-0015, § "Decision (accepted 2026-11-30)", states: "Any future migration of
the main database requires a new explicit owner decision that satisfies the
five preconditions of the map (§7): restore drill, Flyway `validate` and
checksum audit, migration on a copy followed by the full security suite, a
timed rollback plan, and a signed approval." The Phase 2 database map §7 lists
them as:

1. Restore drill of the current database into an isolated instance.
2. Flyway `validate` plus a checksum audit of V1–V5.
3. Migration on a copy, followed by the full security suite.
4. Rollback plan reviewed and timed.
5. Owner-signed approval referencing this map.

The migration chain has since grown from V1–V5 to V1–V10; the precondition
keeps its meaning as a validation and checksum audit of the chain before any
main migration.

### 7.2 State of each precondition on 2026-12-23

| Precondition | Dated state on 2026-12-23 |
|---|---|
| 1. Restore drill | Same-cluster V1 restore drill passed 2026-11-30 (dump 282 ms, restore 199 ms, catalog and Flyway equal, target dropped). The first sealed archive of the main V1 database was created and verified 2026-12-07 (16,273 bytes, local restore 232 ms), and the external-drive copy was restored four times from the same host and container (312, 223, 252, 333 ms). The host-loss machine-B drill stays deferred under D1 option B (2026-12-16); no real-volume timing and no host-loss rehearsal exists, and the ADR-0016 acceptance condition is not met |
| 2. Flyway `validate` plus checksum audit | Green on disposable databases in CI (V1–V10 apply, checksum validation, no-op rerun); never run against the main database. On the fixed copy the V2–V10 migrate committed with ten Flyway rows confirmed read-only; a repeat count 0 and a separate `validate` were not run |
| 3. Migration on a copy, full security suite | G1 restore, G2 migrate to V2–V10 and G3 bounded suite were executed 2026-12-16 on the marked copy `authority_pro_copy_rehearsal`; the copy is the empty V1 skeleton only — not the main database, not real volume — and is retained at V10 without a drop |
| 4. Timed rollback plan | G4 plan version 1 was prepared 2026-12-16 as documentation only; no rollback was executed, no timed rollback record exists and there is no real-volume timing. Unmet |
| 5. Owner-signed approval | Absent for any main migration. D4 option A (2026-12-16) keeps option B, and the 2026-12-17 bounded-closure approval covers bounded closure only, never a main-database migration |

**Dated P4 update - 2026-12-24:** the P4 preparation adds deployment templates,
a production hardening runbook and a disposable PostgreSQL 16.16 PITR
validation on isolated containers only. It does not touch the main database
`authority_pro` (still V1, never opened), does not implement a production
launcher mode or datasource activation, does not create a real archive or
off-host copy, does not run a timed restore and does not satisfy any of the
five preconditions above. No reopening is requested; ADR-0015 option B stays in
force and the refusal rules remain unchanged. See the
[production hardening runbook](../19-LEVEL-D-EXECUTION/03-PRODUCTION-HARDENING-RUNBOOK.md).

The 2026-11-30 tables in §2 above are dated evidence and are not rewritten;
this section is the current restatement. No reopening is requested: the guard
and the refusal rules stay, and only a separate explicit owner decision that
satisfies the five preconditions (including the signed approval) could change
the main database level.

## Related

- [ADR-0015 — Main database level](../adr/ADR-0015-main-database-level.md)
- [ADR-0016 — Backup and recovery targets](../adr/ADR-0016-backup-recovery-targets.md)
- [Backup and restore runbook](phase-8/00-BACKUP-RESTORE-RUNBOOK.md)
- [Off-site drill plan](phase-8/01-OFFSITE-DRILL-PLAN.md)
- [Production hardening runbook - prepared, not deployed (P4)](../19-LEVEL-D-EXECUTION/03-PRODUCTION-HARDENING-RUNBOOK.md)
- [Current state](CURRENT-STATE.md)
- [Implementation evidence matrix](IMPLEMENTATION-EVIDENCE-MATRIX.md)
