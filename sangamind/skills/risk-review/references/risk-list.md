# Default risk list

Use when a repo has no `.claude/risk.md`. Copy it into the repo as `.claude/risk.md` and cut what
doesn't apply; a list that flags everything gets ignored.

## High: always a second look

| Area | Paths and signs |
|---|---|
| **Money** | payments, checkout, webhooks from a payment provider (Dodo, Razorpay, BillDesk, Stripe, Play Billing), prices, plans, refunds, balances, rounding, GST and tax, money as integers |
| **Sign-in and access** | auth, sessions, roles, permissions, Supabase RLS policies, middleware that gates routes, invite and reset flows |
| **Stored data** | migrations, triggers, RPCs, views that money reads from, deletes and bulk updates, imports, anything that rewrites rows already saved |
| **Secrets and config** | env vars, API keys, service-role clients, CORS, security headers, `vercel.json`, `next.config.*` |
| **Code every user loads** | root layout, middleware, service worker, manifest, app start-up, store and app config (app.json, Info.plist, AndroidManifest) |
| **Anything in `docs/slips.md`** | each path that broke after shipping |

## Low: passes on the repo's checks

Copy and translations, styles, one component's layout, tests, docs, scripts that only run locally.

## Format of a repo's `.claude/risk.md`

```markdown
# Risk list
## High
- supabase/migrations/        # stored data
- src/features/billing/       # money
- src/middleware.ts           # gates every route
## Low
- src/components/marketing/
```

A `risk.md` in a subfolder covers that folder and overrides the root list there.
