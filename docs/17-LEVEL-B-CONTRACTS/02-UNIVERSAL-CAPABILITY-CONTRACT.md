# Universal Capability Contract — approved design baseline

**Decision status:** DESIGN BASELINE APPROVED (design only) 2026-12-17 —
prepared 2026-12-16 under
[ADR-0030](../adr/ADR-0030-catalogue-ucc-separation.md) (approved 2026-12-14,
option A) and the Level B design opening (closure decision D5 option A). The
approval covers the design only and authorizes no code.  
**Delivery status:** DESIGN DOCUMENT PLUS TEST-ONLY VALIDATOR AND BOUNDED
RUNTIME RECORD VALIDATOR. No schema file, contract engine, handler registry or
runtime loading path exists beyond the Level C slice 1 startup validation
(2026-12-18, inside the existing `runtime` root: `CatalogueRecordValidator`
enforces the record constraints and mutation rules fail-closed) and the bounded
slice 2 read-only dependency and lifecycle evaluation (2026-12-18, same root:
evaluation never activates a path, returns `executable: false` and grants
nothing) and the bounded slice 3 read-only compatibility evaluation and pure
package validation (2026-12-19, same root: caller-supplied facts only, no
tuple loader and no grant) and the bounded slice 4 pure provenance
verification (2026-12-19, same root: caller-supplied facts and trust anchors
only, none shipped, no wiring and no grant). The UCC is
expressed as catalogue record content
([01 — Catalogue record dialect](01-CATALOGUE-RECORD-DIALECT.md)); it is never
activated by any runtime path and grants nothing.  
**Status of every capability named below:** `DOCUMENTÉ` or `À CONCEVOIR` only.

## 1. Scope

The UCC defines the minimum facts every future **executable** capability must
declare before it can be proposed for Levels C–D. It maps the sixteen required
facts of blueprint §7.1 onto fields of the catalogue record, states which
capability kinds manifest `0.1.0` can represent today, and fixes the rules for
identifiers, versions and bindings. It grants nothing and implements nothing.

## 2. Operation kinds and the seven categories

Blueprint §7.2 defines seven capability categories. The manifest `0.1.0`
represents exactly three kinds (`command`, `query`, `event`). Proposed mapping:

| Category (blueprint §7.2) | Proposed `capabilityKind` value | Representable in manifest `0.1.0` | Gate |
|---|---|---|---|
| Read | `read` | Yes, as `contractType: query` | Permission declaration required |
| Mutation | `mutation` | Yes, as `contractType: command` | Permission and audit declaration required |
| Event | `event` | Yes, as `contractType: event` | Exact version required |
| Trigger | `trigger` | No — catalogue-only | Deferred; needs workflow contract |
| Condition | `condition` | No — catalogue-only | Deferred; needs bounded evaluation contract |
| Transformation | `transformation` | No — catalogue-only | Deferred; needs computation contract |
| AI tool | `ai-tool` | No — catalogue-only | Deferred; needs AI Gateway and explicit tool authorization |

Additional surfaces named by the blueprint (API operations, UI contributions,
connectors, resources) are not additional execution kinds: an API operation is
the external HTTP view of a command or query; UI contributions and resources
are metadata facts recorded through the catalogue blocks of
[01](01-CATALOGUE-RECORD-DIALECT.md) §8. They are never smuggled into
`capabilities.provides`.

Rules:

1. A manifest `capabilities.provides` or `requires` entry with a `contractType`
   outside `command`, `query`, `event` is rejected by the frozen schema.
2. A capability whose `capabilityKind` is catalogue-only stays `DOCUMENTÉ`; it
   cannot claim availability, handler or execution.
3. Mutation capabilities require explicit authorization and defined audit
   behavior; events are facts, not instructions to execute arbitrary code; AI
   tools use the same permissions and contracts as any other caller.

## 3. The sixteen required facts

For a `Capability` component type, every future executable capability declares
all sixteen facts. The carrier column points to the catalogue record fields of
[01](01-CATALOGUE-RECORD-DIALECT.md).

| # | Requirement (blueprint §7.1) | Catalogue record carrier | Constraint |
|---|---|---|---|
| 1 | Stable capability ID | `id` | §4; unique; stable; no version suffix |
| 2 | Owner module or platform component | `owner` | Single accountable owner |
| 3 | Contract version | `contractVersion` | Exact three-part version |
| 4 | Operation kind | `capabilityKind` (proposed field in `functional`) | One of the seven values in §2; manifest-bound kinds only `command`, `query`, `event` |
| 5 | Input schema | `extensions.input.schemaRef` and `extensions.input.items[]` | Symbolic contract reference; exact version; no inline code |
| 6 | Output schema | `extensions.output.schemaRef` and `extensions.output.items[]` | Symbolic contract reference; exact version |
| 7 | Error model | `extensions.output.errorModelRef` and `extensions.output.errorConditions[]` | Reference to a declared error catalogue entry; the platform HTTP error catalogue (RFC 9457) is the baseline, not a per-capability claim |
| 8 | Required permissions | `extensions.security.requiredPermissions[]` | Declared permission IDs from the access catalogue; undeclared fails closed (`PERMISSION_UNDECLARED`); declaration grants nothing |
| 9 | Tenant-context requirements | `extensions.security.tenantContext` | `required` or `control-plane-only`; a tenant capability without tenant context is never available (`TENANT_CONTEXT_MISSING`) |
| 10 | Audit requirements | `extensions.security.auditRequirement` | Declared classification; Audit remains the single owner of audit records |
| 11 | Idempotency semantics | `extensions.automation.idempotency` | Declared semantics; does not replace the single durable mechanism rule (ADR-0006 unresolved) |
| 12 | Timeout and resource limits | `extensions.automation.timeout` and `extensions.operational.executionLimits` | Declared budget only; no scheduler or enforcement exists |
| 13 | Retry compatibility | `extensions.automation.retry` | Declared policy; events are facts, not retried instructions |
| 14 | Compatibility policy | `extensions.dependency.resolutionPolicy` | `exact-only` proposed; rules in [04](04-DEPENDENCY-AND-COMPATIBILITY-RULES.md) |
| 15 | Implementation binding | `extensions.operational.implementationBindingRef` | Symbolic provider-owned reference; never an executable class name exposed to callers, a UI route or a bearer authority |
| 16 | Observability | `extensions.operational.healthRef`, `metricsRef`, `logsRef`, `tracingRef` | References only; no payloads or tenant data in logs or metric labels |

A capability that omits any of the sixteen facts is not ready for Levels C–D.
It may remain `DOCUMENTÉ` with the missing facts written
`UNKNOWN — REQUIRES VERIFICATION`; it never reports available.

## 4. Identifier rules

- Catalogue capability ID pattern and stability rules: see
  [01](01-CATALOGUE-RECORD-DIALECT.md) §4.
- The manifest `contractId` remains unchanged: 3–128 characters, pattern
  `^[a-z][a-z0-9]*(?:[.-][a-z0-9]+)+$`, representing the current two-to-several
  segment capability IDs.
- **Spike required:** whether the full five-segment catalogue form
  (`authority.<family>.<domain>.<component>.<capability>`) fits the manifest
  `contractId` limit and pattern was measured on 2026-12-17 by the bounded
  local spike whose scope, hypotheses and result are recorded in 01 §4 (no
  committed script, no manifest edit). Result: 7/7 illustrative IDs fit
  3–128 characters and both patterns (lengths 30–45; variable-segment sums
  17–32 ≤ 115); the catalogue pattern also accepts trailing or doubled hyphens
  that the manifest pattern rejects, and a segment budget (sum ≤ 115) is
  needed for any 1:1 mapping. Owner design decisions recorded 2026-12-17
  (design only): the catalogue pattern is tightened to forbid trailing and
  doubled hyphens (7/7 illustrative IDs still valid, both edge cases rejected),
  the variable-segment budget ≤ 115 is adopted as a design rule, and the two
  namespaces stay separate with no 1:1 mapping; the mapping is held by the
  read model, and since the 2026-12-17 Level C execution the test-only
  validator enforces the tightened pattern and budget while no runtime
  validator exists.
- Renaming a capability ID is a new capability plus a deprecation window; an ID
  is never reused for a different semantic meaning.

## 5. Availability is not execution

The seven states stay distinct (blueprint §6.3, ADR-0029): `declared`,
`validated`, `registered`, `implemented handler`, `authorized`, `entitled`,
`currently executable`. A capability is executable only when all seven hold.
A catalogue record or UCC declaration proves at most `declared`; it proves
none of the others. Discovery is not authorization; entitlement and feature
flags never replace an Access decision (ADR-0032).

## 6. Security constraints

1. The UCC is not an authorization boundary: required permissions are
   requirements, never grants; Access recomputes each decision.
2. No executable payload, remote code reference, secret, credential, token or
   tenant payload may appear in any UCC fact.
3. AI tool capabilities use the same permission path and contract shape as any
   other caller; AI metadata never authorizes a tool call.
4. A UCC declaration cannot widen permissions, data ownership or trust; a
   mutation capability without audit declaration is rejected by the validator
   when built.

## 7. Status and evidence

No runtime implementation, runtime validator or contract engine exists. Under
the separate Level C owner go of 2026-12-17, a test-only validator
(`tools/catalogue-record-validator.mjs`) and the twelve conformance tests of
the
[extension contract register](../16-GLOBAL-PLATFORM-BLUEPRINT/EXTENSION-CONTRACT-REGISTER.md)
§11 exist in `tools/level-c-conformance.test.mjs` and pass locally; the
fixtures are in
[05 — Inert fixtures](05-INERT-FIXTURES.md). The validator enforces the
mutation requirements of §6.4 (`MUTATION_PERMISSION_REQUIRED`,
`MUTATION_AUDIT_REQUIRED`), and the frozen manifest `0.1.0` enum keeps the
catalogue-only kinds out of manifests (test 5). Tests 9–12 run against a
test-only reference model of the seven states, not a runtime service. The UCC
design remains approved as design baseline only; no runtime use of the
validator is authorized ([overview](00-LEVEL-B-DESIGN-OVERVIEW.md) §5).

## Related documents

- [Level B design overview](00-LEVEL-B-DESIGN-OVERVIEW.md)
- [Catalogue record dialect](01-CATALOGUE-RECORD-DIALECT.md)
- [Registry read model](03-REGISTRY-READ-MODEL.md)
- [Dependency and compatibility rules](04-DEPENDENCY-AND-COMPATIBILITY-RULES.md)
- [Inert fixtures](05-INERT-FIXTURES.md)
- [Global master blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md) §7, §6.3, §21
- [Extension contract register](../16-GLOBAL-PLATFORM-BLUEPRINT/EXTENSION-CONTRACT-REGISTER.md) §6, §10, §11
- [ADR-0030 — Catalogue and UCC dialect](../adr/ADR-0030-catalogue-ucc-separation.md)
- [ADR-0029 — Registry consolidation](../adr/ADR-0029-registry-consolidation.md)
- [ADR-0032 — Entitlement, license, flag, permission](../adr/ADR-0032-entitlement-license-flag-permission.md)
- [ADR-0033 — AI Gateway and tool authorization](../adr/ADR-0033-ai-gateway-tool-authorization.md)
- [Module manifest schema](../14-TEMPLATES/MODULE-MANIFEST.schema.json)
- [Phase 2 contract catalogue](../15-FOUNDATION-9.5/phase-2/02-CONTRACT-CATALOGUE.md)
