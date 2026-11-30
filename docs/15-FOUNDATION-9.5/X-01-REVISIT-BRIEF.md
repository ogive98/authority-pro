# X-01 revisit brief — main database level

**Status:** DECISION SUPPORT ONLY — 2026-11-30. No decision is taken or implied;
[ADR-0015](../adr/ADR-0015-main-database-level.md) option B stays in force until
the owner explicitly reopens it. This document records what changed since the ADR
and what each option would require.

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

## Related

- [ADR-0015 — Main database level](../adr/ADR-0015-main-database-level.md)
- [ADR-0016 — Backup and recovery targets](../adr/ADR-0016-backup-recovery-targets.md)
- [Backup and restore runbook](phase-8/00-BACKUP-RESTORE-RUNBOOK.md)
- [Off-site drill plan](phase-8/01-OFFSITE-DRILL-PLAN.md)
- [Current state](CURRENT-STATE.md)
- [Implementation evidence matrix](IMPLEMENTATION-EVIDENCE-MATRIX.md)
