# Foundation 9.5 — Adapted Plan

**Decision status:** PROPOSED programme adaptation; awaiting owner approval at Gate G0.
**Delivery status:** NOT IMPLEMENTED. This document authorizes no code, migration, CI edit, database action or deployment.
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

| Phase | Adapted scope | Gate | Indicative effort |
|---|---|---|---|
| 0 | Read-only baseline (this package) | G0 | Done |
| 1 | Documentation truth: drift D-01…D-11, current state, validator extension | G1 | 1 day |
| Decision | X-01 main-database level (ADR-0015, decided); X-02 production topology (ADR-0013, decided); DEC-006 RPO/RTO (ADR-0016, targets decided); DEC-007 CI scans, SBOM and disposable migrations (ADR-0017, delivered) | Owner | Decision meeting |
| 2 | Blueprint: C4, ownership matrix, contracts, OpenAPI, DB map, events, threat model, ADRs; the committed OpenAPI contract now has a mechanical path/method drift gate delivered 2026-12-01 (T10) | G2 | 12–18 days |
| 3 | Security qualification: RLS concurrency, session cap, throttle, cookies/TLS, headers, audit redaction | G3 | 5–8 days |
| 9 (early) | CI: frontend, gitleaks, Trivy, SBOM and disposable V1–V5 migration jobs delivered under DEC-007 ([ADR-0017](../adr/ADR-0017-ci-security-gates.md)), five jobs green at `a25c42a` | G9a | 1–2 days |
| 8 (early) | Restore drill on disposable data (passed 2026-11-30); guarded demo backup source delivered and unit-tested, its database not created; [off-site drill plan](../15-FOUNDATION-9.5/phase-8/01-OFFSITE-DRILL-PLAN.md) prepared, destination deferred and no timing yet | G8a | 1–2 days |
| 10 (baseline) | Skeleton-scope three-scenario smoke delivered 2026-12-01 (T3, `PerformanceBaselineIT`, [baseline](phase-10/00-PERFORMANCE-BASELINE.md)); database-backed workload, query counts, soak and SLOs deferred until an authorized disposable database exists | G10a | 2–3 days |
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
- Throttle behavior documented per instance and bounded in memory.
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

## Related documents

- [Current state](CURRENT-STATE.md)
- [Documentation drift report](DOCUMENTATION-DRIFT-REPORT.md)
- [Open risks and unknowns](OPEN-RISKS-AND-UNKNOWNs.md)
- [Progressive work programme](../13-IMPLEMENTATION/IMPLEMENTATION-PHASES.md)
