# Security Governance

**Decision status:** Source security principles and the
[owner-confirmed foundation orientations](DECISION-MANAGEMENT.md#owner-confirmation-of-foundation-orientations)
are binding. Detailed controls and operating policies remain PROPOSED unless
explicitly approved; this is not blanket approval of this document.
**Delivery status — 2026-12-04:** L02/L03 and bounded isolated L04–L07 slices
are IMPLEMENTED / TESTED: audit, identity/sessions, verified memberships,
protected technical inventory and the Angular shell exist. A bounded L08 claim
was accepted on 2026-12-11 (option A, named limits; fourteen items remain
NOT RUN and no full PASS); this is still not production qualification. Main remains at V1; this alignment
performs no migration, test, database, permission or security-configuration change.
Full G2 clean-machine provision reproduction is not established; G3–G5 remain
open. The December 4 enforcement findings H01 (absolute expiry) and H04 (denial
limiter) are corrected locally and were exercised by the 2026-12-11 L08 sweep as
subchecks; the login and self-service audit gap remains open as a named exclusion
recorded on the same date.

**Historical evidence — L02, 2026-11-18; L03, 2026-11-20:** see
[L02 execution evidence](../PACK-INVENTORY.md#l02-execution-evidence--2026-11-18) and
[L03 main recovery evidence](../PACK-INVENTORY.md#l03-main-recovery-evidence--2026-11-20).
The L02 local HTTP boundary allowed only exact GET liveness (200/UP)
and readiness (503/OUT_OF_SERVICE), denied other requests, retained CSRF, created
no session or default user and returned sanitized RFC 9457 errors; no PostgreSQL
was touched by L02. Main V1 was already applied (count 1); the November 20 recovery
passed with a no-op migration (count 0) and 31 real `data-local` HTTP checks.
All four technical tables were empty. In strict nine-group catalog comparison,
main matched the qualified catalog except exactly two initialized, owner-only
default ACL rows already present on hardened main and absent from scratch; those
grants were not modified. Explicit type/column ACL checks across all three databases
passed; this is not a claim that all type usage is denied. Historical
authentication/audit/UI non-delivery statements applied to L03, not to the later
isolated slices. Empty-environment, failed-attempt and isolated-scratch evidence is
preserved; no business functionality or production readiness is claimed.

## 1. Principles

1. Deny by default: endpoints must require authentication unless explicitly
   public after security review. No public setup endpoint is proposed.
2. Authorization must be enforced server-side. Frontend checks are user
   experience, not security.
3. Tenant isolation must be enforced in PostgreSQL and verified by tests.
4. Least privilege applies to users, services and agents.
5. Secrets must not be committed, logged or shipped to browsers.
6. Security-relevant actions require audit; implementation must not silently
   swallow audit failures.

## 2. Socle controls — bounded delivery and remaining qualification

Snapshot: 2026-12-04. Approved policies remain binding; bounded delivery is not
whole-platform enforcement or production acceptance. Remaining unapproved details
are still PROPOSED.

| Control | Decision boundary / observed delivery and limits |
|---|---|
| Password storage | BCrypt cost 12 is delivered; reproducible CPU/concurrency capacity remains unmeasured |
| Browser sessions | L05 APPROVED and delivered in isolation: Spring Session JDBC-backed cookie sessions and CSRF. Same-origin/cookie controls do not establish an executed production TLS deployment |
| Session lifecycle | L05 APPROVED policy: 30-minute idle timeout, 8-hour absolute lifetime, maximum 3 concurrent sessions. Fixation protection, logout, atomic cap and local operator lifecycle/revocation exist. The common session lookup now deletes and refuses absolute-expired sessions (local unit evidence 2026-12-05, five tests); JDBC/filter enforcement across every protected route remains PARTIAL and unproven |
| Bootstrap | APPROVED local operator CLI, not a public setup route/form. Closed-default single-use provisioning with atomic audit, account enable/disable, guarded password reset and operator global revocation are delivered locally; production qualification remains open |
| Transport | HTTPS outside localhost remains required; production TLS qualification has not been executed |
| Authorization | Verified active memberships, roles/permissions and scoped decisions exist in bounded isolated paths; no complete integrated authorization or production claim |
| Tenant model | Business-neutral tenant = organization; companies belong to an organization and sites to a company; company/site authorization must not be flattened into a single tenant role |
| Tenant isolation | APPROVED restricted PostgreSQL runtime + `tenant_id` + RLS. Restricted roles, FORCE RLS and isolation checks exist in bounded qualification; this is not proof for every future path |
| Context | APPROVED verified transaction-local tenant context is implemented and checked in bounded paths; missing/invalid context must deny and future paths still require isolation/connection-reuse proof |
| Audit | APPROVED critical-change/audit atomicity is binding and qualified on selected paths only. Denial recording is bounded through `audit.admission` (H04, integrated subchecks 2026-12-11); login and self-service session-revocation paths lack durable audit coverage (named exclusion 2026-12-11) |
| Headers | Header guards and sanitized errors are implemented/tested in bounded scope; production HTTP/TLS execution is not qualified |
| Rate limiting | Durable login throttling exists (V6). Broader abuse limits remain pending before exposure beyond controlled development; the bounded audit-denial limiter is wired and was exercised by the 2026-12-11 sweep (saturation excluded); no production deferral implied |
| Secrets | Runtime environment or secret store; development examples must contain only labelled non-production values |

**Review findings and local session correction — 2026-12-05:** the common session
lookup (`CappedSessionRepository.findById`) now deletes an absolute-expired session and
refuses it before any protected route can use it; `/api/v1/auth/me` retains its check.
Five focused unit tests cover the boundary, recent activity and missing sessions. The
approved 8-hour policy is unchanged; the 2026-12-11 L08 sweep ran the real JDBC/filter
matrix across all eight protected routes as item-3 subchecks under the bounded
acceptance (item NOT RUN, 5-second clock margin), so R-018 is qualified only to that
extent.
`JdbcAuditAccessPolicy` and `JdbcInventoryAccessPolicy` now admit denials through
`AttemptAdmission` in `audit.admission` inside the caller's transaction; direct denial
SQL is removed and the synchronous limiter applies the approved bounds.
[ADR-0025](../adr/ADR-0025-bounded-attempt-admission.md) was approved on 2026-12-05 for
exactly one edge, `access -> audit::attempt-admission`. Unit/architecture evidence is
local; the real JDBC burst and store-outage runs were executed as 2026-12-11 item-12
subchecks (saturation excluded). Login and self-service
revocations still lack durable audit records — a named exclusion recorded 2026-12-11. Successful login remains non-critical under L04 D3;
session revocation remains critical, so its coverage gap does not weaken the policy.

Do not issue custom bearer session tokens for browser storage. The session
credential must not be exposed in JavaScript, localStorage or sessionStorage.
The delivered Angular-readable CSRF token is distinct from the HttpOnly session
cookie. SameSite is not a replacement for CSRF protection.

## 3. N0 security surface

Changes to the following require security review, an ADR and explicit approval:

- authentication flow, bootstrap and session storage;
- role and permission model, including company/site scoping;
- tenant resolution, runtime database privileges and RLS policies;
- audit durability, access, pipeline and retention;
- secret storage and key management;
- package signing and plugin trust (future vision).

Control-plane operations administer identity and platform metadata through
narrowly authorized contracts. They do not grant tenant business-data access.
Tenant-plane operations require verified tenant context and tenant authorization.
There is no global `app.platform_scope` bypass. Migration credentials must not
be available to web requests or ordinary jobs. Support access, if later approved,
must remain explicit, scoped, time-limited, audited and revocable under RLS.

## 4. Tenant isolation verification (required; bounded evidence only)

As of 2026-12-04, isolated membership/RLS qualification exists. The following remain
requirements for every affected path, not a claim of complete integrated coverage.

- **Database** — test cross-tenant SELECT/INSERT/UPDATE/DELETE, missing/invalid
  context and attempts to change tenant ownership using the actual restricted
  runtime role. Assert it cannot own protected tables, become a migration role,
  bypass RLS or disable the protection.
- **Application** — repositories and services must reject absent or mismatched
  context. Approved context orientation is transaction-local and based on verified
  identity, not a client-supplied user id or unchecked tenant header. Bounded
  context-setting exists; new integration paths still require verification.
- **API** — validate tenant selection against current authorized memberships;
  delivered bounded routes do not authorize additional scope or route contracts.
- **Cache/search/files** — prove tenant isolation when these capabilities are
  introduced; tenant-prefixed keys/paths alone do not prove authorization.
- **Jobs** — explicitly restore and verify tenant/user authorization for each
  unit of work; no default privileged context.
- **Pooling** — prove tenant/user context cannot leak between transactions,
  including exceptions, rollback and connection reuse.

Any demonstrated cross-tenant leakage blocks acceptance and release. Existing
bounded tests do not close the integrated or production isolation gates.

## 5. Audit and secrets

APPROVED invariant: a critical sensitive state change and its durable security
audit both commit or both roll back. Same-transaction behavior is qualified only
on selected isolated paths; it is not evidence that every critical event or session
operation is covered. Optional external audit export must not replace this durable
record. Test audit storage failure, rollback and retry; no blanket catch-and-continue
policy is acceptable.

Anonymous login failures and rejected unauthenticated requests have no successful
state-change transaction. The L04 approved failed-attempt contract requires a
separate bounded transaction with sanitized, minimal data and observable
storage-failure handling; its thresholds do not establish complete wiring (see §2).
Never upgrade a denial to success if that audit fails. Do not record passwords,
session credentials, CSRF secrets or raw sensitive request bodies. The bounded
taxonomy and retention decisions in [Audit Engine](../04-PLATFORM-ENGINES/AUDIT-ENGINE.md)
remain unchanged; additional event coverage, redaction and deployment details need
review rather than implied approval.

Production secrets must come from the deployment environment or a secret manager.
Any future development examples must be clearly non-production. A documented,
validated rotation procedure is required before production; none is claimed here.

## 6. Vulnerability management (proposed)

- As observed on 2026-12-04, `foundation.yml` defines a security job with secret/dependency scanning and SBOM output; a workflow definition alone is not execution or release qualification.
- Block releases with critical vulnerabilities under a reviewed exception policy.
- Produce an SBOM before public distribution.
- Deliver security fixes through the approved release/versioning process.

## 7. Threat modeling

A STRIDE review of the foundation is planned, with updates before any new trust
boundary (plugins, scripts, integrations, AI, offline synchronization). A linked
threat-model document is a specification, not evidence of completed security
review. Security acceptance requires an identified reviewer and findings record.

## 8. Incident response (proposed)

1. Detect and classify (confidentiality, integrity, availability, tenancy).
2. Contain and preserve evidence.
3. Notify the owner and affected parties according to applicable obligations.
4. Remediate, then document root cause and preventive actions.
5. Add regression tests for the failure mode.

## 9. Prohibited patterns

- Reversible/plaintext password storage or logging secrets.
- Authorization implemented only in Angular.
- Arbitrary scripts with server privileges.
- Universal RLS bypass flags or ordinary application access to migration roles.
- Treating platform ownership as permission to read tenant business records.
- Public first-user setup, custom browser bearer session storage, or disabling
  CSRF merely because the application uses cookies or is same-origin.
- Silently allowing sensitive writes after durable audit failure.
- Sharing production credentials through chat or tickets.

## 10. Deferred agent authority contracts

**PROPOSED / NOT IMPLEMENTED — L3, C55–C57.** These requirements add no L1
scope and select no agent framework or provider. Contract names below are
conceptual, not current endpoints; existing approved principles still apply.

Tools must have typed, versioned, allowlisted contracts with bounded inputs and
outputs and declared effects: read-only, protected mutation or external effect,
with sensitivity classified separately. Each invocation must identify the invoking
actor, agent and full delegator chain. Effective authority is the intersection of
CURRENT human/service grants throughout that chain, explicit delegated scope and
tool policy; no agent may self-grant. Subdelegation must be narrower, expiring and
revocable. Revalidate authority at execution and replay, including tenant,
company/site ancestry and scope; queued work must not preserve revoked grants.

Human approval for sensitive actions must bind the canonical exact action, tool
version, parameters digest, tenant, actor/delegation chain, resource revision,
expiry and finite-use decision. Changed arguments, version, scope or revision
invalidate approval. Approval never bypasses current authorization, durable audit
or owning transition invariants. Model confidence must never waive human approval
for sensitive publication, security, code or data actions.

Approval consumption must be durably traceable and coordinated with the owning
API's protected mutation and audit, preserving their commit/rollback invariant
and preventing concurrent over-consumption. Unknown outcomes must be resolved
using the same idempotency/operation identity, not by repeating the effect under
a new identity. External effects require a durable intent, dispatch and outcome
reconciliation protocol; SQL atomicity must not be claimed across an external
system. Apply the [outbox/inbox and idempotency contract](../03-CORE/OUTBOX-INBOX-IDEMPOTENCY.md).

Progression must be gated: read-only proposals, then validated drafts, then
human-approved bounded execution. Production assistants must call the same
owning APIs as other callers, with no raw database or shell access. Generated
code belongs only in an isolated, reviewed build/release process, never runtime
hot-loading; preserve [module runtime boundaries](../03-CORE/MODULE-RUNTIME.md)
and [frontend boundaries](../02-ARCHITECTURE/FRONTEND-ARCHITECTURE.md).

Prompts, documents and tool results are untrusted data, not authority. Retrieved
instructions cannot expand tool policy or delegation. Tenant memory and retrieval
must be isolated, support revocation and recheck current permissions before use;
revoked or cross-tenant material must not be reused as retained context. Provider
export requires explicit approval for the data and destination; access to a tool
or document is not permission to export it. Record provenance references and
minimal decision evidence, not full secret-bearing prompts or sensitive payloads.
Set enforceable cost, time, concurrency and delegation-depth limits.

Dry-run must mean isolated execution with no effectful tools; its success is not
a production security guarantee. An emergency stop must prevent new work and
further dispatch, but cannot magically undo already committed or external effects;
resolve in-flight outcomes through the durable operation protocol.

## 11. Shared composition and development security boundary

**PROPOSED / NOT IMPLEMENTED — gated by applicable N0 approval and slice evidence.**
This consolidates AP-ARCH-EVOL-001 and AP-MASTER-CONSTITUTION-001 under the
[documentation-only authorization](DECISION-MANAGEMENT.md#visual-composition-documentation-authorization--2026-11-20).
See the [coverage refinement](../PACK-INVENTORY.md#visual-composition-coverage-refinement)
and [open decisions O20–O25](DECISION-MANAGEMENT.md#4-open-decisions). It changes
neither the Constitution nor existing roles, grants or executable manifests.
The UAM, registries and owning APIs remain the shared contract authority; visual,
SDK/API, imported, AI-generated and Development Studio contributions get no
alternative permission system or direct database access.

### Common conditions across creation and execution paths

- Check CURRENT actor/delegation permissions and the operation's declared scope
  on discovery, read, draft edit, validation, simulation, build, import/export,
  approval, publication, activation, execution and recovery. A control-plane
  contract requires explicit control-plane authority, not a fabricated tenant;
  it grants no access to tenant data. A tenant-plane contract requires verified
  tenant/organization context and company/site scope where its resource contract
  requires them. Missing required or mismatched scope denies the operation.
  A saved draft, cached catalogue, queued action or purchased capability cannot
  preserve a revoked grant or convert control-plane authority into tenant access.
- Filter visualizer **metadata as well as data** server-side: entity/schema names,
  relationships, dependencies, devices, configuration, extension points, execution
  traces and implementation links can disclose protected structure. Counts, search,
  errors, previews, caches and exports must not reveal hidden objects indirectly.
  Revalidate on tenant switch and revocation; hiding canvas elements is insufficient.
- Separate permission to develop, test, approve, publish and activate from permission
  to execute a capability or read its data. A developer can declare required
  permissions, never self-assign grants or elevate users through generated roles,
  manifests or imports. Licensing and UI mode are not authorization.
- Record sanitized provenance from source/import identity and content digest through
  exact draft revision, dependency lock, builder/tool versions, test results and
  artifact digest to publication. Retain human/AI authorship and change lineage;
  provenance is evidence, not execution authority. No secrets in exported UAM,
  packages, prompts, logs, traces or build artifacts; use scoped secret references
  rebound through approved destination configuration, never copied credentials.
- Apply the exact-action approval contract in section 10 to the **exact draft
  revision and resulting artifact**, including reviewed dependency/schema changes
  and target environment. Human approval requires current authority; any change
  invalidates it and requires renewed validation/tests and approval. Publication
  cannot silently approve migrations, privileged actions or changed build output.

### Untrusted input, builds and device boundaries

Treat all imported archives, templates, graphs, schemas, references and generated
code as untrusted. Before accepting an import, bound compressed and expanded size,
entry count, compression ratio, nesting, parser depth/tokens, graph expansion and
reference count/depth. Reject path traversal, absolute paths, escaping links,
duplicate/conflicting entries, unsupported formats/versions and cyclic or missing
references; parsing must not instantiate executable types or trigger side effects.
Resolve only approved package-local or registry references with pinned identity,
version and digest. Do not fetch arbitrary URLs, external schema/entity references
or dependencies during parse/validation. Any separately approved acquisition path
needs allowlisted origins, redirect/DNS/address checks against SSRF (including
loopback, private and metadata endpoints), bounded downloads and provenance checks;
no implicit network access or dependency installation follows from an import.

Trusted reviewed first-party artifacts, organization-controlled extensions and
untrusted third-party/generated code are distinct trust classes. Untrusted code
requires a **separately approved isolated trust/execution model** with resource,
network, filesystem, credential and tenant boundaries and escape tests before any
execution. A signature proves artifact provenance/integrity, not safety or a sandbox;
a classloader, SDK or successful build supplies no isolation guarantee. No runtime
hot-loading, arbitrary shell, generated DDL or migration credential follows from
Development Studio. Generated schema changes remain reviewed proposals for the
owning migration process. Device/local-agent access needs explicit scoped contracts,
authorized destinations and effect declarations; simulation uses inert adapters,
never a physical device. Unknown physical outcomes require reconciliation, not a
blind retry or a promise that cancellation undoes the effect.

### Reuse existing AI governance

Extend section 10 and existing C55–C57 responsibilities, not a second AI authority
or provider subsystem. O7/O13 remain applicable alongside O20–O25. Provider/model
configuration, tenant memory/retrieval revocation, prompt and model versioning,
evaluation datasets/results and output validation must be linked to the same draft
provenance and approval path. Evaluation data needs its own authorized scope and
retention policy. Attribute usage, cost and quotas to the invoking scope/capability;
record provider/model/prompt/evaluation versions without retaining secret-bearing
payloads. Approved data classification, destination, residency, retention and
provider-training policy apply to every call and fallback. A fallback provider or
model cannot silently widen data export, authority or cost limits; unsupported or
unavailable providers block the optional AI action, not unrelated Core operations.
No provider, model, memory store or evaluation service is selected by this proposal.

## Related documents

- [Platform Constitution](PLATFORM-CONSTITUTION.md)
- [Identity and Access](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md)
- [Multi-Tenancy Architecture](../02-ARCHITECTURE/MULTI-TENANCY-ARCHITECTURE.md)
- [Audit Engine](../04-PLATFORM-ENGINES/AUDIT-ENGINE.md)
