# Design System

**Decision status:** PROPOSED token and component specification.
**Implementation status:** IMPLEMENTED IN PART (2026-12-23): the three token layers and two SVG chart primitives exist in code and pass the local frontend checks; no browser review, screenshot or contrast measurement has been produced and the Button, Input, Table, Tenant selector, Navigation, Dialog and Status contracts remain unimplemented.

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

## Ownership, versioning and tests

UI contributions register known route/component keys and declared permissions, not executable strings. A breaking shared component contract needs N1 review. Token changes require before/after screenshots in light/dark and Arabic RTL plus contrast and focus checks. No screenshot or component implementation exists yet.

## Related

- [UI constitution](UI-CONSTITUTION.md)
- [Frontend architecture](../02-ARCHITECTURE/FRONTEND-ARCHITECTURE.md)
