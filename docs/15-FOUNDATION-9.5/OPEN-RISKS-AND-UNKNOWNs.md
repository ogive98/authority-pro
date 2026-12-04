# Open Risks and Unknowns

**Decision status:** N/A — read-only audit output.
**Delivery status:** PHASE 0 OUTPUT. No mitigation is implemented or closed by this document.
**Document validation status:** DRAFT — awaiting Gate G0 owner approval.

## 1. Labels

Each entry uses one of: CONFIRMED FROM SOURCE, CONFIRMED BY TEST EVIDENCE,
DOCUMENTED CLAIM ONLY, INFERRED — VERIFY, UNKNOWN, NOT VERIFIED.

## 2. Foundation risk register mapped to observed evidence

| ID | Risk | Severity | Observed evidence | Label | Required closure |
|---|---|---:|---|---|---|
| R-001 | Blueprint identifies AUTHORITY ONLINE | Critical | Drift D-01 | CONFIRMED FROM SOURCE | Phase 1 identity correction with preserved history |
| R-002 | README claims no frontend | High | Drift D-02 | CONFIRMED FROM SOURCE | Phase 1 correction |
| R-003 | Status drift between code, tests and documents | High | Drift D-03, D-04, D-09 | CONFIRMED FROM SOURCE | Single current-state source plus validator checks |
| R-004 | RLS unproven under pool reuse and concurrency | Critical | CLOSED 2026-11-28: L05 `checks=44` (`9def7f2`) proves no stale tenant context after commit/rollback on a reused connection, cross-tenant write denial, and isolation under four simultaneous tenant-scoped transactions with a parallel cross-tenant write refused | CONFIRMED BY TEST EVIDENCE (closed) | None under the restricted runtime role; load-level and multi-instance concurrency remain outside scope |
| R-005 | Concurrent session cap race | High | CLOSED 2026-11-28: advisory-lock cap proven by L05 `checks=42` (`56e5662`, `dfaf1f8`) — four parallel logins leave the three newest, lock timeout fails closed with no inserted row, rotation keeps three | CONFIRMED BY TEST EVIDENCE (closed) | None for the cap; distributed throttling remains R-006 |
| R-006 | Login throttle is not distributed | High | CLOSED 2026-12-02 at application scope: V6 stores bounded per-source failures in `identity.login_throttle` (owner-owned, runtime DML only), two instances observe the same counter in `CiMigrationQualification` and `JdbcLoginThrottleQualification`, and both local browser journeys authenticated through it; thresholds stay five failures per fifteen minutes and 1024 sources | CONFIRMED BY TEST EVIDENCE (closed) | Account-level locking, cross-region rate limiting and load-level concurrency remain outside scope |
| R-007 | Production cookie profile incomplete | Critical | `Secure=false`, SameSite Lax, loopback HTTP only | CONFIRMED FROM SOURCE | TLS profile, secure cookie, browser test |
| R-008 | Audit retention, redaction and integrity unproven | High | PARTIALLY CLOSED 2026-12-04: a 90-day window is decided; V9 and V10 grant identifier-only enumeration; the guarded retention tool counts and, when activated on a qualification database, purges scoped and orphan rows and appends `audit.retention.executed`; the main database is refused. Metadata redaction is enforced by the strict allowlist and credential-like values are rejected by explicit tests. The owner approved [ADR-0024](../adr/ADR-0024-audit-tamper-evidence.md) slice B on 2026-12-04: the `audit.integrity.anchored` taxonomy, the guarded digest/verify tool and the backup manifest `audit` block are implemented and unit-tested (163 tool tests, 245 unit and 8 packaged backend tests) but no anchor or verification ran end to end on a qualification database. Slices C, A and D remain deferred; activation, main-database scope and an executed anchor/verify proof remain open | PARTIALLY CLOSED | Activation, main-database scope and an executed anchored-digest qualification |
| R-009 | Runtime described beyond implementation | High | Outbox ADR is PROPOSED; no worker code | CONFIRMED FROM SOURCE | Code-to-contract status map; defer implementation |
| R-010 | No frontend CI job | High | CLOSED 2026-11-28: frontend job added (`841914b`); 100 Vitest tests and the production build are green remotely | CONFIRMED BY TEST EVIDENCE (closed) | No E2E or authenticated browser job |
| R-011 | Backup and restore never proven | Critical | CLOSED 2026-11-30 for the same-cluster V1 drill: `authority_pro` dumped read-only (16,223 B, 282 ms), restored (199 ms), catalog and Flyway fingerprints equal, target dropped, container stopped; evidence `tmp/restore-drill/b9ebe6b3-5a92-4154-a3f9-591afb291757.json` | CONFIRMED BY TEST EVIDENCE (closed at drill scope) | None for the drill; off-host copy, PITR, real-volume timing and measured targets remain open under ADR-0016 acceptance |
| R-012 | No performance evidence | High | PARTIALLY CLOSED 2026-12-01: `PerformanceBaselineIT` measures the packaged artifact without a database (three scenarios, 200 requests each, p95 4.6–7.2 ms locally, heap 44.9 MB under `-Xmx256m`, evidence `backend/target/perf-baseline.json`); no database-backed, authenticated, multi-client or soak measurement and no SLO exists | PARTIALLY CLOSED | Workload model on an authorized disposable database, then thresholds and SLOs |
| R-013 | Supply-chain policy incomplete | High | Advanced 2026-11-30 at `8160d1e`: actions pinned, weekly Dependabot, gitleaks, Trivy dependency scan (blocking on fixable HIGH/CRITICAL), license report and CycloneDX SBOM in CI under ADR-0017 (run 46399265373 green) | PARTIALLY CLOSED | Signed long-term SBOM, migration qualification and a tested ignore-list policy |
| R-014 | Scope could over-engineer the foundation | High | Eleven-phase programme against a small dedicated instance | INFERRED — VERIFY | Phase gates and deferral policy |
| R-015 | Tooling could overwrite uncommitted work | Critical | Clean tree, zero untracked files at baseline | CONFIRMED BY TEST EVIDENCE | Keep file allowlists and Git-state checks |
| R-016 | Revoked account or membership kept its authorization | Critical | Found and fixed 2026-11-28 (`55ba979`): authorization reads ignored `identity.users.status`, so a disabled account kept scoped grants. L05 `checks=46` (`55ba979`, rerun at `checks=47` `131eb81`) proves a disabled account loses profile, scope and audit grant, a disabled membership loses scope, and `/auth/me` ends the session on an empty profile. G2a adds self-service revocation of every other session (2026-12-02); the guarded operator lifecycle (2026-12-03, V7) disables or enables one account and deletes its stored sessions in the same audited transaction | CONFIRMED BY TEST EVIDENCE (closed); purge verified locally on the disposable database | Disablement is command-only (no administrative HTTP surface); executions against a main or production database remain forbidden; multi-instance caches remain outside scope |
| R-017 | Locked-out or compromised credential had no recovery path | High | CLOSED 2026-12-03 (V8, ADR-0020): the guarded `reset-local` mode rewrites the BCrypt hash after locking the credential row, bumps the authorization revision, purges every stored session and appends `identity.password.reset` in one transaction; the provisioner can write but never read a stored hash. Eleven unit tests and a local end-to-end reset on the disposable database prove the new credential authenticates, the old one is refused and prior sessions are gone | CONFIRMED BY TEST EVIDENCE (closed) | Reset is operator-only and command-only; email self-service reset, MFA recovery and an administrative HTTP surface remain absent |

## 3. Additional risks found during Phase 0

| ID | Risk | Severity | Evidence | Label | Required decision or closure |
|---|---|---:|---|---|---|
| X-01 | Main database is at V1 while code expects V2–V5 | Critical | DECIDED 2026-11-30 (`ADR-0015`, option B): main stays at V1; `data-local`, `migrate-local` and `provision-local` refuse to start with `MAIN_DATABASE_NOT_QUALIFIED` unless the disposable database is selected (`SkeletonSettingsTest`, `PackagedSkeletonIT`). The P4 restore-drill trigger is met; the [revisit brief](X-01-REVISIT-BRIEF.md) maps preconditions and options | CONFIRMED FROM SOURCE (decided) | Owner decision on reopening A/B; any migration requires the five preconditions of the Phase 2 map |
| X-02 | No production profile exists | High | Partially mitigated 2026-11-30 (`ADR-0013` accepted): the application `production` profile fails closed on a missing HTTPS URL, proxy allow-list, Secure cookie or `__Host-` session name, and emits HSTS behind an allow-listed proxy. Launcher activation, TLS deployment and the Angular-document CSP remain absent | CONFIRMED FROM SOURCE (open) | Deployment rehearsal once X-01 is decided |
| X-03 | CI actions not pinned to immutable SHAs | High | CLOSED 2026-11-28: `checkout` and `setup-node` pinned to their v4.4.0 commit SHAs; `setup-java` was already pinned (`841914b`) | CONFIRMED FROM SOURCE (closed) | None observed |
| X-04 | Authenticated browser journeys never observed | High | PARTIALLY CLOSED: two Playwright 1.65.1 Chromium journeys passed locally against the disposable `authority_pro_l07_ui_test` database on 2026-12-01 and again on 2026-12-03 after V9 and V10 (login, company scope, permissions, inventory, audit, preferences, FR/EN/IT/AR + RTL; latest evidence `tmp/l07-ui/journey-2335c55e-1a20-4834-b7aa-1ca2c2209a85.json`, ignored). No E2E job in CI and no journey against main or production-like data | PARTIALLY CLOSED | E2E job in CI and authenticated acceptance against authorized main data |
| X-05 | Validator cannot detect stale status claims | Medium | PARTIALLY CLOSED 2026-12-01: `validate-docs.mjs` now checks tooling test-count agreement across status documents and CI anchor agreement against the declared qualified snapshot revision; it cannot verify remote greenness or arbitrary status prose | PARTIALLY CLOSED | Machine-readable evidence ledger (A1) and remote `gh run` checks remain |
| X-06 | No lint, formatting or coverage gate in either application | Medium | PARTIALLY CLOSED 2026-12-01: frontend enforces ESLint, Prettier and Vitest coverage thresholds (87/80/88/90); backend enforces a JaCoCo line/branch gate (55%/53%). Java formatting is enforced from 2026-12-04 by Spotless 2.44.3 with Palantir Java Format 2.50.0 at `process-sources` (first application normalized 214 files; local clean verify green); mutation testing remains absent | PARTIALLY CLOSED | Mutation threshold |
| X-07 | Security response headers incomplete | Medium | Partially mitigated: frame, referrer, permissions, nosniff and `frame-ancestors` on all application responses (2026-11-28); HSTS `max-age=15768000` emitted behind an allow-listed proxy in the production profile (2026-11-30, tested at slice level); the Angular-document CSP is generated per build by `tools/csp-hashes.mjs` and embedded in the `deploy/nginx` template (2026-11-30), but no browser load under it is observed | CONFIRMED FROM SOURCE (open) | Deployment proxy headers and a browser check of the Angular build under the CSP |
| X-08 | Session throttling has no persistence or edge limit | High | Same as R-006 plus no reverse-proxy configuration | CONFIRMED FROM SOURCE | Deployment profile decision |

## 4. Unknowns that must not be guessed

| ID | Unknown | Label | How it will be resolved |
|---|---|---|---|
| U-01 | Actual behavior of RLS under a reused pooled connection across tenants | RESOLVED (2026-11-28, L05 `checks=44`): single-connection reuse and four simultaneous tenant-scoped transactions show no leakage; parallel cross-tenant write refused | Closed |
| U-02 | Maximum concurrent sessions under parallel logins | RESOLVED (2026-11-28, L05 `checks=42`): four parallel fresh sessions leave exactly three; timeout and rotation covered at `dfaf1f8` | Closed |
| U-03 | Restore duration and integrity for the real data volume | RESOLVED for the current empty V1 dataset (2026-11-30): dump 282 ms, restore 199 ms, catalog identical | Re-measure before any production or real-volume claim |
| U-04 | Audit retention needs and legal constraints | DECIDED 2026-12-02 (owner): 90-day window; guarded tool shipped disabled, qualification databases only | ADR-0018, activation decision, then policy |
| U-05 | Production topology and RPO/RTO | PARTIALLY RESOLVED (2026-11-30): RPO/RTO decided by [ADR-0016](../adr/ADR-0016-backup-recovery-targets.md) (Lite 24 h / 4 h; Standard 15 min / 1 h conditional); guarded backup tool delivered; its demo source was executed on 2026-12-03 (synthetic V9 archive, restore 668 ms, non-acceptance), the main source has never been executed, and the local test destination is not off-host; hosting topology still unknown | Hosting decision at deployment; timed off-host drill before any target is verified |
| U-06 | Remote CI results at HEAD | RESOLVED (2026-11-28, `841914b`): documentation, frontend and backend jobs green, backend clean verify included; earlier runs failed before the backend step on an unavailable Java version string | Closed |
| U-07 | Angular advisory status at the pinned versions | NOT VERIFIED | Dependency scan in the CI security package |
| U-08 | API latency, throughput and memory under representative load | UNKNOWN — skeleton probes and denials are measured (T3, 2026-12-01) and the instrumentation exists (T2); no representative, database-backed workload is measured | Workload model on an authorized disposable database; Phase 10 completion |
| U-09 | Whether the disposable `authority_pro_l07_ui_test` database exists | RESOLVED 2026-12-03 | The database exists at V10: the guarded L07 harness applied ten migrations, two Chromium journeys passed against it before and after the retention work (including after V10), `verify` confirmed its marker and unchanged protected containers, and a sealed demo archive was created and restored with equal fingerprints (non-acceptance evidence) | The demo backup source can target it; main backup still requires an interactive owner passphrase |
| U-10 | Whether any container or database is running | NOT VERIFIED | Phase 0 prohibits access; verify before any later run |
| U-11 | Dependency update cadence and owner availability for upgrades | UNKNOWN | Maintenance policy in the adapted plan |

## 5. Stop conditions

No Phase 3 test, migration, container action or deployment may begin until the owner
approves it explicitly. X-01 is decided ([ADR-0015](../adr/ADR-0015-main-database-level.md),
option B): the main database must not be used or migrated until a restore drill passes
and the owner explicitly reopens that decision; the disposable-database gate does not
authorize creating another database.

## Related documents

- [Existing risk register](../13-IMPLEMENTATION/RISK-REGISTER.md)
- [Implementation evidence matrix](IMPLEMENTATION-EVIDENCE-MATRIX.md)
- [Current state](CURRENT-STATE.md)
