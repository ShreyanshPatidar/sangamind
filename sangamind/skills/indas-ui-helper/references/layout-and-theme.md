# Page layout, theme and other frameworks

Contents: page layout · tabs, panels, footers · theme · rebranding · language · chat · outside Next.js · loading

## Page layout

`Page` gives a title, description, actions on the right and padding:

```tsx
import { useState } from 'react'
import { Plus } from 'lucide-react'
import { Page } from 'indas-ui/layout'
import { Button, Card, CardContent, CardHeader, CardTitle, StatsCard, StatsGrid, Tabs } from 'indas-ui/ui'

export function CustomerPage({ onNew }: { onNew: () => void }) {
  const [tab, setTab] = useState('overview')
  return (
    <Page title="Customer" description="Orders, dues and contacts" actions={<Button icon={Plus} onClick={onNew}>New order</Button>}>
      <div className="space-y-4">
        <Tabs tabs={[{ id: 'overview', label: 'Overview' }, { id: 'orders', label: 'Orders' }]} activeTab={tab} onTabChange={setTab} />
        <StatsGrid columns={3}>
          <StatsCard title="Orders" value={42} />
          <StatsCard title="Due" value="1,20,000" variant="warning" />
          <StatsCard title="Last order" value="12 Oct" />
        </StatsGrid>
        <Card>
          <CardHeader><CardTitle>Notes</CardTitle></CardHeader>
          <CardContent className="text-fg-muted">Nothing yet.</CardContent>
        </Card>
      </div>
    </Page>
  )
}
```

- **Don't pass `sidebar` to `AppShell`, or use `DynamicSidebar`, in a new app.** Its menu comes from the
  library's own backend API, not from props. Build the navigation from the app's own routes.
- One primary `Button` per screen; the rest `secondary` or `ghost`. An `iconOnly` button needs
  `tooltip` and `aria-label`. `fab` turns the main action into a floating button on phones.

## Tabs, panels, footers

| Need | Component |
|---|---|
| Switch the content | `Tabs` (`tabs`, `activeTab`, `onTabChange`); render the content yourself |
| Radix tab panels | `RadixTabs` with `TabsList`, `TabsTrigger`, `TabsContent` |
| Steps of a long form | `HeaderSteps` (`steps`, `currentStep`, `onStepClick`) |
| Searchable list down one side | `SidePanel` (`categories`, `activeItemId`, `onItemSelect`) |
| Totals and buttons fixed at the bottom | `Footer` (`kpis`, `actions`, `sticky`) |
| Status filters with counts | `FilterBadgeGroup`: badges on desktop, a dropdown on phones |

## Theme

The theme is two classes on `<html>`, `theme-<variant> light|dark`. Simplest for an app with one brand:
write the classes in the layout and toggle `dark` / `light` yourself.

`ThemeProvider` (from `indas-ui/providers`) lets users pick; the choice is saved in the browser. Read and
change it with `const theme = useTheme()` → `theme.setVariant('green')`, `theme.toggleMode()`.
Things to know:

- It follows the computer's dark mode unless you pass `enableSystem={false}`.
- It puts the theme on `<html>` after the first paint, so a saved dark theme flashes light first. In a
  server-rendered app, render `ThemeScript` in the `<head>` to stop that. It takes the same default in
  another shape: `<ThemeScript defaultTheme="green" defaultMode="light" />` goes with
  `<ThemeProvider defaultTheme={{ variant: 'green', mode: 'light' }}>`. It doesn't read the computer's
  dark mode, so pass `enableSystem={false}` if a first visit must not switch.
- `useTheme` throws outside the provider.

## Rebranding

Give the brand its own theme class instead of overriding a built-in one: the built-in blocks use
`!important`, so a plain override of `.theme-default` does nothing.

```css
/* after the tokens import; then <html class="theme-brand light"> */
.theme-brand.light { --color-primary: 21 94 117; --color-primary-hover: 14 116 144; --color-primary-subtle: 236 254 255; --color-primary-foreground: 255 255 255; }
.theme-brand.dark  { --color-primary: 103 232 249; --color-primary-hover: 165 243 252; --color-primary-subtle: 22 78 99; --color-primary-foreground: 8 51 68; }
```

Set the dark block even if the light one looks fine: the default navy is almost invisible on a dark
surface. `ThemeProvider` only knows the built-in names, so don't combine it with your own class.

Token families, each usable as a Tailwind class (`bg-bg-surface`, `text-fg-muted`, `border-bd-default`)
or as `rgb(var(--…))`:

- Backgrounds `--bg-*`: app, surface, subtle, hover, selected, header, sidebar, overlay
- Text `--fg-*`: default, muted, subtle, inverse, accent. Borders `--bd-*`: subtle, default, medium, strong, accent
- Meaning `--color-*`: primary, secondary, tertiary, accent, success, warning, error, info, each with
  `-hover`, `-subtle`, `-muted`
- Grid only: `--grid-*`

Check contrast in both modes after a rebrand: text 4.5:1, icons and borders 3:1.

## Language

`useLanguage()` gives `t(key)`, where the key is the English text; an unknown key comes back as it is.
The dictionaries (hi, fr, de, es) ship inside the library, so an app's own words are not translated:
use the app's own i18n for those.

## Chat

`Messages` (list, markdown, copy, feedback) and `MultimodalInput` (text, files, voice) are display only:
you send, stream and store. For an AI reply in progress set `isLoading` on both, and `onStop` on the
input. `renderBotContent` replaces markdown for special answers. Voice listens in `en-IN` unless you
set `speechLang`.

## Outside Next.js

In Vite, add the package's plugin. It stands in for `next/navigation` and `next/link` and defines the
settings the library reads, so don't install `next`:

```ts
// vite.config.ts
import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import indas from 'indas-ui/vite'

export default defineConfig({ plugins: [react(), indas()] })
```

- Links and `router.push` then load the whole page. To use the app's own router, pass
  `indas({ navigation, link })` full paths to two small modules: one exporting `useRouter` (`push`,
  `replace`, `back`) and `usePathname`, one whose default export is a link component taking `href`.
- Settings go in `env`: `indas({ env: { NEXT_PUBLIC_API_BASE_URL: '…' } })`.
- Server rendering works through the same plugin.
- `indas-ui/auth` also needs `next-auth`: outside Next.js use `SessionAdapterProvider`.
- Another bundler needs the same three things by hand: an alias for each of the two modules
  (`node_modules/indas-ui/vite/next-navigation.js` and `next-link.js`) and the `process.env` names in
  `node_modules/indas-ui/vite/index.js`.

## Loading and empty states

`Skeleton` for the shape of a page, `SkeletonTable` for a list, `loading` on `DataGrid`, `Button` and
the KPI cards. `LoadingOverlay` blocks the screen; keep it for work that must not be interrupted. The
grid says "No data available" by itself; for a first-run screen, render your own message instead.
