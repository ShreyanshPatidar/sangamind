---
name: indas-ui-helper
description: Build, configure and debug screens with the indas-ui React library - setup (tokens, Tailwind, providers), choosing the right component, theming, forms, modals, alerts, dashboards, charts, KPI cards, and the DataGrid. Use when an app imports indas-ui, when the user says "Indas UI" or "DataGrid", or for a table, grid, dropdown, date picker, modal, filter bar, chart or KPI card in such an app.
when_to_use: 'Use for any work with indas-ui (the npm package or an in-repo copy): adding it to a project, "which Indas component", "must be used within a Provider", unstyled or invisible components, wrong colours or dark mode, a dropdown or tooltip hidden behind a modal, FilterBar, charts, KPI cards, and every grid problem - row selection, frozen columns, filters, search, export, print, card view, slow grid. Load before reading the library code.'
---

# Indas UI Helper

`indas-ui` is a React library for business apps: Tailwind tokens, Radix primitives, Lucide icons, a
large DataGrid, dashboards and charts. Written against 0.1.25; on an older version upgrade first,
because several fixes below arrived in it.

Read the reference for the job before writing code. Each has a full working screen to copy and the traps
found by running it:

| Job | Read |
|---|---|
| Table, grid or list | `references/datagrid.md` |
| Form, dialog, dropdown, date, upload, message, phone behaviour | `references/forms-and-dialogs.md` |
| Filters, periods, KPI cards, charts, drill-down | `references/dashboards.md` |
| Page layout, theme, rebranding, language, chat, use outside Next.js | `references/layout-and-theme.md` |

- **Exact props:** read the installed types, never guess a prop name:
  `node_modules/indas-ui/dist/components/**/*.d.ts`. They match the installed version; this file may not.
- **How it looks and where it goes:** the `ui-design` skill. This one covers how the library works.

If the app wraps the library in its own adapters (often `src/components/ui/`), use the adapter, not the
library directly. If it has an in-repo copy, import from there. The project's own rules win over these.

## Setup

1. `npm install indas-ui lucide-react`
2. Tokens, colour names and class scanning:

   ```css
   /* Tailwind 4 (paths relative to this file) */
   @import "tailwindcss";
   @import "indas-ui/tokens.css";
   @config "indas-ui/tailwind-preset";
   @source "../node_modules/indas-ui/dist";
   ```

   Tailwind 3: import `indas-ui/tokens.css`, use `presets: [require('indas-ui/tailwind-preset')]`, and add
   `./node_modules/indas-ui/dist/**/*.{js,cjs}` to `content`.

   An app that already defines `primary`, `border`, `muted` and so on (shadcn does) keeps its own, and
   needs only the missing `bg-*`, `fg-*`, `bd-*` and `*-hover` names added.

   **Check it worked:** a primary `Button` has a filled background and a `Textarea` a light grey border, not black.
3. Theme classes on `<html>`: `class="theme-default light"`. Variants: default, red, green, purple,
   orange, black, each with `light` or `dark`.
4. Providers. Most components read a context and throw without it. This set covers the grid, forms,
   modals and layout:

   ```tsx
   'use client'
   import type { ReactNode } from 'react'
   import type { SessionUser } from 'indas-ui/providers'
   import { DeviceProvider, GlobalAlertProvider, LanguageProvider, SearchPreferencesProvider, SessionAdapterProvider } from 'indas-ui/providers'

   const signOut = async () => { /* the app's own sign-out */ }

   export function IndasProviders({ user, children }: { user: SessionUser | null; children: ReactNode }) {
     return (
       <SessionAdapterProvider user={user} signOut={signOut}>
         <DeviceProvider>
           <LanguageProvider>
             <GlobalAlertProvider>
               <SearchPreferencesProvider>{children}</SearchPreferencesProvider>
             </GlobalAlertProvider>
           </LanguageProvider>
         </DeviceProvider>
       </SessionAdapterProvider>
     )
   }
   ```

   - Keep `signOut` stable (module level or `useCallback`); a new function each render re-runs every
     consumer.
   - An app on next-auth uses `AuthSessionProvider` from `indas-ui/auth` instead.
   - Add `CurrencyProvider` only for currency components: it fetches exchange rates from outside.

## Import from subpaths

`indas-ui/ui`, not `indas-ui`: the root entry reaches every part of the library, charts included.

| Need | Component | From `indas-ui/…` |
|---|---|---|
| Button, link-style or icon action | `Button` (`variant`, `loading`, `icon`, `iconOnly`) | `ui` |
| Text field with label and error | `Input`, `Textarea` | `ui` |
| Pick one or many, search, create | `Dropdown` (`multiSelect`, `searchable`, `onCreateOption`) | `forms` |
| Date, range, date and time | `DatePicker` (`mode="range"`), `DateTimePicker` | `forms` |
| File upload | `FileAttachment` | `forms` |
| Switch between modes or sections | `Tabs` | `ui` |
| Status chip | `Badge`, `BooleanBadge` | `ui` |
| Form in a dialog | `StandardModal` (header, footer and save built in) | `modals` |
| Custom dialog | `Modal`, `ModalContent`, `ModalHeader`, … | `ui` |
| Success, error, confirm message | `useQuickAlert()` → `showSuccess`, `showError`, `showConfirmation` | `providers` |
| Table or list | `DataGrid` | `datagrid/grid` |
| Dashboard filters and date range | `FilterBar`, `rangeFromSelection` | `dashboard` |
| KPI card | `KpiTrend`, `KpiComparison`, `KpiBreakdown`, `KpiQuickStats`, … | `kpi` |
| Chart | `BarChart`, `LineChart`, `DonutChart`, `Sparkline`, … inside `ChartCard` | `charts` |
| Page shell, side panel | `AppShell`, `Page`, `SidePanel` | `layout` |
| AI chat | `Messages`, `MultimodalInput` | `chat` |
| Loading | `Skeleton`, `SkeletonTable`, `Loading` | `ui` |

## Colours

Tokens are RGB triplets, so use the class or wrap the variable: `bg-bg-surface`, `text-fg-muted`,
`border-bd-default`, or `rgb(var(--color-primary))`. Never a raw hex or `text-red-600`: it breaks dark
mode and every brand theme. To rebrand, add your own theme class (`references/layout-and-theme.md`);
don't restyle components. Write class names out in full: Tailwind can't see `` `bg-${name}` ``.

## Traps

| Symptom | Cause | Fix |
|---|---|---|
| "must be used within a …Provider" | Provider missing above the component | Setup, step 4 |
| Component has no styling | Tailwind isn't scanning the package | `@source`, setup step 2 |
| Primary button has no fill, field borders are black, dark mode has black text | The preset isn't loaded, or the version is before 0.1.25 | Setup step 2 |
| Date field stays empty although it has a value, or fills in today by itself | Version before 0.1.25 | Upgrade |
| Date filter in the grid changes nothing | Version before 0.1.25 | Upgrade |
| Tooltip or menu hidden behind a modal | They sit at `z-50`, modals at `z-[100]` | Give the content a higher z class, e.g. `className="z-[110]"` |
| Empty option can't be chosen in `Dropdown` | Radix Select rejects `""` as a value | Use a token such as `"all"` and map it back |
| Navigating right after closing a modal on a phone does nothing | Closing calls `history.back()`, which undoes a push in the same tick | Navigate after the `popstate` event |
| Outside Next.js: `next/…` not found, or a blank page with "process is not defined" | The app isn't using the Vite plugin | `indas()` from `indas-ui/vite`: `references/layout-and-theme.md` |
| Tab freezes after adding `ThemeProvider` | Version before 0.1.25 | Upgrade |
| Every page 500s after upgrading | Installed under a running dev server | Stop the server, install, start it again |
| `ETARGET` on a version just published | npm's cached version list | `npm install indas-ui@<version> --prefer-online` |

## Not React

`indas-ui/web-components` (with `indas-ui/web-components.css`) ships five HTML tags: `indas-button`,
`indas-badge`, `indas-input`, `indas-card` and `indas-data-grid`. Nothing else exists as a tag. Tokens alone: `indas-ui/tokens.json`, or `indas-ui/tokens.dart` for Flutter.

## If the library itself is wrong

A bug or missing prop belongs in the library, not in a workaround copied into each app. Check first that
the installed version is current (`npm view indas-ui version`). npm never reuses a version number, so
group small library changes into one release.
