# UI Constitution

**Decision status:** APPROVED AS THE STANDING UI REFERENCE on owner instruction
2026-12-25 ("prepare the constitution document, then build, so that business
modules never redo the same work"). Every Authority Pro screen, shared control
and future business-module UI is designed, built and reviewed against this
document. The graphic direction is the owner-validated **Premium Glass
Graphite** constitution copied from the legacy AUTHORITY project on 2026-12-23.
Four languages (French, English, Italian, Arabic with RTL) and the WCAG 2.2 AA
target are blueprint requirements. A rule whose rendered verification is still
missing stays binding, but it is not claimed as proven: approving a rule is not
evidence that it renders correctly.
**Implementation status:** IMPLEMENTED IN PART. Dated update 2026-12-25: this
constitution was rewritten as the durable working reference; it records what
exists in code (three token layers, self-hosted fonts, two SVG chart primitives,
seven implemented screens) and states the rules that the shared UI toolkit and
every business module must follow. Dated update 2026-12-23: the token layers,
fonts and chart primitives are implemented and unit-tested locally; no rendered
browser acceptance exists (no screenshot in light, dark or Arabic RTL, no
measured contrast, no zoom or target-size check). The implementation state of
each shared component contract is tracked in the [design system](DESIGN-SYSTEM.md).
**Scope:** every user-facing surface under `frontend/` — the Angular shell, the
routes, the shared controls in `frontend/src/app/ui/` and the feature screens in
`frontend/src/app/features/` — and every future business-module UI
contribution. Backend, HTTP contract, authorization and platform boundaries are
out of scope; they are governed by the
[Platform Constitution](../00-GOVERNANCE/PLATFORM-CONSTITUTION.md).
**Authority:** explicit owner instructions and the Platform Constitution
prevail. This document is subordinate to the backend contract and to recorded
ADRs on security, tenancy and data. The legacy AUTHORITY design documents are
reference only; where they differ from this constitution, this constitution
governs Authority Pro.

## Preamble

Authority Pro is a multi-tenant business platform. Its shell and control
toolkit are platform property; business modules compose them instead of
inventing their own. This constitution exists so that the foundations are
decided once: a new module must find here which direction, tokens, controls,
page patterns, states, accessibility rules and evidence are expected, and must
not restart the groundwork.

Reading order for any UI work: this constitution (the rules), the
[design system](DESIGN-SYSTEM.md) (token values and current implementation
state), then the
[frontend architecture](../02-ARCHITECTURE/FRONTEND-ARCHITECTURE.md) (routes,
session and tenant state, extension points). A rule is changed only through an
explicit amendment (Article 15) or an owner-recorded decision — never by a
page-level exception.

## Article 1 — Direction: Premium Glass Graphite

1.1 The direction is **Premium Glass Graphite**: graphite and neutral gray
surfaces dominant; lime as the single functional accent (primary action, active
location, first data marker); cyan as the secondary accent (information, links,
second data series); deep ink for text; restrained depth (soft highlights,
discrete shadows, bounded translucency only where Article 7 allows it); compact,
readable and dense workspaces with a clear hierarchy.

1.2 Accent identity follows the theme through semantic tokens only: `--accent`
is lime-600 on the light theme and lime-400 on the dark theme. Full lime
(`--primitive-lime-400`) is never running text on light surfaces; the light
theme reads lime through `--accent` / `--accent-hover`. Intentional accent
surfaces use the accent pair (`--action-primary-background` with
`--action-primary-foreground`) and never a saturated lime fill over large
areas. Cyan is information and secondary data (`--info`, `--chart-sky`);
danger, warning and success hues are reserved for their semantic roles.

1.3 Typography identity: **Geist** for all interface text and **Geist Mono** for
identifiers, references, traces, code and technical values, both self-hosted in
`frontend/public/fonts/` with their `NOTICE.txt`; Arabic text falls back to the
system fonts declared in `--font-sans` (`Noto Sans Arabic`, Tahoma). Zero
external font request, zero CDN.

1.4 Prohibitions — they apply to every screen and every module:

- no color outside tokens: no raw hex, `rgb()` or `hsl()` literal in component
  CSS; computed SVG geometry (chart coordinates) is the only inline numeric
  styling allowed;
- no decorative color on running text and no large saturated accent fills;
- no emoji, ever, in labels, statuses, empty states or documentation
  screenshots;
- no accumulation of borders, icons and radii in one control; a single primary
  action per context; no duplicated icon beside a text that already says the
  same thing;
- no excessive empty space in workspaces and no invented number, percentage or
  trend to fill a dashboard — "a documented feature is not an implemented
  feature" applies to pixels too;
- no overlap, clipping or hidden action at any required width, theme or locale;
- no decorative motion (Article 6);
- no business logic, HTTP call, storage or authorization decision inside a
  shared control (Article 9);
- no API bypass: the UI never calls a route, header or field the backend does
  not expose, and never restates a permission rule on the client as a security
  control (Article 11).

1.5 A change of direction or identity requires an explicit owner instruction,
recorded as a dated note here and in the status register, and an ADR when it is
architectural.

## Article 2 — Token constitution

2.1 `frontend/src/styles.css` is the single source of truth. A token exists
only if it is defined there and described in the design system. Three layers
are mandatory:

- **Primitives** (`--primitive-*`): palette, spacing (`--primitive-space-1..8`
  = 4/8/12/16/20/24/32/40 px), radii (control 12 px, panel 16 px, overlay
  22 px, app 36 px, pill), type scale (11/13/14/16/20/24/26 px), leading
  1.15/1.45, tracking, durations 140/200/240 ms and easing
  `cubic-bezier(0.22, 1, 0.36, 1)`. Raw color values live only here, except
  the two measured semantic exceptions of 2.5.
- **Semantic aliases** (`--surface-*`, `--border-*`, `--text-*`, `--accent*`,
  `--info/success/warning/danger` with `-fg` and `-soft`, `--status-*`,
  `--focus-ring`, `--action-focus`, `--state-active`, `--data-primary`,
  `--chart-*`, `--shadow-*`, `--glass-*`, `--duration-*`, `--ease-standard`).
  Dark is the default theme declared in `:root`; the light theme overrides
  semantic values only inside `:root[data-theme='light']`; density overrides
  the table row tokens only (`:root[data-density='compact'|'spacious']`,
  default `comfortable`); `prefers-reduced-motion: reduce` zeroes the three
  durations.
- **Component tokens** (`--panel-*`, `--control-*`, `--action-primary-*`,
  `--chip-radius`, `--table-row-*`) that alias layer 2 (or layer 1 for
  geometry). A component references component tokens first, semantic tokens
  second — never primitive palette values and never raw colors.

2.2 Aliases form an acyclic graph and resolve in both themes. Adding, renaming
or removing a token requires: a real component that needs it, the definition
in `styles.css`, the design-system table updated in the same change, and a scan
proving zero undefined `var(--...)` references. No speculative catalogue; no
dead token.

2.3 Status tokens: `--status-info`, `--status-success`, `--status-error` and
`--status-warning` color text and icons. A soft background (`--info-soft`,
`--success-soft`, `--warning-soft`, `--danger-soft`) is never used alone: when
it is a background it pairs with the matching `-fg` text token. `--warning`
(amber 500) is a graphic hue, not a light-theme text color. `--border-subtle`
and `--border-strong` separate surfaces only and are never the sole boundary
of an interactive control: control boundaries use `--border-control` through
`--control-border` (measured AA non-text contrast: `#606c7d` dark, `#7d8b9e`
light). Hover and focus reinforce with `--action-focus` / `--focus-ring`
(2 px `:focus-visible` outline).

2.4 Dark is the default experience and light is a first-class theme, not an
inversion hack: every screen is built on semantic tokens so both themes work
without page-level overrides. No page declares its own `data-theme` scope;
theme, density, language and direction are set on the document element by core
services only.

2.5 Measured semantic exceptions kept as documented Authority Pro values:
`--accent-fg` (`#111113` dark, `#ffffff` light) and `--border-control`. They
are defined in layer 2 with a comment; any new layer-2 literal requires a
measured contrast rationale in the design system.

## Article 3 — Typography and content

3.1 Scale: page title uses `--primitive-font-size-title` (26 px, weight 600,
tracking `-0.03em`); body is 14 px (`--primitive-font-size-body`) on leading
`--primitive-leading-normal` (1.45); labels 13 px; section headings 16 px; card
and panel titles 20–24 px; 11 px is reserved for uppercase micro-labels (kind,
kicker over a value) and never for reading text. Dated note 2026-12-25:
existing page headings still use 24 px and will be aligned when the shared page
patterns are adopted.

3.2 Figures: metrics, amounts, counts and table figures use
`font-variant-numeric: tabular-nums`; dates, numbers and percentages are
formatted with `Intl.NumberFormat` / `Intl.DateTimeFormat` using the active
locale (`I18nService.locale`). No hand-sliced dates and no `toFixed` for
display.

3.3 Identifiers: module ids, permission ids, versions, record ids,
correlation and trace ids, digests, actor ids and code are rendered in
`--font-mono` with `dir="ltr"` (isolated), including inside RTL pages. Long
identifiers wrap with `overflow-wrap: anywhere` instead of widening a table.

3.4 Text: sentence case for headings, buttons and labels; infinitive verbs for
actions ("Enregistrer", "Rafraîchir", "Charger plus"); no technical jargon in
user-facing messages; one term per concept in every catalogue; no string
hardcoded in a template or a component — every visible text, label and
`aria-label` comes from a typed catalogue key (`TranslationKey`). Truncation is
allowed only with ellipsis on a shrinkable item (`min-width: 0`) and never
hides an action, a caption or a value needed for a decision.

3.5 Languages: French, English, Italian and Arabic (RTL). Every new or changed
key is added to all four catalogues in the same change and a spec asserts
catalogue key parity. The Arabic catalogue is a working draft until native
review; a reduced language rollout needs explicit owner approval.

## Article 4 — Color, status and icons

4.1 A status is never conveyed by color alone: it always carries a text label
and, when an icon exists, an icon that doubles that text. Icon-only
information needs an accessible name and cannot be the only carrier of a
status.

4.2 Status meanings: **info** (neutral information), **success**
(completed or healthy), **warning** (attention needed, still usable), **error**
(failed or blocked), **neutral** (no verdict: unknown, not applicable, not
loaded). "Unavailable", "denied", "loading" and "unknown" are never styled as
success. A backend measure that is absent is shown as unavailable or omitted,
never as zero.

4.3 Tones come only from the status tokens (`--status-*`, `--*-soft` with
`-fg`). The accent tone marks current, active or primary, never health.

4.4 Icons: a single inline SVG family shipped by the toolkit (no external icon
dependency without owner approval), 1.75 stroke, sizes 12/16/18/20/24,
`currentColor` or a semantic token, never thicker or taller than the text line
it accompanies. Decorative icons are `aria-hidden="true"`; icon-only controls
take their `aria-label` from the catalogue and respect the target size of
Article 8. Unicode glyphs (`✓`, `⚠`, `→`) are not controls or navigation
icons; no emoji. Directional icons (arrows, chevrons, undo, redo) mirror under
`[dir='rtl']`; neutral icons (search, close, check, lock) do not. Authority Pro
currently ships no icon dependency; the rules apply as soon as the toolkit
introduces its own inline glyphs.

## Article 5 — Layout, density, responsive and RTL

5.1 Spacing uses the spacing scale (4–40 px steps); radii come from tokens
(control 12 px, panel 16 px, overlay 22 px, pill) — a new literal radius in a
component stylesheet is a defect. Shadows are `--shadow-card` or
`--shadow-panel`, never improvised.

5.2 Density: `data-density` on the document element is `comfortable` (default),
`compact` or `spacious`. Density changes only table row padding
(`--table-row-block`, `--table-row-inline`); it never hides content, never
shrinks targets below Article 8 and never reflows the shell.

5.3 Application frame: a skip link is the first focusable element; the top bar
is sticky on `--surface-navigation` and shows the wordmark, the active tenant
and company scope (`aria-live="polite"`) and the session actions; navigation
sits on the same surface with the active item marked by background, text and
inline-start border plus `aria-current="page"`; the content region is
`<main id="main" tabindex="-1">`. Page content is capped (existing pages:
860–1180 px) and flows from the logical start. A destination is always
reachable from a visible entry in its parent area (navigation, scope page or
card), never through a hidden gesture.

5.4 Reference viewports for acceptance: 1440×900, 1280×720, 768×1024 and
390×844. The page itself never scrolls horizontally (`scrollWidth <=
clientWidth`); tables, tab strips and chip rows scroll inside their own
container, which is a keyboard-reachable region with an accessible name.
Windows and dialogs are bounded: width `min(content, 100vw - 2rem)`, bounded
height, internal scrolling, never clipped by the viewport.

5.5 RTL: `dir` is set on the document element per locale; layout uses logical
properties (`margin-inline`, `padding-inline`, `inset-inline`,
`border-inline-start/end`, `text-align: start/end`); icons mirror per 4.4;
identifiers stay LTR per 3.3. Any RTL-affecting feature is opened with
screenshots in both directions. Directional arrows expressed in CSS (for
example a chevron drawn with borders) are replaced by mirrored assets or
logical properties, not by duplicating reversed rules.

## Article 6 — Motion and feedback

6.1 Motion is functional and short: `--duration-fast` 140 ms, `--duration-base`
200 ms, `--duration-slow` 240 ms — state feedback never exceeds 250 ms — on
`--ease-standard`. CSS only; no animation library, no spring or bounce.

6.2 `prefers-reduced-motion: reduce` is mandatory: the three durations become
0 ms and every state change keeps a complete static result (a spinner becomes
static text or an unchanged label; a drawer appears in place). Reduced motion
never removes information.

6.3 Forbidden: bounce, elastic easing, parallax, scroll hijacking,
auto-carousels, endless decorative rotation, a spinner that is the only signal
of progress, animation masking a loading or error state without text, and
motion on glass surfaces while dense content scrolls.

6.4 Feedback: every action answers immediately. A busy control is
`aria-busy="true"`, disabled against duplicates and keeps its width (label
kept in layout, visually hidden, spinner centered, text equivalent present);
input is preserved. Progress and completion are announced through
`role="status"` / `aria-live="polite"`; failures through `role="alert"` or by
moving focus to the alert region. Page loading uses inline state text or
skeletons local to the region concerned; full-page blocking loaders are
limited to the initial session-restore gate. Hover, active and focus are
distinct; focus is never removed without a visible replacement.

## Article 7 — Glass and depth

7.1 Glass is reserved for floating surfaces only: dialog windows, menus,
popovers, context panels and home tiles. It never sits beneath dense table
text, dense lists or long body copy unless contrast is measured sufficient on
rendered pixels.

7.2 The current defaults are opaque (`--glass-background: var(--surface-panel)`,
`--glass-blur: 0px`, `--glass-highlight: transparent`). The legacy AUTHORITY
blur recipes are activated through tokens only, for a floating surface that
consumes them (the dialog veil and panel): soft gradient, bounded
`backdrop-filter`, inner highlight, discrete shadow — never hardcoded blur or
alpha values in a component. At most two glass layers are stacked; no large
saturated color is used as a glass background.

7.3 Fallback: when `backdrop-filter` is unsupported
(`@supports not ((backdrop-filter: blur(1px)) or (-webkit-backdrop-filter: blur(1px)))`)
or `prefers-reduced-transparency: reduce` applies, floating surfaces become
opaque (`--glass-veil-solid` veil, solid panel). Never write `backdrop-filter`
and `-webkit-backdrop-filter` in the same rule (build dedupe pitfall). Contrast
is validated on rendered pixels in both themes.

7.4 Depth is expressed by surface steps (`--surface-panel`,
`--surface-panel-raised`, `--surface-4`, `--surface-5`) plus `--shadow-card` or
`--shadow-panel`; a raised card does not pile a third border, a gradient and a
shadow.

## Article 8 — Accessibility

8.1 WCAG 2.2 AA is the design target, not a certificate: no screen is declared
accessible until verified per Article 14.

8.2 Contrast: at least 4.5:1 for ordinary text, 3:1 for large text and for
meaningful non-text indicators (control boundaries, focus ring, active
markers, chart marks) in both themes, including disabled and glass states.
Measured pairs are recorded in the design system.

8.3 Keyboard: every action is reachable and operable by keyboard alone in a
logical order; focus is always visible (Article 2.3); no focus trap outside a
modal window; the skip link is the first stop.

8.4 Modal windows: accessible name (`aria-labelledby` or `aria-label`),
`aria-modal="true"` or native `<dialog>` opened with `showModal()`; focus moves
inside on open, stays inside while open, and returns to the launching control
on close (or to a defined fallback when the launcher no longer exists).
Escape closes only the top-most dismissible window and never silently discards
entered data; a busy or non-cancellable layer blocks Escape and outside click;
background scroll is locked and restored.

8.5 Names and associations: every form control has a visible `<label for>`;
hints and inline errors are referenced by `aria-describedby`; an invalid
control sets `aria-invalid="true"` and its error text is not color-only. A
form-level failure is rendered in an alert region (`role="alert"`, focusable)
that receives focus when it appears. Error text never replaces the label.

8.6 Forms: submitting disables duplicate submission while preserving input;
a failure never clears the form; password fields support password managers
(`autocomplete`, `type="password"`) and offer a show/hide toggle with
`aria-pressed` and a catalogue label; return URLs accept only internal
`/app` or `/app/...` paths.

8.7 Tables: a caption (visible or screen-reader only); column headers with
`scope="col"`; a row header (`scope="row"`) where a key cell identifies the
row; sortable headers are buttons inside the `<th>` and set `aria-sort`;
numeric figures use tabular numerals; bounded pagination or an explicit
load-more control with a live "page x of y" or end marker; rows are tracked by
a stable identity. The scroll container has `role="region"`, `tabindex="0"`,
an accessible name and `aria-busy` while loading.

8.8 Non-text content: charts carry accessible labels, visible values and a
text equivalent when they drive a decision; icon-only controls have names;
statuses double text with an icon where available; informative images have
text alternatives and decorative ones are hidden.

8.9 Zoom and reflow: 200 % zoom and 320 CSS px width work without loss of
content and without page horizontal scroll (Article 5.4). Text containers grow
instead of clipping.

8.10 Target size: interactive targets are at least 24×24 CSS px (WCAG 2.2
minimum) and at least 44 px on touch-oriented layouts; inline text links are
exempt from the minimum but not from spacing good practice.

## Article 9 — Shared UI toolkit and component contracts

9.1 Root `frontend/src/app/ui/`. Shared controls are standalone components or
directives with `ChangeDetectionStrategy.OnPush`, signal inputs/outputs
(`input()`, `output()`), `inject()` and the built-in control flow
(`@if`, `@for`, `@switch`). No NgModule, no external UI, icon or animation
library, no `::ng-deep`.

9.2 A shared control is pure presentation: no HTTP, no service, no
authorization decision, no navigation, no storage. It receives data, labels and
identifiers through inputs, emits intents through outputs, and owns only its
ARIA contract. Callers own the state machine, the permission gating, the
catalogue keys and the error-to-message mapping.

9.3 A shared control never hardcodes a human language: visible text,
`aria-label`, loading, empty and error strings are projected or passed in by
the caller; components that format data (charts, numbers, dates) use
`I18nService.locale`. The toolkit's own glyphs are decorative
(`aria-hidden="true"`).

9.4 Every shared control ships unit specs covering its states and rendered
ARIA; styles live in its own CSS consuming tokens only; a new shared control
is listed in the design system before it is adopted. The implementation state
of each contract below is tracked in the design system.

9.5 Contracts:

| Contract | Required states and behavior |
|---|---|
| Button | Tones: primary (accent pair), secondary (transparent with `--control-border`), ghost/quiet (text action with visible focus), danger (danger tokens). States: default, hover, active, `:focus-visible`, disabled, busy. Native `<button>` with an explicit `type`; accessible name from its projected label; an icon-only use requires a catalogue `aria-label`. Busy: `aria-busy="true"`, disabled against duplicate submit, width stable (label kept in layout, spinner centered), never an empty button. |
| Input and Field | Visible `<label for>`, optional hint, inline error message. States: empty, filled, focus, invalid, disabled, readonly. The error message is referenced by `aria-describedby` and the control sets `aria-invalid="true"`; control boundary uses `--control-border`; optional trailing slot for a password show/hide toggle. |
| Table | Scroll region (name, `tabindex="0"`, `aria-busy`), caption, sticky header on `--table-head-background`, sortable header buttons with `aria-sort`, row header, hover row, density from `--table-row-*`, steady row identity, bounded pagination with a live page indicator. Loading, empty, no-match, denied and error states are rendered by the page around the table (Article 10), never as fake rows. |
| Tenant selector | Offers only the memberships and companies present in the session profile; the current tenant and company are always identifiable; choices are disabled while a switch is in flight; responses of a previous scope are ignored; no scope is persisted without authorization; an account without scope is routed to the scope page. |
| Navigation | Registry first: entries come from `core/ui/ui-contributions.ts` (closed compiled route table plus declared contributions filtered by granted permissions), never from a hand-written nav table in a template. Active location is marked by `aria-current="page"` plus background, text and inline-start border. Every link is keyboard focusable and labelled from the catalogue. Hiding an entry is usability only — the backend stays authoritative. |
| Dialog | Named modal window on the glass veil (`--glass-veil`, opaque `--glass-veil-solid` fallback), `aria-modal`, focus moved in, trapped and restored, Escape policy of Article 8.4, busy layer non-cancellable, body scroll locked, explicit destructive confirmation that names the object and the consequence. |
| Status | Text plus icon, never color alone. Tones info, success, warning, error, neutral; `unavailable` is distinct from healthy; the caller chooses announcement (`role="status"` for progress, `role="alert"` for failure). Compact inline form for chips and row statuses, block form for banners and notices. |

9.6 Charts: the chart engine (`chart-model.ts`, `app-bar-chart`, `app-donut-chart`)
is the only chart implementation. Pure layout in the model, standalone SVG
components without dependency, visible text values, accessible labels, locale
number formatting, both themes, RTL-safe logical placement, empty state when no
value is positive, five-role series palette (`--chart-series-1..5`: accent,
chart-sky, text-secondary, text-tertiary, text-primary). Charts consume only
loaded data; a denied or unavailable source removes the chart instead of
plotting zeros.

## Article 10 — Page patterns

10.1 Page frame: a landmark (`<section>` with `aria-labelledby` pointing at the
`<h1>`, or `<main>` on full-page screens such as login), exactly one `<h1>`,
an optional lead paragraph, page-level actions (refresh, create) grouped at the
logical end of the head, titles provided by `titleKey` through the localized
title strategy.

10.2 Truthful state rendering — each state is distinct in text and layout:

- **denied**: when the client profile lacks the permission, render the denied
  state with the missing permission identifier (`dir="ltr"`, mono) and do not
  call the protected endpoint;
- **loading**: status text (or skeletons) local to the region; table region
  `aria-busy`;
- **unavailable**: distinct message, with a retry action when it can help;
- **authentication**: distinct message and a link to `/login`;
- **error**: message, the trace reference when the server returned one (mono,
  LTR) and a retry action;
- **empty**: a message that says there is nothing yet — never placeholder rows
  or zeros;
- **no-match**: after a filter, a distinct message with a reset action;
- **ready**: data.

States are never collapsed into one another ("denied" is not "empty",
"unavailable" is not "error"); stale data of a previous scope is never shown
after a switch (Article 11.4).

10.3 List and table pages: filter toolbar with labelled controls (search and/or
select) and a live summary (`aria-live="polite"`); the table follows the Table
contract; sortable columns toggle ascending/descending stable order; pagination
is bounded (page size fixed, "page x of y" live, previous/next disabled at the
ends) or an explicit load-more with an end marker; row detail opens inline in a
detail row (`colspan`, toggle with `aria-expanded` and `aria-controls`, Escape
closes); copy actions announce their result in `role="status"`; list markers
use chips (`--chip-radius`) with an explicit "none" text when empty.

10.4 Detail views: definition-list grid (`dl`) of label and value; long
identifiers wrapped in mono LTR; lists of permissions, resources or
dependencies rendered as chips; missing values written out, not blank.

10.5 Forms: visible labels; groups of options in `fieldset` with `legend`;
inline validation on submit and on demand; form-level failure in the focused
alert region; busy submit; input preserved; login keeps the catalogue mapping
of failure kinds and the internal-only return URL (Article 8.6).

10.6 Scope page (`/app/tenants`): lists only the memberships and companies of
the session profile, shows the active scope, disables choices while a switch
is in flight, routes to the overview on success and to `/login` on
authentication failure.

10.7 Preferences: theme, density and language as radio groups in
`fieldset`/`legend`, applied immediately and persisted under
`authority.pro.preferences` (non-secret display preferences only); session
management lists active sessions with the current one identified, named
revocation actions, busy states and announced results.

10.8 Overlays and confirmation: follow the Dialog contract and Article 8.4. A
destructive confirmation names the target and the irreversibility; it never
pre-selects the destructive choice; nested windows close top-down.

10.9 Loading architecture: the only full-page gate is the initial session
restore; everywhere else loading belongs to the control or region it concerns
(a button, a panel, a table region) and always has a text equivalent.

10.10 Dashboards and statistics: every number is framed (label, unit, period,
source state); metrics use tabular numerals and do not jump width between
loading and ready; distribution and comparison views use the shared chart
engine; thresholds and colors follow Article 4; no metric is rendered from
anything other than a loaded backend response.

## Article 11 — Security and failure behavior

11.1 No raw HTML injection from manifests, translations, server messages,
trace ids or any backend value: dynamic content is rendered through Angular
text interpolation; no `innerHTML`, `bypassSecurityTrust*` or equivalent for
dynamic content. Links come from a reviewed allowlist: internal routes through
`routerLink` and static external URLs reviewed by the owner. Manifests
contribute route keys and permission identifiers from closed tables, never
executable strings or raw URLs.

11.2 Session credentials are never persisted in JavaScript storage: no access
or refresh token, cookie value, password or enrolment secret in
`localStorage`/`sessionStorage`. `authority.pro.preferences` contains only
`theme`, `density` and `language`. The authenticated session lives in the
HttpOnly cookie managed by the backend.

11.3 The backend is authoritative for authentication, tenant scope and
permissions. Route guards (`authGuard`, `scopeGuard`) and permission signals
in pages are navigation and usability filters only: hiding a control is not a
security control, and a denied profile check must not call the endpoint.

11.4 Tenant isolation in the client: on scope switch or logout, all
tenant-scoped data (inventory, audit records, dashboard metrics) is cleared
before the new scope is shown; responses from a previous scope or profile are
ignored; a denied or failed request never reveals the previous tenant's cached
view; nothing tenant-scoped is written to storage.

11.5 Failure display: only catalogue messages and the optional trace reference
reach the DOM. Internal exception text, stack traces, SQL, URLs and raw server
messages are never copied verbatim; failure kinds are mapped to catalogue keys
in one place (for example `errors.csrf` for a rejected CSRF token).

## Article 12 — Angular implementation conventions

12.1 Standalone components only; routes lazy-loaded with `loadComponent()`;
features under `frontend/src/app/features/<feature>/` with
`<feature>.ts/.html/.css/.spec.ts`; shared controls under
`frontend/src/app/ui/<name>/`; core services, guards and models under
`frontend/src/app/core/`; providers wired in `app.config.ts`
(`provideRouter`, `provideHttpClient`, `provideTranslateService`); no NgModule.

12.2 State: Angular signals (`signal`, `computed`, `readonly` views exposed by
services); RxJS only at the HTTP boundary; no third-party state library.
Components are `OnPush`; effects are used only for DOM side effects or
synchronization, not to derive state.

12.3 Templates: built-in control flow only (`@if`, `@for` with a stable
`track`, `@switch`); no structural directives; no method calls with side
effects; ARIA attributes bound in the template; class and style bindings over
string concatenation.

12.4 Styles: component-scoped CSS via `styleUrl`; tokens only; logical
properties; global rules belong to `styles.css`; no `::ng-deep`; no inline
`style` attributes except computed chart geometry (and CSS custom properties
set programmatically for bounded geometry).

12.5 Forms: Reactive Forms with validators; error keys from the catalogue;
validation messages tied to `aria-invalid`/`aria-describedby` per Article 8.5.

12.6 Internationalization: `TranslatePipe` and the translate directive in
templates, `I18nService.instant` for programmatic strings; keys typed by
`TranslationKey`; keys added to `fr`, `en`, `it` and `ar` together; sentences
are parameterized, never assembled from translated fragments.

12.7 DOM access: direct DOM manipulation only for focus management (alert
region, modal focus, restoring focus) through `viewChild`/`ElementRef`; no
`document` globals outside core services and tests.

12.8 Dependencies: no new runtime dependency (UI kit, icon set, animation
library, CSS framework, external font) without explicit owner approval.
Fonts stay self-hosted; the bundle stays free of external requests.

12.9 Tests: every new shared control or behavior ships unit specs asserting
rendered states and ARIA output; existing coverage thresholds stay
(statements 87, branches 80, functions 88, lines 90) and the shared toolkit
targets full branch coverage of its own code. Frontend gate: `npm run lint`,
`npm run format:check`, `npm run test:coverage`, `npm run build` in
`frontend/`; repository gate: `npm test` and `npm run check:docs` at the root.

12.10 Document attributes: `lang`, `dir`, `data-theme` and `data-density` are
written on the document element only by `I18nService` and
`PreferencesService`; route titles flow through `titleKey` and the localized
title strategy.

## Article 13 — Business-module UI playbook

This article is the reason the constitution exists: a business module composes
what is already decided instead of rebuilding it.

13.1 Before writing a template, the module author lists (a) the permissions
and UI contributions declared in the module manifest, (b) the screens and the
Article 10 pattern each one follows, (c) the controls and the Article 9
contract each one uses, (d) the tokens already available in the design system.
If a control, variant or token is missing, it is added to the shared toolkit
first — with its spec and design-system entry — and then composed. A module
never copies a shared stylesheet into its own feature folder.

13.2 A module UI owns only its feature folder: templates, component CSS
consuming tokens, component logic, catalogue keys and specs. It does not change
`styles.css`, the shell structure, the closed route table in
`core/ui/ui-contributions.ts`, the chart engine or another module's screens.
Navigation entries appear through the module's declared navigation
contribution once its route key exists in the compiled table; adding a route
key is a platform change coordinated with the UI owner. A breaking change to
a shared component's inputs, outputs or DOM contract goes through amendment
review (Article 15).

13.3 Definition of done for any module UI:

- [ ] every screen follows a page pattern; every control comes from the
      toolkit or was added to it first;
- [ ] zero raw colors, zero literal radii, zero hardcoded strings; token scan
      reports zero undefined references;
- [ ] all four catalogues updated (FR/EN/IT/AR); key parity spec green;
- [ ] every state implemented truthfully: loading, denied, unavailable,
      authentication, error with trace reference, empty, no-match, ready; no
      invented number;
- [ ] keyboard path, focus visibility and order, names and roles, status not
      color-only, target sizes, 200 % zoom and 320 px reflow;
- [ ] unit specs for new behavior; coverage thresholds met; no dependency added;
- [ ] rendered review recorded in light and dark, FR/IT and Arabic RTL, at
      1440, 1280, 768 and 390 widths — or the UI is explicitly reported as
      implemented and unit-tested but not visually accepted;
- [ ] dated delivery note in the design system and the status register with
      exact local evidence and, when pushed, the remote CI run.

## Article 14 — Acceptance, evidence and current state

14.1 "Implemented" (code exists), "unit-tested" (specs green) and "visually
accepted" (rendered evidence reviewed against this constitution) are distinct
levels. A build and unit tests alone never mark the UI tested or accepted.

14.2 Visually accepted evidence covers, for the scope claimed: login, logout,
scope switching, unauthorized audit reads, error and empty states, all locales
including Arabic RTL, both themes, keyboard and dialog focus, 200 % zoom and
narrow viewports (390 and 320 px), with measured contrast and focus visibility
on rendered pixels. Evidence is recorded with dated notes and screenshots or
reproducible measurements; claims without content are not proof.

14.3 Token values and spacing copied from the owner-validated legacy
constitution are approved as direction; their rendered review in light, dark
and Arabic RTL is still required before they are marked visually accepted.

14.4 State at this revision (2026-12-25): the token layers, self-hosted fonts,
chart primitives and the seven screens (login, scope selection, overview,
inventory, audit, preferences, shell) are implemented and unit-tested locally;
the shared toolkit contracts are tracked in the design system; the rendered
visual acceptance, contrast measurement, zoom and target-size checks are not
done and remain open (see the
[current state](../15-FOUNDATION-9.5/CURRENT-STATE.md)).

14.5 Every UI change that alters a status, a token, a contract or a page
pattern adds a dated additive note to the design system and to the status
register (current state and evidence matrix), keeps the documentation counters
valid and passes `npm run check:docs`. Remote CI is claimed only for the named
run verified with `gh run list` / `gh run watch`.

## Article 15 — Amendments

15.1 This constitution is amended by explicit owner instruction, recorded as a
dated additive note in this document and in the status register; history is
never rewritten. A change to a token value, the direction or a shared
component contract requires the design-system entry, before/after screenshots
in light and dark and Arabic RTL, and a contrast and focus check.

15.2 Contradictions between this constitution, the design system and the code
are resolved in favor of this constitution; the drift is corrected in the same
change (code or dated documentation note), never left silent. A rule that
cannot be met yet is recorded as an open limit with its reason, as Article 14
does.

## Compliance checklist

For every new screen or module UI:

- [ ] Composed from the toolkit; no private copy of a shared style.
- [ ] No raw color, no literal radius, no hardcoded string.
- [ ] Token added or renamed only with `styles.css` and the design system.
- [ ] All states rendered truthfully; denied never calls the protected route.
- [ ] Keyboard, focus, ARIA names/roles/states, status not color-only, target
      sizes.
- [ ] Four catalogues updated; RTL-safe logical CSS; identifiers LTR.
- [ ] Specs added; frontend gate green; root `npm test` and `check:docs` green.
- [ ] Rendered review recorded (light/dark, FR/IT/AR-RTL, 1440/1280/768/390) or
      the UI is explicitly marked not visually accepted.

## Related documents

- [Design system](DESIGN-SYSTEM.md)
- [Frontend architecture](../02-ARCHITECTURE/FRONTEND-ARCHITECTURE.md)
- [Test strategy](../11-QUALITY-AND-TESTING/TEST-STRATEGY.md)
- [MVP requirements](../01-PRODUCT/REQUIREMENTS-MVP.md)
- [Platform Constitution](../00-GOVERNANCE/PLATFORM-CONSTITUTION.md)
- [Documentation standards](../00-GOVERNANCE/DOCUMENTATION-STANDARDS.md)
- [Current state](../15-FOUNDATION-9.5/CURRENT-STATE.md)
