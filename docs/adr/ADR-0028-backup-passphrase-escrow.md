# ADR-0028 — Backup passphrase escrow and recovery custody

**Decision status:** APPROVED 2026-12-07 — offline-vault escrow selected by the owner.  
**Capability status:** DECIDED AND FIRST RECOVERY-TESTED 2026-12-07 — the sealed
off-site envelope reproduced the passphrase and the off-site archive restored in
393 ms (`tmp/backup-run/ade0ac6f`, ignored). The guarded tools and their behavior
are unchanged by this decision; the six-month retest cadence continues.  
**Proposal date:** 2026-12-07.  
**Proposal owner:** Recovery tooling maintainer and security owner.  
**Decision authority:** Project owner (N0 foundation security).  
**Governance level:** N0.  
**Source principles:** [Backup and restore runbook §4](../15-FOUNDATION-9.5/phase-8/00-BACKUP-RESTORE-RUNBOOK.md#4-key-management);
[ADR-0016](ADR-0016-backup-recovery-targets.md);
[ADR-0027](ADR-0027-authenticated-backup-manifest-provenance.md).  
**Related evidence:** first sealed main archive and the verified off-site copy of
2026-12-07 (`tmp/backup-run/0dbf990b`, `466fb910`, `5607661c`, `9fe6f12e`,
`f9862dd5`, `a48e215c`, `ade0ac6f`, ignored); the passphrase policy in
[`tools/backup-run.mjs`](../../tools/backup-run.mjs).

## 1. Context and problem

The backup passphrase is entered masked at each run, never stored, never printed
and never written to evidence. It seals AES-256-GCM archives, so losing it makes
every archive unreadable: there is no recovery path by design. The main V1
archive and its hash-equal external-drive copy currently exist and were restored
twice, but the only copy of the passphrase is the owner's everyday
password-manager entry — a single point of failure. The runbook requires key
escrow before any ADR-0016 acceptance is claimed, and no escrow exists today.

## 2. Scope and non-scope

In scope: custody of the existing backup passphrase, the recovery test cadence,
its non-secret evidence and the duties of a possible custodian.

Out of scope: passphrase rotation (which would require re-sealing every archive),
vendor selection, Shamir splitting, cloud KMS, destination or off-host selection,
any change to the guarded tools, and any main-database access. This ADR records a
procedural decision; it implements nothing.

## 3. Options and trade-offs

### Option A — Offline vault (SELECTED)

Keep the passphrase in the owner's password manager and one sealed,
tamper-evident copy held off-site (bank safe or trusted custodian). Recovery
tests reproduce the passphrase from the sealed copy alone.

Benefits: simple, no vendor dependency beyond the existing password manager,
physically isolated from the archives, testable. Limits: a theft or forced
opening of the sealed copy exposes every archive; the custodian route adds a
person to the trust boundary.

### Option B — Shamir 2-of-3 split

Split the passphrase into three shares (any two reconstruct it): one held by the
owner, one in a vault, one with a third party. Stronger against the loss of one
site, but requires reconstruction tooling, ceremony and share custody, none of
which exists.

### Option C — Two independent password managers

Store the passphrase in two different vendors' managers plus an emergency
contact. Convenient, but depends on two cloud services and on their recovery
policies, and both copies sit behind the same kind of online attack surface.

### Option D — Accept the risk without escrow

Contrary to runbook §4 and to ADR-0016 acceptance; not selected.

## 4. Decision and constraints

Option A is approved. The owner keeps the primary copy in the password manager
and prepares one sealed off-site copy. Constraints:

1. The passphrase never enters the repository, logs, evidence files, command
   output or chat. This decision adds no code and changes no tool behavior.
2. The primary copy is the existing password-manager entry, labelled as the
   AUTHORITY backup passphrase. The secondary copy is a sealed, tamper-evident
   envelope held off-site, either in a bank safe or with a trusted custodian.
3. The envelope carries a plain note stating that it holds a recovery secret for
   AUTHORITY backups and to whom it must be returned. The custodian, location
   and seal date are recorded in the owner's non-secret notes; the repository
   records only that the mechanism is decided and when a recovery test passed.
4. Recovery test every six months and after any custodian change: open the
   envelope, reproduce the passphrase from the sealed copy only (without the
   everyday store), run
   `npm run backup:verify -- --archive "D:\AUTHORITY-BACKUPS\<latest>.dump.apb"`,
   then re-seal with a new envelope. Record date, archive name and result. A
   failed or unreadable test means the escrow is broken and must be
   re-established before any acceptance claim.
5. Exactly one sealed copy. The custodian logs each access; replacements are
   sealed and logged the same day the old envelope is opened.
6. Passphrases stay at least 16 characters per current policy. Rotation is not
   planned: changing the passphrase would leave every existing archive sealed
   under the old one, so a future rotation is a separate decision that must
   include re-sealing all retained archives.

## 5. Security and evidence

Adversary model: an actor who obtains the sealed envelope learns the passphrase
and can decrypt every archive, including future ones. Mitigations are physical
control, a tamper-evident seal and a single copy. Not covered: custodian
collusion or coercion, compromise of the password manager, and loss of the
envelope before a recovery test (which returns the programme to today's
unescrowed state).

The envelope was sealed and stored off-site on 2026-12-07, and the first recovery
test passed the same day: the passphrase was reproduced from the sealed copy only
and `verify` restored the off-site archive in 393 ms
(`tmp/backup-run/ade0ac6f`, ignored). The custodian and location stay in the
owner's non-secret notes; the repository records only that the mechanism is
decided and when the tests passed.

## 6. Residual risk and review

With the envelope sealed and the first recovery test passed, the remaining
exposure is the loss of both the everyday passphrase and the single sealed copy.
The decision is reviewed after each six-month recovery test, on any custodian or
location change, on any passphrase rotation proposal, and whenever ADR-0027 key
custody changes. Option D remains unavailable while ADR-0016 acceptance depends
on escrow.

## 7. Decision record

- **Proposal date:** 2026-12-07.
- **Decision date:** 2026-12-07.
- **Approver:** Project owner (option A selected in the working session).
- **Scope approved:** offline-vault escrow — password-manager primary copy plus a
  single sealed off-site copy — with a six-month recovery test that restores the
  latest off-site archive using only the escrowed passphrase.
- **Owner inputs recorded:** mechanism A; semi-annual recovery test; custodian is
  the owner unless a trusted person or bank safe is appointed; evidence is
  non-secret (date, archive name, result).
- **First recovery test:** PASSED 2026-12-07 — the passphrase was reproduced from
  the sealed off-site copy only and the off-site archive restored in 393 ms
  (`tmp/backup-run/ade0ac6f`). Next test due six months later or after any
  custodian change.
- **Still open before escrow is scheduled:** nothing for setup; the six-month
  retest cadence and any custodian change remain operational duties.
- **Not authorized by this decision:** storing the passphrase or any share in the
  repository or tools, changing backup behavior, rotation, or any deployment.
