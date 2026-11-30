# Off-site timed drill plan (ADR-0016 acceptance)

**Status:** PREPARED ONLY — 2026-11-30. No destination is chosen, no synthetic
volume exists, no archive was produced, no container was started and no timing
was measured. Every step below requires a separate owner "go".

**Owner decisions recorded 2026-11-30:**

- The off-site destination is deferred; the drill stays blocked until an
  absolute path is supplied.
- The first timed drill will use a synthetic, disposable volume marked DÉMO,
  never the main database.
- Only preparation is authorized now; execution needs a new explicit go.

## 1. Purpose

This plan is the executable checklist for the timed off-site drill that
[ADR-0016](../../adr/ADR-0016-backup-recovery-targets.md) requires before a Lite
target can be called verified. It complements the
[backup and restore runbook](00-BACKUP-RESTORE-RUNBOOK.md), which records the
failure model, cadence, retention and the two tool procedures.

## 2. Destination contract

The owner supplies one absolute path that satisfies all of the following:

| Requirement | Check before running |
|---|---|
| Off-host | Different machine, NAS share or removable medium; a cloud-synced folder only if replication to off-host is confirmed and its delay is measured separately |
| Absolute and outside the repository | The tool refuses a relative path or one inside the repository |
| Capacity | Free space at least twice the expected archive plus manifest |
| Probe | Write, read back and delete a small probe file without touching other files |
| Availability at drill time | The passphrase exists and the owner can type it; no escrow decision is made yet |

A destination that fails any row stops the drill before any container contact.

## 3. Synthetic volume (DÉMO)

- A dedicated disposable database, never `authority_pro` and never a production
  database. The creation of the database, roles and migrations remains gated.
- Every text field carries a DÉMO marker; identifiers use a reserved synthetic
  namespace so a row can never be mistaken for real data.
- The generation method is finalized at go. Preference: a guarded tool that
  accepts only the fixed disposable database and a bounded row count; ad-hoc SQL
  against any other database is refused. No seeding script is committed now.
- Indicative targets, to be confirmed before running: small (100,000 audit rows),
  medium (1,000,000 audit rows); the target must be stated in the evidence.

A synthetic volume measures restore time on representative table shapes. It is
not real operational data, so it does not by itself close ADR-0016 condition 3;
the owner decides whether it amends that condition or the drill waits for real
data.

## 4. Command sequence (templates only)

```
# 1. Create and seal an archive into the off-host destination
npm run backup:run -- --destination "<ABSOLUTE_OFFHOST_DIRECTORY>"

# 2. Expect BACKUP_OK archive=... bytes=... retained=... evidence=tmp/backup-run/<uuid>.json
#    Confirm the archive and its .json manifest exist in the destination.

# 3. Verify by timed restore (the tool targets authority_pro_restore_drill)
npm run backup:verify -- --archive "<ABSOLUTE_OFFHOST_DIRECTORY>/authority_pro-v1-<stamp>-<hash>.dump.apb"

# 4. Expect BACKUP_VERIFY_OK restoreMs=... withinRto=... withinRpo=... evidence=tmp/backup-run/<uuid>.json
```

The passphrase is typed at the masked prompt and never stored. Refusals exit 2
with `BACKUP_REFUSED <CATEGORY>` before container or database contact.

## 5. Timing record

| Field | Value |
|---|---|
| Drill start and end (wall clock) | To capture |
| Synthetic volume (rows, database, DÉMO) | To capture |
| Archive name, size and SHA-256 | To capture from the manifest |
| Archive age when verify started | Must be ≤ 24 h (Lite RPO) |
| Restore duration | Must be ≤ 4 h (Lite RTO); record the measured value |
| Fingerprint match (catalog, Flyway) | Must be equal |
| Container started by the tool and stopped afterwards | Confirm |

The evidence JSON paths and the manifest remain the recorded proof; the archive
must stay in the off-host destination for the retention window.

## 6. Stop conditions

- Destination fails the contract in section 2.
- Free space below the required threshold.
- The container `authority-pro-postgres` is already running without explicit
  approval for the drill.
- The passphrase is unavailable or rejected; a wrong passphrase, tampering or
  truncation is a finding to examine, not to retry blindly.
- Any refusal category that does not match the intended step.

## 7. Acceptance mapping

| ADR-0016 condition | Where it stands after this plan |
|---|---|
| Failure model, cadence, retention and procedure recorded | Met by the runbook and this plan |
| Timed drill inside the RTO with an archive younger than the RPO | Not executed |
| Off-host copy and real-volume data | Destination undecided; synthetic DÉMO volume planned, which is not real data |
| Evidence at the required level | No drill evidence yet |

## 8. Not proven

- No timing, no archive, no off-host copy and no key escrow exist.
- The synthetic volume has no generation procedure in the repository yet.
- Nothing here authorizes migrating or backing up the main database; it stays at
  V1 under [ADR-0015](../../adr/ADR-0015-main-database-level.md).

## Related

- [Backup and restore runbook](00-BACKUP-RESTORE-RUNBOOK.md)
- [ADR-0016 — Backup and recovery targets](../../adr/ADR-0016-backup-recovery-targets.md)
- [Current state](../CURRENT-STATE.md)
- [Implementation evidence matrix](../IMPLEMENTATION-EVIDENCE-MATRIX.md)
