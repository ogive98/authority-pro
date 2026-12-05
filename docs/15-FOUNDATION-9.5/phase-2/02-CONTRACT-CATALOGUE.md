# Phase 2 — Contract Catalogue

**Decision status:** PROPOSED envelopes and future compatibility rules; the ten endpoint descriptions reflect source at `7e93b02` (2026-12-04), with each implemented slice retaining its own approval.
**Delivery status:** The `/api/v1` endpoints and frozen module descriptor exist. Future specialized contracts below remain design proposals, not new APIs, exports or an adopted manifest dialect.
**Document validation status:** DRAFT.

## 1. Sources of truth

- Machine-readable observed contract: [OpenAPI 0.1.0](openapi/authority-pro-v1.yaml).
- Error envelope: RFC 9457 `application/problem+json`, identical shape for all failures.
- Session: cookie `AUTHORITY_PRO_SESSION`, HttpOnly, SameSite Lax, 30 minutes idle,
  8 hours absolute, maximum three concurrent sessions.
- CSRF: readable `XSRF-TOKEN` cookie plus `X-XSRF-TOKEN` header on unsafe methods.

## 2. Error catalogue

| Code | HTTP | Type suffix | Meaning |
|---|---:|---|---|
| AUTHENTICATION_REQUIRED | 401 | authentication-required | No valid session |
| SESSION_EXPIRED | 401 | session-expired | Session or profile no longer valid |
| AUTHORIZATION_DENIED | 403 | authorization-denied | Authenticated but not permitted |
| CSRF_REJECTED | 403 | csrf-rejected | Missing or invalid CSRF header |
| AUTHENTICATION_THROTTLED | 429 | authentication-throttled | Source blocked after repeated failures |
| SCOPE_INVALID | 400 or 403 | scope-invalid | Missing/malformed selector; status differs by endpoint |
| SESSION_STORE_UNAVAILABLE | 503 | session-store-unavailable | Session persistence failure |
| SESSION_NOT_FOUND | 404 | session-not-found | Reference does not belong to the caller |
| SESSION_CURRENT | 409 | session-current | Reference designates the caller's current session |
| ACCESS_UNAVAILABLE | 503 | access-unavailable | Authorization store failure |
| INVENTORY_UNAVAILABLE | 503 | inventory-unavailable | Catalogue or authorization failure |
| AUDIT_QUERY_INVALID | 400 | audit-query-invalid | Invalid filter, cursor or limit |
| AUDIT_UNAVAILABLE | 503 | audit-unavailable | Audit store failure |

Every problem carries `code`, `instance` (`urn:uuid:...`) and a 32-hex `traceId`. No
SQL, class name, stack trace or rejected input value may appear. `SCOPE_INVALID` is 400
on bootstrap/audit and 403 on authentication-chain refusals; this is an observed
inconsistency to resolve in Phase 3, not a documented target.

## 3. Endpoint contracts

| Operation | Auth | Scope headers | Success | Principal failure modes |
|---|---|---|---|---|
| GET `/api/v1/auth/csrf` | none | none | 204 | none observed |
| POST `/api/v1/auth/login` | none | none | 204 | 400, 401, 403 CSRF, 429, 503 |
| POST `/api/v1/auth/logout` | session | none | 204 | 401, 403 CSRF |
| GET `/api/v1/auth/sessions` | session | none | 200 `{sessions[]}` | 401, 503 |
| POST `/api/v1/auth/sessions/revoke` | session | none | 200 `{revoked:1}` | 400, 401, 403 CSRF, 404, 409, 503 |
| POST `/api/v1/auth/sessions/revoke-others` | session | none | 200 `{revoked}` | 401, 403 CSRF, 503 |
| GET `/api/v1/auth/me` | session | none | 200 profile | 401, 503 |
| GET `/api/v1/access/bootstrap` | session | tenant required; company optional; site rejected | 200 bootstrap | 400, 401, 403, 503 |
| GET `/api/v1/platform/inventory` | session | none | 200 inventory | 401, 403, 503 |
| GET `/api/v1/audit/tenant-records` | session | tenant required; company optional; site rejected | 200 page | 400, 401, 403, 503 |

Payload shapes are in the OpenAPI file; the request/response records in code remain the
normative implementation until generated types are introduced.

## 4. Envelope for future commands, queries, events and jobs

Where a transport needs metadata, it carries: `contractId`, `contractVersion`,
`correlationId`, `causationId`, `operationId`, `actorId` or explicit system actor,
optional tenant scope, occurred/received timestamps, trace context and an idempotency
key for retryable state changes. HTTP may carry the correlation id in a header; the
frontend and backend currently use a request-scoped correlation id for logs only.

## 5. Versioning and compatibility

1. `/api/v1` is the only public version; additive fields are allowed, removals and
   semantic changes require a new version or an expand/contract migration.
2. Error codes are part of the contract; renaming a code is breaking.
3. Permission codes are contract identifiers; removal requires consumer review.
4. The OpenAPI file is validated against observed responses in tests before any
   generated client is adopted.
5. No client may depend on field order or on absence of unknown fields.

## 6. Idempotency

- Reads are naturally idempotent and non-cacheable (`no-store`).
- Login creates a session per call; repeating it is allowed and subject to the session
  cap.
- Logout is safe to repeat but is not guaranteed 204 once unauthenticated.
- Future mutating operations must define an idempotency key before implementation.

## 7. Contract tests required

- Schema validation of every 2xx and problem response against the OpenAPI file.
- A deliberately invalid request rejected with the documented code.
- A stale session producing SESSION_EXPIRED, not AUTHENTICATION_REQUIRED, when the
  cookie is presented.
- CSRF rejection exercised for every unsafe method.
- Cursor paging with an invalid cursor producing AUDIT_QUERY_INVALID.

## 8. Universal contracts proposal — 2026-12-04

**PROPOSED, not a change to the frozen `0.1.0` manifest, current endpoints or
Modulith exports.** Each contract remains small and provider-owned. Common metadata
is composable; no universal payload or shared mutable business model is introduced.

### Common review requirements

Every selected contract must declare stable identity and contract version, an owned
bounded request/result schema, deterministic validation, a closed error vocabulary,
current server-side authorization, required tenant/company context (or explicit
control-plane scope), observability without secret payloads, and an evolution policy.
Control-plane scope grants no tenant-data bypass. Optional fields and backward-compatible
changes require consumer fixtures; incompatible meaning/schema needs a new version,
deprecation window and reviewed migration. Artifact/module/schema/contract versions
are distinct. Unknown or stale authorization and compatibility fail closed.

Reads need no mutation key. Retryable writes define an idempotency scope, lifetime
and request fingerprint; changed payloads conflict, concurrent equals have one
committed effect, and replay rechecks current authority before exposing a prior
result. Critical local state/result/audit must commit together. Cross-owner or external
effects use explicit pending/partial/unknown outcomes and reconciliation, not a
universal transaction or exactly-once promise. Event delivery is not audit storage.

### Specialized contract minimums

| Contract | Owner / current status | Proposed schema and invariants | Errors, authorization and idempotency boundary |
|---|---|---|---|
| Module Descriptor | Runtime; IMPLEMENTED bounded eleven-field `0.1.0` | Identity/version, compiled first-party execution, exact dependencies, provided/required capabilities, declared permissions, owned resources, static UI contributions; reuse current JSON Schema | Malformed/duplicate/unknown field, cycle, missing provider or version mismatch refuses catalogue; declaration never grants rights; deterministic read, no mutation key |
| Capability Descriptor | Provider + Runtime projection; PARTIAL | Capability ID/version/type, input/output schema references, owner/provider version, permission/entitlement requirements, supported profiles, observed availability/revision/freshness | Unknown/unavailable/incompatible/stale blocks invocation; permission checked both on discovery and use; idempotency comes from selected operation, not registry metadata |
| Extension Descriptor | Extension owner; PROPOSED | ID/version, extension-point ID/version, package/provenance/signature reference, required capabilities, permissions, data/UI contribution and execution/isolation/resource requirements | Untrusted/unsupported/over-budget refuses admission; no URL fetch or code execution while parsing; installation uses Lifecycle contract |
| Command | Provider; PARTIAL typed calls, universal envelope proposed | Command ID/version, bounded input/result, actor/scope, expected resource revision, operation/correlation IDs, opted-in idempotency key/fingerprint | Validation/denied/not-found/conflict/unavailable/unknown-result; authorize current actor/resource at first execution and replay; state/result/critical audit atomic within owner |
| Query | Provider; PARTIAL | Query ID/version, scoped filters/projection, bounded page size and opaque cursor, consistency/freshness and response schema | Invalid cursor/filter, denied/unavailable; field/tenant filtering server-side, no mutation; stale projection cannot authorize later writes |
| Event | Producer + consumer; DOCUMENTED ONLY | Event ID/type/version, producer, occurred time, actor or system attribution, scope, correlation/causation/operation IDs, bounded fact schema and ordering key when required | Unsupported version/schema, duplicate, authorization loss and poison payload have explicit outcomes; transactional publication, inbox dedup and bounded retries/DLQ need qualification before delivery claims |
| Policy | Access and resource owner; PARTIAL | Policy ID/version, permitted contextual inputs, effect/reason, decision revision and scope; distinguish permission, entitlement and resource budget | Missing/stale policy denies; protected policy changes require permission/revision/audit and retry semantics; decision read has no effect key |
| Configuration | Definition owner; PARTIAL technical settings | Definition ID/version, value schema, environment/global/tenant/module/user scope, precedence, expected revision, secret reference, preview diff and compatible rollback target | Invalid scope/value/conflict/unauthorized/unavailable; preview has no effects; apply revalidates exact revision with audited idempotent change identity |
| Data | Data owner; PARTIAL | Dataset/entity ID/version, schema/attributes/relationships/index metadata, ownership, scoped read/write contracts, migration compatibility, change cursor and retention/export restrictions | No cross-owner table access; migrations and bulk effects separately gated; stale revision/cursor and incompatible schema refuse; sync/import dedup owned by receiving operation |
| Lifecycle | Runtime coordination + provider hooks; DOCUMENTED ONLY | Operation ID/version, target package/version, expected state, dependencies, compatibility, drain/health checks, migration and recovery plan; install/activate/deactivate/update/rollback transitions | Invalid transition, dependency/permission/health conflict and incompatible rollback block before activation; stable operation identity resumes only authorized unfinished steps; never silently deletes owned data |
| Integration | Adapter owner; DOCUMENTED ONLY specialized contract | Connector ID/version, allowlisted endpoint/protocol, scoped credential reference, request/event mapping, timeout/rate/response bounds, health and external-effect semantics | Deny unsupported destination/SSRF, unauthorized scope, malformed/oversized payload; retry only safe/idempotent effects, unknown acknowledgements require reconciliation |
| Health | Provider + Runtime; PARTIAL probes | Capability/provider ID/version, observation time/revision, bounded ready/degraded/unavailable reason, dependency checks, freshness window | Absent/stale health is unknown, never healthy; protected detail reads, no credentials; health observation cannot activate a capability or override authorization |
| Version Compatibility | Contract/provider owners; PARTIAL exact-version checks | Platform/module/contract/schema/profile tuples, explicit supported versions and tested consumer matrix, deprecation and migration/rollback window | Unsupported or untested tuple is not compatible by default; exact-version baseline retained until approved dialect evolution; read-only decision, reproducible fixtures |

### Formats, verification and implementation sequence

Use OpenAPI for external HTTP, JSON Schema for JSON descriptors, and typed internal
interfaces/value types with explicit schema references where serialization exists.
A format is not a transport bus. Current OpenAPI CI compares only paths/methods,
not payload schemas, response codes or compatibility. Add negative response/schema
fixtures and reproducible generation before claiming generated-client conformance.
Generation must pin tool versions and inputs; identical inputs produce identical
artifacts without network discovery or environment secrets.

Current semantic manifest validation checks exact versions, provider uniqueness,
declared dependencies, cycles and command/query/event type matching: since 2026-12-05 a
same-ID/same-version provider with a different type is refused. All five delivered
manifests have empty capability lists, so no nonempty provider has been exercised.
Identity's resource descriptor omitted V6 `login_throttle`; it was reconciled and pinned
by a catalogue test on 2026-12-05, without a live schema-to-manifest check. Neither
repair authorizes a new dialect or export.

Recommended sequence: repair existing validation/ownership discrepancies; review a
minimal capability-availability projection and its freshness/security semantics;
qualify one inert provider/consumer contract; then select only lifecycle/event/workflow
contracts required by an approved consumer. P6/P7 remain gated; a table here is not an
executable schema, SDK, engine or approved public API.

## Related documents

- [OpenAPI observed contract](openapi/authority-pro-v1.yaml)
- [Module ownership matrix](01-MODULE-OWNERSHIP-MATRIX.md)
- [Frontend/API map](06-FRONTEND-API-MAP.md)
