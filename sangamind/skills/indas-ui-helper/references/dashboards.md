# Dashboards: filters, KPI cards, charts

Contents: a full dashboard · periods · FilterBar · KPI cards · charts · colours and numbers · drill-down

## A full dashboard

```tsx
import { useMemo, useState } from 'react'
import { BarChart, ChartCard, DonutChart, formatCompactNumber } from 'indas-ui/charts'
import { buildContextLabel, FilterBar, getFiscalStartYear, rangeFromSelection, type TimeFilterSelection } from 'indas-ui/dashboard'
import { KpiBreakdown, KpiTrend } from 'indas-ui/kpi'
import { useLanguage } from 'indas-ui/providers'

type Sale = { date: string; region: string; month: string; amount: number }
const dayOf = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`

export function SalesDashboard({ sales }: { sales: Sale[] }) {
  const { t } = useLanguage()
  const fyStart = getFiscalStartYear()
  const [selection, setSelection] = useState<TimeFilterSelection>({ type: 'Year', years: ['this'] })
  const [region, setRegion] = useState('all')

  const rows = useMemo(() => {
    const { from, to } = rangeFromSelection(selection, fyStart)
    return sales.filter((s) => s.date >= dayOf(from) && s.date <= dayOf(to) && (region === 'all' || s.region === region))
  }, [sales, selection, fyStart, region])

  const total = rows.reduce((sum, r) => sum + r.amount, 0)
  const by = (key: 'month' | 'region') =>
    [...rows.reduce((m, r) => m.set(r[key], (m.get(r[key]) ?? 0) + r.amount), new Map<string, number>())].map(([name, value]) => ({ name, value }))

  return (
    <div className="space-y-4">
      <FilterBar
        title={t('Sales')}
        contextLabel={buildContextLabel(selection, fyStart, undefined, undefined, t)}
        fiscalStartYear={fyStart}
        timeFilter={selection.type}
        timeFilterSelection={selection}
        onTimeFilterChange={(type) => setSelection({ type })}
        onTimeFilterSelectionChange={setSelection}
        hideDateRange
        filters={[{ id: 'region', label: t('Region'), type: 'dropdown', options: [{ value: 'all', label: t('All') }, { value: 'North', label: 'North' }, { value: 'South', label: 'South' }] }]}
        filterValues={{ region }}
        onFilterChange={(_, value) => setRegion(String(value))}
        onReset={() => setRegion('all')}
      />
      <div className="grid gap-4 md:grid-cols-2">
        <KpiTrend title={t('Total sales')} value={formatCompactNumber(total)} change={12} changeUnit="%" description={t('Against last year')} />
        <KpiBreakdown title={t('By region')} items={by('region').map((r) => ({ label: r.name, value: r.value }))} showPercentage />
      </div>
      <div className="grid gap-4 lg:grid-cols-2">
        <ChartCard title={t('Sales by month')}>
          <BarChart data={by('month')} xKey="name" series={[{ key: 'value', name: t('Sales'), color: chartColor('--color-primary') }]} height={240} />
        </ChartCard>
        <ChartCard title={t('Share by region')}>
          <DonutChart data={by('region')} height={240} centerLabel={t('Total')} centerValue={formatCompactNumber(total)} />
        </ChartCard>
      </div>
    </div>
  )
}

/** A theme token as a colour ECharts can parse: it needs commas, and reads "rgb(0 51 102)" as black. */
export function chartColor(token: string) {
  if (typeof window === 'undefined') return `rgb(var(${token}))`
  const triplet = getComputedStyle(document.documentElement).getPropertyValue(token).trim()
  return `rgb(${triplet.split(/\s+/).join(', ')})`
}
```

## Periods

- **The financial year is April to March**, built in: `getFiscalStartYear()`, quarters (Q1 is
  April–June) and week numbers (W1 starts 1 April). For another year, pass your own `dateFrom` and
  `dateTo` and set `hideTimeFilter`.
- `rangeFromSelection(selection, fyStart)` turns the choice into `{ from, to }`, both days included.
  "This …" ends today; a named period (Q2, W14) covers all of it. `{ type }` alone means "this" one.
- Month values are `"0"` (January) to `"11"`, not names, when `fiscalStartYear` is given.
- Compare as local `yyyy-MM-dd` strings, as `dayOf` does, not with `toISOString()`.
- Keep the selection in the URL when the dashboard should be shareable or server-rendered.

## FilterBar

- It only reports choices; you filter or fetch.
- Handle **both** callbacks: `onTimeFilterChange` (Day, Week, Month… tab) and
  `onTimeFilterSelectionChange` (the period inside it).
- Parts appear when given: `onExport`, `onShare`, `reports`, `forecast`, `showInsights`.
  `secondaryToggle` is a two or three way switch beside the title (count / value).
- `onDateFromChange` and `onDateToChange` fire separately. Keep a draft, and fetch once both are set.
- `contextLabelCompact` keeps the bar on one line on phones.

## KPI cards

| Card | For |
|---|---|
| `KpiTrend` | One number and its change. `decreaseIsGood` for costs, delays, complaints |
| `KpiComparison` | Against a target; `bars[].percentage` is 0–100 and you work it out |
| `KpiBreakdown` | One total split by status or type |
| `KpiQuickStats` | Two to four small numbers with icons |
| `KpiScroll` | A swipeable row of many items |
| `KpiBeforeAfter`, `KpiRating` | A change that was made; a star score |

`KpiTrend` with `onClick` + `active` works as a filter button. Use `loading` rather than showing 0
while data arrives. Leave `change` out when there is nothing to compare with.

## Charts

| Question | Chart |
|---|---|
| Change over time | `LineChart`; `AreaChart` for volume, or to mix bars and a second axis |
| Compare categories | `BarChart`; `horizontal` for long names; `targetKey` for actual against target |
| Share of a whole, five parts or fewer | `DonutChart`; more parts → `TreemapChart` |
| Which few cause most of it | `ParetoChart` |
| Stage drop-off / flow between stages | `FunnelChart` / `SankeyChart` |
| Two measures together | `ScatterChart`, `BubbleChart` |
| Day by hour, item by month | `HeatmapChart` |
| Spread and outliers | `BoxPlotChart` |
| Schedule | `GanttChart` |
| Trend inside a card or cell | `Sparkline` |
| Places | `GeoMap`, `FlowMap` (**India only**; coordinates are `[longitude, latitude]`) |

- Put each in a `ChartCard`; `height` is a number of pixels.
- Load them client-only and lazily in Next.js; echarts is large:
  `dynamic(() => import('indas-ui/charts').then((m) => m.BarChart), { ssr: false })`
- Keep `data` and `series` stable (`useMemo`) on pages that re-render often.

## Colours and numbers

- **Series colours are fixed hex values unless you pass `color`.** Use `chartColor('--color-primary')`,
  `--color-success`, `--color-warning`, `--color-error`. Avoid the exported `chartColors`: it is raw hex.
- The colour is read when the component renders, so re-render charts when the theme changes, for
  example with `key={mode}`.
- Dark mode is only half supported: grid lines and the donut's centre value keep their light-mode
  colours. Look at each chart in dark before shipping it; put the donut's total in the card title.
- **Numbers use Indian grouping by default** (20,00,000; axes say L and Cr). For another audience call
  `setNumberLocale('en-US')` once at start-up.
- Add a currency with `valueFormatter` (tooltip) and `axisFormatter` (axis).

## Drill-down

`DrillDownModal` opens a grid of the rows behind a number: set `drill={{ key, label }}` to open and
`null` to close, with `fetcher(drill)`, `columns` and `getRowId`. **Wrap `fetcher` in `useCallback`**:
a new function fetches again every time the parent renders.
