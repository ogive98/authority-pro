# Authority Pro — Documentation

English documentation; French conversation. This foundation design pack accompanies
the delivered and tested L02–L07 slices, not a complete platform.

Decision approval and delivery status are separate. Only explicitly bounded owner
choices are approved; other technical recommendations remain PROPOSED. See the
[current state](15-FOUNDATION-9.5/CURRENT-STATE.md) and the
[L02 execution evidence](PACK-INVENTORY.md#l02-execution-evidence--2026-11-18)
for the historical clean verification of 65 unit tests and 4 packaged integration
tests. Dated evidence for exact HEAD `7e93b02` (2026-12-04): the remote backend
run passed 245 unit tests and 8 packaged integration tests (`gh run watch 47289429609`
verified). Local frontend tests passed 113 and local tooling tests passed 178 on
2026-12-04. These are dated results, not counters for every later working-tree change;
see [CURRENT-STATE](15-FOUNDATION-9.5/CURRENT-STATE.md) for moving counters and
qualification limits. No business feature is implemented. The main database remains
at V1, while identity, audit and protected technical inventory run against isolated
databases. Local document checks are not runtime tests; the integrated foundation
and deployment gates remain open.

## Start here

- [Local quick start](LOCAL-QUICKSTART.md)
- [Coverage inventory and technical capability matrix](PACK-INVENTORY.md)
- [Three delivery levels and proposed implementation lots](13-IMPLEMENTATION/IMPLEMENTATION-PHASES.md)
- [Decision management and approval basis](00-GOVERNANCE/DECISION-MANAGEMENT.md)
- [Foundation scope](13-IMPLEMENTATION/MVP-BOUNDARIES.md)
- [Validation gates](13-IMPLEMENTATION/VALIDATION-GATES.md)
- [Risk register](13-IMPLEMENTATION/RISK-REGISTER.md)

## Governance

- [Platform constitution](00-GOVERNANCE/PLATFORM-CONSTITUTION.md)
- [Architecture governance](00-GOVERNANCE/ARCHITECTURE-GOVERNANCE.md)
- [Versioning and compatibility](00-GOVERNANCE/VERSIONING-AND-COMPATIBILITY.md)
- [Security governance](00-GOVERNANCE/SECURITY-GOVERNANCE.md)
- [Documentation standards](00-GOVERNANCE/DOCUMENTATION-STANDARDS.md)

## Product

- [Vision](01-PRODUCT/PRODUCT-VISION.md)
- [Objectives](01-PRODUCT/PRODUCT-OBJECTIVES.md)
- [Socle requirements](01-PRODUCT/REQUIREMENTS-MVP.md)
- [Non-functional targets](01-PRODUCT/NON-FUNCTIONAL-REQUIREMENTS.md)
- [Product roadmap](01-PRODUCT/PRODUCT-ROADMAP.md)

## Architecture

- [Target](02-ARCHITECTURE/TARGET-ARCHITECTURE.md)
- [Socle catalogue and reinforcement additions](02-ARCHITECTURE/TARGET-SOCLE-CATALOGUE.md)
- [System context](02-ARCHITECTURE/SYSTEM-CONTEXT.md)
- [Backend](02-ARCHITECTURE/BACKEND-ARCHITECTURE.md)
- [Frontend](02-ARCHITECTURE/FRONTEND-ARCHITECTURE.md)
- [Database](02-ARCHITECTURE/DATABASE-ARCHITECTURE.md)
- [Multi-tenancy](02-ARCHITECTURE/MULTI-TENANCY-ARCHITECTURE.md)
- [API](02-ARCHITECTURE/API-ARCHITECTURE.md)
- [Deployment](02-ARCHITECTURE/DEPLOYMENT-ARCHITECTURE.md)

## Core and platform contracts

- [Thunder Core](03-CORE/THUNDER-CORE.md)
- [Thunder Control](03-CORE/THUNDER-CONTROL.md)
- [Module runtime](03-CORE/MODULE-RUNTIME.md)
- [Command/query/event contracts](03-CORE/COMMAND-QUERY-EVENT-ENGINE.md)
- [Outbox/inbox/idempotency — accepted 2026-12-24, P1 publication runtime remotely qualified, P2 scheduler/worker/idempotency/observability remotely qualified, P3 durable workflow runtime implemented locally and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`](03-CORE/OUTBOX-INBOX-IDEMPOTENCY.md)
- [ADR-0006 durable publication decision dossier — prepared 2026-12-22, option 2 selected 2026-12-24](03-CORE/OUTBOX-DECISION-DOSSIER.md)
- [Configuration](03-CORE/CONFIGURATION-ENGINE.md)
- [Identity and access](04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md)
- [Audit](04-PLATFORM-ENGINES/AUDIT-ENGINE.md)

## UI and quality

- [UI constitution](05-UI-PLATFORM/UI-CONSTITUTION.md)
- [Design system](05-UI-PLATFORM/DESIGN-SYSTEM.md)
- [Test strategy](11-QUALITY-AND-TESTING/TEST-STRATEGY.md)
- [Implementation phases](13-IMPLEMENTATION/IMPLEMENTATION-PHASES.md)

## Foundation 9.5 programme

- [Current state — authoritative status](15-FOUNDATION-9.5/CURRENT-STATE.md)
- [Closure decision brief — Level A owner decisions](15-FOUNDATION-9.5/CLOSURE-DECISION-BRIEF.md)
- [Baseline file inventory](15-FOUNDATION-9.5/BASELINE-FILE-INVENTORY.md)
- [Implementation evidence matrix](15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md)
- [Documentation drift report](15-FOUNDATION-9.5/DOCUMENTATION-DRIFT-REPORT.md)
- [Dependency and boundary map](15-FOUNDATION-9.5/DEPENDENCY-AND-BOUNDARY-MAP.md)
- [Open risks and unknowns](15-FOUNDATION-9.5/OPEN-RISKS-AND-UNKNOWNs.md)
- [Adapted Foundation 9.5 plan](15-FOUNDATION-9.5/FOUNDATION-9.5-ADAPTED-PLAN.md)
- [Master directive Phase 0 audit and roadmap](15-FOUNDATION-9.5/MASTER-DIRECTIVE-PHASE-0-AUDIT.md)
- [X-01 revisit brief — main database level (revisit update 2026-12-23, no reopening requested)](15-FOUNDATION-9.5/X-01-REVISIT-BRIEF.md)

These documents record the read-only Phase 0 audit at revision `27e9b14`. The drift
report is preserved as written; Phase 1 corrections were applied additively with
dated notes, without rewriting history. Any code, migration, CI or runtime change
still requires separate owner approval.

### Phase 2 — blueprint and contracts (design only)

- [Target blueprint](15-FOUNDATION-9.5/phase-2/00-TARGET-BLUEPRINT.md)
- [Module ownership matrix](15-FOUNDATION-9.5/phase-2/01-MODULE-OWNERSHIP-MATRIX.md)
- [Contract catalogue](15-FOUNDATION-9.5/phase-2/02-CONTRACT-CATALOGUE.md)
- [Database ownership and migration map](15-FOUNDATION-9.5/phase-2/03-DB-OWNERSHIP-AND-MIGRATION-MAP.md)
- [Event catalogue](15-FOUNDATION-9.5/phase-2/04-EVENT-CATALOGUE.md)
- [Security threat model](15-FOUNDATION-9.5/phase-2/05-SECURITY-THREAT-MODEL.md)
- [Frontend / API integration map](15-FOUNDATION-9.5/phase-2/06-FRONTEND-API-MAP.md)
- [Acceptance criteria and packages](15-FOUNDATION-9.5/phase-2/07-ACCEPTANCE-AND-PACKAGES.md)
- [Observed OpenAPI contract](15-FOUNDATION-9.5/phase-2/openapi/authority-pro-v1.yaml)

Nothing in Phase 2 is implemented or approved: it describes the observed contract at
`27e9b14`, proposed target rules and dated ADRs. The committed OpenAPI file is kept
honest mechanically: `OpenApiContractDriftTest` regenerates the document from the
controllers and fails the backend job when a path or HTTP method differs.

### Phase 3 — security qualification

- [Security headers gate (increment 1, implemented)](15-FOUNDATION-9.5/phase-3/00-SECURITY-HEADERS-GATE.md)
- [Observability gate — protected metrics and alert rules](15-FOUNDATION-9.5/phase-3/01-OBSERVABILITY-GATE.md)
- [L08 activation protocol (prepared only, not run)](15-FOUNDATION-9.5/phase-3/02-L08-ACTIVATION-PROTOCOL.md)
- [L08 decision dossier — bounded acceptance and named limits (option A recorded 2026-12-11)](15-FOUNDATION-9.5/phase-3/03-L08-DECISION-DOSSIER.md)
- [H08 audit snapshot and dump verification protocol (prepared, not executed)](15-FOUNDATION-9.5/phase-3/04-H08-AUDIT-SNAPSHOT-PROTOCOL.md)
- [U-04 audit retention activation dossier — prepared 2026-12-23, option A recorded (keep the bounded state)](15-FOUNDATION-9.5/phase-3/05-U04-AUDIT-RETENTION-ACTIVATION-DOSSIER.md)

### Phase 8 — recovery preparation

- [Backup and restore runbook (draft)](15-FOUNDATION-9.5/phase-8/00-BACKUP-RESTORE-RUNBOOK.md)
- [Off-site timed drill plan (prepared only)](15-FOUNDATION-9.5/phase-8/01-OFFSITE-DRILL-PLAN.md)
- [H09 decisions dossier — main/off-host recovery (prepared for owner decision)](15-FOUNDATION-9.5/phase-8/02-H09-MAIN-OFFSITE-RECOVERY-DOSSIER.md)
- [Copy-rehearsal package — prepared protocol, not executed](15-FOUNDATION-9.5/phase-8/03-COPY-REHEARSAL-PACKAGE.md)

### Phase 10 — performance baseline

- [Skeleton-scope performance baseline (measured)](15-FOUNDATION-9.5/phase-10/00-PERFORMANCE-BASELINE.md)
- [Performance guidance arbitration — decisions, rejections and deferrals (recorded 2026-12-22)](15-FOUNDATION-9.5/phase-10/01-PERFORMANCE-DECISIONS.md)

## Global platform blueprint — catalogue only

Nothing in this section is implemented or approved. It records the received
global blueprint, classifies every named component with evidence, and defines
the contracts a future implementation would need. Implementation starts only
after Foundation 9.5 closure and an explicit owner decision.

- [Global master blueprint — documentary consolidation](16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md)
- [Global capability status matrix](16-GLOBAL-PLATFORM-BLUEPRINT/GLOBAL-CAPABILITY-STATUS-MATRIX.md)
- [Platform ownership and dependency matrix](16-GLOBAL-PLATFORM-BLUEPRINT/PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md)
- [Blueprint governance and change process](16-GLOBAL-PLATFORM-BLUEPRINT/BLUEPRINT-GOVERNANCE-AND-CHANGE-PROCESS.md)
- [Extension contract register](16-GLOBAL-PLATFORM-BLUEPRINT/EXTENSION-CONTRACT-REGISTER.md)
- [Source register](16-GLOBAL-PLATFORM-BLUEPRINT/SOURCES/SOURCE-REGISTER.md)
- [Archived global blueprint source (verbatim, integrity-checked)](16-GLOBAL-PLATFORM-BLUEPRINT/SOURCES/GLOBAL-BLUEPRINT-2026-12-12.md)

## Level B — contract design (design only)

Designed 2026-12-16 under the closure decisions D5 option A and D1 option B;
approved as design baseline on 2026-12-17 and recorded as exited at design
level only on 2026-12-17 (owner-delegated). Test-only tooling under `tools/`
machine-validates the inert fixtures; bounded Level C slices 1–4 (2026-12-18/19)
add a fail-closed runtime catalogue-record validator, startup registration
projection and read-only dependency, lifecycle, query, compatibility, package
and provenance evaluation inside the existing `runtime` root; no schema file,
HTTP surface, cache, grant, trust anchor or packaged record resource exists.

- [Level B design overview](17-LEVEL-B-CONTRACTS/00-LEVEL-B-DESIGN-OVERVIEW.md)
- [Catalogue record dialect](17-LEVEL-B-CONTRACTS/01-CATALOGUE-RECORD-DIALECT.md)
- [Universal Capability Contract](17-LEVEL-B-CONTRACTS/02-UNIVERSAL-CAPABILITY-CONTRACT.md)
- [Registry read model](17-LEVEL-B-CONTRACTS/03-REGISTRY-READ-MODEL.md)
- [Dependency and compatibility rules](17-LEVEL-B-CONTRACTS/04-DEPENDENCY-AND-COMPATIBILITY-RULES.md)
- [Inert fixtures — machine-validated (test-only, 2026-12-17)](17-LEVEL-B-CONTRACTS/05-INERT-FIXTURES.md)

## Level C — extensibility contract design (design only, bounded slices 0–4 executed)

Design prepared 2026-12-17 (owner-delegated, design only) after the Level B
exit record, accepted as design baseline in ADR-0035: eight Level C contracts
(governed descriptors, capability registration, dependency resolution,
lifecycle plan, version compatibility, UI contribution, trust boundary,
technical package validation) plus an implementation plan sketch (proposal
only). Under separate explicit owner goes, slice 0 (test-only tooling under
`tools/`), slice 1 (bounded runtime catalogue-record validator and capability
registration projection inside the existing `runtime` root), slice 2
(read-only dependency resolution, lifecycle-plan evaluation and internal
read-only query port inside the same root) were executed on 2026-12-18, and
slice 3 (read-only compatibility evaluation and pure technical package
validation inside the same root, presence-only provenance, no wiring) and
slice 4 (pure read-only provenance verification inside the same root, no
wiring, no trust anchor shipped, not enforced at registration) were executed
on 2026-12-19; all eight stay `À CONCEVOIR` as full contracts, Level C is not
exited and no further implementation scope is authorized. Ten post-sketch
design preparations (P1–P10, design only, owner-delegated, not authorized)
were recorded on 2026-12-19 in §12 of the design for the subjects left open
(enforcement, trust anchors, release signing, artefact digest, owner approval
records, rollback detection, third-party packages, build wiring, tuple loader,
UI contribution loading). All ten preparations P1–P10 are executed or
reaffirmed since 2026-12-21 and no further implementation scope is authorized;
the owner decision of 2026-12-22 (option A of the Level C exit decision brief)
records Level C as exited at bounded-implementation level with the named limits
of the brief §3 — the eight contracts stay `À CONCEVOIR` as full contracts, no
real trust material exists. On 2026-12-24 this bounded exit was accepted as
"C approved" for the Level D entry (owner option A of the Level D entry
decision brief), its ten named limits unchanged.

- [Level C contract design](18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md)
- [Level C exit decision brief — owner decision recorded 2026-12-22](18-LEVEL-C-EXTENSIBILITY/01-LEVEL-C-EXIT-DECISION-BRIEF.md)

## Level D — execution and COMMANDER (in progress — ADR-0006 option 2 selected 2026-12-24; production-readiness programme authorized, H09 excluded)

Prepared 2026-12-24 (documentation only, no code): a Level D entry decision
brief restates the blueprint §23 entry conditions ("C approved; ADR-0006
durable mechanism selected"), the dated state of Levels A–C, the ADR-0006
deferral (owner decision 2026-12-22, option C), the approved ADR-0031 boundary
and the options open to the owner. The owner recorded option A on 2026-12-24:
the bounded Level C exit is accepted as "C approved" with its ten named limits
unchanged, Level A is closed the same day at bounded-closure level with its
named limits unchanged, and the bounded ADR-0006 spike tranche is authorized
as one isolated execution lot on disposable database `authority_pro_ld_spike`
(test-scoped code only; inputs named in the brief §4). The bounded ADR-0006
spike was then executed on 2026-12-24 as one isolated run (run
`f89ac7af-7edf-4f48-892b-7214af01c209`): option 1 (Spring Modulith 2.1.3 JDBC
event publication) passed rows 1–5, 11 and 12 and failed rows 6–10; option 2
(spike-owned explicit outbox) passed all 12 rows; the disposable database was
created and dropped by the guarded tool, the main database was never opened
and stayed at V1, and the retained test-only evidence is listed in the record.
On the same day, under the owner instruction "fait tt apart le H09 pour passer
a la production proproment" (answers: option 2 outbox explicite; valeurs du
spike; préparer sans déployer; Standard/PITR maintenant, volumes réels
reportés), the owner selected option 2 in the dated decision record: ADR-0006
becomes ACCEPTED, the outbox/inbox contract §9 owner gates are decided with
production parameters equal to the spike values (8 attempts, 1 s initial
delay, 5 min cap, 30 s lease, 1 h publication retention, 24 h inbox retention,
1 h replay window), and the production-readiness programme increments P1–P5
are authorized (H09 excluded; prepare without deploying; Standard/PITR
designed and validated on a disposable database with real-volume acceptance
withheld). Increment P1 durable publication runtime is implemented and remotely
qualified on disposable databases (CI run `51605181175` at `c06d1cd`); P2
scheduler/worker/idempotency/observability remotely qualified on disposable
databases (CI run `51622161106` at `bba6878`); P3 Runtime-root durable workflow
runtime implemented locally and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`; a separate
COMMANDER PBC/UI is not started; P4 production hardening preparation has
landed as templates and a runbook (not deployed, not activated) with a
disposable Standard/PITR validation passed locally and remotely qualified in CI
run `51657387481` at `7ff5c2e` (all five jobs passed); P5 is recorded in the Level D exit
evidence and release record: Level D exit evidence is recorded at
bounded-implementation level (not a production release, deployment or
activation; H09 excluded; real-volume acceptance withheld); the main database
stays at V1. A separate OIDC staging qualification runbook and checklist is
prepared (preparation only, not executed).

- [Level D entry decision brief — owner decision recorded 2026-12-24 (option A)](19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md)
- [ADR-0006 spike evidence record — executed 2026-12-24](19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md)
- [ADR-0006 decision record — option 2 selected 2026-12-24, production programme authorized](19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md)
- [Production hardening runbook — prepared, not deployed (P4)](19-LEVEL-D-EXECUTION/03-PRODUCTION-HARDENING-RUNBOOK.md)
- [Level D exit evidence and release record — P5 bounded exit (not deployed)](19-LEVEL-D-EXECUTION/04-LEVEL-D-EXIT-EVIDENCE-AND-RELEASE-RECORD.md)
- [OIDC staging qualification runbook and checklist — prepared, not executed](19-LEVEL-D-EXECUTION/05-OIDC-STAGING-QUALIFICATION-RUNBOOK.md)
- [Staging S0 owner decision dossier for hosted staging — prepared, not signed](19-LEVEL-D-EXECUTION/06-STAGING-S0-OWNER-DECISION-BRIEF.md)
- [Hosted staging pre-purchase preparation runbook — prepared, not executed](19-LEVEL-D-EXECUTION/07-HOSTED-STAGING-PREPARATION-RUNBOOK.md)

## Engines and layers — readiness preparation (documentation only)

Prepared 2026-12-31 from the verified state: this dossier maps the platform
engines (FND-12 to FND-24 and the 64 engine targets) and the twelve logical
layers to what exists, what is missing, the owner decision or ADR that blocks
each one, and a proposed first executable increment. Nothing in it is approved
or implemented; every increment needs a separate explicit owner go and no
capability status changes.

- [Engine and layer readiness dossier — prepared, not authorized](20-ENGINES-AND-LAYERS/00-ENGINE-AND-LAYER-READINESS-DOSSIER.md)

## Templates and fixtures

- [ADR template](14-TEMPLATES/ADR-TEMPLATE.md)
- [Draft-2020-12 foundation manifest schema](14-TEMPLATES/MODULE-MANIFEST.schema.json)
- [Valid manifest fixture](14-TEMPLATES/MODULE-MANIFEST-TEMPLATE.json)
- [Intentionally invalid fixture](14-TEMPLATES/MODULE-MANIFEST-INVALID.json)

These fixtures describe a restricted static first-party descriptor, not a complete
marketplace installer. JSON validity does not establish trust or grant permissions.

## Architecture decision records

- [0001 — Approved Angular/Spring Boot; versions proposed](adr/ADR-0001-stack.md)
- [0002 — Approved modular monolith; tooling proposed](adr/ADR-0002-modular-monolith.md)
- [0003 — Approved shared RLS strategy; policies proposed](adr/ADR-0003-multi-tenancy.md)
- [0004 — Approved monorepo](adr/ADR-0004-monorepo.md)
- [0005 — Approved session/provisioning orientations; details proposed](adr/ADR-0005-sessions.md)
- [0006 — Accepted durable-publication selection: option 2 explicit transactional outbox](adr/ADR-0006-outbox.md)
- [0007 — Proposed Flyway migrations](adr/ADR-0007-flyway.md)
- [0008 — Approved first-party execution; tooling proposed](adr/ADR-0008-plugin-runtime.md)
- [0009 — Proposed scripting boundary](adr/ADR-0009-script-engine.md)
- [0010 — Candidate versions and bounded compatibility evidence](adr/ADR-0010-java-spring-versions.md)
- [0011 — Approved API orientations; detailed contracts proposed](adr/ADR-0011-api-versioning.md)
- [0012 — Approved atomic session cap](adr/ADR-0012-atomic-session-cap.md)
- [0013 — Accepted production HTTP profile](adr/ADR-0013-production-http-profile.md)
- [0014 — Proposed named exports and module edges](adr/ADR-0014-named-module-exports.md)
- [0015 — Accepted main-database level (X-01)](adr/ADR-0015-main-database-level.md)
- [0016 — Accepted backup and recovery targets (DEC-006)](adr/ADR-0016-backup-recovery-targets.md)
- [0017 — Accepted CI security gates and SBOM (DEC-007)](adr/ADR-0017-ci-security-gates.md)
- [0018 — Accepted audit retention and guarded purge (T6)](adr/ADR-0018-audit-retention.md)
- [0019 — Guarded operator account lifecycle (G2b)](adr/ADR-0019-guarded-account-lifecycle.md)
- [0020 — Guarded operator password reset (G2b)](adr/ADR-0020-guarded-password-reset.md)
- [0021 — Guarded operator global session revocation (G2b)](adr/ADR-0021-guarded-session-revocation.md)
- [0022 — Maintenance tenant enumeration for audit retention (V9)](adr/ADR-0022-maintenance-tenant-enumeration.md)
- [0023 — Orphan-tenant enumeration for audit retention (V10)](adr/ADR-0023-audit-orphan-tenant-enumeration.md)
- [0024 — Audit tamper evidence: threat model (proposed)](adr/ADR-0024-audit-tamper-evidence.md)
- [0025 — Accepted bounded security-attempt admission for access denials](adr/ADR-0025-bounded-attempt-admission.md)
- [0026 — Accepted identity control-plane audit append (documented exception, option A)](adr/ADR-0026-identity-control-plane-audit-append.md)
- [0027 — Accepted authenticated backup-manifest provenance (option A)](adr/ADR-0027-authenticated-backup-manifest-provenance.md)
- [0028 — Accepted backup passphrase escrow (offline vault)](adr/ADR-0028-backup-passphrase-escrow.md)
- [0029 — Accepted single registry authority (one read model, logical views)](adr/ADR-0029-registry-consolidation.md)
- [0030 — Accepted separate catalogue and UCC dialect (manifest 0.1.0 untouched)](adr/ADR-0030-catalogue-ucc-separation.md)
- [0031 — Accepted COMMANDER/Runtime and single durable publication boundary](adr/ADR-0031-commander-runtime-durable-publication.md)
- [0032 — Accepted four independent gates: entitlement, license, flag, permission](adr/ADR-0032-entitlement-license-flag-permission.md)
- [0033 — Accepted AI Gateway and tool authorization boundary](adr/ADR-0033-ai-gateway-tool-authorization.md)
- [0034 — Accepted business-module composition root and manifest dialect](adr/ADR-0034-business-module-composition-root.md)
- [0035 — Accepted Level C extensibility contracts (design baseline only)](adr/ADR-0035-level-c-extensibility-contracts.md)
- [0036 — Accepted Control Center runtime bootstrap client library (unwired)](adr/ADR-0036-control-center-runtime-bootstrap-client.md)
- [0037 — Accepted Authority Control Center OIDC federation](adr/ADR-0037-identity-oidc-federation.md)
- [0038 — Accepted Control Center runtime bootstrap production operating model (design baseline only)](adr/ADR-0038-control-center-runtime-bootstrap-production-operations.md)

## Reference

- [Glossary](GLOSSARY.md)
- [Immutable founding blueprint](MASTER-BLUEPRINT.md)

Run `npm test` and `npm run check:docs` from the repository root. The archive is
preserved, not rewritten to match the renamed product or the staged delivery scope.
