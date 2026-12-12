# Off-site timed drill plan (ADR-0016 acceptance)

**Status:** PARTIALLY EXERCISED — 2026-12-07. The owner supplied a removable
external drive (`D:\AUTHORITY-BACKUPS`); the sealed main V1 archive was copied
there hash-equal (archive SHA-256 `b0863862…`) and restored from that copy five
times (312, 223, 252, 333 and 393 ms), the last one being the first escrow
recovery test from the sealed envelope. No synthetic DÉMO volume,
host-loss rehearsal, escrow schedule or recurring drill exists — a host-loss
protocol is prepared in §9 and its readiness was re-checked read-only on
2026-12-11 (§9.1) — and every new execution still requires a separate owner go.
On 2026-12-12 the owner deferred the host-loss stage; no execution was performed
(§9.4).

**Owner decisions recorded 2026-11-30:**

- The off-site destination was deferred; the drill stayed blocked until an
  absolute path was supplied. Superseded 2026-12-07 by the external-drive path
  `D:\AUTHORITY-BACKUPS`.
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

- The single demo source is the disposable `authority_pro_l07_ui_test` database
  already designated by [ADR-0015](../../adr/ADR-0015-main-database-level.md) as
  the only authorized alternative to the main database. It has existed at V10
  since the authorized L07 qualification (2026-12-03); recreating it stays
  inside a separate authorized L07 package.
- `npm run backup:demo -- --destination <absolute-directory>` accepts that
  database only. The tool refuses before any dump when it is absent
  (`DEMO_SOURCE_NOT_PROVISIONED`), when its Flyway history is not a contiguous
  successful V1–Vn sequence, or when the dump leaves its 64 MiB bound. `authority_pro` and any other database name are refused by
  construction.
- A demo archive is named `authority_pro-demo-v7-<stamp>-<hash>.dump.apb`, and
  its manifest records `sourceKind: synthetic-demo` with
  `acceptanceEvidence: false`. A demo archive can never be validated as main
  evidence: the manifest check refuses a mismatched kind, source or acceptance
  flag, and main/demo retention never prune each other's files.
- Success is printed as `BACKUP_DEMO_OK ... acceptance=false` (and
  `BACKUP_VERIFY_DEMO_OK` after a demo restore), so a demo run is never mistaken
  for an acceptance-grade backup.
- Seeding belongs to the authorized L07 provisioning package that creates the
  database through the application, not to this backup tool; no ad-hoc SQL writes
  are added here. Every seeded text field must carry a DÉMO marker with a
  reserved synthetic identifier namespace so a row cannot be mistaken for real
  data.
- Indicative targets, to be confirmed before running: small (100,000 audit rows),
  medium (1,000,000 audit rows); the target must be stated in the evidence.

A synthetic volume measures restore time on representative table shapes. It is
not real operational data, so it does not by itself close ADR-0016 condition 3;
the owner decides whether it amends that condition or the drill waits for real
data.

## 4. Command sequence (templates only)

```
# 0. Once the authorized L07 package has created and seeded the demo database
# 1. Create and seal a demo archive into the off-host destination
npm run backup:demo -- --destination "<ABSOLUTE_OFFHOST_DIRECTORY>"

# 2. Expect BACKUP_DEMO_OK archive=... bytes=... retained=... acceptance=false
#    Confirm the archive and its .json manifest exist in the destination.

# 3. Verify by timed restore (the tool targets authority_pro_restore_drill)
npm run backup:verify -- --archive "<ABSOLUTE_OFFHOST_DIRECTORY>/authority_pro-demo-v7-<stamp>-<hash>.dump.apb"

# 4. Expect BACKUP_VERIFY_DEMO_OK restoreMs=... withinRto=... withinRpo=... acceptance=false
```

The main-database templates remain `npm run backup:run -- --destination ...`
(no `--source`) with `BACKUP_OK` / `BACKUP_VERIFY_OK`; they require an archive
of the main database and stay subject to the V1 read-only scope.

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
| Timed drill inside the RTO with an archive younger than the RPO | Partially: five restores from the external-drive copy (312–393 ms, 2026-12-07) with the archive within the RPO, all on the same host; the escrow recovery test passed; the host-loss stage has a prepared protocol (§9) but is not executed |
| Off-host copy and real-volume data | The main V1 archive has a hash-equal copy on the external drive and was restored from it; the data is the V1 skeleton, not real volume |
| Evidence at the required level | Five off-site-copy restore evidences (ignored `tmp/backup-run/5607661c`, `9fe6f12e`, `f9862dd5`, `a48e215c`, `ade0ac6f` — the last from the sealed envelope) and hash records; no host-loss evidence |

## 8. Not proven

- A hash-equal off-site copy now exists on the external drive
  `D:\AUTHORITY-BACKUPS` and was restored from twice, but no host-loss
  recovery or real-volume timing exists; a host-loss protocol is prepared (§9);
  the escrow envelope is sealed off-site and its first recovery test passed on
  2026-12-07 ([ADR-0028](../../adr/ADR-0028-backup-passphrase-escrow.md)).
- The demo database now exists at V10 through the authorized L07 qualification. On
  2026-12-03 a synthetic demo archive was created locally (54,484 bytes) and
  restored in 668 ms with equal fingerprints; it was re-created on 2026-12-07 with
  a version-3 manifest and audit block and restored in 453 ms. Both runs used a
  local test folder, so
  this plan's off-site destination is still unexercised and the archives are not
  acceptance evidence.
- Nothing here authorizes migrating or backing up the main database; it stays at
  V1 under [ADR-0015](../../adr/ADR-0015-main-database-level.md).

## 9. Host-loss rehearsal protocol — PREPARED 2026-12-07, NOT EXECUTED

Purpose: prove that the off-site pair and the sealed passphrase recover the data
on a **second machine** that never held the source database or its Docker
volumes, with controlled key access and no dependence on the lost host. An
isolated VM with its own Docker daemon and no shared volumes is acceptable in
place of a physical second PC.

Pass criteria (all required):

- `BACKUP_VERIFY_OK` with `match.catalog` and `match.flyway` true.
- `withinRpo=true`: the verify starts less than 24 h after the archive was
  created; otherwise take a fresh backup first under the same owner gate, or
  record the miss as a finding.
- The second machine never contacts the source host's Docker daemon, network
  shares or DPAPI store.

Steps on the second machine (prerequisites: Windows 10/11, Node.js 24, Docker
Desktop with its local daemon, Git, free space at least twice the archive):

```powershell
git clone https://github.com/ogive98/authority-pro.git
Set-Location authority-pro
git checkout 76d7afe        # or a later commit; record the exact one
npm ci --ignore-scripts     # installs the root tooling dependency pg
npm run environment:prepare # creates this machine's own dedicated container and DPAPI secrets
npm run environment:verify
npm run backup:verify -- --archive "<path to the off-site archive on this machine>"
```

Read the passphrase from the **sealed envelope only**. Do not attach the source
host's volumes, do not point `DOCKER_HOST` anywhere else, do not reuse this
repository's `tmp/` from another machine.

Evidence to record (non-secret): hostname, OS, commit, drill start and end,
archive name and SHA-256, archive age at verify, `restoreMs`, `withinRpo`,
`withinRto`, fingerprint match, evidence UUID. Copy the evidence JSON back or
transcribe it; never copy credentials or the passphrase.

Teardown: stop the disposable machine's container when finished; keep the
archive and manifest untouched on the medium.

Stop conditions: any refusal category; fingerprint mismatch; a container from an
unexpected image; passphrase unavailable or rejected; `withinRpo=false` at
start. On failure, preserve evidence and inspect per runbook §6.5; never delete
the target database blindly.

Forbidden in this rehearsal: migrations, application data creation, restoring
over `authority_pro`, touching this host's dedicated volumes or DPAPI files.

### 9.1 Readiness check — 2026-12-11 (read-only, no execution)

- The local reference pair in `C:\Users\admin\AUTHORITY-BACKUPS` was re-hashed
  with SHA-256: archive `b0863862…` and manifest `8c7f5e18…`, both equal to the
  values recorded on 2026-12-07. No content drift was detected four days later.
- The external medium `D:\AUTHORITY-BACKUPS` was **not attached** on 2026-12-11,
  so the off-site copy was not re-verified that day. Re-attach the medium and
  hash-verify both files **before any restore** at the start of the drill.
- Freshness: the 2026-12-07 archive is older than 24 hours. To satisfy
  `withinRpo=true`, take a fresh backup immediately before the drill
  (owner-gated, interactive passphrase on the source host), copy the new pair to
  the medium and hash-verify it. Otherwise record the RPO miss as a finding and
  report the restore proof without an RPO pass.

**2026-12-12 — machine B readiness re-check (read-only, no execution).**

- Source host `DESKTOP-8GQTNC7` (Windows 11 Pro, build 26300): Node 24.19.0,
  Git 2.56.1, Docker 29.7.2 on the local `npipe://` daemon, `DOCKER_HOST`
  empty; the source containers were running and 837 MB of 8 GB were free.
- The local reference pair was re-hashed: archive `b0863862…` and manifest
  `8c7f5e18…`, equal to the 2026-12-07 values. `D:\AUTHORITY-BACKUPS` was not
  attached, so the medium itself was not re-verified.
- No usable machine B was found: the WSL Ubuntu distro cannot run the guarded
  tooling (Windows DPAPI and a local `npipe://` daemon are required by
  construction); Hyper-V services are present but listing VMs was denied to the
  current account (elevation required), no Windows ISO was found in
  `Downloads`, and the remaining memory is far below a second Windows + Docker
  environment. No second PC is configured.
- The reference pair is older than 24 h (2026-12-07), so a restore now would
  record an RPO miss; a fresh owner-gated main backup is required first.
- Verdict: machine B is **not ready**; the drill stays blocked at S1/S3 and
  nothing was executed.

### 9.2 Handoff checklist — machine B

1. **Source side, before detaching the medium.** Confirm the archive to be used:
   if an RPO pass is sought, create a fresh pair on this host under the owner
   gate and copy it to the medium; record archive name, archive and manifest
   SHA-256, and creation time; detach the medium cleanly.
2. **Machine B, before any tool run.** Verify both hashes from the medium against
   the recorded values. Stop on any mismatch; never restore from a pair that
   does not match.
3. **Execute the §9 command block** with the exact commit recorded for the drill
   (`git rev-parse HEAD` on both sides). Record start and end in UTC.
4. **Capture non-secret evidence.** Keep the `BACKUP_VERIFY_OK` output and the
   evidence JSON, fill the result record in §9.3, and copy back only the JSON —
   never the passphrase or credentials.
5. **Teardown and stop conditions** are those of §9 above; on failure preserve
   evidence and inspect per runbook §6.5 before any cleanup.

### 9.3 Result record (fill only during the drill)

| Field | Value |
|---|---|
| Hostname / OS build | |
| Commit (both sides) | |
| Start / end (UTC) | |
| Archive name | |
| Archive SHA-256 | |
| Manifest SHA-256 | |
| Archive age at verify | |
| `restoreMs` | |
| `match.catalog` / `match.flyway` | |
| `withinRpo` / `withinRto` | |
| Evidence UUID | |
| Findings (including a recorded RPO miss) | |

### 9.4 Owner deferral — 2026-12-12

The owner deferred the host-loss drill after the machine-B readiness re-check
(§9.1) found no ready second machine. No fresh backup, off-host transfer,
machine-B restore, negative case or host-loss evidence was produced; §9.3 stays
empty. The protocol and handoff checklist remain prepared for a later explicit
owner go with a ready machine B and a fresh archive inside the RPO.

## Related

- [Backup and restore runbook](00-BACKUP-RESTORE-RUNBOOK.md)
- [ADR-0016 — Backup and recovery targets](../../adr/ADR-0016-backup-recovery-targets.md)
- [Current state](../CURRENT-STATE.md)
- [Implementation evidence matrix](../IMPLEMENTATION-EVIDENCE-MATRIX.md)
