# ADR-0024 — Audit tamper evidence: threat model and staged design

- **Status:** ACCEPTED 2026-12-04 (owner decision, slice B only). The owner
  approved slice B (anchored digests) together with the new audit action code and
  guarded tool it needs. Slices C (append-only trigger), A (per-row hash chains)
  and D (external WORM/notary) remain deferred owner decisions. Delivery is
  IMPLEMENTED at unit level and NOT YET executed end to end on a qualification
  database; no tamper-proof claim is made.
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
| Backup holder | Can alter an archive | Already detected by the AES-256-GCM sealed archive and SHA-256 manifest |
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
| B — anchored digests | Periodic SHA-256 over canonical ordered rows per window, plus row count; anchor written as an audit control-plane record and copied into the sealed backup manifest and evidence file | Cheap; retention-friendly because each activated run produces a new anchor; verifiable offline from the sealed manifest | Detects changes only from anchor to anchor; in-database anchor alone is rewritable |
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
- Backup `create`/`verify` including the anchor digest in the sealed manifest and
  comparing it after restore, so the archive carries its own integrity statement.
- Tests for canonical ordering, window boundaries, retention-induced changes,
  missing or mismatched anchors and refusal of the main database.

The digest is unkeyed: it detects alteration, but a party who can rewrite both
rows and every external copy can forge it. An HMAC would add authenticity only
with a key-escrow decision, which remains open with the backup passphrase
question.

## Consequences of the proposal

- R-008 redaction tests are now covered by explicit rejection tests; tamper
  evidence stays open until an option is approved and executed.
- No claim changes today: the audit engine still offers no tamper-proof storage.
- Approving B introduces one audit action code, one guarded tool, backup manifest
  fields and a qualification evidence set, without touching the main database.

## Related

- [ADR-0018 — Audit retention](ADR-0018-audit-retention.md)
- [ADR-0022 — Maintenance tenant enumeration](ADR-0022-maintenance-tenant-enumeration.md)
- [ADR-0023 — Orphan-tenant enumeration](ADR-0023-audit-orphan-tenant-enumeration.md)
- [Audit engine](../04-PLATFORM-ENGINES/AUDIT-ENGINE.md)
