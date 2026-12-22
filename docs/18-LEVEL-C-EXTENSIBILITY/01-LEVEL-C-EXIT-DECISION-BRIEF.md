# Level C exit — owner decision brief

**Decision status:** OWNER DECISION RECORDED 2026-12-22 — option A: Level C is
recorded as exited at bounded-implementation level with the named limits of §3
(see the owner decision at the end of §4); options B and C stay unselected.
**Delivery status:** PREPARED from dated evidence only. No code, key ceremony,
real key, anchor, signature, signed artefact, approval record, ledger entry,
database, container, migration or CI action was performed for this brief or for
the decision.
**Document validation status:** local documentation validation green after this
brief was added (0 errors); validation is local only, the remote CI stays
billing-blocked (see §2).

## 1. Purpose

Blueprint §23 opens Level C on "B approved" (Level B exit recorded at design
level only on 2026-12-17, `docs/17-LEVEL-B-CONTRACTS/00-LEVEL-B-DESIGN-OVERVIEW.md`
§3) and names the Level C exit evidence as eight items: governed descriptors,
capability registration, dependency resolution, lifecycle plan, version
compatibility, UI contribution, trust boundary, technical package validation.
The Level C contract design
(`docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` §10) maps those
eight items to its contract sections. Slices 0–4 (2026-12-18/19), the slice 1–4
audit repair (2026-12-19) and the ten post-sketch preparations P1–P10
(2026-12-21) are all executed or reaffirmed; the design document states that no
further implementation scope is authorized (§11), that its plan sketch is not
exit evidence (§12, "Exit") and that Level C is not exited with the eight
contracts staying `À CONCEVOIR` as full contracts (§10, §13; ADR-0035 §4, §7).
This brief states what is established, what is missing, the options and a
recommendation. This brief takes no decision by itself and authorizes nothing;
the owner decision recorded 2026-12-22 adopts its option A (§4).

## 2. What is established per blueprint exit item

Each row records dated local evidence only. Remote CI is billing-blocked: run
`50984626379` failed in about 7 s with five jobs not started and 0 step
(2026-12-21/22); no remote green result exists for these commits and local
evidence does not prove the remote.

| Blueprint §23 exit item | Bounded evidence on 2026-12-21/22 | Full contract status |
|---|---|---|
| Governed descriptors (§2) | Slice 1: `CatalogueRecordValidator`, `CatalogueRecord`, `CatalogueRecordException`; startup scan `ClasspathCapabilityRegistryLoader` of `classpath*:authority-pro/catalogue-records/*.json` wired by `CapabilityRegistryConfiguration`; no schema file and no packaged record resource, so the packaged scan is empty and healthy. Slice 0 (test-only): `tools/level-c-records-validator.mjs` with inert fixtures `tools/level-c-slice0-fixtures.mjs` and `tools/level-c-slice0.test.mjs`, never imported by application code | `À CONCEVOIR` as full contract |
| Capability registration (§3) | Slices 1–2: `CapabilityRegistry` and `CapabilityRegistryAssembler` single-writer projection (`DECLARED -> VALIDATED -> REGISTERED`; duplicate ids reject every declaration `CAPABILITY_AMBIGUOUS`, owners differ `OWNERSHIP_CONFLICT`, undeclared permissions `PERMISSION_UNDECLARED`); internal read-only query port `CapabilityReadModel` wired as bean `capabilityReadModel` (`executable` always `false`; missing owner inputs `AUTHORIZATION_DENIED` and `ENTITLEMENT_MISSING`); no HTTP endpoint, cache or grant | `À CONCEVOIR` as full contract |
| Dependency resolution (§4) | Slice 2: `DependencyResolver`, read-only exact-only over registered entries, deterministic Kahn order with lexicographic tie-break, `DEPENDENCY_CYCLE` diagnostics via iterative strongly connected components, sorted diagnostics; no solver | `À CONCEVOIR` as full contract |
| Lifecycle plan (§5) | Slice 2: `LifecyclePlanEvaluator`, closed nine-state transition table, metadata only, no activation, no data deletion | `À CONCEVOIR` as full contract |
| Version compatibility (§6) | Slice 3: `CompatibilityEvaluator`, read-only exact-only over caller-supplied tuple facts (`COMPATIBILITY_UNTESTED`, `CONTRACT_INCOMPATIBLE`, `INVALID_RECORD`). P9: `CompatibilityTupleRecordValidator`, `CompatibilityTupleAssembler`, `CompatibilityTupleRegistry`, startup scan `ClasspathCompatibilityTupleLoader` of `classpath*:authority-pro/compatibility-tuples/*.json` wired as bean `compatibilityTupleRegistry`, drift guard against the JS reference validator; no packaged tuple resource, so the packaged scan is available and empty and every query stays `COMPATIBILITY_UNTESTED` | `À CONCEVOIR` as full contract |
| UI contribution (§7) | Slice 1: manifest `ui.contributions[]` entries shape- and permission-validated and projected. P10: inert projection through the new `uiContributions` field of `GET /api/v1/platform/inventory` (fail-closed 503 `INVENTORY_UNAVAILABLE`, never a partial payload) and a closed compiled key-to-route table `frontend/src/app/core/ui/ui-contributions.ts` (`overview`, `inventory`, `audit`, `tenants`, `preferences`); entries without permission are hidden, unknown keys are ignored and reported (`console.warn` plus the `Shell.ignoredRouteKeys` signal); the five frozen manifests carry empty contributions; no loader, no dynamic route, no route opening | `À CONCEVOIR` as full contract |
| Trust boundary (§8) | Slice 4: pure `ProvenanceVerifier` (re-runs `TechnicalPackageValidator`, detached Ed25519 through the JDK over a derived domain-separated statement, `VERIFIED`/`UNTRUSTED` with bounded sorted codes, caller-supplied anchors, none shipped). P3: offline `tools/release-provenance-sign.mjs sign --request <abs> --private-key <abs> --out-dir <abs>` (refuses under `CI` with `CI_SIGNING_REFUSED`), public verification vectors produced with discarded ephemeral keys under `backend/src/test/resources/authority-pro/release-provenance-vectors/`. P2: `release/trust-anchors.json` committed empty (`trustAnchorsVersion` `0.1.0`, `anchors: []`) and read-only `tools/release-trust-anchors.mjs validate [--file <abs>]`. P4, P5, P1 and P6: owner-run `com.authoritypro.release.ReleaseVerificationGate` (plain `main` without Spring, read-only, no property, environment variable, bypass or report-only mode; CLI `--repository` and `--request` only; artefact digest = SHA-256 of the artefact bytes streamed within 512 MiB; admission only on `VERIFIED` with no rollback code; `RELEASE_ADMITTED ...` exit 0, otherwise `RELEASE_REFUSED ...` exit 2) with `ReleaseAnchorFile`, `ReleaseApprovalRecords` (`release/approvals/`, committed with `.gitkeep` only), `ReleaseLedger` (`release/release-ledger.json`, committed with `releaseLedgerVersion` `0.1.0` and `entries: []`) and bounded code `PROVENANCE_ROLLBACK`; §8 amended in ADR-0035 §4 ("not registered" read as "not admitted into a releasable artefact", enforcement at the owner-run gate, not at startup, revisited only if separately delivered packages are admitted at Level H). P7: third-party packages reaffirmed not admitted (`TRUST_LEVEL_NOT_ADMITTED` stays the only answer). Tests: `ReleaseVerificationGateTest` (8 tests, ephemeral Ed25519 key pairs in JVM memory only, temporary repository), `ReleaseProvenanceSigningDriftGuardTest` (4), `ReleaseTrustAnchorsDriftGuardTest` (6); public anchor fixtures under `backend/src/test/resources/authority-pro/trust-anchor-fixtures/` | `À CONCEVOIR` as full contract |
| Technical package validation (§9) | Slice 3: pure `TechnicalPackageValidator` (`PASS` with an empty code list only when metadata is valid, otherwise `REJECT` with bounded sorted codes; presence-only `PROVENANCE_MISSING`). P8: test-only `CompiledPackageContractTest` in the existing backend test phase: every compiled first-party module (`access`, `audit`, `identity`, `runtime`, `tenancy`) yields `REJECT` with exactly `PROVENANCE_MISSING` alone; no workflow change, Maven plugin or dependency | `À CONCEVOIR` as full contract |

Local validation recorded on 2026-12-21/22 (local only): backend build green
with 405 backend unit, architecture and contract tests and 8 packaged tests,
Spotless, JaCoCo and architecture checks green; root tool suite 406/406;
frontend 124 tests across 17 files green (2026-12-21, P10); documentation
validation 0 errors. Manifest `0.1.0` schema SHA-256 unchanged
`58229fe2fd3699ed3dc278da55305417041494614068b4b7954522b49c56fce7`. The tests
added by P1/P4/P5/P6/P7 are the eight `ReleaseVerificationGateTest` tests
(397 before, 405 after).

## 3. Gaps and named limits any exit record must carry

1. The eight contracts stay `À CONCEVOIR` as full contracts; only bounded
   implementations, tools and tests exist (design document §10).
2. The trust boundary was never exercised with real material: the anchor file
   is empty, the approvals directory holds no record and the ledger holds no
   entry; committed vectors and fixtures hold public material produced with
   discarded ephemeral keys; the gate tests use ephemeral in-memory Ed25519
   pairs in a temporary repository; no key ceremony was authorized; no real
   key, anchor, signature or signed artefact exists; key custody stays open
   (closure brief §6 named limit R-020).
3. Packaged runtime scans are empty: no packaged catalogue record resource, no
   packaged compatibility tuple resource, so every compatibility query stays
   `COMPATIBILITY_UNTESTED`; P8 shows every compiled first-party module still
   `REJECT` with `PROVENANCE_MISSING` alone.
4. The five frozen manifests carry empty `ui.contributions`, so the P10
   projection changes no navigation; no loader, no dynamic route and no route
   opening exist (ADR-0008).
5. No build or CI wiring of package validation beyond the test-only P8
   contract test in the existing backend test phase; no Maven plugin, workflow
   change or CI signing.
6. No startup registration gate: under the §8 amendment, enforcement is the
   owner-run release gate outside the application runtime path; a startup gate
   is revisited only if separately delivered packages are admitted (Level H).
7. Third-party packages are not admitted (P7); the two closed trust levels are
   `platform-first-party` and `approved-module-package`; the subject reopens
   only by a new ADR (Level H).
8. Nothing grants: no evaluation returns `executable: true`; an admission
   never means safe, registered, installed, activated, authorized, entitled or
   executable.
9. Validation is local only; remote CI is billing-blocked (run `50984626379`),
   so no remote green exists for these commits.
10. The gate has never admitted a real built artefact with real trust
    material; admission exists only in the ephemeral-key, temporary-repository
    tests.

## 4. Options

- **Option A — record Level C exited at bounded-implementation level with the
  named limits of §3.** The eight blueprint items are each addressed by dated
  bounded code or test-only evidence, and every slice, repair and preparation
  is executed or reaffirmed. The exit record would state explicitly that the
  eight contracts stay `À CONCEVOIR` as full contracts, no real trust material
  exists, no packaged record or tuple resource exists, validation is local only,
  and Level D does not open by itself (blueprint §23 also requires C approved
  and an ADR-0006 durable mechanism selection, which is unresolved). Precedent:
  the Level B exit recorded at design level only on 2026-12-17.
- **Option B — keep Level C open and authorize one bounded exit-evidence
  tranche.** The owner names exactly which missing evidence must exist before
  exit, for example: (a) one end-to-end run of the owner-run gate with real
  trust material (real Ed25519 key, real anchor in `release/trust-anchors.json`,
  real signed artefact through `tools/release-provenance-sign.mjs`, one
  approval record under `release/approvals/`, one ledger entry and one
  `RELEASE_ADMITTED` run) — the most direct missing evidence, but it requires a
  key ceremony and a key-custody decision that no go has authorized; (b) full
  contract documents for the eight contracts; or (c) a packaged tuple or record
  resource, currently deliberately absent. Each item needs its own explicit
  owner go naming it; nothing starts from this brief.
- **Option C — declare Level C exited in full (production trust, real
  evidence).** Not supportable on the dated evidence: the anchor file, the
  approvals directory and the ledger are committed empty, no key ceremony
  occurred, no real signature or signed artefact exists, the eight contracts
  stay `À CONCEVOIR`, remote CI is billing-blocked and Level H is not admitted.
  Rejected.

**Recommendation:** Option A if the owner accepts that Level C closes on
bounded implementations and test-only validation with the named limits of §3,
as Level B closed on design artefacts; Option B if the owner requires real
trust material or full contract texts as exit evidence, in which case the owner
names the exact tranche (the gate end-to-end run of (a) is the most direct
missing evidence). Option C is not supportable today.

**Owner decision (2026-12-22): Option A — Level C is recorded as exited at
bounded-implementation level with the named limits of §3.** The decision
follows this brief, cites the dated evidence of §2 and carries the ten named
limits of §3 unchanged: the eight contracts stay `À CONCEVOIR` as full
contracts; no real key, anchor, signature or signed artefact exists (the anchor
file, the approvals directory and the ledger are committed empty; no key
ceremony occurred; key custody stays open); no packaged catalogue record or
compatibility tuple resource exists; the five frozen manifests carry empty
`ui.contributions`; no build or CI wiring of package validation exists beyond
the test-only P8 contract test; no startup registration gate exists;
third-party packages are not admitted; nothing returns `executable: true` and
an admission never means safe, registered, installed, activated, authorized,
entitled or executable; validation is local only (remote CI billing-blocked,
run `50984626379`); and the gate has never admitted a real built artefact with
real trust material. The exit authorizes no code, key, secret, ceremony,
deployment, migration, manifest change, dependency, workflow or CI change and
does not open Level D by itself (blueprint §23 also requires C approved and an
ADR-0006 durable mechanism selection, which is unresolved).

## 5. Where the exit record is written

The owner decision of 2026-12-22 (option A, §4) is recorded with its date, the
dated evidence of §2, the named limits of §3 and the statement that no code,
key, secret, deployment, migration, manifest change or CI change is authorized
by the exit itself, in the Level C contract design (header, §10, §11, §12 and
§13), ADR-0035 (header, §4 and §7), the closure decision brief (item 29),
`README.md`, `docs/15-FOUNDATION-9.5/CURRENT-STATE.md`, the implementation
evidence matrix and `docs/README.md`. The exit does not open Level D by itself
(blueprint §23 also requires an ADR-0006 durable mechanism selection, which is
unresolved). Before this decision, this brief changed no status: Level C stayed
not exited, the eight contracts stayed `À CONCEVOIR` and no further
implementation scope was authorized.

## 6. What this brief does not authorize

No code, schema file, packaged resource, endpoint, health indicator, migration,
container or database action, dependency, Maven plugin, workflow or CI change,
manifest `0.1.0` change, key ceremony, real key, anchor, signature, signed
artefact, approval record or ledger entry. Manifest `0.1.0`, the five roots,
the single `access -> audit::attempt-admission` edge, permissions, audit,
tenancy and RLS are unchanged and the main database stays at V1. The brief
itself records no exit and opens no level; the exit is recorded only by the
owner decision of 2026-12-22 (option A, §4), at bounded-implementation level
with the named limits of §3, and Level D remains not opened.

## Related documents

- `docs/18-LEVEL-C-EXTENSIBILITY/00-LEVEL-C-CONTRACT-DESIGN.md` (§10, §11, §12, §13)
- `docs/adr/ADR-0035-level-c-extensibility-contracts.md` (§4, §7)
- `docs/15-FOUNDATION-9.5/CLOSURE-DECISION-BRIEF.md` (§6.1 items 13–28)
- `docs/16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md` (§23)
- `docs/17-LEVEL-B-CONTRACTS/00-LEVEL-B-DESIGN-OVERVIEW.md` (§3)
- `docs/15-FOUNDATION-9.5/CURRENT-STATE.md`
- `docs/15-FOUNDATION-9.5/IMPLEMENTATION-EVIDENCE-MATRIX.md`
- `release/trust-anchors.json`, `release/release-ledger.json`, `release/approvals/`
