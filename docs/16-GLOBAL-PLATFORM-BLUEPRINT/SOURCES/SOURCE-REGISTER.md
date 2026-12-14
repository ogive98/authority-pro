# Source Register

**Purpose:** record what was received, when, from whom, in what form, with what
integrity, and under which usage rules. The owner asked that the two prompts be
noted for future implementation; this register is that record.

**Delivery status:** documentation only. No secret, credential or passphrase is
recorded here.

## 1. Registered sources

| ID | Source | Received | Form | Archived path | Integrity |
|---|---|---|---|---|---|
| S-01 | "QODER — STRICT DOCUMENTATION-ONLY DIRECTIVE / AUTHORITY PRO — GLOBAL BLUEPRINT INTEGRATION" | 2026-12-12, owner chat | Pasted text, conversational | Not archived verbatim (see §2) | Not applicable |
| S-02 | "AUTHORITY PRO — MASTER BLUEPRINT GLOBAL" | 2026-12-12, owner chat attachment | 3,027-line text file | [GLOBAL-BLUEPRINT-2026-12-12.md](GLOBAL-BLUEPRINT-2026-12-12.md) | SHA-256 `c1a98acce380fcf3e2f1a4cc8edb25e3e40bfa555286faf427259d98969513bc` |
| S-03 | Owner mandate answers (four questions) | 2026-12-12, owner chat | Multiple choice | [Governance document](../BLUEPRINT-GOVERNANCE-AND-CHANGE-PROCESS.md) §1 and [master blueprint](../MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md) | Not applicable |

## 2. S-01 — pasted directive (content summary)

The directive was pasted into chat and acted upon in that session. It is not
archived verbatim because it was conversational text; its binding requirements
are preserved below. Nothing in it was omitted from the dossier.

Requirements recorded:

1. Documentation-only work. No code, tests, schema, migrations, dependencies,
   Docker or deployment changes, releases, commits or pushes.
2. Read-only audit of the repository before any claim.
3. Four documents under `docs/16-GLOBAL-PLATFORM-BLUEPRINT/`: consolidated
   master blueprint, capability status matrix, ownership/dependency matrix and
   governance/change process.
4. Evidence-based statuses; `UNKNOWN — REQUIRES VERIFICATION` where evidence is
   missing.
5. A final twenty-point report.
6. Do not rewrite existing documents; consolidate and reference.

The owner later selected a mandate that aligns with these requirements and adds
the extension contract register and this source register.

## 3. S-02 — archived blueprint integrity

| Fact | Value |
|---|---|
| Content lines | 3,027 |
| Final line terminated | No (historical count: 3,026 newlines) |
| Markdown links | 0 |
| Mermaid diagrams | 0 |
| SHA-256 | `c1a98acce380fcf3e2f1a4cc8edb25e3e40bfa555286faf427259d98969513bc` |
| Storage | Verbatim copy; no edits |

The archive is byte-identical to the received file. The documentation validator
does not treat the archive as a rendered document; it is stored as a source
record.

Verification command (read-only):

```bash
sha256sum docs/16-GLOBAL-PLATFORM-BLUEPRINT/SOURCES/GLOBAL-BLUEPRINT-2026-12-12.md
```

Expected: the SHA-256 above. A mismatch invalidates every citation to S-02 until
reconciled.

## 4. S-02 structure

The source has 99 numbered sections in twenty-three numbered parts. Section map:

| Part | Sections | Content |
|---|---|---|
| I | 1–4 | Constitution and governance |
| II | 5 | Platform product model (twelve families) |
| III | 6–8 | Product taxonomy and identifiers |
| IV | 9–12 | Universal metadata architecture |
| V | 13–16 | Universal capability architecture and registries |
| VI | 17–31 | Builder ecosystem (Authority Studio and builders) |
| VII | 32–33 | Platform engines (64, six groups) |
| VIII | 34–38 | COMMANDER |
| IX | 39–43 | AI and agentic platform, configurator, assistant, agent runtime |
| X | 44–47 | Business module catalogue, sector and country packs |
| XI | 48–49 | Applications and portals |
| XII | 50–53 | Universal connectivity and synchronization |
| XIII | 54–57 | Data and intelligence |
| XIV | 58–63 | Advanced platform capabilities |
| XV | 64–68 | Operations, deployment and distribution |
| XVI | 69–72 | Marketplace and commercial ecosystem |
| XVII | 73–76 | Security and governance |
| XVIII | 77–79 | Ownership, dependencies and extensions |
| XIX | 80–82 | Versioning, compatibility and deprecation |
| XX | 83–85 | Implementation status, evidence and status vocabulary |
| XXI | 86–87 | Proposed evolution trajectory |
| XXII | 88–91 | Acceptance criteria |
| XXIII | 92–99 | Qoder execution directive and twenty-point report |

## 5. Extracted counts

| Item | Source wording | Reconciled |
|---|---|---|
| Product families | 12 | 12 |
| Business modules | 52 | 52 |
| Builders | "approximately 20" | 15 primary plus 6 studio views |
| Engine responsibilities | "approximately 60" | 64 in six groups |
| Capability categories | 7 | 7 |
| UCC required fields | 16 | 16 |
| Metadata families | 14 | 14 |
| Portals | Not numbered | 6 named |
| Sector packs | Not numbered | 17 named |
| Country packs | Not numbered | 6 named plus one other-jurisdictions placeholder |
| Evolution levels | 9 | A–I |

The owner's approximate counts were directionally correct. The dossier uses the
exact names and does not invent components to round the numbers.

## 6. Known source discrepancies

| Discrepancy | Where | Dossier treatment |
|---|---|---|
| 64 engine names vs 42 founding engines | Source §32–33 vs founding master blueprint | Both recorded; reconciliation is a Level B. |
| 7 logical registries vs 1 static catalogue | Source §16 vs repository | One read model with logical views proposed; ADR required. |
| 14 metadata families vs 11-field manifest | Source §10 vs manifest `0.1.0` | Separate catalogue record proposed; manifest unchanged. |
| "Approximately 20" builders | Source §17–31 | Counted exactly; no invented builder. |
| "Approximately 60" engines | Source §32–33 | Counted exactly; no invented engine. |

## 7. Usage rules

1. S-02 is evidence of intent, not of implementation. A section title is not a
   capability claim.
2. Cite S-02 by section number and mirror the citation in the
   [capability status matrix](../GLOBAL-CAPABILITY-STATUS-MATRIX.md).
3. Do not edit S-02. Corrections and reconciliations are recorded in the dossier
   and in ADRs, never in the archive.
4. Do not treat S-02's statuses as approved. The dossier's four-status
   vocabulary governs.
5. Do not copy S-02 content into code, schemas or production configuration
   without an approved contract and ADR.
6. Any future implementation cites both S-02 and the governing ADR.

## 8. Related documents

- [Global blueprint](../MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md)
- [Global capability status matrix](../GLOBAL-CAPABILITY-STATUS-MATRIX.md)
- [Platform ownership and dependency matrix](../PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md)
- [Governance and change process](../BLUEPRINT-GOVERNANCE-AND-CHANGE-PROCESS.md)
- [Extension contract register](../EXTENSION-CONTRACT-REGISTER.md)
