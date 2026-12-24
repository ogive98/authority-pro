# ADR-0016 — Backup and recovery targets (DEC-006)

- **Status:** ACCEPTED (owner decision, 2026-11-30). The targets are policy;
  none is verified.
- **Decision parameters (owner, 2026-11-30):**
  - Two tiers are adopted: Lite (dedicated single node) and Standard (hosted).
  - Lite: RPO 24 h, RTO 4 h, best-effort single-node availability.
  - Standard: RPO 15 min subject to a WAL/PITR design, RTO 1 h and the 99.5%
    monthly availability proposal; effective only once the WAL/PITR design and
    the hosting topology are decided.
  - Acceptance is conditional: a target is not "verified" before a timed,
    off-host restore drill on real-volume data, with backup cadence, retention
    and a restore procedure recorded.
- **Scope:** recovery objectives and their acceptance conditions. No backup
  automation, deployment, database, container or secret action is performed.
- **Risk addressed:** U-05 and DEC-006 (production topology and RPO/RTO);
  completes the recovery side left open when R-011 was closed at drill scope.

## Context

[NON-FUNCTIONAL-REQUIREMENTS §3](../01-PRODUCT/NON-FUNCTIONAL-REQUIREMENTS.md#3-availability-and-recovery)
proposed three deployment visions with candidate RPO/RTO values, none approved.
The P4 restore drill (2026-11-30) proved a same-cluster dump and restore of the
empty V1 database in under a second, with equal catalog and Flyway fingerprints
([ADR-0015](ADR-0015-main-database-level.md)). It proves neither an off-host
copy, point-in-time recovery, real-volume timing nor any recovery objective.

[ADR-0013](ADR-0013-production-http-profile.md) fixes the production HTTP
profile, but no deployment, hosting topology or recoverable data volume exists.
DEC-006 therefore fixes targets and acceptance conditions as policy, not an
operational commitment.

## Options considered

1. **Leave DEC-006 open until backup tooling exists.** Keeps the restore design
   unapprovable and defers the decision indefinitely. Not chosen.
2. **Fix the Lite tier only (24 h / 4 h).** Bounds the dedicated instance but
   leaves the hosted tier unbounded. Not chosen.
3. **Adopt both proposed tiers with a proof condition.** Lite (24 h / 4 h) is
   usable now; Standard (15 min / 1 h) is approved but conditional. Chosen.
4. **Require zero data loss (synchronous replication).** Implies availability
   engineering not justified at this stage and duplicates the Standard WAL/PITR
   design; revisit only if the Standard tier is selected. Not chosen today.

## Decision (accepted 2026-11-30)

| Tier | Scope | RPO target | RTO target | Availability | Precondition |
|---|---|---|---|---|---|
| Lite | Dedicated single node | 24 h | 4 h | Best effort | None beyond the acceptance conditions below |
| Standard | Hosted | 15 min | 1 h | 99.5% monthly | WAL archiving/PITR design and hosting topology decided |

Acceptance conditions, binding for both tiers:

1. The failure model, backup cadence, retention policy and restore procedure are
   recorded before any target is claimed as met; they are recorded in the
   [backup and restore runbook](../15-FOUNDATION-9.5/phase-8/00-BACKUP-RESTORE-RUNBOOK.md).
2. A backup is not reliable until a restore has been tested; a timed restore
   drill must land inside the tier's RTO, and the backup used must be no older
   than the tier's RPO.
3. The drill for acceptance covers an off-host copy and real-volume data; the
   same-cluster empty V1 drill does not satisfy it.
4. Evidence is recorded under the levels of the
   [implementation evidence matrix](../15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md);
   no target advances on a document claim alone.

The Lite tier applies to the current dedicated instance. The Standard tier stays
inactive until a WAL/PITR design and a hosting decision exist; deciding them is
out of scope here.

## Consequences

- Restore and backup design can now cite approved targets; U-05 is resolved for
  the RPO/RTO question and remains unknown for the hosting topology.
- Scheduled backup automation, an off-host copy, PITR and a timed real-volume
  drill remain to be implemented and are the proof DEC-006 still owes. A manual
  guarded backup tool has run only on the synthetic demo source (2026-12-03,
  local destination); the main backup source has never run. DEC-006 closes as
  "targets decided", not as "objectives achieved".
- X-01 is unaffected: no migration, no main-database write and no container
  action follows from this decision.

## Implementation evidence (2026-11-30, historical)

This table preserves the original qualification boundary; later demo execution
and local corrections are recorded below, without upgrading acceptance.

| Check | Result |
|---|---|
| Manual guarded backup tool | `tools/backup-run.mjs`, npm scripts `backup:run`, `backup:demo` and `backup:verify`; `create --destination <absolute-directory>` (optionally `--source demo`, restricted to the ADR-0015 disposable database) and `verify --archive <absolute-file>`, both refused inside the repository |
| Archive protection | AES-256-GCM with scrypt (N=32768, r=8, p=1); passphrase typed at each run and never stored (a synthetic demo run with no terminal may read `AUTHORITY_PRO_DEMO_PASSPHRASE` from its process environment; the main source always prompts); wrong passphrase, tampering and truncation refused |
| Archive verification | `verify` restores a sealed archive into `authority_pro_restore_drill`, times the restore, compares catalog and Flyway fingerprints with the manifest and drops the target; never executed |
| Retention | The 30 newest pattern-bound archives are kept; foreign files are ignored and never deleted |
| Tool tests | Nine new tests, 93/93 total, no infrastructure contact |
| Execution | Never run: no archive, no container start, no destination content |
| Acceptance | Not met: no off-host destination, no timed drill, no real-volume data or PITR |

## Drill preparation (2026-11-30)

The owner deferred the off-site destination and authorized preparation only.
The [off-site drill plan](../15-FOUNDATION-9.5/phase-8/01-OFFSITE-DRILL-PLAN.md)
records the destination contract, the planned synthetic DÉMO volume, the
command templates and the timing record. The backup tool now exposes one guarded
demo source (`--source demo`, the disposable `authority_pro_l07_ui_test` database
from ADR-0015) with a separate archive series, manifest kind and retention; a
demo archive is marked `acceptanceEvidence: false` and is refused as main
evidence. That database does not exist, seeding belongs to the authorized L07
package, and nothing was executed; a synthetic volume is representative but not
real operational data, so condition 3 stays open until the owner supplies a
destination and decides how it is met.

## Subsequent bounded evidence (2026-12-03–04)

- The disposable database was qualified through V10 on 2026-12-03. A synthetic V9
  demo archive (54,484 bytes) was created and restored that day: dump 646 ms,
  restore 668 ms, matching catalog and Flyway fingerprints, target dropped.
  Evidence `tmp/backup-run/a696a647-...json` and `...41fbb1b9-...json` is ignored;
  both records carry `acceptanceEvidence: false` and the destination was local.
- Local corrections on 2026-12-04 make dump and fingerprints consume one exported
  snapshot, omit audit reads at V1 and version the canonical audit representation.
  New manifests are version 3; legacy audit blocks are explicitly refused while
  old no-audit archives remain supported. The suite has 174 passing tooling checks,
  including 18 backup tests; no corrected path has run against PostgreSQL.
- The encrypted dump is authenticated; the external JSON manifest is plaintext
  and unauthenticated. A SHA-256 field does not authenticate source or timing
  metadata. Trusted reference custody/signing remains unresolved.

## Not proven

- No off-host copy, PITR or real-volume timed drill has been executed; U-03 must
  be re-measured before any production claim. Main backup has never run.
- Backup remains manual: cadence and a runbook exist, but no scheduler does. Demo
  creation exercised retention selection on a local destination, not a complete
  31-archive deletion rotation. These limits do not establish operational acceptance.
- Exported-snapshot consistency, concurrent-write behavior and audit verification
  after restore still require an explicitly authorized disposable-database run.
- The Standard tier has no WAL/PITR design or hosting topology; its values are
  approved policy only.

## P4 Standard/PITR preparation and disposable validation (2026-12-24 - not deployed)

Under the authorized production-readiness programme (P4), the Standard tier
received a WAL/PITR design in
[deploy/README.md](../../deploy/README.md) and
[deploy/postgres/](../../deploy/postgres/): prepared PostgreSQL 16.16 WAL
archiving/restore settings, loopback-only `scram-sha-256` `pg_hba`, role
bootstrap, fail-closed no-overwrite `wal-push.sh`, `wal-fetch.sh` and
`base-backup.sh` templates, a daily 02:00 UTC base-backup timer template (not
enabled) and a read-only archive-health query with a 5 minute alert threshold;
retention is designed at 14 days of daily base backups and 15 days of WAL.
The design was validated only on disposable network-isolated PostgreSQL 16.16
containers through `tools/pitr-validation.mjs` (`npm run pitr:validate`, 6
tests): base backup manifest, inclusive LSN and time restores to exactly
markers `A,B` (never `C`), and refused promotion with missing or corrupt WAL,
all passed locally on 2026-12-24. The tool is wired into the CI `migrations`
job; the workflow keeps five jobs.

Limits unchanged by this preparation: Standard stays conditional and inactive;
hosting topology is undecided; no production PostgreSQL cluster, WAL archive,
base backup, monitoring target or off-host copy exists; no real-volume or
timed restore has run, so RPO 15 min and RTO 1 h are not proven; H09 remains
excluded and deferred. See the
[production hardening runbook](../19-LEVEL-D-EXECUTION/03-PRODUCTION-HARDENING-RUNBOOK.md)
section 6 and the P4 record in the
[ADR-0006 decision record](../19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md).

## Related

- [Non-functional requirements §3](../01-PRODUCT/NON-FUNCTIONAL-REQUIREMENTS.md#3-availability-and-recovery)
- [ADR-0015 — Main database level](ADR-0015-main-database-level.md)
- [ADR-0013 — Production HTTP profile](ADR-0013-production-http-profile.md)
- [Open risks and unknowns](../15-FOUNDATION-9.5/OPEN-RISKS-AND-UNKNOWNs.md)
- [Current state](../15-FOUNDATION-9.5/CURRENT-STATE.md)
