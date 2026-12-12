# ADR-0024 — Audit tamper evidence: threat model and staged design

- **Status:** ACCEPTED 2026-12-04 (owner decision, slice B only). The owner
  approved slice B (anchored digests) together with the new audit action code and
  guarded tool it needs. Slices C (append-only trigger), A (per-row hash chains)
  and D (external WORM/notary) remain deferred owner decisions. Delivery is
  IMPLEMENTED and was EXECUTED end to end on the disposable qualification
  database on 2026-12-12 (anchor/verify, concurrent-write dump and restore,
  interruption, refusals); no tamper-proof claim is made.
- **Decision requested:** none for slice B; the remaining slices stay owner
  decisions.

## Context

[ADR-0018](ADR-0018-audit-retention.md), [ADR-0022](ADR-0022-maintenance-tenant-enumeration.md)
and [ADR-0023](ADR-0023-audit-orphan-tenant-enumeration.md) made audit retention
executable and guarded, but every one of them states that administrative database
ownership can still alter audit rows and that no tamper-proof claim is made. The
audit engine adds that integrity chains or external immutable copies require a
separate threat model and ADR. R-008 keeps tamper evidence open.

Existing controls already narrow the problem: runtime roles hold `INSERT`/`SELECT`
only, `tenant_records` forces row security, retention runs as the owner behind a
guarded tool and an activation variable, and it appends
`audit.retention.executed`. The remaining actor is a privileged one: the owner
role or a superuser, directly or through a restored or altered backup.

## Threat model

| Actor | Capability | In scope |
|---|---|---|
| Runtime application | No `UPDATE`/`DELETE` on audit tables | Prevention already met; detection adds defence in depth |
| Guarded operator tools | Retention deletes inside the 90-day window only, audited | Legitimate change; must remain distinguishable from tampering |
| Owner role / superuser | Can rewrite, delete or reorder committed rows and rewrite any in-database anchor | Detection only; prevention is impossible inside the same database |
| Backup holder | Can alter an archive or its sidecar | AES-256-GCM authenticates the encrypted dump; the external JSON manifest is plaintext and unauthenticated, so its fingerprints and source labels need a separately trusted copy |
| Off-host attacker without database access | Cannot reach the database | Out of scope |

Goal: at verification time, detect that committed audit rows changed, disappeared
or were reordered since a known-good anchor, and produce non-secret evidence.
Explicit non-goals: preventing a superuser from also rewriting the anchor inside
the same database; proving authenticity without a key or external trust root;
retaining every version of a row.

## Options

| Option | Description | Strengths | Limits |
|---|---|---|---|
| A — per-row hash chain | `previous_hash` and `record_hash` per stream (tenant, control plane, attempts), recomputed on verification | Localizes the first altered row; incremental verification | Serializes appends per stream; retention deletes break chains; needs backfill |
| B — anchored digests | Periodic SHA-256 over canonical ordered rows per window, plus row count; anchor written as an audit control-plane record and copied into the external backup manifest and evidence file | Cheap; retention-friendly because each activated run produces a new anchor; recomputable after restore | Detects changes only against a trusted reference; database anchors and external plaintext manifests are rewritable |
| C — append-only trigger | Trigger refuses `UPDATE`/`DELETE` on audit tables for every role except a retention path | Simple; blocks accidents and casual owner mistakes | A superuser can drop the trigger; retention needs an explicit bypass |
| D — external WORM/notary | Ship anchors to an immutable store or third-party notary | Strongest against a database administrator | New provider, cost, availability and key decisions |

## Recommendation

Adopt B first, as the smallest slice that produces evidence an owner can check
against a copy held outside the database, and add C as defence in depth when the
retention bypass is reviewed. Keep A for a later step if row-level localization
or per-stream continuity is needed. Defer D to the provider/hosting decision.

Slice B would require:

- A canonical serialization per family (immutable identifiers, ordered by
  `occurred_at` then record identifier) hashed with SHA-256, with the row count,
  first and last timestamps, and the window bounds recorded.
- A new audit action code (for example `audit.integrity.anchored`) whose metadata
  carries exactly the digest, row count and window bounds; taxonomy additions are
  reviewed under D1.
- A guarded verification tool that recomputes the digest for a qualification
  database, compares it with the anchor held outside the database and reports
  equal or drifted without printing row contents.
- Backup `create`/`verify` including the anchor digest in the external manifest and
  comparing it after restore. This sidecar is not authenticated by the dump's
  AES-256-GCM envelope; a trusted retained copy is required.
- Tests for canonical ordering, window boundaries, retention-induced changes,
  missing or mismatched anchors and refusal of the main database.

The digest is unkeyed: it detects alteration, but a party who can rewrite both
rows and every external copy can forge it. An HMAC would add authenticity only
with a key-escrow decision, which remains open with the backup passphrase
question.

## Implementation qualification — 2026-12-04

- Canonical rows use PostgreSQL JSONB arrays (`jsonb-array-v1`), including nulls,
  `outcome` and microsecond UTC timestamps, instead of ambiguous raw delimiters.
  Only tenant and control-plane records are included; security attempts are not.
- Enumeration and row reads import one exported read-only repeatable-read
  snapshot. Backup catalog, Flyway, audit reads and `pg_dump --snapshot` share
  that snapshot; the exporter is kept open until consumers finish.
- Anchor evidence version 2 binds database, command, serialization and window;
  the inserted record identifier matches the `auditRecord` reference in evidence.
  Calendar-normalized invalid instants and future windows are refused before
  database access. Previous anchor formats are refused, not silently rehashed.
- New backup manifests are version 3. V1 has no audit schema, so its audit block
  is omitted; migrated sources include the serialization tag. Version-2 archives
  without an audit block remain catalog/Flyway-verifiable. Version-2 audit blocks
  are explicitly refused as legacy unsupported digests: no compatible historical
  verifier is supplied. Do not relabel their version, add a serialization tag or
  delete the audit block to bypass the refusal; retain the original pair.
- Unit tests and simulated SQL/client runners cover these corrections. No real
  snapshot import, concurrent-write dump or corrected anchor/restore round trip
  has run. Qualification requires an explicitly authorized disposable-database run.
- External reference files and sidecar metadata are still unauthenticated. These
  corrections do not add a signing key, escrow, WORM provider or authenticity claim.

## Execution qualification — 2026-12-12

- The integrated H08 protocol ran at `8d710bb` on `authority_pro_l07_ui_test`
  under one owner go: activated anchor over 41 canonical rows, verify MATCH;
  300 concurrent guarded writer rows with the version-3 manifest audit block
  capturing 31 of them mid-write, restored in 596 ms with `match.catalog`,
  `match.flyway` and `match.audit` true; one backdated row inside the window
  produced DRIFT (exit 2) as expected; a terminated `pg_dump` failed at phase
  `dump` with no retained pair and a clean rerun restored in 448 ms; six
  malformed/future/main/mismatch/activation refusals exited 2 without writes.
- The main database was read only for the preservation check (Flyway 1/1) and is
  otherwise untouched; no secret entered any evidence artifact.
- A preparation defect was fixed before the conforming run: the guarded writer
  connected as `authority_pro_migrator`, which holds no `INSERT` on
  `audit.control_plane_records`; it now uses `authority_pro_runtime`, the only
  role granted that insert. This does not change the threat model: the digest
  remains unkeyed, the external manifest remains unauthenticated, and slices A,
  C and D stay deferred.

## Consequences of the decision

- R-008 redaction tests are covered by explicit rejection tests; slice B is
  approved, but tamper evidence stays open until its end-to-end qualification.
- No claim changes today: the audit engine still offers no tamper-proof storage.
- Approving B introduces one audit action code, one guarded tool, backup manifest
  fields and a qualification evidence set, without touching the main database.

## Related

- [ADR-0018 — Audit retention](ADR-0018-audit-retention.md)
- [ADR-0022 — Maintenance tenant enumeration](ADR-0022-maintenance-tenant-enumeration.md)
- [ADR-0023 — Orphan-tenant enumeration](ADR-0023-audit-orphan-tenant-enumeration.md)
- [Audit engine](../04-PLATFORM-ENGINES/AUDIT-ENGINE.md)
