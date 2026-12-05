---
name: brand-namer
description: Name a product, app, company or brand and prove the name is free - generates combination and wordplay names from roots in any language - never a plain word, never a typo-word, screens out real words and sound-alikes, checks .com/.app at the registries, and checks app stores, famous owners, bad meanings and trademarks. Use for "name my app", "rename", "is X taken", "find a domain", "brand name ideas".
when_to_use: Use whenever a product, app, company, channel or brand needs a name, or a name needs checking - "name this", "rename my app", "is this name taken", "check this domain", "brand ideas", "the name is too common", or any name the user suggests.
---

# Brand namer

The goal is one name the user can own: no app or company using it, the domains buyable, nothing
it sounds like. Most rounds fail because names are suggested before they're checked, so:
**never present a name as an option until it has passed the checks below. Unchecked ideas
are labelled "unchecked".**

## 1. Brief (ask only what's missing; one short question max)
- What it does and *everything* it covers (not one feature: a couples word for a family+AI app
  is too narrow).
- Who buys it and where (default: US/international users).
- The feeling, in a few words.
- Names already rejected or taken: these go into `--avoid`.
- Language rule: roots from any language (Spanish, Italian, Latin, Greek, French, Hindi…) as
  ingredients only. **Every name is a combination, blend or wordplay: never a direct word**, in any
  language.

## 2. Generate wide, privately
Read `references/generation.md`. Pick 4–6 territories, then build two root lists per territory
(first parts, second parts) from any language. Let the script do the combining:
```bash
pip install wordfreq   # once
python3 scripts/combine.py --a kin,dil,casa --b amore,nido,cara --both-ways --screen --avoid "<taken names>"
```
It makes compounds, overlap blends, elisions and clipped forms, then screens them (real words,
typo-words, sound-alikes, clumsy joins). Add your own hand-made wordplay names too and screen them:
```bash
python3 scripts/screen_names.py -f mine.txt --avoid "<taken names>"
```
Aim for 30–50 PASS names before shortlisting. Don't show them to the user yet.

## 3. Shortlist by ear
From the PASS list keep 8–12: say each aloud, prefer ones with a second meaning (Kinamore =
kin + amore and "kin and more"), drop anything you'd have to spell out on a phone call. Keep a
WARN only if you can say why it's fine.

## 4. Domains
```bash
python3 scripts/check_domains.py -f survivors.txt          # .com .app getX.com tryX.com
```
If every line is `error`, the shell can't reach registries: use the browser fallback in
`references/checks.md`. Keep names with name.app free (name.com free is the bonus).

## 5. Conflict checks on the best 5–8
Run every row of `references/checks.md`: exact-name search, app stores, sound-alike spellings,
famous owners, bad meanings, trademark links. Add each brand you find to `--avoid` and re-screen.

## 6. Present
Top 3–5 only, as a table: name · meaning · .com · .app · apps/companies found · sound-alikes ·
verdict. Lead with one recommendation and why, in one or two lines. Name what you could not check
(trademark search is a link for the user, not verified). Tell the user to buy the domains
before announcing the name; you can't make purchases.

## If the user suggests a name
Run steps 3–5 on it immediately and give a straight yes/no with the evidence. If it fails, say
what killed it and offer the closest name that passed.
