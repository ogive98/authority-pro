# U-04 decision dossier — audit retention activation, scheduling and main scope

**PREPARED / READ-ONLY / NO SELECTION — 2026-12-23.** Prepared from existing
evidence only; no runtime, database, container, backup, fault or retention
execution was performed to produce it. It selects nothing and authorizes
nothing: the 90-day window of [ADR-0018](../../adr/ADR-0018-audit-retention.md),
the guarded one-shot tool, the refusal rules and the main-database level of
[ADR-0015](../../adr/ADR-0015-main-database-level.md) are unchanged. The
owner's 90-day policy decision of 2026-12-02 is not reopened here.

**Outcome:** owner-delegated decision 2026-12-23 — option A (keep the bounded
state), recorded in section 4.1. No scheduler, no scope widening and no
main-database scope; nothing was executed.

## 1. What the owner is asked to decide

Three independent questions remain open under U-04 (see
[CURRENT-STATE](../CURRENT-STATE.md) section 5):

1. **Scheduling / automation.** Keep the guarded one-shot tool invoked
   manually (option A), record a manual operating cadence without new
   automation (option B), or authorize a separate bounded design and
   implementation of scheduled execution with its own service identity
   (option C)?
2. **Broader activation.** Keep the target allowlist at the four disposable
   qualification databases plus the marked copy-rehearsal database (option A),
   or widen it — in particular to the main database (option D)?
3. **Evidence retention and custody.** Is the durable in-database
   `audit.retention.executed` control-plane record plus the local, gitignored
   evidence file sufficient until a real-volume, off-host posture exists, or
   must a retained evidence destination be part of any future non-disposable
   activation?

No option deletes a row today, and no option changes ADR-0018 or ADR-0015 by
itself. A production or hosted retention claim remains blocked by the same
gates as deployment.

## 2. Evidence base

| Input | Identity / date | What it establishes |
|---|---|---|
| [ADR-0018](../../adr/ADR-0018-audit-retention.md) | Accepted 2026-12-02 | 90-day window; guarded one-shot tool shipped disabled, not a scheduled job and not a startup task; `--execute` plus `AUTHORITY_PRO_AUDIT_RETENTION=execute`; four qualification databases only; main database refused by name; per-tenant purge under the forced row-security context; owner role behind the migrator; 120-second statement timeout; `RETURNING` counts |
| [ADR-0022](../../adr/ADR-0022-maintenance-tenant-enumeration.md), [ADR-0023](../../adr/ADR-0023-audit-orphan-tenant-enumeration.md) | 2026-12-03 | V9 and V10 grant identifier-only tenant enumeration, so orphan-tenant rows are counted and purged without exposing tenant labels |
| Disposable execution | `authority_pro_l07_ui_test`, 2026-12-03 | Dry run counted eligible rows; activated run deleted 1/1/1 and preserved newer rows; repeat observed 0/0/0; proof record `audit.retention.executed` (`schema_version` 2, exactly `policyRevision`, `windowStart`, `windowEnd`, `removedCount`); orphan case purged 2/0/0; main database refused |
| Single-transaction correction | Local, 2026-12-05 | Every tenant/global purge and the proof insert run in one SQL transaction; the evidence run identifier is the audit record identifier; a post-commit file failure is reported as committed |
| Fault injections | Disposable database, 2026-12-07 | Failed proof trigger restored all six already-deleted rows; following real purge committed 2/2/2 with its proof; forced file failure after commit produced `AUDIT_RETENTION_EVIDENCE_FILE_FAILED`; backend terminated mid-transaction produced `AUDIT_RETENTION_OUTCOME_UNCONFIRMED` with rows restored and no proof; a fault inside PostgreSQL COMMIT was not injected |
| L08 item 10 subchecks | 2026-12-09, `27741c4` | Eligibility guard 0/0/0, seed 1/1/1, deferred COMMIT-phase trigger rejected the transaction after every purge statement and left fixtures, proof and counts unchanged, then the recovery run deleted 1/1/1 and wrote the proof; full item 10 stays `NOT RUN`, main scope excluded |
| L08 bounded acceptance | 2026-12-11, option A | Subchecks are recorded; full items stay `NOT RUN`; no item closes |
| G3 copy rehearsal | `authority_pro_copy_rehearsal`, V10, 2026-12-16 | Audit retention ran on the marked copy and removed 0 rows; the copy was retained at V10 |
| Tool state | [audit-retention.mjs](../../../tools/audit-retention.mjs) and [copy-target.mjs](../../../tools/copy-target.mjs) | Allowlist is the four qualification databases plus the fixed copy-rehearsal database only after its live marker is verified; the main database is not in the allowlist; evidence is written to `tmp/audit-retention/run-<runId>.json` (local, gitignored) |
| Environment and deferrals | 2026-12-22 | Local container on the pinned `postgres:16.16-alpine` image; main database at V1; ADR-0006 deferred (option C) — no durable mechanism, worker, scheduler or service identity is authorized; Level D not opened |
| Backup precedent | BKP-01, 2026-12-07 | Manual backup cadence stays; no scheduler is built until the host-loss drill has passed; no production signing key before a real-volume archive and that drill |
| H09 | Deferred 2026-12-12, D1 2026-12-16 | Main/off-host recovery is re-scoped and deferred until deployment or hosting |

## 3. Current state of the three open points

### 3.1 Scheduling

No scheduler, worker, job runner or service identity exists in the repository,
and the tool is a host-invoked one-shot (`docker exec` psql under the migrator
identity switching locally to the owner role). Adding scheduled execution would
reintroduce the questions already recorded for any durable background work:
an approved service identity and scheduling authority, tenant-safe work
enumeration without a global RLS bypass, single-run exclusion, bounded errors
and evidence, and monitoring. ADR-0006 was deferred on 2026-12-22 and Level D
is not opened, so no such mechanism is currently available; BKP-01 sets the
same no-scheduler precedent for backups until the host-loss drill passes.

### 3.2 Broader activation and main scope

The main database stays at Flyway V1 under ADR-0015 option B: the audit schema
(V2 onward) is not applied there and the four technical tables are empty.
Retention against the main database is therefore not executable today even if
the allowlist were widened, and the tool refuses it by name. Reopening the
main target first requires the explicit ADR-0015 revisit decision with its five
preconditions: the restore drill, Flyway `validate` and checksum audit,
migration on a copy followed by the full security suite, a timed rollback plan
and a signed approval. The copy rehearsal executed G1–G3 on the empty
V1-skeleton copy and G4 is a plan only; precondition 3 still lacks the full
security suite on the copy. Production/TLS activation is separately gated.

### 3.3 Evidence retention and custody

The durable proof of an activated run is the in-database
`audit.retention.executed` control-plane record committed in the same
transaction as the deletions. The JSON evidence file under `tmp/audit-retention/`
is local and gitignored: it is not off-host, is not protected against host
loss, and does not replace the durable record. Backup archives keep the 30
newest pattern-bound archives per series under a manual cadence; no production
signing key exists (BKP-01) and the external manifest is unauthenticated
(R-020). Tamper-evidence slices C, A and D stay deferred under ADR-0024.

### 3.4 Named limits carried

- R-019 stays open for a fault exactly inside PostgreSQL COMMIT, main-database
  scope, scheduling and broader activation.
- The tamper-evidence digest is unkeyed and detection is anchor-to-anchor:
  rewriting rows and every external copy together is not detected.
- Retention deletes within the 90-day window are a legitimate audited change
  and must remain distinguishable from tampering.

## 4. Options

| Option | Scope | What it requires | Assessment |
|---|---|---|---|
| **A — keep the bounded state** | No change: 90-day policy, manual guarded one-shot tool on the four qualification databases and the marked copy only; main refused; no scheduler | Nothing; explicit owner record that the three open points stay as recorded | **PROPOSED recommendation now.** Consistent with the 2026-12-22 deferrals (ADR-0006 option C, BKP-01, H09 D1) and with the main database staying at V1. Revisit when X-01 reopens or a deployment decision is made |
| **B — record a manual cadence** | Documentation only: an owner-set manual cadence for running the dry run and, if chosen, an activated purge on the qualification targets only | A dated record; no code, no scheduler, no new identity, no main target | Smallest possible next step. Limited practical value while the targets hold disposable data; useful to settle the "scheduling" wording without building automation |
| **C — scheduled automation** | Build a scheduler or service identity for the existing targets | A separate approved ADR and bounded implementation: service identity and least privilege, RLS-safe tenant enumeration, overlap exclusion, bounded retries and errors, durable evidence destination, monitoring and tests, including the unproven COMMIT-window fault and restore interaction | Not recommended now: it contradicts the current no-worker/no-scheduler deferrals and BKP-01 precedent; needs its own explicit owner go and scope |
| **D — main-database scope** | Extend the allowlist to `authority_pro` | Reopen X-01 under ADR-0015 with its five preconditions, decide and execute the main V2–V10 migration in a separately authorized window, then widen the allowlist with refusal tests and review the production gates | Not executable today: the main database has no audit schema at V1 and a V1 main migration is explicitly forbidden. Any decision now can only be a precondition statement, not an activation |

Independently of the option, the owner may state whether the evidence
destination must change before any non-disposable activation; nothing in the
current evidence forces a change for the disposable targets.

### 4.1 Recorded outcome — 2026-12-23 (option A, keep the bounded state)

Owner-delegated decision following this dossier: option A is recorded. The
90-day window (ADR-0018), the guarded one-shot tool delivered disabled, the
activation variable, the target allowlist (the four disposable qualification
databases and the marked copy-rehearsal database only) and the refusal of the
main database stay unchanged. No scheduler, worker, service identity or new
automatic execution is built; no target is added; the evidence destination
stays the in-database `audit.retention.executed` record plus the local
gitignored file until a real-volume or off-host posture is decided.

Scheduling, broader activation and main-database scope stay deferred and are
revisited at the X-01 reopening or at the first deployment decision. Any
future option B, C or D — including any activation on a non-disposable target
— requires a separate explicit owner go naming the option, its scope and its
inputs; option C or D additionally requires the demonstrations of section 5,
and option D also requires the ADR-0015 revisit with its five preconditions.
No code, schema, migration, scheduler, container, database, backup or
retention action occurred, and ADR-0018, ADR-0022, ADR-0023, ADR-0024 and
ADR-0015 are unchanged.

## 5. What any future option C or D would need to demonstrate

1. Approved service identity or scheduling authority distinct from the runtime
   role and from the operator credential, with least privilege.
2. Tenant enumeration and purge without a global RLS bypass, preserving the
   single-transaction purge and proof ordering.
3. Exclusion of concurrent or overlapping runs and a truthful
   outcome-unconfirmed path.
4. Bounded failure handling, monitoring and alerting, with no raw payload in
   logs.
5. A retained, non-secret evidence destination and its relationship to backup
   retention and restore (a restored older archive must not silently resurrect
   purged rows or lose the proof record).
6. Fault tests including the COMMIT-window fault and restore interaction; the
   90-day window unchanged unless separately decided.
7. For option D only: the ADR-0015 revisit preconditions met and the main
   migration separately authorized.

## 6. Explicit non-scope

This dossier authorizes no code, dependency, schema, migration, HTTP surface,
scheduler, worker, service identity, container action, database action,
retention execution, backup, restore, key or CI change. It does not alter
ADR-0018, ADR-0022, ADR-0023, ADR-0024, ADR-0015 or any decision record, and
it takes no position on X-01 beyond restating the recorded main-database level.

## Related documents

- [ADR-0018 — Audit retention window and guarded purge tool](../../adr/ADR-0018-audit-retention.md)
- [ADR-0022 — Maintenance tenant enumeration](../../adr/ADR-0022-maintenance-tenant-enumeration.md)
- [ADR-0023 — Audit orphan-tenant enumeration](../../adr/ADR-0023-audit-orphan-tenant-enumeration.md)
- [ADR-0024 — Audit tamper evidence](../../adr/ADR-0024-audit-tamper-evidence.md)
- [ADR-0015 — Main-database level](../../adr/ADR-0015-main-database-level.md)
- [H08 audit snapshot protocol](04-H08-AUDIT-SNAPSHOT-PROTOCOL.md)
- [Copy-rehearsal package](../phase-8/03-COPY-REHEARSAL-PACKAGE.md)
- [H09 main/off-site recovery dossier](../phase-8/02-H09-MAIN-OFFSITE-RECOVERY-DOSSIER.md)
- [Outbox, Inbox and Idempotency](../../03-CORE/OUTBOX-INBOX-IDEMPOTENCY.md)
- [Current state](../CURRENT-STATE.md)
