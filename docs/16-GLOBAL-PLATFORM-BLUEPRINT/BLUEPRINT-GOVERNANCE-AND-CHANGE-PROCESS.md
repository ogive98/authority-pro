# Blueprint Governance and Change Process

**Decision status:** PROPOSED procedures. Nothing here changes an approved rule;
it binds the global blueprint to the existing governance rather than replacing
it.

**Delivery status:** Documentation only. No code, migration, dependency, CI
configuration, release or deployment is produced by this document.

**Authority order** (highest first):

1. Owner decisions recorded in this repository.
2. Accepted ADRs.
3. [Platform Constitution](../00-GOVERNANCE/PLATFORM-CONSTITUTION.md).
4. [Architecture Governance](../00-GOVERNANCE/ARCHITECTURE-GOVERNANCE.md).
5. [Versioning and Compatibility](../00-GOVERNANCE/VERSIONING-AND-COMPATIBILITY.md).
6. [MVP Boundaries](../13-IMPLEMENTATION/MVP-BOUNDARIES.md).
7. Founding [master blueprint](../MASTER-BLUEPRINT.md) and Phase 2 target
   documents.
8. This dossier, including the [global blueprint](MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md).

A lower level never overrides a higher level. Where this dossier contradicts a
constitution rule or an accepted ADR, the higher rule wins and the contradiction
is recorded as an open issue instead of being silently resolved.

## 1. Purpose

The global blueprint describes 52 business modules, 15 primary builders, 6
studio views, 64 engine responsibilities, portals, packs, marketplace and AI. It
is a catalogue and an intent, not an approved implementation plan. This process
defines how any item moves from catalogue entry to approved and then implemented
design without rewriting existing components or breaking the closed foundation.

## 2. Definitions

- **Catalogue entry:** a named capability in the status matrix with an owner,
  status and evidence reference. It is not approved design.
- **Proposal:** a written design with scope, contracts, data, risks and evidence.
- **Registration:** recording a proposal in this dossier with an ID.
- **Approval:** an owner decision, normally expressed by an accepted ADR and,
  for N0 changes, an explicit owner confirmation.
- **Availability:** a runtime fact assembled from validated, compatible and
  healthy inputs. It is never a permission or entitlement.
- **Evidence level:** the recorded proof attached to a claim (see §9).

## 3. Change classes

The existing governance levels apply unchanged. This dossier adds the blueprint
view:

| Class | Examples | Required approval |
|---|---|---|
| N0 | Constitution principle, security invariant, approved ownership, production deployment, destructive migration, secret handling, release, shared-remote push | Owner explicit confirmation plus ADR |
| N1 | New module boundary, new contract version, new dependency edge, schema change, new runtime engine, new external integration | ADR, owner review, evidence |
| N2 | Internal refactor within an approved boundary, documentation updates, tests, bounded additive code behind a disabled flag | Reviewer approval and evidence; no owner gate unless N0/N1 |

Any work that adds business modules, builders, engines, AI, marketplace,
connectors, portals or packs is N1 at minimum. Anything that would change
authentication, authorization, audit, tenancy isolation, secrets, backup or
release is N0.

## 4. Lifecycle of one capability

```
CATALOGUED
  -> PROPOSED (design written)
  -> REGISTERED (ID assigned in this dossier)
  -> APPROVED (ADR accepted; owner confirmation when N0/N1)
  -> IMPLEMENTED (bounded code, feature flag off by default)
  -> EVIDENCED (tests, acceptance, documentation updated)
  -> AVAILABLE (runtime readiness, not yet authorized)
  -> ENABLED (tenant scope, entitled)
  -> DEPRECATED (replacement named, window set)
  -> RETIRED (consumers drained, data policy applied)
```

No step may be skipped. A capability cannot be `AVAILABLE` before `EVIDENCED`,
cannot be `ENABLED` without entitlement, and cannot be `RETIRED` while consumers
remain or while a legal hold applies. Status labels in the
[status matrix](GLOBAL-CAPABILITY-STATUS-MATRIX.md) are the evidence vocabulary
`EXISTANT`, `DOCUMENTÉ`, `À CONCEVOIR`, `FUTUR`, plus
`UNKNOWN — REQUIRES VERIFICATION`. They are not lifecycle states; §5 maps them.

## 5. Status to lifecycle mapping

| Matrix status | Lifecycle position | What it proves | What it does not prove |
|---|---|---|---|
| `EXISTANT` | IMPLEMENTED or later | Code or record observed at the baseline | Approval, availability, entitlement |
| `DOCUMENTÉ` | CATALOGUED or PROPOSED | A rule or design is written | Implementation |
| `À CONCEVOIR` | CATALOGUED | Named need with no design yet | Any contract |
| `FUTUR` | CATALOGUED | Deliberately out of current scope | Any timeline |
| `UNKNOWN — REQUIRES VERIFICATION` | Unclassified | A claim exists without evidence | Anything |

A status change requires the evidence listed in §9 for the new status.
Downgrading a status is a normal event and must keep the historical evidence.

## 6. Proposal requirements

Every proposal for a catalogue item states:

1. The exact capability ID and its owner.
2. The problem and the excluded scope.
3. Contracts added or changed, with exact versions.
4. Data owned, schema owner and migration path.
5. Dependencies added and direction; confirmation there are no cycles.
6. Security: authentication, authorization, tenancy, secrets, audit.
7. Failure modes, idempotency and unknown-outcome handling.
8. Operational impact: health, logs, metrics, backup, recovery.
9. Compatibility and deprecation of anything replaced.
10. Evidence plan: the tests and acceptance that will prove it.
11. Explicit confirmation that no existing behavior changes unless the ADR says
    so and the owner approved it.

A proposal that cannot answer points 3, 4, 5 and 10 is not ready for
registration.

## 7. Contract change process

1. Contracts are versioned and exact. No floating `latest` in a provider or
   consumer.
2. Adding an optional field to a request or response is a minor change only if
   the existing compatibility rules allow it. Removing or renaming a field,
   changing a type, tightening a validation rule or changing an error code is a
   breaking change.
3. A breaking change requires a new major contract, a deprecation window and a
   migration path for every consumer.
4. The frozen module manifest `0.1.0` is not edited in place. A new catalogue
   dialect, if approved, is a separate version and does not reinterpret
   historical manifests.
5. An HTTP contract change requires an updated OpenAPI document and matching
   tests. A manifest change requires schema, valid and invalid fixtures and
   validation tests updated together.
6. No contract is deployed to production before it is exercised in an isolated
   environment with the exact version.

## 8. Ownership change process

Ownership moves only through an ADR. The procedure:

1. State the current owner and the evidence.
2. State the new owner and why single-owner discipline fails today.
3. List every fact, table, descriptor and projection that moves.
4. Define a transition with both owners prevented from double-writing.
5. Define the migration and its reversibility.
6. Define the validation that proves no consumer reads the old authority.
7. Remove the old writer only after the new path is evidenced.

Until step 7 completes, the old authority remains the only writer. A "read
model" that accepts writes is a second authority and is rejected.

## 9. Evidence rules

| Evidence | Applies to | Minimum content |
|---|---|---|
| Documented | `DOCUMENTÉ` | File and section, author, date, decision status |
| Implemented | `EXISTANT` | File path, commit, tests that exercise it |
| Qualified | Availability | Test run, environment, exact revision, CI run |
| Accepted | Approval | ADR number and owner decision date |
| Remote green | CI claim | Workflow run ID and `gh run watch` result |

Rules:

1. A tool output is not an acceptance. Local green is not remote green.
2. A deferred drill is not a partial proof; it is `REPORTÉ`.
3. A claim without a path, revision or run is
   `UNKNOWN — REQUIRES VERIFICATION`.
4. Evidence names the exact version. `main` is not a version.
5. Screenshots and captured outputs are real, not mockups.
6. Evidence is never edited to match a newer claim; a new entry is appended.

## 10. Synchronization across documents

A single change may affect several documents. Update them together in one
change set:

1. This dossier's matrix and register.
2. Phase 2 blueprint, contracts and ownership documents.
3. `CURRENT-STATE.md` and `IMPLEMENTATION-EVIDENCE-MATRIX.md` counters and
   claims.
4. `docs/README.md` index for any new file.
5. Root `README.md` for backend test counts when they change.
6. ADRs for any decision.

`npm run check:docs` must pass after synchronization. The validator checks
links, anchors, document counts, link counts, Mermaid diagrams, backend test
counts, tooling test counts and CI anchors. A green local run is not a remote
claim.

## 11. Relationship to ADRs

- An architectural decision is recorded as an ADR before implementation.
- The global blueprint is not an ADR. It supplies candidate decisions.
- A proposed decision moves to an ADR only with scope, alternatives, risk and
  consequences.
- ADRs are append-only. A changed decision is a new ADR that supersedes the
  previous one; the previous ADR keeps its history.
- The ADR index and this dossier must not disagree on accepted decisions.

## 12. Change control for this dossier

The dossier is documentation. It can be edited within N2 for wording, links,
counts and classifications that remain within existing evidence. It requires N1
approval to:

- Add or reclassify a capability status using new evidence.
- Add a new ownership row or move an owner.
- Add a proposed ADR or change its scope.
- Change a boundary statement.
- Change the status vocabulary.

It requires N0 approval to:

- Claim any component is implemented, available or accepted when it is not.
- Change a security invariant, tenancy rule or audit rule.
- State that the main database is qualified.

## 13. Validation checklist before closing a change set

1. Every new file is linked from `docs/README.md`.
2. Every link resolves; every anchor exists.
3. Counters match actual documents, links and diagrams.
4. Backend and tooling test counts agree across the declaring files.
5. CI anchors reference the qualified revision and agree.
6. No secret, token, password or passphrase is present.
7. No code, migration or dependency changed for a documentation-only change.
8. The status matrix has four principal statuses, plus the unclassified marker.
9. Every `EXISTANT` row cites a path or a revision.
10. Every open conflict is recorded, not hidden.
11. `npm run check:docs` reports zero errors.
12. The remote workflow is green before any remote claim; local is not enough.

## 14. Prohibited in this phase

- Implementing business modules, builders, engines, portals, marketplace or AI.
- Hot-loading third-party executable code.
- Editing manifest `0.1.0` to fit the catalogue.
- Creating a second scheduler, event producer, authorization path or audit
  ledger.
- Changing the main database qualification claim.
- Committing, pushing, releasing or deploying without explicit owner request.
- Running the deferred H09 drill.

## 15. Related documents

- [Global capability status matrix](GLOBAL-CAPABILITY-STATUS-MATRIX.md)
- [Platform ownership and dependency matrix](PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md)
- [Extension contract register](EXTENSION-CONTRACT-REGISTER.md)
- [Source register](SOURCES/SOURCE-REGISTER.md)
- [Platform Constitution](../00-GOVERNANCE/PLATFORM-CONSTITUTION.md)
- [Architecture Governance](../00-GOVERNANCE/ARCHITECTURE-GOVERNANCE.md)
- [Versioning and Compatibility](../00-GOVERNANCE/VERSIONING-AND-COMPATIBILITY.md)
- [Current state](../15-FOUNDATION-9.5/CURRENT-STATE.md)
