---
name: risk-review
description: Review a code change by how much it can hurt, in any of Shreyansh's repos. Reads the repo's risk list, sends a change that touches money, auth, access rules, migrations or secrets to a fresh reviewer that sees only the diff and the rules, and lets everything else pass on the repo's own checks. Keeps the repo's slips log (what broke after shipping) so the risk list grows from real breakages.
when_to_use: Before committing or calling a code change done - "review my changes", "check before commit", "is this safe to ship", "did I break anything", "look over this diff" - and when something broke after it shipped ("log this", "it broke in prod", a revert, a fix-forward). In Oric, load Oric's own change-review skill first; this skill only adds the slips log there.
---

# Risk review

A second look is expensive and his attention is the scarcest thing in the loop. Spend it where a wrong
change costs money, data or trust, and let the rest pass on checks. Risk is decided by what the
change touches and does, never by how big it is.

## Step 1 — find the risk list

1. Look for `.claude/risk.md` at the repo root, then in each folder the change touches. A nested
   `risk.md` overrides the root one for its folder: the closest file wins.
2. If the repo has its own review skill (Oric: `.claude/skills/change-review`), follow that skill.
   Its "second look" list is the risk list. Use only Step 6 (slips log) from here.
3. If there is no list, use the default in `references/risk-list.md`, say so in the report, and offer
   to draft `.claude/risk.md` for the repo from it. Draft it as a file; committing it waits for his
   word like any other change.

## Step 2 — classify the change

```bash
BASE=$(git merge-base origin/main HEAD 2>/dev/null || git rev-parse HEAD~1)
git diff --name-only "$BASE" ; git status --porcelain   # untracked files count too
```

- **High** if any changed file matches a high-risk path, or the diff does a high-risk thing outside
  those paths: a new call to a payment provider, a new use of a service-role key, a delete or bulk
  update, a new env var, a change to code every page loads. Content beats path.
- **Low** otherwise: copy, styles, one component's layout, tests, docs.
- Unsure is High.

Say the tier and the one reason in a line: "High: touches `supabase/migrations/`."

## Step 3 — checks, every change

Run what the repo's CLAUDE.md, AGENTS.md or package.json lists: typecheck, lint, unit tests, build,
and the E2E spec for the change. Show the output, per the `verify` skill.

- **E2E not run is said out loud.** If the end-to-end tests cannot run here (no local database, a
  cloud session), write "E2E not run, because …". On a High change that is a blocker he decides on,
  not a footnote.
- **The bar was not lowered.** Name every new `eslint-disable`, `@ts-ignore`, `test.skip`, `.only`,
  deleted assertion, deleted spec or loosened threshold in the diff, each with its reason or a revert.
  The same agent wrote the code and the tests, so a test bent to pass proves nothing.

Low change: stop here and report.

## Step 4 — second look, High only

The author of a change is its worst reader: the reasoning that produced it reads as proof.

1. **Write the claim in two lines,** for yourself. "Refunds still can't exceed the charge." If it
   doesn't fit in two lines it is a feeling.
2. **Spawn a fresh subagent with the diff and the rules only:** the risk-list entry it matched and the
   repo rules that apply. Not the claim, not your reasoning: hand over a conclusion and you get it
   back agreed with.
3. **Ask it to find what is wrong,** with this brief:
   > Assume the author is overconfident. Find unstated assumptions, unhandled cases and ways the rules
   > break. For each issue give file:line, severity (Critical / Major / Minor) and why. Report a
   > repeated problem once, with every place it occurs, not once per place. Skip style nits and
   > problems that were there before this change unless the change makes them worse. Do not summarise
   > or praise. If you find nothing after looking, say so.
4. **Sort each finding** with the `review-intake` skill: a real fix, a trade-off for him, the rules
   you gave were unclear (fix the rules), or wrong for lack of context.
5. **Rounds two and three see only what changed since the last round,** plus the list of findings
   already closed. The reviewer does not reopen a closed finding unless the new diff breaks it again.
6. **Stop after three rounds** and take what is left to him. Two rounds of real findings with none
   acted on means you are defending the change, not checking it.

Severity: **Critical** money wrong, access rules bypassed, secret exposed, data lost or rewritten.
**Major** a requirement dropped, a half-done rename, broken on phone, a failure path that throws.
**Minor** naming, a missing test, a comment that restates the code.

## Step 5 — report

1. Tier and its reason.
2. Checks run, with results, and what was not run.
3. Findings by severity, each with what you did about it.

Never write "safe". Write what was checked and by whom: "Typecheck, lint, 41 unit tests pass; second
look found one Major, fixed; E2E not run." The repo's own rules on committing still hold: a High
change gets committed only on his word, like everything else.

## Step 6 — slips log: what broke after shipping

Shipping is where the real labels come from. Review comments are opinions; a revert is a fact.

When a shipped change caused a problem (a revert, a fix-forward, a runtime error after deploy, a wrong
number someone saw), add one line to `docs/slips.md` in that repo, creating it if needed:

```
YYYY-MM-DD · <commit> <what shipped> · <what broke> · <how it was found> · <path added / rule proposed>
```

Date · the commit that shipped it · what broke · how it was found · what was changed so it doesn't
recur. Then:

- **Add the path to `risk.md`** if it wasn't there. That is how the list learns.
- **If an agent rule would have prevented it,** propose one line for the repo's CLAUDE.md or
  AGENTS.md, worded as the rule plus the date and what broke. Adding it is his call.
- **If the same path slips twice,** say the design may be the problem, not the review. More review on
  a fragile path only slows it down; making the path smaller makes it safe.

When he asks how a repo is doing, count slips per path over the last three months. A path with many
changes and no slips can be moved to Low; that move is his decision, never yours.
