# Module Runtime

**Document status: Bounded L02 discovery/boundary design APPROVED; other contracts PROPOSED; owner decision D-04 recorded 2026-12-31 for the bounded FND-13 read-only availability projection (§12).**\
**Capability status: L02 five-root structure with one approved `access -> audit::attempt-admission` edge IMPLEMENTED / TESTED; L06 protected compiled inventory IMPLEMENTED / TESTED against an isolated V5 database on 2026-11-24; lifecycle remains NOT IMPLEMENTED; bounded FND-13 read-only availability projection IMPLEMENTED / TESTED locally at E1 and remotely qualified at E3 (Foundation run `52941533104` at `bbcdf04`).** See [L06 evidence](../PACK-INVENTORY.md#l06-protected-inventory-evidence--2026-11-24) and [execution evidence](../PACK-INVENTORY.md#l02-execution-evidence--2026-11-18).\
**Governance: N0. Proposed owner: runtime maintainer; approval authority: project owner.**

## 1. Purpose, source and scope

Define enforceable PBC boundaries and a deliberately small manifest for the Authority Pro foundation. Locked principles come from [MASTER-BLUEPRINT](../MASTER-BLUEPRINT.md), sections 2, 5, 6.1, 10, 24–27 and 29–30. The bounded L02 root/discovery and boundary-tool design is approved under [ADR-0002](../adr/ADR-0002-modular-monolith.md#l02-boundary-approval--2026-11-18) and has passed skeleton verification only. The L06 frozen manifest and read-only inventory subset was subsequently approved on 2026-11-24 (§8); broader lifecycle and registry evolution remain proposed under the [Core status convention](THUNDER-CORE.md).

Scope: trusted first-party platform modules compiled into a single Spring Boot application; static contract discovery, dependency verification, immutable inventory, and a foundation JSON manifest contract.

Non-scope: business modules, runtime JAR loading, remote packages, scripts, marketplace, a universal future manifest, dynamic Angular components, a classloader sandbox, automatic migrations from manifests, or live install/uninstall. The schema version identifies a **Phase-0 documentation subset**, not a claim that a Phase-0 runtime exists. A later runnable socle must select which of these contracts it actually implements.

## 2. Module ownership and discovery

The [approved L02 application package](../adr/ADR-0002-modular-monolith.md#l02-boundary-approval--2026-11-18) is **`com.authoritypro.platform`**. Its five immediate module roots reserve the following ownership; the corresponding functional services are not implemented by declaring those roots:

| ID | Immediate root | Owns |
|---|---|---|
| `identity` | `com.authoritypro.platform.identity` | Global user and session lifecycle |
| `tenancy` | `com.authoritypro.platform.tenancy` | Tenant/company/site hierarchy, membership, scoped settings |
| `access` | `com.authoritypro.platform.access` | Permission definitions, grants, evaluation |
| `audit` | `com.authoritypro.platform.audit` | Audit append/read contracts and record persistence |
| `runtime` | `com.authoritypro.platform.runtime` | Catalogue, descriptor validation, readiness and lifecycle coordination |

Modulith 2.1.2 and ArchUnit 1.4.2 are approved and tested for L02 structural verification: discovery identifies exactly the five compiled `package-info` closed roots, the graph contains only the approved `access -> audit::attempt-admission` edge, audit publishes that single named interface, and positive/negative boundary fixtures are exercised. No other functional API export is implemented; later contracts need explicit approval. With default direct-subpackage discovery, placing the application at `com.authoritypro` would discover `platform` rather than automatically discover the five nested roots. That layout MUST NOT be assumed to work. Any deviation requires explicit discovery configuration and a test proving exactly the expected modules.

Inside each root, `domain`, `application`, `api` and `infrastructure` are layers of that module, not automatically independent modules. The domain MUST NOT depend on Spring MVC, JPA or infrastructure. An API contains named, deliberately exported interfaces, immutable DTOs and contract schemas; it does not expose JPA entities, repositories, `ApplicationContext`, security sessions, or arbitrary implementation classes.

Consumers MUST declare dependencies on **specific named API exports**, not wildcard access to an entire root or `api` package. The build must verify both Modulith dependencies and additional package/layer rules needed to enforce this. A capability declaration is metadata, not an instruction to resolve arbitrary bean names or reflectively invoke class names.

Pure tiny helpers do not automatically require their own module ID, manifest or governance board. They may be kept internal or in a narrowly tested utility library. A shared library MUST NOT own data, tenant context, authorization state, domain services or catch-all configuration. A new independently governed module requires an explicit owner and approved dependency edge.

## 3. Inputs, outputs and contract ownership

Inputs are compiled build descriptors, schema-valid manifests, explicit named-export mappings, and a release compatibility record. Outputs are a validated immutable catalogue and readiness decisions, never dynamically fetched executable code.

The runtime owns module IDs, catalogue assembly and duplicate detection. A provider owns each exported capability's request/result or event schema, version and semantics. Each data owner controls its own migrations and queries. The access module owns authorization evaluation; declaring a permission in a manifest does not grant it to anyone.

Module version, manifest schema version and capability contract version are distinct. This foundation subset accepts exact three-part release versions only. It does not implement version ranges, optional dependencies, prerelease identifiers, SDK negotiation or an automatic compatibility solver. A reviewed release record supplies the tested platform/framework combination; absence of compatibility fields in this subset MUST NOT be treated as universal compatibility.

## 4. Foundation manifest contract

[MODULE-MANIFEST.schema.json](../14-TEMPLATES/MODULE-MANIFEST.schema.json) uses JSON Schema draft 2020-12. Unknown fields are forbidden at every instance-object level. All eleven top-level fields are required:

| Field | Supported meaning |
|---|---|
| `schemaVersion` | Exact `0.1.0`, the proposed foundation dialect |
| `id` | Stable lowercase, hyphen-separated module ID |
| `version` | Exact `major.minor.patch`, without prerelease/build syntax |
| `kind` | Only `platform-module` |
| `trust` | Only `first-party`; a declaration, not a trust proof |
| `execution` | Only `compiled-first-party`; build and restart required |
| `dependencies` | Required module IDs and exact versions; empty permitted |
| `capabilities` | Explicit `provides` and `requires` lists of IDs, versions and command/query/event contract types |
| `permissions` | Permission IDs with `control-plane`, `tenant` or `company` scope; no implied grant |
| `dataOwnership` | Logical owned resources, each explicitly classified `tenant` or `control-plane`; empty means no persistence; no SQL or migration execution |
| `ui` | Static compiled navigation declarations only; empty permitted |

A provided command/query means an owned handling contract; a provided event means a published fact. A required command/query means a consumed provider API; a required event means subscription to a published fact. The runtime must link required capabilities to exactly one compatible provider in a declared dependency. Self-provided requirements and ambiguous providers are rejected in this subset. UI `routeKey` is a build-registered Angular route identifier, **not a URL, file path, HTML fragment or executable expression**. Each navigation entry names a declared permission; server-side authorization remains mandatory.

`dataOwnership.resources` is empty for a module with no persistence. Otherwise each entry declares a logical resource `name` and its `scope` (`tenant` or `control-plane`). This permits tenancy and audit to own separately classified resources without making tenant records globally readable. Duplicate resource names and ownership claims require semantic rejection even when their scopes differ. Resource-level policies and migrations still need separate complete contracts; data ownership is not a database privilege grant.

Publisher, integrity/signature metadata, resource budgets, migrations, configuration schemas, integrations, licensing, package URLs and future extension categories from source section 10 are deliberately **not supported here**. They need separately designed contracts and a versioned schema evolution. Reject them as unknown fields rather than pretending to support the full source catalogue. This narrowing requires owner approval before implementation.

### Two-stage validation

1. **Structural:** reject malformed JSON, duplicate JSON object keys, oversized manifests, unsupported dialects, extra properties, missing fields, invalid constants/types and malformed versions. The schema checks instance structure; duplicate-key rejection occurs in the parser before schema validation. Proposed parsing limits are 64 KiB per manifest and the schema's bounded arrays/strings.
2. **Semantic/build:** reject duplicate module/capability/permission IDs, self or circular dependencies, missing/exact-version-mismatched providers, undeclared API imports, duplicate resource ownership, invalid permission references, unresolved route keys, or descriptors without approved provenance. JSON Schema `uniqueItems` only catches identical array values; ID uniqueness across different values still needs semantic checks.

First-party trust MUST be established from the controlled source/build/release chain, not from the `trust` field. Schema validity does not authorize execution or imply that a module is approved.

### Fixtures

- [MODULE-MANIFEST-TEMPLATE.json](../14-TEMPLATES/MODULE-MANIFEST-TEMPLATE.json) is a **PROPOSED / NOT IMPLEMENTED** fictional `diagnostics-example` platform module. It describes a read-only `platform.diagnostics.snapshot` query at `0.1.0`, declares `platform.diagnostics.read`, owns no persistence and contributes no UI. It is a valid structural fixture, **not one of the five socle modules and not a deployable component**. A real implementation would still need a query schema, named export, authorization binding and release provenance.
- [MODULE-MANIFEST-INVALID.json](../14-TEMPLATES/MODULE-MANIFEST-INVALID.json) is also **PROPOSED / NOT IMPLEMENTED**, and intentionally fails validation for two independent reasons: missing required `id`, and `version` set to `preview` instead of a three-part release version. All other fields match the structural shape. A validator should report both where it supports collecting errors; fail-fast rejection is also valid. It must never enter the runtime catalogue.

The schema and fixtures are normative documentation artifacts owned by the runtime maintainer. They MUST NOT contain credentials, executable payloads, real customer data or permission grants. Their security/failure/observability/test/acceptance requirements are those of sections 4–8 of this document.

## 5. Lifecycle and enablement

```mermaid
stateDiagram-v2
    [*] --> Discovered: controlled build input
    Discovered --> Inspected: provenance and ownership review
    Inspected --> Validated: schema and named-export checks
    Validated --> Planned: resolve dependencies and impact
    Planned --> Approved: owner and permission review
    Approved --> Built: trusted compilation
    Built --> Deployed: controlled migration and restart
    Deployed --> Registered: runtime checks pass
    Registered --> Ready: required health checks pass
    Discovered --> Rejected: unsupported or untrusted
    Validated --> Rejected: unresolved dependency
    Deployed --> Blocked: incompatible schema or registry
    Ready --> Draining: shutdown or approved replacement
    Draining --> Stopped: bounded completion
```

Discovery/inspection/validation/planning are initially build/release activities. Dry-run means producing an impact plan: version and API changes, permission additions, affected dependents, owned data/migration impact, backup requirement, rollback feasibility, and company policies affected. It MUST have no state-changing side effects. Approval must precede deployment.

A compiled module is globally present in a deployment. **Company enablement is separate from module installation**: a company policy can make an already present optional capability unavailable, after tenant and company authorization, but cannot add code, remove tables, grant permissions, or disable mandatory identity/isolation/audit controls. Company enablement persistence and administration are deferred until approved; no fake enabled flags should stand in for them in the initial socle.

Update requires a new reviewed build and restart. Disablement must identify dependents and stop new work without discarding pending durable records. Rollback is allowed only if the previous binary remains schema/contract compatible; otherwise use the approved restore or roll-forward plan. Repair is reviewed replacement/recovery, not arbitrary runtime scripting. Uninstall is not a supported live operation. Future removal must preserve data and recovery evidence unless a separately authorized retention/deletion procedure applies.

Untrusted executable plugins, if later approved, run in a separately isolated process with narrow authenticated contracts and resource controls. A classloader is **not** a security sandbox. Declarative remote packages also need a future trust and validation model; this subset accepts neither form.

## 6. Security and failure behavior

| Failure | Required response |
|---|---|
| Required module or export missing | Fail build or startup readiness; no partial-success catalogue |
| Manifest malformed, invalid or untrusted | Reject before registration; record bounded reason and artifact digest |
| Unsupported future category/field | Reject rather than silently ignoring it |
| Dependency or contract version mismatch | Block the release; do not fetch dependencies at runtime |
| Tenant/company policy unavailable | Deny scoped capability, not enable by default |
| Migration incompatible with compiled module | Block serving; never run migrations under runtime credentials |
| Optional module unhealthy | Reject its operations, report explicit degraded availability, preserve isolation |

Named APIs must perform or require verified application authorization at every reachable entry point. The registry MUST NOT offer bypass invocation. Module isolation is an engineering boundary between trusted code, not a sandbox against a malicious first-party binary. RLS and the controls in [Identity and Access](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md) still apply to all tenant work.

## 7. Observability and tests

Publish protected inventory views containing module ID/version, descriptor digest, supported capability versions, dependency edges, lifecycle/availability reason and build revision. Do not expose filesystem paths, secrets, tenant data or stack traces to catalogue viewers. Record validation counts, startup duration and required-module failures with bounded labels; administrative transitions require [Audit](../04-PLATFORM-ENGINES/AUDIT-ENGINE.md).

Required tests include valid/invalid fixtures, unknown top-level and nested fields, unsupported `kind`/`execution`, duplicate IDs, cyclic and absent dependencies, wrong versions, permission/route linkage, duplicate ownership, oversized input, and duplicate JSON keys. Architecture tests must prove discovery of exactly the five roots and reject an import of another module's repository, JPA entity, private application service or unnamed API outside the approved `audit::attempt-admission` export. Restart/update tests must distinguish compiled presence from company enablement and prove no data loss on rejection.

## 8. Acceptance and approval gates

L02 has bounded compiled-root discovery and boundary-test evidence, not a functional registry. Later runtime acceptance requires an approved supported-subset decision, a named-export map, structural and semantic validators, and tests of the actual functional contracts. Fixture parsing or schema validation alone does not satisfy semantic validation. L02 evidence does not establish inventory, manifest processing or lifecycle capabilities.

Owner gates: root/package layout, precise dependency DAG, ownership/resources, permission catalogue, schema versioning policy and release compatibility record. Future package categories and untrusted execution require separate ADRs, not enum additions without a threat model.

### L06 approved subset — 2026-11-24

The owner approved the L06 implementation subset recorded in the
[decision register](../00-GOVERNANCE/DECISION-MANAGEMENT.md#l06-protected-inventory-decisions-approved--2026-11-24):

| Decision | Approved content |
|---|---|
| Manifest | Exactly `0.1.0` and its eleven fields; unknown fields rejected; compiled resources only; exact versions; SHA-256 digest of the compiled bytes; build revision injected at build, not a manifest field; release record separate |
| Exports and permissions | Named exports remain empty (no dependency/capability declarations); one added permission `platform.inventory.read` (control-plane scope, `TENANT_OWNER` only) plus the five existing codes; ownership map from V1–V4 |
| Inventory view | `GET /api/v1/platform/inventory` authenticated and authorized in `data-local` only; listed fields only; no paths, secrets, tenant data or stack traces; 503 fail-closed; administrative transitions audited; reads not critical-audited; authorization refusals recorded in `audit.security_attempts` |

V5, if required, applies only to a dedicated isolated test database; the main
database stays at V1 and no main migration is authorized.

#### L06 implementation evidence — 2026-11-24

The five descriptors are compiled classpath resources under `authority-pro/modules/`,
with the build revision at `authority-pro/build.properties`. They are not under
`META-INF/`: Spring Boot 4 relocates only `META-INF/services/`, `META-INF/aop.xml`
and `*.kotlin_module` into `BOOT-INF/classes/`, so an arbitrary `META-INF` path
would be packaged outside the application classpath. A strict structural and
semantic validator assembles an immutable catalogue; any defect makes it
unavailable as a whole. `access` owns the `@Order(2)` authorization chain and
records refusals in `audit.security_attempts`, while `runtime` serves
`GET /api/v1/platform/inventory`; no cross-root Java edge is introduced. V5 adds
`platform.inventory.read` and its `TENANT_OWNER` grant only. Verification:
151 unit/HTTP/architecture tests and seven packaged-JAR integration tests passed
offline, and the isolated qualifier reported 12 checks on V1→V5 while the main
database remained at V1. See [L06 evidence](../PACK-INVENTORY.md#l06-protected-inventory-evidence--2026-11-24).

## 9. Deferred workflow and automation contracts

**PROPOSED / NOT IMPLEMENTED — C17/C18, L3 only.** These constraints refine future generic execution, not the L1 manifest, five module roots or current implementation authorization. Runtime execution is a proposed responsibility; its eventual component boundaries require a separate approved dependency graph. No business process, table or demonstration module is introduced.

### Definition, instance and ownership

| Concept | Proposed contract |
|---|---|
| Definition | Stable owner/key, tenant scope, immutable published version and digest, definition dialect, allowed node types, typed input/output, required capability versions and permissions |
| Draft | Editable under an expected revision; validation and a side-effect-free preview precede an authorized publication decision tied to that exact revision/digest |
| Instance | Unique tenant-scoped identity, pinned definition version/digest, current execution revision, bounded typed variables, initiating attribution and a non-secret correlation reference |
| Human task | Instance/node identity, candidate assignment policy, current assignee, state/revision, pinned form schema and deadline policy; assignment is not an authorization grant |
| Timer or subscription | Instance/node reference, durable due time or correlation identity, delivery identity, current state and recovery policy; neither callbacks nor payloads establish tenant authority |
| Incident | Bounded failure category, affected revision, retry/reconciliation state and authorized recovery history; no raw variables or secret request bodies |

Published definitions are never edited in place. Activating a new version selects it for new starts only; suspension or retirement must explicitly distinguish admission of new instances from treatment of existing ones. Existing instances remain pinned. Migration of a running instance is a separately approved operation with a state/variable mapping, compatibility checks, reviewed impact and recovery evidence; changing its definition pointer is not a migration.

The execution component owns only its definitions and execution records. Referenced domain resources remain owned by their providing modules and are accessed only through declared commands/queries; this does not create business objects in the Core. Control-plane visibility grants no tenant access. Shared first-party definition templates, if selected later, need an explicit immutable publication/tenant-instantiation contract, not a nullable tenant exemption.

Every tenant-owned instance, task, variable, timer, subscription and incident must be protected under the restricted runtime role. Child records require tenant-safe parent references, RLS and tenant-qualified uniqueness; an instance ID alone is not permission to access its children. Correlation keys and deduplication identities include their approved tenant and contract scope. Variables have declared types, size limits, sensitivity and retention; history is not an unrestricted copy of all inputs/outputs.

### Bounded execution vocabulary

A candidate first workflow slice may evaluate start/end, a human task, a registered service command, an exclusive choice and a bounded wait/timer. This is a proposal for evaluation, not a selected DSL, full BPMN support or permission to implement it. Unsupported nodes must be rejected. Parallel/inclusive joins, subprocesses, multi-instance execution and arbitrary loops require separate semantics and tests rather than an assumption that one `current_state` field models concurrent tokens.

Conditions use an approved bounded declarative grammar over typed values; no class names, SQL, JavaScript or unrestricted Script Tasks. Automation references allowlisted capabilities and authenticated triggers. Validate missing targets, reachability, illegal transitions, cycles, fan-out and execution budgets before publication. A declared iteration limit is required wherever repetition is later supported; wall-clock, step and concurrency limits remain server-enforced.

Definition publication, start, task claim/completion, suspension, cancellation and incident recovery are distinct guarded contracts, not existing endpoints. Every request checks current tenant/company/site authority, expected resource revision and the applicable definition invariant. A UI or agent cannot force an arbitrary transition by naming a status. Any later exceptional override needs its own approved policy, reason, authorization and audit; it cannot bypass data ownership or RLS.

### Human tasks and deadlines

The proposed basic task lifecycle is `offered -> claimed -> completed`, with explicitly defined release, reassignment, cancellation and expiration paths. Candidate visibility, permission to claim and permission to complete are separate checks. Group membership and delegations are revalidated when acting, not copied into permanent authority at task creation. Reassignment requires a guarded revision change and preserves attribution.

Concurrent claim or completion attempts compare the current task/instance revision atomically; at most one conflicting transition may commit. A claimant whose membership or permission is revoked cannot complete using a stale form or cached grant. Release/reassignment and any claim expiry are explicit policies, not silent ownership theft. Task completion validates the pinned form and output contract server-side before changing state.

Deadlines distinguish a notification/escalation threshold from actual task expiration. Store an unambiguous due instant and the approved timezone/calendar policy used to derive it; define missed-timer behavior after downtime. Timer callbacks carry a retained delivery identity and expected execution state/revision. Completion-versus-expiration races have one committed outcome under the approved policy; late or repeated callbacks cannot reopen a terminal task.

Protected local transitions, task state, required critical audit and durable publication intent must commit together when that transition emits work. Human command idempotency and timer/event deduplication remain distinct contracts. Retries retain the logical operation identity, recheck current permissions and follow the retention rules in [Outbox, Inbox and Idempotency](OUTBOX-INBOX-IDEMPOTENCY.md). A timeout is an unknown outcome until resolved, not permission to execute a second transition.

### Recovery, compensation and engine authority

Persist execution progress and required timers/subscriptions before reporting durable acceptance. Recovery tests must cover restart, duplicate/out-of-order delivery, stale workers, unavailable providers, bounded retries and retained incidents. Jobs execute under explicitly approved current service authority; historical initiating-user metadata is attribution, not a permanent delegated credential. Neither an inbox nor a scheduler alone implements workflow state, human approval or compensation.

Cancellation stops new work according to the definition; it cannot promise to undo an already committed external effect. Compensation is a separately authorized, idempotent provider action with its own completion/failure record and reconciliation path, not a database rollback or generic inverse command. Interrupted or non-compensable effects remain visible for authorized resolution. Suspension/kill controls also distinguish work prevented from effects already in flight.

Before selecting an external orchestrator, document one authority for each fact: provider-owned resource state, orchestrator execution/history, and any local task index or read projection. Do not make both local instance tables and the engine independently writable authorities for the same execution state. Cross-boundary commands need durable intent, stable tenant-scoped IDs, authenticated callbacks, deduplication, versioned reconciliation and explicit unknown/pending outcomes; local SQL and a remote engine cannot be claimed to commit atomically. Read projections must expose staleness and cannot authorize transitions on their own.

Temporal, Camunda or an internal bounded executor are comparison candidates only. Evaluate Java/Spring integration, required process semantics, running-version compatibility, human tasks, isolation, data exposure, recovery, operating cost, licensing and engine exit/migration costs. An adapter does not make persisted histories, timers or definitions freely portable. No additional broker, cache, server or database is selected, and no existing PostgreSQL application may be altered for this evaluation.

Module updates must account for active instances pinned to capability/form versions. Stop new admission when required, preserve compatible providers until approved drain or migration, and expose blocked work rather than dropping it. Module removal never implicitly deletes definitions, execution history or retained data. A new definition version does not authorize new executable code or live module installation.

### Deferred acceptance

Before any workflow slice, approve the definition grammar, ownership/tenant model, assignment/deadline rules, version/migration policy, engine authority and external-effect protocol. Before automation, additionally approve trigger admission, budgets, cancellation and permitted capabilities. Agent-assisted drafts follow [agent authority contracts](../00-GOVERNANCE/SECURITY-GOVERNANCE.md#10-deferred-agent-authority-contracts); forms follow [schema-driven interfaces](../02-ARCHITECTURE/FRONTEND-ARCHITECTURE.md#deferred-schema-driven-interfaces).

The [deferred capability test matrix](../11-QUALITY-AND-TESTING/TEST-STRATEGY.md#deferred-capability-acceptance) is required evidence if these slices are selected. It uses inert technical fixtures only. None of these requirements closes L1 acceptance, selects an engine or authorizes adding fields to the current foundation manifest.

## 10. Future visual composition contracts

**PROPOSED / NOT IMPLEMENTED.** This refinement consolidates AP-ARCH-EVOL-001 and AP-MASTER-CONSTITUTION-001 under the [documentation-only authorization](../00-GOVERNANCE/DECISION-MANAGEMENT.md#visual-composition-documentation-authorization--2026-11-20), decisions O20–O25 and [coverage refinement](../PACK-INVENTORY.md#visual-composition-coverage-refinement). It does not expand current implementation scope. Section 9's workflow contracts, single-authority execution rule and provider ownership remain applicable; composition is not a second universal engine.

### Catalogue and node contracts

A future node is a typed, versioned reference to a provider-owned contract, not a Java class, arbitrary executable payload or new database table. A catalogue entry must describe:

| Contract part | Required meaning |
|---|---|
| Identity and provider | Stable node ID, owning provider/module, exact node and capability contract versions, compatible model dialect |
| Inputs and outputs | Typed schemas, named ports, direction, required/optional status and connection cardinality; no implicit coercion |
| Configuration | Bounded typed parameters, defaults, validation, sensitivity and allowed resource bindings; no secret values in definitions |
| Errors | Declared failure outcomes, retry/reconciliation semantics and unsupported-operation behavior |
| Authority | Required permissions and tenant/company/site scope; declarations never grant rights |
| Budgets | Size, time, steps, fan-out, concurrency and nesting limits enforced server-side |
| Provenance and documentation | Controlled source/build identity and integrity references, contract documentation, examples and deprecation information |
| Capabilities | Explicit provided/consumed capability identities and versions, mapped to reviewed named exports and declared dependencies |

The proposed catalogue has ten families: **Data, Trigger, Logic, Business, UI, Device, Integration, Output, AI and Governance**. These are classification labels, not ten engines, installed capabilities or new module roots. The Business family is for future separately authorized provider modules and is excluded from Core. No family authorizes arbitrary scripts, connectors, device access or AI effects.

### Parameterized composites and validation

A composite may encapsulate a versioned subgraph behind explicit typed inputs, outputs and parameters, exposing no private internals as public contracts. Nested composites pin exact child versions and preserve provider ownership, permissions and attribution. Reuse does not clone domain state or elevate authority. Encapsulation must not conceal required capabilities or resource costs from validation.

Before preview or publication, validate schemas, provider/version resolution, references, port types and cardinalities, reachability, cycles and recursive composite references. Reject unsupported cycles/recursion; any later permitted bounded repetition remains subject to section 9's separate execution semantics. Enforce nesting, expanded graph size, fan-out, time, step and concurrency budgets across the whole composition, not merely per node. Missing or incompatible providers, hidden privileged bindings and budget violations block publication rather than producing a partially valid graph.

### UAM revisions and coherent publication

The [UAM semantic model](../02-ARCHITECTURE/TARGET-ARCHITECTURE.md#future-semantic-application-model-and-clients) has its own application revision, distinct from node, module, capability contract and editor-layout versions. A publication bundle pins a coherent set of exact data-model/schema references, UI schemas/bindings, process definitions, composites and capability versions. Review must cover their joint compatibility, resource bindings, scope and migration prerequisites; independently valid fragments are insufficient.

Draft editing uses expected revisions. Preview is scoped and side-effect-free, not production execution. Approval binds the exact complete bundle digest and revision; any semantic or binding change invalidates that approval. Publication records an immutable snapshot with provenance and compatibility evidence. It must not expose a mixture of old/new component versions, mutate previously published snapshots or rewrite running instances' pins. A data-model reference neither supplies runtime DDL nor replaces the separately approved migration pipeline.

### Independent availability dimensions

| Dimension | Meaning; never an implied grant |
|---|---|
| Package present / installed | Reviewed compiled code is in the deployed build; no live installer is introduced |
| Enabled / active | Explicit scoped policy permits admission, subject to dependencies and mandatory controls |
| Licensed | Independently verified entitlement, if a future licensing contract is approved; no fabricated license state |
| Configured | Required typed values and resource bindings validate for the selected scope |
| Published | An exact approved immutable application snapshot exists; a draft is not a release |
| Executing | An actual admitted instance has observed execution state under current authority and pinned versions |

These dimensions must be reported independently with unavailable/unknown reasons, not collapsed into one green status. Present does not mean enabled, enabled does not mean licensed or configured, and published does not mean executing. Incompatible and deprecated versions need explicit compatibility/admission policies. Current authorization is checked for reads, publication and effects; publication approval is not perpetual execution authority.

All proposed node/UAM metadata belongs to future separately reviewed, versioned contracts. **The foundation manifest remains `0.1.0` with exactly its existing eleven fields and rejection of unknown fields.** No node, composite, licensing, budget, provenance, migration or UAM field is added or implicitly accepted. First-party compilation, build/restart lifecycle and the five approved module roots are unchanged.

Before implementation, approve model/catalogue ownership, dialects, budgets, compatibility rules, exact-digest publication and single-owner execution integration. The [visual-composition acceptance matrix](../11-QUALITY-AND-TESTING/TEST-STRATEGY.md#visual-composition-acceptance) is future required evidence, not a passed test or authorization to implement business fixtures.

## 11. Required catalogue refinements

**Required target coverage; detailed contracts PROPOSED / NOT IMPLEMENTED.** These refinements implement the documentary [catalogue/layer integration](../00-GOVERNANCE/DECISION-MANAGEMENT.md#catalogue-and-layer-integration-authorization--2026-11-21), not application functionality. The [individual capability map](../PACK-INVENTORY.md#required-target-catalogue--2026-11-21) retains the source names and C/VC ownership; repeated Engine/Registry/Manager labels must reuse the accountable provider rather than create competing authorities. O12–O25 still gate concrete dialects, grants and implementations.

| Contract area / accountable responsibility | Required semantics and failure behavior | Acceptance before implementation is declared complete |
|---|---|---|
| Private/shared component libraries — Developer/Distribution | Stable owner and application/organization/library scope; separate read, contribute, review and publish rights. Specify copy versus pinned reference, child dependencies, sharing revocation, admitted versus new executions, withdrawal and consumer update policy. Imported definitions copy neither approvals nor secrets, data or authority; availability is rechecked on publication and execution | Cross-tenant discovery/read denied; revoked shares and incompatible children block new use; pinned instances follow an explicit continue/suspend/reconcile policy, never silently switch revisions |
| Component factory, SDK, documentation and health — Developer/Runtime/providers | Factory means deterministic generation/instantiation from an approved versioned definition, not reflective class loading. Preserve provider identity, types, errors, documentation, capability dependencies and resource limits. Health observations include revision, observation time, bounded status/reason and explicit unknown/stale state; a catalogue entry is not proof of an executable provider | Generated inert fixture respects ownership and named exports; tampered manifests, hidden privileged bindings, stale health and missing providers are rejected or reported honestly; no runtime DDL |
| Graph diff and change preview — Model/Runtime/UI | Compare immutable source/target revisions, separating semantic edges, ports, parameters, dependencies, permissions and schema changes from layout-only movement. Compute impact on references, installed providers and active version-pinned instances; safe preview uses inert fixtures or authorized reads without effects. Semantic changes invalidate digest-bound approval | Layout-only edits cannot alter execution meaning; a changed permission or dependency appears in review; missing revision or incompatible live consumers block activation; running pins are not rewritten |
| Universal/contextual action discovery — Runtime metadata/UI and provider owners | One versioned descriptor references the real command/query, accepted context/selection schema, permission and availability predicates, confirmation/idempotency policy and registered placement. Palette, screen, SDK and AI consume the same provider contracts; discoverability, confirmation and license do not authorize invocation | Forbidden actions and hidden metadata are not disclosed; crafted selection IDs, stale scope or revoked rights are denied server-side; replay uses provider idempotency semantics rather than UI deduplication |
| Notifications, activity and audit timelines — Notification/projection owners/Audit | A notification center aggregates authorized delivery/read state. An activity timeline is a user-facing projection, distinct from durable append-only security audit, execution history and technical logs; each declares provenance, redaction, retention, pagination and staleness. Universal audit views query the Audit owner without creating a second writable ledger | Denied resources cannot leak through counts, labels or correlation; activity dismissal never edits audit; out-of-order/deduplicated projections expose consistent ordering rules and no false current-state claims |
| Event correlation and cross-module coordination — Runtime execution/providers | Correlation/causation IDs connect authorized facts, not credentials, deduplication keys or proof of global order. Preserve provider-local transactions and critical audit; when selected, durable intent joins that transaction. Cross-owner processes use reviewed contracts, durable progress and provider-owned compensation, not generic cross-module SQL or a promised distributed atomic commit | Crash/timeout leaves declared pending/unknown state; duplicate delivery cannot silently duplicate protected effects; stale workers, cancellation, failed compensation and partial completion are reconciled with audit |
| Configuration drift — Runtime/Operations and definition owners | Compare approved expected revision/profile with observed effective revision, provenance, observation time and restart-pending state. Distinguish legitimate overrides, unavailable observations and actual drift; comparison must not expose secrets or silently write corrections. A repair is a separate permissioned, reviewed, audited operation | Authorized overrides are not false drift; stale observations stay unknown; unauthorized or incompatible changes are reported, never auto-reset; sensitive values remain omitted |
| Integration variants — Integration/provider owners | Retain REST, SOAP, GraphQL, webhooks, email/SMS/messaging and external database adapters. Declare allowed endpoints/operations, credentials references, network/redirect/TLS policy, schema and payload/query/time/result budgets, current authority and retry semantics. SOAP external entities, GraphQL fan-out and database query scope need explicit limits; external database access never grants access to another module's private tables | Forged destinations, SSRF paths, unauthorized resources, excessive queries/payloads and exposed credentials fail closed; disconnects cannot trigger blind repeated effectful sends; qualify each actual provider separately |
| Contextual policies and data masking — Access/resource owners | ABAC extends reviewed RBAC with versioned allowlisted attributes and deterministic deny-on-missing/revoked context; attribute provenance and policy cache invalidation are explicit. Field authorization and approved masking/redaction happen server-side consistently across APIs, UI, exports, search, notifications, logs and AI input; masked displays never substitute for permission checks | Negative field/filter/sort/aggregate tests prevent inference through hidden values; permission/policy changes invalidate stale decisions; inaccessible values never reach browser or external model |
| Device and physical-effect recovery — Integration/Execution | Stable tenant-scoped logical job IDs, approved devices and admission budgets; distinguish queued, accepted, confirmed, failed and unknown results. Provider-side deduplication is required before claiming safe automatic replay; unavailable deduplication needs reconciliation or explicit reviewed reprint, not an exactly-once promise | Connection loss after acceptance cannot blindly resubmit an irreversible job; pending/unknown outcomes, operator decisions, cancellation limits and duplicate acknowledgments are visible and audited |

Model development, feature rollback and package rollback retain separate data/schema compatibility and recovery gates. Shared currency/unit primitives cover typed amounts, units, precision and approved conversions, not accounting, tax or valuation rules. Application Studio orchestrates existing model contracts; analytical Intelligence and common AI assistance remain distinct responsibilities even when sharing a workspace. Universal/Unified Application Model is one composition model, not a second source for registry facts or provider state.

The [catalogue/layer acceptance matrix](../11-QUALITY-AND-TESTING/TEST-STRATEGY.md#catalogue-and-layer-acceptance) links these contracts to future positive/negative tests. Existing eleven-field foundation manifests, five closed roots and execution rights are unchanged; no catalogue assertion alone proves runtime support.

## 12. Capability registry availability proposal — 2026-12-04

**PARTIAL existing catalogue; bounded FND-13 read-only availability projection implemented 2026-12-31 under D-04 (see dated records below); broader operational availability remains PROPOSED.** The registry is
not another Core module, entitlement store or documentation catalogue. Runtime
assembles immutable declarations from provider-owned contracts and projects actual
installation/lifecycle/health state; Access and provider contracts retain invocation
authority. The frozen `0.1.0` manifest stays unchanged. A separately versioned
availability projection is recommended for review rather than adding unsupported
fields or claiming live state from `REGISTERED`.

| Fact | Authority / proposed minimum |
|---|---|
| Declaration | Provider capability ID, contract version and command/query/event type; input/output schema references; module and artifact version/digest |
| Provenance | Controlled build origin, publisher/package reference and signature-verification result under a selected trust policy; current `first-party` string alone is not proof |
| Installation and lifecycle | Runtime-observed installed version, activation/draining state, supported profile and dependency resolution with source revision |
| Compatibility | Explicit tested platform/module/contract/schema tuple; current exact-version rules, no inferred range compatibility |
| Authorization | Required permission codes and scope; discovery filtered to the actor, current provider authorization repeated at invocation |
| Entitlements and configuration | Owner-controlled observed eligibility and configuration revision; neither grants permission nor installs a package |
| Health and freshness | Observation timestamp/revision, dependency health, freshness bound and explicit unavailable/degraded/unknown reason |

A proposed `availability` query accepts capability ID/version/type and the verified
actor/scope/profile, and returns the selected provider plus revision, observed-at time
and a bounded reason, not an executable class/bean name or bearer authority. Missing,
stale, ambiguous, incompatible, disabled, unconfigured, unentitled or unhealthy required
inputs cannot yield `available`. The provider must recheck relevant state and current
permissions at execution; successful discovery is never a reservation or grant.

Existing code resolves static dependency IDs, exact module/capability versions,
provider uniqueness, cycles and, since 2026-12-05, command/query/event type matching.
The five compiled manifests publish no capabilities, so no nonempty provider has been
exercised. Identity's ownership list now declares `login_throttle` (corrected 2026-12-05
and pinned by the catalogue test); no live schema-to-manifest check exists. A static graph
is not absent, but it is not install/activation or health orchestration.

Proposed acceptance uses inert providers: a valid native capability is discoverable;
unknown, type/version-mismatched, cyclic, ambiguous or missing dependencies refuse;
revocation between discovery and use denies; stale health or failed entitlement lookup
cannot enable access; tenant metadata does not leak; package digest/signature mismatch
blocks admission. UI and AI must display unavailable/unknown rather than inventing
features. Test compatible update, draining, failed activation and data-preserving
recovery only after lifecycle approval. No dynamic loader, new schema or provider is
implemented by this proposal.

**Dated owner decision — 2026-12-31 (D-04):** under the owner instruction "go"
continuing the announced Wave B order, D-04 approves the recommended options
for this single bounded lot only: a separately versioned read-only availability
projection with bounded state and reason vocabulary, an explicit freshness
bound of at most five minutes, runtime-owned projection over provider-owned
declarations and an injected observation port; manifest `0.1.0` remains frozen;
discovery never grants permission and returns no executable reference; missing,
stale, ambiguous, incompatible, disabled, unconfigured, unentitled or
unhealthy required inputs yield unavailable or unknown. Scope in: projection
version `1.0.0`; states `AVAILABLE`, `DEGRADED`, `UNAVAILABLE` and `UNKNOWN`
with bounded reasons mapped to one state each; provider-owned capability
declaration carrying provider, capability, contract version and type, schema
references, module id and version, artifact digest, supported profile and
required permissions; injected provider-owned observation facts carrying
installed version and digest, observed profile, activation, health, dependency
readiness, configuration readiness, entitlement eligibility, revision and
observed-at instant; read-only query over capability, actor, profile,
permissions and evaluation time; deterministic precedence that refuses before
or after observation; unit and architecture tests with inert declarations and
test observation sources only. Scope out (named limits): no HTTP route,
OpenAPI change, frontend or UI, no schema, migration or persisted store, no
entitlement store, no live health or schema check, no package admission or
dynamic loader, no signature verification or trust ceremony, no provider
implementation, no Spring or startup wiring, no cache, no new Maven module,
package root, Modulith root, cross-root edge, dependency, configuration key,
manifest `0.1.0` change, capability-matrix status change, activation, gate
mapping, staging or production action.

**Bounded FND-13 implementation record — 2026-12-31 (E1 local and remote E3
qualified in Foundation run `52941533104` at `bbcdf04`).**
Sixteen production types live only in the existing
`com.authoritypro.platform.runtime.domain` and
`com.authoritypro.platform.runtime.application` packages: bounded availability
state and reason vocabulary, contract type, five observed fact enums (activation,
health, dependencies, configuration and entitlement), fail-closed exception and
rules, provider-owned capability declaration, provider-owned observation,
read-only query, injected observation source port, bounded decision and pure
projection. No existing production file was modified, no reflection or Spring
annotation is used, and no startup behavior changes. Two test classes were
added: `AvailabilityProjectionTest` (9 tests) and
`AvailabilityArchitectureTest` (1 test). A valid active healthy configured
entitled provider with fresh matching observation yields `AVAILABLE` without
ever becoming executable; unknown, ambiguous, version-, type-, profile- and
observation-mismatched capabilities refuse; missing actor or required
permission refuses before calling the observation source and leaks no provider
metadata; missing, failed, stale or future observations and disabled,
draining, unhealthy, degraded, unconfigured, unentitled, unready or unknown
facts never yield `AVAILABLE`; invalid declarations, observations, queries and
freshness bounds fail closed. `npm run check:backend` passes locally with 671
unit/architecture/contract tests and 8 packaged integration tests, Spotless
check (460 Java files) and JaCoCo thresholds met. Named limits: no HTTP,
OpenAPI, frontend or UI; no schema, migration or persisted store; no
entitlement store; no live health, schema or package admission check; no
dynamic loader, signature verification, provider implementation, Spring or
startup wiring, cache, dependency, manifest or capability-matrix status
change; no activation, gate mapping, staging or production action. Remote E3:
commit `bbcdf04` pushed to `origin main`; Foundation run `52941533104` passed
all five jobs on 2026-12-31 on attempt 1 (confirmed with `gh run watch
--exit-status`; remote backend 671 unit, architecture and contract tests and 8
packaged integration tests with BUILD SUCCESS, remote documentation 0 errors
with 138 documents, 1959 links, 13 diagrams and 458/458 tooling tests, remote
frontend 174 tests across 23 files, remote security and migrations passed).

## Related contracts

- [Thunder Core](THUNDER-CORE.md)
- [Thunder Control](THUNDER-CONTROL.md)
- [Command, Query and Event Engine](COMMAND-QUERY-EVENT-ENGINE.md)
- [Configuration Engine](CONFIGURATION-ENGINE.md)
- [ADR Template](../14-TEMPLATES/ADR-TEMPLATE.md)
