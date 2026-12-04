# Backup and restore runbook (ADR-0016)

**Status:** DRAFT procedure under ADR-0016. The tooling exists and is tested; no
backup and no timed restore has been executed, so no objective is proven.
**Scope:** Lite tier (dedicated single node), manual cadence, first destination on
a local test folder. The Standard tier stays inactive until a WAL/PITR design and
a hosting decision exist.

This runbook records the failure model, cadence, retention and restore procedure
that ADR-0016 requires before any RPO/RTO target can be claimed as met. It does
not approve a target, a deployment or an automated schedule.

## 1. Failure model

Covered by this procedure:

- Loss or corruption of the PostgreSQL container or its volume on the single node.
- Accidental deletion or an erroneous write inside the application database.
- Loss of the whole host, provided an intact archive and its manifest survive
  off-host and the passphrase is known.

Not covered:

- Point-in-time recovery: no WAL archiving exists.
- Site loss while the only archive sits on the same host: the current destination
  is a local test folder and is not off-host.
- Passphrase loss: it is never stored and has no escrow; a lost passphrase makes
  every archive unreadable.
- Tenant-selective restore, audit consistency across modules, reversible
  application migrations and cross-provider portability.

## 2. Objectives and current limits

| Item | Value | State |
|---|---|---|
| RPO target | 24 h | Decided, not proven |
| RTO target | 4 h | Decided, not proven |
| Archive protection | AES-256-GCM, scrypt N=32768 | Tested, never run |
| Retention | 30 newest archives | Tested, never run |
| Destination | Local test folder | Not off-host; acceptance blocked |

## 3. Cadence and retention

- Cadence is manual: at least one backup per 24 h while the Lite tier holds data.
  No scheduler exists; scheduling is a separate owner decision.
- The tool keeps the 30 newest archives matching
  `authority_pro-v1-<UTC>-<hex>.dump.apb` and deletes only its own archive and
  manifest files. Foreign files are never deleted. Demo archives
  (`authority_pro-demo-v7-...`) form a separate series with their own 30-archive
  retention; main and demo runs never prune each other's files.
- The manifest (`<archive>.json`) travels with its archive and must be copied with
  it. An archive without its manifest is refused by `verify`. New archives also
  carry an `audit` block (SHA-256 digest, row count and window over the canonical
  audit rows, ADR-0024 slice B); `verify` recomputes it after restore and fails on
  a mismatch. Archives created before this field remain verifiable on the catalog
  and Flyway fingerprints only, and the evidence records `match.audit: null`.

## 4. Key management

- The passphrase is entered masked at each run, never stored, never printed and
  never written to evidence.
- A synthetic demo run with no interactive terminal may read the passphrase from
  the `AUTHORITY_PRO_DEMO_PASSPHRASE` process environment variable. The main
  source always requires the masked prompt, and the variable is never forwarded
  to Docker or recorded.
- Use at least 16 characters; keep it in the owner's password manager, not next to
  the archive or the destination.
- There is no key escrow. Losing the passphrase means losing every archive; this
  limitation must be resolved before the target is accepted.

## 5. Procedure A — create a backup

Preconditions: `environment:verify` is green; the destination exists outside the
repository; free space exceeds twice the expected archive size; the owner is
present; no other backup command is running.

1. Run `npm run backup:run -- --destination "<absolute-directory>"`.
2. Enter the passphrase twice at the masked prompts.
3. Expect `BACKUP_OK archive=... bytes=... retained=... evidence=tmp/backup-run/...`.
4. Check the evidence JSON: source, archive name, SHA-256, catalog fingerprint,
   retention, and `result: passed`.
5. Confirm the archive and its `.json` manifest exist in the destination.
6. When the destination is a cloud-synced folder rather than a directly
   reachable off-host medium, confirm replication and record its delay; a local
   folder that never replicates does not satisfy the acceptance condition. See
   the [off-site drill plan](01-OFFSITE-DRILL-PLAN.md).

Refusals exit with code 2 and print `BACKUP_REFUSED <category>` before any
container or database contact.

Demo source: `npm run backup:demo -- --destination "<absolute-directory>"` archives the
disposable
`authority_pro_l07_ui_test` database only and prints `BACKUP_DEMO_OK ...
acceptance=false`. The tool refuses with `DEMO_SOURCE_NOT_PROVISIONED` while that
database does not exist, and its manifest can never validate as main acceptance
evidence. The demo series is for the [off-site drill plan](01-OFFSITE-DRILL-PLAN.md)
only.

## 6. Procedure B — verify by timed restore

1. Run `npm run backup:verify -- --archive "<archive-path>"`.
2. Enter the passphrase once at the masked prompt.
3. The tool restores the archive into `authority_pro_restore_drill`, compares
   catalog, Flyway and (when the manifest carries one) audit-anchor fingerprints
   with the manifest, records the archive age
   against the RPO and the restore duration against the RTO, then drops the target
   and stops a container it started.
4. Expect `BACKUP_VERIFY_OK restoreMs=... withinRto=... withinRpo=... evidence=...`;
   a demo archive prints `BACKUP_VERIFY_DEMO_OK` with `acceptance=false` instead.
5. A failure prints `BACKUP_VERIFY_FAILED phase=...`; inspect the evidence before
   any retry. A retained target or container must be examined by the owner, not
   deleted blindly.

## 7. Acceptance mapping

| ADR-0016 condition | Where it stands |
|---|---|
| Failure model, cadence, retention and restore procedure recorded | This runbook; cadence is manual |
| Timed drill inside the RTO with an archive younger than the RPO | Not executed; checklist in the [off-site drill plan](01-OFFSITE-DRILL-PLAN.md) |
| Off-host copy and real-volume data | Destination undecided; synthetic DÉMO volume planned — the guarded demo source exists but its database does not, and synthetic data is not real data |
| Evidence at the required level | Tool tests only; no drill evidence yet |

Acceptance also requires key escrow and a repeated drill on a schedule; both are
open. Until then the Lite targets remain policy, not a verified objective.

## Related

- [Off-site drill plan](01-OFFSITE-DRILL-PLAN.md)
- [ADR-0016 — Backup and recovery targets](../../adr/ADR-0016-backup-recovery-targets.md)
- [Current state](../CURRENT-STATE.md)
- [Implementation evidence matrix](../IMPLEMENTATION-EVIDENCE-MATRIX.md)
