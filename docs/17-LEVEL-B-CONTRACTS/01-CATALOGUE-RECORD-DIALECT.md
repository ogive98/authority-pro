# Catalogue record dialect — approved design baseline

**Decision status:** DESIGN BASELINE APPROVED (design only) 2026-12-17 —
prepared 2026-12-16 under
[ADR-0030](../adr/ADR-0030-catalogue-ucc-separation.md) (approved 2026-12-14,
option A). This approves the design only; no schema file or runtime validator is
authorized. **Owner design decisions recorded 2026-12-17 (design only):**
tightened identifier pattern and segment budget (§4), namespaces kept separate;
no schema or runtime code is created. **Level C executed 2026-12-17** under a
separate explicit owner go: a test-only fail-closed validator,
`tools/catalogue-record-validator.mjs`, enforces the rules below; it is never
imported by application runtime code and grants nothing.  
**Delivery status:** DESIGN DOCUMENT PLUS TEST-ONLY VALIDATOR AND BOUNDED
RUNTIME VALIDATOR. No schema file, endpoint, storage, HTTP registry surface or
packaged catalogue record resource exists (`tools/level-c-fixtures.mjs` and
`tools/level-c-conformance.test.mjs` are test tooling only, see
`docs/17-LEVEL-B-CONTRACTS/05-INERT-FIXTURES.md` §6). Under a separate
explicit owner go, Level C slice 1 (2026-12-18) added a fail-closed runtime
validator and startup registration projection inside the existing `runtime`
root (`CatalogueRecordValidator`, `CapabilityRegistryAssembler`; see
`docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` §12). The frozen manifest `0.1.0` is
not edited, reinterpreted or extended.  
**Dialect name and version (confirmed as design baseline 2026-12-17):**
`authority-catalogue-record` `0.1.0` (initial version; the number shares digits
with the manifest schema version but is an independent dialect — an item of the
[overview](00-LEVEL-B-DESIGN-OVERVIEW.md) §5).

## 1. Purpose and binding rules

A catalogue record is **discovery and planning metadata only** (ADR-0030 §4).
It describes components and their fourteen metadata families. It is never
runtime-loadable, never an installation descriptor, never an authorization
source, and never an entitlement, flag, permission or activation input.

Binding rules inherited from ADR-0030 and the
[extension contract register](../16-GLOBAL-PLATFORM-BLUEPRINT/EXTENSION-CONTRACT-REGISTER.md) §5:

1. Separate dialect with its own version; manifest `0.1.0` untouched.
2. Discovery metadata only: no runtime path activates it; it grants nothing.
3. Unknown fields, unknown families and unknown component types are rejected;
   validation fails closed and rejects the whole record, never a part.
4. A catalogue record carries no executable payload, no remote code reference,
   no secret, credential, token or tenant payload.
5. Commercial metadata never replaces technical authorization (ADR-0032); AI
   metadata never authorizes a tool call; UI metadata never authorizes a
   backend operation.

## 2. Versioning of the dialect

- Exact three-part version (`MAJOR.MINOR.PATCH`), same syntax rule as the
  manifest release version: no ranges, no prereleases, no build metadata.
- A record declares the exact dialect version it is written against in
  `catalogueVersion`. A validator accepts only versions it implements; any
  other value is rejected.
- The dialect version is independent of: module `version`, capability
  `contractVersion`, manifest `schemaVersion` (`0.1.0`), platform version and
  data schema versions ([04 — Dependency and compatibility rules](04-DEPENDENCY-AND-COMPATIBILITY-RULES.md) §2).
- Breaking changes to this dialect require a new major version, a deprecation
  window and a migration note; they never alter manifest `0.1.0`.

## 3. Envelope (closed field set)

The envelope carries the Identity family (blueprint §6.1) and the eight fields
proposed in ADR-0030 §5. Relative to that proposed list, this design adds the
Identity facts `technicalName`, `displayName`, `description`, `publisher`,
`domain`, `version`, `contractVersion` and `lifecycleState`, because ADR-0030
places Identity in the envelope and blueprint §6.1 requires those facts
(confirmed as design baseline 2026-12-17). `lifecycleState` repeats the
Lifecycle family state only for identity completeness; the authoritative
lifecycle value is `extensions.lifecycle.state` when that block is present.

| Field | Type | Constraint |
|---|---|---|
| `catalogueVersion` | string | Exactly `0.1.0` (proposed initial dialect version) |
| `id` | string | Catalogue ID namespace, §4; unique across the catalogue |
| `technicalName` | string | 1–128 characters, non-empty |
| `displayName` | string | 1–128 characters, non-empty |
| `description` | string | 1–2000 characters |
| `publisher` | string | Non-empty owner reference (publisher of the record) |
| `owner` | string | Single authoritative owner reference (§5); not both `owner` and `publisher` may disagree on accountability |
| `domain` | string | 1–64 characters, lowercase technical token |
| `componentType` | string | Closed enum of the twenty-three canonical types, §6 |
| `family` | string | Closed enum `F01`–`F12`, §6 |
| `version` | string | Exact three-part version of the described component |
| `contractVersion` | string | Exact three-part version; for a capability record this is the UCC contract version |
| `status` | string | Closed enum of the four principal statuses, §7 |
| `lifecycleState` | string | Closed enum of the nine metadata lifecycle states, §9 |
| `evidence` | array of strings | One or more references (path, revision, run) or the literal `UNKNOWN — REQUIRES VERIFICATION`; required non-empty when `status` is `EXISTANT` |
| `extensions` | object | Closed set of thirteen family blocks, §8; may be empty, unknown keys rejected |

All levels are closed: unknown root or nested properties are rejected. No
custom-properties container exists. Proposed record size cap: 64 KiB, aligned
with the manifest descriptor cap; since the 2026-12-17 Level C execution the
test-only validator enforces it (`RECORD_OVERSIZED`); since Level C slice 1
(2026-12-18) the runtime validator and loader enforce it at startup
(`RECORD_OVERSIZED`).

## 4. Catalogue identifier namespace

- Target pattern (blueprint §5.3, register §3.2):
  `authority.<family>.<domain>.<component>.<capability>`, lowercase segments,
  hyphens allowed inside a segment, dots separating segments.
- **Catalogue-side pattern (tightened as design decision 2026-12-17 on the
  spike result):**
  `^authority\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*\.[a-z][a-z0-9]*(?:-[a-z0-9]+)*$`
  — four variable segments, each starting with a letter and allowing hyphens
  only between alphanumeric runs (never trailing or doubled). Every such ID
  is syntactically acceptable to the manifest `contractId` pattern; the seven
  illustrative IDs still validate and the two measured hyphen edge cases are
  rejected.
- Globally unique within the catalogue; stable across compatible releases;
  never reused for a different semantic capability; independent of UI route and
  display language; never encoded with a version suffix (the version lives in
  `contractVersion`).
- **Length status:** measured 2026-12-17 by the bounded local spike (§4.1):
  all seven illustrative catalogue IDs fit the manifest `contractId` limit
  (3–128 characters) and pattern
  `^[a-z][a-z0-9]*(?:[.-][a-z0-9]+)+$`. Owner design decisions recorded on
  2026-12-17 (design only): the catalogue pattern is tightened to forbid
  trailing and doubled hyphens (§4), a segment budget bounds the four variable
  segments at a sum ≤ 115 (total identifier ≤ 128), and the catalogue and
  manifest namespaces stay separate — no 1:1 mapping is adopted. A catalogue
  ID is not
  automatically a manifest capability ID; the registry link between the two
  namespaces is owned by the read model
  ([03 — Registry read model](03-REGISTRY-READ-MODEL.md) §3), never by editing
  the manifest.

### 4.1 Bounded spike — scope and result (measured 2026-12-17)

The scope below was approved and executed once on 2026-12-17 as a local,
read-only, single-pass measurement (no file added, no database, container,
network, application code, manifest edit or dependency). No committed script
exists.

| Aspect | Scope |
|---|---|
| Question | Can a five-segment catalogue ID `authority.<family>.<domain>.<component>.<capability>` coexist with the frozen manifest `contractId` (3–128 characters, pattern `^[a-z][a-z0-9]*(?:[.-][a-z0-9]+)+$`) without changing manifest `0.1.0`? |
| Inputs (read-only) | The `contractId` definition of the frozen manifest schema; the illustrative catalogue IDs of 05; the proposed catalogue pattern of §4 |
| Hypothesis H1 (pattern) | The manifest pattern treats `.` and `-` as equivalent separators, so a hyphenated segment matches as several manifest segments; the spike measures whether every illustrative ID matches both patterns and records any divergence |
| Hypothesis H2 (length) | The illustrative IDs fit within 3–128 characters; if the manifest namespace is ever claimed, a segment budget (`authority` 9 + 4 dots + the four variable segments) bounds the total at 128 characters, i.e. variable segments sum ≤ 115 |
| Measurements | Per illustrative ID: character length, match against the catalogue pattern and against the manifest `contractId` pattern; worst-case length from the longest proposed segment values; result table (pass/fail per hypothesis) |
| Output and gate | Result recorded in this section and in 02 §4; dialect adoption waits for the owner to record the result; if H1 or H2 fails, the two namespaces stay separate and the read-model mapping remains the only bridge |

**Measured result**

| Fixture | Catalogue ID | Length | In 3–128 | Catalogue pattern | Manifest `contractId` pattern | Variable-segment sum |
|---|---|---|---|---|---|---|
| F-01 | `authority.f01.platform.runtime.lifecycle-read` | 45 | yes | match | match | 32 |
| F-02 | `authority.business.sales.orders.confirm` | 39 | yes | match | match | 26 |
| F-03 | `authority.f02.sales.billing.invoice-read` | 40 | yes | match | match | 27 |
| F-04 | `authority.f02.sales.orders.list` | 31 | yes | match | match | 18 |
| F-06 | `authority.f02.sales.orders.archive` | 34 | yes | match | match | 21 |
| F-07 | `authority.f02.sales.orders.delete` | 33 | yes | match | match | 20 |
| F-08 | `authority.f02.sales.orders.run` | 30 | yes | match | match | 17 |

Reference: the F-05 manifest fragment `contractId` `sales.orders.on-confirmed`
is 25 characters and matches the manifest pattern (it is a manifest entry, not
a catalogue ID). Summary: seven catalogue IDs, lengths 30–45 (min F-08, max
F-01), 7/7 in 3–128 and 7/7 matching both patterns; variable-segment sums
17–32, all ≤ 115.

- **H1 — confirmed for the seven illustrative IDs; edge divergence
  measured.** Hyphens act as separators for the manifest regex (F-01
  `lifecycle-read` and F-03 `invoice-read` match). However the proposed
  catalogue pattern `[a-z][a-z0-9-]*` also accepts a trailing hyphen
  (`…runtime.lifecycle-`, 41 characters) and a doubled hyphen
  (`…runtime.life--cycle`, 42 characters), which the manifest pattern rejects.
  A 1:1 link between the namespaces would therefore require forbidding
  trailing/doubled hyphens in the catalogue pattern or normalising the link.
- **H2 — confirmed for the illustrative IDs; no unbounded guarantee.** The
  worst case using the longest observed segment per position is 50 characters
  (9 + 4 + 8 + 8 + 7 + 14). A domain at the envelope limit of 64 characters
  already yields at least 80 characters, and longer component or capability
  segments can exceed 128. The proposed budget (variable segments sum ≤ 115,
  total = 13 + sum ≤ 128) bounds the form.

**Outcome and owner decisions (2026-12-17, design only):** the
`UNKNOWN — REQUIRES VERIFICATION` qualifier is lifted for this measured scope,
and the owner recorded three decisions: (1) the catalogue pattern is tightened
to `[a-z][a-z0-9]*(?:-[a-z0-9]+)*` per variable segment, verified locally
against the same inputs — 7/7 illustrative IDs still match the tightened
pattern and the manifest pattern, while `…lifecycle-` (41 characters) and
`…life--cycle` (42 characters) are now rejected by both; (2) the four variable
segments must sum to ≤ 115 characters so the total stays ≤ 128; (3) the
catalogue and manifest namespaces stay separate, with no 1:1 mapping to
`contractId`, the read-model mapping remaining the only bridge. The tightened
pattern and budget are design rules only: since the 2026-12-17 Level C
execution the test-only validator enforces them (`INVALID_IDENTIFIER`); since
Level C slice 1 (2026-12-18) the runtime validator enforces them at startup
too; no schema file exists and no manifest change was made.

## 5. Ownership

- One record, one accountable owner (the owner named by the
  [ownership matrix](../16-GLOBAL-PLATFORM-BLUEPRINT/PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md)).
  Two owners claiming the same fact fail closed with `OWNERSHIP_CONFLICT`.
- Ownership is declared, not negotiated by the validator: a record cannot
  self-assign an owner that the ownership matrix assigns elsewhere.
- The owning component remains accountable for the truth of its declaration.

## 6. Closed enumerations

### 6.1 Component types (twenty-three, blueprint §5.1)

`Platform Foundation`, `Platform Engine`, `Business Module`, `Submodule`,
`Capability`, `Functionality`, `Builder`, `Studio`, `Application`, `Portal`,
`Connector`, `Extension`, `Workflow`, `Agent`, `Template`, `Industry Pack`,
`Country Pack`, `Data Entity`, `Event`, `Command`, `Query`, `Policy`,
`Resource`.

Count note (2026-12-17, wording correction): the heading previously said
twenty-two while blueprint §5.1 and the enumeration above name twenty-three
component types; the heading now reads twenty-three and the test-only validator
accepts exactly the listed names. The enumeration and the closed contents are
unchanged.

### 6.2 Product families (twelve, blueprint §3)

`F01` Platform Foundation, `F02` Business Modules, `F03` Platform Engines,
`F04` AI and Agentic Platform, `F05` Builders and Studios, `F06` Universal
Connectivity, `F07` Applications and Portals, `F08` Data and Intelligence,
`F09` Industry and Country Packs, `F10` Marketplace and Ecosystem,
`F11` Operations and Infrastructure, `F12` Commercial and Licensing.

`family` is always one of these twelve IDs; `owner` is a component owner, not a
family. No mapping table between component type and family is invented here:
any pair is syntactically valid, semantic plausibility is reviewed by the
owner of the record.

## 7. Status, evidence and the distinction from registry states

- `status` takes exactly one of: `EXISTANT`, `DOCUMENTÉ`, `À CONCEVOIR`,
  `FUTUR` (blueprint §22). The register's "or unclassified" is not a valid
  value: a record that cannot be classified is rejected.
- `EXISTANT` requires at least one concrete evidence reference (file, test,
  run, ADR, report) in `evidence`; without it the record is rejected.
  `DOCUMENTÉ`, `À CONCEVOIR` and `FUTUR` are allowed without implementation
  evidence; missing information is written `UNKNOWN — REQUIRES VERIFICATION`.
- A catalogue record never carries the seven runtime registry states
  (`declared`, `validated`, `registered`, `implemented handler`, `authorized`,
  `entitled`, `currently executable`). Discovery is not authorization, is not
  entitlement and is not proof of a handler.

## 8. The fourteen metadata families

Identity lives in the envelope (§3). The other thirteen families are
category-specific blocks under `extensions`, keyed by lowercase family name.
Every block is closed; every block is optional unless stated; a record may
remain `DOCUMENTÉ` with only qualitative content (register §5 rule 4).

| # | Family | Carrier | Minimum content (blueprint §6.1) | Design constraint |
|---|---|---|---|---|
| 1 | Identity | Envelope | ID, names, description, publisher, owner, type, family, domain, version, contract version, lifecycle state | §3 |
| 2 | Taxonomy | `taxonomy` | Category, subcategory, parent, industry/country/functional/technical tags, persona, application context | `category` required when the block is present |
| 3 | Functional | `functional` | Purpose, use cases, pre/postconditions, operations, limitations, outcomes | `purpose` required when present |
| 4 | Input | `input` | Identifier, type, required/optional, validation, safe default, constraints, sensitivity, schema reference | Each item declares identifier, type, required flag, sensitivity and schema reference |
| 5 | Output | `output` | Identifier, type, schema, success/error conditions, result semantics, sensitivity | Each item declares identifier, type, schema reference and sensitivity; `resultSemantics` required |
| 6 | Connectivity | `connectivity` | Commands, queries, published/consumed events, API operations, webhooks, protocols, connectors, triggers/actions, external dependencies | Arrays of references or symbolic names only; no URLs to executable code |
| 7 | Automation | `automation` | COMMANDER compatibility, trigger/action types, conditions, mappings, retry, idempotency, timeout, compensation, approval, execution restrictions | Declarative facts only; no workflow code or expression language |
| 8 | AI | `ai` | Semantic description, supported tasks, authorized tools, context, schemas, confidence, human review, prohibited operations, exposure class, model constraints, cost class, agent compatibility | Never authorizes a tool call; tool references are catalogue IDs, not bindings |
| 9 | Security | `security` | Required permissions/policy scopes, tenant/organization context, data classification, sensitive handling, audit, trust level, network, resource limits, approvals | Permissions are declared IDs referencing the access catalogue; declarations grant nothing |
| 10 | Dependency | `dependency` | Required/optional capabilities and modules, platform/contract versions, incompatibilities, constraints, resolution policy | Exact versions only; rules in [04](04-DEPENDENCY-AND-COMPATIBILITY-RULES.md) |
| 11 | UI | `ui` | Navigation, screens, forms, tables, components, menus, actions, widgets, localization, accessibility, responsive behavior, compatibility | Presentation facts only; route keys are symbolic, never URLs that authorize |
| 12 | Lifecycle | `lifecycle` | Draft, validated, approved, available, enabled, disabled, deprecated, retired, archived | Metadata lifecycle state only; transition rules belong to the Lifecycle contract |
| 13 | Commercial | `commercial` | Category, free/paid, license model, subscription compatibility, entitlement, metering, quotas, trial, marketplace state | Never authorization (ADR-0032); entitlement references only, no grants |
| 14 | Operational | `operational` | Health, metrics, logs, tracing, resources, execution limits, recovery, backup, availability, operational dependencies | References and declarative targets only; no credentials, no payloads |

### 8.1 Proposed block keys (draft grammar)

Field names below are the proposed draft grammar for each block; every key is
closed and unknown keys are rejected. All free-text values are bounded
(proposed 2000 characters) and must not contain secrets, credentials, tokens
or tenant data.

- `taxonomy`: `category` (string), `subcategory` (string?), `parent` (catalogue ID?), `tags` (`{industry[], country[], functional[], technical[]}` of strings), `persona` (strings), `applicationContext` (strings).
- `functional`: `purpose` (string), `capabilityKind` (enum proposed, UCC §2: `read`, `mutation`, `event`, `trigger`, `condition`, `transformation`, `ai-tool`), `useCases` (strings), `preconditions` (strings), `postconditions` (strings), `operations` (strings), `limitations` (strings), `outcomes` (strings).
- `input`: `schemaRef` (symbolic contract reference?), `items[]` of `{identifier, type, required (bool), validation?, safeDefault?, constraints?, sensitivity, schemaRef}`; `sensitivity` closed enum proposed: `public`, `internal`, `confidential`, `restricted`.
- `output`: `schemaRef` (symbolic contract reference?), `items[]` of `{identifier, type, schemaRef, sensitivity}`, `successConditions[]`, `errorConditions[]`, `errorModelRef?`, `resultSemantics` (string).
- `connectivity`: `commands[]`, `queries[]`, `publishedEvents[]`, `consumedEvents[]`, `apiOperations[]`, `webhooks[]`, `protocols[]`, `connectors[]`, `triggers[]`, `actions[]`, `externalDependencies[]` — references or symbolic names only.
- `automation`: `commanderCompatible` (bool), `triggerTypes[]`, `actionTypes[]`, `conditions[]`, `mappings[]`, `retry` (string policy), `idempotency` (enum proposed: `not-applicable`, `idempotent-key`, `at-most-once`, `at-least-once`), `timeout` (string budget), `compensation` (string), `approval` (bool), `executionRestrictions[]`.
- `ai`: `semanticDescription`, `supportedTasks[]`, `authorizedTools[]` (catalogue IDs), `context[]`, `schemas[]`, `confidence` (string), `humanReview` (bool), `prohibitedOperations[]`, `exposureClass` (enum proposed: `none`, `read-only`, `suggest`, `act-with-approval`, `act-within-policy`), `modelConstraints[]`, `costClass` (enum proposed: `none`, `low`, `medium`, `high`), `agentCompatibility` (string).
- `security`: `requiredPermissions[]` (permission IDs from the access catalogue), `policyScopes[]`, `tenantContext` (enum proposed: `required`, `control-plane-only`), `dataClassification` (same four values as `sensitivity`), `sensitiveHandling` (string), `auditRequirement` (enum proposed: `none`, `standard`, `elevated`), `trustLevel` (enum proposed: `first-party`, `partner`, `untrusted`), `network` (string), `resourceLimits[]`, `approvals[]`.
- `dependency`: `requiredCapabilities[]` and `optionalCapabilities[]` of `{id, version}`, `requiredModules[]` and `platformVersions[]` of `{id, version}`, `incompatibilities[]`, `constraints[]`, `resolutionPolicy` (enum proposed: `exact-only`).
- `ui`: `navigation[]`, `screens[]`, `forms[]`, `tables[]`, `components[]`, `menus[]`, `actions[]`, `widgets[]`, `localization[]`, `accessibility[]`, `responsiveBehavior[]`, `compatibility[]` — symbolic keys only.
- `lifecycle`: `state` (enum: `Draft`, `Validated`, `Approved`, `Available`, `Enabled`, `Disabled`, `Deprecated`, `Retired`, `Archived`).
- `commercial`: `category`, `freePaid` (enum proposed: `free`, `paid`), `licenseModel`, `subscriptionCompatible` (bool), `entitlementRef`, `metering`, `quotas[]`, `trial`, `marketplaceState`.
- `operational`: `implementationBindingRef` (symbolic provider-owned reference), `healthRef`, `metricsRef`, `logsRef`, `tracingRef`, `resources[]`, `executionLimits`, `recoveryRef`, `backupRef`, `availabilityTarget`, `operationalDependencies[]`.

The enum values marked *proposed* are new design values, not existing code or
approved policy; they are confirmed as design baseline only with this package
on 2026-12-17. Since the 2026-12-17 Level C execution the test-only validator
implements this draft grammar and the 64 KiB cap; no runtime grammar or schema
file exists.

## 9. Validation rules (fail closed)

1. Root is a JSON object; all fields at every level are from the closed sets;
   unknown root or nested keys are rejected.
2. `catalogueVersion` equals a dialect version implemented by the validator;
   otherwise rejected.
3. `id` matches §4 and is unique across the catalogue; a duplicate is rejected
   (`CAPABILITY_AMBIGUOUS` in the read model) and no winner is picked silently.
4. `componentType` is one of the twenty-three types; `family` is one of `F01`–`F12`.
5. `owner` is a single non-empty owner reference; conflicting owners fail closed
   (`OWNERSHIP_CONFLICT`).
6. `status` is one of the four principal statuses; `EXISTANT` without a concrete
   evidence reference is rejected.
7. `version`, `contractVersion` and every dependency version are exact
   three-part versions; ranges, prereleases and build metadata are rejected.
8. `extensions` keys are a subset of the thirteen block names in §8; an
   unknown family or block key is rejected.
9. A block present with an invalid or incomplete content is rejected; the
   record is never partially accepted.
10. A record containing an executable payload, script, class name, remote code
    reference, secret, credential, token or tenant payload is rejected; the
    grammar has no such field, so any attempt arrives as an unknown key.
11. `security.requiredPermissions` entries must be declared permission IDs;
    an undeclared permission makes the record fail closed
    (`PERMISSION_UNDECLARED`), and declaring it never grants it.
12. A catalogue record is inert: no field selects a loader, a route, a handler
    or an activation path; the validator only accepts or rejects data.
13. `lifecycleState` and `extensions.lifecycle.state`, when both are present,
    must agree; otherwise rejected.
14. The validator never writes to the registry: acceptance yields a validated
    record for the read model assembler, nothing more.

Since the 2026-12-17 Level C execution a test-only validator implements these
rules (`tools/catalogue-record-validator.mjs`, exercised by
`tools/level-c-conformance.test.mjs`); the fixtures of
`05-INERT-FIXTURES.md` §2 PASS or are rejected as stated. Since Level C slice 1
(2026-12-18, separate explicit owner go) a fail-closed runtime validator and
startup registration projection exist inside the `runtime` root
(`CatalogueRecordValidator`, `CapabilityRegistryAssembler`); no schema file
exists; rule 14 is unchanged: validation only accepts or rejects data and
registration never grants.

## 10. Security review (abuse cases and controls)

| Abuse case | Control |
|---|---|
| Smuggling executable content through metadata | Closed grammar with no executable field; unknown keys rejected; no loader path |
| Using a catalogue entry to bypass Access | Record is not an authorization source; Access decision always recomputed; `requiredPermissions` are requirements, not grants |
| Encoding secrets or tenant data in descriptive fields | Structural prohibition; bounded text; review by owner; validator rejects on declared-prohibited patterns when built |
| Commercial field widening entitlement | Commercial block never authorizes (ADR-0032); entitlement is a separate check |
| Duplicate record shadowing a legitimate provider | Unique `id`; duplicates fail closed; read model never picks a winner |
| Owner self-assigning another owner's fact | Ownership matrix checked by the assembler; `OWNERSHIP_CONFLICT` |

## 11. What does not exist yet

No schema file, no machine-checked fixture in application paths, no storage, no
endpoint, no HTTP registry surface, no packaged catalogue record resource.
Test-only Level C tooling exists under `tools/` since 2026-12-17 (validator,
inert fixture data and conformance tests, `05-INERT-FIXTURES.md` §6). Since
Level C slice 1 (2026-12-18, separate explicit owner go) a fail-closed runtime
validator and startup registration projection exist inside the existing
`runtime` root; since bounded slice 2 (2026-12-18, separate explicit owner go)
read-only exact-only dependency resolution, closed-table lifecycle-plan
evaluation and an internal read-only query port over registered entries exist
inside the same root (no solver, no activation, no grant). Version
compatibility checking, trust verification, package validation and the remaining
registry read surfaces do not exist. Proposed record content is not proof of
anything: a record remains `DOCUMENTÉ` until repository implementation evidence
exists. Machine validation of the fixtures in
[05](05-INERT-FIXTURES.md) is exercised by the repository tool suite; runtime
loading beyond the bounded slice 1 startup scan is not authorized.

## Related documents

- [Level B design overview](00-LEVEL-B-DESIGN-OVERVIEW.md)
- [Universal Capability Contract](02-UNIVERSAL-CAPABILITY-CONTRACT.md)
- [Registry read model](03-REGISTRY-READ-MODEL.md)
- [Dependency and compatibility rules](04-DEPENDENCY-AND-COMPATIBILITY-RULES.md)
- [Inert fixtures](05-INERT-FIXTURES.md)
- [Global master blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md) §5, §6, §21, §22
- [Extension contract register](../16-GLOBAL-PLATFORM-BLUEPRINT/EXTENSION-CONTRACT-REGISTER.md) §3–§6
- [ADR-0030 — Catalogue and UCC dialect](../adr/ADR-0030-catalogue-ucc-separation.md)
- [ADR-0029 — Registry consolidation](../adr/ADR-0029-registry-consolidation.md)
- [Module manifest schema](../14-TEMPLATES/MODULE-MANIFEST.schema.json)
- [Extension contract register](../16-GLOBAL-PLATFORM-BLUEPRINT/EXTENSION-CONTRACT-REGISTER.md)
