# Implementation Evidence Matrix

**Decision status:** N/A — read-only audit output.
**Delivery status:** PHASE 0 OUTPUT. Evidence is dated and anchored to the Phase 0
baseline `27e9b14`; each phase increment below cites its own evidence revision. These
revisions are evidence anchors, not the current HEAD: the Phase 3 increments are tied
to `606104f`, the L05 isolation checks to `9e19a2b`, the atomic session cap to
`56e5662`, its lock-timeout and rotation checks to `dfaf1f8`, the parallel RLS
concurrency checks to `9def7f2`, the revocation checks to `55ba979`, the nested
transaction checks to `131eb81`, and the green three-job CI run to `841914b`.
**Document validation status:** DRAFT — awaiting Gate G0 owner approval.

## 1. Evidence hierarchy used by the Foundation 9.5 programme

| Level | Meaning |
|---|---|
| E0 | No evidence / unknown |
| E1 | Documentation claim only |
| E2 | Source inspection |
| E3 | Automated test evidence |
| E4 | Integration / packaged test evidence |
| E5 | Isolated security, failure or performance qualification |
| E6 | Production-like operational drill and owner acceptance |

A capability is never upgraded because a document asserts it. This matrix records the
highest level actually observed on 2026-12-01.

## 2. Capability matrix

| Capability | Claim | Evidence | Level | Gaps |
|---|---|---|---|---|
| Backend skeleton | Spring Boot application with five closed Modulith roots and zero inter-module edges | `PlatformArchitectureTest`, clean `check:backend` run | E4 | Non-null verification only |
| Configuration guard | Refuses Java/command-line/security overrides; loopback-only port; fixed properties | `SkeletonSettingsTest`, `PackagedSkeletonIT` | E4 | Production launcher mode absent |
| HTTP probes | Only liveness/readiness exposed, readiness 503 until complete | Packaged integration tests | E4 | None observed |
| API contract | Ten committed /api/v1 operations; a document regenerated from the controllers has the same path/method set | `OpenApiContractDriftTest` (complete identity and inventory composition, refused-connection datasource stub) | E3 local | Status codes, payload schemas and descriptions stay hand-curated and are not compared; runtime authorization remains L05/L06 evidence |
| Database environment | Dedicated PostgreSQL 16.15 container, distinct roles and DPAPI secret | `tools/local-environment.mjs`, README evidence sections | E4 local | Restore drill not run |
| Data model | V1–V10 migrations, RLS FORCE, tenant context checks; V1–V10 apply and validate on disposable pinned databases | Isolated qualification scripts L03–L06; disposable draft and T4/T5 journeys; `CiMigrationQualification` asserts V1–V10 locally and remotely (run 47155535863) | E4/E5 isolated; E4 remote | Main stays V1 (X-01 decided B, `ADR-0015`); database modes refuse it; no upgrade-from-existing-data path |
| Login throttle durability | Five failures per source in fifteen minutes block authentication; rows persist in `identity.login_throttle` and are shared by every instance | V6 applied and validated locally and in CI; two browser journeys through the JDBC throttle; `CiMigrationQualification` asserts V1–V10 and two-instance durability; `JdbcLoginThrottleQualification` for window expiry, 1024 bound and refused inputs | E3/E4 local; E5 isolated | Account-level locking, distributed rate limits and load-level concurrency stay out of scope |
| Audit engine | Atomic audit with protected state, attempt stream; a 90-day retention tool enumerates tenants and audit tenant identifiers, counts and, only when activated, purges qualification databases including orphan-tenant rows, and appends `audit.retention.executed`; the owner-approved ADR-0024 slice B adds an unkeyed anchored digest over canonical audit rows (`audit.integrity.anchored`), a guarded digest/verify tool and a sealed-manifest anchor block | L04 isolated qualification, 36 checks, rerun 2026-12-03; `tools/audit-retention.mjs` with 10 refusal/statement tests and an executed dry run and purge on the disposable database (1/1/1 removed, newer rows preserved, record verified); V10 orphan proof `tenants=3 orphans=2 observed=2/0/0`, `2/0/0` removed, recent orphan preserved, repeats 0/0/0 (2026-12-03); `tools/audit-integrity.mjs` with 9 statement/refusal/digest tests and a manifest audit-block test (2026-12-04) | E5 isolated; E4 local (retention); E3 unit (anchored digests) | Activation and main-database scope are owner decisions; the anchored digest has not run end to end; slices C, A and D deferred |
| Identity and access | JDBC sessions, CSRF, operator-only provisioning, scoped grants, atomic session cap, parallel RLS isolation, nested transaction isolation, revocation cuts authorization and ends the session at the profile read, session inventory with opaque references, targeted and bulk self-service revocation, guarded administrative disable/enable with forced session purge and atomic version-2 audit, guarded operator password reset with BCrypt rewrite, revision bump, forced session purge and atomic version-2 audit, guarded operator global session revocation with atomic version-2 audit | L05 isolated qualification, `checks=47`, rerun 2026-12-03 after the schema guard became version-aware (previously required throttle tables unconditionally, which failed the V4 database from V6); G2a/G2b controller, adapter, service and component tests; 8 lifecycle, 11 reset and 7 revocation tests with local end-to-end runs on the disposable database; V1–V10 green locally and remotely at `2511ec9` (run 47155535863) | E5 isolated; E4 local and remote | Throttle distribution and cookie profile untested; lifecycle, reset and global revocation are command-only (no HTTP administrative API, no email flow) |
| Protected inventory | Compiled descriptors, permissioned read | L06 isolated qualification, 19 checks, rerun 2026-12-03 on its retained V1–V10 database (V5 script still pinned) | E5 isolated | Dynamic lifecycle deferred |
| Frontend shell | Login, scope selection, overview, inventory, audit, preferences, i18n, RTL | 113 unit tests at this revision; two authenticated journeys passed in Chromium against the disposable `authority_pro_l07_ui_test` database on 2026-12-01 and again after V8, V9 and V10 on 2026-12-03 (`L07_UI_JOURNEYS_OK journeys=2`) | E3/E4 local | Journeys are owner-gated, local-only, run on a dedicated disposable database and never run in CI |
| Public screens | Login, not-found, responsive and accessibility checks | Earlier browser qualification, commit `4573701` | E4 local | Not reproducible in CI |
| Observability | Correlation ID, structured JSON access logs, bounded request counter; a Prometheus scrape exposed read-only and reachable only by a direct loopback GET without forwarding headers; six alert rules that may reference only families the scrape emits | Source inspection, unit coverage, `HttpBoundaryTest` scrape tests (loopback 200, other peer/method/header 403, rules consistency), [observability gate](phase-3/01-OBSERVABILITY-GATE.md) | E3 local | No Prometheus server, Alertmanager, delivery channel or latency baseline; pool rule verified structurally only |
| Documentation tooling | Links, index, Mermaid, manifest fixtures, counters, backend and tooling test-count agreement and CI anchor agreement validated | `validate-docs`, 163/163 tool tests, 0 errors | E4 local | Checks count and CI-anchor consistency against the qualified snapshot, not remote greenness |
| CI | Documentation, frontend, backend, security and migrations jobs defined, and all five green remotely | `Foundation checks` run 47276326538 at `4c875ff` (2026-12-04, V1–V10) | E4 remote | No required-check branch policy |
| Backend quality gates | Compiler, ArchUnit, unit and packaged tests; JaCoCo gate at 55% line / 53% branch (measured 63.49% / 56.16%); Spotless 2.44.3 with Palantir Java Format 2.50.0 checks all 214 Java sources at `process-sources` (introduced 2026-12-04) | Clean verify | E4 local | No mutation threshold |
| Frontend quality gates | TypeScript build, Vitest, ESLint, Prettier and coverage thresholds (87/80/88/90; measured 87.93/82.11/89.65/91.1) | `ng build`, `npm run test:coverage`, `npm run lint`, `npm run format:check` in the CI frontend job | E3/E4 | No E2E or Angular template linting |
| Supply chain | Version pins in manifests, Maven wrapper checksum, SHA-pinned actions, weekly Dependabot; gitleaks and Trivy scans, license report and CycloneDX SBOM in CI ([ADR-0017](../adr/ADR-0017-ci-security-gates.md)) | Manifest inspection, `dependabot.yml`, `security` job green at `8160d1e` | E4 remote | Ignore list untested against a real finding; SBOM unsigned and 90-day retention |
| Backup / restore | Same-cluster V1 drill passed: dump and restore with equal catalog and Flyway fingerprints; targets decided by [ADR-0016](../adr/ADR-0016-backup-recovery-targets.md) (Lite 24 h / 4 h; Standard 15 min / 1 h conditional); runbook records failure model, cadence, retention and procedures; guarded backup `create` and `verify` delivered, and the demo source executed end to end on 2026-12-03 (54,484-byte sealed V9 archive, 646 ms dump, 668 ms restore, equal catalog and Flyway fingerprints, `acceptanceEvidence: false`, local destination); the main source has never been executed; a guarded demo source (`--source demo`, disposable `authority_pro_l07_ui_test` now existing at V10, separate series, `acceptanceEvidence: false`, refused as main evidence) with a history check that accepts any contiguous released V1–V10 history rather than a hard-coded V1–V5 list; new manifests carry an `audit` anchor block (ADR-0024 slice B) that `verify` recomputes after restore when present (unit-tested 2026-12-04, not yet executed end to end); [off-site drill plan](phase-8/01-OFFSITE-DRILL-PLAN.md) prepared with a deferred destination and a synthetic DÉMO volume | [Runbook](phase-8/00-BACKUP-RESTORE-RUNBOOK.md), [drill plan](phase-8/01-OFFSITE-DRILL-PLAN.md), `restore:drill` evidence `tmp/restore-drill/b9ebe6b3-5a92-4154-a3f9-591afb291757.json` (ignored), demo backup evidence `tmp/backup-run/a696a647-...json` and `...41fbb1b9-...json` (ignored), `backup-run` tool tests | E4 local (drill and demo backup); E2 (main backup tooling and plan) | No main archive; no off-host destination, seeded volume or timing; no PITR, key escrow or timed drill |
| Performance | Skeleton-scope smoke on the packaged artifact: three scenarios, 200 measured requests each, 1 s p95 / 2 s p99 ceilings, counter cross-check, evidence JSON; local p95 4.6–7.2 ms, heap 44.9 MB under `-Xmx256m` | `PerformanceBaselineIT`, [baseline](phase-10/00-PERFORMANCE-BASELINE.md) | E3/E4 local | No database-backed, authenticated, multi-client or soak measurement; no SLO; bundle budgets only for the frontend |
| Production deployment | Application profile fails closed and hardens transport; a proxy template and a CSP generator exist, and the built bundle loaded in Chromium under the generated document policy on 2026-12-01 | `authority-skeleton-production.properties`, `ProductionHttpProfileTest`, `ProductionHttpContextTest`, `UntrustedForwardedHeadersTest`, `csp-hashes` tool tests, L07 journey evidence `4c137052` | E3/E4 local | X-01 decided B (`ADR-0015`): no launcher mode, datasource path or TLS/proxy rehearsal; the CSP load used the local test server, not nginx or TLS |

| Master directive Phase 0 audit | Capability classification against the final-socle vision: five roots, eleven transversal mechanisms, three deployment modes, owner decisions and increments G1–G13 | [Phase 0 audit](MASTER-DIRECTIVE-PHASE-0-AUDIT.md) | E1 (documented audit) | No implementation was started; G1 is the next reversible increment |

## 3. Test counts at the observed revision

| Suite | Result | Command |
|---|---|---|
| Backend unit/architecture/contract | 245 passing, 0 failures (local clean verify 2026-12-03 with the metadata redaction tests and global session revocation; 237 with the operator password reset, 226 with the administrative lifecycle, 218 with session inventory, 208 with G2a, 204 on 2026-12-01) | `mvnw test` |
| Backend packaged integration | 8 passing (clean verify locally 2026-12-02; 7 at `131eb81` and in CI at `841914b`, 2026-11-28) | `check:backend` (clean verify) |
| Frontend unit | 113 passing across 16 files (local 2026-12-02 with G2b; 105 with G2a, 100 in CI at `841914b`) | `frontend: npm test` |
| Documentation tooling | 163 passing | `npm test` |
| Documentation validation | 0 errors, 90 documents, 1061 links, 12 diagrams | `npm run check:docs` |
| Isolated qualifications | L04 36 checks, L05 47 checks, L06 19 checks; main database and protected containers unchanged | `npm run audit:l04`, `identity:l05`, `inventory:l06`, `environment:verify` |
| Authenticated browser journeys | 2 passing in Chromium (Playwright 1.65.1) against the disposable `authority_pro_l07_ui_test` database on 2026-12-01 and on 2026-12-03 after V8 and V9; main and other databases unchanged, protected containers unchanged | `node tools/l07-ui.mjs run` (owner-gated, local) |

The backend numbers replace earlier counts of 65/4 (L02) and 151/7 (L06) still present
in some documents; the drift is recorded in the
[documentation drift report](DOCUMENTATION-DRIFT-REPORT.md).

## 4. What is explicitly not proven

- Login throttling across instances or restarts (in-memory, bounded at 1024 sources).
- Account disablement now purges stored sessions, but only through the guarded
  `disable-local`/`enable-local` command on the disposable database; password reset
  works only through the guarded `reset-local` command; global session revocation
  works only through the guarded `revoke-sessions-local` command; no administrative HTTP
  surface, remote run of the new mode or production execution exists.
- Production cookie flags and HTTPS enforcement are proven only at slice level; there
  is no launcher mode or TLS/proxy rehearsal, and the Angular-document CSP has been
  loaded only on the local test server (plain HTTP, 2026-12-01).
- Audit retention, redaction and tamper evidence.
- Backup restore beyond the same-cluster V1 drill: no off-host copy, point-in-time
  recovery, real-volume timing or RPO/RTO target.
- Any representative, database-backed or authenticated performance characteristic;
  the skeleton smoke covers probes and denials only.
- Authenticated browser journeys in CI, or against a main or production-like
  database: the 2026-12-01 run used the disposable `authority_pro_l07_ui_test`
  database through a local, owner-gated tool.

## Related documents

- [Baseline file inventory](BASELINE-FILE-INVENTORY.md)
- [Open risks and unknowns](OPEN-RISKS-AND-UNKNOWNs.md)
- [Foundation 9.5 adapted plan](FOUNDATION-9.5-ADAPTED-PLAN.md)
