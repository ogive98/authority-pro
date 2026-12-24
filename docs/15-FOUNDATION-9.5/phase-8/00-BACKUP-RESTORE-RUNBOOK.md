# Backup and restore runbook (ADR-0016)

**Status:** DRAFT procedure under ADR-0016. A synthetic V9 demo archive was created
and restored on 2026-12-03 (668 ms restore, matching catalog and Flyway
fingerprints, local destination, not acceptance evidence), then re-created on
2026-12-07 with a version-3 manifest and audit block (453 ms restore). The main
source was executed once on 2026-12-07: a 16,273-byte V1 archive sealed into a
local folder and restored in 232 ms with equal catalog and Flyway fingerprints;
its records carry tool-level `acceptanceEvidence: true` but state a local,
non-off-host scope. The sealed pair was then copied hash-equal to the external
drive `D:\AUTHORITY-BACKUPS` and the copy was restored five times (312, 223,
252, 333 and 393 ms) from the same host, the last using only the sealed
passphrase. No host-loss rehearsal or schedule exists — a host-loss protocol is
prepared in the
[off-site drill plan](01-OFFSITE-DRILL-PLAN.md#9-host-loss-rehearsal-protocol--prepared-2026-12-07-not-executed)
— and the data remains the V1 skeleton. The owner deferred the host-loss stage
on 2026-12-12 ([off-site plan §9.4](01-OFFSITE-DRILL-PLAN.md#94-owner-deferral--2026-12-12));
no execution was performed. A non-interactive launch of the
main source remains refused
(`PASSPHRASE_INTERACTIVE_REQUIRED`, exit 2, verified 2026-12-07), so each main
archive requires the owner at a terminal.
Snapshot/serialization corrections dated 2026-12-04
are unit-tested only; no RPO/RTO objective is proven.
**Dated P4 update - 2026-12-24:** the Standard tier now has a documented WAL/PITR
design and a passed disposable PostgreSQL 16.16 validation (`tools/pitr-validation.mjs`,
base backup manifest, inclusive LSN/time restores and fail-closed missing/corrupt
WAL refusals); no production WAL archiving, archive, base backup, monitoring or
host was created or enabled, no real-volume or off-host timed restore ran, and
the main database `authority_pro` stays at V1 and was never opened. See the
[production hardening runbook](../../19-LEVEL-D-EXECUTION/03-PRODUCTION-HARDENING-RUNBOOK.md).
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

- Point-in-time recovery: no WAL archiving exists in the Lite procedure (dated P4
  update 2026-12-24: Standard/PITR design and disposable validation exist, but no
  production WAL archiving is enabled and Standard stays inactive).
- Site loss while the only archive sits on the same host: the current destination
  is a local test folder and is not off-host.
- Simultaneous loss of the everyday passphrase and the single sealed escrow copy:
  the envelope is the only recovery path (first recovery test passed 2026-12-07).
- Tenant-selective restore, audit consistency across modules, reversible
  application migrations and cross-provider portability.

## 2. Objectives and current limits

| Item | Value | State |
|---|---|---|
| RPO target | 24 h | Decided, not proven |
| RTO target | 4 h | Decided, not proven |
| Archive protection | AES-256-GCM, scrypt N=32768 | Unit-tested and exercised by the synthetic demo; external JSON manifest unauthenticated |
| Retention | 30 newest archives per series | Selection/deletion rules unit-tested; demo create exercised the retention phase, not a full 31-archive rotation |
| Destination | Local folder plus external drive `D:\AUTHORITY-BACKUPS` | Copy hash-equal and restored from; no escrow; host-loss rehearsal absent |

## 3. Cadence and retention

- Cadence is manual: at least one backup per 24 h while the Lite tier holds data.
  Owner decision 2026-12-07 (delegated): no scheduler is built until the host-loss
  drill has passed; scheduling is revisited at that milestone alongside real-volume
  qualification. Until then the manual cadence and the 30-archive retention stay in
  force.
- The tool keeps the 30 newest archives matching
  `authority_pro-v1-<UTC>-<hex>.dump.apb` and deletes only its own archive and
  manifest files. Foreign files are never deleted. Demo archives
  (`authority_pro-demo-v7-...`) form a separate series with their own 30-archive
  retention; main and demo runs never prune each other's files. The 2026-12-04
  local correction prevalidates every matching archive/manifest pair before any
  removal: missing, malformed, oversized, non-regular or inconsistent files block
  rotation for that series. Partial and foreign files are ignored. Preserve an
  incomplete pair for inspection; never delete it automatically to clear the guard.
  Publication of the two files is still not atomic or power-loss-qualified, and
  concurrent modification between validation and deletion is not covered.
- The manifest (`<archive>.json`) travels with its archive and must be copied with
  it. An archive without its manifest is refused by `verify`. New manifests use
  version 3 and carry an `audit` block only when the source has the V2 audit schema
  (SHA-256 digest, row count, window and `jsonb-array-v1` serialization, ADR-0024
  slice B). V1 deliberately omits this block rather than querying absent tables.
  `verify` recomputes an included block after restore and fails on a mismatch.
  Version-2 archives without this field remain catalog/Flyway-verifiable and record
  `match.audit: null`. Version-2 manifests with old audit digests are refused with
  `MANIFEST_AUDIT_LEGACY_UNSUPPORTED`; there is no legacy audit verifier. Keep the
  original archive/manifest pair; never relabel or remove fields to bypass refusal.
- The encrypted dump is authenticated by AES-256-GCM; the external JSON manifest
  is neither encrypted nor authenticated. SHA-256 comparisons do not authenticate
  its declared source, dates or anchor. Keep a trusted reference copy; authenticity
  remains an unresolved limitation rather than a delivered signing feature.
- Corrected `create` shares one exported read-only repeatable-read snapshot between
  catalog, Flyway, audit reads and `pg_dump --snapshot`. The exporter remains open
  until all reads finish. This path is covered by unit/simulated tests only; it
  has not yet been exercised against PostgreSQL or concurrent writers.

## 4. Key management

- The passphrase is entered masked at each run, never stored, never printed and
  never written to evidence.
- A synthetic demo run with no interactive terminal may read the passphrase from
  the `AUTHORITY_PRO_DEMO_PASSPHRASE` process environment variable. The main
  source always requires the masked prompt, and the variable is never forwarded
  to Docker or recorded.
- Use at least 16 characters; keep it in the owner's password manager, not next to
  the archive or the destination.
- Escrow is decided ([ADR-0028](../../adr/ADR-0028-backup-passphrase-escrow.md)):
  the passphrase is kept in the owner's password manager plus one sealed,
  tamper-evident off-site copy (bank safe or trusted custodian). The envelope was
  sealed and stored off-site on 2026-12-07 and the first recovery test passed the
  same day: 393 ms from the off-site copy using only the sealed passphrase
  (`tmp/backup-run/ade0ac6f`, ignored). The next test is due six months later or
  after any custodian change. Recovery test procedure:
  reproduce the passphrase from the sealed copy only, run `backup:verify` on the
  latest off-site archive, re-seal and record date, archive name and result (no
  secret). A failed or unreadable test means the escrow is broken and must be
  re-established before any acceptance claim. The secret never enters the
  repository, logs, evidence or chat.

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

Argument/path preflight refusals occur before container or database contact.
Later create/rotation/verification failures can occur after resources or an archive
were created; inspect the reported phase and evidence before retrying.

Demo source: `npm run backup:demo -- --destination "<absolute-directory>"` archives the
disposable
`authority_pro_l07_ui_test` database only and prints `BACKUP_DEMO_OK ...
acceptance=false`. The tool refuses with `DEMO_SOURCE_NOT_PROVISIONED` while that
database does not exist. Consistent demo metadata is refused as main acceptance
evidence, but coherent archive renaming and sidecar rewriting are not prevented
cryptographically; this check is not a provenance guarantee. The demo series is for the [off-site drill plan](01-OFFSITE-DRILL-PLAN.md)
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
| Timed drill inside the RTO with an archive younger than the RPO | Synthetic local demo restores measured at 668 ms (2026-12-03) and 453 ms with a version-3 manifest and audit block (2026-12-07); a first main V1 archive restored in 232 ms and the external-drive copy restored five times (312, 223, 252, 333, 393 ms; 2026-12-07, same host), the last from the sealed envelope; no host-loss drill (protocol prepared in the [off-site drill plan](01-OFFSITE-DRILL-PLAN.md#9-host-loss-rehearsal-protocol--prepared-2026-12-07-not-executed)); checklist in the [off-site drill plan](01-OFFSITE-DRILL-PLAN.md) |
| Off-host copy and real-volume data | The main V1 archive now has a hash-equal copy on the external drive `D:\AUTHORITY-BACKUPS`, restored twice from that medium; the data is the V1 skeleton, not real volume, and no escrow exists |
| Evidence at the required level | Same-cluster V1 drill and synthetic demo evidence exist; corrected snapshot/audit paths have unit tests only; operational acceptance remains open |

Acceptance also requires the escrow to keep passing its six-month recovery tests
(first test passed 2026-12-07) and a repeated drill on a schedule; the drill
remains open. Until then the Lite targets remain policy, not a verified
objective.

## 8. Qualification protocol and unresolved integrity limits — 2026-12-04

**PROPOSED / NOT RUN.** Keep Lite 24 h / 4 h and Standard 15 min / 1 h as approved
targets. Archive publication age and `pg_restore` duration are only partial metrics:
RPO measures the latest durable business state lost at the incident, and RTO spans
incident detection through a verified usable application, including keys, transfer,
restore, compatibility checks and authorized startup.

| Stage | Required isolated evidence |
|---|---|
| Identity and fixtures | Approved disposable source/target identity, pinned app/tool/schema versions, migration checksums, synthetic volume and deterministic known rows; main and other projects excluded |
| Consistency | Concurrent synthetic writes during exported-snapshot fingerprinting and dump; restored fingerprints and cutoff equal the source snapshot, never later reads; exporter loss aborts without a successful backup claim |
| Protection | Record archive size and dump/seal/verify timings; reject wrong key, modified ciphertext, truncation and malformed manifest. Demonstrate the current sidecar-relabeling limit separately; do not claim authenticated source or date |
| Restore | Isolated target only, actual restricted-role queries, expected row/content counts, constraints/indexes/functions and migration checksum comparison, audit verification and app golden/denied paths after restore |
| Interruptions | Inject stop/disk-full/transfer failure before and between archive/manifest publication and during rotation; valid older pairs survive. Interrupted restore retains enough identity/evidence for guarded recovery; process-kill cleanup is not guaranteed by `finally` |
| Retention | More than 30 valid synthetic pairs, incomplete/corrupt pairs, foreign files and separate demo/main series; confirm intended removals and retained recoverable pairs, not only filename sorting |
| Host loss | Recover from a separately approved off-host destination with controlled key access and no dependence on the lost machine; record transfer delay, incident-to-service duration and actually lost committed markers |
| PITR | Remains absent until a WAL/archive retention design, hosting and recovery authority are approved; qualify gaps, corrupt WAL and exact recovery time before Standard acceptance |

Current catalog/Flyway fingerprints are narrower than complete schema integrity:
Flyway history used by backup omits checksums and the catalog does not capture every
column/index/constraint/function definition. The old restore-drill migration digest
helper is bounded to V1–V5; it is not a general V1–V10 schema verifier. Main backup
creation, corrected snapshot round-trip and representative-volume recovery remain
unexecuted. Strict canonical UTC date validation now rejects impossible/future dates,
but cannot prove freshness when a mutable manifest contains a plausible false date.

Recommended design review: bind versioned manifest identity, source, snapshot time,
schema/migration fingerprints and optional audit requirements to authenticated archive
metadata; choose key custody and independent reference storage explicitly. An AEAD tag
or local hash alone cannot defend against a key owner or database administrator. Do not
silently strip old audit fields to recover legacy archives; preserve originals and
review a separate recovery procedure if such archives actually exist.

Multiple destinations should share a small copy/read/verify contract reporting digest,
size, completion/replication time and receipt, with an explicit failure state. Start with
an approved filesystem/off-host adapter; do not select a cloud vendor or implement
unused adapters. No real backup, restore, retention, key change or destination setup
was executed during this audit.

### 8.1 H02 provenance — option A selected and refusal tooling delivered

The adversary model must be chosen before the mechanism. A writer who can modify the
destination can relabel or replace a coherent archive and sidecar; a signing-key holder
can forge a new pair; a database administrator can alter state before the dump. The
archive AES-GCM tag authenticates dump bytes only, and a local SHA-256 cannot establish
source, date or origin.

| Option | Mechanism | Strengths | Limits |
|---|---|---|---|
| A — detached signature | Sign canonical v3 manifest bytes (source, snapshot time, fingerprints, audit/anchor block) with Ed25519 or ECDSA P-256; private key outside the destination; public key pinned in configuration | Offline verification; rejects relabeling, substitution and forged dates; no database dependency | Signing-key custody, rotation and revocation; does not protect against a holder of the signing key |
| B — AEAD metadata | Encrypt or authenticate the sidecar with a separate metadata key, or bind it as additional authenticated data | Reuses symmetric key operations; optional confidentiality | Verifier needs the key; compromise forges both archive and manifest; not publicly verifiable |
| C — external reference | Publish archive digest, identity and time to a separately controlled append-only reference or hash chain | Detects rollback and substitution relative to the destination; supports freshness | Second store, availability and receipt handling; not standalone without A or B |

Recommended and approved for A on 2026-12-07 in
[ADR-0027](../../adr/ADR-0027-authenticated-backup-manifest-provenance.md). Recorded
owner inputs: private key is a file outside the repository supplied by path per signing
execution; the public key is pinned in `tools/backup-provenance-keys.json` (currently
empty); external reference C is not mandatory, so rollback to an older validly signed
pair remains undetected. The guarded library and its refusal tests (canonical bytes,
missing/tampered signature, unknown or revoked key, relabel, removed audit block,
future date, malformed sidecar, key-path guards) are delivered locally with ephemeral
test keys. No production key was generated, no signature was produced over a real
archive, and no destination was set up or written. Owner decision 2026-12-07
(delegated): no production signing key is generated before a real-volume archive
and the host-loss drill exist; the registry stays empty and key custody, rotation
and any trusted reference remain unresolved until that point.

## P4 addendum - Standard/PITR design and disposable validation (2026-12-24, not deployed)

This addendum is additive and does not approve Standard or replace the Lite
procedure. The prepared templates live under `deploy/postgres/` and
`deploy/systemd/` (PostgreSQL 16.16 archive/restore configuration, loopback
`scram-sha-256` `pg_hba`, role bootstrap, fail-closed no-overwrite WAL push,
WAL fetch and base-backup scripts, daily 02:00 UTC base-backup timer template
not enabled, and read-only `wal-health.sql` with a 5 minute archive-age alert
threshold). The design targets daily base backups retained 14 days and WAL
archived continuously retained at least 15 days, with off-host encrypted
protection left as a hosting obligation; the planned restore procedure and
go/no-go deployment gates are in the
[production hardening runbook](../../19-LEVEL-D-EXECUTION/03-PRODUCTION-HARDENING-RUNBOOK.md).

Only a disposable validation ran: `node tools/pitr-validation.mjs` on pinned
PostgreSQL 16.16 containers with `--network none` proved a base backup
manifest, inclusive LSN and inclusive time restores that produced exactly
markers `A,B` (not `C`), and blocked promotion with missing or corrupted WAL
(7 archive files; targets LSN `0/5000170`, time `2026-12-24T19:21:45.559Z`).
The CI `migrations` job runs the same tool after migration qualification and
the workflow keeps five jobs. Not proven: real-volume or off-host timed
restore, RPO 15 min / RTO 1 h, production archive health, monitoring delivery,
any production deployment and host-loss recovery (H09 stays excluded and
deferred). The main database `authority_pro` stays at V1 and was never opened;
no production PostgreSQL cluster or container and no secret was created or
modified.

## Related

- [Off-site drill plan](01-OFFSITE-DRILL-PLAN.md)
- [ADR-0016 — Backup and recovery targets](../../adr/ADR-0016-backup-recovery-targets.md)
- [Current state](../CURRENT-STATE.md)
- [Implementation evidence matrix](../IMPLEMENTATION-EVIDENCE-MATRIX.md)
