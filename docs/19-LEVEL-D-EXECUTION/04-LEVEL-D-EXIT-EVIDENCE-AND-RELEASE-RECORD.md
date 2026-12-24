# Level D exit evidence and release record — P5

**Decision status:** OWNER MANDATE RECORDED 2026-12-24 — the owner authorized the
production-readiness programme increments P1–P5 under the instruction "fait tt
apart le H09 pour passer a la production proproment" (H09 excluded; prepare
without deploying; Standard/PITR now with real-volume acceptance withheld).
P5 is the authorized Level D exit evidence, final audit and release record. This
record closes Level D at bounded-implementation level only; it approves no
production deployment, installation or activation and no main-database move.

**Delivery status:** RECORDED as an audit and release record. No code, migration,
dependency, worker, container, database, secret, deployment, installation, host
change or production activation is performed by this record. The commits
added after the P3 code qualification are the P4 preparation commit `1022647`,
its documentation follow-up `b4965af`, the CI-only pinned Temurin fallback
commit `7ff5c2e` that unblocked remote qualification during the Adoptium API
outage, and the P5 documentation commits. The main
database `authority_pro` stays at V1 and was never opened; H09 remains excluded
and deferred; real-volume acceptance and RTO/RPO proof are withheld; ADR-0015
option B stays in force.

**Document validation status:** local documentation validation reported 0 errors
and root `npm test` passed 428/428 on 2026-12-24. P4 deployment assets,
backend, migrations and remote disposable PITR validation passed in Foundation
run `51657387481` at `7ff5c2e` (all five jobs passed); the P5 documentation
revision passed all five jobs in Foundation run `51658848129` at `d774f82` on
2026-12-24.

## 1. Purpose and scope

Blueprint §23 defines Level D as "Execution and COMMANDER" with exit evidence
"Controlled orchestration, simulation, monitoring, recovery and idempotency
evidence". The owner authorized P1–P5 on 2026-12-24:

- **P1:** durable publication runtime on ADR-0006 option 2 (V11 runtime schema,
  outbox publisher, transactional inbox, dispatcher, replay, retention).
- **P2:** single scheduler primitive, worker identity, V12 command idempotency
  and bounded runtime observability.
- **P3:** Runtime-root durable workflow runtime (V13) with controlled
  orchestration, simulation, recovery and lifecycle events.
- **P4:** production hardening preparation without deploying (templates,
  secret contract, deployment gates and runbook, Standard/PITR design and
  disposable validation).
- **P5:** this Level D exit evidence, final audit and release record.

This document is the P5 evidence record. It does not replace the dated increment
records in the [ADR-0006 decision record](02-ADR-0006-DECISION-RECORD.md), the
[production hardening runbook](03-PRODUCTION-HARDENING-RUNBOOK.md), the
[current state](../15-FOUNDATION-9.5/CURRENT-STATE.md) or the
[evidence matrix](../15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md); it
maps them to the Level D exit items and records the final audit.

## 2. Level D exit evidence mapping

| Blueprint §23 exit item | Dated evidence | Status and named limit |
|---|---|---|
| Durable mechanism | ADR-0006 ACCEPTED 2026-12-24 — option 2 explicit transactional outbox owned by Runtime (spike run `f89ac7af-7edf-4f48-892b-7214af01c209`: option 1 failed rows 6–10, option 2 passed all 12 rows; no framework registry on any production event path) | Recorded; spike evidence stays test-scoped only |
| Controlled orchestration | P1 outbox publisher/inbox/dispatcher with allowlisted consumers and per-tenant ordering; P2 single `JdbcRuntimeScheduler`, `WorkerIdentity`, V12 `CommandIdempotency`; P3 `JdbcWorkflowRuntime` with immutable versioned definitions, handler coverage, idempotent lifecycle commands (`workflow.definition.publish`, `workflow.instance.start\|suspend\|resume\|approve\|reject\|cancel`), per-step authorization, approvals, suspend/resume, cancel and reverse-order compensation; guarded `OutboxQualification` (12/16 tests), `WorkflowQualification` (12 tests) and `CiMigrationQualification` V1–V13 qualified on disposable `authority_pro_ci` in CI runs `51605181175`, `51622161106` and `51643442784` | Bounded implementation evidence; no separate COMMANDER PBC/UI, no production worker deployment or production activation |
| Simulation | P3 side-effect-free simulation checks handler coverage, per-step authorization, tenant isolation and transition outcomes without writing state (`WorkflowQualification` simulation test and `WorkflowDomainTest`) | Bounded implementation evidence; simulation is a Runtime API, not a COMMANDER or studio UI; no production execution console exists |
| Monitoring | P2/P3 bounded `RuntimeMetrics` (9 counters, 5 gauges, no tenant labels) and 18 runtime alert rules in the loopback scrape (`HttpBoundaryTest` 52 tests); P4 prepared `deploy/postgres/wal-health.sql.example` archive-age query with a 5 minute threshold | Runtime metrics/alerts locally and remotely qualified through P3; no production monitoring stack, alert route or on-call runbook exists; P4 health query is a template only |
| Recovery | P1 outbox lease expiry/reclaim, retry/backoff/parking, audited replay and retention sweep; P3 workflow lease/token fencing, recovery of expired leases, committed-effect duplicate skip, compensation failure parking; P4 disposable PostgreSQL 16.16 PITR validation (`tools/pitr-validation.mjs`: base backup manifest, inclusive LSN/time restores to markers `A,B` only, missing/corrupt WAL blocked promotion) and existing local/off-site-same-host backup restores | Runtime recovery and disposable PITR are evidenced; no production WAL archive, no real-volume or off-host timed restore, no host-loss drill (H09 deferred), Standard inactive and RTO/RPO targets unproven |
| Idempotency | P1 transactional inbox dedupe receipt; P2 V12 `JdbcCommandIdempotency` authorization before lookup/replay, unique key claim, atomic minimal result, conflict/fail-closed/rollback/retention; P3 `workflow_step_receipt` in the handler transaction and duplicate-effect skip; qualified on disposable databases in P1–P3 CI runs | Bounded implementation evidence on disposable databases; no real-volume performance or production load evidence |

## 3. Increment delivery summary

| Increment | Scope and evidence | Local verification | Remote qualification |
|---|---|---|---|
| P1 — durable publication runtime | V11 runtime schema with five forced-RLS tables; allowlisted transactional publisher; transactional inbox; token-fenced dispatcher; audited replay; retention sweep; guarded `OutboxQualification` and V1–V11 `CiMigrationQualification` | Backend clean verify 420 unit/architecture/contract + 8 packaged tests; root tool suite 413/413 at that date | Foundation run `51605181175` at `c06d1cd` passed all five jobs on disposable `authority_pro_ci` |
| P2 — scheduler, worker identity, command idempotency, observability | V12 `runtime.command_idempotency`; single `JdbcRuntimeScheduler`; `WorkerIdentity`; `JdbcCommandIdempotency`; bounded `RuntimeMetrics` and 10 alert rules (16 total); guarded `OutboxQualification` (16 tests) and V1–V12 `CiMigrationQualification` | Backend clean verify 440 unit/architecture/contract + 8 packaged tests | Foundation run `51622161106` at `bba6878` passed all five jobs on disposable `authority_pro_ci` |
| P3 — COMMANDER and workflow runtime | V13 six forced-RLS workflow tables (twelve runtime tables total); `JdbcWorkflowRuntime` sole durable-state writer; lifecycle commands, per-step authorization, effects receipts, retries/fencing, approvals, suspend/resume, cancel, reverse compensation, history, nine safe lifecycle outbox events, simulation; 9 counters/5 gauges and 18 alerts; guarded `WorkflowQualification` (12 tests) and V1–V13 `CiMigrationQualification` | Backend clean verify 446 unit/architecture/contract + 8 packaged tests, Spotless and JaCoCo met; root tool suite 413/413 at that date | Foundation run `51643442784` at `c934dfc` passed all five jobs on disposable `authority_pro_ci` |
| P4 — production hardening (prepared, not deployed) | `deploy/` templates (nginx TLS/reverse proxy, systemd service/env and unenabled base-backup timer, PostgreSQL 16.16 PITR config, loopback `scram-sha-256` `pg_hba`, role bootstrap, fail-closed WAL push/fetch and base-backup scripts, archive health SQL); secret contract; gates G1–G8; Standard/PITR design; disposable validation `tools/pitr-validation.mjs` | `tools/deploy-assets.test.mjs` 9 tests; `tools/pitr-validation.test.mjs` 6 tests; local `PITR_VALIDATION_OK` 2026-12-24 (7 archive files, manifest true, LSN/time markers `A,B`, missing/corrupt WAL blocked; targets LSN `0/5000170`, time `2026-12-24T19:21:45.559Z`); root suite 428/428; docs validation 0 errors | Initial P4 commit `1022647` run `51655289385`: documentation, frontend and security passed; backend and migrations stopped at Java setup on external Adoptium API HTTP 403 before PITR ran. CI-only fallback commit `7ff5c2e`: Foundation run `51657387481` passed all five jobs on 2026-12-24 including backend (446 + 8), V1–V13/Outbox (16)/Workflow (12) qualification and remote disposable PITR validation (`PITR_VALIDATION_OK`: 5 archive files, manifest true, markers `A,B`, missing/corrupt WAL blocked; LSN `0/4000170`, time `2026-12-24T20:00:39.282Z`) |
| P5 — exit evidence, final audit, release record | This record, final audit below, status/index/governance updates | Local `npm test` 428/428 and `npm run check:docs` 0 errors; final audit checks below | Foundation run `51658848129` at `d774f82` passed all five jobs on 2026-12-24 (documentation, frontend, security, backend, migrations with PITR) |

## 4. Final audit

### 4.1 Architecture and invariants

- Five Modulith roots unchanged (`identity`, `tenancy`, `access`, `audit`,
  `runtime`); the single approved edge `access -> audit::attempt-admission`
  unchanged; permissions, audit guarantees, tenancy and RLS rules unchanged; no
  new root, export, HTTP surface, manifest field or `app.platform_scope`; no
  new framework dependency; manifest `0.1.0` unchanged. These invariants are
  enforced by the existing ArchUnit/Modulith tests, `OutboxArchitectureTest`
  write-token confinement and the packaged forbidden-library guard, and were
  qualified through P1–P3.
- No backend or frontend source changed after P3 commit `c934dfc`: the diff
  `c934dfc..1022647` contains only P4 deployment templates, tools, tests,
  workflow configuration and documentation; `1022647..7ff5c2e` contains the P4
documentation follow-up and the CI-only pinned Temurin fallback in
  `.github/workflows/foundation.yml`; P5 touches documentation only.
- V11–V13 migrations exist only in the repository and on disposable
  qualification databases (`authority_pro_ci`, `authority_pro_ld_spike` at
  spike time); the main database `authority_pro` stays at V1 and was never
  opened, migrated or touched. ADR-0015 option B remains in force and no
  production launcher mode or datasource activation exists.

### 4.2 Safety, secrets and environment

- P4/P5 created no server, production container, shared-cluster change,
  production secret, TLS key, signing key or host configuration. The example
  environment leaves `AUTHORITY_PRO_MODE` unset so launcher startup fails
  closed. P4 template tests assert no plaintext password or token in units,
  environment files, scripts or role bootstrap.
- PITR validation ran only in its own ephemeral `--network none` PostgreSQL
  16.16 containers with memory/CPU/pid caps, then removed containers and
  temporary directories. The shared workstation PostgreSQL cluster, the
  dedicated `authority-pro-postgres` container and other project containers
  were not touched by P4/P5.
- No secret material is present in the repository, environment, command line,
  logs or evidence; the security job passed in P4 runs `51655289385` and
  `51657387481`. The CI-only fallback probes `api.adoptium.net` and, only while
  it is unavailable, downloads the same official Temurin 21.0.13+9 GitHub
  release archive verified by pinned SHA-256 on the GitHub-hosted runner; it
  changes no backend/frontend behavior and uses no repository secret.

### 4.3 Tests, documentation and evidence

- Root tool suite: `npm test` 428/428 (including 9 deployment-template tests and
  6 PITR validation tests added by P4); local documentation validation
  `npm run check:docs` 0 errors (131 documents, 1754 links, 12 diagrams).
- Backend evidence remains the P3 qualified state: 446
  unit/architecture/contract tests and 8 packaged integration tests, Spotless
  clean and JaCoCo met; guarded qualifications and V1–V13 migration
  qualification passed on disposable databases in CI run `51643442784`.
- Frontend and security jobs passed on P4 run `51655289385`; the security job
  includes the repository secret scan. The initial backend and migrations jobs
  were blocked only by the external Adoptium API outage, not by repository
  code; after the CI-only fallback commit `7ff5c2e`, Foundation run
  `51657387481` passed documentation, frontend, security, backend (446
  unit/architecture/contract and 8 packaged tests) and migrations (V1–V13,
  `OutboxQualification` 16, `WorkflowQualification` 12 and remote disposable
  PITR validation) on 2026-12-24.
- No locally modified PWA icon was staged or committed; the working tree
  contains no untracked production artifact.

### 4.4 P4 remote CI and final green evidence

- **Initial P4 attempt:** commit `1022647`, Foundation run `51655289385` on
  2026-12-24: documentation, frontend and security passed; backend and
  migrations failed at Java setup because `api.adoptium.net` returned HTTP 403
  (Adoptium API temporarily offline during a security incident), before any
  backend or PITR step ran.
- **CI-only remediation:** commit `7ff5c2e` adds a probe of the Adoptium API
  and, only when it is unavailable, installs the same pinned Temurin
  21.0.13+9 from its official GitHub release archive verified by SHA-256
  (`d7f5d5cf865a2902b70ff549b97586a7d3f234e016f041ab447ea740c7d66d1c`), keeping
  the exact vendor/version required by the backend baseline test. It changes no
  backend/frontend source, dependency, secret or production behavior.
- **P4 remote qualification:** Foundation run `51657387481` at `7ff5c2e`
  passed all five jobs on 2026-12-24 (`documentation`, `frontend`,
  `security`, `backend`, `migrations`). The migrations job applied and
  validated V1–V13, passed `OutboxQualification` (16 tests) and
  `WorkflowQualification` (12 tests) on disposable `authority_pro_ci`, and
  printed `PITR_VALIDATION_OK` with 5 archive files, base backup manifest true,
  inclusive LSN/time restores to markers `A,B`, and missing/corrupt WAL blocked
  promotion (targets LSN `0/4000170`, time `2026-12-24T20:00:39.282Z`).
- **P5 documentation revision:** Foundation run `51658848129` at `d774f82`
  passed all five jobs on 2026-12-24 (documentation, frontend, security,
  backend 446 + 8, migrations V1–V13/Outbox 16/Workflow 12 and remote disposable
  PITR `PITR_VALIDATION_OK` with 6 archive files, manifest true, markers `A,B`,
  missing/corrupt WAL blocked; LSN `0/5000170`, time
  `2026-12-24T20:10:22.277Z`).

## 5. Release record

**Release name:** AUTHORITY PRO Level D bounded production-readiness preparation
(P1–P5) — **status: BOUNDED RELEASE RECORD, NOT DEPLOYED, NOT PUBLISHED AS A
PRODUCTION ARTIFACT.**

- **Recorded revision:** P4 code and template commit `1022647`, with documentation
  follow-up `b4965af`, CI-only pinned Temurin fallback `7ff5c2e`, P5
  documentation commit `d774f82` and its evidence follow-up on `main`; all
  evidence is dated 2026-12-24.
- **Included:** accepted ADR-0006 option 2 and the production runtime code on
  disposable-database scope (V11–V13, outbox/inbox, scheduler/worker identity,
  command idempotency, workflow runtime, safe lifecycle events, metrics and
  alerts); P4 prepared deployment templates, secret contract, gates G1–G8,
  Standard/PITR design and disposable validation; this exit evidence and release
  record; additive governance and status updates.
- **Excluded:** H09 off-site host-loss drill and production signing key;
  real-volume acceptance; production deployment, installation, activation or
  hosted release artifact; production TLS/nginx/systemd/PostgreSQL operation;
  production WAL archive, base backup or monitoring delivery; main-database
  migration or reopening; separate COMMANDER PBC/UI, builders, business
  modules or marketplace features.
- **Approval basis:** owner instruction "fait tt apart le H09 pour passer a la
  production proproment" and the four recorded answers (option 2 outbox
  explicite; valeurs du spike; préparer sans déployer; Standard/PITR maintenant,
  volumes réels reportés), with P5 authorized as Level D exit evidence, final
  review and release record. No production release approval is implied.
- **Operational state:** main database `authority_pro` at V1; no deployment or
  production environment exists; ADR-0015 option B guard stays; the prepared
  deployment gates G1–G8 in the
  [production hardening runbook](03-PRODUCTION-HARDENING-RUNBOOK.md) must all be
  satisfied before any deployment or activation.

## 6. Named limits carried by this exit

1. Level D exit evidence is recorded at bounded-implementation level only; it
   is not a production acceptance, hosted release or published artifact.
2. No production deployment, installation, activation, TLS certificate, nginx
   configuration parse, systemd unit verification, browser rehearsal or
   production database/PITR operation exists; the deployment templates are
   assertions-tested examples only.
3. No separate COMMANDER PBC/UI or workflow simulation console exists; the
   workflow engine is the Runtime-root headless implementation. FND-14 and
   builders remain NOT IMPLEMENTED.
4. Standard/PITR is validated only on disposable containers; real-volume RPO
   15 min and RTO 1 h are not met or proven; hosting topology is undecided;
   Standard remains conditional and inactive; no production WAL archive, base
   backup or monitoring alert route exists.
5. H09 stays excluded and deferred: no off-site host-loss drill and no
   production signing key; the deployment gate still carries the drill.
6. Real-volume acceptance remains withheld pending a real archive and owner
   destination decision; existing backup evidence remains local or same-host
   off-site copy only.
7. Main database `authority_pro` remains at V1 under ADR-0015 option B; opening
   a main-database move requires a separate explicit owner reopening satisfying
   all five X-01 preconditions and is not authorized here.
8. Remote CI greenness is only claimed for the runs named in §4.4; external
   service outages are recorded honestly and do not turn into code acceptance.
9. No business module, builder, AI service, marketplace or third-party package
   admission is delivered or authorized.

## 7. Required path after this record

Level E ("Authority Studio and builders") is not started and is not opened by
this record. Any future production move first requires the G1–G8 gates of the
[production hardening runbook](03-PRODUCTION-HARDENING-RUNBOOK.md), including an
explicit signed owner reopening of ADR-0015 option B, a hosted staging
rehearsal, secret provisioning, a production PITR target, a timed isolated
restore and an owner decision on H09; any Level E authorization is separate.

## Related documents

- [Level D entry decision brief](00-LEVEL-D-ENTRY-DECISION-BRIEF.md)
- [ADR-0006 spike evidence record](01-ADR-0006-SPIKE-EVIDENCE-RECORD.md)
- [ADR-0006 decision record — P1–P5 records](02-ADR-0006-DECISION-RECORD.md)
- [Production hardening runbook — P4](03-PRODUCTION-HARDENING-RUNBOOK.md)
- [ADR-0006 — durable internal event publication](../adr/ADR-0006-outbox.md)
- [ADR-0031 — COMMANDER, Runtime and durable publication](../adr/ADR-0031-commander-runtime-durable-publication.md)
- [ADR-0015 — Main database level](../adr/ADR-0015-main-database-level.md)
- [ADR-0016 — Backup and recovery targets](../adr/ADR-0016-backup-recovery-targets.md)
- [X-01 revisit brief](../15-FOUNDATION-9.5/X-01-REVISIT-BRIEF.md)
- [Deployment assets](../../deploy/README.md)
- [Current state](../15-FOUNDATION-9.5/CURRENT-STATE.md)
- [Implementation evidence matrix](../15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md)
