# ADR-0015 — Main database level (X-01)

- **Status:** ACCEPTED (owner decision, 2026-11-30).
- **Decision parameters (owner, 2026-11-30):**
  - Option B: the main `authority_pro` database stays at V1; only disposable
    databases host the application.
  - The decision is revisited after a successful restore drill (P4).
  - A database-capable mode started without a disposable selection is refused
    explicitly, before any secret read or connection.
  - The decision is recorded here and in the decision log.
- **Scope:** database selection at startup. No schema change, no migration, no
  backup and no access to the main database are performed.
- **Risk addressed:** X-01 (main database at V1 while the code expects V2–V5);
  prerequisite for R-011 (backup and restore) before any migration.

## Context

Flyway migrations V1–V5 exist. The main `authority_pro` database contains only
V1's empty technical tables; V2–V5 were qualified exclusively on disposable
databases. `migrate-main` and `recover-main` must never be replayed. Until this
decision, `data-local`, `migrate-local` and `provision-local` silently defaulted
to the main database and failed later because the schema was incomplete, which
is fail-closed but opaque and invites an accidental migration.

No backup has been taken and no restore drill has been executed, so migrating
the main database now would violate the prerequisites recorded in the
[Phase 2 database map](../15-FOUNDATION-9.5/phase-2/03-DB-OWNERSHIP-AND-MIGRATION-MAP.md#5-decision-x-01--main-database-level).

## Options considered

1. **A — migrate the main database to V5 in an approved window.** Unlocks an
   integrated runtime, but writes to the production-like database and requires a
   verified backup plus a rehearsed restore first. Not available today.
2. **B — keep the main database at V1 and operate on disposable databases only.**
   Zero risk to existing data; the launcher, deployment rehearsal and integrated
   environment stay blocked. Recommended.
3. **C — rebuild the main database as a fresh disposable copy.** Destructive,
   discards the V1 state and journals, and removes none of A's prerequisites.

## Decision (accepted 2026-11-30)

Adopt option B and enforce it in the launcher:

- `SkeletonSettings` refuses `data-local`, `migrate-local` and `provision-local`
  with `MAIN_DATABASE_NOT_QUALIFIED` unless `AUTHORITY_PRO_DATABASE` selects the
  disposable evidence database (`authority_pro_l07_ui_test`). `skeleton-local`
  needs no database and is unaffected.
- An invalid selection still reports `DATABASE_SELECTION_INVALID` first; an
  unknown or missing mode still reports `MODE_INVALID` or `MODE_REQUIRED`.
- The refusal happens before any password read, connection, Flyway run or
  servlet start, so an accidental start cannot touch the main database.
- Any future migration of the main database requires a new explicit owner
  decision that satisfies the five preconditions of the map (§7): restore drill,
  Flyway `validate` and checksum audit, migration on a copy followed by the full
  security suite, a timed rollback plan, and a signed approval.

## Revisit triggers

1. A successful restore drill of the current database (P4) reopens the decision
   with backup and timing evidence. The drill passed on 2026-11-30 (dump 282 ms,
   restore 199 ms, identical catalog and Flyway fingerprints); reopening the
   migration decision remains an explicit owner choice and is not implied. The
   [X-01 revisit brief](../15-FOUNDATION-9.5/X-01-REVISIT-BRIEF.md) records the
   precondition mapping and options; it takes no decision.
2. Any deployment decision makes the migration a stated precondition; it is
   never implied by a configuration change.

## Consequences

- The three-job CI, the local profiles and every qualification keep working; the
  disposable database remains the only data-capable target.
- Launcher activation of the production profile, an integrated environment and
  any real deployment remain blocked until the revisit. X-02's deployment side
  stays blocked for the same reason.
- The refusal is configuration-level: it cannot be bypassed by an environment
  variable other than the disposable selection, which is itself allow-listed.

## Implementation evidence (2026-11-30)

| Check | Result |
|---|---|
| Refusal of the three database modes without a selection | `SkeletonSettingsTest`, `MAIN_DATABASE_NOT_QUALIFIED` |
| Disposable selection still accepted for all four modes; other selections and overrides still refused first | `SkeletonSettingsTest`, `DATABASE_SELECTION_INVALID` tests |
| Packaged launcher refusal and exit code 2 | `PackagedSkeletonIT`, three modes |
| Malformed stdin still refused before any connection, with the disposable selection | `PackagedSkeletonIT` |
| Full backend | clean verify, 200 unit/architecture/contract tests and 7 packaged integration tests, 0 failures |
| Restore drill (P4) | `restore:drill`, passed 2026-11-30: 16,223-byte dump, 282 ms dump, 199 ms restore, 18 catalog entries and Flyway history equal, target dropped, container stopped |

## Not proven

- No rollback rehearsal, off-host backup copy, point-in-time recovery or
  real-volume timing has been executed; RPO/RTO targets are decided by
  [ADR-0016](ADR-0016-backup-recovery-targets.md) but no target is proven.
- The guard is tested at unit and packaged level; the drill is the only run that
  reads the main database, and it only issues reads.
- The main database contents are the documented empty V1 state as observed by the
  drill fingerprint; no application data is claimed.

## Migration implications

None today. When the decision is reopened, the migration runs on a copy first and
only in a separately authorized window; the main database is never migrated by an
ordinary start, configuration change or CI run.

## Related

- [Phase 2 database map](../15-FOUNDATION-9.5/phase-2/03-DB-OWNERSHIP-AND-MIGRATION-MAP.md)
- [ADR-0007 — Flyway migrations](ADR-0007-flyway.md)
- [ADR-0013 — Production HTTP profile](ADR-0013-production-http-profile.md)
- [Open risks and unknowns](../15-FOUNDATION-9.5/OPEN-RISKS-AND-UNKNOWNs.md)
- [Current state](../15-FOUNDATION-9.5/CURRENT-STATE.md)
