# H09 decision dossier — main/off-host recovery and RPO/RTO

**Status:** DECIDED 2026-12-12 — option A selected for D1–D6 (§1.1).
**EXECUTION DEFERRED 2026-12-12 by owner decision (§1.2):** no drill was run,
no fresh main backup, off-host copy, machine-B restore or drill-level negative
case exists, and no Lite acceptance or condition-3 claim follows. The gated
commands remain prepared for a later explicit go. No database, container,
backup, destination or key action was performed to produce this dossier;
nothing here authorizes a run by itself.

This dossier prepares the decision the [adapted plan](../FOUNDATION-9.5-ADAPTED-PLAN.md)
records as H09, the last P1 qualification gap. It builds only on existing,
dated evidence and does not convert any target into a verified objective.

## 1. What the owner is asked to decide

| ID | Question | Recommended option |
|---|---|---|
| D1 | How is ADR-0016 condition 3 ("real-volume data") satisfied for the Lite tier? | A: bounded mechanics qualification now; condition 3 stays unmet until real data exists |
| D2 | Which source(s) does the drill measure? | A: main V1 archive only for the bounded drill; add a synthetic timing source only if D1 B is authorized |
| D3 | Which second machine and destination carry the off-host restore? | A: the external medium `D:\AUTHORITY-BACKUPS` plus an isolated VM or second PC |
| D4 | Which provenance mode applies during the drill? | A: owner-held qualification key outside the repository, public key pinned; ephemeral keys only for tooling checks |
| D5 | Are negative key/provenance cases part of the drill? | A: yes — wrong passphrase, unknown/revoked key, missing or tampered signature, stale archive |
| D6 | What is the acceptance disposition at the end? | A: bounded Lite qualification recorded; Standard/PITR and real-volume acceptance stay open |

### 1.1 Decision record — recorded 2026-12-12

The owner selected **option A for all six decisions**:

- **D1 A** — bounded mechanics qualification now; ADR-0016 condition 3
  (real-volume data) stays **unmet**. No representative synthetic volume is
  provisioned under this plan.
- **D2 A** — the main V1 archive is the only drill source; no synthetic timing
  series is created.
- **D3 A** — `D:\AUTHORITY-BACKUPS` (attached and hash-verified 2026-12-12:
  archive `b0863862…`, manifest `8c7f5e18…`) plus an isolated VM or second PC.
- **D4 A** — one owner-held qualification key **outside the repository**
  (`C:\Users\admin\.authority-keys\h09-drill.pem`, mode 600, never printed);
  its public key is pinned in `tools/backup-provenance-keys.json` — done
  2026-12-12, keyId `b47869c4b5032f1a7d8151c71ae29427895e892f9da7bc0135016b8c31e50f0c`,
  algorithm ed25519 — and committed **before** the drill so machine B clones a
  commit that can verify. Sign and verify were exercised on an outside-repo copy
  of the reference pair; an altered manifest was refused
  (`PROVENANCE_REFUSED MANIFEST_NON_CANONICAL`). No ephemeral key is used for the
  drill.
- **D5 A** — negative cases are part of the drill.
- **D6 A** — a bounded Lite mechanics qualification is recorded at the end;
  Standard/PITR, real-volume acceptance, production and rollback detection stay
  open.

Consequences to preserve: no full Lite acceptance and no condition-3 claim; the
pinned drill key authenticates only pairs signed with it; a malformed, unknown
or revoked key still fails closed; the pinned registry must not be read as a
production key decision.

### 1.2 Deferral record — 2026-12-12

The owner deferred H09 execution. The machine-B readiness re-check of
2026-12-12 ([off-site drill plan](01-OFFSITE-DRILL-PLAN.md#91-readiness-check--2026-12-11-read-only-no-execution))
found no ready second machine; the attached medium and the owner-held drill key
are prepared but unused. No fresh main backup, drill-grade signature, off-host
copy, machine-B restore, drill-level negative case or evidence was produced. H09
remains **open**; the bounded Lite mechanics qualification is **not** recorded;
ADR-0016 condition 3 stays unmet; Standard/PITR, real-volume acceptance and
production remain open. A later execution needs a new explicit owner go and a
ready machine B.

Tooling-only checks were performed without touching a real pair: the drill key
signed and verified a copy of the reference pair, and the refusal paths
`SIGNATURE_MISSING`, `MANIFEST_NON_CANONICAL`, `KEY_UNKNOWN` and `KEY_REVOKED`
were exercised on copies. These are tooling checks, not drill evidence, and no
database, container, destination or archive was involved.

## 2. Evidence base (existing, dated)

- [ADR-0016](../../adr/ADR-0016-backup-recovery-targets.md): Lite 24 h RPO /
  4 h RTO and Standard 15 min / 1 h (WAL/PITR conditional). Targets decided,
  none verified; condition 3 requires an off-host copy **and real-volume data**.
- [ADR-0015](../../adr/ADR-0015-main-database-level.md): the main database is at
  V1 and is not migrated by recovery work.
- Main V1 archive created 2026-12-07 (16 273 bytes, local restore 232 ms); a
  hash-equal copy on `D:\AUTHORITY-BACKUPS` restored five times from that medium
  (312, 223, 252, 333, 393 ms), the last using only the sealed escrow envelope.
- [ADR-0028](../../adr/ADR-0028-backup-passphrase-escrow.md): offline-vault
  escrow approved; first recovery test passed 2026-12-07; next test due
  ~2027-06 or on custodian change.
- [ADR-0027](../../adr/ADR-0027-authenticated-backup-manifest-provenance.md):
  detached-signature provenance (option A) approved; sign/verify and refusal
  paths unit-tested with ephemeral keys; no production key, real signature,
  destination or backup execution; the pinned key list is empty and real
  verification fails closed.
- [H08 protocol](../phase-3/04-H08-AUDIT-SNAPSHOT-PROTOCOL.md) executed
  2026-12-12: snapshot-shared dump, audit block and restore comparison proven
  end to end **on the disposable demo volume only**; not acceptance evidence.
- [Runbook](00-BACKUP-RESTORE-RUNBOOK.md): failure model, manual 24 h cadence,
  30-archive retention per series, procedures A/B; no scheduler until a
  host-loss drill passes.
- [Off-site drill plan](01-OFFSITE-DRILL-PLAN.md): destination contract (§2),
  demo source rules (§3), timing record (§5), host-loss protocol and machine-B
  handoff (§9), readiness re-check 2026-12-11 (§9.1).

## 3. Current limits (exhaustive)

- No host-loss rehearsal on a second machine; the off-site copy was only
  restored on the source host.
- The data restored so far is the V1 skeleton (main) or a synthetic demo
  (V10 disposable); neither is real operational volume.
- The external JSON manifest is unauthenticated in practice until a key is
  custodied and pinned; local SHA-256 equality does not prove origin or date.
- Rollback to an older validly signed pair is outside ADR-0027 option A.
- The main backup passphrase requires the masked interactive prompt; automation
  cannot supply it.
- No scheduler, no PITR/WAL, no tenant-selective restore, no timed caps beyond
  the measured durations.
- A recorded RPO miss (archive older than 24 h at verify start) is a finding,
  not a retry-into-green.

## 4. Options

### D1 — Real-volume condition

- **A (recommended).** Qualify the mechanics now (main archive, off-host copy,
  machine-B restore, provenance, negatives) and record explicitly that ADR-0016
  condition 3 stays **unmet** until real-volume data exists. No claim of a
  verified Lite target.
- **B.** First create a representative seeded volume (for example 100 000 and
  1 000 000 audit rows, DÉMO-marked synthetic identifiers) through an authorized
  provisioning package, then run the drill on it. Measures representative
  timing but still is not real data; needs a new authorized package.
- **C.** Wait for real operational data. Nothing runs until then.

### D2 — Source scope

- **A (recommended for the bounded drill).** Main V1 only: proves the main path
  and tools, not volume timing.
- **B.** Representative synthetic only: volume timing, no main; requires the
  authorized provisioning package described in D1 B.
- **C.** Both, in separate series: main for the main path, synthetic for timing;
  each archive carries its own `acceptanceEvidence` flag and never validates as
  the other kind. Only available when D1 B is authorized.

### D3 — Second machine and destination

- **A (recommended).** `D:\AUTHORITY-BACKUPS` per the destination contract, plus
  an isolated VM with its own Docker daemon and no shared volumes, or a second
  physical PC.
- **B.** Physical second PC only. Stronger separation, depends on hardware
  availability.
- **C.** A cloud-synced folder is acceptable only if replication to off-host is
  confirmed and its delay measured separately.

### D4 — Provenance mode

- **A (recommended).** One owner-held qualification key file outside the
  repository, matching public key pinned in the guarded tool; signature
  verified before restore. No production key is created by this drill.
- **B.** Ephemeral keys only: proves the tooling, not provenance of the pair.
- **C.** Defer provenance to the hosting decision: the drill records an
  unauthenticated sidecar limitation.

### D5 — Negative cases

- **A (recommended).** Include wrong passphrase, unknown/revoked key, missing
  signature, tampered manifest and an archive older than 24 h (expected
  `withinRpo=false`). All must refuse or report without side effects.
- **B.** Positive path only; negatives stay unit-level.

### D6 — Acceptance disposition

- **A (recommended).** Record a **bounded Lite mechanics qualification** with the
  named limits of §3; Standard/PITR, real-volume acceptance and production
  remain open.
- **B.** Claim full Lite acceptance after the drill. Not supportable while
  condition 3 is unmet (D1 A/B) or the key is ephemeral (D4 B).

## 5. Proposed protocol (stages; templates only)

Every stage is owner-gated. `<COMMIT>` is `git rev-parse HEAD` on both sides;
`<T0>` is the UTC start of stage 1.

**S0 — preflight (source host).** `npm run environment:verify`; confirm the main
database is V1, free memory ≥ 640 MiB, no other backup running, destination
probe passes (write/read/delete), free space ≥ 2× archive, qualification key
path available (D4) and the sealed envelope present. Record container state.

**S1 — fresh main backup (interactive).**

```
npm run backup:run -- --destination "<ABSOLUTE_OFFHOST_DIRECTORY>"
# expect BACKUP_OK archive=... bytes=... retained=... evidence=...
```

Record archive/manifest SHA-256 and creation time. With D4 A, sign the manifest
with the qualification key and verify the signature before any copy. When D2 B
or C is chosen, repeat the synthetic stages with that series' own DÉMO markers
and `acceptanceEvidence: false`.

**S2 — off-host copy.** Copy the pair to the destination contract, re-hash both
files on the medium, detach cleanly. A mismatch stops the drill.

**S3 — machine B (isolated).** Hash-verify both files; `git clone`, checkout
`<COMMIT>`, `npm ci --ignore-scripts`, `npm run environment:prepare` and
`environment:verify` (machine B's own container and DPAPI store), then:

```
npm run backup:verify -- --archive "<absolute path on machine B>"
# expect BACKUP_VERIFY_OK restoreMs=... withinRto=true withinRpo=true
```

Read the passphrase from the sealed envelope only. Machine B must never contact
the source host's Docker daemon, shares or DPAPI store. Record `match.catalog`,
`match.flyway`, `match.audit`, `restoreMs`, archive age and evidence UUID.

**S4 — negative cases (D5 A).** On copies only: wrong passphrase, unknown or
revoked key, missing signature, tampered manifest, stale archive. Each must
produce its refusal or `withinRpo=false` finding without touching a good pair.

**S5 — preservation and teardown.** `environment:verify` on the source host;
main Flyway still 1; machine B container stopped; good pair and manifest kept
untouched on the medium; no secret in any artifact.

**S6 — evidence record.** Fill the table in §7 and link the evidence JSON files.

### 5.1 Exact gated command block (options A)

Owner-side key setup, once, **outside the repository** (Git for Windows ships
openssl):

```powershell
$KeyDir = "C:\Users\<owner>\.authority-keys"
New-Item -ItemType Directory -Force $KeyDir | Out-Null
openssl genpkey -algorithm ed25519 -out "$KeyDir\h09-drill.pem"
openssl pkey -in "$KeyDir\h09-drill.pem" -pubout -outform DER -out "$KeyDir\h09-drill.pub.der"
# keyId = SHA-256 hex of the DER file; publicKey = base64 of the same DER file
```

The pin was added to `tools/backup-provenance-keys.json` and committed on
2026-12-12 (public material only), so machine B clones a commit that can
verify. The entry format:

```json
{ "keyId": "<sha256-hex>", "algorithm": "ed25519", "publicKey": "<base64-der>", "revoked": false }
```

Source host, under one explicit go (masked passphrase prompts; never automated):

```powershell
git rev-parse HEAD                 # record; must include the pinned-key commit
npm run environment:verify
npm run backup:run -- --destination "D:\AUTHORITY-BACKUPS\h09-2026-12"
# expect BACKUP_OK archive=... bytes=... retained=... evidence=...
Get-ChildItem "D:\AUTHORITY-BACKUPS\h09-2026-12\*.dump.apb" | Get-FileHash -Algorithm SHA256
npm run backup:provenance -- sign --archive "D:\AUTHORITY-BACKUPS\h09-2026-12\authority_pro-v1-<stamp>-<hash>.dump.apb" --private-key "$KeyDir\h09-drill.pem"
npm run backup:provenance -- verify --archive "D:\AUTHORITY-BACKUPS\h09-2026-12\authority_pro-v1-<stamp>-<hash>.dump.apb"
# sign writes <archive>.json.sig beside the manifest; the three files travel together
```

Machine B (isolated; its own Docker daemon and DPAPI store; passphrase from the
sealed envelope only):

```powershell
git clone https://github.com/ogive98/authority-pro.git
Set-Location authority-pro
git checkout <DRILL_COMMIT>
npm ci --ignore-scripts
npm run environment:prepare
npm run environment:verify
npm run backup:provenance -- verify --archive "D:\AUTHORITY-BACKUPS\h09-2026-12\authority_pro-v1-<stamp>-<hash>.dump.apb"
npm run backup:verify -- --archive "D:\AUTHORITY-BACKUPS\h09-2026-12\authority_pro-v1-<stamp>-<hash>.dump.apb"
# expect BACKUP_VERIFY_OK restoreMs=... withinRto=true withinRpo=true
```

Negative cases (D5 A) run on **copies** in a scratch folder, never on the good
pair: tampered manifest byte, missing `.sig`, unknown/revoked key, wrong
passphrase, and a verify started on an archive older than 24 h (recorded as
`withinRpo=false`). Each must refuse or report without touching the good files.

Limits of this block: main backups accept only the masked interactive prompt;
free memory ≥ 640 MiB; destination capacity ≥ 2× the archive; no other backup
command running; never restore over `authority_pro` and never migrate it; any
unexpected refusal or exit code stops the drill and preserves evidence.

## 6. Pass criteria and stop conditions

Bounded qualification passes only if all hold: S1 `BACKUP_OK`; S2 hashes equal
on the medium; S3 `BACKUP_VERIFY_OK` with `match.catalog/flyway/audit` true and
`withinRpo`/`withinRto` true; S4 every negative refused or recorded as a finding;
S5 preservation green; signature verified before restore when D4 A.

Stop conditions: destination contract failure; memory guard; main not at V1; a
container from an unexpected image; passphrase unavailable or rejected; any
unexpected refusal or fingerprint mismatch; `withinRpo=false` at start (record
as a finding, do not retry into green); any secret in an artifact. Preserve
evidence and inspect per runbook §6/§9; never delete a target or pair blindly.

## 7. Result record (fill only during the drill)

| Field | Value |
|---|---|
| Decision IDs and options chosen (D1–D6) | |
| Hostname / OS build (source and machine B) | |
| Commit (both sides) | |
| Start / end (UTC) | |
| Main archive name and SHA-256 | |
| Manifest SHA-256 and signature result | |
| `restoreMs` / `match.catalog` / `match.flyway` / `match.audit` | |
| Archive age at verify / `withinRpo` / `withinRto` | |
| Negative-case results | |
| Preservation (Flyway 1/1, environment:verify) | |
| Evidence UUIDs | |
| Findings and recorded RPO miss (if any) | |

## 8. What this dossier does not authorize

Main or production migration; WAL/PITR design or hosting; a production signing
key, escrow rotation or key custody execution beyond the drill key; scheduled
backup automation; off-host or host-loss execution; acceptance of ADR-0016
condition 3 without the owner's D1 decision; any claim that the external
manifest is authenticated outside the pinned-key scope.

## Dated note — 2026-12-23

The owner-gated machine-B runner kit is committed: `tools/h09-machine-b.ps1`
and `tools/h09-machine-b.cmd` (double-click wrapper). The script guards on a
typed `MACHINE-B` confirmation, refuses piped stdin and non-local Docker
daemons, clones the repository at the drill commit into a separate work
directory, runs `environment:prepare`/`verify`, verifies manifest provenance
and archive verification through the existing npm tools, and offers the
copy-only negative cases. It never creates, reads, stores or prints a
passphrase or private key. It has never been executed: the H09 drill stays
deferred under D1 option B (2026-12-16), no host-loss or machine-B evidence
exists and ADR-0016 condition 3 remains unmet.

## Related

- [Backup and restore runbook](00-BACKUP-RESTORE-RUNBOOK.md)
- [Off-site drill plan](01-OFFSITE-DRILL-PLAN.md)
- [ADR-0016 — Backup and recovery targets](../../adr/ADR-0016-backup-recovery-targets.md)
- [ADR-0027 — Authenticated manifest provenance](../../adr/ADR-0027-authenticated-backup-manifest-provenance.md)
- [ADR-0028 — Passphrase escrow](../../adr/ADR-0028-backup-passphrase-escrow.md)
- [Current state](../CURRENT-STATE.md)
- [Implementation evidence matrix](../IMPLEMENTATION-EVIDENCE-MATRIX.md)
