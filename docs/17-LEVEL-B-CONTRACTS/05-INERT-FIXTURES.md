# Inert fixtures — approved illustrative design (machine-validated, test-only)

**Decision status:** ILLUSTRATIVE DESIGN APPROVED (design only) 2026-12-17 —
prepared 2026-12-16 as illustrative fixture proposals under
[ADR-0030](../adr/ADR-0030-catalogue-ucc-separation.md). The approval covers
the illustrative design only; it authorizes no runtime code, runner or fixture
file in application paths. **Level C executed 2026-12-17** under a separate
explicit owner go naming Level C: a fail-closed test-only validator, the eight
inert records as test-only data and the twelve conformance tests exist under
`tools/` only and are never imported by application runtime code.  
**Delivery status:** TEST-ONLY TOOLING PLUS BOUNDED SLICE 1 RUNTIME VALIDATION.
`tools/catalogue-record-validator.mjs`, `tools/level-c-fixtures.mjs` and
`tools/level-c-conformance.test.mjs` exist; no `.json` fixture file is added to
the repository; no storage, endpoint or schema file exists. Level C slice 1
(2026-12-18, separate explicit owner go) added inside the existing `runtime`
root a fail-closed runtime catalogue-record validator and a startup registration
projection whose packaged scan is empty; since bounded slice 2 (2026-12-18,
separate explicit owner go) read-only dependency, lifecycle and query
evaluation exists inside the same root without activation or grant; bounded
slice 3 (2026-12-19) adds read-only compatibility evaluation and pure package
validation over caller-supplied facts inside the same root, still without a
tuple loader or grant, and bounded slice 4 (2026-12-19) adds pure provenance
verification over caller-supplied facts with no trust anchor shipped; these
inert
fixtures are never loaded,
activated or referenced by that or any runtime path.  
**Inertness:** these examples are never loaded, activated or referenced by any
runtime path.

## 1. Purpose

The fixtures illustrate the
[catalogue record dialect](01-CATALOGUE-RECORD-DIALECT.md) and the
[Universal Capability Contract](02-UNIVERSAL-CAPABILITY-CONTRACT.md), both
valid and invalid, with the expected outcome of each. They prepare the twelve
conformance tests of the
[extension contract register](../16-GLOBAL-PLATFORM-BLUEPRINT/EXTENSION-CONTRACT-REGISTER.md)
§11, which remain `NOT WRITTEN`.

Machine validation of these fixtures was Level C work needing a separate owner
authorization. Status on 2026-12-17: illustrative design approved as design
only, manual review only at that point; later the same day the owner gave the
separate explicit go naming Level C and the fixtures were machine-validated by
test-only tooling (§5–§6). No runtime code, storage, endpoint or fixture file in
application paths was created.

## 2. Fixture index and expected outcomes

| Fixture | Kind | Expected outcome | Rule / test |
|---|---|---|---|
| F-01 | Catalogue record — minimal `DOCUMENTÉ` | PASS (structure only) | 01 §9 rules 1–9 — shows incomplete UCC facts allowed for `DOCUMENTÉ` |
| F-02 | Catalogue record — UCC-complete `mutation` capability | PASS (structure); permission declaration check `UNKNOWN — REQUIRES VERIFICATION` | 02 §3; 01 §8.1; shows all sixteen facts |
| F-03 | Catalogue record with unknown family block | REJECT | 01 §9 rule 8; test 7 |
| F-04 | Catalogue record with unknown root field `customProperties` | REJECT | 01 §9 rule 1; test 8 (no runtime path selectable) |
| F-05 | Manifest `0.1.0` capability entry with `contractType: trigger` | REJECT | Frozen manifest schema enum; test 5 |
| F-06 | Catalogue record with undeclared required permission | REJECT `PERMISSION_UNDECLARED` | 01 §9 rule 11; test 4/12 — pending access catalogue check |
| F-07 | Catalogue record `EXISTANT` with empty evidence | REJECT | 01 §9 rule 6; 01 §7 |
| F-08 | Catalogue record carrying a `script` key | REJECT | 01 §9 rule 10; 01 §10 — no executable content |

Machine validation result (2026-12-17, test-only): F-01 and F-02 PASS on
structure; F-03–F-08 are REJECTED whole, F-06 with `PERMISSION_UNDECLARED` when
the declared-permission context is empty. Every outcome is asserted by
`tools/level-c-conformance.test.mjs`. F-05 is rejected by the frozen manifest
schema through `manifestErrors` (`tools/validate-docs.mjs`); F-02's permission
declaration check stays `UNKNOWN — REQUIRES VERIFICATION` unless a
`declaredPermissions` context is supplied, because no access catalogue exists
yet.

## 3. Valid examples

### F-01 — minimal `DOCUMENTÉ` record

```json
{
  "catalogueVersion": "0.1.0",
  "id": "authority.f01.platform.runtime.lifecycle-read",
  "technicalName": "lifecycleRead",
  "displayName": "Lifecycle read",
  "description": "Illustrative read-only declaration of a lifecycle state query; inert example, no implementation.",
  "publisher": "AUTHORITY Architecture",
  "owner": "Runtime",
  "domain": "runtime",
  "componentType": "Capability",
  "family": "F01",
  "version": "0.1.0",
  "contractVersion": "0.1.0",
  "status": "DOCUMENTÉ",
  "lifecycleState": "Draft",
  "evidence": ["UNKNOWN — REQUIRES VERIFICATION"],
  "extensions": {
    "functional": {
      "purpose": "Read the metadata lifecycle state of a declared component.",
      "capabilityKind": "read"
    }
  }
}
```

Expected: PASS on structure only. Missing UCC facts are permitted because the
status is `DOCUMENTÉ`; the record never reports available or executable.

### F-02 — UCC-complete `mutation` capability record

```json
{
  "catalogueVersion": "0.1.0",
  "id": "authority.business.sales.orders.confirm",
  "technicalName": "salesOrdersConfirm",
  "displayName": "Confirm sales order",
  "description": "Illustrative declaration of a sales order confirmation capability; inert example, no implementation.",
  "publisher": "AUTHORITY Sales",
  "owner": "Sales",
  "domain": "sales",
  "componentType": "Capability",
  "family": "F02",
  "version": "1.0.0",
  "contractVersion": "1.0.0",
  "status": "DOCUMENTÉ",
  "lifecycleState": "Draft",
  "evidence": ["UNKNOWN — REQUIRES VERIFICATION"],
  "extensions": {
    "functional": {
      "purpose": "Confirm a sales order by its identifier.",
      "capabilityKind": "mutation",
      "preconditions": ["Order exists in the current tenant."],
      "postconditions": ["Order status becomes confirmed."]
    },
    "input": {
      "schemaRef": "contract:sales.orders.confirm.input@1.0.0",
      "items": [
        {
          "identifier": "orderId",
          "type": "string",
          "required": true,
          "sensitivity": "confidential",
          "schemaRef": "contract:sales.orders.confirm.input.orderId@1.0.0"
        }
      ]
    },
    "output": {
      "schemaRef": "contract:sales.orders.confirm.output@1.0.0",
      "items": [
        {
          "identifier": "orderId",
          "type": "string",
          "sensitivity": "internal",
          "schemaRef": "contract:sales.orders.confirm.output.orderId@1.0.0"
        }
      ],
      "successConditions": ["Order status is confirmed."],
      "errorConditions": ["ORDER_NOT_FOUND", "ORDER_ALREADY_CONFIRMED"],
      "errorModelRef": "platform.http.rfc9457",
      "resultSemantics": "Returns the confirmed order identifier."
    },
    "security": {
      "requiredPermissions": ["sales.order.confirm"],
      "tenantContext": "required",
      "dataClassification": "confidential",
      "auditRequirement": "standard"
    },
    "automation": {
      "idempotency": "idempotent-key",
      "timeout": "5s",
      "retry": "none"
    },
    "dependency": {
      "resolutionPolicy": "exact-only"
    },
    "operational": {
      "implementationBindingRef": "provider:sales-orders#confirm",
      "healthRef": "provider:sales-orders.health",
      "metricsRef": "provider:sales-orders.metrics",
      "logsRef": "provider:sales-orders.logs",
      "tracingRef": "provider:sales-orders.tracing",
      "executionLimits": "single order per call"
    }
  }
}
```

Expected: PASS on structure, all sixteen UCC facts present as symbolic
references. Whether the permission `sales.order.confirm` is declared in the
access catalogue is `UNKNOWN — REQUIRES VERIFICATION` until a validator checks
it (rule 11); no permission is granted by this declaration. The
`errorModelRef` cites the platform HTTP error catalogue baseline, not a
per-capability claim.

## 4. Invalid examples

### F-03 — unknown metadata family block

```json
{
  "catalogueVersion": "0.1.0",
  "id": "authority.f02.sales.billing.invoice-read",
  "technicalName": "invoiceRead",
  "displayName": "Invoice read",
  "description": "Invalid example: unknown family block.",
  "publisher": "AUTHORITY Sales",
  "owner": "Sales",
  "domain": "sales",
  "componentType": "Capability",
  "family": "F02",
  "version": "0.1.0",
  "contractVersion": "0.1.0",
  "status": "DOCUMENTÉ",
  "lifecycleState": "Draft",
  "evidence": ["UNKNOWN — REQUIRES VERIFICATION"],
  "extensions": {
    "billing": { "metered": true }
  }
}
```

Expected: REJECT — `billing` is not one of the thirteen proposed block names
(01 §9 rule 8); the whole record is rejected, not part of it.

### F-04 — unknown root field

```json
{
  "catalogueVersion": "0.1.0",
  "id": "authority.f02.sales.orders.list",
  "technicalName": "salesOrdersList",
  "displayName": "List sales orders",
  "description": "Invalid example: unknown root field.",
  "publisher": "AUTHORITY Sales",
  "owner": "Sales",
  "domain": "sales",
  "componentType": "Capability",
  "family": "F02",
  "version": "0.1.0",
  "contractVersion": "0.1.0",
  "status": "DOCUMENTÉ",
  "lifecycleState": "Draft",
  "evidence": ["UNKNOWN — REQUIRES VERIFICATION"],
  "customProperties": { "loader": "inline" },
  "extensions": {}
}
```

Expected: REJECT — unknown root key `customProperties` (01 §9 rule 1). The
field attempts to name a loader; a record has no field selecting loader, route,
handler or activation path (01 §9 rule 12).

### F-05 — manifest `0.1.0` capability entry with a catalogue-only kind

```json
{
  "capabilities": {
    "provides": [
      {
        "contractId": "sales.orders.on-confirmed",
        "contractVersion": "1.0.0",
        "contractType": "trigger"
      }
    ]
  }
}
```

Expected: REJECT — the frozen manifest `0.1.0` `contractType` enum is
`command`, `query`, `event` only; `trigger` is catalogue-only (02 §2). This is
a manifest fragment, not a catalogue record; the manifest schema is not edited.

### F-06 — undeclared required permission

```json
{
  "catalogueVersion": "0.1.0",
  "id": "authority.f02.sales.orders.archive",
  "technicalName": "salesOrdersArchive",
  "displayName": "Archive sales order",
  "description": "Invalid example: undeclared required permission.",
  "publisher": "AUTHORITY Sales",
  "owner": "Sales",
  "domain": "sales",
  "componentType": "Capability",
  "family": "F02",
  "version": "0.1.0",
  "contractVersion": "0.1.0",
  "status": "DOCUMENTÉ",
  "lifecycleState": "Draft",
  "evidence": ["UNKNOWN — REQUIRES VERIFICATION"],
  "extensions": {
    "security": {
      "requiredPermissions": ["sales.order.archive"],
      "tenantContext": "required"
    }
  }
}
```

Expected: REJECT `PERMISSION_UNDECLARED` — the permission ID is not declared
in the access catalogue (01 §9 rule 11). Declaring a permission never grants
it; the check itself awaits the validator.

### F-07 — `EXISTANT` without evidence

```json
{
  "catalogueVersion": "0.1.0",
  "id": "authority.f02.sales.orders.delete",
  "technicalName": "salesOrdersDelete",
  "displayName": "Delete sales order",
  "description": "Invalid example: EXISTANT without evidence.",
  "publisher": "AUTHORITY Sales",
  "owner": "Sales",
  "domain": "sales",
  "componentType": "Capability",
  "family": "F02",
  "version": "0.1.0",
  "contractVersion": "0.1.0",
  "status": "EXISTANT",
  "lifecycleState": "Draft",
  "evidence": [],
  "extensions": {}
}
```

Expected: REJECT — `EXISTANT` requires at least one concrete evidence
reference (01 §7, §9 rule 6).

### F-08 — executable payload smuggled through metadata

```json
{
  "catalogueVersion": "0.1.0",
  "id": "authority.f02.sales.orders.run",
  "technicalName": "salesOrdersRun",
  "displayName": "Run sales order hook",
  "description": "Invalid example: executable payload field.",
  "publisher": "AUTHORITY Sales",
  "owner": "Sales",
  "domain": "sales",
  "componentType": "Capability",
  "family": "F02",
  "version": "0.1.0",
  "contractVersion": "0.1.0",
  "status": "DOCUMENTÉ",
  "lifecycleState": "Draft",
  "evidence": ["UNKNOWN — REQUIRES VERIFICATION"],
  "extensions": {
    "functional": {
      "purpose": "Invalid example.",
      "script": "process.exit(1)"
    }
  }
}
```

Expected: REJECT — `script` is an unknown key and an executable payload is
prohibited (01 §9 rule 10); the grammar has no executable field.

## 5. Conformance tests (register §11) — status

| # | Test (register §11) | Fixture / design reference | Status on 2026-12-17 |
|---|---|---|---|
| 1 | Reject unknown manifest root and nested properties | F-04 (catalogue analogue); manifest frozen schema | WRITTEN — PASS (test-only 2026-12-17: manifest root/nested mutations and F-04 `UNKNOWN_FIELD`) |
| 2 | Reject a dependency cycle and a self-dependency | 04 §3 | WRITTEN — PASS (test-only 2026-12-17: `DEPENDENCY_CYCLE`, `SELF_DEPENDENCY`) |
| 3 | Reject duplicate capability declarations across providers | 03 §4 `CAPABILITY_AMBIGUOUS` | WRITTEN — PASS (test-only 2026-12-17: `CAPABILITY_AMBIGUOUS`, `OWNERSHIP_CONFLICT`) |
| 4 | Reject an undeclared UI permission | F-06 analogue for `ui` | WRITTEN — PASS (test-only 2026-12-17: manifest `Undeclared UI permission` and catalogue `PERMISSION_UNDECLARED`; the catalogue `ui` block has no permission field) |
| 5 | Reject a capability kind outside command/query/event in the current dialect | F-05 | WRITTEN — PASS (test-only 2026-12-17: F-05 and full manifest with `trigger` rejected; `command`, `query`, `event` accepted) |
| 6 | Reject an oversized descriptor | 01 §3 64 KiB cap proposal | WRITTEN — PASS (test-only 2026-12-17: record over 64 KiB rejected `RECORD_OVERSIZED`) |
| 7 | Reject a catalogue record carrying an unknown metadata family | F-03 | WRITTEN — PASS (test-only 2026-12-17: F-03 rejected `UNKNOWN_EXTENSION_FAMILY`, no partial acceptance) |
| 8 | Prove a catalogue record cannot activate a runtime path | F-04; 03 §7 | WRITTEN — PASS (test-only 2026-12-17: F-04 and unknown `loader`/`route`/`handler`/`activation`/`class`/`entryPoint` fields rejected; validator source is import-free and exposes no load/activate/register/execute/write/parse export) |
| 9 | Prove authorization is evaluated even when entitlement and flag are true | 02 §5; 03 §3 | WRITTEN — PASS (test-only 2026-12-17: reference availability evaluator; Access denial holds state 4, not executable, missing `authorized`, `failure: AUTHORIZATION_DENIED` — twelfth §4 code, design only) |
| 10 | Prove a stale, ambiguous or unhealthy provider never reports available | 03 §4, §5 | WRITTEN — PASS (test-only 2026-12-17: all twelve §4 failure codes exercised on the reference evaluator) |
| 11 | Prove an AI tool call uses the same permission path as a human caller | 02 §6 | WRITTEN — PASS (test-only 2026-12-17: AI record with `ai` block validates; same evaluator result as a human caller for an equal Access decision; denied Access is not executable despite `authorizedTools` and reports `AUTHORIZATION_DENIED`) |
| 12 | Prove an extension cannot widen permissions or data ownership | F-06; 02 §6 | WRITTEN — PASS (test-only 2026-12-17: F-06 `PERMISSION_UNDECLARED`; no grant in the validator result; no `dataOwnership` field or `extensions.dataOwnership` family; `ui.permissions` unknown; manifest resource scope stays tenant/control-plane; `commercial.entitlementRef` never satisfies entitlement) |

All twelve tests are written in `tools/level-c-conformance.test.mjs` and pass
locally (2026-12-17). Tests 9–12 are machine-checked against a test-only
reference model of the seven states and the §4 failure vocabulary embedded in
the test file; they are not a read-model implementation (no projection,
assembler, port or endpoint exists). The repository tool suite ran 370/370
green locally and the frozen manifest schema SHA-256 stayed
`58229fe2fd3699ed3dc278da55305417041494614068b4b7954522b49c56fce7`.

## 6. Level C plan sketch (prepared 2026-12-17 — AUTHORIZED AND EXECUTED 2026-12-17, test-only)

This sketch was prepared on 2026-12-17 as a proposal. Later the same day the
owner gave the separate explicit go naming Level C; the table below is kept as
the authorized scope, followed by the execution outcome.

| Aspect | Proposed scope |
|---|---|
| Deliverables | (1) fail-closed validator for `authority-catalogue-record` `0.1.0` implementing the validation rules of 01 §9 (closed root and nested sets, required envelope fields, enums, twelve families, component types, identifier pattern, UCC kinds, rejection of executable and secret-like content, 64 KiB cap proposal); (2) test-only inert fixture data extracted verbatim from the eight inline records F-01–F-08 of §2–§4 (no runtime loading, no JSON fixture in application paths); (3) the twelve conformance tests of §5 mapped to register §11; (4) a small test runner configuration |
| Proposed location and stack | Node tooling under `tools/` alongside the existing test tooling, with tests declared to the repository tool suite; no new dependency if it can be avoided; no build, deployment or container change |
| Forbidden surface | Manifest `0.1.0` and its schema, the five closed Modulith roots and the approved edge, Access/Audit/session/RLS, backend or frontend application code, endpoints, registry code or runtime loading, any database or migration; the validator is never imported by application runtime code |
| Acceptance criteria | Every fixture produces its expected outcome (F-01 and F-02 structure PASS; F-03–F-08 REJECT with the expected code where stated); twelve of twelve conformance tests pass; negative cases fail closed; manifest checksum unchanged; repository tool suite and documentation checks green with counters updated only as required; remote CI 5/5 |
| Explicitly out of scope | Read-model projection or assembler (03 stays `À CONCEVOIR`), availability port, HTTP surface, storage, production signing or packaging, identifier-length spike (01 §4.1), any change to the dialect contents approved on 2026-12-17 |
| Gate | Separate explicit owner go naming Level C (validator and conformance tests); after implementation the status of each test and fixture is updated from `NOT WRITTEN`/`NOT RUN` with dated evidence |

**Execution outcome (2026-12-17, test-only):**

- **Delivered:** `tools/catalogue-record-validator.mjs` — pure, import-free,
  fail-closed validator (`validateCatalogueRecord`, `validateCatalogue`) for
  dialect `authority-catalogue-record` `0.1.0`, implementing the 01 §9 rules
  with structured error codes (`UNKNOWN_FIELD`, `MISSING_FIELD`,
  `DIALECT_VERSION_UNSUPPORTED`, `INVALID_IDENTIFIER`, `INVALID_VERSION`,
  `INVALID_ENUM`, `UNKNOWN_EXTENSION_FAMILY`, `RECORD_OVERSIZED`,
  `EXISTANT_WITHOUT_EVIDENCE`, `LIFECYCLE_STATE_CONFLICT`,
  `PERMISSION_UNDECLARED`, `OWNERSHIP_CONFLICT`, `CAPABILITY_AMBIGUOUS`,
  `SELF_DEPENDENCY`, `DEPENDENCY_CYCLE`, `PROHIBITED_CONTENT`,
  `MUTATION_PERMISSION_REQUIRED`, `MUTATION_AUDIT_REQUIRED`);
  `tools/level-c-fixtures.mjs` — the eight fixtures F-01–F-08 verbatim as
  test-only data; `tools/level-c-conformance.test.mjs` — the twelve register
  §11 conformance tests, eight fixture tests and thirteen validator unit/guard
  tests (33 tests), declared to the `npm test` script. No new dependency.
- **Gates:** `npm test` 370/370 passing locally; `npm run check:docs` green;
  frozen manifest schema SHA-256 unchanged
  (`58229fe2fd3699ed3dc278da55305417041494614068b4b7954522b49c56fce7`). Remote
  CI result is tracked on the commit.
- **Observations recorded, then resolved by owner-delegated design decisions
  (design only, 2026-12-17):** (a) 01 §6.1 now says "twenty-three" component
  types, aligned on blueprint §5.1, the enumeration and the validator, which
  accepted the twenty-three listed names all along (wording correction of an
  enumeration that already listed twenty-three names); (b) the permission
  declaration check needs an explicit `declaredPermissions` context because no
  access catalogue exists yet — without it the check reports
  `UNKNOWN — REQUIRES VERIFICATION` (F-02); remains an implementation-time
  input; (c) the 03 §4 failure vocabulary now carries a twelfth code,
  `AUTHORIZATION_DENIED`, distinct from `ENTITLEMENT_MISSING`: the test-only
  reference evaluator reports state 4 held, `executable: false`, missing state
  `authorized` and `failure: AUTHORIZATION_DENIED`; (d) the 64 KiB cap is
  enforced by the test-only validator (`RECORD_OVERSIZED`) and an F-02
  structure pass stays `DOCUMENTÉ`, never available or executable.
- **Still open:** no read-model projection, port, runtime validator, schema
  file, registry code, storage or endpoint exists, and none is authorized.
  The owner-delegated design decisions of 2026-12-17 (design only) are
  recorded in 03 §4 (`AUTHORIZATION_DENIED`), 03 §6.4 (assembler placement,
  option A in the existing runtime root), 03 §6.5 (availability composition
  boundary) and 04 §4.1–§4.2 (compatibility tuple format, deprecation window
  and migration-plan record); Level B is recorded as exited at design level
  only (00 §3, §5). The read-model-specific tests of ADR-0029 §9 stay
  `NOT WRITTEN`; no runtime use of the validator is authorized.

## Related documents

- [Level B design overview](00-LEVEL-B-DESIGN-OVERVIEW.md)
- [Catalogue record dialect](01-CATALOGUE-RECORD-DIALECT.md)
- [Universal Capability Contract](02-UNIVERSAL-CAPABILITY-CONTRACT.md)
- [Registry read model](03-REGISTRY-READ-MODEL.md)
- [Dependency and compatibility rules](04-DEPENDENCY-AND-COMPATIBILITY-RULES.md)
- [Extension contract register](../16-GLOBAL-PLATFORM-BLUEPRINT/EXTENSION-CONTRACT-REGISTER.md) §5, §11
- [Module manifest schema](../14-TEMPLATES/MODULE-MANIFEST.schema.json)
- [ADR-0030 — Catalogue and UCC dialect](../adr/ADR-0030-catalogue-ucc-separation.md)
