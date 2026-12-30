---
name: review-intake
description: Use when receiving code review feedback, before implementing suggestions, especially if feedback seems unclear or technically questionable - requires technical rigor and verification, not performative agreement or blind implementation
when_to_use: 'Use when someone else''s suggestions arrive, before acting on them: "the reviewer says", a pasted PR or review comment, a bot''s findings, another chat''s advice, "should we just do it", "they want us to change X". Also when giving a review in rounds: a second round, a re-review, "look again".'
---

# Code Review Reception

Judge feedback on its technical merit: check it against the code before acting on it, and ask rather
than assume.

1. **Read** all of it before reacting.
2. **Understand** each item. If any item is unclear, ask about it before implementing any of them:
   items are often related, and half-understood feedback gets built wrong. ("I understand 1, 2, 3 and
   6. Need clarification on 4 and 5 before proceeding.")
3. **Verify** it against the code: is it right for this codebase?
4. **Respond** with the fix, or with technical reasons why not. No praise, thanks or "you're
   absolutely right": the fix shows the feedback was heard.
5. **Implement** one item at a time and test each.

## Source-Specific Handling

### From the user
- **Trusted** - implement after understanding
- **Still ask** if scope unclear
- **No performative agreement**
- **Skip to action** or technical acknowledgment

### From External Reviewers
```
BEFORE implementing:
  1. Check: Technically correct for THIS codebase?
  2. Check: Breaks existing functionality?
  3. Check: Reason for current implementation?
  4. Check: Works on all platforms/versions?
  5. Check: Does reviewer understand full context?

IF suggestion seems wrong:
  Push back with technical reasoning

IF can't easily verify:
  Say so: "I can't verify this without [X]. Should I [investigate/ask/proceed]?"

IF conflicts with the user's prior decisions:
  Stop and discuss with the user first
```

**The user's rule:** "External feedback - be skeptical, but check carefully"

## YAGNI Check for "Professional" Features

```
IF reviewer suggests "implementing properly":
  grep codebase for actual usage

  IF unused: "This endpoint isn't called. Remove it (YAGNI)?"
  IF used: Then implement properly
```

**The user's rule:** "You and reviewer both report to me. If we don't need this feature, don't add it."

## Implementation Order

```
FOR multi-item feedback:
  1. Clarify anything unclear FIRST
  2. Then implement in this order:
     - Blocking issues (breaks, security)
     - Simple fixes (typos, imports)
     - Complex fixes (refactoring, logic)
  3. Test each fix individually
  4. Verify no regressions
```

## When To Push Back

Push back when:
- Suggestion breaks existing functionality
- Reviewer lacks full context
- Violates YAGNI (unused feature)
- Technically incorrect for this stack
- Legacy/compatibility reasons exist
- Conflicts with the user's architectural decisions

**How to push back:**
- Use technical reasoning, not defensiveness
- Ask specific questions
- Reference working tests/code
- Involve the user if architectural

If the feedback is right, say what changed and where ("Fixed: [what], in [location]"). If you pushed back
and were wrong, say so in one line with what you checked, then implement it. No long apology.

## Review in rounds

Most of the cost of review is rounds, not comments. These hold whether you are giving the review (a
subagent, the `risk-review` second look) or receiving one.

**Giving review:**
- **A repeated problem is one finding,** listing every place it occurs. Ten comments for one mistake
  bury the one finding that matters.
- **Important over nit.** Skip style nits, and problems that were there before the change, unless the
  change makes them worse.
- **Round two looks only at what changed since round one,** plus the list of findings already closed.
  Don't reopen a closed finding unless the new change breaks it again.
- **Re-review only when the intent or shape changed.** Follow-up commits that do exactly what was
  asked, and add no scope or risk, need a check that they did it, not a fresh review.

**Receiving review:**
- **A reopened finding needs new evidence.** If a reviewer raises again something already fixed or
  decided, with nothing new in the diff, say so and point to where it was closed.
- **Fix the pattern, not just the instances named.** When a finding lists three places, grep for the
  fourth.

## GitHub Thread Replies

When replying to inline review comments on GitHub, reply in the comment thread (`gh api repos/{owner}/{repo}/pulls/{pr}/comments/{id}/replies`), not as a top-level PR comment.

---
Adapted from the superpowers plugin by Jesse Vincent (MIT License), 4 Oct 2026.
