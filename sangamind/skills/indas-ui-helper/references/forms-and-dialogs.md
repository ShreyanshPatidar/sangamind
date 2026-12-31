# Forms, dialogs and messages

Contents: a full form · which dialog · Dropdown · dates · other fields · messages · on a phone

## A full form in a dialog

```tsx
import { useState } from 'react'
import { DatePicker, Dropdown } from 'indas-ui/forms'
import { StandardModal } from 'indas-ui/modals'
import { useQuickAlert } from 'indas-ui/providers'
import { Input, Textarea } from 'indas-ui/ui'

type Draft = { party: string; date: string; dueDate: string; amount: string; note: string }
const today = () => {
  const d = new Date()
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}
const blank = (): Draft => ({ party: '', date: today(), dueDate: '', amount: '', note: '' })

export function OrderForm({ open, onClose, parties, save }: {
  open: boolean
  onClose: () => void
  parties: { value: string; label: string }[]
  save: (draft: Draft) => Promise<void>
}) {
  const { showSuccess, showError } = useQuickAlert()
  const [draft, setDraft] = useState<Draft>(blank)
  const [errors, setErrors] = useState<Partial<Record<keyof Draft, string>>>({})
  const [saving, setSaving] = useState(false)
  const set = (patch: Partial<Draft>) => setDraft((d) => ({ ...d, ...patch }))

  async function submit() {
    if (saving) return
    const found: typeof errors = {}
    if (!draft.party) found.party = 'Choose a party'
    if (!(Number(draft.amount) > 0)) found.amount = 'Enter an amount above 0'
    setErrors(found)
    if (Object.keys(found).length) return
    setSaving(true)
    try {
      await save(draft)
      setDraft(blank())
      onClose()
      showSuccess('Order saved', 'It is now in the list.')
    } catch (e) {
      showError('Order not saved', e instanceof Error ? e.message : 'Try again.')
    } finally {
      setSaving(false)
    }
  }

  return (
    <StandardModal isOpen={open} onClose={onClose} title="New order" size="md" onSave={submit} saving={saving} saveLabel="Save order">
      <div className="grid gap-4 sm:grid-cols-2">
        <Dropdown label="Party" required options={parties} value={draft.party} error={errors.party} onValueChange={(v) => set({ party: String(v) })} />
        <Input label="Amount" inputMode="decimal" value={draft.amount} error={errors.amount} onChange={(e) => set({ amount: e.target.value })} />
        <DayField label="Date" value={draft.date} onChange={(date) => set({ date })} />
        <DayField label="Due date" value={draft.dueDate} onChange={(dueDate) => set({ dueDate })} />
        <div className="sm:col-span-2">
          <Textarea label="Note" value={draft.note} onChange={(e) => set({ note: e.target.value })} />
        </div>
      </div>
    </StandardModal>
  )
}

/** A day kept as local `yyyy-MM-dd` text, or '' for none. */
export function DayField({ label, value, onChange }: { label: string; value: string; onChange: (day: string) => void }) {
  return <DatePicker label={label} value={value} returnFormat="string" onChange={(day) => onChange(typeof day === 'string' ? day : '')} />
}
```

`StandardModal` is not a `<form>`: Enter doesn't submit, and `onSave` runs with no validation. Check
the values yourself, as above.

## Which dialog

| Need | Use |
|---|---|
| Form or detail view with a header and Save / Cancel | `StandardModal` (`indas-ui/modals`) |
| Own layout | `Modal` + `ModalContent size=` + `ModalHeader` / `ModalTitle` / `ModalFooter` (`indas-ui/ui`) |
| "Are you sure?" | `showConfirmation(title, description, onConfirm)` |
| Rows behind a chart or KPI | `DrillDownModal` (`dashboards.md`) |

- `ModalContent` sizes: `sm` 448px, `md` 512px, `lg` 672px, `xl` 896px, `master` (90% of the screen),
  `fullscreen`. Two columns of fields need `lg`.
- Always render a `ModalTitle`, visually hidden if need be: Radix needs it for screen readers.
- `disableOutsideClick` on `ModalContent` for forms, so a stray click doesn't lose the typing.
  `StandardModal` doesn't have it.
- For your own header, body and footer padding, pass `p-0` in `className`: that drops the built-in
  padding and gap.
- A modal inside another modal's React tree stacks and closes correctly. Two sibling modals don't.
- **Controlled modal with a `ModalTrigger`:** with `open` set, the modal only reports closing, so the
  trigger appears dead. Open it from the button's own `onClick`.

## Dropdown

- `error` takes the message and shows it under the field; `true` only turns the border red.
- `onValueChange` gives `string | number | string[]`: convert it. With `multiSelect` it is `string[]`.
- **Options are re-sorted by label.** Pass `preserveOrder` when the order means something (steps,
  priority, months). "All", "None" and "-" always go first.
- **An option with value `""` is dropped from the list.** Use `"all"` or `"none"` and map it back.
- `searchable` is on by default; turn it off for three or four options.
- Adding a new option: `allowTextInput` + `onCreateOption` (async is fine; return the option). Free
  text that needn't be in the list: `allowCustomInput`.
- `clearable`, `loading`, `emptyMessage`, `maxSelections`, `showAsTags`, `customFooter` exist; check
  the types before building your own.

## Dates

Use `DayField` above for a plain day. `DatePicker` takes a `Date` or `yyyy-MM-dd` text, gives local
`yyyy-MM-dd` back with `returnFormat="string"`, and gives `undefined` when cleared. Empty stays empty:
for a field that should start on today, put today in the form's starting values.

Also:

- Never cut a day out of `toISOString()`: it gives the day before, in India until 5:30 am.
- `DateTimePicker returnFormat="string"` gives a **UTC** timestamp. Right for `timestamptz`, wrong to
  cut a date from.
- `mode="range"` always returns `{ from?: Date, to?: Date }`, whatever `returnFormat` says, and calls
  back after the first click with no `to`. Wait for both before you fetch.

## Other fields

| Field | Know this |
|---|---|
| `Input` | Selects its text on focus (`selectOnFocus={false}` to stop). `trackEdits` + `originalValue` tints a changed field |
| `Switch` | `onCheckedChange(boolean)`; it has no label prop, so add a `<label>` |
| `Checkbox` | A native input: `onChange(e)`, `e.target.checked`. `indeterminate` is supported |
| `FileAttachment` | Only holds files (`value`, `onChange`): upload `item.file` yourself. 10 files of 10 MB by default. Leave `enableEmailImport` off: it calls an API only its first host has |
| `FormToggle` | A form that folds open above a list, with its own "New" button |

## Messages

`useQuickAlert()` from `indas-ui/providers`. Every method takes **a title and a description**, both
required.

- `showSuccess` closes after 3 seconds. `showError` and `showWarning` stay until dismissed.
- These are centred dialogs, not toasts, and only one shows at a time. For a small "saved" on a screen
  used all day, inline text or the app's own toast interrupts less.
- `showConfirmation` always says "Cancel" and "Confirm". To name the action ("Delete order"), use
  `showWarning(title, description, actions)` with
  `[{ label: 'Keep it', variant: 'secondary', onClick: hideAlert }, { label: 'Delete order', onClick: … }]`.
- After `showLoading`, call `hideAlert()` on every path, errors included: it can't be dismissed by hand.

## On a phone (768px and under)

- `ModalContent` becomes a full page with a back arrow, and the device's back button closes it.
- That adds a browser history entry, removed with `history.back()` on close. A `router.push` in the
  same tick is undone. Close first, then navigate on `popstate`:

```tsx
export function closeThenNavigate(close: () => void, navigate: () => void) {
  const hasEntry = Boolean((window.history.state as { __modal?: boolean } | null)?.__modal)
  close()
  if (!hasEntry) return navigate()
  let done = false
  const go = () => {
    if (done) return
    done = true
    window.removeEventListener('popstate', go)
    navigate()
  }
  window.addEventListener('popstate', go)
  window.setTimeout(go, 500)
}
```
