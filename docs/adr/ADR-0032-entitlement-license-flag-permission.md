# ADR-0032 — Four independent gates: entitlement, license, flag and permission

**Decision status:** APPROVED 2026-12-14 — the owner selected option A.  
**Capability status:** NOT IMPLEMENTED — no entitlement, licensing, feature-flag or
metering mechanism exists.  
**Proposal date:** 2026-12-14.  
**Proposal owner:** Architecture governance maintainers.  
**Decision authority:** Project owner (N1 architecture, approved 2026-12-14).  
**Governance level:** N1.  
**Source principles:** [Global blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md) §4 (families),
§16 and §19; [ownership and dependency matrix](../16-GLOBAL-PLATFORM-BLUEPRINT/PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md) §5.7;
[Identity and Access](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md).  
**Related decisions:** [ADR-0029](ADR-0029-registry-consolidation.md) (registry states),
[ADR-0030](ADR-0030-catalogue-ucc-separation.md) (commercial metadata never
authorizing); ADR-0025 remains the single approved edge.  
**Dependencies:** Access RBAC catalogue (L05); Phase 2 configuration and policy
contracts; future Licensing owner.  
**Approval evidence:** Owner selected option A in the working session on 2026-12-14
(explicit confirmation of ADR-0030–ADR-0034 as a set).

## 1. Context and problem

The blueprint introduces paid plans, licences, entitlements, feature flags,
metering and a marketplace. The repository has permissions and an RBAC decision
path but no commercial layer. The concrete risk is conceptual collapse: a
"visible" or "paid" or "installed" component could be treated as authorized, or
a feature flag could be treated as a permission. The owner must fix the
distinction before any licensing, marketplace or Level B/C availability work.

## 2. Scope, non-scope and ownership

In scope: the five separate conditions — permission, entitlement, feature flag,
installation and activation — the evaluation order, and the rule that none
satisfies another.

Out of scope: billing and payments (outside Thunder Core); plan catalogues;
metering implementation; marketplace code; any change to the Access decision
path or the audit chain. No code is authorized.

Owners: Access owns permission decisions; the future Licensing owner owns
entitlement and licences; Runtime/configuration owns feature flags and
installation/activation; Operations owns usage and quotas; Audit owns audit.

## 3. Options and trade-offs

### Option A — Four independent gates with a fixed evaluation order (recommended)

Installation → activation → entitlement → feature flag → **permission**, with a
denial at any commercial gate short-circuiting and Access always decisive for
the action itself.

Benefits: commercial state can never widen privileges; each fact has one owner;
failure modes are distinguishable. Costs: five checks to correlate; contracts
must keep the order explicit and testable.

### Option B — One unified "feature access" service

Benefits: one call for the UI and runtime. Costs: conflates commercial and
security state; a licensing bug becomes an authorization bug. Rejected.

### Option C — Permission-only (status quo)

Benefits: no change and no new risk. Costs: paid plans, trials, marketplace and
per-tenant flags cannot be expressed; the pressure to overload permissions
grows.

## 4. Proposed decision and reasons

Adopt **Option A**, with these binding constraints:

1. Permission answers "may this actor perform this action on this resource?" and
   is owned by Access. It is always evaluated for a protected action.
2. Entitlement answers "is this capability included in the purchased plan?" and
   is owned by the future Licensing owner. It never grants a permission.
3. A feature flag answers "is this capability exposed for this scope?" and is
   owned by Runtime/configuration. It never replaces authorization.
4. Installation answers "is the code present and validated?" and activation
   answers "is it enabled for this scope?"; both are owned by Runtime and
   neither grants entitlement or permission.
5. Evaluation order is fixed as installation → activation → entitlement → flag
   → permission. A refusal by Access always wins, including when the capability
   is paid, installed, activated and visible.
6. Failure states are distinguishable: "authorized but not entitled" and
   "entitled but not authorized" must never collapse into one error.
7. Commercial metadata is catalogue-only (ADR-0030) and never executable.

Measurable disqualifiers: any path where a commercial check returns an
authorization success; any UI-only gate treated as authorization; any single
service owning both entitlement and permission.

## 5. Interfaces, contracts and data impact

Contracts remain separate: permission references (Access), entitlement
references (Licensing), flag references (Runtime), installation/activation
records (Runtime). Catalogue commercial metadata is descriptive only. No
manifest field changes; no migration is defined. Failure codes remain the
registry vocabulary proposed in the extension contract register §8.1.

## 6. Security and privacy review

Threats: paying more to gain an unauthorized action; disabling a flag to bypass
audit; forged entitlements; licence data leaking tenant information. Controls:
Access always evaluated; commercial state never mapped to permission; entitlements
tenant-scoped; no secrets in commercial metadata; audit of entitlement changes
where security-relevant; no RLS bypass. This ADR grants nothing.

## 7. Failure, recovery and operational consequences

An unavailable Licensing service fails closed for entitled-only capabilities but
never converts an authorization denial into an allow. Flag evaluation failure
hides exposure, not authorization. Lost commercial state is recoverable from the
licensing source of record; the audit ledger is unaffected. No data-destructive
rollback.

## 8. Observability

Signals: entitlement checks by outcome, flag evaluations, mismatch counters
(entitled-but-denied, authorized-but-not-entitled), licensing outages. No
payloads or secrets; bounded labels; no tenant identifier as a metric label.

## 9. Tests, acceptance criteria and evidence

Not executed — capability NOT IMPLEMENTED. Required: paid + installed + enabled +
visible + permission denied → denied; entitled + flag on + permission missing →
denied; denied versus not-entitled distinguishable; entitlement cannot satisfy a
permission; flag cannot replace authorization. Results recorded before any claim.

## 10. Migration, rollout and reversal

No migration. Licensing, flags and marketplace are later levels (B/H) behind
disabled flags after Foundation 9.5 closure. Reversal keeps the current
permission-only behavior with no data impact.

## 11. Decision and approval record

- **Decision date:** 2026-12-14.
- **Approver:** Project owner (session instruction "Option A partout").
- **Scope approved:** option A — four independent gates with a fixed order, and
  permission always decisive.
- **Open items:** entitlement contract shape, Licensing owner identity, flag
  ownership details, metering boundaries.
- **Not authorized by this record:** any implementation, billing integration,
  schema, migration or deployment.

## Related documents

- [Platform ownership and dependency matrix](../16-GLOBAL-PLATFORM-BLUEPRINT/PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md)
- [Global blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md)
- [Identity and Access](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md)
- [ADR-0029 — Registry consolidation](ADR-0029-registry-consolidation.md)
- [ADR-0030 — Catalogue and UCC dialect](ADR-0030-catalogue-ucc-separation.md)
- [Extension contract register](../16-GLOBAL-PLATFORM-BLUEPRINT/EXTENSION-CONTRACT-REGISTER.md)
