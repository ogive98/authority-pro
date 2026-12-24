# Product Objectives

**Decision status:** PROPOSED detailed objectives within the approved scope of
normative documentation plus a runnable, business-neutral foundation.
**Delivery status:** PLANNED / NOT IMPLEMENTED. Phase 0 is in progress; no
backend/frontend implementation or passing acceptance evidence exists.

Dated note — 2026-12-23 (socle audit pass; the header above and the text below
stay as the 2026-11 baseline, which is superseded by the current status index
`docs/15-FOUNDATION-9.5/CURRENT-STATE.md`): the foundation socle objectives
O-S1 to O-S8 are delivered in bounded, isolated scope as of L07 (Angular
application, 152 frontend unit tests, backend 405 unit/architecture/contract
tests plus 8 packaged integration tests in clean verify): local startup
(`npm run dev:up`), operator CLI provisioning with cookie sessions and CSRF,
RLS with a restricted runtime role and transaction-local context, scoped
authorization, atomic audit, Modulith/ArchUnit checks in CI, the Angular UI
shell with FR/EN/IT/AR and RTL (Arabic catalog draft), and the status index.
No release, deployment or business module exists; the platform objectives
O-P1 to O-P7 remain not authorized and not implemented.

Dated note — 2026-12-24 (P1 durable publication runtime implemented locally):
under the authorized production-readiness programme, increment P1 adds schema
V11 (`runtime` schema with five forced-RLS tables and least-privilege runtime
grants), the explicit allowlisted outbox publisher, transactional consumer inbox,
token-fenced dispatcher, audited replay and retention sweep. Local backend
clean verify passes 420 unit/architecture/contract tests and 8 packaged tests
(Spotless and JaCoCo met); the guarded disposable qualification passed in
remote CI run `51605181175` at `c06d1cd` (all five jobs green, with V1–V11 and
the 12-test `OutboxQualification` passing on disposable `authority_pro_ci`). Main
`authority_pro` stays at V1; H09 stays excluded; P2–P5 are not started;
no release, deployment or business module exists and real-volume acceptance
stays withheld.

Dated note — 2026-12-24 (P2 scheduler, worker identity, command idempotency and
runtime observability implemented locally and remotely qualified on disposable
databases): increment P2 adds schema V12
`runtime.command_idempotency`, the single `JdbcRuntimeScheduler` owning
`work_schedule`, `WorkerIdentity` bound to the technical scheduler actor,
`JdbcCommandIdempotency` (authorization before lookup/replay, unique key claim,
atomic minimal result, conflict/fail-closed/rollback/retention) and bounded
`RuntimeMetrics` without tenant labels plus ten runtime alert rules (16 total).
Local clean verify passes 440 unit/architecture/contract tests and 8 packaged
tests with Spotless and JaCoCo met; guarded `OutboxQualification` (16 tests)
and `CiMigrationQualification` (V1–V12) passed in remote Foundation CI run
`51622161106` at commit `bba6878` on 2026-12-24 (all five jobs passed); main
`authority_pro` stays at V1; H09 stays excluded;
P4–P5 are not started; no release, deployment or business module exists and
real-volume acceptance stays withheld.

Dated note — 2026-12-24 (P3 Runtime-root durable workflow runtime implemented
locally and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`): under the same authorized programme,
increment P3 adds schema V13 with six owner-owned forced-RLS workflow tables
(`workflow_definition`, `workflow_definition_step`, `workflow_instance`,
`workflow_history`, `workflow_compensation`, `workflow_step_receipt`; twelve
runtime tables in total) and least-privilege runtime grants, and the
`JdbcWorkflowRuntime` durable workflow runtime: immutable versioned definitions
with handler coverage, idempotent lifecycle commands through command
idempotency, per-step authorization, transactional effects receipts and
duplicate-effect skip, bounded retries/backoff, lease/token fencing and
recovery, approval gates, suspend/resume, cancel, reverse-order compensation,
persistent history, safe lifecycle outbox events without payload/secrets, and
side-effect-free simulation; bounded runtime metrics add workflow
failure/resume counters (9 counters, 5 gauges) and two alert rules (18 total).
Local backend clean verify passes 446 unit/architecture/contract tests and 8
packaged tests (Spotless and JaCoCo met); guarded `WorkflowQualification`
(12 tests), updated `OutboxQualification`, V1–V13
`CiMigrationQualification` and `OutboxArchitectureTest` workflow write
confinement are wired into CI, and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`. Main
`authority_pro` stays at V1; H09 stays excluded; P4–P5 are not started; no
release, deployment or business module exists; real-volume acceptance stays
withheld; Level D exit evidence stays NOT MET.

Dated note — 2026-12-24 (P4 production hardening prepared and P5 bounded Level
D exit recorded): increment P4 prepares production deployment without deploying
(template-only nginx TLS/reverse-proxy, hardened systemd service/environment and
prepared backup units, PostgreSQL 16.16 PITR configuration and fail-closed WAL
and base-backup scripts, secret contract, deployment gates and a Standard/PITR
design validated only on disposable containers). Increment P5 records the
Level D exit evidence, final audit and release record at
bounded-implementation level: controlled orchestration, simulation, monitoring,
recovery and idempotency are evidenced by P1–P3 runtime code qualified on
disposable databases and P4 disposable PITR validation, with named limits
carried explicitly. This is not a production release or deployment: the main
database `authority_pro` stays at V1 and was never opened, H09 stays excluded
and deferred, real-volume acceptance and RTO/RPO proof stay withheld, no
production activation exists, and Level E is not started or opened. No release,
deployment or business module exists.

## 1. Socle objectives (planned Phase 1; none implemented)

All measures below are future acceptance checks, not reported results.

| ID | Objective | Proposed measure of success |
|---|---|---|
| O-S1 | Reproducible local startup | Document and test database/backend/frontend startup commands from a clean environment; no single-command launcher is claimed |
| O-S2 | Basic foundation identity, not a complete identity product | Closed-default operator CLI bootstrap, Spring Security + Spring Session JDBC cookie login/logout, CSRF, revocation and verified memberships; design remains PROPOSED |
| O-S3 | Structural tenant isolation | Test shared PostgreSQL `tenant_id` + RLS with a non-owner, non-superuser, NOBYPASSRLS runtime, separate migration role and transaction-local verified tenant/user context; no global bypass |
| O-S4 | Server-side authorization | Every endpoint has an explicit rule and denial tests; tenant = organization with company/site hierarchy is the proposed model, exact roles/grants remain open |
| O-S5 | Durable security audit | Sensitive writes atomically commit with audit or are rejected; anonymous failures use bounded separate transactions without secrets; failure behavior tested |
| O-S6 | Verifiable module boundaries | Proposed Modulith/ArchUnit checks pass in a real CI run, with linked evidence |
| O-S7 | Usable UI shell | Login, tenant display, navigation, authorized audit view and FR/EN/IT/AR language support with RTL; no staged language reduction is approved |
| O-S8 | Documentation agrees with delivery | Each status links to approval/code/test evidence as applicable; no generated implementation claims |

## 2. Platform objectives (later-phase vision, not authorized)

Phase assignments are PROPOSED; these objectives are not delivered and do not
expand the authorized foundation scope. Business modules require separate approval.

- O-P1: Install a module package without modifying the core (Phase 5/6).
- O-P2: Resolve dependencies and integrations automatically with impact
  analysis (Phase 5).
- O-P3: Operate with logs, metrics, health and diagnostics (Phase 3).
- O-P4: Back up and restore with tested drills (Phase 3).
- O-P5: Expose a governed automation builder (Phase 5/8).
- O-P6: Offer a marketplace and licensing model (Phase 7).
- O-P7: Support local, hosted and hybrid deployment (Phase 8).

## 3. Anti-objectives

- Shipping modules before the socle is verified.
- Optimizing theoretical scale before measured need.
- Adding parallelism or distribution without an operational reason.
- Documenting capabilities as implemented when they are not.

## 4. Prioritization rule

Security and tenant isolation outrank features. A feature that weakens a
foundation is rejected regardless of business value.

## Related documents

- [Product Vision](PRODUCT-VISION.md)
- [MVP Requirements](REQUIREMENTS-MVP.md)
- [Validation Gates](../13-IMPLEMENTATION/VALIDATION-GATES.md)
