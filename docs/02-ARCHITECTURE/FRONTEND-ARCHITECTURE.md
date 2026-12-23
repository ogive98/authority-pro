# Frontend Architecture

**Decision status:** Angular APPROVED; structure and libraries PROPOSED.
**Implementation status:** NOT IMPLEMENTED. No browser verification has occurred.

Dated note — 2026-12-23 (socle audit pass; the header and structure below
stay as the original proposal): the Angular 22.3 application is implemented
and tested in isolation (L07): login, tenant selection, shell navigation,
overview, inventory, audit, preferences and not-found routes; session and
scope guards; FR/EN/IT/AR catalogs with RTL (Arabic draft); the three token
layers in `frontend/src/styles.css` and the SVG chart primitives under
`frontend/src/app/ui/charts/`. 152 frontend unit tests pass locally with
lint, Prettier, the coverage gate and the production build. Eleven
authenticated browser journeys passed locally against the disposable
`authority_pro_l07_ui_test` database and remain local-only; rendered visual
acceptance (light, dark and Arabic screenshots, contrast, zoom) and the
seven design-system component contracts remain open. See
`docs/15-FOUNDATION-9.5/CURRENT-STATE.md`.

## Purpose and boundaries

A platform shell for identity, tenant selection, diagnostics and authorized audit access. No business modules, fake operational metrics or pretend module installation screens. Permission-based hiding improves usability but never replaces backend authorization.

## Component organization

Standalone routed features: authentication, shell, technical overview, audit, user preferences. Core services own session discovery, selected scope and locale. Shared components implement accessible controls and design tokens; add abstractions only when actually reused.

Use signals for synchronous UI state and RxJS where asynchronous cancellation/streams justify it. Lazy-load routed features. Compile reviewed first-party UI contributions into the Angular build; downloading arbitrary JavaScript from a manifest is not part of the foundation.

## Routes and navigation (proposal)

| Route | Experience |
|---|---|
| `/login` | Sign in; provisioning instructions if operator setup is incomplete |
| `/app/tenants` | Only the authenticated user's available scopes |
| `/app/overview` | Actual platform state or a clearly labelled unavailable state |
| `/app/audit` | Tenant audit table; unauthorized users get no hidden-data fetch |
| `/app/preferences` | Language, theme and density preferences |

No public setup form can claim the first administrator account. Sidebar and account navigation expose every implemented child page. Unknown paths show an accessible not-found state with a safe route back.

## Session and tenant state

Session credential remains in an HttpOnly cookie. Angular reads a separate CSRF token through the framework-supported mechanism and sends it on unsafe requests. Never store credentials in localStorage/sessionStorage. `/auth/me` restores authenticated state on page load.

Keep selected tenant in memory; an optional user-specific persisted preference is revalidated against current memberships before use. On tenant switch, cancel requests and clear tenant caches/views before loading the new scope. Late responses from the previous scope must not repopulate the screen. Logout clears all sensitive client state; 401 redirects safely, 403 does not masquerade as logout.

## Languages, design and accessibility

French, English, Italian and Arabic plus RTL are source requirements. No reduced rollout is approved. Externalize strings, use logical CSS properties, locale-aware formatting and language/direction attributes. The translation library choice remains proposed; do not build a custom engine without need.

Soft Glass D161 is a visual direction, not an existing imported design system. Specify both light and dark tokens, table density, focus indicators and reduced-transparency behavior. No old-project assets or preferences are imported.

## Deferred schema-driven interfaces

**PROPOSED / NOT IMPLEMENTED.** C38/C39 schemas remain L2/L11; visual and AI
builders remain L3. The static L1 frontend scope is unchanged.

Every schema must declare its owner, stable id, version and target contract
revision/digest. Separate the data schema, UI layout and instance values: none
confers authority on the others. Allow only bounded declared fields and a registry
of reviewed, precompiled Angular widgets. Labels and validation errors must support
French, English, Italian and Arabic with RTL. Backend input/output validation
remains authoritative; client validation is only a usability aid.

References must be bounded, local and preapproved, with no automatic network
schema-reference resolution. Schemas must not supply remote executable JavaScript,
templates, SQL or class names; no eval or generated-template compilation is allowed.
Servers must omit inaccessible fields and data, not merely hide them in the UI,
and reject crafted attempts to mutate read-only fields.

Versioned drafts must pass validation, preview and review before publication.
Approval must bind the exact revision; conflicts, stale revisions and target
contract revision/digest mismatches must be rejected before effects. Current server
permissions remain necessary at publication and use. Schema changes cannot create
database models or tables; preserve the [configuration boundary](../03-CORE/CONFIGURATION-ENGINE.md).
AI proposals must never publish automatically and remain subject to the
[deferred agent authority contracts](../00-GOVERNANCE/SECURITY-GOVERNANCE.md#10-deferred-agent-authority-contracts).

Future workflow task forms must send guarded commands with expected revisions,
not direct state edits. Reject stale ownership or revoked authority; for an unknown
result, reconcile the same operation identity rather than blindly repeat effects.
Discard responses from a previous tenant context, even if the schema is shared.

Schema-driven forms must preserve keyboard access, focus, labels and accessible
errors in all four locales, including RTL. Distinguish unavailable, denied, stale,
loading, empty and error states honestly; schemas do not justify fake operational
screens or claims that deferred capabilities are implemented.

## Future extension points, visualizer and studio modes

**PROPOSED / NOT IMPLEMENTED.** These refinements follow the [documentation-only authorization](../00-GOVERNANCE/DECISION-MANAGEMENT.md#visual-composition-documentation-authorization--2026-11-20), decisions O20–O25 and [coverage refinement](../PACK-INVENTORY.md#visual-composition-coverage-refinement). They do not change the static L1 frontend scope or deliver a studio.

Extensions use explicit, owned and versioned points for buttons, tabs, fields, menus and actions. Each point declares compatible contribution contracts, bounded typed context/selection, allowed placement and reviewed precompiled components. Selected resource IDs are untrusted input: the backend revalidates the contract's control-plane or tenant-plane authority, required tenant/company/site scope, resource revision and rights for every query/command. Visibility is not authorization. No arbitrary DOM/template injection, remote JavaScript, reflective class invocation or access to another feature's internal state is permitted.

The visualizer projects declared contracts and actual authorized observations. Report installed/present, active/enabled, configured, draft/published, incompatible and deprecated states independently, together with authorized rights and explicit unknown/unavailable/stale reasons. Licensing and execution are separate dimensions where real providers exist. Do not infer activation from installation, configuration from a green icon or execution from a published graph. Never reverse engineer Java or maintain a second copy of authoritative business state. Navigation resolves real registered routes or authorized resource views; unsupported destinations are honestly unavailable, not fabricated screens. Hidden resources and forbidden fields must not be fetched or disclosed through graph edges, labels, counts or selection context.

Basic, Advanced and Developer modes are different presentations of the same [UAM semantic model](TARGET-ARCHITECTURE.md#future-semantic-application-model-and-clients), not separate application formats or permission tiers. Switching modes preserves meaning and versions; a simpler view cannot silently discard advanced semantics. Developer mode is not an arbitrary code-injection channel. Studios, SDKs, API/headless clients and AI use the same guarded validation, preview and exact-digest publication contracts; headless operation requires no studio. AI suggestions remain reviewable drafts.

Provide keyboard and non-drag alternatives for creating, connecting, ordering, selecting and editing nodes and extension contributions. Preserve focus, meaningful labels and accessible validation errors in French, English, Italian and Arabic, including RTL layouts. Scoped preview must explicitly identify the contract's authorized control-plane or tenant-plane scope, model revision and permitted data source; tenant previews include the verified tenant and company/site where applicable, while control-plane previews grant no tenant-data access; use inert fixtures or authorized read-only projections, omit secrets and inaccessible data, and produce no production effects. Scope changes cancel pending work and invalidate stale preview/selection results.

Acceptance additionally requires the [visual-composition matrix](../11-QUALITY-AND-TESTING/TEST-STRATEGY.md#visual-composition-acceptance): mode equivalence, headless parity, negative extension/context authorization, honest observed states, scope-safe preview and keyboard/non-drag operation in all four locales. These are future requirements, not browser verification results.

## Failure, performance and tests

Every data view distinguishes loading, empty, error and denied states. Abort stale requests, bound table pagination and avoid unsafe HTML rendering. Propose bundle budgets after measuring an actual Angular production build.

Browser acceptance: login/logout, expired session, scope switching with slow responses, reload, audit permission denial, empty/offline/error states, keyboard focus, four locales including RTL, both themes, zoom and responsive table scrolling. Build/test success alone is not UI acceptance.

## Related

- [API](API-ARCHITECTURE.md)
- [UI constitution](../05-UI-PLATFORM/UI-CONSTITUTION.md)
- [Design system](../05-UI-PLATFORM/DESIGN-SYSTEM.md)
- [Validation gates](../13-IMPLEMENTATION/VALIDATION-GATES.md)
