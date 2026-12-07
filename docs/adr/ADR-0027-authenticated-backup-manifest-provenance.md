# ADR-0027 — Authenticated backup-manifest provenance

**Decision status:** APPROVED 2026-12-07 — option A selected by the owner.  
**Capability status:** GUARDED TOOLING DELIVERED — canonical-byte sign/verify and
refusal paths are implemented and unit-tested with ephemeral keys. No production key,
signature, destination or backup execution is authorized or performed; the pinned key
list is empty and real verification fails closed. Rollback detection is out of scope.  
**Proposal date:** 2026-12-07.  
**Proposal owner:** Recovery tooling maintainer and security owner.  
**Decision authority:** Project owner (N0 foundation security).  
**Governance level:** N0.  
**Source principles:** [Backup and restore runbook §8.1](../15-FOUNDATION-9.5/phase-8/00-BACKUP-RESTORE-RUNBOOK.md#81-h02-provenance--option-a-selected-and-refusal-tooling-delivered);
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
procedures; a holder of the signing key can still forge a pair, and without option C an
older validly signed pair cannot be distinguished from the current one.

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

Option A is approved as the primary and only binding for now. The owner has confirmed
that C is not mandatory; B is not selected and remains a fallback only through a future
owner decision. Because C is absent, a rollback to an older but validly signed manifest
and archive pair is not detectable by this mechanism and is accepted as residual risk
until C is separately approved.

The implementation is constrained as follows:

1. The signed payload is the canonical v3 manifest byte sequence already exported for
   reads and dump; no ad hoc field order or re-serialization is allowed.
2. The signature is detached and stored beside the manifest. The verifier refuses a
   missing signature, an unknown or revoked key, a non-canonical payload, a relabeled
   source, a removed audit block and a forged or future date. Rollback to an older
   validly signed pair is outside A's detection scope.
3. Private key material never enters the repository, logs, evidence files or command
   output. Custody is decided: the private key is a file outside the repository,
   supplied by path at each signing execution, and the matching public key is pinned in
   the guarded tool configuration. Escrow and a rotation schedule remain operational
   inputs rather than preconditions for the refusal paths.
4. Old unauthenticated manifests are refused or explicitly migrated only under a
   separately approved compatibility step; they are not silently trusted.
5. Negative acceptance tests are written before the signing tool, using a fake signer
   and verifier; no real key or backup run is required to qualify the refusal paths.
6. Any signing tool follows the guarded-tool pattern: explicit arguments, allowlisted
   paths, refusal tests first, and the exact command shown to the owner before any
   execution.

## 5. Security and evidence

Adversary model: an actor who can read and write the backup destination but does not
hold the signing key. Option A was selected on that model, so it is the assumed one;
wider models such as a destination rollback against C require a later decision. Under
that model A detects relabeling, substitution, audit-block removal and date rewriting.
A does not protect against a database administrator altering state before the dump, a
holder of the signing key, destination deletion, loss of the public key or a rollback
to an older validly signed pair.

No production signature, private key or destination was created by this decision. No
backup or restore was executed. The refusal paths are implemented in the guarded library
`tools/backup-provenance.mjs` and unit-tested with ephemeral test keys (14 cases); the
pinned public-key list is empty until the owner supplies a key identity, so a real
verification currently fails closed with `KEY_UNKNOWN`. No real archive was signed.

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
- **Owner inputs recorded:** adversary model is the destination writer without the key
  (the model A addresses); private key custody is a file outside the repository passed
  by path per execution with the public key pinned; C is not mandatory; old
  unauthenticated manifests are refused by default and migration needs a separate
  approved step; the refusal cases are those enumerated in Section 4.
- **Still open before a production signing run:** escrow and rotation schedule, and the
  concrete pinned public key identity for the destination.
- **Delivered under this decision:** canonical-byte sign/verify library, pinned-key
  loader, key-path guards and refusal tests using ephemeral keys; the pinned key list
  ships empty.
- **Not authorized by this decision:** generating a real signing key, signing or
  verifying a real archive against a destination, backup or restore execution,
  destination setup, main-database access or deployment.
