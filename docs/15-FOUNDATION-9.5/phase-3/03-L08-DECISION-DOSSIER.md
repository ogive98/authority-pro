# L08 decision dossier — integrated qualification status

**PREPARED / READ-ONLY / DECIDED 2026-12-11 — OPTION A.** Prepared from existing
evidence only; no runtime, database, container, fault or browser execution was
performed to produce it. It neither approves full L08 nor converts any `NOT RUN`
item into a pass. The owner decision it prepared is bounded L08 acceptance with
the named limitations, recorded in §6; nothing below approves CI enablement,
main migration, production/TLS, capacity or disaster recovery.

Companion documents: [fourteen-item proposal](../../11-QUALITY-AND-TESTING/TEST-STRATEGY.md#l08-integrated-qualification-proposal),
[activation protocol](02-L08-ACTIVATION-PROTOCOL.md) (§10–§21 hold the executed
increments), and [CURRENT-STATE](../CURRENT-STATE.md#5-open-owner-decisions)
(D1–D5 record).

## 1. What the owner is asked to decide

1. Whether the bounded L08 claim recorded by the executed subchecks is
   **accepted with named limitations** (option A), or
2. Whether named residuals are **closed first** by additional gated increments
   (option B), or
3. Whether the status simply **stays `NOT RUN`** (option C).
4. Independently of that choice, the disposition of the absent login and
   self-service audit coverage (item 8, D4-style) must be recorded verbatim,
   because the proposal requires an explicit owner disposition for it.

Full `PASS` on the fourteen items is not on the table in any option: no
execution to date claims it, and `acceptance=false` is recorded in every HTTP
bundle.

## 2. Evidence base

| Input | Identity | Notes |
|---|---|---|
| Phase-A freeze | `tmp/l08-integrated/run-20261210T082943Z/header.json` | HEAD `30b0a01`, tree clean; packaged JAR `41e73911…`; migration chain V1–V10 frozen; pinned PostgreSQL image digest; target `authority_pro_l07_ui_test`, system identifier `7709497135114727458` |
| HTTP sweep | `tmp/l08-integrated/http-5f7b77f6-2421-4605-8716-b80832933f49/` | Executed 2026-12-11 at HEAD `d1c15f4` plus a harness delta hashed in the header (committed afterwards as `1eb3940`); 252 checks, 252 PASS, 0 FAIL; preservation and cleanup PASS; fault residue 0 |
| Browser journeys (item 13) | `tmp/l07-ui/journey-9296eff8-6845-4753-935b-dec01f1626bb.json` | 11 expected journeys, 0 skipped/unexpected/flaky; `mainDatabaseUnchanged`, `otherDatabasesUnchanged`, `protectedContainersUnchanged` all true |
| Item 14 | `tmp/l08-integrated/run-20261210T082943Z/items.json` | `PASS` with stated limits (reused draft, no-op repeat) |
| CI | run 48753303045 at `1eb3940` | Five jobs green after a transient Maven download retry; a green CI run at another revision qualifies nothing in this dossier |

The main database stayed at V1 throughout; the protected containers and the
database catalogue were unchanged by the sweep and by the browser run.

## 3. Fourteen-item status

Every item remains `NOT RUN` as a full protocol item; the column "executed
subchecks" records what the harness did verify. `ABSENT` is a named exclusion,
never a pass.

| Item | Executed subchecks (all PASS) | Full-item status | Named limits |
|---|---|---|---|
| 1 — Boot | 8: liveness 200 and readiness `503 OUT_OF_SERVICE` by design; six refused launches (store credential, env override, command line, invalid mode, mode without database, main-database selection) exit 2 with no listener; owned-JVM stop report (7 stops, port free) | NOT RUN | Readiness-up stays an open item-1 claim until the protected nucleus exists |
| 2 — Authentication | 14: CSRF issuance without session; login, identity and memberships; generic refusals (unknown login, wrong password, disabled account); throttle counters, 5-failure threshold with 429, forged-forwarding immunity, guarded reset and recovery; store-outage fail-closed and recovery; client-side fixation resistance with a differing issued identifier | NOT RUN | Cookie/CSRF semantics observed under the disposable test profile, not the production TLS profile |
| 3 — Sessions | 160: cap of three with oldest eviction; current/foreign/unknown revocation references; logout; idle and absolute expiry matrix on all eight protected routes at −5 s / 0 / +5 s with controlled fixture clocks and no prior `/auth/me`; store failure | NOT RUN | Exact boundary equality remains a fixed-clock unit proof; the sweep uses a 5-second margin; single-instance only |
| 4 — Isolation | 7: multi-membership labels; cross-tenant/company identifiers rejected; foreign membership; operator without tenant grant sees nothing; site selector rejected; absent/malformed scope | NOT RUN | Pooled JDBC isolation is not re-executed here; it remains the L05 qualification referenced through item 10 |
| 5 — Permissions | 16: company-scoped and tenant-scoped grants; tenant-only selection does not inherit a company-only grant; auditor/admin scopes; disabled membership; stale revision; role change and restore; account disable and restore | NOT RUN | Role catalogue is the compiled L06 scope; no dynamic role administration exists to qualify |
| 6 — Module access | 4: declared-route/permission agreement; three descriptor faults (malformed, missing, incompatible) fail closed `503 INVENTORY_UNAVAILABLE` without fabricated modules | NOT RUN | No lifecycle/activation engine is claimed (absent by design) |
| 7 — Inventory reads | 6: authorized scoped read; missing-permission and anonymous denial; write/unknown method cannot mutate; error does not fabricate capabilities; catalogue recovery to the pre-fault payload hash | NOT RUN | Read-only compiled inventory only; no stock or business module |
| 8 — Audit correlation | 9: denial admissions (inventory, audit) recorded once with `correlation_id` null; granted reads write nothing; temporary insert-fault fails closed and recovers; operator global revocation row (`identity.sessions.revoked_all`, matching target/count, 401 after) | NOT RUN | Family C carries no HTTP trace id; the wire envelope carries the trace id while persistence stays null; self-service revocation and login write no family A/B record; **login and self-service audit absence needs the owner disposition in §4** |
| 9 — Error handling | 11: validation, scope, auth and undecodable envelopes; method and unknown-path envelopes; no tenant-existence oracle; recovery; store-outage and timeout fail-closed with recovery | NOT RUN | Timeout is a run-owned lock on `access.role_permissions` with the policy catalogue's 5 s statement timeout |
| 10 — Transactions | 9: retention fixture isolation and backdated seed; deferred COMMIT-phase fault rolls back every purge; recovery commits the deletions and the `audit.retention.executed` proof; pooled scope-clearing cross-reference to L05 | NOT RUN | Main scope explicitly excluded; purge covers run-seeded rows only; H03 COMMIT-window fault is disposable-only |
| 11 — Events | 0 | **ABSENT (D2)** | Event delivery is a named limitation; no Event Engine or outbox exists |
| 12 — Unauthorized access | 8: anonymous session-route sweep; login CSRF; missing CSRF on unsafe routes; wrong methods; sanitized unknown paths; bounded denial burst (20/source, 600/global) with the owner read still 200; no session state change; store-outage admission | NOT RUN | Global admission saturation is a documented limit, never executed (budget and contamination reasons in protocol §19); it needs a separate protocol if ordered |
| 13 — Frontend | 11 browser journeys against the real API: anonymous redirect; authenticated scope/navigation/four languages; disabled account; no membership; inactive membership; revoked session on reload; CSRF-rejected revoke with session intact; inventory outage with recovering retry; empty audit state; permission-denied role without API call; delayed bootstrap choices disabled | NOT RUN | Browser-level only; CSP/cookies in the production TLS/proxy rehearsal remain a separate production gate, as the proposal states |
| 14 — Migrations | 1: frozen V1–V10 chain verified on the retained disposable draft, JAR hash equal to the frozen one, main and other databases unchanged | PASS with limits (phase A) | Reused draft with a no-op repeat, not a fresh first application; recovery on a disposable fixture not exercised |

## 4. Named limitations and absences (exhaustive)

1. **Item 11 — events**: ABSENT under D2; an exclusion narrows the claim.
2. **Items stay `NOT RUN`**: subcheck coverage is not full-item acceptance; the
   proposal's mapping vocabulary applies item by item.
3. **Item 12 — saturation**: bounded denial bursts were executed; true
   saturation is excluded as incompatible with the 600-request budget, the
   ten-minute deadline and admission suppression (protocol §19).
4. **Item 13 — production rehearsal**: the journeys run on the disposable
   deployment; TLS terminator, `Secure`/`__Host-` cookies and CSP under the real
   proxy remain the production gate.
5. **Item 14 — first application**: the retained draft is reused (no fresh
   database, no first-apply, no disposable recovery drill); the CI `migrations`
   job applies V1–V10 fresh on `authority_pro_ci`, but that is CI evidence, not
   this L08 target.
6. **Item 8 — login and self-service audit**: absent by design today; the
   proposal requires an owner disposition, not an inference.
7. **Item 8 — trace correlation**: wire-level trace ids only; family C
   `correlation_id` is null by schema; operator revocation audit exists only
   through the guarded CLI.
8. **Item 3 — boundaries**: the sweep uses a 5-second margin around idle 30 min
   and absolute 8 h; exact equality remains a fixed-clock unit proof.
9. **Item 10 — main scope**: retention and COMMIT-window faults are disposable
   only; the main database is never touched.
10. **Item 1 — readiness-up**: readiness is `503 OUT_OF_SERVICE` by design until
    the protected nucleus exists; only liveness is claimed up.
11. **Item 4 — pooled JDBC**: the API isolation matrix is integrated; pooled
    isolation and rollback context clearing remain referenced from L05, not
    re-executed on this revision.

## 5. Options

**Option A — bounded acceptance with the limitations above (recommended).**
Record a dated owner statement accepting the bounded L08 claim: all executed
subchecks PASS, items remain `NOT RUN`, item 11 ABSENT under D2, and §4 limits
named verbatim. This unblocks the programme without adding runtime work, and
keeps CI, main migration, production/TLS, capacity and DR explicitly separate.
Trade-off: the residuals in §4 stay open and must travel with the acceptance
wording.

**Option B — close residuals first.** At least one gated increment on this host:
a fresh-database first application of V1–V10 through the guarded path (requires
adding a database name to the tool allowlist and an owner go), plus the login
and self-service audit disposition, optionally followed by a separate admission
saturation protocol. Trade-off: one to two new gated runs and a small tooling
change before any acceptance; item 12 and the production rehearsal still remain
separate gates.

**Option C — keep `NOT RUN`.** No acceptance recorded; the evidence stays
available and the decision is revisited later. Trade-off: the programme remains
blocked at L08 with all subchecks green but unaccepted.

Recommendation: option A, with the §4 list attached verbatim and the login /
self-service audit disposition recorded in the same dated statement. Option B
is preferable only if the owner wants a fresh-database first application as part
of the acceptance evidence rather than the CI migration job's separate proof.

## 6. Decision record — recorded 2026-12-11

> L08 decision — 2026-12-11 — **Option A**: bounded L08 acceptance with the
> named limitations. The bounded claim is accepted with every §4 limitation
> carried verbatim; items remain `NOT RUN` as full protocol items and item 11
> stays `ABSENT` under D2. Login and self-service audit absence: **named
> exclusion** (not scheduled). Residual increments ordered: none.

The owner statements recorded at decision time are "A — Acceptation bornée" and
"Exclusion nommée". The canonical record sits in
[CURRENT-STATE](../CURRENT-STATE.md#l08-bounded-acceptance--recorded-2026-12-11).
No item status changed, and no full fourteen-item `PASS` follows.

## 7. What this decision would not authorize

CI enablement or an E2E job, main/production migration, production TLS/proxy or
cookie rehearsal, capacity numbers, disaster-recovery acceptance (H09), G0 or
overall programme closure. Those stay separate owner gates as recorded in D5.
