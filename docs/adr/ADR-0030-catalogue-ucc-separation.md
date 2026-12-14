# ADR-0030 — Separate catalogue and UCC dialect; manifest 0.1.0 untouched

**Decision status:** APPROVED 2026-12-14 — the owner selected option A.  
**Capability status:** NOT IMPLEMENTED — no catalogue schema, validator, fixture or
UCC record exists.  
**Proposal date:** 2026-12-14.  
**Proposal owner:** Architecture governance maintainers.  
**Decision authority:** Project owner (N1 architecture, approved 2026-12-14).  
**Governance level:** N1.  
**Source principles:** [Global blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md) §6.4, §7
and §21; [extension contract register](../16-GLOBAL-PLATFORM-BLUEPRINT/EXTENSION-CONTRACT-REGISTER.md) §4.1, §5 and §6;
[Versioning and Compatibility](../00-GOVERNANCE/VERSIONING-AND-COMPATIBILITY.md).  
**Related decisions:** [ADR-0029](ADR-0029-registry-consolidation.md) (read model this
dialect feeds); [ADR-0008](ADR-0008-plugin-runtime.md) and
[ADR-0009](ADR-0009-script-engine.md) (no hot-loaded code or DSL). This ADR does not
reinterpret manifest `0.1.0`.  
**Dependencies:** Frozen eleven-field manifest `0.1.0` and its fixtures; Phase 2
[contract catalogue](../15-FOUNDATION-9.5/phase-2/02-CONTRACT-CATALOGUE.md); the proposed
registry boundary in ADR-0029.  
**Approval evidence:** Owner selected option A in the working session on 2026-12-14
(explicit confirmation of ADR-0030–ADR-0034 as a set).

## 1. Context and problem

The global blueprint requires fourteen metadata families and a Universal
Capability Contract with sixteen required facts per executable capability. The
delivered module manifest is frozen at eleven fields, exactly three capability
kinds (`command`, `query`, `event`) and exact three-part versions. The
fourteen families cannot be represented in `0.1.0`, and adding fields in place
would break the freeze, its fixtures and every existing validation test. A
decision is needed before any Level B work so that metadata is not smuggled
into existing fields or hidden in custom properties.

## 2. Scope, non-scope and ownership

In scope: the existence, shape and binding rules of a separate catalogue record
and its relationship to the UCC, the untouched status of manifest `0.1.0`, and
the fail-closed validation rules.

Out of scope: implementation, schema files, validators, endpoints, storage,
runtime loading, installation, authorization, and the fourteen families'
concrete field grammar. The catalogue record is discovery metadata only.

Owners: Runtime assembles the read model (ADR-0029); contract owners own schema
and exact versions; Access owns permissions; the future Licensing owner owns
commercial metadata; no owner is allowed to make the catalogue executable.

## 3. Options and trade-offs

### Option A — Separate, versioned catalogue record (recommended)

A new dialect, proposed name `authority-catalogue-record`, versioned
independently of the manifest, describing components and their fourteen
metadata families as extensions. It is never runtime-loadable and never an
authorization source.

Benefits: preserves the frozen manifest; one validator for catalogue records;
the fourteen families have a home without schema churn; the UCC can reference
exact contract versions. Costs: a second schema to version and test; two
records (manifest and catalogue) must be cross-checked during Level B/C.

### Option B — Extend the module manifest to a new version 0.2.0 now

Benefits: one descriptor. Costs: breaks the freeze; requires migration,
fixtures and compatibility evidence immediately; conflates installation
identity with catalogue metadata; later family changes force repeated major
versions.

### Option C — No schema; documentation only

Benefits: no new artifact. Costs: Level B cannot start; the metadata model
remains prose; every future implementation invents its own format.

## 4. Proposed decision and reasons

Adopt **Option A**, with these binding constraints:

1. The catalogue record is a separate dialect with its own version, independent
   of manifest `0.1.0`; `0.1.0` is not edited, re-interpreted or extended.
2. The record is discovery metadata only: it cannot be activated by any runtime
   path, cannot grant permission, entitlement or installation, and cannot
   reference remote or executable payloads.
3. Unknown fields, unknown families and unknown component types are rejected
   by a catalogue validator; validation fails closed.
4. The UCC is expressed as catalogue record content referencing exact contract
   versions. Command, query and event remain the only manifest-representable
   kinds; trigger, condition, transformation and AI tool stay catalogue-only
   until a separately approved dialect exists.
5. Capability identifiers use the documented namespace, but the five-segment
   form's compatibility with the current manifest length limit is
   `UNKNOWN — REQUIRES VERIFICATION` and must be measured by a spike before
   adoption.
6. The twelve conformance tests listed in the extension contract register §11
   are the acceptance basis; none is written or executed by this decision.

Measurable disqualifiers: any change to manifest `0.1.0`; any catalogue field
that becomes a permission or activation flag; any executable payload or remote
code reference; adoption without the identifier-length spike result.

## 5. Interfaces, contracts and data impact

Proposed envelope: `catalogueVersion`, `id`, `componentType`, `family`,
`owner`, `status`, `evidence`, `extensions`. The fourteen families are
category-specific extension blocks. Status uses the four principal statuses
plus `UNKNOWN — REQUIRES VERIFICATION`. No business data, secrets, credentials
or tenant payloads. Contract references carry exact versions. No manifest
field, fixture or migration changes for this decision.

## 6. Security and privacy review

Abuse cases: smuggling executable content through metadata; using a catalogue
entry to bypass Access; encoding secrets in descriptive fields; a commercial
field widening entitlement. Controls: strict schema with unknown-field
rejection; no executable references; no secret fields; validation before any
consumption; registration never authorizes. The catalogue is not an
authorization boundary and does not introduce an RLS bypass.

## 7. Failure, recovery and operational consequences

Invalid or unknown content is rejected, never partially accepted. A record
without implementation evidence remains `DOCUMENTÉ` and can never report
availability. Because the catalogue owns no runtime data, recovery is a rebuild
from provider sources; there is no restore path to design. A validator outage
fails closed and yields no discovery.

## 8. Observability

Validation outcomes (accepted, rejected by reason category), unknown-field
counts and identifier-length failures, without payloads. No user, tenant or
correlation identifier as a metric label.

## 9. Tests, acceptance criteria and evidence

Not executed — capability NOT IMPLEMENTED. Required before Level C: the twelve
conformance tests from the register §11; valid and invalid catalogue fixtures;
the identifier-length spike; a test proving a catalogue record cannot activate
a runtime path; and a test proving authorization is evaluated even when
entitlement and flag are true. Results must be recorded before any status claim.

## 10. Migration, rollout and reversal

Additive only, behind a disabled flag, after Foundation 9.5 closure and an
explicit owner go. No migration changes `0.1.0`. Reversal leaves the manifest,
its fixtures and the L06 catalogue untouched and discards only the new dialect.

## 11. Decision and approval record

- **Decision date:** 2026-12-14.
- **Approver:** Project owner (session instruction "Option A partout").
- **Scope approved:** option A — a separate, versioned catalogue record feeds the
  ADR-0029 read model; manifest `0.1.0` stays frozen.
- **Open items:** dialect version number; storage and validator location; the
  identifier-length spike.
- **Not authorized by this record:** any implementation, schema, migration,
  endpoint, deployment or manifest change.

## Related documents

- [Global blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md)
- [Extension contract register](../16-GLOBAL-PLATFORM-BLUEPRINT/EXTENSION-CONTRACT-REGISTER.md)
- [Global capability status matrix](../16-GLOBAL-PLATFORM-BLUEPRINT/GLOBAL-CAPABILITY-STATUS-MATRIX.md)
- [ADR-0029 — Registry consolidation](ADR-0029-registry-consolidation.md)
- [Module manifest schema](../14-TEMPLATES/MODULE-MANIFEST.schema.json)
- [Phase 2 contract catalogue](../15-FOUNDATION-9.5/phase-2/02-CONTRACT-CATALOGUE.md)
- [Versioning and Compatibility](../00-GOVERNANCE/VERSIONING-AND-COMPATIBILITY.md)
