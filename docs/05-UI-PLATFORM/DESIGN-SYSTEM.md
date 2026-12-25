# Design System

**Decision status:** PROPOSED token and component specification.
**Implementation status:** IMPLEMENTED IN PART (2026-12-23): the three token layers and two SVG chart primitives exist in code and pass the local frontend checks; no browser review, screenshot or contrast measurement has been produced and the Button, Input, Table, Tenant selector, Navigation, Dialog and Status contracts remain unimplemented. Dated update 2026-12-23 (constitution copy): the three token layers now carry the legacy AUTHORITY Premium Glass Graphite constitution copied on owner instruction (Graphite palette, lime functional accent, cyan secondary, self-hosted Geist + Geist Mono, radii 12/16/22/36 px, motion 140/200/240 ms); the candidate table below stays as the original proposal and is superseded by the dated update block; browser review, screenshots, contrast measurement and the seven shared contracts remain open.

## Token ownership

Use three layers: primitives (raw palette, spacing and typography), semantic aliases (surface, text, action, error, focus), and component tokens (button, input, table, navigation). Components reference semantic/component tokens, never arbitrary raw colors. Theme switching overrides semantic values; it does not duplicate component CSS.

## Candidate values

| Primitive | Proposed value | Intended use |
|---|---|---|
| neutral-950 / neutral-900 | #101318 / #191E26 | Dark application/surface |
| neutral-50 / neutral-0 | #F6F7F9 / #FFFFFF | Light application/surface |
| neutral-200 / neutral-700 | #D8DEE8 / #384252 | Text or border by theme |
| blue-300 / blue-700 | #91B9FF / #1D4ED8 | Focus/accent per theme |
| space-1 / 2 / 3 / 4 / 6 | 4 / 8 / 12 / 16 / 24 px | Layout rhythm |
| radius-control / panel | 6 / 10 px | Restrained rounding |
| font-body / compact / title | 14 / 12 / 22 px | Workspaces and headings |
| duration-fast | 120 ms | Optional transition; zero under reduced motion |

These values are candidates, not measured accessible combinations. Define explicit foreground/background pairs and test the rendered output, including glass opacity and disabled states. Prefer system fonts with Arabic coverage and no external font request dependency.

## Semantic and component mapping

`surface.app`, `surface.panel`, `text.primary`, `text.secondary`, `border.control`, `action.primary`, `status.error`, `focus.ring` map to theme-appropriate primitives. `button.primary.background` references `action.primary`; `input.focus.border` references `focus.ring`; `table.row.hover` references a semantic interaction surface.

Aliases must form an acyclic graph and resolve in both themes. Add tokens only when a real component needs them; no speculative hundreds-token catalogue.

## Component contracts

| Component | Required states and behavior |
|---|---|
| Button | Default/hover/active/focus/disabled/busy; accessible name; no width jump while busy |
| Input | Empty/filled/focus/error/disabled; visible label; error association; password manager support |
| Table | Loading/empty/error/data; stable row identity; headers and caption; bounded pagination; scroll container |
| Tenant selector | Only allowed scopes; current scope clear; disabled during invalid transition; canceled stale requests |
| Navigation | Active location, keyboard focus, accessible collapsed labels, parent links |
| Dialog | Named modal, focus trap/restore, Escape policy, explicit destructive confirmation |
| Status | Text and icon, not color alone; unavailable is not healthy |

Density is semantic: propose 36px compact table rows and 44px comfortable controls, subject to target size and zoom checks. Responsive behavior may scroll tables but must not hide permission/error actions or trap keyboard users.

Dated update — 2026-12-23 (code implemented; the figures above remain the
proposal where they differ from the tokens already in service):

- Three layers live in `frontend/src/styles.css`: primitives (`--primitive-*`
  palette, space, radius, font sizes, duration, easing), semantic aliases
  (`--surface-*`, `--border-*`, `--text-*`, `--action-focus`, `--state-active`,
  `--data-primary`, `--status-*`, `--chart-track`, `--chart-series-1..6`,
  `--duration-fast`, `--ease-standard`)
  and component tokens (`--panel-*`, `--control-*`, `--chip-radius`,
  `--table-row-*`). The light theme overrides semantic aliases only; the compact
  density overrides table row tokens only; `prefers-reduced-motion: reduce` sets
  `--duration-fast: 0ms`. The overview page consumes the panel and control
  tokens instead of literal values.
- Shared UI primitives live under `frontend/src/app/ui/`. The first lot delivers
  the chart engine: `chart-model.ts` (pure bar and donut layout, locale number
  and share formatting) and the standalone components `app-bar-chart` and
  `app-donut-chart` (SVG, no external dependency, visible text values plus
  accessible labels, series palette in both themes, RTL-safe logical layout,
  empty state when no value is positive). The overview charts only the loaded
  inventory: owned resources and declared permissions per module; no invented
  number is displayed and the charts are absent when the inventory is denied or
  unavailable.
- Local verification on 2026-12-23: frontend `npm run lint`, `npm run
  format:check`, `npm run test:coverage` (150 tests across 21 files; 100% on
  `app/ui/charts`; overall 93.08% statements, 85.15% branches, 99.56% functions,
  94.84% lines) and `npm run build` green. No backend, schema, migration,
  dependency, container or database change; the main database stays at V1.
  Remote verification: CI run 51290743032 at `cf60bea` passed all five jobs on
  2026-12-23.
- Not demonstrated: rendered screenshots in light, dark and Arabic RTL, contrast
  measurements, zoom and target-size checks. The screenshot rule above therefore
  stays open, and the UI constitution still cannot be marked browser-tested.

Dated update — 2026-12-23 (graphic constitution copied from the legacy
AUTHORITY project, owner instruction):

- Owner instruction: keep Authority Pro's constitution documents in place and
  copy the same graphic constitution from the legacy AUTHORITY project (not
  from Authority Pro's own prototype). Reference only, nothing else imported:
  `docs/design/referentiel/VISUAL-CONSTITUTION.md` ("Constitution graphique
  AUTHORITY", owner-validated 2026-12-21), `docs/design/referentiel/DESIGN-TOKENS.md`,
  `apps/web/src/app/globals.css` (values), `apps/web/src/app/fonts/` (Geist and
  Geist Mono variable WOFF2, npm `geist` 1.10.0, SIL OFL 1.1) and
  `apps/web/src/components/analytics/charts.tsx` (`SERIES_COLORS`).
- Direction "Premium Glass Graphite": graphite surfaces dominant; lime is the
  single functional accent (action, active state, data marker; light theme uses
  lime-600 `#4d7c0f` for AA, dark uses lime-400 `#c7f33c`); cyan is the
  secondary accent (information, link, charts); Geist for text and Geist Mono
  for technical and data text; short motion ≤250 ms (140/200/240 ms,
  `cubic-bezier(0.22, 1, 0.36, 1)`); no emoji, no color outside tokens, no
  decorative color on running text.
- Tokens now in `frontend/src/styles.css`, three layers kept: primitives
  `--primitive-graphite-0..950`, `--primitive-ink*`, `--primitive-lime-*`,
  `--primitive-cyan-*`, `--primitive-success/warning/danger-*`, space
  4/8/12/16/20/24/32/40 px, radii 12/16/22/36 px + pill, type scale
  11/13/14/16/20/24/26 px, leading 1.15/1.45, tracking title/nav; semantic
  aliases with dark as the default in `:root` (page graphite-950, shell 900,
  cards 850, raised 800) and a `:root[data-theme='light']` override only (page
  graphite-200, shell 100, cards white, raised graphite-50); `--accent`,
  `--accent-hover`, `--accent-fg`, `--accent-muted`, `--chart-sky*`,
  `--info/success/warning/danger` with `-fg` and `-soft` variants,
  `--focus-ring`, `--shadow-card`, `--shadow-panel`, and opaque `--glass-*`
  defaults (the legacy `[data-surface="glass"]` blur recipes are not ported yet:
  no floating surface consumes them before the Dialog contract exists).
  Density `compact` (0.4rem/0.75rem) and `spacious` (0.85rem/1.25rem) override
  the table cell tokens; reduced motion zeroes all three durations.
- Mapping to the token names components already consume: `--surface-app` and
  `--surface-canvas` = page, `--surface-navigation`/`--surface-shell` = shell,
  `--surface-panel`/`--surface-panel-raised` = surface-2/surface-3,
  `--text-primary/secondary/tertiary` = fg/fg-muted/fg-subtle,
  `--border-subtle`/`--border-strong` = legacy alpha borders, `--state-active`
  and `--data-primary` = accent, `--status-info/error/warning` = info /
  danger-fg / warning-fg in both themes. The candidate table above
  (`neutral-*`, `blue-*`, 6/10 px radii, 120 ms, 22 px title, system fonts) is
  superseded by this copy and stays as the original proposal.
- Authority Pro addition, documented rather than silently copied: the legacy
  border alphas stay below 3:1 non-text contrast, so the measured
  `--border-control` (`#606c7d` dark, `#7d8b9e` light) is kept for control
  boundaries to preserve WCAG 2.2 AA non-text contrast.
- Charts: the series palette follows the legacy role order — accent, chart-sky
  (cyan), fg-muted, fg-subtle, fg — five roles cycling (`SERIES_COUNT = 5`,
  `series-1..5`), the chart model spec and donut CSS updated accordingly.
- Fonts: `frontend/public/fonts/geist-latin-var.woff2`,
  `geist-mono-latin-var.woff2` and `NOTICE.txt` copied unmodified; `@font-face`
  weight 100 900, `font-display: swap`; `--font-sans` = Geist, "Segoe UI",
  "Noto Sans Arabic", Tahoma, system-ui; `--font-mono` = Geist Mono; code and
  the login, audit and tenants trace identifiers use `--font-mono`.
- Adopted by existing screens without redesign: login primary action uses the
  lime accent pair (`--action-primary-background/-hover/-foreground`), login
  panel and control radii use the tokens (16 px / 12 px), overview links use
  the accent, `index.html` theme-color `#0B0B0D`, body 14 px / 1.45 Geist.
- Local verification on 2026-12-23: `npm run lint`, `npm run format:check`,
  `npm run test:coverage` (150 tests across 21 files; overall 93.08% / 85.15%
  / 99.56% / 94.84%, thresholds unchanged) and `npm run build` green; the build
  emits `dist/frontend/browser/fonts/` with both WOFF2 files and `NOTICE.txt`.
- Not demonstrated: no browser render of the copied fonts, palette or radii in
  light, dark and Arabic RTL, no screenshot, contrast measurement, zoom or
  target-size check. Visual acceptance stays open. Remote verification: CI run
  51301925940 at `8b4afb6` passed all five jobs on 2026-12-23.

## Ownership, versioning and tests

UI contributions register known route/component keys and declared permissions, not executable strings. A breaking shared component contract needs N1 review. Token changes require before/after screenshots in light/dark and Arabic RTL plus contrast and focus checks. No screenshot or component implementation exists yet.

Dated note 2026-12-23: the three token layers, the chart primitives and the copied constitution now exist in code; before/after screenshots and the Button, Input, Table, Tenant selector, Navigation, Dialog and Status contracts still do not.

Dated note 2026-12-23 (socle audit pass): the only undefined token reference
in frontend CSS (`--state-danger` in `preferences.css`) was replaced by
`--status-error`; a scan of every `var(--...)` use against the definitions
reports 147 defined tokens and 0 undefined references. The seven shared
contracts remain a PROPOSED specification and are not implemented; browser
review, screenshots, contrast measurement and target-size checks stay open.
Remote verification: CI run 51357653288 at `ec6cc79` passed all five jobs on
2026-12-23.

Dated update — 2026-12-25 (UI/DX socle: standing constitution and first shared
contracts):

- Owner instruction 2026-12-25 made `UI-CONSTITUTION.md` the standing UI
  reference for every business-module screen, so that modules compose the
  shared toolkit instead of re-implementing controls. The constitution was
  rewritten in place (status APPROVED AS THE STANDING UI REFERENCE,
  implementation still IMPLEMENTED IN PART). This design system stays the
  token and contract record; the contracts table above is the target state.
- First two contracts are now IMPLEMENTED and UNIT-TESTED locally under
  `frontend/src/app/ui/`:
  - Button — `app-button` (`button/button.ts`, `button.html`, `button.css`):
    variants `primary`, `secondary`, `ghost`, `danger`; native `type` (default
    `button`); `small` and `block` boolean inputs; `disabled`; `busy` disables
    the control, sets `aria-busy="true"`, shows an inline spinner marked
    `aria-hidden`, and keeps the label in the layout at zero opacity so the
    accessible name and width do not jump; `ariaLabel`, `pressed`, `expanded`
    and `controls` inputs are forwarded to the inner native button; hover,
    focus and disabled states come from tokens; reduced motion stops the
    spinner animation. Clicks bubble from the inner button to host listeners
    and native `disabled` blocks them while busy.
  - Status — `app-status` (`status/status.ts`, `status.html`, `status.css`):
    tones `neutral`, `info`, `success`, `warning`, `error`, each paired with
    an inline SVG glyph (`1.75` stroke, `aria-hidden`), so text and icon never
    rely on color alone; the caller sets the announcement role
    (`role="status"` or `role="alert"`) on the host; tone colors come from
    `--status-*`.
- Adopted without redesign in every existing screen: login (session notices,
  password toggle, submitting state, failure alert with trace), shell (logout
  busy state), tenants (status messages, scope choices), audit (refresh,
  retry, load-more busy, every load and error state), inventory (refresh,
  retry, reset filters, detail toggle with `aria-expanded` and
  `aria-controls`, copy digest, pager, every state), overview (refresh, retry,
  every state; metric values use tabular numerals) and preferences (retry,
  per-session revocation with busy state, revoke-others, feedback and summary
  states). Feature-local `.ghost`, `.secondary` and `.action` button CSS was
  removed; touched radii and chips in feature CSS now use `--panel-radius`,
  `--control-radius` and `--chip-radius`. The native sortable column headers
  of the inventory table stay as they are until the Table contract exists.
- Local verification on 2026-12-25: frontend `npm run lint`,
  `npm run format:check`, `npm run test:coverage` (167 tests across 23 files;
  100% on `app/ui/charts`, `app/ui/button` and `app/ui/status`; overall 93.32%
  statements, 86.06% branches, 99.57% functions, 93.87% lines; thresholds
  unchanged) and `npm run build` green. No backend, schema, migration,
  dependency, container or database change; the main database stays at V1.
  Remote verification: CI run 51759226074 at `6613af9` passed all five jobs on
  2026-12-25 (remote frontend log: 167 tests across 23 files).
- Still open: the Input/Field, Table, Tenant selector, Navigation and Dialog
  contracts remain unimplemented; no rendered browser acceptance, screenshot,
  contrast measurement, zoom or target-size check exists, so the screenshot
  rule above stays open.

## Related

- [UI constitution](UI-CONSTITUTION.md)
- [Frontend architecture](../02-ARCHITECTURE/FRONTEND-ARCHITECTURE.md)
