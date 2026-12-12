# Foundation 9.5 — Adapted Plan

**Decision status:** PROPOSED programme adaptation; awaiting owner approval at Gate G0.
**Delivery status:** PARTIAL — individual approved steps are delivered and have bounded evidence; the overall Foundation 9.5 programme is incomplete. L04–L07 are implemented/qualified within isolated/local limits; L08 bounded acceptance was recorded on 2026-12-11 (option A with named limitations; the fourteen items remain NOT RUN and no full PASS is claimed). See [CURRENT-STATE](CURRENT-STATE.md) for dated revisions and changing test totals. This plan authorizes no code, migration, CI edit, database action or deployment.
**Document validation status:** DRAFT.

## 1. Purpose

The official Foundation 9.5 pack is accepted as the governing quality framework, but
executing its eleven phases linearly on a single-owner, single-instance foundation
would trade real hardening for documents. This plan keeps the pack's controls, trims
speculative work, and adds six missing controls identified during Phase 0.

## 2. What is retained from the pack

1. Evidence levels E0–E6 and dated, revision-bound evidence.
2. Gates G0–G10 with mandatory stops and no automatic phase transition.
3. Decision status separated from delivery status.
4. Protected areas (identity, tenancy/RLS, authorization, public contracts, audit,
   migrations, secrets, deployment, recovery) requiring an ADR before change.
5. Numbered decision and risk registers.
6. Read-only baseline discipline before any edit.
7. CI minimum target including frontend, migrations on disposable PostgreSQL, SBOM,
   vulnerability, secret and license checks.
8. Restore and performance proof before any production claim.
9. Threat model and acceptance scenarios per bounded context.

## 3. What is trimmed or deferred

| Pack element | Treatment | Reason |
|---|---|---|
| Linear execution of Phases 4–10 | Design in Phase 2; implement only on a real consumer | Avoid R-014 over-engineering |
| Outbox / worker (Phase 6) | Deferred; PostgreSQL candidate only | No asynchronous use case today |
| Registry lifecycle (Phase 5) | Static inventory only | No third-party components |
| Extensions T1–T3 | Out of scope | No consumer, high risk |
| Configuration hierarchy (Phase 7) | Production profile first; tenant/user scopes deferred | Only platform scope exists |
| Full performance programme (Phase 10) | Baseline measurement early, thresholds after measurement | No workload model yet |

Deferred items keep their target placement and status in the [socle catalogue and reinforcement additions](../02-ARCHITECTURE/TARGET-SOCLE-CATALOGUE.md); deferral removes nothing from the target and authorizes no work.

## 4. Phase map

Delivered rows below do not close their programme gates: in particular the Phase 0 baseline exists but G0 still requires the owner's decision. Effort ranges are retained **historical planning estimates**, not measured durations or a new schedule; the current remediation queue uses relative complexity only.

| Phase | Adapted scope | Gate | Historical indicative effort |
|---|---|---|---|
| 0 | Read-only baseline (this package) | G0 | Done |
| 1 | Documentation truth: drift D-01…D-11, current state, validator extension | G1 | 1 day |
| Decision | X-01 main-database level (ADR-0015, decided); X-02 production topology (ADR-0013, decided); DEC-006 RPO/RTO (ADR-0016, targets decided); DEC-007 CI scans, SBOM and disposable migrations (ADR-0017, delivered) | Owner | Decision meeting |
| 2 | Blueprint: C4, ownership matrix, contracts, OpenAPI, DB map, events, threat model, ADRs; the committed OpenAPI contract now has a mechanical path/method drift gate delivered 2026-12-01 (T10) | G2 | 12–18 days |
| 3 | Security qualification: RLS concurrency, session cap, throttle, cookies/TLS, headers, audit redaction | G3 | 5–8 days |
| 9 (early) | CI: frontend, gitleaks, Trivy, SBOM and disposable V1–V5 migration jobs delivered under DEC-007 ([ADR-0017](../adr/ADR-0017-ci-security-gates.md)), five jobs green at `a25c42a` | G9a | 1–2 days |
| 8 (early) | Restore drill on disposable data passed 2026-11-30. The earlier “demo database not created” state is historical: a synthetic V9 demo backup was created, verified and restored locally on 2026-12-03 (`acceptanceEvidence: false`), not main or off-site evidence. The [off-site drill plan](phase-8/01-OFFSITE-DRILL-PLAN.md) remains unexecuted; later corrected snapshot/dump consistency paths still need isolated verification | G8a | 1–2 days |
| 10 (baseline) | Skeleton-scope three-scenario smoke delivered 2026-12-01 (T3, `PerformanceBaselineIT`, [baseline and proposed protocol](phase-10/00-PERFORMANCE-BASELINE.md)); isolated database implementations now exist, but authenticated/database-backed load, query counts, soak and SLOs remain unmeasured and need separate run authorization | G10a | 2–3 days |
| 4–7 | Only when a consumer exists | G4–G7 | Deferred |

## 5. Additions to the pack

| ID | Addition | Where | Acceptance |
|---|---|---|---|
| A1 | Single-source status (`CURRENT-STATE.md`) plus a machine-readable evidence ledger | Phase 1 | Every normative claim links to dated evidence |
| A2 | Validator extension: required status metadata, index coverage, stale-count detection | Phase 1 | A deliberately stale count fails the check |
| A3 | Lint, formatting and coverage ratchets: ESLint/Prettier/coverage (frontend) and JaCoCo (backend) delivered 2026-12-01; Spotless with Palantir Java Format (backend) delivered 2026-12-04; mutation remains | Quality package | CI blocks on violation |
| A4 | Security headers: CSP, HSTS under TLS, frame-ancestors, Referrer-Policy, Permissions-Policy | Phase 2 design, Phase 3 tests | Header assertions in integration tests |
| A5 | Query-count assertions per endpoint and a three-scenario performance smoke | Phase 2/10 | Smoke delivered 2026-12-01 (T3); query counts and N+1 regression wait for an authorized database slice |
| A6 | Supply-chain and maintenance policy: pinned action SHAs, gitleaks, Trivy (osv-scanner not adopted), CycloneDX SBOM, grouped dependency updates; delivered under DEC-007 at `8160d1e` | CI package | Reports produced on every run |
| A7 | Protected metrics and alert rules for one instance: read-only Prometheus scrape reachable only by a direct loopback GET, six alert rules bound to emitted families; delivered 2026-12-01 (T2) | Quality package | Non-loopback and forwarded scrapes refused; rule-to-scrape consistency tested |
| A8 | OpenAPI contract drift gate: the committed /api/v1 file is compared at build time with a document regenerated from the controllers, path and method sets included; delivered 2026-12-01 (T10) | Phase 2/quality package | Added, moved or removed operation on either side fails the backend job; no database contacted |

## 6. Security acceptance scenarios (Phase 3)

- Tenant A cannot read or write Tenant B data through API, restricted role or pool reuse.
- Rollback, exception and nested-transaction paths clear tenant context.
- Four concurrent logins cannot leave more than three active sessions.
- CSRF rejected without header; cookie flags asserted under the production profile.
- Login throttle is **durable/shared JDBC from V6** (`identity.login_throttle`), not memory-only: the historical `JdbcLoginThrottleQualification` demonstrated two-instance counter sharing. Retain unchanged approved thresholds; reset/window bounds and fail-closed store outage were executed as 2026-12-11 item-2 subchecks, while contention and a fresh two-instance run were not — historical two-instance evidence is not a fresh run. This is distinct from the access/inventory admission facade now wired through `audit.admission` (H04).
- Membership revocation blocks subsequent operations deterministically.
- Audit metadata redacted; ordinary runtime credentials cannot alter audit rows.

## 7. Success metrics

1. 100% of normative status claims carry dated evidence and an E-level.
2. Zero documentation drift detected by the extended validator in CI.
3. CI covers documentation, backend, frontend, security scans and disposable migrations.
4. Six security scenarios at E5; restore drill at E5; performance baseline published.
5. Lint, format and coverage gates enforced where delivered; Java formatting is
   enforced from 2026-12-04 and mutation remains pending; supply-chain reports on
   every run.

## 8. Explicit non-authorizations

This plan does not authorize: editing application code or tests; running migrations;
creating or deleting any database; starting, stopping or inspecting containers;
editing CI; creating branches; committing or pushing; deploying; printing secrets.

## 9. Prioritized remediation and qualification

**Audited gaps and proposed sequencing, not new implementation/security-policy approvals.** P1/P2/P3 below are risk-triage severities (high/medium/low), not mission §13 priorities, Foundation phases or product gates. Owner roles express responsibility, not assigned people. Relative complexity is comparative (small/medium/large), not invented elapsed days. Preserve all preexisting local work and link changing test totals through [CURRENT-STATE](CURRENT-STATE.md); no test or runtime action was performed for this update.

| ID / issue | Severity | Responsible owner role | Dependencies / decision | Acceptance and evidence boundary | Relative complexity | Status |
|---|---|---|---|---|---|---|
| H01 — Absolute 8-hour session expiry is route-local | P1 | Identity/security maintainer | Review a common-session enforcement correction without changing the approved 30 min / 8 h / three-session policy | [`AuthController.me`](../../backend/src/main/java/com/authoritypro/platform/identity/infrastructure/http/AuthController.java) retains its absolute-deadline check; [`CappedSessionRepository.findById`](../../backend/src/main/java/com/authoritypro/platform/identity/infrastructure/session/CappedSessionRepository.java) now deletes an absolute-expired session and returns none. Five focused unit tests cover just-before/at/after boundary, recent activity and missing sessions. Still required: every protected route, session operations, idle/stale/revoked cases and real JDBC/filter paths without first visiting `/auth/me` | Medium | **FIXED LOCALLY 2026-12-05 / unit-tested**; JDBC/filter all-route **subchecks PASS 2026-12-11** (item 3, NOT RUN, 5-second margin) (R-018) |
| H02 — Backup rotation versus manifest provenance | P1 (remaining provenance risk) | Recovery tooling maintainer + security owner | Preserve the existing local rotation repair; authenticated sidecar provenance design and key responsibility are decided in [ADR-0027](../adr/ADR-0027-authenticated-backup-manifest-provenance.md) | [`validatedRetentionPlan`, `validateManifest`, `recoveryWindows`](../../tools/backup-run.mjs) and [focused tests](../../tools/backup-run.test.mjs) reject incomplete/corrupt archive–manifest pairs before any rotation and reject future dates; [`tools/backup-provenance.mjs`](../../tools/backup-provenance.mjs) and its focused tests reject missing/tampered signatures, unknown or revoked keys, relabeling, removed audit blocks, forged dates and non-canonical payloads with ephemeral keys | Small rotation repair; medium provenance design/qualification | **Rotation FIXED LOCALLY / unit-tested**; **PROVENANCE DESIGN APPROVED 2026-12-07 (ADR-0027 option A)**; **REFUSAL TOOLING UNIT-TESTED**; no production key, real signature, destination or backup execution; rollback detection not in scope |
| H03 — Retention deletion commits before durable execution proof | P1 | Audit/data-retention maintainer + security reviewer | Review failure/transaction semantics and owner-approved retention scope before any repair or activation; no change to the existing 90-day policy | [`tools/audit-retention.mjs`](../../tools/audit-retention.mjs) now issues every tenant/global purge and the `audit.retention.executed` insert in one transaction; the record ID is the evidence run ID, so a failure rolls back all deletions. The ten-test retention suite includes four focused on one BEGIN/COMMIT, proof ordering and counts. A file-write failure after commit is reported as committed, never as “no row removed”. Executed on 2026-12-07 in the disposable database at `1a9d5e0`: six synthetic old rows, a failing proof insert restored all six deletions with no record or file, the following real purge committed `2/2/2` with its proof record, a forced evidence-file failure after commit reported the committed transaction truthfully, and a backend killed mid-transaction rolled back with `OUTCOME_UNCONFIRMED`. A fault inside the COMMIT window and main-database scope remain unproven | Medium | **FIXED LOCALLY 2026-12-05 / structural tests**; **fault proof EXECUTED 2026-12-07** (E4 local, disposable database); COMMIT-window injection and main scope OPEN |
| H04 — Denial limiter is not wired to access/inventory writes | P2 | Access/audit security maintainer | Owner selected option A on 2026-12-05: one `audit::attempt-admission` edge and synchronous admission; V6 login throttling stays distinct | [`JdbcAuditAccessPolicy`](../../backend/src/main/java/com/authoritypro/platform/access/infrastructure/persistence/JdbcAuditAccessPolicy.java) and [`JdbcInventoryAccessPolicy`](../../backend/src/main/java/com/authoritypro/platform/access/infrastructure/persistence/JdbcInventoryAccessPolicy.java) now call `AttemptAdmission` in the existing transaction and contain no denial SQL. `access` declares only `audit::attempt-admission`; `access.json` declares the audit dependency. The synchronous limiter keeps 20/source, 600/global and an empty request-path queue while preserving `offer`/`drain` and the 2,000 bound. [ADR-0025](../adr/ADR-0025-bounded-attempt-admission.md) is approved | Medium | **FIXED LOCALLY 2026-12-05 / architecture, unit and packaged tests**; repeated-denial and store-outage **JDBC subchecks PASS 2026-12-11** (item 12, NOT RUN, saturation excluded) |
| H05 — Capability matching ignores `contractType` | P2 | Runtime/contract maintainer | Keep frozen descriptor compatibility and explicit provider responsibility; review before enabling nonempty capabilities | [`ModuleManifestValidator.providers/capabilities`](../../backend/src/main/java/com/authoritypro/platform/runtime/application/ModuleManifestValidator.java) now retain `contractType` and refuse a same-ID/version provider with a different type (`CAPABILITY_TYPE_MISMATCH`); a positive matching-type and a negative different-type fixture pass without weakening existing graph checks | Small | **FIXED LOCALLY 2026-12-05 / validator test**; compiled capability lists remain empty |
| H06 — Identity ownership manifest omits `login_throttle` | P3 | Identity/data-contract maintainer | Reconcile V6 schema ownership with the existing descriptor contract; no schema migration is implied | [`identity.json`](../../backend/src/main/resources/authority-pro/modules/identity.json) now declares the V6-owned relation and [`ModuleCatalogueTest`](../../backend/src/test/java/com/authoritypro/inventory/ModuleCatalogueTest.java) pins it; duplicate ownership was already rejected. No live schema-to-manifest comparison was added | Small | **FIXED LOCALLY 2026-12-05 / catalogue test**; dynamic schema consistency check not implemented |
| H07 — SQL ownership map absent despite one-edge proof | P2 | Architecture + Access/Identity/Tenancy/Audit owners | Inventory existing SQL readers/writers and public contracts; obtain review before changing module boundaries/ADR decisions | [Dependency map §2.1](DEPENDENCY-AND-BOUNDARY-MAP.md#21-observed-cross-schema-sql-map-2026-12-05) lists ten observed caller/target paths: access/identity reads of tenancy and identity tables, audit's membership validation read, runtime schema/privilege validation, and guarded maintenance tools. Access denials now use the approved audit export; `identity` still writes `audit.control_plane_records` directly from four adapters. [ADR-0026](../adr/ADR-0026-identity-control-plane-audit-append.md) approves option A: the four direct writers remain, pinned by an action-code allowlist, ten contract/schema-drift/writer-inventory tests and no boundary change; option B remains future work | Medium | **DOCUMENTED EXCEPTION 2026-12-05 / E3**; runtime ownership/privilege proof remains PENDING |
| H08 — Corrected audit snapshot/dump verification | P1 qualification gap | Audit-integrity + recovery/database maintainers | Approved ADR-0024 slice B only; explicit isolated runtime activation and approved fixtures; H02 provenance limits retained | Qualify corrected canonical serialization, one exported read-only repeatable-read snapshot, fingerprints and `pg_dump --snapshot` together, then isolated restore/anchor/verify, concurrent writes, interruption and malformed/future-window refusal. Preserve old evidence and all preexisting databases; distinguish legacy V1 from audit-bearing schemas and record exact artifact hashes | Medium | **EXECUTED 2026-12-12 at `8d710bb`** on the disposable `authority_pro_l07_ui_test` under one owner go: anchor MATCH, 300 concurrent writer rows captured mid-write by a version-3 manifest, restore with `match.catalog/flyway/audit` true, expected backdated DRIFT, interrupted dump with no pair and a clean rerun, six refusals, main Flyway 1/1. One preparation defect fixed before the conforming run (writer guard role `authority_pro_migrator` → `authority_pro_runtime`, the only holder of the `INSERT` grant). Scope stays qualification-only; no authenticity, main, off-site or production claim |
| H09 — Main/off-host recovery and RPO/RTO | P1 qualification gap | Recovery/database owner + platform/security | Explicit source/target and off-host/key/provenance decisions; representative synthetic volume, approved recovery protocol, H08 as applicable | Measure backup size/duration, verification, restore, loss window and post-restore integrity, including interruption/unavailability and missing keys. 2026-11-30 same-cluster V1 and 2026-12-03 local synthetic demo evidence do not qualify main backup, off-host recovery or PITR; decided Lite/Standard targets remain unmeasured | Large | **DECIDED 2026-12-12 (A×6)** — bounded Lite mechanics qualification, main V1 source only, external medium + isolated machine B, owner-held drill key pinned before the drill, negative cases included; ADR-0016 condition 3 stays unmet. [Dossier](phase-8/02-H09-MAIN-OFFSITE-RECOVERY-DOSSIER.md) holds the exact gated commands. **EXECUTION DEFERRED 2026-12-12 by owner** (no machine-B restore, no negative run, no acceptance); H09 stays open; no main/off-host run authorized here |
| H10 — Integrated application qualification | P1 qualification gap | QA/security/platform owners | Explicit L08 activation; disposition of H01–H09 as applicable; CI approval independently required | Execute the [fourteen-item L08 proposal](../11-QUALITY-AND-TESTING/TEST-STRATEGY.md#l08-integrated-qualification-proposal) on two synthetic tenants with company/role cases, all-route expiry, audit-failure atomicity, CSRF/filter denials and exact-revision artifacts. No skipped mandatory cases; absent events need explicit exclusion or separate technical-slice approval, not false PASS | Large | **EXECUTED 2026-12-11 / BOUNDED ACCEPTANCE RECORDED (OPTION A)**; items remain NOT RUN as full items, no full PASS, CI and production gates separate |

### Order and decision boundaries

1. Reconcile facts and preserve local fixes first. Retain H02 rotation regression evidence; do not label its still-unfixed manifest provenance as repaired or replace historical counts with unexecuted results.
2. The minimal H01 common-session correction and the H03 atomic purge/proof correction are implemented locally and structurally tested; their JDBC/filter and PostgreSQL fault proofs were executed in L08 on 2026-12-07 and 2026-12-11 as item-3/10 subchecks (items NOT RUN). The H02 provenance decision remains with the owner. H04 is fixed locally under approved [ADR-0025](../adr/ADR-0025-bounded-attempt-admission.md): option A, synchronous admission and exactly one declared edge; its repeated-denial/store-outage subchecks were executed 2026-12-11 (item 12, saturation excluded). H05–H07 are handled separately. Missing login and self-service-revocation audit remain explicit gaps — a named exclusion recorded 2026-12-11 — not covered by the guarded operator audit.
3. Prepare H10 acceptance and H08/H09 isolated protocols without activating them. L08 is the next integrated runtime gate, not permission to operate a database; later recovery/TLS/load evidence has its own run scope and approval. Existing Windows DPAPI/Docker E2E tooling is not portable CI; do not edit workflows under this plan.
4. Keep mission P6/P7 engines and AI/Ecosystem at **design-only** until contracts, responsibilities, applicable qualification gates and explicit implementation approvals exist. Event Engine/outbox are absent; this queue neither implements them nor invents them as mandatory predecessors to a bounded L08 exclusion decision.

No new security or retention policy, ADR decision, engine code, G0 closure or Foundation 9.5 score is approved by this table. The main database remains V1; preserved synthetic demo evidence is not main or off-site recovery acceptance.

## Related documents

- [Current state](CURRENT-STATE.md)
- [Documentation drift report](DOCUMENTATION-DRIFT-REPORT.md)
- [Open risks and unknowns](OPEN-RISKS-AND-UNKNOWNs.md)
- [Progressive work programme](../13-IMPLEMENTATION/IMPLEMENTATION-PHASES.md)
