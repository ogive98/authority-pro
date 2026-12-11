# L08 activation protocol — integrated qualification (prepared only)

**PROPOSED / NOT APPROVED / NOT RUN.** This is the operational companion to the
[fourteen-item qualification proposal](../../11-QUALITY-AND-TESTING/TEST-STRATEGY.md#l08-integrated-qualification-proposal).
It authorizes nothing: no runtime, database, container, fault injection, CI edit or
application change was made to produce it. Its purpose is to make a future activation
decision executable and auditable without reinterpretation.

## 1. Owner decision gates (all required before the first command)

| Gate | Decision | Why it blocks |
|---|---|---|
| D1 — Activation | Explicit approval of L08 activation and of the exact isolated fixture/fault scope, citing this document | L08 is **NOT APPROVED**; a generic "continue" does not activate a runtime gate |
| D2 — Row 11 | Either EXCLUDE event delivery from the bounded L08 claim as a named limitation, or approve a separate technical event slice with owned contracts | Event Engine/outbox are absent; absence is ABSENT, never PASS |
| D3 — H09 | Explicit disposition: keep main/off-host recovery (RPO/RTO) outside L08, or order it before L08 | Item 14 only needs disposable migrations; H09 requires its own source/target/off-host decisions |
| D4 — Findings | Disposition for any blocking session/audit/security finding found during the run; mandatory protection failures cannot become a green qualification | H01/H03/H04/H08 proofs are *in* L08 scope, not prerequisites to waive |
| D5 — Boundaries | Confirmation that CI enablement (including any E2E job), main migration, production/TLS and capacity stay separate approvals | L08 acceptance must not be read as any of those |

Record each decision as a dated line in [CURRENT-STATE](../CURRENT-STATE.md) with the
approving owner statement. No gate is implied by a green local run.

## 2. Frozen inputs (header of every evidence bundle)

Capture before the first check and refuse the run on any mismatch afterwards:

- source revision: `git rev-parse HEAD` plus `git status --porcelain`; an uncommitted
  delta is refused unless each file is listed and SHA-256 hashed in the header;
- artifacts: backend JAR (`backend/target/authority-pro-backend-0.0.1-SNAPSHOT.jar`),
  frontend `dist/` entry and referenced assets, harness tools (`tools/l04-audit.mjs`,
  `l05-identity.mjs`, `l06-inventory.mjs`, `l07-ui.mjs`), each SHA-256;
- data inputs: migration checksums V1–V10, `package-lock.json`, backend `pom.xml` and
  Maven wrapper checksum, pinned PostgreSQL image digest;
- environment: Node, npm, JDK `21.0.13+9`, Maven `3.9.16`, Docker, profile name;
- target identity: database name from the [ADR-0015](../../adr/ADR-0015-main-database-level.md)
  allowlist, container ID, PostgreSQL `system_identifier`.

A historical green CI run at another revision qualifies nothing here.

## 3. Fixture matrix

Existing building blocks (reused, not re-invented):

| Fixture | Source | Content |
|---|---|---|
| L07 seed | `npm run ui:l07:prepare` (`tools/l07-ui.mjs` `seedFixtures`) | one tenant, one company, one site, operator `l07-ui-operator` with `TENANT_OWNER` scoped to that company |
| L05 JDBC matrix | `npm run identity:l05` (`IdentityQualification`) | `TENANT_A/B`, `COMPANY_A/B`, `USER_A/B` with `TENANT_OWNER`/`TENANT_AUDITOR` roles, RLS and pool checks |
| L04/L06 | `npm run audit:l04`, `npm run inventory:l06` | audit atomicity and compiled-inventory checks on their disposable databases |

Required additions, implemented only at activation and only on a disposable target:

- multi-membership user belonging to tenants A and B;
- a second company per tenant;
- a company-scoped role that grants nothing when the user selects tenant-only scope;
- a disabled membership and a user whose authorization revision is stale;
- a platform-operator application account with **no** tenant grant.

Rules: fixtures are created only through the guarded provisioning path
(`provision-local`/`migrate-local` packaged modes under `AUTHORITY_PRO_DATABASE`, as
`ui:l07:prepare` already does) on `authority_pro_l07_ui_test` or another name added to
the tools' allowlist by an approved change; never `authority_pro`; no ad hoc SQL outside
a harness transaction; fixture IDs and the revised seed revision are recorded.

## 4. Route and method matrix

Derived from the controllers and the mechanically checked
[observed OpenAPI contract](../phase-2/openapi/authority-pro-v1.yaml). "Session" means
the session filter must reject stale, revoked, idle-expired and absolute-expired
sessions **before** the controller, without a prior `/auth/me` call.

| Route | Methods | Access | CSRF |
|---|---|---|---|
| `/api/v1/auth/csrf` | GET | anonymous | no |
| `/api/v1/auth/login` | POST | anonymous | required |
| `/api/v1/auth/logout` | POST | session | required |
| `/api/v1/auth/me` | GET | session | no |
| `/api/v1/auth/sessions` | GET | session | no |
| `/api/v1/auth/sessions/revoke` | POST | session | required |
| `/api/v1/auth/sessions/revoke-others` | POST | session | required |
| `/api/v1/access/bootstrap` | GET | session | no |
| `/api/v1/platform/inventory` | GET | session + permission | no |
| `/api/v1/audit/tenant-records` | GET | session + permission | no |
| `/actuator/health/liveness`, `/actuator/health/readiness` | GET | probe | no |

The "every protected route" matrix is the eight session routes above. Each route is also
probed with wrong methods (contract `405`), unknown paths (`404`, sanitized) and
anonymous calls. Expected status sets are read from the committed contract; observed
values are recorded, not assumed.

## 5. Per-item run plan

Each row is executed in this order; a failing prerequisite stops dependent rows.

| Item | Execution | Evidence fields |
|---|---|---|
| 1 — Boot | `npm run ui:l07:prepare` then the packaged start used by `dev:up`; ready endpoints; stop report. Negatives: occupied port (preflight), wrong credentials/profile, store unavailable (readiness `503`, never "usable database") | start/stop timestamps, ports, health payloads, stop report path, refusal reasons |
| 2 — Authentication | HTTP + browser: login rotates the session; authorized identity returned; cookie/CSRF semantics of the selected test profile recorded as observed. Negatives: unknown login, wrong password, disabled account (generic refusal), throttle threshold, store outage fail-closed, forged `Forwarded` headers, missing/invalid CSRF | request/response pairs (redacted), throttle counters, refusal bodies |
| 3 — Sessions | The eight-route matrix with controlled timestamps: idle 30 min boundary, absolute 8 h inclusive boundary just-before/at/after with recent activity, no `/auth/me` first; current/foreign revocation; four concurrent logins retain three; store failure. This is the H01/R-018 integrated proof | per-route observed/served status, persisted session state, concurrency outcome |
| 4 — Isolation | Tenant A/B and company A/B through API and pooled JDBC; reject cross-tenant/company/site identifiers, absent/malformed scope, foreign membership; DML policies and rollback cleanup (reuse L05 checks); operator without tenant grant sees nothing | per-case allowed/denied, row counts, context cleanup observations |
| 5 — Permissions | Allowed roles gain exactly their scoped permissions; tenant-only selection cannot inherit the company-only grant; wrong/revoked role, disabled membership and stale revision deny at the API | role/context matrix with status and body |
| 6 — Module access | Allowed caller discovers only the compiled scope; declared routes and permission checks agree; direct invocation without permission denies; malformed/missing/incompatible descriptor fixtures reject (L06 fixtures). No lifecycle-engine claim | descriptor revision, discovered set, refusal codes |
| 7 — Inventory reads | Authorized scoped read returns real descriptors/versions/ownership; anonymous, foreign-scope and missing-permission deny; write/unknown-method cannot mutate; empty/error never fabricates capabilities | payload hash, status set, mutation check |
| 8 — Audit correlation | For each implemented sensitive action correlate actor, scope, action, outcome and protected state; inject an audit-insert failure with a temporary trigger (R-019 precedent) and prove protected-mutation rollback and no success record; record login/self-service audit absence for owner disposition | action list, record IDs, rollback proof, absence note |
| 9 — Error handling | Success and expected-empty conform to the API; store/timeout/validation/CSRF/filter failures carry safe correlation and stable status/body, no stack, credential or foreign-tenant existence; restore service and prove recovery | status/body samples, correlation IDs, recovery observation |
| 10 — Transactions | Inert owned change and its critical audit commit together; faults before write, during audit and before commit leave no partial state; nested/pool reuse clears scope (L05 checks); H03 retention COMMIT-window fault on the disposable database, main scope explicitly excluded | fault point, outcome, retained rows, `OUTCOME_UNCONFIRMED` where applicable |
| 11 — Events | **ABSENT** by construction; record the D2 disposition verbatim. An exclusion narrows the claim; it is never PASS | disposition text, named limitation |
| 12 — Unauthorized access | Full route/method sweep: anonymous, foreign/forged scope, missing CSRF, denied roles; bounded denial under bursts (20 per source, 600 global) and admission refusal on store outage (H04); no state change, no leak | sweep table, denial counts, state checks |
| 13 — Frontend | Extended journeys beyond L07: login, company selection, inventory, audit, preferences, revocation, logout against the real API; permitted role/context combinations, four locales and RTL, keyboard paths. Negatives: expired/revoked/denied, tenant-switch late responses, empty/unavailable API, CSRF failure — no stale tenant data | journey evidence IDs, screenshot/DOM hashes, late-response observations |
| 14 — Migrations | Fresh disposable database, apply the pinned V1–V10 chain through the guarded path; checksums, schema, roles/RLS, second no-op, then application acceptance on that schema. Refusals: main or wrong target, checksum drift, incompatible history, over-privileged role; all preexisting databases preserved; recovery demonstrated only on authorized disposable fixtures | migration count, checksum list, role/RLS snapshot, refusal codes, preservation diff |

## 6. Fault and clock control rules

- Expiry is proved with controlled fixture timestamps inside the disposable database,
  never by sleeping eight hours; every mutation is recorded and reverted or discarded
  with the database.
- Audit failures use a temporary trigger created and dropped in the same run, as in
  R-019; the trigger definition and its removal are part of the evidence.
- Store outage is simulated without touching unrelated tooling — for example an
  unavailable endpoint or credential path. Stopping the shared dedicated container is
  listed as an option only with its cross-tool impact and an explicit owner go.
- No destructive SQL beyond the run-owned disposable fixtures; `migrate-main` and
  `recover-main` are never replayed; the main database stays V1.

## 7. Evidence bundle and report

`tmp/l08-integrated/run-<id>/` (ignored, non-secret):

- `header.json` — frozen inputs from section 2;
- `items.json` — fourteen rows with status `PASS` / `FAIL` / `NOT RUN` / `ABSENT` /
  `EXCLUDED (D2)`, command, observed outcome, artifact hashes;
- `preservation.json` — `environment:verify` before/after, protected-container snapshot,
  database inventory diff proving main and unrelated databases untouched;
- `cleanup.json` — run-owned resources removed, failed evidence retained.

The report maps every item explicitly. No skipped mandatory case, placeholder success or
retry that hides a failure; an exclusion narrows the claim and is named in the summary.

## 8. Stop conditions

Abort and report, without retrying into a green state, on: any contact with the main
database; a target not on the allowlist; a missing owner decision; a mandatory protection
failure; an artifact hash mismatch; an unexpected change to protected containers or
unrelated databases; any secret in evidence output.

## 9. Explicit non-authorizations

This protocol does not authorize: L08 activation, any runtime or database action, fault
injection, fixture creation, container control, CI editing or an E2E job, branch or
deployment, main migration, production/TLS rehearsal, event-engine implementation, or
any acceptance claim. It prepares the run; it does not perform it.

## 10. Increment 1 phase B — HTTP tooling (2026-12-08)

D1–D5 for the bounded increment are recorded in CURRENT-STATE section 5; they do
not approve the full proposal above. The HTTP runner `tools/l08-http.mjs` and its
matrix `tools/l08-http-matrix.mjs` were executed on 2026-12-09 on the disposable
draft after the owner go (see CURRENT-STATE section 5); they remain subcheck
evidence only and close no whole item. Any further execution must again be
presented with its effects and receive a specific owner go.

From the repository root, an offline preview (no connection, Docker or runtime):

```powershell
npm run l08:http -- plan --database authority_pro_l07_ui_test --phase-a run-20261208T100218Z
```

The separately gated execution is:

```powershell
npm run l08:http -- run --database authority_pro_l07_ui_test --phase-a run-20261208T100218Z --confirm-disposable
```

Scope and guards:

- Reuse the phase-A JAR hash, V1–V10 checksums and retained database marker. Freeze
  tracked inputs and individually hash only the explicitly allowlisted local delta.
- Connect exclusively to `authority_pro_l07_ui_test` on `127.0.0.1:5434`. Read the
  shared database catalog through that connection; never connect to `authority_pro`
  or call `environment:verify`, whose historical fingerprint reads main content.
- Inspect the already-running dedicated container and protected containers without
  starting, stopping or restarting any container. Refuse ownership/identity drift.
- Refuse preexisting live session rows, throttle rows and other clients on the
  disposable database: the backend's session cleanup and login-throttle eviction
  must not purge earlier evidence. Sessions retired by a prior run (times zeroed)
  stay in the table but are dead and do not block a rerun; the runner never
  deletes rows to make its own preflight pass.
- Observe the durable login counter and its reset without reaching the five-failure
  threshold: the block would poison the shared loopback source for the rest of the run
  and leave a throttle row the next run refuses, since the runner never deletes rows.
  `MAX_FAILURES` and the 429 refusal stay a backend unit claim.
- Refuse ambient HTTP proxies and Node preloads; reject redirects and credential
  header overrides, so authenticated calls cannot leave direct loopback.
- Acquire the harness advisory lock; seed seven run-owned accounts, two tenants,
  four companies and one site transactionally, reusing the already-provisioned
  disposable operator's bcrypt credential without exporting it. No migration or
  provisioning-guard reset. One temporary fault fixture may exist only between its
  own records: schema `l08_audit_fault`, function `deny_attempt_insert` and trigger
  `l08_audit_insert_fault` on `audit.security_attempts`, created and dropped in the
  same run for the item-8 insert fault. Residue from an aborted run refuses the next
  launch (`AUDIT_FAULT_RESIDUE`) instead of being silently dropped.
- Start one owned packaged backend on loopback port 8080 (refuse a busy port and
  verify listener ownership before authenticated calls). No Angular or browser.
  Liveness is the launch gate, as `dev:up` and the L07 harness use it: readiness is
  deliberately `503 OUT_OF_SERVICE` because `NucleusHealthIndicator` stays out of
  service until the protected nucleus exists, so item 1's readiness-up claim stays
  open and is recorded as such.
  Budgets: 640 MiB free-memory floor, 256 MiB Java heap, 128 MiB metaspace,
  10-minute run deadline, 600-request ceiling, 10-second HTTP timeout.
- Keep passwords, cookies and session references in memory only. Each check writes
  non-secret evidence immediately under a new `tmp/l08-integrated/http-<uuid>/`
  directory; failures stop the sweep and are never retried into a green result.
- Control only owned session timestamps. The just-before sample uses a five-second
  margin and records timestamps; real HTTP cannot prove a one-millisecond equality
  window. Exact inclusive comparison remains a fixed-clock unit-test claim.
- Stop only the owned backend; record normal/forced/unconfirmed stop separately.
  Disable run-owned accounts and expire their sessions transactionally; retain
  fixtures, database and failed evidence. No destructive cleanup SQL.

This HTTP slice does **not** close any whole L08 item: subcheck PASS/FAIL is distinct
from the fourteen-item report, which keeps incomplete items NOT RUN and item 11
ABSENT (D2). In particular browser semantics, store-outage injection, global
admission saturation, the login-throttle threshold refusal, malformed descriptor
fixtures, the readiness-up boot claim (skeleton readiness is out of service by
design) and pooled JDBC/DML isolation remain unexecuted here. Item 8 stays partial:
only denial admission is testable over HTTP, while the operator revocation audit and
trace-id propagation stay open. No main-content preservation inspection,
production/TLS, CI enablement, RPO/RTO, event engine or full L08 acceptance follows
from this tool.
The phase-A item-14 evidence is preserved separately, not re-earned by phase B.

## 11. Increment 2 — items 9 and 8 (executed 2026-12-09)

Preparation and in-process unit tests happened first (282 tooling tests, documents
validated) with no database, container or runtime execution. The execution below ran
only after a specific owner go at revision `52bb182`, on
`authority_pro_l07_ui_test`, with the phase-A bundle unchanged.

Item 9 subchecks: audit query validation (`limit`, `action`, `from`, `actorId`,
`targetType`, cursor pairing), malformed scope headers (tenant, company, site),
auth body validation, undecodable JSON bodies, 405 and 404 envelopes, a stable
`status`/`code`/`type`/`instance`/`traceId`/`title`/`detail` shape with no tool or
SQL leak, a no-oracle comparison between an existing ungranted tenant and an absent
tenant UUID, and a recovery read. Store and timeout faults stay NOT RUN.

Item 8 subchecks: every refusal is admitted into `audit.security_attempts` exactly
once with reason `authorization_denied`, source class `inventory` or `audit` and a
NULL correlation id (family C holds no tenant, login or header value); granted reads
write nothing to families A/B/C; the temporary trigger `l08_audit_insert_fault` on
`audit.security_attempts` makes a denial answer `503 INVENTORY_UNAVAILABLE` or
`503 AUDIT_UNAVAILABLE` without a record while grants still succeed; after the
same-run drop the refusal is admitted again. Limits: family C persists no HTTP trace
id, `identity.sessions.revoked_all` stays an operator CLI path, admission
suppression counters stay unobservable over HTTP, and fault residue refuses the next
launch.

```powershell
npm run l08:http -- run --database authority_pro_l07_ui_test --phase-a run-20261208T100218Z --confirm-disposable
```

Executed result: `L08_HTTP_CHECKS_COMPLETED acceptance=false`, 322 requests, 224
subchecks — 213 PASS, 11 named NOT RUN, 0 FAIL. Item 9: seven PASS (query and scope
validation, auth-body and undecodable-body envelopes, 405/404 envelopes, the no-oracle
tenant comparison, recovery); store/timeout outage NOT RUN. Item 8: seven PASS (both
denial sources admitted once with a NULL correlation id, granted reads silent, fault-on
fail-closed `503 INVENTORY_UNAVAILABLE`/`503 AUDIT_UNAVAILABLE` without a record, fault
drop and re-admission); operator revocation audit and trace-id correlation NOT RUN.
Residue after the run: `schemas: 0, triggers: 0`. Preservation green
(`mainConnectionMade: false`, catalog unchanged, three protected containers identical);
fixtures disabled, sessions expired, owned backend stopped, port free, database and
evidence retained. Evidence: `tmp/l08-integrated/http-5c680f40-0d38-40e3-838f-8d9dc9bbb7af/`
(ignored). No protocol item closes.

## 12. Increment 3 — item 10 transactions (executed 2026-12-09)

Preparation only: `tools/l08-http.mjs` and `tools/l08-http-matrix.mjs` were extended
and unit tested in-process (287 tooling tests and `check:docs` green). No database,
container or runtime execution happened and no item status changes; the command below
executes only after a specific owner go.

Item 10 subchecks: an eligibility guard refuses the run when any preexisting audit row
is older than the retention window (`RETENTION_FIXTURE_RESIDUE`, never purged); three
backdated run-owned fixtures are seeded, one per audit family; the canonical
`retentionTransaction` SQL from `tools/audit-retention.mjs` is executed with a
temporary deferrable constraint trigger (`l08_commit_fault` schema, `deny_commit`
function, `l08_commit_insert_fault` trigger on `audit.control_plane_records`) so the
fault fires in the COMMIT phase after every purge statement; the run must reject with
`L08_FAULT_COMMIT` and leave all three fixtures present, no proof record and unchanged
eligible counts; after the same-run drop, a recovery run must delete exactly the three
seeded rows and write the `audit.retention.executed` proof with `removedCount = 3`;
finally the run-owned fixtures are removed if they survived. Trigger residue
(`AUDIT_FAULT_RESIDUE`) or leftover backdated fixtures refuse the next launch. Limits:
pooled JDBC nested-scope clearing stays the L05 qualification (recorded NOT RUN here);
the purge covers only seeded rows scoped to the run's tenant plus the two global audit
tables; a hard process kill can leave the trigger or seeds behind, which refuse rather
than self-clean.

```powershell
npm run l08:http -- run --database authority_pro_l07_ui_test --phase-a run-20261208T100218Z --confirm-disposable
```

Effects added to the previously documented run: three backdated audit rows seeded,
the retention purge/proof transaction executed on the disposable database with the
temporary COMMIT-phase trigger created and dropped in the same run, and any surviving
run-owned fixture removed before cleanup. Excluded: main retention scope and any
non-seeded purge, as the offline plan prints.

### 12.1 First execution attempt — harness defect, not a product fault (2026-12-09)

The first execution of the command above (evidence
`tmp/l08-integrated/http-dd942602-7de4-4a8c-8a02-428316694d4c`) stopped with
`L08_HTTP_REFUSED_OR_FAILED RUN_FAILED` after 61 checks; no item-10 check exists and
`items.json` carried only the uncoded failure. Diagnosis from the non-secret evidence:
the failure hit between the last item-8 skip and the first item-10 check, and the
eligibility query reproduces clean read-only (0/0/0). Root cause: the runner composed
the matrix inputs with `...retentionControls(...)`, placing `eligible`/`seed`/`state`
at top level, while the matrix destructures one `retention` object; `retention.eligible`
was therefore `undefined` and the `TypeError` mapped to `RUN_FAILED`. Fault residue was
0/0, cleanup PASS (backend forced, port freed, seven run-owned accounts retired); no
purge ran and no status changed. Fix: the composition now lives in `matrixOptions(...)`
with the retention controls nested under the single `retention` key, a regression test
pins the shape and the absence of top-level leaks, and an uncoded failure persists a
sanitized `failureDetail` (cookies, bearer values and hashes redacted) in `items.json`
for future evidence-only diagnosis. 288 tooling tests green. The command is unchanged
and runs only after a new specific owner go.

### 12.2 Execution result (2026-12-09, `27741c4`)

`tmp/l08-integrated/http-8eba908d-0123-4f1a-8fca-601b92cdcaac`: 233 checks, 221 PASS,
0 FAIL, 12 named NOT RUN, `failure: null`. Item 10 evidence: isolation guard 0/0/0;
seeded 1/1/1; commit-phase fault rejected with `L08_FAULT_COMMIT`, fixtures intact
(1/1/1), no proof record, counts unchanged; trigger dropped, residue 0/0; recovery
deleted 1/1/1 and kept the proof (`removedCount = 3`, `policyRevision = 1`, 90-day
window); leftover-fixture clear 0/0/0; pooled JDBC scope reuse NOT RUN (L05).
Preservation PASS (catalog unchanged, no main connection); cleanup PASS (7 accounts
and 7 sessions retired, backend forced, port free). Item 10 remains NOT RUN as a full
protocol item, like every other increment.

## 13. Increment 4 — item 2 throttle threshold (executed 2026-12-09)

Preparation only; no database or runtime execution. The former
`auth-throttle-threshold` skip is replaced by real subchecks: five wrong-password
logins trip the durable source lock at `LoginThrottle.MAX_FAILURES` (the sixth attempt
carries the correct password and must still fail with the RFC 9457
`AUTHENTICATION_THROTTLED`/429 envelope before any credential check); a second attempt
with forged `Forwarded`/`X-Forwarded-For`/`X-Real-IP` headers must stay on the same
source key; the single run-created `identity.login_throttle` row is then deleted by a
guarded control (`throttleReset`) that refuses any shape other than exactly one
loopback row at the limit (`THROTTLE_FIXTURE_MISSING`) — launch preflight already
refuses preexisting rows — and a recovery login/logout proves the source unlocks. The
accounting is recorded as `fixture-throttle-reset`. Limits: the application still never
admits a `rate_limited` family C record (the reason exists only in the domain enum), so
no audit row is asserted for throttling; `auth-login-rotation` and `auth-store-outage`
stay NOT RUN for the previously documented reasons.

```powershell
npm run l08:http -- run --database authority_pro_l07_ui_test --phase-a run-20261208T100218Z --confirm-disposable
```

Effects added to the previously documented run: five wrong-password logins plus the
blocked and spoofed attempts on the disposable target, one guarded delete of the
run-created throttle row, and one recovery login that is logged out immediately. No
new schema object, no main connection, no container change.

### 13.1 Execution result (2026-12-09, `31f7a6e`)

`tmp/l08-integrated/http-a7ac48a6-2f8b-4a54-a8b1-fa0de7e949ee`: 236 checks, 225 PASS,
0 FAIL, 11 named NOT RUN, `failure: null`. Item 2 grew to 11 PASS subchecks:
`auth-throttle-threshold` observed five shared 401 refusals and the correct-password
sixth attempt refused with the `AUTHENTICATION_THROTTLED`/429 envelope while the
durable row stayed at `127.0.0.1 / 5`; `auth-throttle-header-spoof` stayed on the same
row with forged forwarding headers; `fixture-throttle-reset` deleted exactly that row
(removed 1); `auth-throttle-recovery` logged in and out (204/204) with zero rows left.
Preservation PASS (catalog unchanged, no main connection); cleanup PASS (7 accounts
and 7 sessions retired, backend forced, port free); audit fault residue 0/0. Items 1–10
and 12–14 remain NOT RUN as full protocol items; item 2 keeps `auth-login-rotation` and
`auth-store-outage` NOT RUN for the documented reasons.

## 14. Increment 5 — item 1/2 store-credential boot refusal (prepared 2026-12-09)

Preparation only; no database or runtime execution. After the HTTP sweep, the runner
stops its owned backend and relaunches the same frozen jar with a decoy runtime
credential (a random non-secret). The boot-time runtime verification performs an eager
pooled connection, so the process must refuse and leave without ever listening on
8080 — the probe waits for process exit only and issues no HTTP (`waitExit`); a process
still alive at 60 s is force-stopped and recorded FAIL. The refusal check records the
observed exit code and that the port is free. The runner then relaunches with the
normal credential, verifies readiness and listener ownership, and proves recovery with
a login/logout pair (`auth-store-outage-recovery`); pooled JDBC store behaviour remains
the L05 qualification. Recorded checks: item 1 `boot-store-credential-refused`
(PASS = process exited and port free) and item 2 `auth-store-outage-recovery`
(PASS = 204 login then 204 logout on the relaunched backend). The matrix no longer
records an `auth-store-outage` skip: only the runner owns the backend lifecycle.
Limits: no mid-run store outage (no container or database fault), and `auth-login-
rotation` stays NOT RUN.

```powershell
npm run l08:http -- run --database authority_pro_l07_ui_test --phase-a run-20261208T100218Z --confirm-disposable
```

Effects added to the previously documented run: one extra run-owned JVM launch with a
decoy credential (expected to exit during boot), one normal relaunch, a login/logout
recovery pair, and one extra backend stop/port check. No schema object, no main
connection, no container change.

### 14.1 Execution result (2026-12-09)

Executed at `7f30bfb`, evidence `tmp/l08-integrated/http-725a9f25-f488-4dcb-8fd9-38870e55bc5f`:
237 checks, 227 PASS, 0 FAIL, 10 named NOT RUN over 361 requests. Item 1
`boot-store-credential-refused` PASS — the decoy-credential relaunch exited by itself
with code 2 and no listener, port free, no HTTP probe issued; item 2
`auth-store-outage-recovery` PASS — the normal relaunch was ready, owned the listener,
and answered login 204 then logout 204. Fault-trigger residue 0/0; preservation PASS
(main connection never made, catalog unchanged, dedicated container identical, no
restart); cleanup PASS (7 accounts and 7 sessions retired, backend forced, port free,
database and evidence retained). Items stay NOT RUN: subchecks only, no item closes.

## 15. Increment 6 — item 1 negative bootstrap variants (prepared 2026-12-09)

Preparation only; no database or runtime execution. While its backend is stopped the
runner relaunches the same frozen jar five times, each with one refused setting, and
requires for every launch: the process leaves by itself with code 2, the named refusal
token appears on stderr, and port 8080 stays free (exit-only probe, no HTTP):

| Recorded subcheck | Injection | Expected token |
| --- | --- | --- |
| `boot-env-override-refused` | `SPRING_PROFILES_ACTIVE` set in the child environment | `ENVIRONMENT_OVERRIDE_FORBIDDEN` |
| `boot-command-line-refused` | `--server.port=8081` argument | `COMMAND_LINE_DISABLED` |
| `boot-mode-invalid-refused` | `AUTHORITY_PRO_MODE=l08-invalid` | `MODE_INVALID` |
| `boot-mode-without-database-refused` | mode `data-local` with the database selection removed | `MAIN_DATABASE_NOT_QUALIFIED` |
| `boot-main-database-selection-refused` | `AUTHORITY_PRO_DATABASE=authority_pro` | `DATABASE_SELECTION_INVALID` |

The main-database variant supplies only the name: the guard runs during settings
parsing, before any pool or connection is built, so no main connection is possible
and none is attempted. Captured output is kept in memory (8 KiB cap) and only the
boolean token observation is recorded; a launch still alive at 30 s is force-stopped
and recorded FAIL. Limits: no mid-boot store failure injection, and these probes add
five JVM relaunches to the documented sweep. The execution command is unchanged.

```powershell
npm run l08:http -- run --database authority_pro_l07_ui_test --phase-a run-20261208T100218Z --confirm-disposable
```

### 15.1 Execution result (2026-12-10)

Two preflight refusals preceded the run, neither executing anything: `MEMORY_GUARD_REFUSED`
(free memory oscillating around the 640 MiB floor while legacy dev servers were running;
recovered to ~1 GiB after their load settled) and `CONTAINER_NOT_HEALTHY` (the dedicated
container had exited on 2026-12-10T04:49 with code 255 when the Docker daemon stopped;
it was restarted with `docker start`, same container id, image and data, and reached
`healthy`). Executed at `92dfb82`, evidence
`tmp/l08-integrated/http-36e9c854-65b5-4d9f-865e-7a690141d8d0`: 242 checks, 232 PASS,
0 FAIL, 10 named NOT RUN over 372 requests. All five negative bootstrap probes passed —
exit code 2 by the process itself, expected token on stderr, port 8080 free, no HTTP
probe: `ENVIRONMENT_OVERRIDE_FORBIDDEN`, `COMMAND_LINE_DISABLED`, `MODE_INVALID`,
`MAIN_DATABASE_NOT_QUALIFIED` and `DATABASE_SELECTION_INVALID` (the main-database name
was refused during settings parsing, before any connection). The decoy-credential
boot refusal and the 204/204 recovery login/logout from increment 5 re-ran PASS.
Residue 0/0; preservation PASS (no main connection, catalog unchanged); cleanup PASS
(7 accounts, 7 sessions, backend forced, port free). Items stay NOT RUN.

## 16. Increment 7 — items 3 and 12 session-store outage (prepared 2026-12-10)

Preparation only; no database or runtime execution. The outage is real and mid-run:
while the backend is serving, the owner connection revokes exactly the four privileges
the V4 migration granted the runtime role — `SELECT, INSERT, UPDATE, DELETE` on
`identity.spring_session` and `identity.spring_session_attributes` — and every probe
must then fail closed with HTTP 503 `SESSION_STORE_UNAVAILABLE`, then the privileges
are granted back and recovery is proven. The runner preflight reads
`has_table_privilege` for all eight role/table/privilege pairs, writes them to
`store-fault-residue.json`, and refuses the run (`STORE_FAULT_RESIDUE`) if any is
already missing; `storeOutage` refuses if the pre-revoke read is not fully granted,
verifies the post-revoke read is fully denied (`STORE_FAULT_NOT_APPLIED` otherwise),
and records `fixture-store-outage-applied`. The matrix authenticates one owner jar
first, then opens the outage window and probes in order: `/auth/me` with the
authenticated jar, inventory with the same jar, inventory anonymously, and a fresh
CSRF+login — the login must fail at the session write before any usable session
exists. `storeRestore` runs in a `finally`, re-reads the grants and records
`fixture-store-outage-restored`; a restore that does not re-grant is
`STORE_FAULT_RESTORE_FAILED`. The same authenticated jar is then reused for
`/auth/me` and inventory, both must answer 200 (`error-store-outage-recovery`).

| Recorded subcheck | Item | PASS condition |
| --- | --- | --- |
| `auth-login-store-outage-refused` | 2 | login 503 `SESSION_STORE_UNAVAILABLE` |
| `sessions-store-failure` | 3 | authenticated `/auth/me` 503 `SESSION_STORE_UNAVAILABLE` (no fallback session) |
| `error-store-outage-envelope` | 9 | inventory and login both carry the canonical problem envelope at 503 |
| `sweep-store-outage-admission` | 12 | authenticated inventory denied at the 503 session boundary; anonymous caller still denied at the auth boundary |
| `error-store-outage-recovery` | 9 | reused jar answers 200 on `/auth/me` and inventory after restore |

Limits: only a privilege outage is injected — no timeout fault (item 9
`error-timeout-outage` stays NOT RUN), no container lifecycle change, no schema
object, no main connection. The revoked privileges are exactly the ones V4 granted;
anything else is refused rather than repaired. If a protected surface answers
something other than the documented 503 pair, the check records FAIL and the owner
decides — the harness is not bent toward green.

```powershell
npm run l08:http -- run --database authority_pro_l07_ui_test --phase-a run-20261208T100218Z --confirm-disposable
```

Effects added to the previously documented run: one `REVOKE` and one `GRANT` of the
four session-table privileges from/to `authority_pro_runtime` on the disposable
database, executed by the owner connection, plus an unconditional verifying re-grant
in a `finally`. Duration inside the same 10-minute deadline and 600-request budget.

### 16.1 Execution result (2026-12-10) — CHECK_FAILED, contract deviation found

Executed at `7d5c463`, evidence `tmp/l08-integrated/http-a34a84c8-c2dd-446e-918c-ea56363a409f`:
239 checks, 230 PASS, 8 NOT RUN, **1 FAIL**; the sweep stopped at the failure, so the
item 12 admission probe, the recovery probe and the post-sweep item 1 relaunches did
not run this time. PASS: the outage was really applied and restored (`fixture-store-
outage-applied` / `fixture-store-outage-restored`), login during the outage returned
503 `SESSION_STORE_UNAVAILABLE` (item 2) and authenticated `/auth/me` returned 503
`SESSION_STORE_UNAVAILABLE` (item 3). FAIL: `error-store-outage-envelope` — the
inventory answered **403 `ACCESS_DENIED`** (`urn:authority-pro:problem:access-denied`)
instead of the documented 503. Cause: `SessionStoreFailureFilter` translated store
failures only for `/api/v1/auth/`, so the inventory store failure escaped, the error
dispatch to `/error` was refused by the closed boundary (`denyAll`) and the original
failure surfaced as a 403 that also masked the real 500 — contradicting
[IDENTITY-AND-ACCESS](../../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md) ("session-
store unavailability fails closed with `SESSION_STORE_UNAVAILABLE`"). Cleanup and
preservation PASS (7 accounts and 8 sessions retired, backend forced, port free, no
residue, runtime privileges restored); no automatic retry.

Fix (owner decision 2026-12-10): the filter translation now covers every protected
API surface (`/api/v1/`) and its unit test asserts both the non-auth translation and
that non-API failures still propagate. The re-execution of this increment uses the
unchanged command below.

Second execution the same day at `c48b9d5` (evidence
`tmp/l08-integrated/http-ffd60441-1972-40aa-96e4-f3ea23e6bae2`) reproduced the
identical FAIL (239 checks, 230 PASS, 8 NOT RUN, 1 FAIL; cleanup and preservation
PASS, privileges restored). The runner executes the phase-A frozen JAR
(sha256 `909f174a…`, built 2026-11-18), so the workspace fix cannot appear until the
artifact is re-frozen; the harness is behaving as designed. Re-qualification therefore
requires a phase-A re-freeze — a rebuilt JAR with a new input header recording its
hash, the unchanged V1–V10 checksums and the preserved 2026-12-08 item-14 evidence —
followed by the unchanged run command. That step is presented separately for an
explicit owner go and is not executed here.

### 16.2 Phase-A re-freeze and re-execution (2026-12-10)

Owner go received for the re-freeze sequence. The JAR was rebuilt from `30b0a01`
with the pinned toolchain (Temurin 21.0.13+9, Maven wrapper 3.9.16, spotless
enforced), producing sha256 `41e73911…`; the built class was inspected to contain the
widened `/api/v1/` prefix. `npm run ui:l07:prepare` re-proved the retained draft
(`state=reusable`, marker `l07-ui-a25024fa-…`, 0 applied migrations, no main
connection). A new phase-A input directory `run-20261210T082943Z` records the new
artifact hash, the recomputed (unchanged) tool, migration, pom, lock and wrapper
hashes, the same container id/image and, carried unchanged, the 2026-12-08 item-14
values with an explicit `refreeze` note (environment preservation not re-earned).

Executed evidence `tmp/l08-integrated/http-4fc295d4-780a-4f21-90f4-3ced7f22f6f2`
at frozen head `30b0a01`, JAR `41e73911…`: **248 checks, 240 PASS, 8 NOT RUN,
0 FAIL**, `acceptance=false`. The outage was applied and restored; login, `/auth/me`,
inventory and the anonymous caller now follow the contract — login and authenticated
surfaces answer 503 `SESSION_STORE_UNAVAILABLE`, the anonymous caller stays denied at
the authentication boundary (item 12), and the reused jar recovers 200/200. Item 1
re-ran its seven boot subchecks PASS; residue 0/0; preservation and cleanup PASS
(main connection never made, catalog unchanged, 7 accounts and 7 sessions retired,
backend forced, port free). Items remain NOT RUN: subchecks only, full L08 NOT
APPROVED.




### 17. Increment 8 — prepared 2026-12-10 (items 6/7: descriptor faults and catalogue unavailable)

Preparation only; no database, container or runtime execution. One packaged
descriptor (`BOOT-INF/classes/authority-pro/modules/identity.json` inside the fat
JAR) is mutated inside run-owned copies of the phase-A frozen JAR; the source JAR
is never modified. Three independent variants are built with the pinned JDK `jar`
tool (extract the entry, mutate, update a copy, re-extract and compare bytes):

| variant | mutation | validator rejection |
| --- | --- | --- |
| `inventory-descriptor-fault-malformed` | body replaced by `{` | `MALFORMED_JSON` |
| `inventory-descriptor-fault-missing` | `trust` declaration removed | `FIELD_MISSING` |
| `inventory-descriptor-fault-incompatible` | `kind` becomes `business-module` | `CONSTANT_INVALID` |

Each copy is booted with the normal runtime credential. Login must still succeed
(descriptor faults do not affect authentication or authorization), and the
authorized inventory must fail closed as a whole with 503 `INVENTORY_UNAVAILABLE`
from the controller (`detail` "The module catalogue is unavailable."), without
`modules`, module ids or any validator code in the body. The anonymous caller must
remain denied at the authentication boundary (401 `AUTHENTICATION_REQUIRED`).
After the three variants the untouched frozen JAR is relaunched and the inventory
payload hash must equal the pre-fault baseline captured right after the HTTP
matrix, proving recovery and no persistent mutation. The frozen JAR hash is
re-verified before each launch and after the phase (`FROZEN_JAR_MUTATED` refuses);
variant copies and staging directories are deleted in a `finally`; only hashes and
observations are retained in evidence.

Checks added: item 6 `inventory-descriptor-fault-{malformed,missing,incompatible}`,
item 7 `inventory-error-does-not-fabricate` (aggregate over the three variants) and
`inventory-catalogue-recovery` (payload hash equality plus frozen hash unchanged).
The two former matrix NOT RUN entries (`inventory-descriptor-faults` and the
`inventory-error-does-not-fabricate` skip) are removed; the matrix keeps no
relaunch responsibility.

Limits: the mutation is injected only into run-owned copies of the frozen JAR; no
workspace artifact, no phase-A input and no main connection is touched. No partial
or permissive fallback is accepted: any 200, module payload, validator detail,
anonymous 200 or recovery hash drift records FAIL. Three extra boots (variants)
and one recovery boot fall inside the unchanged 10-minute deadline and 600-request
budget; a deadline or floor breach refuses the run rather than retrying. Transient
disk usage is three JAR copies (roughly 3x the frozen JAR), removed in-run. Item 9
timeout (`error-timeout-outage`) stays NOT RUN.

Command unchanged:

```powershell
npm run l08:http -- run --database authority_pro_l07_ui_test --phase-a run-20261210T082943Z --confirm-disposable
```

Effects added to the previously documented run: three run-owned JAR copies built
and deleted in-run, three variant boots plus the frozen recovery boot, one baseline
login/inventory/logout and one recovery login/inventory/logout. No database
mutation beyond the existing run-owned session rows. Tooling at 62 targeted tests
and 300 total tooling tests with `check:docs` green.

#### 17.1 First execution attempt (2026-12-10) — harness defect, nothing injected

After the owner go, the run passed the memory guard, executed the full HTTP matrix,
the credential refusals and the store-outage recovery (246 checks recorded, cleanup
and preservation PASS), then stopped at the variant build with
`CATALOGUE_FAULT_TARGET_MISSING`: the harness extracted
`authority-pro/modules/identity.json`, but a Spring Boot fat JAR stores classpath
resources under `BOOT-INF/classes/`. No variant booted, no item 6/7 check was
recorded, the frozen JAR was untouched (no mutation was ever attempted on it) and
the run cleaned up (7 accounts and 7 sessions retired, backend already exited, port
free). Evidence `tmp/l08-integrated/http-c3457a08-a833-491f-9daa-7abdb794f5b0`.
Fix at `969c561`: the entry is `BOOT-INF/classes/authority-pro/modules/identity.json`
and extraction runs with the JDK `jar` tool's working directory (this jar build has
no `--dir` option); the variant build was validated end to end (extract, mutate,
update, re-extract, byte compare) and the unit test pins the entry path. Re-execution
awaits an explicit owner go.

#### 17.2 Execution result (2026-12-10) — 251 checks, 0 FAIL

Executed at `c924f14` with the unchanged command and phase A
`run-20261210T082943Z`; evidence
`tmp/l08-integrated/http-b98b904f-a130-4295-826f-18bc1bc1eb12`: **251 checks,
245 PASS, 6 named NOT RUN, 0 FAIL**, 482 requests (budget 600), `acceptance=false`.
The three variants PASS at item 6: each booted, login 204, authorized inventory 503
`INVENTORY_UNAVAILABLE` with detail "The module catalogue is unavailable." and no
`modules` key, module id or validator code in the body, anonymous caller 401
`AUTHENTICATION_REQUIRED` (variant hashes `b87961…`, `bab6dd…`, `36a315…`). Item 7
`inventory-error-does-not-fabricate` PASS (aggregate over the three variants) and
`inventory-catalogue-recovery` PASS: the frozen JAR `41e73911…` was re-verified
unchanged and the relaunched inventory answered 200 with a payload hash equal to the
pre-fault baseline `d2bbfe1e…` (5 modules). Cleanup PASS (7 accounts and 7 sessions
retired, backend forced, port free); preservation PASS (container and catalog
unchanged, main connection never made). Items remain NOT RUN: subchecks only; full
L08 NOT APPROVED.

## 18. Increment 9 — item 9 timeout (prepared 2026-12-10)

Scope: the last item 9 subcheck, `error-timeout-outage`, plus its recovery
counterpart. Mechanism is a real JDBC statement timeout, not a simulated clock:
the run-owned owner connection opens a transaction and takes
`LOCK TABLE access.role_permissions IN ACCESS EXCLUSIVE MODE`; the inventory
authorization policy reads the same grant catalogue with `setQueryTimeout(5)`
(`JdbcAuthorizationCatalog.catalogue`), so the probe blocks server-side until the
JDBC timeout fires. The policy fail-closes to `InventoryStoreUnavailableException`,
which the authorization filter maps to 503 `INVENTORY_UNAVAILABLE`
(`urn:authority-pro:problem:inventory-unavailable`, detail "The authorization
service is unavailable.") — the documented boundary envelope, never a hang, a 500
or a permissive read.

Phase inserted after the pre-fault baseline and before the store-credential fault,
while the owned backend is live: fresh client → CSRF + owner login (must be 204,
else `TIMEOUT_FAULT_LOGIN_FAILED`) → owner `BEGIN` + lock → timed
`GET /api/v1/platform/inventory` with in-process `elapsedMs` → `ROLLBACK` in a
`finally` (lock release is unconditional) → immediate recovery `GET` on the same
session → logout. Checks added: item 9 `error-timeout-outage` (503, exact code and
type, exact detail, `elapsedMs >= 3000`, no tenant/company id and no
`SQL|stack|57014|Timeout` text in the body) and item 9 `error-timeout-recovery`
(same `payloadRecoveryVerdict` as the catalogue phase: 200 and payload hash equal
to the pre-fault baseline). The matrix skip for `error-timeout-outage` is removed;
the matrix keeps no lock or connection-state responsibility.

Limits: the lock is held only inside the run-owned owner transaction on the
disposable database and is always released by `ROLLBACK`; the lock cannot outlive
the process because the owner connection is closed in the final cleanup. The 5 s
statement timeout plus response stays below the client's 10 s request bound; a
transport failure records FAIL honestly rather than retrying. `elapsedMs` is
measured in-process and proves a real wait, not a pre-computed error. Five extra
requests fit the unchanged 600 budget and 10-minute deadline. Global admission
saturation (item 12) remains excluded as budget-infeasible; item 13 browser and
named NOT RUN subchecks are unchanged. Full L08 NOT APPROVED.

Command unchanged:

```powershell
npm run l08:http -- run --database authority_pro_l07_ui_test --phase-a run-20261210T082943Z --confirm-disposable
```

Effects added to the previously documented run: one owner transaction holding an
ACCESS EXCLUSIVE lock on `access.role_permissions` for roughly 5 seconds, released
by `ROLLBACK`; one baseline login/inventory/logout and one recovery inventory on a
fresh run-owned session. No schema or row mutation, no main connection. Tooling at
63 targeted tests and 301 total tooling tests with `check:docs` green (96 documents,
1188 links). Executed the same day after the owner go; see §18.1.

#### 18.1 Execution result (2026-12-10) — 252 checks, 0 FAIL

Executed at `4aa7b0f` with the unchanged command and phase A
`run-20261210T082943Z`; evidence
`tmp/l08-integrated/http-b3021391-b001-4b39-b5ea-23ad00c3cc13`: **252 checks,
247 PASS, 5 named NOT RUN, 0 FAIL**, 486 requests (budget 600), `acceptance=false`.
Item 9 `error-timeout-outage` PASS: the locked catalogue read hit the 5 s JDBC
statement timeout after **3040 ms** and the boundary answered 503
`INVENTORY_UNAVAILABLE` (`urn:authority-pro:problem:inventory-unavailable`, detail
"The authorization service is unavailable.") with no tenant/company id, SQL state,
stack or exception text in the body. `error-timeout-recovery` PASS after the
`ROLLBACK`: the same session answered 200 with payload hash `d2bbfe1e…` equal to the
pre-fault baseline; the frozen JAR remained `41e73911…`. Cleanup PASS (7 accounts and
7 sessions retired, backend forced, port free); preservation PASS (dedicated and
protected containers unchanged, catalog unchanged, main connection never made).
Remaining named NOT RUN: `owned-backend-stop-report` (item 1), `auth-login-rotation`
(item 2), `audit-operator-revocation-record` and `audit-trace-correlation` (item 8),
`tx-pool-scope-clear-reuse` (item 10). Items remain NOT RUN (subchecks only); full
L08 NOT APPROVED.

## 19. Item 12 — global admission saturation (documented limit, never executed)

Decision: global admission saturation is recorded as a **named, intentional limit**
of the HTTP sweep, not as a pending execution. Rationale, grounded in the
qualification already recorded: item 12 carries eight PASS subchecks (anonymous
session-route sweep, login CSRF requirement, missing-CSRF unsafe routes, wrong
methods, sanitized unknown paths, bounded denial burst of 403
`AUTHORIZATION_DENIED` with the owner read still 200 afterwards, no session state
change, store-outage admission). The bounded denial burst already exercises
repeated refusals and proves they neither change state nor block a legitimate read.
A true saturation probe would have to flood admission beyond its capacity; two
independent obstacles make that incompatible with this protocol: (1) the sweep
runs under a hard 600-request global budget and a 10-minute deadline, so a
saturation flood would starve the remaining checks and invalidate the run's
completeness claim; (2) suppressing admission by design denies every probe that
follows, so the same run could no longer distinguish a global-saturation effect
from an unrelated outage. Saturating a shared admission store from this host would
also conflict with the disposable-target and preservation rules.

Consequence: no command is presented for this subcheck, nothing was injected, and
none may be claimed. The limit is stated in the plan (`excluded: global admission
saturation (no budget-feasible saturation fault)`), in the item 12 check limits
and in `items.json` limitations. Item 12 remains NOT RUN (subchecks only). If the
owner wants saturation proven later, it requires a separate protocol with its own
budget, isolated instance and recovery criteria — not an extension of this sweep.

## 20. Increment 10 — item 13 browser journeys (prepared 2026-12-10, executed 2026-12-11)

Scope: the whole item 13, executed through the extended T4 UI harness
(`tools/l07-ui.mjs` plus `tools/e2e/l07-ui.spec.mjs`) against the packaged JAR and
the deployed frontend on the dedicated disposable database. The report contract is
tightened: exactly eleven journeys must be `expected` with zero skipped,
unexpected or flaky tests, and every journey must carry a 64-hex `dom-sha256`
annotation of the document at its key step. Any deviation refuses the run with
`JOURNEYS_INCOMPLETE`, `JOURNEYS_UNEXPECTED`, `JOURNEYS_SKIPPED` or
`JOURNEYS_EVIDENCE_INVALID`.

Journeys, as recorded in the journey evidence:

1. `anonymous access redirects to the login page` — CSP header, `/login`
   redirect and login title (carried from T4).
2. `authenticated journey covers scope, navigation and four languages` — company
   selection by name, owner chips, inventory/audit/preferences navigation and the
   fr/en/it/ar loop with the `rtl` reload (carried from T4; selection no longer
   depends on button position).
3. `disabled account login is refused generically` — `l08-ui-disabled` is
   refused with the single generic alert, no account-state leak.
4. `account without membership sees no authorized scope` — `l08-ui-no-scope`
   lands on the tenants page with the empty-state and no tenant list.
5. `inactive membership is invisible to the scope surface` — `l08-ui-inactive`
   (`memberships.active = false`) sees the same empty-state.
6. `revoked session is refused on reload and loses the scope surface` — the real
   `POST /api/v1/auth/sessions/revoke-others` is called from a Playwright request
   context with the CSRF cookie and header; the reload lands on `/login` and the
   overview is gone.
7. `revoke without CSRF header is rejected and the browser session survives` —
   the same endpoint without `X-XSRF-TOKEN` answers 403 `CSRF_REJECTED`, and the
   browser document keeps its owner chips without a reload.
8. `inventory outage is surfaced with a retry that recovers` — the inventory
   transport is aborted at the browser route layer, the page must show the
   unavailable state with a retry and no module toolbar, then the retry after
   unroute must load the toolbar.
9. `empty audit page renders the empty state without a table` — the audit
   response is fulfilled with `items: []`, so the page must show the empty state
   and no table.
10. `role without the inventory permission is denied without any API request` —
    the operator selects `UI company B`, where it is pinned as `TENANT_ADMIN`
    only; the overview and inventory surfaces show the permission message and no
    request ever reaches `/api/v1/platform/inventory`.
11. `delayed bootstrap keeps every choice disabled until the first selection
    applies` — the bootstrap response is delayed 2500 ms; while loading, every
    choice button stays disabled and the first selection still applies alone.

Fixtures added to `ui:l07:prepare`, in the same disposable database and marker:
a second company `UI company B`, the operator pinned as `TENANT_ADMIN` on it
(role without `platform.inventory.read`), and three negative identities —
`l08-ui-disabled` (`status = 'disabled'`), `l08-ui-no-scope` (active, no
membership) and `l08-ui-inactive` (membership `active = false`). The three
identities reuse the operator's bcrypt hash copied inside the same transaction,
so no new secret file, password or provisioning path is introduced; login still
validates against the real credential store. Seeding remains idempotent under
`ON CONFLICT` and touches only this disposable database.

Evidence: `tmp/l07-ui/journey-<runId>.json` now carries `purpose:
'l08-item-13'`, `journeys: 11` and `journeyEvidence: [{ title, status,
domSha256 }]` — every journey title with the digest of its key document. The
harness still re-checks the main-database fingerprint, the cluster identities,
the protected-container snapshot, the artifact freshness, the 640 MiB floor and
the free ports 8080/4200, and it stops its owned backend and frontend.

Command sequence, unchanged in shape:

```powershell
npm run ui:l07:prepare
npm run ui:l07:run
npm run ui:l07:verify
```

Effects: `prepare` reuses or creates the marked disposable draft on
`authority_pro_l07_ui_test` (migrations no-op expected, seed fixtures above,
DPAPI operator credential kept or re-issued only if absent); `run` boots the
packaged backend on 8080 and the built frontend on 4200, runs eleven Playwright
Chromium journeys sequentially, writes the journey evidence and stops both
processes; `verify` re-checks the marker and the cluster classification. No
connection to the main `authority_pro` database is made.

Limits: item 13 proves the packaged build and the deployed frontend on the
disposable target. Journeys 8 and 9 inject transport failure and an empty
payload at the browser route layer — they prove the UI contract, not a backend
fault (backend faults are proven separately by items 6, 7 and 9); journeys 6
and 7 exercise the real session endpoints and CSRF boundary; journey 11 delays
a real bootstrap response. The DOM digests bind each journey to the document it
observed at that run, not to a fixed baseline. Item 13 PASS as a subcheck; full
L08 NOT APPROVED; the named NOT RUN subchecks are unchanged.

Tooling at 75 targeted harness tests (12 UI, 46 HTTP, 17 matrix) and 304 total
tooling tests with `check:docs` green (96 documents, 1188 links). No database,
container or browser execution was performed at preparation time.

Execution 2026-12-11 under an explicit owner go. The dedicated container was
found exited; the guarded `environment:start` restarted it before any seeding
(`ENVIRONMENT_STARTED`, protected containers unchanged). Two harness defects
refused before any journey ran and were fixed rather than retried: the new seed
declared its `actors` record inside the transaction block and read it after
that block (`ReferenceError`, only reachable once fixtures actually seed — the
increment had never been executed), and the revoked-session journey waited on a
`**/login` glob that does not match the correct `/login?returnUrl=…` redirect.
The declaration was hoisted to function scope with the sanitised failure reason
kept in `FIXTURE_SEED_FAILED`, and the wait now accepts the optional query; an
`ARTIFACT_STALE` refusal also required rebuilding the frontend dist. The final
run reported `L07_UI_JOURNEYS_OK journeys=11` — 11 expected, 0 skipped, 0
unexpected, 0 flaky in 17.3 s, each journey carrying its `dom-sha256`
annotation — followed by `L07_UI_VERIFY_OK` with the marker and cluster
unchanged. Evidence: `tmp/l07-ui/run-18dea852-5e02-4770-b923-6b232c859ed4.json`
(prepare) and `tmp/l07-ui/journey-9296eff8-6845-4753-935b-dec01f1626bb.json`
(ignored). Item 13 PASS as a subcheck; full L08 NOT APPROVED.

## 21. Increment 11 — close the five named NOT RUN subchecks (executed 2026-12-11)

Tooling prepared and gated sweep executed under an explicit owner go on the
disposable database `authority_pro_l07_ui_test` with the phase-A freeze
`run-20261210T082943Z` and the frozen JAR `41e73911…`. The packaged receipt was
refreshed first by `npm run check:backend` (`mvn clean verify`) so
`backend/target/packaged-artifact.sha256` equals the frozen JAR. The five
subchecks left NOT RUN by §18.1 now have executable checks:

1. `owned-backend-stop-report` (item 1) — the runner records every stop of its
   run-owned JVM (graceful, escalated or already exited) with exit code, signal
   and port state, and records the item 1 check from that report. A
   `forced-unconfirmed` child or a still-bound 8080 fails the subcheck.
2. `auth-login-rotation` (item 2) — no anonymous route creates a server-side
   session, so a legal pre-authentication identifier cannot be rotated over
   HTTP. The sweep therefore proves client-side fixation resistance: a
   client-supplied session identifier is presented on the CSRF call and on
   login, login must issue a different identifier, and the supplied identifier
   alone must still answer 401 — `SESSION_EXPIRED` because a cookie is
   presented, `AUTHENTICATION_REQUIRED` when none is. `changeSessionId()`
   remains the server-side guard on the authenticated-session path.
3. `audit-operator-revocation-record` (item 8) — the guarded
   `revoke-sessions-local` packaged mode runs once against the disposable
   database for the run-owned auditor identity while its session is live. The
   check requires: the appended `audit.control_plane_records` row
   (`identity.sessions.revoked_all`) targets that account with the same
   `sessionsRevoked` count, and the same session then answers 401 — the
   revocation purge leaves the presented cookie unknown, so the refusal is
   `SESSION_EXPIRED`. The tool keeps its own gates
   (`AUTHORITY_PRO_SESSIONS_REVOKE=execute`, packaged receipt, 640 MiB floor).
4. `audit-trace-correlation` (item 8) — observed design contract: the 403
   `AUTHORIZATION_DENIED` refusal carries a well-formed instance/traceId pair,
   while the newest family C row keeps `correlation_id` null because no trace
   identifier is persisted by schema. The subcheck records that absence
   explicitly; wire-level trace correlation remains a documented design limit,
   not a persisted audit field.
5. `tx-pool-scope-clear-reuse` (item 10) — not re-executed: the runner accepts
   the newest completed L05 evidence for `authority_pro_l05_identity_test` that
   recorded both `pool_reuse_has_no_tenant_context` and
   `rollback_clears_tenant_context` and left the main database unchanged. A
   missing or incomplete L05 evidence fails the subcheck instead of being
   silently skipped.

New preflight: the sweep now requires `backend/target/packaged-artifact.sha256`
to equal the frozen JAR hash before any side effect (`PACKAGED_RECEIPT_MISSING`,
`PACKAGED_RECEIPT_DRIFT`), because the operator revocation executes that
artifact. A stale receipt therefore refuses the run legibly; refresh it with the
packaged backend verification on the same frozen JAR. Two logins (auditor for
the revocation, owner for the rotation probe) plus one CLI revocation are added;
no schema object, migration or main connection is introduced.

Command unchanged:

```powershell
npm run l08:http -- run --database authority_pro_l07_ui_test --phase-a run-20261210T082943Z --confirm-disposable
```

Tooling at 79 targeted harness tests (12 UI, 50 HTTP, 17 matrix) and 308 total
tooling tests at preparation time.

Execution 2026-12-11, evidence
`tmp/l08-integrated/http-5f7b77f6-2421-4605-8716-b80832933f49/`: 252 checks,
252 PASS, 0 FAIL, `acceptance=false`. The five subchecks are PASS —
`owned-backend-stop-report` (seven run-owned stops, all `forced` with port
free after each, final 8080 free), `auth-login-rotation` (login 204, different
identifier issued, forged cookie refused 401 `SESSION_EXPIRED`),
`audit-operator-revocation-record` (login 204, `/auth/me` 200 before,
CLI revoked 2 sessions, appended family A row with matching target and
`sessionsRevoked=2`, `/auth/me` 401 `SESSION_EXPIRED` after),
`audit-trace-correlation` (403 envelope with 32-hex trace id, newest family C
row `correlation_id` null), `tx-pool-scope-clear-reuse` (L05 run
`b08e4559…`, both pool checks, main database unchanged). Cleanup PASS, fault
residue 0, preservation baseline unchanged. Two harness assertions were
corrected by the first two refusals: the rotation probe and the post-revocation
probe both expected `AUTHENTICATION_REQUIRED` while a presented unknown cookie
is refused as `SESSION_EXPIRED`, and the revocation count parser expected the
`revoke-sessions-single` output prefix instead of `SESSIONS_REVOKE_OK … sessions=N`.

Subcheck PASS does not change any item status: items 1, 2, 8 and 10 remain
NOT RUN as full protocol items and `acceptance=false`.

## 22. Bounded acceptance recorded (2026-12-11)

Owner decision on [03-L08-DECISION-DOSSIER.md](03-L08-DECISION-DOSSIER.md):
**option A — bounded acceptance with the named limitations**; login and
self-service audit absence recorded as a **named exclusion**. The canonical
statement sits in [CURRENT-STATE](../CURRENT-STATE.md#l08-bounded-acceptance--recorded-2026-12-11).
No item status changes, no full fourteen-item `PASS` is claimed, and D5
boundaries (CI/E2E, main migration, production/TLS, capacity, H09) stay
separate approvals.
