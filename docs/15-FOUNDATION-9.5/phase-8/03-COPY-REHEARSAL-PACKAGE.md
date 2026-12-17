# Copy-rehearsal package — sealed main V1 archive to V10 on a disposable copy (D4 option A)

**Decision status:** PREPARED 2026-12-16 under owner decision D4 option A
([closure brief](../CLOSURE-DECISION-BRIEF.md) §4 D4, §5): keep
[ADR-0015](../../adr/ADR-0015-main-database-level.md) option B, main stays at
V1, and prepare the copy-rehearsal package before any reopening.  
**Delivery status:** G1/G2 CODE DELIVERED 2026-12-16 under an explicit owner
code-only go; **G1 RESTORE EXECUTED 2026-12-16** under a separate explicit
owner go (restore only, no migrate, no drop, container already running) —
PASS, copy retained at V1 with marker
`copy-rehearsal-7b1ab481-e978-4076-9366-fd734f8255cd`, restore 312 ms,
catalog/Flyway equal to the manifest, main fingerprint unchanged, evidence
`tmp/copy-rehearsal/7b1ab481-e978-4076-9366-fd734f8255cd.json` (ignored);
`environment:verify` green after the stage (three protected containers
unchanged). **G2 MIGRATE EXECUTED 2026-12-16** under a separate explicit owner
go (migrate only on the fixed copy, no drop, no forced container) —
`COPY_REHEARSAL_MIGRATE_OK count=9 history=10`, migrate 5 336 ms, packaged JAR
`25ad22ed…` matching its receipt, V2–V10 applied, main fingerprint unchanged,
evidence `tmp/copy-rehearsal/ee7f4b67-5c67-4b05-b1d8-d7cc5995a096.json`
(ignored); copy retained at V10 for G3, `environment:verify` green after the
stage. `tools/copy-rehearsal.mjs` and its eleven refusal and helper tests
exist; the `migrate-local` backend guard accepts the copy selection only for
that mode (283 unit and 8 packaged tests green locally on Temurin 21.0.13+9).
**G3 CODE DELIVERED 2026-12-16 at `4fd23cb` under Option A (bounded copy mode per suite) and an explicit owner code-only go, then G3 EXECUTED 2026-12-16 on the fixed copy** under a separate explicit owner go (copy only, suite by suite, no drop, no forced container): each database-targeting qualification suite gained a guarded copy mode (fixed copy only, passed restore and migrate evidence plus live copy marker required, every other database including main refused, refusal tests); the backend guard accepts the copy selection for every non-skeleton suite mode, and the Java qualifiers accept the copy as their target. Twelve new tool tests cover the copy authorization helper and per-suite refusals (337 tool tests, 283 unit and 8 packaged tests green locally). The G3 run required two copy-only corrections, committed at `7829c1b`: the L05 catalogue check expects six `TENANT_OWNER` permissions on the V10 copy (V5 adds `platform.inventory.read`) and the L07 copy prepare resets the leftover L05 provisioning guard (`COPY_GUARD_RESET`) before provisioner reconciliation. All suites listed in S3 ran green on the retained V10 copy (L04 36, L05 47, L06 19, L07 eleven journeys and verify, L08 252 HTTP subchecks with `acceptance=false`, lifecycle, reset, sessions, retention and integrity anchor/verify), host checks passed, the copy is retained and main is unchanged; details and limits are in §7. **G4 plan version 1 was later prepared as documentation only in S4 (not executed).**  
**Document validation status:** UPDATED 2026-12-16 — owner review pending.

## 1. Purpose and authority

The recorded D4 option A text asks, before any reopening of X-01, to:
*restore the sealed main V1 archive into a disposable copy, apply V2–V10 on
that copy, run the full security and qualification suite on it, write a timed
rollback plan, then obtain a signed owner approval* (the
[closure brief](../CLOSURE-DECISION-BRIEF.md), §4 D4). The same decision "authorize[s] no
execution, migration, restore, drill, code or deployment" by itself (§5).

The package maps to the five preconditions of ADR-0015 §7 — specifically
precondition 3 (migration rehearsed on a copy, full security suite run on it)
and precondition 4 (timed rollback plan). Precondition 5 (signed approval) is
not addressed here.

This document is a preparation record, not evidence that precondition 3 or 4
is met. Section 4 lists what does not exist yet (gaps G1–G5). Closing those
gaps is code work (Level C) that needs its own explicit owner go; executing
the rehearsal on a database needs another explicit go naming the action.

What a rehearsal would and would not be:

- It would be: a same-host restore of the sealed V1 archive into a fixed
  disposable copy, the forward migration of that copy to V10, a qualification
  campaign on the copy, and measured restore timings feeding a rollback
  design.
- It would not be: a main-database migration, a reopening of ADR-0015, a
  deployment, a host-loss proof (D1 option B keeps H09 deferred), real-volume
  acceptance (D2 option A withholds it), an RPO/RTO acceptance (ADR-0016), or
  a production-readiness claim.

## 2. Inputs and invariants

### 2.1 Sealed main V1 archive (existing, dated)

Local folder outside the repository: `C:\Users\admin\AUTHORITY-BACKUPS`.

| Field | Value |
|---|---|
| Archive and manifest | `authority_pro-v1-20261207T081726Z-71952d6d.dump.apb` and `.dump.apb.json` (version 3) |
| Archive bytes | 16,273 |
| Archive SHA-256 | `b08638625fcbce3e79f2ef539ef3037df20ef190b24a53484941ed4cb6dca636` |
| Dump plaintext SHA-256 | `1ff7e8269f3366b1fc001a16895b333018019ee74a55c308c83668fc54a4d2f0` |
| Created at | 2026-12-07T08:17:26.633Z |
| Source / kind / state | `authority_pro` / `main` / "main database at V1; dump is read-only" |
| Cipher / KDF | aes-256-gcm / scrypt N=32768 r=8 p=1 keyBytes=32 |
| Catalog | 18 entries, SHA-256 `b78ef7702dbacb57e1ec80d61fc20d98b86be5554cf511cc2fa099c57de1af41` |
| Flyway | 1 row: `1\|1\|V1__tenancy_foundation.sql\|true` |
| Audit block | absent — version-3 manifests carry one only from schema V2 onward |
| Scope recorded | "manual local test destination; not off-host; no RPO/RTO acceptance" |

`acceptanceEvidence: true` in this manifest is the tool-level flag for a main
archive; it is not an ADR-0016 acceptance. The pair has no `.sig` sidecar and
no pinned-key provenance signature (R-020: only the drill key is pinned, no
production key exists). The rehearsal relies on the manifest SHA-256 values,
which are plaintext and unauthenticated — a named limit carried here.

The off-site copy on `D:\AUTHORITY-BACKUPS` is not required for a same-host
rehearsal and its attachment is not assumed. Taking a fresh main archive
needs the interactive `backup:run` (owner terminal) and its own go; this
package presumes the 2026-12-07 archive unless a fresh one is explicitly
authorized and validated first.

### 2.2 Passphrase

Main-source archive handling refuses a non-interactive terminal:
`PASSPHRASE_INTERACTIVE_REQUIRED` (`demoPassphraseFromEnv` accepts only the
`demo` kind through `AUTHORITY_PRO_DEMO_PASSPHRASE`). The passphrase is typed
by the owner in a masked terminal prompt, is never passed as an argument or
environment variable, never written to a file, evidence JSON or shell history.
A rehearsal tool must keep the same rule.

### 2.3 Fixed names proposed for the copy

| Item | Proposal |
|---|---|
| Database | `authority_pro_copy_rehearsal` (does not exist on the host today) |
| Owner | `authority_pro_owner` |
| Creation | `TEMPLATE template0`, `CONNECTION LIMIT 8`, `ALLOW_CONNECTIONS false` then `true` (same sequence as the L07 draft) |
| Grants | `REVOKE ALL FROM PUBLIC`; `GRANT CONNECT` to `authority_pro_migrator`, `authority_pro_runtime` (and `authority_pro_provisioner` only if a suite needs it) |
| Schema `public` | owned by `authority_pro_owner`, `REVOKE ALL FROM PUBLIC`, `USAGE` to migrator and runtime |
| Marker | `COMMENT ON DATABASE … IS 'copy-rehearsal-<uuid>'`, matching a run-owned JSON record under `tmp/copy-rehearsal/` |

### 2.4 Invariants during every rehearsal stage

1. Main `authority_pro` stays at V1: read-only fingerprint (catalog, Flyway
   history, `environment:verify`) taken before and after every stage and
   compared equal. Never dumped into, restored over, migrated or dropped.
2. Protected container snapshot unchanged; memory guard 640 MiB respected;
   verified environment (`tmp/l03/environment.json`) required.
3. The copy is created only by the rehearsal tool, identified by its marker,
   dropped in the restore tool's failure path (also on failure); a successful
   restore keeps the marked copy for the migrate and suite stages, and the
   explicit `drop` command removes it after a passed restore evidence record;
   if cleanup fails, the evidence is marked failed and the retained database is
   named.
4. The container is stopped at the end only if the tool started it.
5. Evidence JSON is non-secret: archive name and hashes, durations, match
   flags, fingerprints, marker, run UUID — never the passphrase, role
   passwords or dump content.
6. The packaged receipt (`backend/target/packaged-artifact.sha256`) must
   match the JAR used; `check:backend` regenerates it and any rehearsal
   record cites the JAR SHA-256.

## 3. Proposed protocol (stages; each owner-gated; none executed)

### S0 — Preflight (read-only)

`npm run environment:verify`; confirm main Flyway history has exactly one row
(`V1__tenancy_foundation.sql`); check free memory ≥ 640 MiB; verify the
archive pair exists, re-hash the archive against the manifest and compare the
manifest values of §2.1; confirm `authority_pro_copy_rehearsal` is absent;
record commit, JAR SHA-256, container state, timestamp.

### S1 — Restore the sealed archive into the fixed copy (gap G1)

Today: `backup:verify` (`tools/backup-run.mjs` `executeVerify`) validates the
archive and manifest, checks the fixed target `authority_pro_restore_drill`
is absent, creates it, restores with `pg_restore --single-transaction
--exit-on-error`, compares catalog/Flyway (and audit when the manifest has a
block), times the restore, then **drops the target in `finally`**. The target
name is a module constant and `restore()` passes `--dbname=${target}`; there
is no option to restore to another name or to keep it. `restore:drill` dumps
the live main directly (not the sealed archive), uses the same fixed target
and drops it in `finally`.

Proposed guarded tool `tools/copy-rehearsal.mjs` (built 2026-12-16, not
executed), single command family, for example
`npm run rehearsal:copy -- restore --archive <absolute path>`, `migrate`, or
`drop`:

- accepts only an absolute archive path outside the repository, an existing
  main-source name pattern and manifest, archive SHA-256 equal to the
  manifest, plaintext SHA-256 equal to `dumpSha256`, bounded PostgreSQL custom
  dump header, manifest Flyway exactly one V1 row without audit block and
  `sourceKind: main`;
- prompts the passphrase masked on a TTY (refuses otherwise; never from an
  argument, environment variable or file);
- refuses if `authority_pro_copy_rehearsal` exists, if the environment is not
  verified, or if the memory guard fails — exit 2 with `COPY_REHEARSAL_REFUSED
  <reason>`; runtime failures write a failed evidence record and exit 1 with
  `COPY_REHEARSAL_FAILED`;
- creates the copy (owner, `TEMPLATE template0`), restores with
  `pg_restore --single-transaction --exit-on-error`, compares catalog and
  Flyway against the manifest (audit absent for V1), hardens the copy
  (revoke PUBLIC, connect for migrator/runtime, connection limit 8, marker
  comment, `public` schema owned by `authority_pro_owner` with usage for
  migrator/runtime), records the durations, compares the main fingerprint
  before/after, writes the non-secret evidence JSON under
  `tmp/copy-rehearsal/`, and **keeps the copy on success** (a failed restore
  drops it);
- success token proposal: `COPY_REHEARSAL_RESTORE_OK` with pointer to the
  evidence file; `migrate` and `drop` require the marker plus a passed restore
  evidence record and emit `COPY_REHEARSAL_MIGRATE_OK` /
  `COPY_REHEARSAL_DROP_OK`.

Expected result on the 2026-12-07 archive: catalog and Flyway equal to the
manifest (`match.catalog=true`, `match.flyway=true`, 18 entries, V1 row),
restore time recorded (prior restores from this pair took 199–596 ms on the
same host).

### S2 — Apply V2–V10 on the copy (gap G2)

The nine migrations to apply on top of V1 are `V2__audit_foundation.sql`,
`V3__identity_access_foundation.sql`, `V4__session_store_and_provisioning.sql`,
`V5__platform_inventory_permission.sql`, `V6__login_throttle_store.sql`,
`V7__identity_account_lifecycle.sql`, `V8__identity_password_reset.sql`,
`V9__audit_retention_tenant_enumeration.sql`,
`V10__audit_orphan_tenant_enumeration.sql`.

Today (before the 2026-12-16 G2 code) the packaged launcher could not migrate
the copy: `SkeletonSettings` refused any `AUTHORITY_PRO_DATABASE` value other
than `authority_pro_l07_ui_test` (`DATABASE_SELECTION_INVALID`), and
`LocalDatabase.migrate` refused every database except the L04, L05, L06 and
L07 test databases (main included). The bounded code change was delivered on
2026-12-16 (not executed) with its own code go:

- `authority_pro_copy_rehearsal` is added to the migration allowlist and
  accepted as `AUTHORITY_PRO_DATABASE` selection for `migrate-local`; every
  other mode refuses it with `DATABASE_SELECTION_INVALID`; main stays
  refused without selection (`MAIN_DATABASE_NOT_QUALIFIED`). The 2026-12-16
  G3 code extends this acceptance to the non-skeleton suite modes
  (`migrate-local`, `data-local`, `provision-local`, `disable-local`,
  `enable-local`, `reset-local`, `revoke-sessions-local`); `skeleton-local`
  still refuses the copy;
- `SkeletonSettingsTest` and `PackagedSkeletonIT` cover the copy acceptance for
  the suite modes, its refusal for `skeleton-local`, unknown and near-copy
  names, main still refused, and malformed stdin refusal before any
  connection; clean verify and the eight packaged integration tests stay
  green (283 unit tests). The `migrate` command of `tools/copy-rehearsal.mjs`
  runs the packaged jar with a sanitized environment, the migrator password on
  stdin only, a packaged-receipt match check, and verifies the executed count
  plus a ten-row Flyway history and an unchanged main fingerprint.

Expected: first `npm`-wrapped invocation prints `MIGRATION_OK count=9`
(V2–V10); a second invocation prints `MIGRATION_OK count=0`; Flyway
`validate` is green on V1–V10; the copy's Flyway history has ten rows. The
fresh-database L07 prepare expects ten migrations overall (`EXPECTED_MIGRATIONS
= 10`); a V1 copy receives nine.

Executed 2026-12-16 under the G2 go: the guarded `migrate` printed
`COPY_REHEARSAL_MIGRATE_OK count=9 history=10` and the copy's Flyway history
carries ten successful rows (V1–V10). A repeat invocation was not run: the
guarded tool refuses a migrate on a copy that is not at a bounded pre-migration
count, and the owner's go covered one migrate only.

### S3 — Full security and qualification suite on the copy (gap G3)

No existing qualification suite accepts a restored-and-migrated copy: each one
provisions or requires its own fixed database and marker —

| Suite / tool | Database it requires |
|---|---|
| `audit:l04` | `authority_pro_l04_audit_test` |
| `identity:l05` | `authority_pro_l05_identity_test` |
| `inventory:l06` | `authority_pro_l06_inventory_test` |
| `l08:http` | `authority_pro_l07_ui_test` |
| `ui:l07:prepare/run/verify` | `authority_pro_l07_ui_test` with `l07-ui-<uuid>` marker and DPAPI operator store |
| `identity:lifecycle` / `reset` / `sessions` | `authority_pro_l07_ui_test` only |
| `audit:retention` / `audit:integrity` | their own eligible list of disposable databases (never main) |
| `backup:demo` / `backup:verify` | source `authority_pro_l07_ui_test`; fixed restore target `authority_pro_restore_drill` |
| `restore:drill` | live main source, fixed target; V1–V5 digest list only |

Running "the full security and qualification suite on the copy" therefore
needs one of two owner choices before it can be claimed:

- **Option A (proposed) — bounded copy mode per suite.** Add an explicit,
  guarded option to each suite so it can target `authority_pro_copy_rehearsal`
  only when the marker matches the current rehearsal evidence; refusal tests
  for every other database including main; suite by suite, each under its own
  approval, with `npm test` and clean verify green. The suite list is today's
  security and qualification set: backend clean verify (281 unit/architecture/
  contract + 8 packaged integration), frontend tests, `npm test` tool tests,
  `check:docs`, L04, L05, L06, L07 UI journeys, L08 HTTP sweep, identity
  lifecycle/reset/sessions, audit retention/integrity, `environment:verify`.
- **Option B — narrow claim.** Keep the suites on their fresh disposable
  databases and record that precondition 3's "full suite on the copy" is only
  partially met (restore + migration on the copy; suites elsewhere). Honest,
  but does not close precondition 3 as written.

Without Option A executed, the rehearsal must not claim precondition 3.

**Option A chosen on 2026-12-16 — code delivered at `4fd23cb`, then executed the same day on the fixed copy.** The owner first selected Option A (code only, no database or container execution), then issued a separate explicit go for G3 on the fixed copy only, suite by suite, without drop or forced container. The delivered guarded copy mode is exactly bounded to the fixed copy
`authority_pro_copy_rehearsal`:

- shared helper `tools/copy-target.mjs` exports the fixed copy name, the
  marker pattern `copy-rehearsal-<uuid>`, the evidence check (a passed
  `restore` and a passed `migrate` record for the same marker and target under
  `tmp/copy-rehearsal/`), the eligibility assertion and the read-only live
  marker check through `authority_pro_operator` on the dedicated container;
  it refuses every other database including `authority_pro` and `postgres`;
- `npm run audit:l04 -- qualify --copy-rehearsal`, `identity:l05` and
  `inventory:l06` accept the copy only with that evidence and a matching live
  marker; their Java qualifiers receive the copy as target, run `migrate`
  expecting 0 executed migrations, 10 successful Flyway rows, and copy-aware
  namespace and permission counts; `authority_pro_provisioner` is granted
  `CONNECT` idempotently on the copy only (L05, L06, and L07 prepare);
- `node tools/l07-ui.mjs prepare|run|verify --copy-rehearsal` never creates
  or drops the copy; it requires the copy to exist with owner
  `authority_pro_owner`, marker equal to the passed rehearsal evidence and
  the live marker, 10 successful migrations before a `migrate-local` returning
  0, the DPAPI operator store reused or the copy operator provisioned with
  the refused `OPERATOR_CREDENTIALS_MISSING` cases, a copy-only
  `COPY_GUARD_RESET` of the leftover L05 provisioning singleton before a
  missing copy operator is provisioned, fixtures seeded idempotently, and
  evidence records carrying `database`, `copyRehearsal` and `guardReset`;
- `node tools/l08-http.mjs plan|run --database authority_pro_copy_rehearsal`
  requires the rehearsal evidence and live marker, a phase A header and
  items targeting the copy with the copy marker, L05 pooled evidence from the
  copy, copy-target connections and launches, and the operator-sessions
  revocation spawned against the copy;
- `identity:lifecycle`, `reset`, `sessions`, `audit:retention` and
  `audit:integrity` accept `--database authority_pro_copy_rehearsal` only with
  the rehearsal evidence and live marker; integrity anchors recorded on the
  copy are accepted only while that evidence exists;
- `backup:demo`, `backup:verify` and `restore:drill` keep their fixed
  source/target design and gained no copy mode; host-only checks (backend
  clean verify, frontend tests, tool tests, `check:docs`,
  `environment:verify`) are unchanged;
- refusal tests (`tools/copy-target.test.mjs`, twelve tests) cover the
  helper, missing or failed evidence, near-copy names, every other database
  including main, CLI shapes, target classification and phase A rules.

G3 was executed on 2026-12-16 under the owner's explicit go: all suites in
this list ran against the retained V10 copy only, suite by suite, without any
drop, container start/stop or main write. Two copy-only fixes found during the
run were committed at `7829c1b` before the L08 execution: the L05 Java
catalogue check accepts six `TENANT_OWNER` permissions when the active
database is the copy (V5 adds `platform.inventory.read`), and L07 copy prepare
resets the singleton `identity.provisioning_guard` left by L05
(`COPY_GUARD_RESET`) when the copy operator is absent; non-copy modes keep
their original refusals. The L07 sessions left active on the copy were revoked
with the guarded `operator-sessions.mjs --execute` tool before L08 required a
quiet target. Evidence and per-suite results are recorded in §7; the copy
remains at V10 with its marker and was not dropped.

### S4 — Timed rollback plan (gap G4)

Flyway migrations are forward-only: no down migrations, `cleanDisabled true`,
`validateOnMigrate true`. Rolling back a migrated database therefore means
restoring the pre-migration sealed archive into a clean target, verifying its
fingerprints, and pointing the runtime back; every write after the archive's
snapshot is lost.

**Rollback plan version 1 — prepared 2026-12-16 as documentation only (not
executed).** Flyway migrations are forward-only (`cleanDisabled true`,
`validateOnMigrate true`), so a rollback is a restore and cut-over, never a
down migration, a history edit or a write to main without a separate signed
decision. Scope and authority:

- main `authority_pro` stays at V1; no rollback of main is armed, and any
  future main migration or rollback needs its own explicit owner decision,
  with the main rollback itself carrying the separate signed approval
  (precondition 5);
- the fixed copy is disposed only through the guarded `drop` command of
  `tools/copy-rehearsal.mjs` under its own explicit go; it is retained at V10
  today and no drop was authorized;
- any migrated target during rehearsal returns to its pre-migration sealed
  archive; every write after the archive snapshot is lost.

| Step | Action | Verification | Authority |
|---|---|---|---|
| 1. Trigger and decision | Record the blocking finding or owner decision, the target and the archive snapshot | Named target, archive snapshot timestamp, data-loss window `restore start − snapshot` accepted in the decision record | Owner explicit go (main: separate signed decision) |
| 2. Quiescence | Stop owned application/runtime writers; confirm no active sessions or other client on the target | Quiet-target counts at zero, owned processes stopped, port free | Owner go naming the target |
| 3. Archive selection | Use the pre-migration sealed archive and manifest of §2.1; passphrase entered masked by the owner or recovered from the sealed envelope | Archive and manifest SHA-256 re-verified; plaintext sidecar is not treated as authenticated proof | Owner passphrase action |
| 4. Clean restore | Restore into a clean database or the fixed copy only; never over a live target; preserve the failed target for inspection until acceptance | Restore success token, catalog/Flyway equal to the manifest, audit block verified when present | Owner go naming restore and target |
| 5. Cut-over | Point the runtime back to the verified restore only after restore checks pass | Runtime startup and smoke checks on the restored target; failed target kept until owner acceptance | Owner go naming cut-over |
| 6. Record and verify | Write non-secret evidence with measured durations, data-loss window and cleanup; re-run `environment:verify` | Evidence file linked in §7, main and protected containers unchanged | Owner acceptance |

Timing measured in this rehearsal comes from a 16,273-byte empty V1 skeleton
on the same host and is not representative of real volume: G1 restore 312 ms
(full stage 2 674 ms); G2 migrate 5 336 ms (full stage 7 398 ms); G3 evidence
records span 12:44:12Z to 13:18:22Z wall clock (about 34 min 10 s, including
pauses, not a rollback measurement). **No rollback timing exists**: no
destructive rollback or drop was executed. The plan must be re-measured on a
real-volume archive under D2 before any main-migration decision; precondition
4 stays unmet until a timed record exists and is reviewed.

### S5 — Preservation and teardown

`environment:verify` after the last stage; main fingerprint equal to S0;
protected containers unchanged; copy dropped (or named in a failed evidence
record if the drop failed); container stopped if the tool started it; evidence
files listed.

### S6 — Evidence record

Fill the table of §7 only during an authorized run; one JSON file per stage or
one combined record under `tmp/copy-rehearsal/` (ignored), linked from the
result record.

## 4. Gap register (what exists, what must be built)

| Gap | State today (2026-12-16) | Work needed | Authorization |
|---|---|---|---|
| G1 — persistent restore into a fixed copy | EXECUTED 2026-12-16 — PASS: `tools/copy-rehearsal.mjs` restored the sealed V1 archive into `authority_pro_copy_rehearsal`; copy retained with marker `copy-rehearsal-7b1ab481-e978-4076-9366-fd734f8255cd`; restore 312 ms; catalog/Flyway match; main unchanged; evidence `tmp/copy-rehearsal/7b1ab481-e978-4076-9366-fd734f8255cd.json` | execution go naming migrate for G2; drop only on its own go | restore executed |
| G2 — migrate the copy to V10 | EXECUTED 2026-12-16 — PASS: `COPY_REHEARSAL_MIGRATE_OK count=9 history=10` on the marked copy; V2–V10 applied, ten successful Flyway rows, main unchanged, copy retained at V10 for G3; evidence `tmp/copy-rehearsal/ee7f4b67-5c67-4b05-b1d8-d7cc5995a096.json` | G3 executed the same day; drop only on its own go | migrate executed; suite executed on copy |
| G3 — suite on the copy | EXECUTED 2026-12-16 on the fixed copy — PASS for the local V1-skeleton copy with stated limits: copy mode delivered at `4fd23cb`, copy-only corrections `7829c1b` (L05 copy-aware catalogue, L07 `COPY_GUARD_RESET`); L04 36 checks, L05 47, L06 19, L07 reusable + eleven journeys + verify, L07 sessions revoked through the guarded tool, L08 252 checks PASS 0 FAIL (`acceptance=false`, global items NOT RUN, item 11 ABSENT), lifecycle enable/disable, password reset, retention 0 removed, integrity 16 rows MATCH; `npm test` 337 passing, frontend coverage green, `check:backend` 283 unit + 8 packaged with Spotless; final `environment:verify` green, main canonical fingerprint unchanged `b78ef770…`, copy retained at V10 | drop only on its own explicit go; G4 preparation next; no main qualification or real-volume claim | executed on the copy; not a main or real-volume qualification |
| G4 — timed rollback plan | DOCUMENTATION PREPARED 2026-12-16 — version 1 in S4: scope, authority, six-step restore/cut-over procedure, data-loss window and measured skeleton timings (restore 312 ms, migrate 5 336 ms); no rollback executed, no timed rollback record exists; Flyway forward-only | review plan v1; re-measure rollback on real volume under D2 only under a separate go | documentation preparation only (done); no rollback/drop execution |
| G5 — rejection/evidence tests | DELIVERED FOR G1/G2/G3 and EXERCISED: 11 tool tests cover archive/manifest/marker/receipt/environment/token refusals; 12 more cover the G3 copy authorization helper and per-suite refusals; backend tests cover copy selection refusals and malformed stdin; evidence records carry no secret fields by construction | G1/G2/G3 refusal tests green in `npm test` (337 tool tests); the 2026-12-16 G3 run produced non-secret evidence on the copy only | exercised on G1/G2/G3 execution |

G1–G3 are executed on the fixed copy; G4 plan v1 is prepared as documentation
only and not executed. G5 tooling is delivered and exercised. The copy is
retained at V10 pending an explicit drop go.

## 5. Precondition mapping — ADR-0015 §7

| Precondition | State on 2026-12-16 | Changed by this package |
|---|---|---|
| 1. Restore drill | Same-cluster V1 drill passed 2026-11-30; first main archive restored 2026-12-07 and same-host off-site-copy restores; machine-B drill formally re-scoped (D1 option B) | No |
| 2. Flyway validate and checksum audit | Green on empty disposable databases in CI; never run against the main database | No — would be exercised on the copy in S2 |
| 3. Migration on a copy, full security suite on it | Restore of the sealed main V1 archive into the copy executed 2026-12-16 (G1), migration V2–V10 executed on that copy the same day (G2: nine applied, ten Flyway rows, main unchanged), and the bounded security and qualification suite executed on that same copy the same day (G3: L04/L05/L06/L07/L08, lifecycle/reset/sessions, retention/integrity, host checks green, final verify green); the copy is the empty V1 skeleton, so this is local copy qualification only, not main, real-volume or production qualification | G1–G3 executed on the copy; main stays V1, real-volume and signed approval remain absent |
| 4. Timed rollback plan | Plan version 1 documented in S4 on 2026-12-16 (scope, authority, six steps, data-loss window, skeleton timings); no rollback executed, so no timed rollback record or real-volume timing exists | G4 documentation plan prepared; precondition still unmet; no execution |
| 5. Signed approval | Absent | Out of scope — separate owner decision after 1–4 |

## 6. Pass criteria and stop conditions (for a future run)

A restore stage passes on `COPY_REHEARSAL_RESTORE_OK`, archive and manifest
hashes equal, `match.catalog` and `match.flyway` true, main fingerprint
unchanged, cleanup complete. A migration stage passes on first `MIGRATION_OK
count=9`, repeat `MIGRATION_OK count=0`, Flyway validate green, ten history
rows. The rehearsal passes only when every stage above is green and the
evidence files are written.

Stop immediately on: any main-database difference; a catalog/Flyway mismatch
after restore; an unexpected migration count; a cleanup failure leaving the
copy behind; a protected-container change or memory-guard failure; any
evidence file containing secret material; any request to continue without a
separate explicit go.

## 7. Result record (fill only during an authorized run)

### G1 — restore (executed 2026-12-16)

| Field | Value |
|---|---|
| Owner go references (one per stage) | G1 restore go 2026-12-16 (restore only; no migrate/drop/forced container) |
| Commit and JAR SHA-256 | Commit `3e5f710` (tool at HEAD before the run); no JAR used by G1 (container `pg_restore` only) |
| Start / end (UTC), hostname, OS build | Evidence written 2026-12-16T10:38:52.552Z; total 2 674 ms; hostname/OS build not recorded by the tool |
| Archive name, bytes, archive SHA-256, manifest SHA-256 | `authority_pro-v1-20261207T081726Z-71952d6d.dump.apb`, 16 273 bytes, `b08638625fcbce3e79f2ef539ef3037df20ef190b24a53484941ed4cb6dca636`; manifest dump SHA-256 `1ff7e8269f3366b1fc001a16895b333018019ee74a55c308c83668fc54a4d2f0` |
| Restore result, durations (restore ms), `match.catalog` / `match.flyway` | PASS; restore 312 ms (total 2 674 ms); `match.catalog=true` (18 entries, SHA-256 `b78ef770…`), `match.flyway=true` (one V1 row), audit null |
| Migration result: first count, repeat count, Flyway validate | NOT RUN — G2 awaits its own go |
| Copy marker and run UUID | `copy-rehearsal-7b1ab481-e978-4076-9366-fd734f8255cd` / `7b1ab481-e978-4076-9366-fd734f8255cd` |
| Suite options chosen (A/B) and per-suite results | Option A chosen 2026-12-16 — copy mode code delivered, suites NOT RUN (await per-suite go) |
| Rollback plan version and measured durations | NOT STARTED — G4 |
| Main fingerprint before/after, `environment:verify` | Main before and after identical: `b78ef7702dbacb57e1ec80d61fc20d98b86be5554cf511cc2fa099c57de1af41`, 18 entries, `1|1|V1__tenancy_foundation.sql|true`; re-checked independently after the stage; `environment:verify` green 2026-12-16T10:43:55.097Z, three protected containers unchanged |
| Cleanup: copy dropped, container state, evidence list | Copy retained (`databaseRetained=true`) at V1 for G2 with owner `authority_pro_owner`, connection limit 8, connect granted to migrator/runtime only, `public` schema owner `authority_pro_owner`; container already running before the run (`startedByTool=false`), untouched; evidence `tmp/copy-rehearsal/7b1ab481-e978-4076-9366-fd734f8255cd.json` (no secret field) |
| Findings and limits | Passphrase entered masked by the owner (non-TTY refused by design); restore of a 16 273-byte empty V1 skeleton, not representative of real volume; local test scope, not off-host, no RPO/RTO or provenance acceptance; G1 changes nothing in ADR-0015 §7 preconditions 2–5 |

### G2 — migrate (executed 2026-12-16)

| Field | Value |
|---|---|
| Owner go references (one per stage) | G2 migrate go 2026-12-16 (migrate only on the fixed copy; no drop, no forced container) |
| Commit and JAR SHA-256 | Commit `d270734` (tool unchanged since `3e5f710`); packaged JAR `25ad22ed8d80a5fab280bc123d4a2b88274cd6e353b7e234d86a2fe6358e03ba` matching `backend/target/packaged-artifact.sha256`; pinned Temurin 21.0.13+9 |
| Start / end (UTC), hostname, OS build | Evidence written 2026-12-16T10:58:48.940Z; migrate 5 336 ms, total 7 398 ms; hostname/OS build not recorded by the tool |
| Archive name, bytes, archive SHA-256, manifest SHA-256 | Same sealed archive as G1 (not re-opened; passphrase not requested) |
| Restore result, durations (restore ms), `match.catalog` / `match.flyway` | Not re-run; copy marker and passed restore evidence required and verified by the tool before spawning the JAR |
| Migration result: first count, repeat count, Flyway validate | First count 9 (`COPY_REHEARSAL_MIGRATE_OK count=9 history=10`), history before 1 → after 10; repeat count 0 and a separate Flyway validate not run (the guarded tool refuses a repeat on 10 rows; owner go covered one migrate); independent read-only check: ten successful rows V1–V10, 54 catalog entries (SHA-256 `3ae03cf7aa017b6c6be287ac8a3587f8f48252aa212c8f9a72163e84b61c8a61`), `public` schema owner `authority_pro_owner` |
| Copy marker and run UUID | `copy-rehearsal-7b1ab481-e978-4076-9366-fd734f8255cd` / `ee7f4b67-5c67-4b05-b1d8-d7cc5995a096` |
| Suite options chosen (A/B) and per-suite results | Option A chosen 2026-12-16 — copy mode code delivered, suites NOT RUN (await per-suite go) |
| Rollback plan version and measured durations | NOT STARTED — G4 |
| Main fingerprint before/after, `environment:verify` | Main before and after identical: `b78ef7702dbacb57e1ec80d61fc20d98b86be5554cf511cc2fa099c57de1af41`, 18 entries, `1|1|V1__tenancy_foundation.sql|true` (`mainUnchanged=true`); re-checked independently after the run; `environment:verify` green 2026-12-16T10:59:21.927Z, three protected containers unchanged |
| Cleanup: copy dropped, container state, evidence list | Copy retained at V10 for G3 (owner `authority_pro_owner`, marker unchanged, connection limit 8); container already running before the run (`startedByTool=false`), untouched; evidence `tmp/copy-rehearsal/ee7f4b67-5c67-4b05-b1d8-d7cc5995a096.json` (no secret field) |
| Findings and limits | Migration of a 16 273-byte empty V1 skeleton (V2–V10 DDL on empty technical tables), not representative of real volume; local test scope, not a main migration, not off-host, no RPO/RTO or provenance acceptance; G2 changes nothing in ADR-0015 §7 preconditions 2, 4 and 5 |

### G3 — full security and qualification suite (executed 2026-12-16)

| Field | Value |
|---|---|
| Owner go references (one per stage) | G3 go 2026-12-16: execute G3 only on the fixed copy `authority_pro_copy_rehearsal`, suite by suite, without drop or forced container; the same message delegated the following documentation/CI steps with recommended decisions. No drop, rollback or G4 execution was authorized |
| Commit and JAR SHA-256 | Copy mode `4fd23cb`; copy-only corrections committed before L08 at `7829c1b` (L05 copy-aware catalogue and L07 `COPY_GUARD_RESET`); packaged JAR `ebef8d7b4fb7f24eb58c0a5f305582cf45f944b3a8418d433d915d9d92ff102e` matching `backend/target/packaged-artifact.sha256`; pinned Temurin 21.0.13+9 |
| Start / end (UTC), hostname, OS build | Baseline `environment:verify` `2026-12-16T12:42:57.325Z`; final `environment:verify` `2026-12-16T13:24:40.852Z`; hostname/OS build not recorded by the tools |
| Archive name, bytes, archive SHA-256, manifest SHA-256 | Same sealed archive as G1/G2 (copy already restored and at V10; passphrase not requested) |
| Restore result, durations (restore ms), `match.catalog` / `match.flyway` | Not re-run in G3; the copy-target helper required the passed G1 restore and G2 migrate evidence plus the live marker before every suite |
| Migration result: first count, repeat count, Flyway validate | Not re-run in G3; each qualifier and L07 prepare ran `migrate-local` on the copy with 0 new migrations and ten successful Flyway rows |
| Per-suite results on the copy | L04 `L04_AUDIT_QUALIFICATION_OK checks=36 database=authority_pro_copy_rehearsal` (`tmp/l04-audit/run-792c67e9-3d77-4e3f-9529-2bbfc851970a.json`); L05 `checks=47` (`tmp/l05-identity/run-07d1bfaa-1bd8-41ee-b914-eccb4c41ad08.json`); L06 `checks=19` (`tmp/l06-inventory/run-d806384c-4796-44c7-a9d1-14d9a3ec20c1.json`); L07 prepare `state=reusable marker=copy-rehearsal-7b1ab481-e978-4076-9366-fd734f8255cd migrations=0` (`tmp/l07-ui/run-3279bf1c-b45c-4355-8171-2689ec1a7170.json`), run `journeys=11 database=authority_pro_copy_rehearsal` (`tmp/l07-ui/journey-c468c704-502b-4b50-9e48-9bbc2accef14.json`), verify `L07_UI_VERIFY_OK` marker unchanged; L07 sessions revoked through guarded `operator-sessions.mjs --execute` (3 + 1 + 1 sessions, `tmp/sessions-revoke/run-2281800c-7914-492a-9dab-e58f4ae362cb.json`, `run-4f53004d-f4ef-4dea-ad3a-f60121991aed.json`, `run-feeff418-9d1e-4755-a55b-9e203f5e67af.json`) so L08 started from a quiet target; L08 HTTP `L08_HTTP_CHECKS_COMPLETED acceptance=false`, 252 checks PASS, 0 FAIL, global items NOT RUN as full protocol items, item 11 ABSENT, cleanup PASS (`databaseRetained=true`, owned backend stopped, port free, 7 seeded accounts disabled, 6 sessions expired), evidence `tmp/l08-integrated/http-870825dc-29aa-4cde-8d0b-466afb753c4c`; lifecycle enable then disable on `l08-870825dc-0` (`tmp/identity-lifecycle/run-0d1cc973-f89e-44df-847f-2ad3e5270177.json`, `run-63bdad28-b720-45e9-b6f5-f29b31dcd2bf.json`); password reset on `l08-870825dc-1` (`tmp/password-reset/run-c4dd6121-6bb5-48d5-ab6b-7d59d2f342b3.json`); audit retention `days=90 tenants=10 orphans=0 deleted=0/0/0` (`tmp/audit-retention/run-7aa57397-8e70-411f-8db5-47633f8421b0.json`); audit integrity anchor and verify MATCH, 16 rows, digest `61e08baedf5dd922b8b1e08324d73814cecc4e31dbf765dc885797527edb44f9` (`tmp/audit-integrity/run-b147555c-16bd-4c1f-b0c6-37e2deda3ed2.json`, `run-43a6bff8-3e92-4c2a-88d4-9fce8d679526.json`) |
| Copy marker and run UUID | Marker unchanged `copy-rehearsal-7b1ab481-e978-4076-9366-fd734f8255cd`; per-suite evidence IDs above |
| Host-only checks | `npm test` 337 passing, 0 failing; frontend `npm run test:coverage` exit 0; `npm run check:backend` BUILD SUCCESS with 283 unit/architecture/contract and 8 packaged tests, JaCoCo gate and Spotless clean; `npm run check:docs` 0 errors, 121 documents, 1607 links, 12 diagrams |
| Suite options chosen (A/B) and per-suite results | Option A executed on the copy only; no suite ran against main or another database, no drop, no container start/stop was executed by G3 (owned backends were started and stopped by their tools) |
| Rollback plan version and measured durations | G4 plan version 1 prepared after G3 as documentation only in S4 (skeleton timings); no rollback executed, no timed rollback record exists |
| Main fingerprint before/after, `environment:verify` | Main stays at V1: canonical fingerprint `b78ef7702dbacb57e1ec80d61fc20d98b86be5554cf511cc2fa099c57de1af41`, 18 entries, `1|1|V1__tenancy_foundation.sql|true`, read-only re-check after G3 identical; final `environment:verify` green `2026-12-16T13:24:40.852Z`, three protected containers observed unchanged, no concurrent change |
| Cleanup: copy dropped, container state, evidence list | Copy retained at V10 with marker intact (no drop); dedicated container untouched; L08-owned backend stopped and `portFree=true` per its cleanup record; evidence files listed in the per-suite row, all under ignored `tmp/` and without secret fields |
| Findings and limits | (1) L05 copy catalogue needed the V10-aware six-permission assertion; (2) L07 copy prepare needed `COPY_GUARD_RESET` to clear the L05 provisioning singleton—both fixed copy-only at `7829c1b`; (3) L07 leaves active sessions, revoked with the guarded copy tool before L08; (4) L08 `acceptance=false`, items remain NOT RUN as full protocol items, item 11 ABSENT; (5) copy is the empty V1 skeleton with replay fixtures, not real volume; (6) G3 changes nothing for main qualification, production, RPO/RTO or signed approval |

## 8. What this document does not authorize

Any execution, restore, migration, database or container command, backup,
passphrase entry, key action, code or guard change, test change, CI change or
deployment. It does not reopen X-01 or ADR-0015, does not change the main
database (stays V1), does not relaunch H09 (D1 option B), does not activate
Standard/PITR (D3 option A), does not claim real-volume or RPO/RTO acceptance
(D2 option A, ADR-0016), and does not satisfy precondition 3 or 4 by itself.
The G3 execution of 2026-12-16 was authorized by its own explicit owner go and
covers only the fixed copy. This document authorizes no drop, rollback, G4
execution, main-database command, container lifecycle change or reopening;
each still needs its own explicit owner go.

## Related

- [Closure decision brief](../CLOSURE-DECISION-BRIEF.md)
- [Current state](../CURRENT-STATE.md)
- [X-01 revisit brief](../X-01-REVISIT-BRIEF.md)
- [ADR-0015 — Main database level](../../adr/ADR-0015-main-database-level.md)
- [ADR-0016 — Backup and recovery targets](../../adr/ADR-0016-backup-recovery-targets.md)
- [Database ownership and migration map](../phase-2/03-DB-OWNERSHIP-AND-MIGRATION-MAP.md)
- [Backup and restore runbook](00-BACKUP-RESTORE-RUNBOOK.md)
- [Off-site drill plan](01-OFFSITE-DRILL-PLAN.md)
- [H09 main/off-site recovery dossier](02-H09-MAIN-OFFSITE-RECOVERY-DOSSIER.md)
- [Implementation evidence matrix](../IMPLEMENTATION-EVIDENCE-MATRIX.md)
