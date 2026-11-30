# ADR-0017 — CI security gates and SBOM (DEC-007)

- **Status:** ACCEPTED (owner decision, 2026-11-30). Scans, SBOM and disposable
  migration qualification are delivered; migrating the main database stays out
  of scope under ADR-0015.
- **Decision parameters (owner, 2026-11-30):**
  - Secret scanning with gitleaks and dependency scanning with Trivy.
  - Trivy blocks on fixable HIGH and CRITICAL vulnerabilities; an ignore list
    exists and is dated, never silent.
  - License scanning is reported, not blocking.
  - A CycloneDX SBOM is published as a workflow artifact kept 90 days.
  - Migrations V1–V5 are qualified in CI on a disposable pinned PostgreSQL.
  - Actions are pinned by commit SHA; no credentials are persisted.
- **Scope:** the `security` job and, in increment 2, the `migrations` job of
  `Foundation checks`. No deployment and no write to the main or a production
  database follows from this ADR.
- **Risk addressed:** the supply-chain gap recorded in the evidence matrix
  ("no SBOM, vulnerability, secret or license scan") and the CI column of DEC-007.

## Context

The repository pins dependency versions, the Maven wrapper checksum and every
action by SHA, and Dependabot proposes weekly updates. Nothing scanned the
source tree, lockfiles or dependencies for secrets, known vulnerabilities or
licenses, and no SBOM was produced. Quality claims therefore rested on local
builds and tests only.

Two constraints shape the decision. First, migrations V1–V5 against a
container in CI need their own design (pinned image digest, host port, secret
provisioning, refusal ordering); folding that into this change would mix a
delivered gate with an undesigned one. Second, a blocking scan that is later
disabled teaches the team to ignore it, so blocking must start narrow
(fixable HIGH and CRITICAL) with an explicit, reviewed ignore file.

## Options considered

1. **Leave CI without security scans.** Keeps the pipeline simple but keeps
   quality claims local. Not chosen.
2. **Scan in CI, report only.** Avoids false positives breaking the build but
   does not gate anything. Not chosen.
3. **Block on every finding.** Strongest signal, but unfixable transitive
   findings would block every push without a remediation path. Not chosen.
4. **Block on fixable HIGH and CRITICAL, report licenses, publish SBOM.**
   Gates what the team can act on, records the rest and produces supply-chain
   evidence. Chosen.

## Decision (accepted 2026-11-30)

The `security` job runs after `backend` on every push and pull request:

| Step | Tool | Behaviour |
|---|---|---|
| Secret scan | gitleaks v2.3.9, full history (`fetch-depth: 0`) | Blocking |
| Dependency scan | Trivy v0.36.0, filesystem, HIGH and CRITICAL, unused and unfixed ignored | Blocking on fixable findings |
| License report | Trivy v0.36.0, license scanner | Non-blocking report |
| SBOM | Trivy v0.36.0, CycloneDX output | Uploaded as `sbom-cyclonedx`, kept 90 days |

Actions are pinned by commit SHA. The ignore list lives in
`.github/security/trivyignore`; every entry must carry a review date and an
expiry, and entries are removed once fixed.

Increment 2 adds the `migrations` job. It starts an empty PostgreSQL 16.15
service pinned by digest, creates the owner, runtime and provisioner roles
plus a disposable database with an ephemeral password, and runs
`CiMigrationQualification`: Flyway applies V1–V5, validates checksums, proves a
second run is a no-op and asserts the designed tables keep forced row security.
The job never targets the main database, which stays at V1 under
[ADR-0015](ADR-0015-main-database-level.md).

## Consequences

- A push that introduces a secret, or a fixable HIGH or CRITICAL dependency,
  fails CI; license findings do not.
- Every run produces a CycloneDX SBOM retained 90 days; it is an evidence
  artifact, not a signed or long-term release artifact.
- Trivy scans manifests and lockfiles, not installed trees; it can miss
  runtime-only issues and does not replace `npm audit`-style inspection where
  a lockfile is absent.
- The ignore list becomes a reviewed surface: an entry without a date or
  expiry is a defect.
- No container, database, secret or deployment action is implied.

## Implementation evidence (2026-11-30)

| Check | Result |
|---|---|
| Workflow job | `security` in `.github/workflows/foundation.yml`, pinned actions |
| Ignore file | `.github/security/trivyignore`, header rules, zero entries |
| Remote run | `Foundation checks` run 46399265373 at `8160d1e`; `security` green in 29 s, alongside backend, documentation and frontend |
| Migration job | `migrations` on PostgreSQL 16.15 pinned by digest (`cf78e766…`), ephemeral owner password; run 46406852281 at `a25c42a` green in 45 s |
| Migration result | Five migrations applied and validated, second run a no-op, V5 permission present, forced row security on `tenancy.tenants`, `tenancy.companies`, `tenancy.sites`, `tenancy.memberships` and `audit.tenant_records` |
| Local checks | `npm run check:docs` and `npm test` pass at the same revision |

## Not proven

- CI applies V1–V5 to an empty disposable database; there is no upgrade path
  from existing data, no rollback rehearsal and no main-database migration,
  which stays forbidden under ADR-0015.
- The SBOM is unsigned and kept only 90 days; no release attaches it.
- Trivy has never had to evaluate a real CVE in this repository; the blocking
  path is exercised only by the passing state.
- Pull-request gating policy (required checks, branch protection) is unchanged
  and outside this ADR.

## Related

- [Current state](../15-FOUNDATION-9.5/CURRENT-STATE.md)
- [Implementation evidence matrix](../15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md)
- [Decision management](../00-GOVERNANCE/DECISION-MANAGEMENT.md)
- [ADR-0016 — Backup and recovery targets](ADR-0016-backup-recovery-targets.md)
