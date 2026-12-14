# ADR-0033 — AI Gateway and tool authorization boundary

**Decision status:** APPROVED 2026-12-14 — the owner selected option A. Provider,
egress and data-exposure design remain separately decided.  
**Capability status:** NOT IMPLEMENTED — no AI provider, gateway, agent runtime or
tool registry exists; no provider or credential is selected.  
**Proposal date:** 2026-12-14.  
**Proposal owner:** Architecture governance maintainers.  
**Decision authority:** Project owner (N1 architecture, approved 2026-12-14; a
security review of the concrete provider and egress design is still required
before Level F code).  
**Governance level:** N1.  
**Source principles:** [Global blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md) §13 and §18;
[ownership and dependency matrix](../16-GLOBAL-PLATFORM-BLUEPRINT/PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md) §4.3 and §5.4;
[Audit Engine](../04-PLATFORM-ENGINES/AUDIT-ENGINE.md).  
**Related decisions:** [ADR-0029](ADR-0029-registry-consolidation.md) (tool view in the
read model), [ADR-0030](ADR-0030-catalogue-ucc-separation.md) (AI metadata never
authorizing), [ADR-0032](ADR-0032-entitlement-license-flag-permission.md) (permission
always decisive).  
**Dependencies:** Access decisions (L05); Identity for agent identities; one durable
publication mechanism (ADR-0031, later); future AI Platform.  
**Approval evidence:** Owner selected option A in the working session on 2026-12-14
(explicit confirmation of ADR-0030–ADR-0034 as a set).

## 1. Context and problem

The blueprint targets an AI platform with a gateway, model registry, assistant,
configurator, agent builder and runtime, knowledge retrieval, tool discovery,
governance and metering. None exists. The structural risk is a parallel
authorization path: builders or agents calling providers or capabilities
directly, agents holding broad database credentials, or tool declarations
bypassing Access. The owner must fix the boundary before Level F work.

## 2. Scope, non-scope and ownership

In scope: model access ownership, credential handling, quota and cost
accounting, the rule that AI tools reuse platform capabilities and permissions,
agent identity, autonomy levels, budgets and audit.

Out of scope: provider selection, model choice, prompt design, UI assistant,
evaluation datasets, any implementation. No provider, credential or egress
policy is approved here.

Owners after approval: AI Gateway owns model access, provider abstraction,
credentials, quotas, cost and usage accounting; Access owns authorization;
Identity owns agent identities; Audit owns audit; the future tool view of the
registry (ADR-0029) owns tool declarations; providers own their business data.

## 3. Options and trade-offs

### Option A — Gateway-owned models, tools as authorized capability views (recommended)

AI Gateway owns all model access, provider credentials, quotas, cost metering
and egress policy. An AI tool is a thin, authorized view of an existing
capability, evaluated by Access per call with tenant context and audited.

Benefits: one authorization path for humans and agents; no provider secrets in
agents or builders; measurable cost and quota. Costs: tool declarations must
reference capability records; every call adds authorization and audit; agent
budgets and autonomy need explicit contracts.

### Option B — A dedicated AI authorization model

Benefits: flexibility for agent-specific rules. Costs: a second authorization
path, tenant-crossing risk, and divergence from Access. Rejected.

### Option C — Defer AI entirely

Benefits: no new risk. Costs: Level F stays closed; no target for builders or
assistant. Valid as a deferral, not as a boundary.

## 4. Proposed decision and reasons

Adopt **Option A**, with these binding constraints:

1. AI Gateway is the only component that calls model providers; no builder,
   agent, module or UI calls a provider directly.
2. Provider credentials live only in the gateway; they are never exposed to
   prompts, agents, logs, manifests or catalogue records.
3. An AI tool is a capability view: it uses the same permission, tenant,
   idempotency and audit checks as any caller. AI metadata never authorizes.
4. Agents have first-class identities owned by Identity, with explicit tools,
   permissions, execution budget, resource limits, autonomy level (assisted,
   supervised or controlled autonomous), approval rules, lifecycle and audit.
5. No agent or tool holds a universal database credential, private-table access
   or platform bypass.
6. Tool calls are audited with actor, tenant, tool, capability, outcome and
   version; secrets and sensitive payloads are never logged.
7. Model egress and data exposure are classified; sensitive data use requires
   explicit policy and human review where configured.

Measurable disqualifiers: any direct provider call outside the gateway; any AI
tool bypassing Access; any agent with database or RLS bypass; any secret in a
prompt, log or catalogue record.

## 5. Interfaces, contracts and data impact

Tool declarations reference capability records by exact version (ADR-0030).
Gateway contracts cover provider abstraction, quota, cost, context and usage
labels. No manifest change; no migration here. AI usage accounting is separate
from audit; both correlate by identifiers.

## 6. Security and privacy review

Threats: prompt injection leading to unauthorized tool use; data exfiltration
through connectors; prompt or provider logging leaking sensitive data; model
provider misuse of tenant data; budget exhaustion attacks. Controls: allowlisted
tools and destinations; per-call authorization; human approval for sensitive
classes; redaction; egress policy; quotas and budgets; audit correlation;
no universal credentials. This ADR grants no data access.

## 7. Failure, recovery and operational consequences

Gateway outage disables AI features but never authorization or core flows.
Provider errors are bounded and surfaced without payloads. Unknown external
outcomes require idempotency or compensation. Cost-metering loss must not
disable security controls. No destructive rollback.

## 8. Observability

Signals: provider calls, tokens, cost, quota rejections, tool-call denials,
agent budget exhaustion, latency. No prompts, payloads, secrets or tenant data
in logs or metric labels.

## 9. Tests, acceptance criteria and evidence

Not executed — capability NOT IMPLEMENTED. Required: tool call with insufficient
permission denied; cross-tenant tool call denied; every AI call audited; budget
enforced; injection scenarios contained; direct-provider architecture test
fails any bypass. Results recorded before any claim.

## 10. Migration, rollout and reversal

No migration. Level F starts only after Levels A–E are approved, with egress and
provider decisions recorded separately. Reversal before implementation leaves
no AI surface and no data to migrate.

## 11. Decision and approval record

- **Decision date:** 2026-12-14.
- **Approver:** Project owner (session instruction "Option A partout").
- **Scope approved:** option A — gateway-owned model access and credentials,
  tools as authorized capability views, agent identities and budgets.
- **Open items:** provider selection, egress policy, evaluation strategy, human
  approval classes, tool declaration schema, security review before Level F.
- **Not authorized by this record:** any implementation, provider credential,
  deployment or data access.

## Related documents

- [Global blueprint](../16-GLOBAL-PLATFORM-BLUEPRINT/MASTER-BLUEPRINT-GLOBAL-AUTHORITY-PRO.md)
- [Platform ownership and dependency matrix](../16-GLOBAL-PLATFORM-BLUEPRINT/PLATFORM-OWNERSHIP-AND-DEPENDENCY-MATRIX.md)
- [ADR-0029 — Registry consolidation](ADR-0029-registry-consolidation.md)
- [ADR-0030 — Catalogue and UCC dialect](ADR-0030-catalogue-ucc-separation.md)
- [ADR-0032 — Entitlement, flag and permission](ADR-0032-entitlement-license-flag-permission.md)
- [Identity and Access](../04-PLATFORM-ENGINES/IDENTITY-AND-ACCESS.md)
- [Audit Engine](../04-PLATFORM-ENGINES/AUDIT-ENGINE.md)
