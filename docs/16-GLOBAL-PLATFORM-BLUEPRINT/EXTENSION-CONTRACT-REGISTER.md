# Extension Contract Register

**Decision status:** PROPOSED. This register binds the global blueprint to the
existing contract infrastructure. It approves nothing and adds no API, schema,
field or export.

**Delivery status:** Design documentation only. The frozen module manifest
`0.1.0` is unchanged. No descriptor is runtime-loaded and no fixture is
executable.

**Binding rule:** the [Phase 2 contract catalogue](../15-FOUNDATION-9.5/phase-2/02-CONTRACT-CATALOGUE.md)
already owns thirteen universal contracts. This register maps the global
blueprint onto them. It must not create a second contract engine, a second
manifest dialect or a second descriptor validator.

## 1. Purpose

The owner asked to prepare the terrain for 52 business modules, 15 primary
builders, 6 studio views and 64 engine responsibilities without rewriting the
foundation or breaking it. The safe preparation is contract-level: name every
fact a future component must declare, state which facts the current manifest can
carry, and refuse to invent fields that cannot be validated.

## 2. Inherited contract catalogue

The following thirteen contracts already exist as design proposals in Phase 2.
This register does not redefine them; it assigns their blueprint usage.

| Contract | Phase 2 owner | Blueprint usage |
|---|---|---|
| Module Descriptor | Runtime | Module identity, version, dependencies, ownership |
| Capability Descriptor | Runtime / provider | Discoverable command, query and event declarations |
| Extension Descriptor | Runtime | Declarative additions bound to approved points |
| Command | Provider module | State-changing operation |
| Query | Provider module | Read operation |
| Event | Provider module | Versioned fact |
| Policy | Access | Authorization policy reference |
| Configuration | Runtime / scope owner | Typed scoped configuration |
| Data | Owning module | Owned resources and classification |
| Lifecycle | Runtime | State transitions and preconditions |
| Integration | Integration | Connector, protocol and reconciliation |
| Health | Runtime / Operations | Readiness and degradation signals |
| Version Compatibility | Contract owners | Exact version compatibility rules |

A future engine, builder or module is a consumer of these contracts. It is
never a parallel definition of them.

## 3. Identifier namespaces

Three namespaces exist and must not be conflated.

### 3.1 Module identity

- Pattern: `^[a-z][a-z0-9]*(?:-[a-z0-9]+)*$` (hyphenated lowercase).
- Example: `platform-module`, `identity`, `sales-orders`.
- Carried by the manifest `id` field.
- Globally unique, immutable, 1–64 characters per the frozen schema.

### 3.2 Capability identity

- Target pattern from the blueprint:
  `authority.<family>.<domain>.<component>.<capability>`.
- Segments are lowercase; dots separate namespaces; hyphens are allowed inside a
  segment.
- The manifest `capabilities.provides[].id` currently accepts contract IDs with
  lowercase dot/hyphen segments and a bounded length. Whether the full
  five-segment form fits the current length limit is
  `UNKNOWN — REQUIRES VERIFICATION` and must be tested before adoption.
- A capability ID is stable. Renaming is a new capability plus a deprecation
  window.

### 3.3 Authorization and UI references

- Permission IDs are declared in `permissions[]` with a scope of
  `control-plane`, `tenant` or `company`.
- UI contributions declare a `routeKey` symbol and an existing permission ID.
- A capability's `requiredPermissions` must reference declared permissions.
  An authorization reference that is not declared fails closed.
- Route keys and navigation labels are presentation facts; they never authorize.

### 3.4 Mapping table

| Blueprint concept | Registered namespace | Current carrier | Status |
|---|---|---|---|
| Module | Module identity | Manifest `id` | `EXISTANT` |
| Module version | Semver triple | Manifest `version` | `EXISTANT` |
| Capability | Capability identity | Manifest `capabilities.provides[]` | `EXISTANT` (command/query/event only) |
| Required capability | Capability identity | Manifest `capabilities.requires[]` | `EXISTANT` |
| Permission | Permission ID | Manifest `permissions[]` | `EXISTANT` |
| UI contribution | Route key + permission | Manifest `ui.contributions[]` | `EXISTANT` (navigation only) |
| Builder | Module identity | No carrier | `À CONCEVOIR` |
| Engine | Platform component | No carrier | `À CONCEVOIR` |
| Agent / tool | Capability identity | No carrier | `FUTUR` |
| Connector | Capability identity | No carrier | `FUTUR` |

## 4. Module descriptor profile

This is the current truth, restated for future authors. It matches
[MODULE-MANIFEST.schema.json](../14-TEMPLATES/MODULE-MANIFEST.schema.json)
version `0.1.0`.

| Field | Constraint | Blueprint relevance |
|---|---|---|
| `schemaVersion` | Exactly `0.1.0` | Frozen dialect |
| `id` | Module identity pattern, ≤ 64 | Module Registry key |
| `version` | Exact three-part version | Compatibility and lifecycle |
| `kind` | Exactly `platform-module` | No business or builder kind yet |
| `trust` | Exactly `first-party` | Third-party trust deferred |
| `execution` | Exactly `compiled-first-party` | No interpreted or remote code |
| `dependencies` | ≤ 32, unique, no self | Dependency graph |
| `capabilities` | `provides` / `requires`, unique | Capability catalogue |
| `permissions` | Unique IDs and scopes | Authorization references |
| `dataOwnership` | Unique logical resource names | Data ownership |
| `ui` | Navigation contributions only | Route registration |

Rules:

1. Unknown root or nested properties are rejected.
2. Exactly eleven root fields are allowed.
3. The descriptor is validated structurally (schema) then semantically (cycles,
   duplicate providers, undeclared UI permissions, command/query/event type
   matching).
4. Size is capped at 64 KiB.
5. A valid descriptor proves declaration, not implementation, availability,
   entitlement or authorization.
6. The schema is not edited to fit new catalogue ideas. A new dialect, if
   approved, is a new version and leaves `0.1.0` intact.

### 4.1 What the manifest cannot carry

The following facts are deliberately absent and must not be smuggled into
existing fields or custom properties:

- Fourteen-family metadata payloads.
- Builder or engine kinds.
- Third-party trust or execution.
- AI tool, agent, connector or trigger declarations.
- Commercial, licensing or metering data.
- Lifecycle history.
- Health, metrics or observability configuration.
- Policy expressions and tenant-specific grants.

Any of these needs a separately approved dialect.

## 5. Proposed catalogue record (not runtime-loaded)

The blueprint requires fourteen metadata families. They cannot live in the
module manifest. This register proposes a separate, versioned catalogue record
whose sole purpose is discovery and planning. It is **not** an installation
descriptor and **not** an authorization source.

Proposed name: `authority-catalogue-record` (version to be decided at Level B).

Envelope for every record:

| Field | Content |
|---|---|
| `catalogueVersion` | New, independent of manifest `0.1.0` |
| `id` | Capability identity namespace |
| `componentType` | One of the twenty-two canonical taxonomy types |
| `family` | One of the twelve product families |
| `owner` | Authoritative owner (see ownership matrix) |
| `status` | `EXISTANT`, `DOCUMENTÉ`, `À CONCEVOIR`, `FUTUR` or unclassified |
| `evidence` | Path, revision or run reference |
| `extensions` | Category-specific blocks below |

The fourteen families:

| Family | Registered as | Notes |
|---|---|---|
| Identity | Envelope | Unique ID, names, publisher, owner, type, family, domain, version |
| Taxonomy | Extension | Category, industry/country/tags, persona, application context |
| Functional | Extension | Purpose, use cases, pre/postconditions, limits |
| Input | Extension | Typed inputs, validation, sensitivity, schema reference |
| Output | Extension | Typed outputs, success and error semantics |
| Connectivity | Extension | Commands, queries, events, API, webhooks, protocols |
| Automation | Extension | Triggers, actions, mappings, retries, idempotency, approvals |
| AI | Extension | Semantic description, tools, review, prohibited operations, cost |
| Security | Extension | Permissions, scopes, tenant rules, audit, trust, limits |
| Dependency | Extension | Required/optional capabilities, versions, conflicts |
| UI | Extension | Navigation, screens, forms, localization, accessibility |
| Lifecycle | Extension | Draft through Archived, plus installation/entitlement/execution states |
| Commercial | Extension | License, entitlement, metering, quotas (never authorization) |
| Operational | Extension | Health, metrics, logs, recovery, backup, availability |

Rules:

1. The catalogue record describes; it does not grant.
2. A catalogue record cannot be activated by any runtime path.
3. Unknown families or fields are rejected by the catalogue validator.
4. A record may be `DOCUMENTÉ` with only qualitative content. It becomes
   `EXISTANT` only with implementation evidence.
5. Commercial metadata never replaces technical authorization.
6. AI metadata never authorizes a tool call.
7. UI metadata never authorizes a backend operation.

## 6. Capability descriptor and UCC

The blueprint defines a Universal Capability Contract. Until an approved
implementation exists, the UCC is a conceptual target. The current manifest can
represent only three capability kinds: `command`, `query` and `event`.

### 6.1 The seven capability categories

| Category | Representable today | Gate |
|---|---|---|
| Read | `query` | Yes, with permission declaration |
| Mutation | `command` | Yes, with permission and audit declaration |
| Event | `event` | Yes, with version |
| Trigger | No | Deferred; needs workflow contract |
| Condition | No | Deferred; needs bounded evaluation contract |
| Transformation | No | Deferred; needs computation contract |
| AI tool | No | Deferred; needs AI Gateway and explicit tool authorization |

The blueprint's twelve UCC targets (commands, queries, events, actions, triggers,
conditions, transformations, API operations, UI contributions, AI tools,
connectors, resources) map onto this table. "API operation" is the external HTTP
view of a command or query, not a fourth kind. "UI contribution" and "resource"
are metadata facts, not executable capability kinds.

### 6.2 The sixteen requirements

Every future executable capability declares all sixteen:

| # | Requirement | Current carrier | Missing today |
|---|---|---|---|
| 1 | Stable capability ID | `capabilities.*[].id` | (limit to verify) |
| 2 | Owner component | Owner = declaring module | Explicit field absent |
| 3 | Contract version | `capabilities.*[].version` | Present |
| 4 | Operation kind | `command` / `query` / `event` | Other kinds absent |
| 5 | Input schema | Not in manifest | Needs contract reference |
| 6 | Output schema | Not in manifest | Needs contract reference |
| 7 | Error model | RFC 9457 catalogue at HTTP level | Per-capability errors absent |
| 8 | Required permissions | Referenced by ID | Declared for UI only |
| 9 | Tenant context | Implicit platform rule | Explicit per-capability absent |
| 10 | Audit requirement | Platform rule | Per-capability classification absent |
| 11 | Idempotency | Outbox/inbox rule at infrastructure level | Per-capability absent |
| 12 | Timeout and limits | Not declared | Absent |
| 13 | Retry compatibility | Not declared | Absent |
| 14 | Compatibility policy | Exact version rule | Per-capability absent |
| 15 | Implementation binding | Compiled first-party only | No symbolic binding |
| 16 | Observability | Health and logs exist platform-wide | Per-capability absent |

A capability that omits any of the sixteen is not ready for Levels C–D. It may
remain `DOCUMENTÉ`.

### 6.3 Availability is not execution

A capability is executable only when all seven conditions hold:

1. Declared.
2. Structurally and semantically validated.
3. Registered with an exact version.
4. Backed by an implemented handler.
5. Authorized for this actor and scope.
6. Entitled for this tenant or plan.
7. Healthy and compatible right now.

Missing, stale, ambiguous, incompatible or unhealthy inputs never yield
"available" or "executable". Discovery is not authorization.

## 7. Extension descriptor

An extension is a declarative addition bound to an approved extension point.
The extension point exists only where the owning component declares it.

| Aspect | Current decision | Status |
|---|---|---|
| Declarative data-only extension | Candidate | `À CONCEVOIR` |
| Bound to an approved extension point | Required | PROPOSED |
| Permission references | Declared, fail closed | PROPOSED |
| Executable third-party code | Not allowed | Deferred ([ADR-0008](../adr/ADR-0008-plugin-runtime.md)) |
| Script or DSL execution | Not allowed | Deferred ([ADR-0009](../adr/ADR-0009-script-engine.md)) |
| Remote code reference | Forbidden | Rule |
| Undeclared executable payload | Rejected | Rule |

An extension cannot add a capability kind the host does not support, cannot
widen its permissions, cannot change another module's data ownership and cannot
bypass compatibility checks.

## 8. Registry read model

One physical read model assembled by Runtime, with logical views. Each view has
one writer or provider-owned source.

| View | Source of truth | Read by |
|---|---|---|
| Module view | Validated manifests and lifecycle records | UI inventory, operators |
| Capability view | Provider declarations | UI, COMMANDER, AI tools |
| Contract view | Contract owners' exact versions | Providers, consumers |
| Policy view | Access-owned policy references | Consumers of decisions |
| Connector view | Integration-owned definitions | COMMANDER, UI |
| UI view | Approved UI contributions | UI route registry |
| Tool view | Provider-backed tool declarations | AI Gateway |

Rules:

1. No view stores business payloads, secrets or tenant data.
2. No view writes facts owned by another view.
3. A read model is assembled, not authored by hand.
4. An entry is never a permission, entitlement, installation or execution grant.
5. Duplicate declarations fail closed; the read model does not pick a winner
   silently.

### 8.1 Proposed failure vocabulary

Draft codes for a future availability query. None exists in code today.

| Code | Meaning |
|---|---|
| `CAPABILITY_UNKNOWN` | No declaration for the ID |
| `CAPABILITY_STALE` | Declaration exists but its evidence or version is stale |
| `CAPABILITY_AMBIGUOUS` | More than one provider declares the same ID |
| `CONTRACT_INCOMPATIBLE` | Required and provided versions are not compatible |
| `DEPENDENCY_UNSATISFIED` | A required capability or version is missing |
| `OWNERSHIP_CONFLICT` | Two owners claim the same fact |
| `PERMISSION_UNDECLARED` | A required permission is not declared |
| `IMPLEMENTATION_ABSENT` | Declared but no implemented handler |
| `COMPONENT_UNHEALTHY` | Health or readiness failed |
| `TENANT_CONTEXT_MISSING` | No valid tenant scope for a tenant capability |
| `ENTITLEMENT_MISSING` | Not included in the tenant plan |

Every code must be distinguishable from "authorized but not entitled" and from
"entitled but not authorized".

## 9. Lifecycle and dependency contracts

### 9.1 Lifecycle

The lifecycle contract owns transitions and preconditions. The nine metadata
states (Draft, Validated, Approved, Available, Enabled, Disabled, Deprecated,
Retired, Archived) are distinct from installation, entitlement and execution
states. A transition requires its precondition and produces an auditable record
where the fact is security-relevant.

### 9.2 Dependency

| Rule | Consequence |
|---|---|
| Exact versions only | Floating ranges rejected |
| No cycles | Activation blocked |
| No self-dependency | Validation error |
| Unique provider per capability | Duplicate blocked |
| Direction one-way | Reverse edge rejected |
| Optional dependencies declared | Missing optional degrades, not fails silently |
| Incompatibility declared | Explicit conflict |
| No cross-module table access | Data only through contracts |

## 10. Permission and entitlement references

| Reference | Source | Consumer | Failure |
|---|---|---|---|
| Capability required permission | Provider declaration | Access | Fail closed |
| UI contribution permission | Manifest `ui` | UI route guard | Hidden, never authorized |
| Policy reference | Access | Decision engine | Deny |
| Entitlement reference | Future Licensing | Runtime availability | Not enabled |
| Feature flag | Runtime/configuration | Exposure only | Hidden, never authorized |

None of these can be satisfied by another. A capability can be declared,
installed, entitled, enabled and visible, and still be denied by Access.

## 11. Conformance tests to write before Level C

These are test designs, not written tests. They belong to the future contract
work, not to this documentation task.

1. Reject unknown manifest root and nested properties.
2. Reject a dependency cycle and a self-dependency.
3. Reject duplicate capability declarations across providers.
4. Reject an undeclared UI permission.
5. Reject a capability kind outside command/query/event in the current dialect.
6. Reject an oversized descriptor.
7. Reject a catalogue record carrying an unknown metadata family.
8. Prove a catalogue record cannot activate a runtime path.
9. Prove authorization is evaluated even when entitlement and flag are true.
10. Prove a stale, ambiguous or unhealthy provider never reports available.
11. Prove an AI tool call uses the same permission path as a human caller.
12. Prove an extension cannot widen permissions or data ownership.

## 12. Additive implementation sequence

Uses the evolution levels from the
[master blueprint](MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md). Nothing below is
started.

| Level | Additive contract work | Must not change |
|---|---|---|
| A | None; Foundation stays protected | Any existing behavior |
| B | Catalogue dialect, UCC field ownership, registry read-model spec | Manifest `0.1.0` |
| C | Descriptor validation, capability registration, dependency resolution, lifecycle plan, UI contribution rules | Five closed roots |
| D | Execution primitives, one durable mechanism, COMMANDER contracts | Single producer log |
| E | Builder artifact contracts and validation | UI platform authority |
| F | AI Gateway, tool declarations, agent permissions | Access decisions |
| G | First business module profile and composition root | `platform.*` direction |
| H | Distribution, trust and entitlement contracts | Signature ≠ trust |
| I | Lineage, analytics and advanced operations contracts | Data ownership |

Every step is additive, behind a disabled flag where any exposure exists, and
requires an ADR.

## 13. What must not change

1. Manifest `0.1.0` fields, constraints and fixtures.
2. The five closed Modulith roots and the single approved edge
   `access -> audit::attempt-admission`.
3. The permission, tenancy, audit, session and RLS rules.
4. The one durable mechanism rule
   ([ADR-0006](../adr/ADR-0006-outbox.md) remains unresolved; no second log;
   deferred 2026-12-22, option C, no mechanism selected).
5. No arbitrary hot-loaded code
   ([ADR-0008](../adr/ADR-0008-plugin-runtime.md)).
6. No script or DSL execution
   ([ADR-0009](../adr/ADR-0009-script-engine.md)).
7. No cross-feature imports except through named exports
   ([ADR-0014](../adr/ADR-0014-named-module-exports.md)).
8. The main database qualification at V1
   ([ADR-0015](../adr/ADR-0015-main-database-level.md)).
9. The 13 existing contracts' minimums.
10. This register's inability to grant anything.

## 14. Related documents

- [Global blueprint](MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md)
- [Global capability status matrix](GLOBAL-CAPABILITY-STATUS-MATRIX.md)
- [Platform ownership and dependency matrix](PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md)
- [Governance and change process](BLUEPRINT-GOVERNANCE-AND-CHANGE-PROCESS.md)
- [Source register](SOURCES/SOURCE-REGISTER.md)
- [Module manifest schema](../14-TEMPLATES/MODULE-MANIFEST.schema.json)
- [Phase 2 contract catalogue](../15-FOUNDATION-9.5/phase-2/02-CONTRACT-CATALOGUE.md)
- [Module Runtime](../03-CORE/MODULE-RUNTIME.md)
- [Versioning and Compatibility](../00-GOVERNANCE/VERSIONING-AND-COMPATIBILITY.md)
- [Outbox contract](../03-CORE/OUTBOX-INBOX-IDEMPOTENCY.md)
