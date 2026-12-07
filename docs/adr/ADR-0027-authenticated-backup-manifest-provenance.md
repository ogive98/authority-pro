# ADR-0027 — Authenticated backup-manifest provenance

**Decision status:** APPROVED 2026-12-07 — option A selected by the owner.  
**Capability status:** NOT IMPLEMENTED. No key, signature, destination or backup
execution is authorized by this decision; key custody and the remaining owner inputs
must be recorded before any code.  
**Proposal date:** 2026-12-07.  
**Proposal owner:** Recovery tooling maintainer and security owner.  
**Decision authority:** Project owner (N0 foundation security).  
**Governance level:** N0.  
**Source principles:** [Backup and restore runbook §8.1](../15-FOUNDATION-9.5/phase-8/00-BACKUP-RESTORE-RUNBOOK.md#81-h02-provenance-options--proposed-not-selected);
[ADR-0016](ADR-0016-backup-recovery-targets.md); [ADR-0017](ADR-0017-ci-security-gates.md);
[ADR-0024](ADR-0024-audit-tamper-evidence.md).  
**Related evidence:** R-020 in [Open risks](../15-FOUNDATION-9.5/OPEN-RISKS-AND-UNKNOWNs.md);
`validatedRetentionPlan`, `validateManifest` and `recoveryWindows` in
[`tools/backup-run.mjs`](../../tools/backup-run.mjs) with their focused tests.

## 1. Context and problem

A backup is a sealed AES-GCM archive plus a plaintext v3 sidecar manifest holding the
source label, snapshot time, dump/archive fingerprints and the `audit` block. AES-GCM
authenticates the dump bytes only. The sidecar is unauthenticated: a writer who can
modify the destination can relabel a coherent archive, substitute an older valid pair,
remove the audit block or rewrite the date, and every local SHA-256 still matches.
Matching local hashes therefore cannot establish origin, date or freshness (R-020).

The existing rotation repair validates that an archive and manifest pair is complete
and internally consistent before deleting older pairs. It intentionally does not and
cannot prove provenance. This proposal records the owner decision that is required
before any provenance mechanism is built.

## 2. Scope and non-scope

In scope: how a backup manifest is bound to its origin and date so that a
destination-level writer cannot relabel, substitute, age or strip it undetected.

Out of scope: key generation or custody execution, destination or off-host selection,
cloud providers, backup or restore runs, retention policy, PITR, encryption of dump
bytes, WORM claims, database administrator tamper proofing and any main-database
access. This ADR proposes a decision; it implements nothing.

## 3. Options and trade-offs

### Option A — Detached signature over canonical manifest bytes (RECOMMENDED)

Sign the canonical v3 manifest bytes (source, snapshot time, fingerprints, audit/anchor
block) with Ed25519 or ECDSA P-256. The private key stays outside the backup
destination; the public key is pinned in verifier configuration.

Benefits: offline verification, no database dependency, rejects relabeling,
substitution and forged dates. Limits: requires key custody, rotation and revocation
procedures; a holder of the signing key can still forge a pair.

### Option B — AEAD-authenticated metadata

Encrypt or authenticate the sidecar with a separate metadata key, or bind it as
additional authenticated data. Benefits: reuses symmetric key operations and can add
confidentiality. Limits: the verifier needs the key, compromise forges archive and
manifest together, and verification is not public.

### Option C — External append-only reference

Publish the archive digest, identity and time to a separately controlled append-only
reference or hash chain. Benefits: detects rollback and substitution relative to the
destination and supports freshness. Limits: a second store with availability and
receipt handling; not standalone without A or B.

## 4. Decision and reasons

Option A is approved as the primary binding. C is added only if the owner also requires
rollback or freshness detection against an attacker who can rewrite the destination; B
is not selected and remains a fallback only through a future owner decision.

The implementation is constrained as follows:

1. The signed payload is the canonical v3 manifest byte sequence already exported for
   reads and dump; no ad hoc field order or re-serialization is allowed.
2. The signature is detached and stored beside the manifest. The verifier refuses a
   missing signature, an unknown or revoked key, a non-canonical payload, a relabeled
   source, a removed audit block, a forged or future date and a rollback to an older
   valid pair.
3. Private key material never enters the repository, logs, evidence files or command
   output. The owner decides custody, escrow, rotation and revocation before code.
4. Old unauthenticated manifests are refused or explicitly migrated only under a
   separately approved compatibility step; they are not silently trusted.
5. Negative acceptance tests are written before the signing tool, using a fake signer
   and verifier; no real key or backup run is required to qualify the refusal paths.
6. Any signing tool follows the guarded-tool pattern: explicit arguments, allowlisted
   paths, refusal tests first, and the exact command shown to the owner before any
   execution.

## 5. Security and evidence

Adversary model: an actor who can read and write the backup destination but does not
hold the signing key. The owner still has to confirm whether that actor is assumed. Under that model A detects
relabeling, substitution, audit-block removal, date rewriting and, with C, rollback.
A does not protect against a database administrator altering state before the dump, a
holder of the signing key, destination deletion or loss of the public key.

No signature, key or destination was created. No backup or restore was executed. No
negative provenance test exists yet; this section defines the cases that must fail
closed before implementation is claimed.

## 6. Residual risk and review

Signing-key compromise, key rotation without verifying old archives, clock trust for
snapshot dates, and destination rewriting remain residual risks. The proposal is
reviewed whenever the manifest schema, the `audit` block, retention/rotation or the
off-host destination changes. Option C becomes mandatory only by a later owner
decision.

## 7. Decision record

- **Proposal date:** 2026-12-07.
- **Decision date:** 2026-12-07.
- **Approver:** Project owner (option A selected in the working session).
- **Scope approved:** detached signature over canonical v3 manifest bytes as the
  primary provenance binding; no other option selected.
- **Owner inputs still required before code:** adversary-model confirmation, key
  custody/escrow/rotation, whether C is mandatory, accepted negative cases and
  old-manifest policy.
- **Not authorized by this decision:** key generation, signing implementation, backup
  or restore execution, destination setup, main-database access or deployment.
