# H08 — Audit snapshot and dump verification protocol

**Status:** PREPARED / NOT EXECUTED — 2026-12-11. Tooling is committed and
unit-tested; no database, container, dump or restore was run under this protocol.
Execution requires one explicit owner go naming the exact command below, on the
disposable database only. The main database is never contacted.

This protocol closes the gap recorded in
[ADR-0024](../../adr/ADR-0024-audit-tamper-evidence.md#implementation-qualification--2026-12-04):
"no real snapshot import, concurrent-write dump or corrected anchor/restore round
trip has run" as one integrated sequence. Earlier runs prove the pieces separately
(2026-12-07 anchor/verify and demo restore); this protocol proves them **together
under one exported snapshot**.

## 1. Claim and limits

The run must demonstrate, on `authority_pro_l07_ui_test`:

- Canonical serialization `jsonb-array-v1` recomputes identically before and after
  a restore.
- Audit reads, fingerprints and `pg_dump --snapshot` share one exported
  repeatable-read snapshot; commits landing while the dump runs do not leak into
  the restored digest.
- A version-3 demo manifest carries the audit digest and the restore comparison
  (`match.audit`) is true.
- Interrupting the dump leaves no usable archive pair; a clean rerun succeeds.
- Malformed, mismatched, future-window and main-database inputs are refused before
  any write.

It does **not** prove: authenticity (the digest is unkeyed and both rows and
external copies can be rewritten together), main-database scope, H02 provenance,
off-site recovery or H09 RPO/RTO. Those keep their own decisions.

## 2. Targets and preconditions

- Source: `authority_pro_l07_ui_test` (disposable, V1–V10); container
  `authority-pro-postgres`; runtime port 5434.
- Restore target `authority_pro_restore_drill` must not exist before the run; the
  verify tool refuses an existing database and never drops one it did not create.
- Destination: an absolute directory outside the repository, with free space at
  least twice the archive. The demo passphrase comes from the owner in the
  executing shell and is never printed, committed or copied into evidence.
- Preservation baseline: `npm run environment:verify` before and after; the main
  database stays at V1 (Flyway row count 1).

## 3. Rounds

Record the exact `git rev-parse HEAD` once; every round uses that revision.
`<T0>` is a closed millisecond UTC instant taken when round 1 starts.

**R0 — preflight.** `npm run environment:verify`. Confirm the source exists, the
restore target is absent and the main catalogue is unchanged.

**R1 — anchor.** The window starts at the same epoch the manifest uses.

```powershell
$env:AUTHORITY_PRO_AUDIT_INTEGRITY = 'execute'
npm run audit:integrity -- anchor --database authority_pro_l07_ui_test `
  --window-start 1970-01-01T00:00:00.000Z --window-end <T0> --execute
npm run audit:integrity -- verify --database authority_pro_l07_ui_test `
  --window-start 1970-01-01T00:00:00.000Z --window-end <T0> `
  --anchor tmp/audit-integrity/run-<anchorRun>.json
```

Expected: `AUDIT_INTEGRITY_ANCHORED rows=N digest=…`, then
`AUDIT_INTEGRITY_MATCH`. Record the anchor run ID, digest, row count and evidence
path.

**R2 — concurrent commits during the dump.** The guarded writer inserts 300 inert
`qualification.h08.writer` control-plane rows in ten batches spaced 200 ms apart
(about 1.8 s), so commits land while the dump reads its snapshot.

```powershell
$env:AUTHORITY_PRO_H08_WRITER = 'execute'
# terminal A, start first
npm run h08:writer -- write --database authority_pro_l07_ui_test --count 300 --execute
# terminal B, within about half a second
$env:AUTHORITY_PRO_DEMO_PASSPHRASE = '<owner-supplied>'
npm run backup:demo -- --destination <absolute-directory-outside-repository>
# after both finish
npm run backup:verify -- --archive <absolute-.apb-path>
```

Expected: `H08_WRITER_OK … rows=300`; `BACKUP_DEMO_OK`; then
`BACKUP_VERIFY_DEMO_OK restoreMs=… withinRpo=… acceptance=false`, with the evidence
JSON showing `match.catalog`, `match.flyway` and `match.audit` all true and the
restored audit digest and row count equal to the manifest's `audit` block. Record
the archive and manifest SHA-256, `restoreMs` and evidence paths.

**R3 — detection inside the anchor window.** Insert one backdated inert row inside
the R1 window, then recompute the same window against the same anchor.

```powershell
npm run h08:writer -- write --database authority_pro_l07_ui_test --count 1 `
  --at 2026-12-07T00:00:00.000Z --execute
npm run audit:integrity -- verify --database authority_pro_l07_ui_test `
  --window-start 1970-01-01T00:00:00.000Z --window-end <T0> `
  --anchor tmp/audit-integrity/run-<anchorRun>.json
```

Expected: `AUDIT_INTEGRITY_DRIFT` with exit code 2. This drift is **expected** — it
proves the digest reacts to a row inside the window — and is recorded as a finding,
not a failure.

**R4 — dump interruption.** Start a second `backup:demo` to the same destination.
While `pg_dump` is reading the source, terminate only that process:

```powershell
docker exec authority-pro-postgres pgrep -f 'pg_dump.*authority_pro_l07_ui_test'
docker exec authority-pro-postgres kill -TERM <pid>
```

Expected: the tool fails with a bounded error; no new complete `.apb` + manifest
pair is retained (a `.partial` may remain and must be ignored by retention). Then
rerun `backup:demo` cleanly and confirm a valid pair with `backup:verify`.

**R5 — refusal matrix (no side effects).** Each command must exit 2 with its token
and write nothing:

- future window: `audit:integrity anchor … --window-end <T0+1h> --execute`;
- malformed anchor file: `audit:integrity verify … --anchor <non-JSON file>`;
- database mismatch: `audit:integrity verify --database authority_pro_l04_audit_test … --anchor <R1 file>`;
- main database: `audit:integrity anchor --database authority_pro …`;
- writer without activation: `h08:writer write --database authority_pro_l07_ui_test --execute` with the env guard unset;
- writer on main: `h08:writer write --database authority_pro …`.

**R6 — preservation and evidence.** `npm run environment:verify`; confirm main
Flyway stays at 1, the restore target is dropped by the verify tool, and the
container state matches the starting state. Record: revision, `<T0>`, anchor
evidence, both writer evidence files, create/verify/failure backup evidence,
preservation check, and every token or exit code observed.

Cleanup policy: the inert `qualification.h08.writer` rows stay in the disposable
database like other qualification fixtures; no audit rows are deleted by this
protocol. Archives stay under the destination's retention rule.

## 4. Pass criteria

All of the following, in one run at one revision:

1. R1 `MATCH` with an activated anchor record tied to its evidence.
2. R2 `BACKUP_VERIFY_DEMO_OK` with `match.catalog`, `match.flyway`, `match.audit`
   true, restored digest equal to the manifest's, and 300 writer rows committed
   during the dump window.
3. R3 `DRIFT` (exit 2) after the backdated row, recorded as expected detection.
4. R4 no usable pair after interruption; clean rerun verifies.
5. R5 all six refusals with exit 2 and no write.
6. R6 preservation green, main at V1, restore target absent, no secret in any
   artifact.

Any other outcome stops the run: preserve evidence, do not retry into green, and
treat it as a finding.

## 5. Stop conditions

Unexpected refusal or exit code; digest mismatch; a write outside
`qualification.h08.writer`; main or another project database contacted; restore
target already present; container or memory precondition failing; owner go absent.
Stop before further rounds; never delete or rewrite audit evidence to continue.

## 6. What this protocol does not authorize

Main or production migration, backup signing keys, off-site or host-loss recovery,
CI changes, retention activation (U-04) or any claim that external manifests are
authenticated.

## Related

- [ADR-0024 — audit tamper evidence](../../adr/ADR-0024-audit-tamper-evidence.md)
- [Audit engine](../../04-PLATFORM-ENGINES/AUDIT-ENGINE.md)
- [Backup and restore runbook](../phase-8/00-BACKUP-RESTORE-RUNBOOK.md)
- [L08 activation protocol](02-L08-ACTIVATION-PROTOCOL.md)
- [Current state](../CURRENT-STATE.md)
