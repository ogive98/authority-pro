# Decision Management

**Decision status:** PROPOSED process details; locked blueprint principles and
explicit approvals are recorded separately below.
**Delivery status:** L02 and the bounded local closed L03 technical persistence slice
are IMPLEMENTED / TESTED; see [main recovery evidence](../PACK-INVENTORY.md#l03-main-recovery-evidence--2026-11-20).
Four technical tenancy tables remain empty. Clean-machine qualification, authenticated
isolation, identity, audit, frontend, full G2–G5 and production releases remain open.

## 1. Decision types

| Type | Use | Approval |
|---|---|---|
| **ADR** | Architecture or technology choice with lasting impact | Explicit owner decision after appropriate technical review |
| **RFC** | N0 change proposal with impact analysis | Explicit owner decision after review |
| **Design note** | N1 implementation approach | Technical review; approval process proposed |
| **Ticket** | N2 work item within authorized scope | Proposed team review; no independent scope authorization |

Product ownership does not establish technical expertise or technical review.
Record the author, reviewer and approver separately, only when evidenced.

## 2. ADR lifecycle and delivery evidence

Decision lifecycle:

```text
PROPOSED -> APPROVED -> (SUPERSEDED | DEPRECATED)
    |
    +-> REJECTED
```

- One ADR per decision, numbered sequentially, never silently replaced.
- Decision approval does not imply implementation, testing, release or permission
  to execute actions outside the approved scope.
- Record status changes with the actual date, decision maker, exact approved
  scope and evidence link. Do not invent an approval date or reviewer.
- Superseding an ADR requires a new ADR referencing the old one.
- ADRs live in [`docs/adr/`](../adr/).

Required sections follow the [ADR template](../14-TEMPLATES/ADR-TEMPLATE.md):
context, problem, options, recommendation/decision, reasons, consequences,
risks, migration implications, decision status, delivery status and evidence.

Track delivery separately: **PLANNED / NOT IMPLEMENTED**, **IMPLEMENTED**,
**TESTED**, **RELEASED**, or **DEPRECATED**. Before advancement, link respectively
to actual code/build artifacts, reproducible test commands and results for the
identified revision/environment, and release approval plus the published artifact.
A diagram, generated specification, unchecked checklist or future path is not
implementation evidence. Test execution and release must never be inferred from
an approved ADR. See [status rules](DOCUMENTATION-STANDARDS.md#3-status-labels).

## 3. Current decision log

### Approval basis

The owner explicitly approved, in the instruction commissioning these corrections:
**Authority Pro**, **C:/Users/admin/Documents/authority-pro**, **one monorepo**,
**Angular + Spring Boot**, **modular monolith**, **shared PostgreSQL with tenant_id
and RLS**, and **normative documentation plus a runnable foundation, with no
business modules**. These approvals are limited to that scope. The instruction
supplies no stable conversation URL or separate technical review; this paragraph
records the available evidence without fabricating either. Preserve these known
approvals; future decision-status advances require a durable approval reference.

[MASTER-BLUEPRINT](../MASTER-BLUEPRINT.md) sections 2 and 5 are the locked source
for DDD, hexagonal architecture, Plugin-Based Components, business-neutral core,
strict ownership, explicit contracts and secure-by-default principles. Section 15
requires FR, EN, IT and AR/RTL. The source's AUTHORITY ONLINE title does not
connect this independent project to legacy AUTHORITY.

### Owner confirmation of foundation orientations

The owner's subsequent conversational response explicitly validated the six presented orientations: "validée sauf que le postgres tourne deja pour une autre application ... creer une nouvelle base de donnes sans toucher a l'ancienne". This is bounded approval of the following principles, not of every implementation detail in the linked ADRs. The approval is recorded from this conversation; no separate technical reviewer, stable conversation URL or executed verification is invented.

1. Spring Security with JDBC-backed browser cookie sessions and CSRF protection.
2. Initial administrator creation through a local operator CLI, never a public setup page.
3. Restricted PostgreSQL runtime privileges, RLS and server-verified transaction-local tenant context.
4. Critical sensitive state changes and their audit commit together or roll back together.
5. Compiled first-party components with explicit contracts; no arbitrary hot-loaded plugins.
6. Application APIs under `/api/v1`, controlled tenant selection and standardized errors.

**Historical database constraint:** PostgreSQL already serves another application, according to the owner. Authority Pro must use a newly created dedicated database, not that application's database or schemas. The original same-server direction and candidate name `authority_pro` were subsequently reviewed; the [dedicated local instance decision](#l03-local-environment-authorization--2026-11-18) now governs environment preparation. No existing database, role, service configuration, data directory or volume may be overwritten or repurposed. No restart, server upgrade, drop/recreate, restore over existing data or global privilege change is authorized. Dedicated project roles need their own approved names and narrowly scoped creation plan because PostgreSQL roles are cluster-wide.

This authorizes the new-database direction, not execution against an unidentified endpoint or elevation of privileges. Host/port, actual server version, unused database/role names, operator authority and safe secret handling must be established before provisioning. A collision or need to alter the other application's security/configuration stops the operation for owner review. No database connection, creation or migration is claimed by this record.

Those six orientations alone did not approve numeric versions, SQL/grants, identity policies, bootstrap guards, session/audit integration, module tooling, tenant headers or exact HTTP/probe contracts. The subsequent L02 decision below approves only its bounded subset. Other G1 implementation/readiness conditions remain open; the existing database is not assumed compatible merely because a client or draft Compose image exists.

| ADR | Decision | Decision status | Delivery status |
|---|---|---|---|
| 0001 | Angular + Spring Boot | APPROVED stack; L02 backend subset approved through ADR-0010, other numeric versions PROPOSED | L02 backend qualified; Angular NOT IMPLEMENTED |
| 0002 | Modular monolith | APPROVED style and bounded L02 package graph/Modulith/ArchUnit selection; future functional dependencies separately gated | Five closed roots qualified; ADR-0025 later approved the single `access -> audit::attempt-admission` edge; other functional services NOT IMPLEMENTED |
| 0003 | Shared PostgreSQL, `tenant_id`, RLS | APPROVED strategy and bounded closed L03 technical integration; authenticated authorization and broader policies remain separately gated; dedicated instance, other applications untouched | Bounded local technical integration QUALIFIED: V1 applied, four empty technical tables, packaged no-op and data-local launches; user-authenticated isolation remains open |
| 0004 | One monorepo | APPROVED organization | Existing private repository and locally qualified L02 backend |
| 0005 | Spring Security + Spring Session JDBC; browser cookie sessions and CSRF; local operator bootstrap | APPROVED orientations; detailed policies/integration PROPOSED | L02 deny-all/CSRF boundary tested; identity/JDBC sessions/provisioning NOT IMPLEMENTED |
| 0006 | One durable publication mechanism, selected by spike: Modulith registry or explicit outbox | ACCEPTED 2026-12-24 — option 2 explicit transactional outbox (spike run `f89ac7af-7edf-4f48-892b-7214af01c209`, 12/12 PASS; §9 owner gates decided; decision record `docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`) | P1 implemented and remotely qualified on disposable databases 2026-12-24 (CI run `51605181175` at `c06d1cd`); P2 scheduler primitive, worker identity, command idempotency and observability implemented locally and remotely qualified on disposable databases 2026-12-24 (CI run `51622161106` at `bba6878`, all five jobs passed); P3 Runtime-root durable workflow runtime implemented locally 2026-12-24 and remotely qualified on disposable databases in CI run `51643442784` at `c934dfc`; P4 production hardening prepared (not deployed) and P5 bounded Level D exit evidence and release record recorded 2026-12-24 (bounded exit; not a production release or deployment; H09 excluded; main database V1) |
| 0007 | Flyway migrations | APPROVED bounded closed L03 subset under the 2026-11-19 authorization; broader upgrade/deployment workflow PROPOSED; excluded from historical L02 | Bounded local migration qualified through the [2026-11-20 recovery](../PACK-INVENTORY.md#l03-main-recovery-evidence--2026-11-20); clean-machine and general upgrade workflow remain open |
| 0008 | Plugin execution model | APPROVED compiled first-party orientation and L02 single-artifact boundary; descriptor lifecycle/distribution details remain PROPOSED; third-party execution deferred | L02 artifact boundary qualified; plugin lifecycle NOT IMPLEMENTED |
| 0009 | Script engine language and sandbox | PROPOSED | PLANNED / NOT IMPLEMENTED |
| 0010 | Numeric Java / Spring Boot version baseline | APPROVED L02 subset; database/frontend matrix remains gated | Portable target JDK/wrapper and online/offline clean L02 verification passed |
| 0011 | URI API versioning and tenant selection/header contract | APPROVED orientations plus bounded L02 local probes/error envelope; tenant headers, identity integration and hosted exposure remain PROPOSED | L02 probes/errors qualified; functional API/tenant selection NOT IMPLEMENTED |
| 0025 | Bounded security-attempt admission for access denials | APPROVED 2026-12-05 — option A, synchronous admission, one named export | Implemented locally; `access -> audit::attempt-admission` is the only Java edge; isolated JDBC burst/store-outage proof pending in L08 |
| 0026 | Identity control-plane audit append boundary | APPROVED 2026-12-05 — option A, documented exception, no second module edge | Four identity adapters keep direct writes, now pinned by action-code allowlist, contract, schema-drift and writer-inventory tests; option B remains future work |
| 0027 | Authenticated backup-manifest provenance | APPROVED 2026-12-07 — option A, detached signature over canonical v3 manifest bytes | NOT IMPLEMENTED; key custody and remaining owner inputs still required before code; no key, signature or backup execution |

### L02 skeleton decisions — 2026-11-18

**Decision status: APPROVED for the bounded L02 design below. Delivery: L02 implemented and locally qualified; see [execution evidence](../PACK-INVENTORY.md#l02-execution-evidence--2026-11-18).** After requesting finalization of L02 decisions, the owner explicitly selected all three recommended answers in the decision questionnaire. The available approval evidence is transcribed here; no stable conversation URL or separate human technical reviewer was supplied. Assistant research and metadata checks are not independent security certification.

| Approval question | Exact selected answer | Approved scope |
|---|---|---|
| Quelle chaîne de compilation approuvez-vous pour le squelette L02 ? | Cible isolée (Recommandé) | Java 21 Temurin 21.0.13+9 portable for this project, Spring Boot 4.1.2 BOM, Maven 3.9.16 and Wrapper 3.3.4 with integrity checking; no global Java replacement |
| Approuvez-vous les cinq composants techniques et leur contrôle automatique pour L02 ? | Modulith et ArchUnit (Recommandé) | One backend artifact, root `com.authoritypro.platform.AuthorityProApplication`, exactly `identity`, `tenancy`, `access`, `audit`, `runtime`; Modulith 2.1.2 and ArchUnit 1.4.2; no intercomponent calls in L02, no event engine or dynamic loading |
| Approuvez-vous le démarrage local fermé et sans base de données décrit ci-dessous ? | Local fermé (Recommandé) | Explicit `skeleton-local` mode on `127.0.0.1`, port 8080 only if free; only GET liveness/readiness, readiness 503 while incomplete; deny other access, retain CSRF, validated configuration and RFC 9457 with `code`/`traceId`; springdoc 3.2.0 for tests/build only |

The selected alternatives were presented against retaining the installed Microsoft JDK, using ArchUnit alone, omitting the HTTP listener, or deferring approval. The isolated target keeps this project reproducible without altering other applications, at the cost of a new local JDK download and verification. Modulith/ArchUnit reduce bespoke boundary tooling but are not a hostile-code sandbox. Minimal local probes permit diagnosis without claiming an authenticated application is ready.

The [version subset](../adr/ADR-0010-java-spring-versions.md#l02-baseline-approval--2026-11-18), [package boundary](../adr/ADR-0002-modular-monolith.md#l02-boundary-approval--2026-11-18) and [local HTTP contract](../adr/ADR-0011-api-versioning.md#l02-local-http-approval--2026-11-18) carry the detailed acceptance constraints. Later exports/consumers need their own declared dependency approval; no placeholder identity, audit or registry service may pretend those capabilities exist.

No JDBC/JPA/driver, embedded database, Flyway migration, session store, default account, login or protected mutation belongs to L02. Database/RLS design and provisioning remain L03, audit L04, identity L05, protected inventory L06 and Angular L07. No change to the existing PostgreSQL application, role or service, not even a connection preflight, is authorized by this decision.

The questionnaire step recorded design decisions only. The portable JDK, wrapper and real skeleton must be verified during separately started L02 implementation; a failed integrity, compatibility or security check stops acceptance rather than authorizing an unsupported override. No download, application code, database access, new commit, push or deployment was performed by that questionnaire record. At that point the previous push remained on hold. This resolved the stated L02 design choices, not all of G1, the database-bearing G2 gate or production readiness.

### L02 implementation and publication authorization — 2026-11-18

The owner subsequently instructed: “continue seule , enchaine avec le lot prochain  commit et pousse , prends les bon choix pour moi”. This authorizes autonomous implementation and qualification of the next lot, L02, followed by a new verified commit and push to the existing repository. It lifts the prior publication hold for the pending documentation and this verified skeleton; it is not evidence that a push or any application test has succeeded.

The bounded work includes project-local tools/build configuration, startup/security adapters, architecture and artifact tests, repeatable qualification commands and the corresponding CI checks. Only the project's own loopback test processes may be started and stopped; an occupied port must not be freed by terminating another service. No business module, PostgreSQL connection/provisioning/migration, other-application change, deployment or automatic L03 implementation follows from this instruction.

### L03 local environment authorization — 2026-11-18

**Decision status: APPROVED for local environment preparation only.** The owner
requested: “prepare tout l'envirenemment authority pro sans toucher a authority”.
The authorized read-only preflight observed PostgreSQL 16.15 in `authority-postgres`,
Windows port 5433, and PUBLIC CONNECT/TEMPORARY privileges on the existing
`authority` database. These privileges do not prove access to application tables,
but cannot be denied to one new role without changing existing permissions.
No application data or password was read, and no existing privileges were changed.

After this finding, the owner explicitly selected **“Instance dédiée (Recommandé)”**
in answer to permission to create a separate PostgreSQL alongside the existing
container. This replaces the earlier same-server local topology, not the shared
`tenant_id`/RLS strategy inside Authority Pro. The owner also reaffirmed that all
other concurrent projects, Docker resources and pgAdmin connections stay untouched.
No separate human technical reviewer or conversation URL is invented.

The bounded preparation uses a new `authority-pro-postgres` container, separate
`authority-pro-pgdata` and `authority-pro-pgsecrets` volumes, and
`authority-pro-network`; only loopback port 5434 is published. PostgreSQL 16.15
uses the already available digest pinned in [Compose](../../compose.yaml), with
256 MiB memory and 0.5 CPU limits. A temporary project-owned, networkless secret
writer is removed only after success; failed resources are retained for inspection.
No existing container is restarted, renamed, attached, removed or reconfigured.

New identities are `authority_pro_operator` (local setup only),
`authority_pro_owner` (NOLOGIN), `authority_pro_migrator` (explicit SET ROLE to
owner) and `authority_pro_runtime` (restricted LOGIN without owner membership).
Only this new cluster's database/schema ACLs are changed. Generated passwords
never enter source, chat, command arguments or logs: Windows CurrentUser DPAPI
protects the project-local credential file, and a dedicated read-only Docker
secret volume supplies bootstrap material. Application migration credentials
must remain separate from runtime credentials.

The [execution evidence](../PACK-INVENTORY.md#l03-local-environment-evidence--2026-11-18)
records what was actually verified. This is not approval or delivery of Flyway,
JDBC application integration, tenant schemas/RLS, identity, audit, Angular,
backup/restore, G2 completion, deployment or publication of this new work.

### Deployment vision integration — 2026-11-19

After reviewing the supplied AI conversation on cloud, private, Windows, hybrid and distributed installations, the owner accepted the recommendation to retain these capabilities in Authority Pro's vision and requested continuation: "ok je te suis , enchaine". This authorizes the present documentation enrichment, not all imperative instructions inside the external conversation. The source's AUTHORITY ONLINE branding does not replace Authority Pro or authorize reuse of the other application.

The [deployment capability matrix and contracts](../02-ARCHITECTURE/DEPLOYMENT-ARCHITECTURE.md#deployment-capability-matrix) reconcile the proposals with existing C01–C58 owners. One product, distribution compatibility, installation lifecycle, controlled fleet operations, local autonomy, selective synchronization, cells/placement, offline entitlements, observability and portable recovery are retained as proposed capabilities rather than silently discarded. Detailed mechanisms, support promises and sequencing remain PROPOSED / NOT IMPLEMENTED.

No new backend component, executable manifest revision, Windows installer, database topology, cloud provider, container, service, CI workflow or remote-management permission is approved by this step. No commit, push, release or deployment follows from it. L03 application isolation/migration decisions remain the next nucleus gate; advanced distribution does not enlarge L01–L08. The immutable blueprint/archive is unchanged. Future delivery requires the scoped decisions below and [actual acceptance evidence](../11-QUALITY-AND-TESTING/TEST-STRATEGY.md#deployment-and-distribution-acceptance).

### L03 isolated qualification authorization — 2026-11-19

After the backend/role audit, the owner selected "Qualification isolée (Recommandé)": qualify Flyway and JDBC without JPA, transaction-local context and RLS using technical fixtures in two NEW test/restore databases inside the dedicated `authority-pro-postgres` instance. The bounded destinations are `authority_pro_l03_probe` and `authority_pro_l03_restore` at `127.0.0.1:5434`; verify environment/cluster identity, role grants, available RAM and both unused names before creation. Stop on collisions, target mismatch or inadequate resources; retain partial resources without automatic deletion.

This allows test-only migrations/DML, an isolated backup/restore and project-local compatibility tooling. It does not authorize migrating `authority_pro`, changing the L02 serving artifact, touching other projects, creating another server, publishing code or claiming G2 completion. Existing project operator/owner/migrator/runtime identities may receive only the necessary privileges in the two new databases; operator credentials stay out of the Java probe. Generated secrets stay protected and are passed only in process memory/stdin, never source, arguments or reports.

Candidate dependencies come from the existing Boot 4.1.2 BOM: Flyway core/PostgreSQL adapter 12.4.0, pgjdbc 42.7.14, HikariCP 7.0.2 and Spring JDBC/transaction support 7.0.10 on the portable Temurin 21.0.13+9. They are authorized for qualification, not approved application pins or proven supported combinations. Record resolved versions, failures, security/license findings, tested boundaries and recovery limitations before recommending application adoption. No identity/session or production tenant-authorization guarantee follows from trusted technical test contexts.

The [executed qualification record](../PACK-INVENTORY.md#l03-isolated-qualification-evidence--2026-11-19) now records 71 probe checks, 50 restored-target checks and the subsequent strengthened verification. This establishes bounded compatibility evidence only. Main-database migration, application dependency adoption and changes to the closed L02 contract still require a separate decision; supply-chain and integrated authorization/recovery acceptance remain open.

### L03 closed application integration authorization — 2026-11-19

After the isolated qualification, the owner selected **"L03 fermé (Recommandé)"** in response to authorization for backend integration and the first main-database migration after passing tests. The approved boundary is JDBC without JPA, separately executed Flyway migrations and technical tenant/organization, company, site and membership structures with forced RLS. The selected candidate versions are the Boot-managed subset already qualified, subject to renewed dependency checks and actual application tests before migration.

Preserve the five closed modules and expose no user API, account, login, management screen, business module or demonstration data. Explicit `skeleton-local` remains database-free in behavior; `data-local` uses only the restricted runtime credential and never migrates; `migrate-local` uses only the migrator credential and never starts HTTP. All modes stay local and fail closed; successful database checks do not make the incomplete nucleus ready. Transaction contexts in this slice are internal technical boundaries, not authenticated membership authorization or a substitute for L04 audit/L05 identity.

The only main mutation target is `authority_pro` in the previously verified dedicated `authority-pro-postgres` at `127.0.0.1:5434`. Production migration SQL contains no fixture data. First qualify tracked migrations/transactions on new collision-checked `authority_pro_l03_app_test` and `authority_pro_l03_app_restore`, preserving the earlier scratch databases and all other projects. No automatic deletion, resource adoption, role-wide privilege changes, other-server access, service restart, commit, push or deployment is authorized. Verify actual test results, source/artifact identity and exact target before applying the first migration; retain partial resources and stop on failures.

### Visual composition documentation authorization — 2026-11-20

After reviewing AP-ARCH-EVOL-001 and AP-MASTER-CONSTITUTION-001, the owner requested: "ok continue sans rien oublier des document fonctionnalites et modifications que je t'ai donner". The assistant presented an additive consolidation plan covering the existing capability inventory, UAM, studios, extension points, runtime, decisions and acceptance scenarios. The subsequent instruction "enchaine" authorizes this documentation consolidation. It does not approve every imperative in the supplied documents, rewrite the constitution, or authorize implementing their complete product vision. This record transcribes conversational evidence; no stable conversation URL or independent human review is claimed.

Preserve the immutable blueprint/archive, C01–C58, existing approved architecture and the socle-only implementation boundary. The [source and requirement map](../PACK-INVENTORY.md#visual-composition-coverage-refinement) retains both complements, including commercial, business and advanced operational candidates without adding them to the current delivery scope. Amend existing specifications rather than creating a parallel constitution or reorganizing the repository. New semantic contracts and allocations remain **PROPOSED / NOT IMPLEMENTED**, with O20–O25 below recording unresolved decisions.

No code, executable manifest schema, database, service, container, CI configuration, permission setting, commit, push or deployment is authorized by this documentation step. The previously authorized closed L03 work remains in progress and separately gated; historical L02 and isolated scratch evidence is not acceptance of the current application integration. Any N0 amendment still requires the constitution's RFC, ADR, impact/security review, migration plan and explicit owner approval.

### Qualification checkpoint publication authorization — 2026-11-20

The owner subsequently requested "prochaine etape puis commit et push", authorizing continued bounded L03 work and publication of verified changes, including the approved documentary consolidation. This supersedes the earlier commit/push hold for this checkpoint only, not the prohibitions on other projects, destructive cleanup, service restarts or deployment. The [application qualification record](../PACK-INVENTORY.md#l03-application-qualification-checkpoint--2026-11-20) distinguishes successful backend/persistence/restore checks from the still-unexecuted main migration and valid packaged database launches. Publishing that checkpoint does not close L03 or G2.

### L03 main recovery and publication authorization — 2026-11-20

After the disclosed [post-migration stop](../PACK-INVENTORY.md#l03-main-migration-stop--2026-11-20), the owner requested "continue", then "puis enchaine et commit et push". This authorizes the bounded continuation and publication of verified changes, not a replay of the failed first-migration command. Bind recovery to the retained failure/qualification IDs and immutable journal hashes; keep the applied V1, existing privileges and all original journals unchanged. Verify the exact initialized default ACLs, type and column privileges, complete compared catalog, empty main tables, executable evidence and protected-resource identities before running only the outstanding packaged no-op and positive data-local checks. Record results in separate append-only recovery journals and stop on any new claimed failure.

No destructive cleanup, privilege weakening, other-project changes, persistent service, production deployment or automatic implementation of audit/identity/frontend is authorized. Those lots retain their own contracts and gates. Commit/push permission applies to the verified L03 continuation and its evidence; the earlier failed result must remain visible.

### Catalogue and layer integration authorization — 2026-11-21

The owner first required all capabilities in the supplied catalogue ("il faut absolement mettre tte ces fonctionnalites"), requested analysis, then explicitly authorized integration ("integre aussi tt ca") while reaffirming Modular Monolith, DDD, Hexagonal Architecture and PBC. The subsequent twelve-layer attachment supplements the same request. This authorizes updating existing architecture, requirements, terminology and acceptance documents, not implementing every source imperative. The [required target catalogue](../PACK-INVENTORY.md#required-target-catalogue--2026-11-21) records source identities, individual capability names and their mapping; the [architecture clarification](../02-ARCHITECTURE/TARGET-ARCHITECTURE.md#architectural-foundations-and-logical-layers) owns the twelve logical responsibility layers.

All supplied capability families are required coverage of the long-term product target, rather than disposable optional ideas. Optional installation, edition and deployment-profile support are separate from this requirement; scheduling, detailed contracts and implementation acceptance remain open. Retain each capability or an explicitly traced equivalent, accountable area, dependencies, gaps and acceptance criteria; omission or removal needs an explicit owner decision. This does not make every capability mandatory in every installation, expand L1 acceptance, approve commercial operation or authorize business modules. Current technical implementation remains limited to the previously approved slices.

The owner's **Packaged Business Capabilities** describes the product packaging and governance of capabilities; the blueprint's **Plugin-Based Components** remains the historical technical formulation. [ADR-0002](../adr/ADR-0002-modular-monolith.md#product-and-logical-layer-clarification--2026-11-21) and the [glossary](../GLOSSARY.md) make this correspondence explicit without changing first-party compilation, trust, module boundaries or executable manifests. The twelve numbered layers are a responsibility map, not a Java dependency chain, twelve deployment units or replacements for DDD/ports and adapters. Universal and Unified Application Model refer to the same proposed UAM, not two models; Application Studio complements the retained studios.

The supplied folder tree, P0 priority labels, business examples and suggested technologies remain explanatory inputs. No directory move, Maven restructuring, new module root, runtime loading, schema/permission change, database operation, broker/cache/provider installation, service restart, commit, push or deployment is authorized by this documentation instruction. Source business nodes call separately authorized provider contracts; no Orders, Inventory, invoicing or printing demonstrator is introduced. Unknown physical outcomes require reconciliation, not a promise of exactly-once printing. The source's later audit/reliability phase cannot defer protections required before sensitive mutations.

This is an assistant-authored record of actual conversational authorization, not an independently reviewed complete architecture or an N0 mechanism amendment. Preserve the immutable blueprint, existing C/VC identifiers, lot IDs, previous evidence and uncommitted L03 continuation. Detailed UAM, runtime, trust and deployment choices remain O12–O25 gates; the detailed L04 contract is now drafted with owner decisions pending, not completion of every advanced engine before coding.

### L04 detailed contract drafting — 2026-11-21

The owner instructed "prochain travail" after the catalogue and layer integration. The documented next nucleus gate was the detailed L04 atomic-audit contract, so this instruction authorizes drafting [Audit Engine §9](../04-PLATFORM-ENGINES/AUDIT-ENGINE.md#9-l04-detailed-contract-proposal--2026-11-21) only. The proposal records concrete taxonomy, logical schemas, append/read rules, failure semantics, retention proposals and acceptance cases.

After reviewing the drafted contract, the owner answered grounded questions on 2026-11-21 and selected every recommended option:
**D1** approve taxonomy v1 as written; **D2** critical audit 24 months, failed attempts 30 days raw and 90 days aggregated; **D3** successful login/logout/session creation are not critical in L04, while session revocation is; **D4** tenant-wide readers see all companies, company-restricted readers only their own; **D5** 20 records/minute per source class, 600/minute global and a 2,000-record queue, with aggregation and visible suppression counters; **D6** 4 KiB and 20 metadata entries, 100-row pages and the three named read permissions.

This approves D1–D6 of the contract. L04 remains the existing **audit** platform/security root, not a business module: no Orders, Inventory, invoicing or other domain function is introduced. The proposal remains assistant-authored and requires observed acceptance evidence.

### L04 isolated implementation authorization — 2026-11-21

After that clarification, the owner selected **“Oui, isolée (Recommandé)”** in response to authorization for L04 implementation. This authorizes Java code, one Flyway migration and tests for the existing `audit` root, executed only against a **new L04 test database** inside the dedicated `authority-pro-postgres` instance. Verify the new database name is unused and bind the run to the expected environment; stop on collisions or wrong targets.

The main `authority_pro` database, its V1 history and four empty tables, all L03 journals, the serving modes, other projects, containers/volumes and pgAdmin state remain untouched. No L04 main migration, service restart, permanent HTTP exposure, production deployment, commit or push is authorized. Runtime/migrator credentials follow the existing DPAPI/stdin pattern; no secret enters source, arguments or logs. Partial or failed resources are retained for inspection, never silently deleted.

Capability status remains **NOT IMPLEMENTED** until the isolated migration, transactional append/rollback fault cases, scoped reads, bounded failed-attempt path and negative tests actually pass and are recorded. Approval of the contract and of this bounded environment is not acceptance of G3/G4 or production readiness.

### L04 isolated implementation verified — 2026-11-21

The bounded implementation authorized above was executed. One Flyway V2 migration, the `audit` domain/application/adapter code, pure tests, an isolated executable qualifier and the `tools/l04-audit.mjs` guard were added. The backend suite passed 89 tests, and the qualifier ran only against the new `authority_pro_l04_audit_test` database, reporting `AUDIT_QUALIFICATION_OK checks=36` with evidence under `tmp/l04-audit/`.

The runner recorded the main `authority_pro` database (V1 history, four empty tenancy tables), every other database and the protected container snapshot as unchanged before and after. The main-database V2 migration, L05 wiring, HTTP/UI exposure, retention execution, commit/push and any G3/G4 claim remain unauthorized. The earlier "NOT IMPLEMENTED" paragraph is preserved as the state before this evidence; the isolated test-database implementation is now verified, not the production capability.

### L05 detailed contract drafting — 2026-11-21

After the L04 evidence was recorded, the owner instructed **“enchaine prochaine etape”**. The documented next nucleus gate is L05 identity/access, whose high-level orientations were already approved but whose session, provisioning, policy and permission details were still PROPOSED. This instruction is recorded as authorizing drafting of [Identity and Access §10](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md#10-l05-detailed-contract-proposal--2026-11-21) only: logical schema, session policy, local provisioning, HTTP contracts, own-membership label policies, permission catalogue, failure semantics, acceptance matrix and decisions D1–D6.

No identity, session, provisioning, database-role, dependency, migration or HTTP change is authorized by this drafting step. D1–D6 require explicit owner answers, and implementation will then need a separate isolated authorization, as L04 did. The constraint that the socle contains no business module still applies: no Orders, Inventory, invoicing or other domain capability is introduced.

### L05 decisions D1–D6 approved — 2026-11-21

The owner answered the two decision rounds for [Identity and Access §10.10](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md#1010-owner-decisions-before-implementation): BCrypt strength 12; 30-minute idle / 8-hour absolute / 3 concurrent sessions with rotation; SELECT-only membership-gated label policies on tenants and companies; non-critical logout with atomic administrative revocation audit; `provision-local` mode with a dedicated `authority_pro_provisioner` role, single-use guard and atomic control-plane audit; five named permissions and three named roles without wildcard or inheritance.

This approves the contract only. Implementation, dependency changes (Spring Session JDBC and the packaged-artifact baseline amendment), the new database-role provisioning step, any migration and any HTTP exposure require a separate isolated authorization and remain **NOT AUTHORIZED** until then.

### L05 isolated implementation authorization — 2026-11-21

The owner then selected **“Oui, isolée (Recommandé)”** in response to authorization for L05 implementation against a new `authority_pro_l05_identity_test` database inside the dedicated `authority-pro-postgres` instance. This authorizes Java code for the existing technical `identity`, `access` and `tenancy` roots (no business module), one Flyway migration, the Spring Session JDBC dependency with the corresponding L02 packaged-artifact baseline amendment, one dedicated non-owner PostgreSQL role `authority_pro_provisioner` (connection limit 1), tests, an isolated executable qualifier and its guard tool.

The main `authority_pro` database (V1 history and four empty tenancy tables), every other database and project, L03 journals, the serving modes, containers/volumes and pgAdmin state remain untouched. No main-database migration, permanent HTTP exposure, production deployment, commit or push is authorized. Runtime, migrator and provisioner credentials follow the existing DPAPI/stdin pattern; no secret enters source, arguments, logs or evidence. Partial or failed resources are retained for inspection, never silently deleted.

### L05 isolated schema verified — 2026-11-21

Within that authorization, `V3__identity_access_foundation.sql` (identity/access technical schemas, role catalogue, membership authorization revision and disable marker, membership-gated label policies) was applied to the new `authority_pro_l05_identity_test` database and verified with `IDENTITY_QUALIFICATION_OK checks=29`; evidence is `tmp/l05-identity/run-81e8bba0-aace-4ac1-9bca-e41268c98af9.json` and the details are recorded in [Identity and Access §10.12](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md#1012-isolated-schema-evidence--2026-11-21). The pure domain (login normalization, session policy, permission catalogue/evaluator, membership-selection decision) and the read-only JDBC identity/authorization foundations are implemented and covered by the qualifier; the backend suite holds 109 tests. The main `authority_pro` database, all other databases and the protected containers were fingerprinted before and after and are unchanged.

Two authorized items are not yet started because they require an external change: Spring Session JDBC is absent from the offline Maven repository, and the `authority_pro_provisioner` role requires provisioning a new database role and its DPAPI secret plus matching `tools/local-environment.mjs` assertions. Identity/access Java services, session store, provisioning mode, HTTP contracts and their qualifier checks remain unimplemented pending those two environment decisions; no capability is claimed.

### ADR-0024 slice B approval — 2026-12-04

The owner approved slice B of [ADR-0024](../adr/ADR-0024-audit-tamper-evidence.md)
only: unkeyed anchored SHA-256 digests over canonical ordered audit rows, an
`audit.integrity.anchored` control-plane record, a guarded verification tool and
the anchor block carried by the backup manifest. Slices C (append-only trigger),
A (per-row hash chains) and D (external WORM/notary) remain deferred.
The initial unit-level implementation passed 163 tooling checks on 2026-12-04,
with 245 unit and 8 packaged backend tests. Local serialization, snapshot,
reference-identity and V1 backup corrections subsequently pass 174 tooling checks;
no anchor/verify or corrected backup round trip has run on PostgreSQL.
The external JSON manifest is not sealed or authenticated by the encrypted dump;
trusted reference custody remains necessary. This clarification records the actual
implementation, not a new signing or provider decision. No tamper-proof claim
follows from the approval.

### Autonomous audit alignment scope — 2026-12-04

The current mission was initially read-only; the owner subsequently requested eight
autonomous steps and delegated recommended choices. The acknowledged execution scope
was historical reconstruction, technical audit, safe validation, local reversible
corrections, documentary reconciliation, proposed constitution/contracts, qualification
plans and final verification. Real databases, approved policies/ADR decisions,
deployments and commit/push remained excluded. Historical Git permissions in older
conversations do not expand this mission's explicitly retained boundaries.

The local recommendation adopted is to reuse the existing fourteen document roles,
retain all five closed roots and the frozen manifest, repair backup rotation/date
validation without executing backups, and prioritize confirmed security defects before
new engines. This records an execution scope, not blanket N0 approval or G0 acceptance.

| Pending authorization | Recommended disposition, not an approval | Evidence needed before execution/closure |
|---|---|---|
| G0 and documentary authority | Keep working status/evidence/requirements/approval roles separate; do not infer G0 from implemented slices | Explicit bounded owner acceptance and unresolved-risk disposition |
| Security repair slice | Enforce existing eight-hour policy in the common session path; review audit admission/coverage and atomic purge proof without changing retention policy | H01 common-session correction and the fail-closed store-failure filter are implemented locally on 2026-12-05 with ten focused tests; the JDBC/all-route runtime evidence was executed by the 2026-12-11 L08 sweep (item 3, 160 subchecks PASS, 5-second clock margin; item remains NOT RUN). H03 purge/proof now shares one transaction, covered by the ten-test retention suite; PostgreSQL fault proof was executed on the disposable target on 2026-12-07 and the item-10 COMMIT-phase subchecks on 2026-12-11, with exact-COMMIT-window injection and main scope still unproven. H04 admission implemented locally under [ADR-0025](../adr/ADR-0025-bounded-attempt-admission.md) (one edge, 281+8 tests); the repeated-denial/store-outage runs were executed on 2026-12-11 (item 12, saturation excluded). H07 mapped ten cross-schema SQL paths; [ADR-0026](../adr/ADR-0026-identity-control-plane-audit-append.md) approves the four direct identity control-plane writes as a documented exception with contract/schema/writer tests, no second edge. Bounded L08 acceptance (option A) was recorded on 2026-12-11, with login and self-service audit absence as a named exclusion |
| L08 and E2E CI | Adopt the proposed fourteen-case plan; use an isolated synthetic environment, never main; review a portable harness before workflow changes | Explicit destination/runner scope, event non-applicability decision or approved technical event slice, retained sanitized artifacts |
| Backup provenance and off-host recovery | Select authenticated manifest binding and independent reference/key custody; then choose an off-host destination | Trust model, controlled key recovery, interruption/restore/RPO/RTO qualification; ADR-0016 targets unchanged. H02 options A–C are prepared in the [runbook](../15-FOUNDATION-9.5/phase-8/00-BACKUP-RESTORE-RUNBOOK.md#81-h02-provenance--option-a-selected-and-refusal-tooling-delivered); no option or key custody is chosen |
| Production rehearsal/capacity | First qualify actual TLS/proxy/application in isolation; measure authenticated workload before any opening | Topology, workload/resource budget, approved isolated destination and readiness acceptance |
| Contract/registry evolution | Prefer a separately versioned availability projection for review; keep `0.1.0` frozen and no new exports now | Specialized schemas, owner/consumer graph, compatibility/authorization tests and selected N0 changes |
| AI, ecosystem and CONNECT | Retain existing target design; defer execution until contracts, trust and authority are reviewed | Provider/data-egress/quotas, signing/isolation, installation identity and offline/replay decisions |

Already decided: ADR-0015 option B, ADR-0013 application-side production parameters,
ADR-0016 recovery targets, ADR-0017 CI scope, ADR-0018 90-day retention, U-04
option A (keep the bounded state, owner-delegated 2026-12-23), and ADR-0024
slice B. Do not ask for these decisions again; activation, enlarged scope and actual
qualification are separate. No engine, migration, purge or production launch is
approved by this table.

## 4. Open decisions

These questions are explicitly open. Recommendations must not be implemented
silently as though approved. Phase references are planning suggestions only.

| # | Question | Impact | Target |
|---|---|---|---|
| O1 | Compiled first-party execution and bounded L02 single-artifact packaging/boundary tools approved; later descriptor lifecycle/distribution and any declarative or isolated third-party execution remain open. A classloader is not an untrusted-code sandbox | Security, contracts, operations | Before later lifecycle/distribution implementation or any third-party execution authorization |
| O2 | Script engine: GraalJS, typed DSL, or no scripts in the foundation? | Security, UX, performance | Before any Phase 5 authorization |
| O3 | Search: PostgreSQL full-text vs OpenSearch | Infrastructure, cost, relevance | Before search implementation |
| O4 | Marketplace and licensing operating model | Product, legal | Future vision |
| O5 | Which operations are local-only, online-only or synchronized; what write authority, validity window, conflict/tombstone/checkpoint policy and schema/revocation behavior apply? | Data integrity, privacy, disconnection and recovery | Before a selected hybrid slice; see deployment consistency contract, not general table replication |
| O6 | Is any staged language rollout acceptable? FR/EN/IT/AR with RTL remain required; FR/EN-only is not approved | Accessibility, acceptance | Before language scope changes |
| O7 | AI providers and data-sharing policy | Compliance, cost | Future vision |
| O8 | Earlier JDK/build/boundary choices and Angular 22.3.0 selection have implementation evidence; future version changes and clean-machine qualification remain gated | Compatibility and maintenance; dated evidence cannot qualify changed inputs | Fresh compatibility evidence for changed inputs, not another L07 frontend selection |
| O9 | L05 session/CSRF, guard, role/grant and 30-minute idle / 8-hour absolute / 3-session policies are decided; ADR-0013 production parameters are decided. The common session path now refuses absolute-expired sessions (local unit evidence 2026-12-05), but all-route JDBC/filter proof, MFA and broader recovery/production acceptance remain open | Security, authorization | Qualify the existing policy across protected routes; separately approve unresolved production policies |
| O10 | Dedicated environment and bounded L03 integration have historical local evidence; L05 authenticated membership context has isolated evidence. Fresh clean-machine and integrated L08 qualification remain open; main stays at V1 under ADR-0015 option B. Dated revisiting 2026-12-23 (documentation only, no reopening requested): the five ADR-0015 preconditions are restated with their dated state in the X-01 revisit brief and no reopening is requested, so option B stays in force | Data isolation and coexistence | No scratch-to-main acceptance inference; never replay the historical main migration/recovery commands |
| O11 | Critical sensitive-state/audit atomicity, ADR-0018 90-day retention, U-04 option A (keep the bounded state, 2026-12-23: scheduling, broader activation and main scope deferred) and ADR-0024 slice B are decided; retention purge/proof now shares one transaction locally, while framework audit coverage, PostgreSQL fault proof, broader integrity slices and measured resource budgets remain open | Integrity, capacity | Qualify the existing approved scope and separately review extensions; no main purge or retention-policy change |
| O12 | Which bounded workflow dialect/engine, definition/instance ownership, task/deadline rules and running-version/external-effect protocol satisfy the deferred execution contracts? | Durability, tenant isolation, operating and migration cost | Before any selected L3 workflow/automation slice; not an L02 blocker |
| O13 | What agent/service identity, attenuated delegation, exact-action approval, memory/provenance and execution-budget policies apply, alongside O7 provider/export decisions? | Authority, privacy, audit and human control | Before selected L3 agent tools or memory; no approval through model confidence |
| O14 | Which governed UI schema dialect, compiled widgets, API bindings and publication/version rules are supported? Runtime entity/table/code generation remains outside this proposal | Contract evolution, accessibility and data ownership | Before C12/C38/C39 schema support in L2/L11; visual/AI builders remain L3 |
| O15 | Which profile/capability vocabulary, versioned module declarations, resource/connectivity requirements and release compatibility matrix are supported? | Installation correctness and contract evolution; standards/adapters versus unnecessary abstractions | Before deployment-aware manifest/runtime changes in a selected L2/L09–L11 slice |
| O16 | Which hosted/private topology, global pool budget, workload/SLO, session revocation, coordination, rolling-version window and migration runner are qualified? | Capacity, isolation and operating cost; simplest measured topology first | Before hosted or multi-instance support claims; no mandatory gateway/cache/broker/Kubernetes |
| O17 | Which Windows/architecture baseline, packaging/runtime/service strategy, signing trust, upgrade interruption and data-preserving removal policy apply? | Installation privileges, dependency redistribution, support and recovery | Before a Windows distribution slice; normal browser first, desktop shell optional; PostgreSQL baseline retained |
| O18 | Which installation bootstrap/rotation/clone rules, local customer permissions, remote-action limits, central-outage behavior and offline entitlement validity apply? | Fleet compromise, privacy, availability and offline revocation limits | Before remote fleet/entitlement actions; coordinate with O4/O5/O9/O11; no universal tenant access |
| O19 | Which cell/region placement authority, identity/session boundary, write fencing, tenant-movement scope, replication consistency and failback/RPO/RTO are justified? | Residency, integrity, recovery and operational cost | Before cell/multi-region implementation; evaluate independent installations and active-passive recovery first |
| O20 | What UAM ownership, versioned semantic dialect, references, import/export boundaries and coherent publication record join data/UI/process/capability definitions without duplicating domain or execution state? | Cross-studio compatibility, security, migration and model portability | Before a UAM schema or runtime; recommend a semantic model separate from canvas layout, domain values and provider state |
| O21 | Which typed node/port contracts, composite encapsulation, parameter binding, nesting/cycle rules and resource limits are supported, and which existing runtime owns execution? | Determinism, reuse, recovery and denial of service | Before composition execution; coordinate with O12 and preserve one authority for each execution fact |
| O22 | Which versioned screen extension points and permission-filtered visualizer projections may expose real installed capabilities, configuration and development navigation? | Metadata confidentiality, UI compatibility and accessibility | Before visualizer/injection implementation; recommend declared contributions, never arbitrary source rewriting or automatic Java-to-graph conversion |
| O23 | How do Application Studio and the retained composition/development workspaces map to Studio lifecycle areas, analytics and AI; which required target capabilities are supported, installed, enabled, configured, published or entitled in each profile? | Product clarity, governance and independent operation; catalogue coverage is required by the 2026-11-21 integration, not a complete edition contract | Before product contracts; retain analytics/decisions and common AI assistance, no discarded studios; PBC product/technical terminology is reconciled in ADR-0002 without changing execution rights |
| O24 | What reviewed development/build/migration/trust pipeline supports new data models, custom code, device adapters and reusable packages? | Ownership, executable supply chain, local-device authority and physical effects | Before generators, code publication or device execution; UI settings never authorize DDL, signatures never prove sandboxing and unknown print results require reconciliation |
| O25 | Which critical UAM/registry/extension contracts require N0 protection, and which dependent tooling can follow N1 without weakening approved boundaries? | Constitution compliance and durable compatibility | Before corresponding contract changes; keep existing N0 requirements, classify impact rather than accepting a blanket N1 label from a complement |

Open decisions need realistic options, trade-offs and a PROPOSED recommendation,
followed by explicit approval evidence. No universal RLS bypass is an acceptable
substitute for separately authorized control-plane and tenant-plane operations.

## 5. Emergency changes

PROPOSED procedure: an emergency may shorten design review to restore service,
with an ADR and incident record within 48 hours. It does not waive explicit
approval, security boundaries or evidence requirements. No service is released today.

## 6. Traceability

Every future approved N0 change must link its approval, RFC and ADR to the
implementation review and changelog. Implementation, tests and releases retain
separate evidence links; documentation approval alone cannot close a phase gate.

## Related documents

- [Platform Constitution](PLATFORM-CONSTITUTION.md)
- [Versioning and Compatibility](VERSIONING-AND-COMPATIBILITY.md)
- [Risk Register](../13-IMPLEMENTATION/RISK-REGISTER.md)

### L05 implemented and qualified — 2026-11-23

The two former external blockers were resolved inside the same isolated authorization: Spring Session JDBC 4.1.1 was already present in the offline repository, so it is wired explicitly (Spring Boot 4 does not auto-configure it) with the L02 packaged-artifact baseline amended accordingly, and the dedicated `authority_pro_provisioner` role was provisioned with a DPAPI secret and matching environment assertions. `V4__session_store_and_provisioning.sql` adds the session table and provisioning guard; the identity/access application and adapter layers plus the §10.5 HTTP surface are implemented and only exist in `data-local` mode.

Implementation decisions D7–D12 were decided and recorded in [Identity and Access §10.10](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md#1010-owner-decisions-before-implementation): SPA-compatible CSRF cookie and header handling, own-profile content without language/theme or permission enumeration, per-source throttling instead of a durable account lock, absolute 8-hour lifetime from session creation, 3-session oldest-eviction, and local cookies without `Secure` pending TLS deployment.

Verification: offline `mvn clean verify` passed 128 unit/HTTP/architecture tests and seven packaged-JAR integration tests with zero failures or skips; `npm run identity:l05` reported `IDENTITY_QUALIFICATION_OK checks=36` against `authority_pro_l05_identity_test` (V1→V4), evidence `tmp/l05-identity/run-8bf7c9af-8b5b-46d2-9137-61febcddf21e.json`; details in [Identity and Access §10.13](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md#1013-isolated-implementation-evidence--2026-11-23). Main database, other databases, containers and earlier evidence were fingerprinted unchanged. Commit and push to origin `main` were authorized by the owner and are the remaining delivery step; main-database migration, production deployment and real-browser acceptance stay separate.

### L06 protected inventory decisions approved — 2026-11-24

The owner approved the three implementation points for L06 after reviewing the
PROPOSED contracts in [Module Runtime §4–§8](../03-CORE/MODULE-RUNTIME.md) and
[Identity and Access §10.7](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md#107-permission-evaluation-and-administrative-changes):

1. **Manifest subset frozen.** The foundation manifest stays exactly `0.1.0`
   with its eleven existing fields; unknown fields are rejected; only compiled
   first-party resources are discovered; the descriptor digest is SHA-256 over
   the exact compiled bytes; the build revision is injected by the build and is
   not a manifest field; the release record stays a separate reviewed artifact;
   only exact versions are accepted.
2. **Named exports stay empty.** No dependency or capability export is declared
   for the five roots in L06. The inventory permission catalogue adds exactly
   one code, `platform.inventory.read`, with control-plane scope and a
   `TENANT_OWNER`-only grant, alongside the five existing codes and ten existing
   grants; the ownership map is derived from V1–V4 migrations only.
3. **Read-only protected surface.** `GET /api/v1/platform/inventory` requires an
   authenticated, authorized session, runs only in `data-local` mode and serves
   data-local facts only: module id, version, digest, lifecycle, availability
   reason, dependencies, capabilities, permissions and data ownership. It
   exposes no filesystem paths, secrets, tenant data or stack traces, fails
   closed with 503 when descriptors cannot be trusted, audits administrative
   transitions, does not write critical audit for reads, and records
   authorization refusals in `audit.security_attempts`.

Execution constraints recorded with this approval: no main/production
migration and no replay of `migrate-main`/`recover-main`; L06 schema changes
(V5) are exercised only on a dedicated isolated test database; the main
`authority_pro` database remains at V1; other projects' containers and
databases are untouched; all L04/L05 `run-*.json` evidence is preserved.

Implementation followed those constraints on 2026-11-24. Offline
`mvn clean verify` passed 151 unit/HTTP/architecture tests and seven
packaged-JAR integration tests; `npm run inventory:l06` passed 12 isolated
checks on V1→V5 and `npm run identity:l05` still passed 36 checks against the
retained V4 database. Descriptors live at classpath `authority-pro/modules/`
because Spring Boot 4 does not relocate arbitrary `META-INF` resources into
`BOOT-INF/classes/`. Evidence is recorded in
[L06 protected inventory evidence](../PACK-INVENTORY.md#l06-protected-inventory-evidence--2026-11-24).
Lifecycle, enablement, real-browser acceptance and any main-database migration
were not performed.

### X-01 main-database level decided — 2026-11-30

The owner decided X-01 as **option B**: the main `authority_pro` database stays at
V1 and only disposable databases host the application. `data-local`, `migrate-local`
and `provision-local` now refuse to start with `MAIN_DATABASE_NOT_QUALIFIED` unless
`AUTHORITY_PRO_DATABASE` selects the disposable evidence database; an invalid
selection or mode still reports its own refusal first, and no secret is read and no
connection is opened before the refusal. The decision is revisited after a successful
restore drill (P4); any later migration needs the five preconditions of the
[Phase 2 database map](../15-FOUNDATION-9.5/phase-2/03-DB-OWNERSHIP-AND-MIGRATION-MAP.md#5-decision-x-01--main-database-level)
and a new explicit approval. The full record is
[ADR-0015](../adr/ADR-0015-main-database-level.md). Evidence: `SkeletonSettingsTest`
and `PackagedSkeletonIT` (three modes refused, exit code 2), clean verify 200
unit/architecture/contract tests and 7 packaged integration tests on 2026-11-30. No
backup, restore drill, migration or container action was performed.

### P4 restore drill scope approved — 2026-11-30

The owner scoped the first restore drill: source is the main `authority_pro`
database at V1, dumped read-only; restoration targets a dedicated
`authority_pro_restore_drill` database that is dropped afterwards; evidence covers
dump and restore durations, catalog and Flyway fingerprints and migration digests.
The tool is built now (`tools/restore-drill.mjs`, npm script `restore:drill`, six
refusal tests in `npm test`), but nothing is executed in this revision: no container
start, no database creation. Execution requires an explicit owner go on the exact
command; the tool then starts `authority-pro-postgres` only if it is stopped, waits
for health, refuses an existing target, dumps, restores with
`--single-transaction --exit-on-error`, compares fingerprints, writes a non-secret
JSON under `tmp/restore-drill/`, drops the target and stops the container it started.
This does not set RPO/RTO targets (DEC-006 stays open) and does not reopen X-01 by
itself.

### P4 restore drill executed — 2026-11-30

Under the owner's explicit go, `npm run restore:drill` started
`authority-pro-postgres` (it was stopped), waited for health, dumped
`authority_pro` read-only (16,223 bytes, SHA-256 `db25d382…12b8c`, 282 ms),
created `authority_pro_restore_drill`, restored it with
`--single-transaction --exit-on-error` (199 ms), compared 18 catalog entries and
the Flyway history (one V1 row, success) — all equal — then dropped the target
and stopped the container. Evidence:
`tmp/restore-drill/b9ebe6b3-5a92-4154-a3f9-591afb291757.json` (ignored, no
secret). Scope: same cluster and instance, empty V1 dataset; not an off-host
copy, PITR, rollback rehearsal, performance baseline or RPO/RTO acceptance.
RPO/RTO targets were still open under DEC-006 at that point; the X-01 revisit
trigger is met and reopening the migration decision stays an explicit owner
choice.

### DEC-006 backup and recovery targets decided — 2026-11-30

The owner decided DEC-006 as two tiers. **Lite** (dedicated single node): RPO
24 h, RTO 4 h, best-effort availability. **Standard** (hosted): RPO 15 min
subject to a WAL/PITR design, RTO 1 h, 99.5% monthly availability; effective only
once the WAL/PITR design and the hosting topology are decided. Acceptance is
conditional for both tiers: failure model, backup cadence, retention and restore
procedure recorded, then a timed off-host drill on real-volume data that lands
inside the RTO with a backup no older than the RPO. The same-cluster empty V1
drill of 2026-11-30 does not satisfy it. No backup automation, off-host copy,
PITR, retention policy or timed drill exists; DEC-006 is closed as "targets
decided", not as "objectives achieved", and no target is verified. The full
record is [ADR-0016](../adr/ADR-0016-backup-recovery-targets.md). No database,
container or deployment action was performed.

### Backup tooling scope decided and delivered — 2026-11-30

The owner scoped the first backup increment under ADR-0016: manual cadence,
AES-256-GCM archives under a passphrase typed at each run and never stored (a
synthetic demo run with no terminal may read `AUTHORITY_PRO_DEMO_PASSPHRASE`
from its process environment; the main source always prompts),
retention of the 30 newest archives, and a local test destination explicitly
acknowledged as not off-host. `tools/backup-run.mjs` (npm script `backup:run`) is
delivered with six tests: strict `create --destination <absolute-directory>`,
destination refused inside the repository, seal/open round-trip with wrong
passphrase and tamper refusal, pattern-bound archive names, and retention that
ignores foreign files. Nothing was executed: no archive was produced, no
container was started and no destination was written. The local destination does
not satisfy ADR-0016 acceptance condition 3; off-host copy, PITR and the timed
drill remain open. Execution requires an explicit owner go on the exact command.

### Backup verification mode delivered — 2026-11-30

`tools/backup-run.mjs verify` (npm script `backup:verify`) restores a sealed
archive into the disposable `authority_pro_restore_drill` database, times the
restore, checks the archive against its manifest (identity, size, SHA-256,
plaintext digest), compares the restored catalog and Flyway fingerprints with the
manifest, records the archive age against the Lite RPO and the restore duration
against the Lite RTO, then drops the target and stops a container it started. It
refuses an archive inside the repository, a missing or mismatched manifest, a
wrong passphrase and a pre-existing target. The tool suite is 93/93 with nine
backup tests. Nothing was executed: no archive exists and the local destination
remains not off-host, so acceptance stays open.

### Backup and restore runbook recorded — 2026-11-30

The [backup and restore runbook](../15-FOUNDATION-9.5/phase-8/00-BACKUP-RESTORE-RUNBOOK.md)
records ADR-0016's first acceptance prerequisite: failure model (single-node
container/volume loss, deletion or bad write, host loss with an intact off-host
archive; not PITR, site loss, key loss, tenant-selective restore), manual cadence
of at least one backup per 24 h, 30-archive retention, passphrase handling with no
escrow, the create and timed-verify procedures, failure handling and the
acceptance mapping. It records prerequisites, not proof: no archive exists, the
destination is a local test folder and no timed drill has run.

### DEC-007 CI security gates and SBOM decided and delivered — 2026-11-30

The owner bounded DEC-007 to scans and SBOM: gitleaks secret scanning,
Trivy dependency scanning blocking on fixable HIGH and CRITICAL findings, a
non-blocking license report and a CycloneDX SBOM uploaded as a 90-day artifact,
all actions pinned by commit SHA
([ADR-0017](../adr/ADR-0017-ci-security-gates.md)). The `security` job ran green
in `Foundation checks` run 46399265373 at `8160d1e` (29 s) alongside backend,
documentation and frontend. The ignore list `.github/security/trivyignore` is
empty and dated. Migration qualification (V1–V5 on a pinned PostgreSQL image)
was explicitly excluded and remains a separate increment; DEC-007 is partially
closed, not closed.

### DEC-007 disposable migration qualification delivered — 2026-11-30

Increment 2 adds the `migrations` job: an empty PostgreSQL 16.15 service pinned
by digest, an ephemeral owner password generated per run, roles for owner,
runtime and provisioner, and `CiMigrationQualification` applying V1–V5 with
Flyway, validating checksums, proving a second run is a no-op and asserting
forced row security on the five designed tables. Run 46406852281 at `a25c42a`
is green (migrations 45 s) with the other four jobs. The main database was not
contacted and stays at V1 under ADR-0015; DEC-007 is closed at its CI scope,
with upgrade-from-existing-data and rollback rehearsal unproven.

### Off-site drill preparation authorized — 2026-11-30

The owner deferred the off-site destination and authorized preparation only,
with a synthetic disposable volume marked DÉMO for the first timed drill. The
[off-site drill plan](../15-FOUNDATION-9.5/phase-8/01-OFFSITE-DRILL-PLAN.md)
records the destination contract, stop conditions, command templates, timing
record and acceptance mapping. Nothing was executed: no destination, archive,
synthetic volume or container action exists, and a DÉMO volume is not real
operational data, so ADR-0016 condition 3 remains open.




### Guarded demo backup source added — 2026-11-30

The backup tool exposes one additional source, `--source demo`, restricted to the
disposable `authority_pro_l07_ui_test` database designated by ADR-0015. Demo
archives use a separate name series (`authority_pro-demo-v7-...`) and retention,
and their manifest records `sourceKind: synthetic-demo` with
`acceptanceEvidence: false`; validation refuses a demo manifest as main
acceptance evidence, and creation refuses with `DEMO_SOURCE_NOT_PROVISIONED`
while the database is absent. Eleven tool tests cover the source, naming,
retention separation and manifest refusals. Nothing was executed, no demo
database exists and no archive was produced; the main database was not
contacted.

### Guarded operator password reset approved — 2026-12-03

The owner extended the G2b lifecycle with a guarded operator password reset
([ADR-0020](../adr/ADR-0020-guarded-password-reset.md)). No email flow and no
HTTP route were authorized: the new `reset-local` packaged mode reads the
operator password, the target's normalized login and the new password twice as
four bounded stdin lines, locks the credential row, rewrites the BCrypt hash,
bumps the authorization revision, purges every stored session of the account and
appends one `schema_version 2` `identity.password.reset` record inside the same
transaction. V8 grants the provisioner only column-level `SELECT (user_id)` and
`UPDATE (password_hash, scheme, changed_at)`; a stored hash remains unreadable.
The guarded `tools/password-reset.mjs` only accepts the disposable
`authority_pro_l07_ui_test` database, accepts no password flag, requires
`AUTHORITY_PRO_PASSWORD_RESET=execute` and writes non-secret evidence. The main
database stays at V1 under ADR-0015; self-service reset, MFA recovery and an
administrative HTTP surface remain open T11 items.

### Guarded operator global session revocation approved — 2026-12-03

The owner extended the G2b lifecycle with a guarded operator global session
revocation ([ADR-0021](../adr/ADR-0021-guarded-session-revocation.md)). No
administrative HTTP route was authorized: the new `revoke-sessions-local`
packaged mode reads the operator password and the target's normalized login as
two bounded stdin lines, resolves exactly one account through the provisioning
guard, deletes every stored session of that account and appends one
`schema_version 2` `identity.sessions.revoked_all` control-plane record inside the
same transaction. Status, credential and authorization revision are unchanged, so
the command only forces re-authentication. No migration is needed: V7 already
grants the provisioner `SELECT (principal_name)` and `DELETE` on the Spring
Session tables. The guarded `tools/operator-sessions.mjs` only accepts the
disposable `authority_pro_l07_ui_test` database, requires
`AUTHORITY_PRO_SESSIONS_REVOKE=execute` and writes non-secret evidence. The main
database stays at V1 under ADR-0015; tenant self-service bulk revocation, MFA and
an administrative HTTP surface remain open T11 items.

### Maintenance tenant enumeration for audit retention — 2026-12-03

While preparing the first execution of the guarded retention tool, the owner
tranche found that it could not enumerate tenants at all: `authority_pro_migrator`
held no `USAGE` on schema `tenancy`, and unscoped table counts ran without the
owner role. The owner approved the minimal maintenance grant recorded in
[ADR-0022](../adr/ADR-0022-maintenance-tenant-enumeration.md): V9 grants
`USAGE` on `tenancy`, `SELECT (tenant_id)` only on `tenancy.tenants`, and one
permissive `SELECT` policy named `maintenance_tenant_enumeration` for the
migrator. The tenant label remains unreadable, no audit grant is added, and every
count or purge still runs as `authority_pro_owner`; `audit.tenant_records` keeps
its forced tenant context. Activated runs now append one
`audit.retention.executed` control-plane record with exactly `policyRevision`,
`windowStart`, `windowEnd` and `removedCount`. The tool was then executed on the
disposable `authority_pro_l07_ui_test` database: a dry run enumerated one tenant
and observed 1/1/1 eligible rows, an activated run deleted 1/1/1 while preserving
newer rows, a repeat observed 0/0/0, and the evidence record was verified. The
main database is still refused and retention stays disabled without
`AUTHORITY_PRO_AUDIT_RETENTION=execute`; orphan-tenant rows remain unreachable.

### Orphan-tenant audit retention — 2026-12-03

ADR-0022 left rows whose tenant no longer exists invisible to the per-tenant
loop and assumed the state unreachable. Seeding two such rows on the disposable
database proved the opposite: they survived every run. The owner approved
[ADR-0023](../adr/ADR-0023-audit-orphan-tenant-enumeration.md): V10 grants
`authority_pro_migrator` `USAGE` on schema `audit`, `SELECT (tenant_id)` only on
`audit.tenant_records`, and one permissive `SELECT` policy named
`maintenance_audit_tenant_enumeration`; no data column is readable. The tool now
walks the union of tenancy and audit tenant identifiers under the owner role,
reports `orphans`, and purges orphan rows inside the same 90-day window. Verified
on `authority_pro_l07_ui_test`: dry run `tenants=3 orphans=2 observed=2/0/0`,
activated run deleted `2/0/0` (record `6d7271de-f76c-45f5-9614-3a50419e3eb9`,
`removedCount: 2`), the recent orphan row was preserved and repeats observed
and deleted `0/0/0`. Activation on a main database, metadata redaction and
tamper evidence remain open under R-008.

### Performance guidance arbitration — 2026-12-22

Owner instruction: "suite logique , et pour les contrediction prends la
meilleur decision pour la performance du projet". The delegated arbitration is
recorded in `docs/15-FOUNDATION-9.5/phase-10/01-PERFORMANCE-DECISIONS.md`
(APPROVED, documentation only). For Authority Pro it rejects stateless JWT
sessions, `HttpOnly` CSRF cookies, asynchronous or batched audit, audit
partitioning now, dynamic classloaders, lazy initialization with synthetic
warm-up calls, and PgBouncer for the current single-container topology. It
keeps synchronous atomic audit, cookie/JDBC sessions with CSRF, the 30-minute
idle session policy, transaction-local tenant context, existing tenant-leading
indexes, the 2-connection runtime pool and the 5 s and 3 s SQL timeouts. It
defers a dedicated session pool, virtual threads, Caffeine or Redis caches,
deployment JVM, packaging and proxy tuning, and heavy-screen Angular features
until measured under an approved load protocol. No code, configuration,
dependency, schema, migration, manifest, container, database or deployment
action is authorized; the Authority Control Center is a separate repository and
out of scope.

### ADR-0006 durable publication mechanism deferred — 2026-12-22

Owner decision: option C (defer) of the prepared decision dossier
`docs/03-CORE/OUTBOX-DECISION-DOSSIER.md` §4.2. ADR-0006 stays PROPOSED, no
mechanism is selected (neither the Spring Modulith registry nor an explicit
outbox), no spike is authorized or executed, and no durable schema,
dependency, worker, scheduler, service identity or code is added. Level D is
not opened: the blueprint §23 entry conditions ("C approved; ADR-0006 durable
mechanism selected") and ADR-0031 §10 (Levels A–C approved) remain unmet, and
Level A stays open. The main database stays at V1; the recorded Level C exit
and its named limits are unchanged. Documentation only: no test count changes.
Re-examination is required before any durable publication work; a future
option A would need a separate explicit owner go naming the spike tranche, its
scope and its inputs.

### U-04 audit retention activation dossier prepared — 2026-12-23

Documentation only, no decision: `docs/15-FOUNDATION-9.5/phase-3/05-U04-AUDIT-RETENTION-ACTIVATION-DOSSIER.md`
restates the dated retention evidence and the three open points (scheduling,
broader activation, evidence retention) and records four options with a
proposed recommendation only (option A keep the bounded state now; option B
record a manual cadence as the smallest documentation-only step; option C
scheduled automation would need its own ADR, service identity and worker and
conflicts with the current no-scheduler deferrals; option D main-database scope
is blocked upstream by ADR-0015 while the main database stays at V1). The
90-day window (ADR-0018), the guarded disabled tool, the refusal rules and the
main-database level are unchanged; no code, schema, migration, scheduler,
container, database or retention action occurred.

### U-04 audit retention — option A recorded (keep the bounded state) — 2026-12-23

Owner-delegated decision following the dossier prepared the same day: option
A (keep the bounded state) is recorded. The 90-day window of ADR-0018, the
guarded one-shot tool delivered disabled, the activation variable, the target
allowlist (the four disposable qualification databases and the marked
copy-rehearsal database only) and the refusal of the main database stay
unchanged. No scheduler, worker, service identity or new automatic execution
is built; no target is added; the evidence destination stays the in-database
`audit.retention.executed` record plus the local gitignored file until a
real-volume or off-host posture is decided. Scheduling, broader activation
and main-database scope stay deferred and are revisited at the X-01 reopening
or at the first deployment decision; any future option B, C or D — including
any activation on a non-disposable target — requires a separate explicit owner
go naming the option, its scope and its inputs, with the dossier section 5
demonstrations and, for option D, the ADR-0015 revisit and its five
preconditions. Documentation only: no code, schema, migration, scheduler,
container, database, backup or retention action; ADR-0018, ADR-0022,
ADR-0023, ADR-0024 and ADR-0015 are unchanged.

### X-01 revisit update — 2026-12-23 (documentation only, no reopening requested)

Dated restatement following ADR-0015 and its revisit brief §7: the five
preconditions remain restore drill of the current database into an isolated
instance; Flyway `validate` plus a checksum audit of the migration chain;
migration on a copy followed by the full security suite; rollback plan
reviewed and timed; owner-signed approval referencing the Phase 2 database
map. Their dated state on 2026-12-23: precondition 1 has same-cluster and
same-host restore evidence (2026-11-30 drill, 2026-12-07 sealed main V1 archive
and off-site copy restores) with the host-loss machine-B drill deferred under
D1 option B; precondition 2 has disposable-database evidence only and was
never run against the main database; precondition 3 has local evidence on the
empty V1-skeleton copy only (G1–G3, 2026-12-16); precondition 4 is unmet
(documentation plan version 1 only); precondition 5 is absent for any main
migration. No reopening is requested or implied: ADR-0015 option B stays in
force, the main database stays at V1 and the `MAIN_DATABASE_NOT_QUALIFIED`
guard stays. Documentation only: no code, schema, migration, container,
database, backup, restore or drop action; ADR-0015 is unchanged.

### Level D entry decision brief prepared — 2026-12-24

Documentation only, no decision: `docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md`
restates the blueprint §23 Level D entry conditions ("C approved; ADR-0006
durable mechanism selected"), the dated state of Levels A–C (bounded Level C
exit with ten named limits, ADR-0031 boundary and §10/§11, ADR-0006 PROPOSED
and deferred, Level A open), the gaps and three options with a recommendation
only (option A: record the bounded Level C exit as sufficient for the entry
condition and authorize the bounded ADR-0006 spike tranche of
`docs/03-CORE/OUTBOX-DECISION-DOSSIER.md` §5; option B: design-first opening,
no spike, no code; option C: keep the 2026-12-22 deferral). Level D stays NOT
STARTED and not opened, ADR-0006 stays PROPOSED, no mechanism is selected, no
spike is authorized and no Level D design, code, dependency, schema,
migration, container or database action exists; the main database stays at V1.

### Level A (Foundation socle) closed at bounded-closure level — 2026-12-24

Owner instruction: "option a , et fait le necessaire pour cloturer le socle".
Documentation only, no execution: Level A ("Protect and qualify the
Foundation") is recorded as closed at bounded-closure level on the basis of
the bounded closure record approved 2026-12-17 and the D1–D5 decisions of
2026-12-16 (`docs/15-FOUNDATION-9.5/CLOSURE-DECISION-BRIEF.md` §5, §6.1
item 30), with the §6 named limits unchanged: D1 option B (H09 formally
re-scoped and deferred; required before any production opening; the machine-B
drill runner kit stays unexecuted), D2 option A (real-volume acceptance
protocol and thresholds recorded; acceptance withheld until a real-volume
archive exists), D3 option A (Lite only under the Foundation; Standard
approved policy inactive until a WAL/PITR design and a hosting decision),
D4 option A (ADR-0015 option B kept: main database stays at V1, copy-rehearsal
package before any reopening; X-01 revisit of 2026-12-23 requested no
reopening), D5 option A (bounded closure with L08 bounded acceptance, H08
qualification-only, R-020, R-019, R-025, R-008, X-02, U-08, no production
deployment, main-database migration, scheduler or production signing key). The
declaration authorizes no H09 execution, backup, restore, drill, migration,
drop, rollback, scheduler, key ceremony, deployment, code, dependency,
schema, container, database or CI action, closes no risk and claims no
operational readiness or acceptance; the open risks and the adapted plan
remain the tracking documents. Recorded in `CLOSURE-DECISION-BRIEF.md`,
`README.md`, `docs/README.md`, the blueprint §23, the capability and ownership
matrices, `docs/15-FOUNDATION-9.5/CURRENT-STATE.md` and
`docs/15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md`.

### Level D entry — option A recorded (bounded Level C exit accepted as "C approved"; bounded ADR-0006 spike authorized) — 2026-12-24

Owner instruction: "option a , et fait le necessaire pour cloturer le socle".
Documentation only, no spike executed: option A of
`docs/19-LEVEL-D-EXECUTION/00-LEVEL-D-ENTRY-DECISION-BRIEF.md` §4 is
recorded. (1) The bounded Level C exit of 2026-12-22 is accepted as
"C approved" for the blueprint §23 entry condition, with its ten named limits
unchanged; with Level B at its design-level exit of 2026-12-17 and Level A
closed the same day at bounded-closure level, ADR-0031 §10 ("Level D starts
only after Levels A–C are approved") is satisfied at the recorded
bounded/design levels only. (2) The bounded ADR-0006 spike tranche of
`docs/03-CORE/OUTBOX-DECISION-DOSSIER.md` §5 is authorized as one isolated
execution lot with inputs named in the brief §4 — test-scoped spike code only
(`com.authoritypro.spike` under `backend/src/test/java/`, spike-only
migrations numbered after V10 under `backend/src/test/resources/db/spike/`,
never `backend/src/main`; five roots, single edge, permissions, audit,
tenancy, RLS and manifest `0.1.0` untouched); option 1 may add
`spring-modulith-events-jdbc` in test scope only (version-managed by
`${spring-modulith.version}`, 2.1.3) with the packaged-artifact
forbidden-library guard unchanged, option 2 adds no framework dependency; one
disposable database `authority_pro_ld_spike` on the dedicated container, never
the main database (which stays at V1 under the `MAIN_DATABASE_NOT_QUALIFIED`
guard); spike-only parameters (8 attempts, 1-second initial delay, 5-minute
delay cap, lease tied to the handler deadline, retention window recorded at
execution); the technical tenant-settings-change scenario only, at least two
workers and two independent consumers, the production-equivalent runtime role,
the twelve evidence rows of dossier §5, exact versions recorded at execution
(Spring Boot 4.1.4, Spring Modulith 2.1.3, PostgreSQL 16.16); one bounded
lot, nothing kept in production paths by default and retained test-only
evidence listed in the spike evidence record. (3) ADR-0006 stays PROPOSED, no
mechanism is selected (selection only through a separate ADR-0006 decision
record taken from dated spike results), Level D status becomes "OPEN —
ADR-0006 spike authorized", the exit evidence stays NOT MET, and every later
Level D increment (ADR-0006 selection, runtime durable publication and inbox,
scheduler primitive, COMMANDER workflow model and orchestration, simulation,
monitoring, recovery, idempotency) requires its own explicit owner go. The
2026-12-22 option C deferral is superseded in that one respect only. Recorded
in the entry decision brief, ADR-0006, ADR-0031 §10/§11, the outbox dossier
header and §4.3, the outbox contract §2, the blueprint §23 row and narrative,
the capability and ownership matrices, `README.md`, `docs/README.md`,
`docs/15-FOUNDATION-9.5/CURRENT-STATE.md` and
`docs/15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md`; no code,
dependency, schema, migration, container, database, key, secret, ceremony or
CI change; no spike execution in this record.

### ADR-0006 spike executed (test-scoped evidence only, no mechanism selected) — 2026-12-24

Owner instruction: "go pour le spike ADR-0006 dans le cadre fixé : base jetable
authority_pro_ld_spike, code test-scope uniquement, puis record de preuve
daté". The bounded ADR-0006 spike tranche authorized on 2026-12-24 was
executed as one isolated run (`f89ac7af-7edf-4f48-892b-7214af01c209`, marker
`ld-spike-f89ac7af-7edf-4f48-892b-7214af01c209`, 2026-12-24T09:14:37.588Z) on
the disposable database `authority_pro_ld_spike`, created and dropped by the
guarded tool `npm run spike:adr0006`; the main database was never opened and
its fingerprint was verified unchanged at V1, other database identities and
the protected containers were verified unchanged. Recorded versions:
PostgreSQL 16.16, Spring Boot 4.1.4, Spring Modulith 2.1.3, Spring JDBC
7.0.12, Flyway 12.4.0, Java 21.0.13+9-LTS; spike-only parameters: 8 attempts,
1-second initial delay, 5-minute delay cap, 30-second lease, publication
retention 1 h, inbox retention 24 h, replay window 1 h, replay budget
`MAX_ATTEMPTS × (replay_count + 1)`. Results against the twelve evidence rows
of `docs/03-CORE/OUTBOX-DECISION-DOSSIER.md` §5: option 1 (Spring Modulith
2.1.3 JDBC event registry with a spike-only `tenant_id`/RLS adapter) PASS rows
1–5, 11, 12 and FAIL rows 6–10 (stock `event_publication` has no `tenant_id`,
RLS or scheduler metadata; no claim, lease, token or fencing; no backoff,
attempt cap, parked state or audited replay; no aggregate identity or
sequence; no `PARKED` state, inbox-retention guard or replay audit); option 2
(spike-owned explicit outbox) PASS all 12 rows. Evidence record:
`docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`, which lists
the retained test-only evidence (`com.authoritypro.spike` test classes,
spike-only migrations V11–V12 under `backend/src/test/resources/db/spike/`,
`tools/adr0006-spike.mjs` and its seven tool tests, one test-scope dependency
`spring-modulith-events-jdbc` 2.1.3, one script and tool-test entry in
`package.json`). ADR-0006 stays PROPOSED and no mechanism is selected; the
spike is evidence only and is not acceptance; Level D stays OPEN at entry gate
only ("OPEN — ADR-0006 spike authorized") with exit evidence NOT MET; every
later Level D increment requires its own explicit owner go. Backend counts
unchanged (405 unit/architecture/contract tests and 8 packaged integration
tests); local tool suite 413/413; local documentation validation 0 errors
(129 documents, 1691 links, 12 diagrams). No production code, migration,
manifest, container, secret or CI workflow change.

### ADR-0006 option 2 selected and production-readiness programme authorized (H09 excluded) — 2026-12-24

Owner instruction: "fait tt apart le H09 pour passer a la production
proproment". Owner answers recorded through the production-programme framing
questions: ADR-0006 mechanism "Option 2 — outbox explicite (Recommended)";
production parameters "Valeurs du spike (Recommended)"; deployment extent
"Préparer sans déployer (Recommended)"; real-volume acceptance and
Standard/PITR "Standard/PITR maintenant, volumes réels reportés
(Recommended)". (1) ADR-0006 is ACCEPTED with **option 2 — explicit
transactional outbox with a polling dispatcher**, owned by Runtime, as the
single durable internal event publication mechanism; option 1 (Spring
Modulith 2.1.3 JDBC event publication registry) is rejected on the spike
evidence (option 1 PASS rows 1–5, 11, 12 / FAIL rows 6–10; option 2 PASS all
12 rows; run `f89ac7af-7edf-4f48-892b-7214af01c209`, evidence record
`docs/19-LEVEL-D-EXECUTION/01-ADR-0006-SPIKE-EVIDENCE-RECORD.md`, which stays
test-scoped evidence only and not acceptance); no framework registry runs on
a production event path; the consumer inbox remains a deduplication receipt.
(2) The outbox/inbox contract §9 owner gates are decided with production
parameters equal to the spike values: 8 attempts, 1 s initial delay, 5 min
delay cap, bounded exponential backoff with jitter, 30 s lease tied to the
handler deadline with token fencing, publication retention 1 h, inbox
retention 24 h, replay window 1 h, replay budget
`MAX_ATTEMPTS × (replay_count + 1)`, explicit allowlisted consumers with
independent completion state and current permissions, ordering per tenant /
aggregate type and id / consumer, deterministic-error parking, exhausted
parking, audited replay retaining identity and attempt history, retention
sweep deleting only completed deliveries and orphans, inverted-window
retention guards, upgrade/restore preserving IDs and recovery state;
framework versions unchanged (PostgreSQL 16.16, Spring Boot 4.1.4, Spring
JDBC 7.0.12, Flyway 12.4.0, Java 21.0.13+9-LTS, Spring Modulith API 2.1.3 as
architecture only, no new framework dependency); worker technology and worker
identity stay open until increment P2. (3) The production-readiness programme
is authorized in bounded increments, each with its own dated execution record,
local verification, commit, push and confirmed remote CI: P1 durable
publication runtime (production schema migration V11+ on disposable databases
only, forced RLS, producer/consumer transaction protocol, dispatcher,
lease/fencing, retry/park/audited replay/retention, production-code tests and
guarded disposable qualification); P2 scheduler primitive, worker identity,
command idempotency and observability; P3 COMMANDER and workflow runtime
(remaining Level D ADRs); P4 production hardening — prepare without deploying
(production profile, TLS/reverse proxy, secrets, backup operation, deployment
gates/runbooks, Standard/PITR design and disposable-database validation of WAL
archiving and point-in-time recovery); P5 Level D exit evidence, final review
and release record. (4) H09 stays excluded and deferred (D1 unchanged; no
off-site host-loss drill, no production signing key); no deployment,
installation or production activation is authorized or performed; the main
database `authority_pro` stays at V1 under ADR-0015 and the
`MAIN_DATABASE_NOT_QUALIFIED` guard; real-volume acceptance stays withheld
until a real archive exists (D2 unchanged); the Standard tier RPO/RTO stays
conditional under ADR-0016; five roots, single edge, permissions, audit,
tenancy, RLS rules and manifest `0.1.0` unchanged; Level D exit evidence
stays NOT MET; Levels A–C named limits unchanged. Recorded in the dated
decision record `docs/19-LEVEL-D-EXECUTION/02-ADR-0006-DECISION-RECORD.md`,
ADR-0006 (ACCEPTED, option 2), ADR-0031 §11, the outbox dossier header,
outcome and §4.3, the outbox/inbox contract header, §2 and §9, the Level D
entry decision brief header, §5 and §7, the spike evidence record, the
blueprint §23 row/narrative and product rows 14, the capability and ownership
matrices, `README.md`, `docs/README.md`,
`docs/15-FOUNDATION-9.5/CURRENT-STATE.md` and
`docs/15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md`. Documentation
only: no code, dependency, schema, migration, container, database, key,
secret, deployment or CI workflow change; backend counts unchanged (405
unit/architecture/contract tests and 8 packaged integration tests); local
tool suite 413/413; local documentation validation 0 errors (129 documents,
1691 links, 12 diagrams). Remote verification: Foundation run 51581151348 at
`4befe6a` passed all five jobs on 2026-12-24 (confirmed with `gh run watch
--exit-status`).


### Level D bounded exit recorded and P4 production hardening prepared (not deployed) — 2026-12-24

Under the same owner instruction and programme authorization, the remaining
production-readiness increments were recorded. P4 prepares production
deployment without deploying: template-only nginx TLS/reverse-proxy, hardened
systemd service/environment and prepared base-backup units, PostgreSQL 16.16
PITR configuration, loopback-only `scram-sha-256` `pg_hba` and role bootstrap,
fail-closed no-overwrite WAL push/fetch and base-backup scripts and archive
health SQL, with the secret contract and deployment gates G1–G8 in the
production hardening runbook; the Standard/PITR design was validated only on
disposable network-isolated PostgreSQL 16.16 containers (`PITR_VALIDATION_OK`
with base backup manifest, inclusive LSN/time restores to markers `A,B` only,
and missing/corrupt WAL blocked promotion). P5 records the Level D exit
evidence, final audit and release record in
`docs/19-LEVEL-D-EXECUTION/04-LEVEL-D-EXIT-EVIDENCE-AND-RELEASE-RECORD.md`:
Level D is exited at bounded-implementation level for P1–P5, with the release
record explicitly bounded, not deployed and not published as a production
artifact. No production deployment, installation, activation, production
TLS/nginx/systemd/PostgreSQL or monitoring operation, secret generation,
real-volume acceptance, RTO/RPO proof or main-database migration exists; the
main database `authority_pro` stays at V1 and was never opened; ADR-0015
option B and its launcher refusal stay in force; H09 remains excluded and
deferred; five roots, single edge, permissions, audit, tenancy, RLS and
manifest `0.1.0` remain unchanged; Level E is not started or opened. Recorded
in the decision record §11–§12, the production hardening runbook, the exit
evidence and release record, `docs/README.md`, `README.md`, the blueprint §23
row and narrative, the capability and ownership matrices, the product
objectives, `CURRENT-STATE.md` and `IMPLEMENTATION-EVIDENCE-MATRIX.md`. No
backend/frontend source or dependency changed; root tool suite 428/428; local
documentation validation 0 errors; remote final CI evidence and P4 rerun are
recorded in the exit record after push.
