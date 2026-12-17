# Inert fixtures — approved illustrative design (not machine-validated)

**Decision status:** ILLUSTRATIVE DESIGN APPROVED (design only) 2026-12-17 —
prepared 2026-12-16 as illustrative fixture proposals under
[ADR-0030](../adr/ADR-0030-catalogue-ucc-separation.md). The approval covers
the illustrative design only; it authorizes no validator, runner, test or
fixture file.  
**Delivery status:** DESIGN DOCUMENT ONLY. No `.json` fixture file is added to
the repository; every record below is inline text for review. No validator,
runner or test exists. Every fixture is **manually reviewed only** and its
expected outcome is a proposal, not a machine-checked result.  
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

Machine validation of these fixtures is Level C work and needs a separate
owner authorization. Status on 2026-12-17: illustrative design approved as
design only, manual review only, machine validation `NOT RUN`, no Level C
authorization.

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
| 1 | Reject unknown manifest root and nested properties | F-04 (catalogue analogue); manifest frozen schema | NOT WRITTEN |
| 2 | Reject a dependency cycle and a self-dependency | 04 §3 | NOT WRITTEN |
| 3 | Reject duplicate capability declarations across providers | 03 §4 `CAPABILITY_AMBIGUOUS` | NOT WRITTEN |
| 4 | Reject an undeclared UI permission | F-06 analogue for `ui` | NOT WRITTEN |
| 5 | Reject a capability kind outside command/query/event in the current dialect | F-05 | NOT WRITTEN |
| 6 | Reject an oversized descriptor | 01 §3 64 KiB cap proposal | NOT WRITTEN |
| 7 | Reject a catalogue record carrying an unknown metadata family | F-03 | NOT WRITTEN |
| 8 | Prove a catalogue record cannot activate a runtime path | F-04; 03 §7 | NOT WRITTEN |
| 9 | Prove authorization is evaluated even when entitlement and flag are true | 02 §5; 03 §3 | NOT WRITTEN |
| 10 | Prove a stale, ambiguous or unhealthy provider never reports available | 03 §4, §5 | NOT WRITTEN |
| 11 | Prove an AI tool call uses the same permission path as a human caller | 02 §6 | NOT WRITTEN |
| 12 | Prove an extension cannot widen permissions or data ownership | F-06; 02 §6 | NOT WRITTEN |

None is executed; none is machine-validated. Writing and running them is
Level C work requiring explicit owner authorization; the design-baseline
approval of 2026-12-17 does not authorize it.

## 6. Level C plan sketch (prepared 2026-12-17 — NOT AUTHORIZED)

This is a plan sketch only. No validator, test, runner or fixture file exists
and nothing below is authorized until a separate explicit owner go.

| Aspect | Proposed scope |
|---|---|
| Deliverables | (1) fail-closed validator for `authority-catalogue-record` `0.1.0` implementing the validation rules of 01 §9 (closed root and nested sets, required envelope fields, enums, twelve families, component types, identifier pattern, UCC kinds, rejection of executable and secret-like content, 64 KiB cap proposal); (2) test-only inert fixture data extracted verbatim from the eight inline records F-01–F-08 of §2–§4 (no runtime loading, no JSON fixture in application paths); (3) the twelve conformance tests of §5 mapped to register §11; (4) a small test runner configuration |
| Proposed location and stack | Node tooling under `tools/` alongside the existing test tooling, with tests declared to the repository tool suite; no new dependency if it can be avoided; no build, deployment or container change |
| Forbidden surface | Manifest `0.1.0` and its schema, the five closed Modulith roots and the approved edge, Access/Audit/session/RLS, backend or frontend application code, endpoints, registry code or runtime loading, any database or migration; the validator is never imported by application runtime code |
| Acceptance criteria | Every fixture produces its expected outcome (F-01 and F-02 structure PASS; F-03–F-08 REJECT with the expected code where stated); twelve of twelve conformance tests pass; negative cases fail closed; manifest checksum unchanged; repository tool suite and documentation checks green with counters updated only as required; remote CI 5/5 |
| Explicitly out of scope | Read-model projection or assembler (03 stays `À CONCEVOIR`), availability port, HTTP surface, storage, production signing or packaging, identifier-length spike (01 §4.1), any change to the dialect contents approved on 2026-12-17 |
| Gate | Separate explicit owner go naming Level C (validator and conformance tests); after implementation the status of each test and fixture is updated from `NOT WRITTEN`/`NOT RUN` with dated evidence |

## Related documents

- [Level B design overview](00-LEVEL-B-DESIGN-OVERVIEW.md)
- [Catalogue record dialect](01-CATALOGUE-RECORD-DIALECT.md)
- [Universal Capability Contract](02-UNIVERSAL-CAPABILITY-CONTRACT.md)
- [Registry read model](03-REGISTRY-READ-MODEL.md)
- [Dependency and compatibility rules](04-DEPENDENCY-AND-COMPATIBILITY-RULES.md)
- [Extension contract register](../16-GLOBAL-PLATFORM-BLUEPRINT/EXTENSION-CONTRACT-REGISTER.md) §5, §11
- [Module manifest schema](../14-TEMPLATES/MODULE-MANIFEST.schema.json)
- [ADR-0030 — Catalogue and UCC dialect](../adr/ADR-0030-catalogue-ucc-separation.md)
