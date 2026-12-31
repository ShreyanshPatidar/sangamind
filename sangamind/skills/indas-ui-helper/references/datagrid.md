# DataGrid

Contents: rules · defaults · a full example · columns · row actions · editing · features · phones · symptoms

```tsx
import type { DataGridProps } from 'indas-ui/datagrid'
import { DataGrid } from 'indas-ui/datagrid/grid'   // the grid without echarts (~360 KB)
```

`indas-ui/datagrid` also exports cells, column helpers and the import/export functions, and brings the
chart view with it. It is TanStack Table v8 underneath: columns are `ColumnDef<Row>[]`.

## The rules that prevent most bugs

1. **`getRowId` returns a string.** Numeric ids never match `selectedRowIds`: `(row) => String(row.id)`.
2. **Keep columns and handlers stable** (`useMemo`, `useCallback`), with everything a cell reads in the
   dependencies. New columns each render make the grid slow; a missing dependency freezes the old value
   inside the cell (a button that says "no session" after login).
3. **Translate headers** with `t()` from `useLanguage()` where the app is translated.
4. **Turn off what the screen doesn't want.** Most features are ON by default (table below).
5. **In Next.js, load it client-only** (`dynamic(..., { ssr: false })`): it sizes columns from the
   browser and saved widths, so a server render always mismatches.

## Defaults

| On unless you turn it off | Off until you turn it on |
|---|---|
| `enableSearch`, `enableBacchaSearch`, `enableFiltering`, `enableSorting` | `enableFilterRow` (filter under each header) |
| `enableRowSelection`, `enableRowClickSelection` (`rowSelectionMode="multi"`) | `enableViewToggle` (All / Selected) |
| `enableExport`, `enableImport`, `enableVisualization` | `enableDateFilter`, `enableSummary`, `enableGrouping` |
| `enablePagination` (`paginationPageSize`), `enableVirtualization` | `enableColumnFreezing`, `enableRowReordering` |
| `enableColumnResizing`, `enableColumnReordering`, `enableColumnVisibility`, `enableAutoResize` | `compactMode` (modals), `enableStickyActions` |

A plain read-only list usually wants
`enableRowSelection={false} enableImport={false} enableVisualization={false}`.

## A full example

```tsx
import { useMemo, useState } from 'react'
import { DataGrid } from 'indas-ui/datagrid/grid'
import type { DataGridProps } from 'indas-ui/datagrid'
import { useLanguage } from 'indas-ui/providers'

type Order = { id: number; party: string; date: string; amount: number; status: 'Due' | 'Paid' }
const money = (n: number) => n.toLocaleString('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 0 })

export function Orders({ rows, reload }: { rows: Order[]; reload: () => Promise<void> }) {
  const { t } = useLanguage()
  const [selectedIds, setSelectedIds] = useState<string[]>([])
  const columns = useMemo<DataGridProps<Order>['columns']>(
    () => [
      { accessorKey: 'party', header: t('Party') },
      { accessorKey: 'date', header: t('Date') },
      { accessorKey: 'amount', header: t('Amount'), cell: ({ row }) => money(row.original.amount), meta: { filterType: 'number' } },
      { accessorKey: 'status', header: t('Status') },
    ],
    [t],
  )
  return (
    <DataGrid
      data={rows}
      columns={columns}
      title={t('Orders')}
      getRowId={(row) => String(row.id)}
      selectedRowIds={selectedIds}
      onRowSelect={(picked) => setSelectedIds(picked.map((r) => String(r.id)))}
      mainColumns="party"
      enableColumnFreezing
      frozenColumns={['party']}
      enableSummary
      summaryConfig={{ columns: { amount: { type: 'sum', label: 'Total:', format: money } } }}
      onRefresh={reload}
      persistKey="orders"
    />
  )
}
```

## Columns

- Put the **raw value** in the accessor and the formatting in `cell`. Sorting, filters, totals and export
  use the raw value, so an accessor returning `"₹1,200"` sorts as text and can't be summed.
- **Numbers are shown as they are** (`2287500`), in cells and in totals: add `cell`, and `format` in
  `summaryConfig`. `yyyy-MM-dd` dates do show as "5 Jan 2026".
- Alignment is automatic, from the value: numbers right, text left, blanks and `-` centred.
- **A cell whose code contains `Badge`, `rounded-full` or `inline-flex` is centred.** The grid looks for
  those words in the renderer's source, so a minified build can differ from development.
- `meta` options:

| `meta` | Does |
|---|---|
| `filterType: 'date'` or `'number'` | Picks the right box in the filter row. An id containing "date" is already treated as a date; numbers never are |
| `exportHeader`, `exportValue(row)` | The heading and text on paper and in Excel |
| `skipSearch` | Leaves the column out of search and the filter row, and styles it like the select column |

## Row actions

```tsx
import { createActionsColumn } from 'indas-ui/datagrid'

export function orderActions(open: (o: Order) => void, edit: (o: Order) => void, remove: (o: Order) => void) {
  return createActionsColumn<Order>({
    onView: open,
    onEdit: edit,
    onDelete: remove,
    mode: 'buttons',
    showDelete: (o) => o.status !== 'Paid',
    permissions: { canEdit: true, canDelete: true },
    deleteConfirmation: { title: 'Delete order?', description: 'This cannot be undone.' },
  })
}
```

- An action shows only if it has a handler. With `mode: 'buttons'`, only those in `primaryActions`
  (view, edit, delete by default) show.
- Delete and archive ask first. Buttons only hide things: check permission on the server too.
- This import brings the chart view with it. Where size matters, write a plain column with
  `id: 'actions'`; that id is skipped by filters and handled as the action column.
- Add `enableStickyActions` to keep the column in view on wide tables.

## Editing in the grid

`enableInlineEditing` is in the types but does nothing. Use `EditableCell` (from `indas-ui/datagrid`)
inside `cell`:

```tsx
import { EditableCell } from 'indas-ui/datagrid'

export function amountColumn(saveAmount: (id: string, amount: number) => void): DataGridProps<Order>['columns'][number] {
  return {
    accessorKey: 'amount',
    header: 'Amount',
    cell: ({ row }) => (
      <EditableCell
        value={row.original.amount}
        type="number"
        onSave={(next: number) => { if (next !== row.original.amount) saveAmount(String(row.original.id), next) }}
      />
    ),
  }
}
```

- **The double-click that starts editing also fires `onRowClick`,** so don't use both on one grid.
- Double-click to edit; Enter, Tab or clicking away saves; Escape cancels.
- **`onSave` runs on every blur, changed or not**, so compare first.
- **A cleared number box saves 0**, not empty. If blank and zero mean different things, use your own input.
- For more than a couple of editable columns, a form in a dialog is easier to validate.

## Features

- **Search** is built in and holds its own state; there is no prop for the search text. `mainColumns`
  is a comma-separated list of column keys. `searchType` picks `'advanced'` or `'new'`.
- **Selection:** `selectedRowIds` sets the starting selection. After that the grid owns it and reports
  through `onRowSelect`. Removing an id from the prop unselects that row; **adding one later does
  nothing**, so remount with a new `key` to select from outside.
- **All / Selected toggle:** `enableViewToggle` + `viewMode` + `onViewModeChange`. The grid does the
  filtering: pass the full `data`. Reorder with `enableRowReordering` + `onRowOrderChange`.
- **Date filter:** `enableDateFilter` with `dateFrom`, `dateTo`, `onDateFromChange`, `onDateToChange`
  (two callbacks, each `Date | null`). It only draws the picker; filter or refetch the data yourself.
- **Filter row:** `enableFilterRow`; pre-fill with `initialColumnFilters` (keep its reference stable,
  because a new one re-applies it).
- **Saved view:** column order, width, visibility and sort are kept in localStorage. Set `persistKey`;
  without it the key comes from the column ids, so two grids with the same columns share a view.
- **Print, PDF, Excel, CSV:** `exportDocument` adds the letterhead and title. A column's
  `meta.exportHeader` names it on paper; `meta.exportValue(row)` gives the text when the raw value
  isn't what the cell shows.
- **Expandable rows:** `getRowCanExpand` + `renderSubComponent`; or `expandMode="detailed"` +
  `getSubData` for real sub-rows.
- **Freeze:** `frozenColumns` (left), `rightFrozenColumns` (right).
- **In a modal:** `compactMode`, which fits the height to the rows.

- **Opening a row:** `onRowClick` fires on **double**-click; a single click selects. Say so on screen, or
  put a link in the first column.
- **Export takes every filtered row,** not just the page on screen. Selecting rows doesn't change that
  unless the person picks the selected view.

## On a phone

The grid scrolls sideways; it doesn't become a list. For a screen used mainly on phones, show your own
cards under 640px and the grid above that, and don't mount the hidden grid: it still loads all its code.
A column with the id `actions` is cut to 30px on phones, room for one menu button: `createActionsColumn`
fits that by itself, your own row of buttons won't.

## When something is wrong

| Symptom | Cause | Fix |
|---|---|---|
| Pre-selected rows not highlighted | `getRowId` returns a number | `String(...)` |
| Selecting from outside does nothing | `selectedRowIds` is only read at the start | Remount with a new `key` |
| Crash: "must be used within a …Provider" | Missing providers | Setup in SKILL.md |
| A cell or its button uses old data | Memoised columns closed over an old value | Add it to the `useMemo` dependencies |
| Hydration warning, header widths | Server-rendered grid | Client-only `dynamic` import |
| Column hidden or in an odd order for one person | Saved view in localStorage | Clear `datagrid-view:<key>` or change `persistKey` |
| Bundle grew by ~360 KB | Imported from `indas-ui/datagrid` | Import from `indas-ui/datagrid/grid` |
| Action buttons missing | No handler, `show…` returned false, or permission denied | Pass the handler and `permissions` |
| Totals row blank or wrong | The accessor returns formatted text | Return the number; format in `cell` |
| Page size ignored | `pageSize` only affects height and the loading rows | Use `paginationPageSize` |
| Slow typing or scrolling | Columns or handlers rebuilt each render | Rule 2; keep virtualization and pagination on |
