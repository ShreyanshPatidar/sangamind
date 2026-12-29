---
name: verify
description: Use when about to claim work is complete, fixed, or passing, before committing or creating PRs - requires running verification commands and confirming output before making any success claims; evidence before assertions always
when_to_use: 'Use whenever the question is whether work is finished or works: "is it done", "are we done", "is it working", "did it work", "can I tell the team / ship it", "over or something is left", and before saying done, fixed, passing, or committing and pushing.'
---

# Verification Before Completion

## Overview

**Core principle:** Evidence before claims, always.

**Violating the letter of this rule is violating the spirit of this rule.**

## The Iron Law

```
NO COMPLETION CLAIMS WITHOUT FRESH VERIFICATION EVIDENCE
```

If you haven't run the verification command in this message, you cannot claim it passes.

## The Gate Function

```
BEFORE claiming any status or expressing satisfaction:

1. IDENTIFY: What command proves this claim?
2. RUN: Execute the FULL command (fresh, complete)
3. READ: Full output, check exit code, count failures
4. VERIFY: Does output confirm the claim?
   - If NO: State actual status with evidence
   - If YES: State claim WITH evidence
5. ONLY THEN: Make the claim

Skip any step = lying, not verifying
```

## Common Failures

| Claim | Requires | Not Sufficient |
|-------|----------|----------------|
| Tests pass | Test command output: 0 failures | Previous run, "should pass" |
| Linter clean | Linter output: 0 errors | Partial check, extrapolation |
| Build succeeds | Build command: exit 0 | Linter passing, logs look good |
| Bug fixed | Test original symptom: passes | Code changed, assumed fixed |
| Regression test works | Red-green cycle verified | Test passes once |
| Agent completed | VCS diff shows changes | Agent reports "success" |
| Requirements met | Line-by-line checklist | Tests passing |
| Screen or database change works | Its E2E spec ran and passed | Unit tests + typecheck; if E2E can't run here, say "E2E not run" |
| Deploy is fine | No new runtime errors in the hour after (see below) | Build READY, homepage loads |

## Red Flags - STOP

- Using "should", "probably", "seems to"
- Expressing satisfaction before verification ("Great!", "Perfect!", "Done!", etc.)
- About to commit/push/PR without verification
- Trusting agent success reports
- Relying on partial verification
- Thinking "just this once"
- Tired and wanting work over
- **ANY wording implying success without having run verification**

## Rationalization Prevention

| Excuse | Reality |
|--------|---------|
| "Should work now" | RUN the verification |
| "I'm confident" | Confidence ≠ evidence |
| "Just this once" | No exceptions |
| "Linter passed" | Linter ≠ compiler |
| "Agent said success" | Verify independently |
| "I'm tired" | Exhaustion ≠ excuse |
| "Partial check is enough" | Partial proves nothing |
| "Different words so rule doesn't apply" | Spirit over letter |

## Key Patterns

**Tests:**
```
✅ [Run test command] [See: 34/34 pass] "All tests pass"
❌ "Should pass now" / "Looks correct"
```

**Regression tests (TDD Red-Green):**
```
✅ Write → Run (pass) → Revert fix → Run (MUST FAIL) → Restore → Run (pass)
❌ "I've written a regression test" (without red-green verification)
```

**Build:**
```
✅ [Run build] [See: exit 0] "Build passes"
❌ "Linter passed" (linter doesn't check compilation)
```

**Requirements:**
```
✅ Re-read plan → Create checklist → Verify each → Report gaps or completion
❌ "Tests pass, phase complete"
```

**Agent delegation:**
```
✅ Agent reports success → Check VCS diff → Verify changes → Report actual state
❌ Trust agent report
```

## Verify the real surface, not just the local command

Passing locally is not the claim the user cares about. "Working" means working **where they will
experience it** — the deployed site, production, the actual user path — not just `exit 0` on your machine.

| Claim | Not sufficient | Actually verify |
|-------|----------------|-----------------|
| "Analytics / the feature is live" | Code builds locally | Fetch the **production** URL and confirm the tag/feature is served. Committed ≠ pushed ≠ deployed. |
| "It's pushed / deployed" | `git commit` ran | `git push` output shows it reached the remote; the deploy built the new commit, not an old one. |
| "The config is applied" | Added an env var / setting | The running app actually reads it (env vars take effect on the **next deploy**, not instantly). |
| "Done" (a user-facing feature) | Happy path works | The **failure/empty/offline/error** states work too — break it on purpose and check (a sync-fail, an empty list, a declined action). Happy-path-only is not done. |

## After it reaches production

A green build only says the code compiled. Whether the change works is decided by what happens on the
live app in the hour after it ships, so watch that hour before calling a deploy done.

1. **The right commit is live.** The production deployment's commit equals the one you pushed, and it
   is READY. On Vercel: `list_deployments` / `get_deployment`.
2. **The user path works on the live URL,** as in the table above, failure states included.
3. **No new errors for an hour.** Read runtime errors and logs for the new deployment
   (`get_runtime_errors`, `get_runtime_logs`) and compare with the hour before it. A new error type,
   or more of an old one, belongs to this change until shown otherwise; use the `debug` skill.
4. **If the change caused it, propose rollback or fix-forward,** and say which and why. Rolling back
   is promoting the previous deployment: a production change, so it is his call unless he has said
   otherwise. Then log the slip with the `risk-review` skill (`docs/slips.md`).
5. **If you can't watch the hour** (the session ends, no access to logs), say so plainly: "Deployed,
   errors not checked yet." Never report a quiet hour you didn't see.

## Verify WHAT you changed, not just THAT a command ran

A command succeeding does not mean it did the *right* thing. Check the contents.

| Claim | Not sufficient | Actually verify |
|-------|----------------|-----------------|
| "Committed my work" | `git commit` succeeded | `git diff --cached --name-status` / `git show --stat` shows **only your files** — no foreign/pre-staged changes swept in. (Real incident: a pre-staged deletion rode along in a commit.) |
| "Left the other session's work alone" | You didn't edit it | `git status` shows their files still uncommitted/unchanged after your commit. |
| "Staged only my hunks" | `git add -p` ran | Re-read the staged diff; confirm the exact hunks, nothing adjacent. |

## Look at visual work before calling it done

Anything a person will look at (a page, an app screen, an HTML report, a dashboard, a landing page,
a deck rendered to HTML) is not done because it builds. Open it the way they will and check it:

```
node scripts/visual_check.mjs <url | file.html> [--out <folder>] [--only desktop|mobile]
```

It loads the page at desktop (1440×900) and phone (390×844) width, saves a full-page screenshot of
each, and flags CUT (text clipped or past the edge), SCROLL-X (sideways scrolling), OVERLAP (text on
text), CONTRAST (below WCAG 4.5:1, 3:1 for large text) and TINY (under 12px). Exit 1 means flags.
Needs Playwright (`npm i -D playwright`, `npx playwright install chromium`); if the browser can't be
downloaded it falls back to an installed Chrome/Edge, or `CHROME_PATH`.

Then:
1. Fix every flag, or say in one line why that flag is fine (a deliberate ellipsis, a decorative label).
2. **Read both screenshots yourself.** A clean run only means nothing mechanical is wrong; layout,
   wrong data, a broken image or an ugly result still need eyes.
3. Run it again after fixing, and report what it shows, not what you expect.

For an explainer video, `explainer-video/tools/layout_check.py` does the same job on the timeline.

## Gates that block slop

> "Just had an agent's PR get blocked because it added 100 bytes to a payload."
> "You can prevent the slop, you just have to care enough to do it."

Agents produce slop when nothing stops them. A review by eye misses it; a hard limit doesn't. Caring
means writing the check that fails the build, then letting it fail the agent's work:

- **Budgets**: bundle/payload size, page weight, query count, response time. A number in CI that a
  PR may not cross. 100 bytes over is a fail, not a judgement call.
- **Shape checks**: lint, types, schema validation of files the agent writes (the claude.ai upload
  rejected `<link>` in a skill description; a check would have caught it before the upload).
- **Diff scope**: the PR touches only the files the task names.

When an agent's PR is blocked by a gate, fix the work to pass the gate. Never loosen the gate to
pass the work, unless the user decides the limit itself was wrong.

## When To Apply

**ALWAYS before:**
- ANY variation of success/completion claims
- ANY expression of satisfaction
- ANY positive statement about work state
- Committing, PR creation, task completion
- Moving to next task
- Delegating to agents

**Rule applies to:**
- Exact phrases
- Paraphrases and synonyms
- Implications of success
- ANY communication suggesting completion/correctness

---
Adapted from the superpowers plugin by Jesse Vincent (MIT License), 4 Oct 2026.
