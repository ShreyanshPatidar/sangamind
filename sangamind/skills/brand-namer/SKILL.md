---
name: brand-namer
description: Name a product, app, company or brand and prove the name is free - no questions first, the first round is always a spread across six naming styles (coined, English twist, compound, short, local language, evocative) so the user points at a direction instead of answering a brief; screens out real words, typo-words, sound-alikes and repeated endings, then checks domains, app stores, famous owners, bad meanings and the trademark register in the right class. Use for "name my app", "rename", "is X taken", "find a domain", "brand name ideas", "suggest names", "more names".
when_to_use: Use whenever a product, app, company, channel, brand or mark needs a name, or a name needs checking - "name this", "suggest names", "more names", "try more names", "rename my app", "is this name taken", "check this domain", "brand ideas", "the name is too common", or any name the user suggests.
---

# Brand namer

The goal is one name the user can own. Two ways a round fails, both seen in real use:
1. **Names shown before they're checked.** Never present a name until it has passed the checks below;
   anything unchecked is labelled "unchecked".
2. **One idea shown ten times.** A list of `Sonabagh, Suryavan, Kiranvan` is one name, not three: same
   language, same build, same ending. The user rejected a whole session of these (Dec 2026: "why is
   everything ending with ora", "why bagh van, everything is Hindi"). Variety is the job.

## 1. No questions. Read the brief from what's already said
Never open with a question: asking first makes the skill useless. Take what the conversation already
says (what it is, who buys it, where, names rejected or taken) and fill the rest with defaults:
- **Language: never assume one.** A mandi trader, an Indian buyer or a Hindi-speaking owner does not
  mean Hindi names. Every round mixes languages unless the user named one.
- Rejected, taken or sister-brand names go into `--avoid`.
- Roots from any language are ingredients only: no plain word in any language is a name.

## 2. Round one is always a style spread
Read `references/generation.md`. Build **8–12 names across all six styles, at most two per style**:

| Style | What it is | Example shape |
|---|---|---|
| Coined | Invented, pronounceable, no meaning to look up | Zespri, Kodak, Citrova |
| English twist | Two English words fused, or one bent | Sunvale, Ripeon |
| Compound | Root + root across languages | Kinamore (kin + amore) |
| Short | 4–5 letters, one beat, box-friendly | Ambro, Kesta |
| Local language | Fused roots in the buyer's language (Hindi, Tamil, Spanish…) | Suryavan |
| Evocative | A real image or place feeling, made ownable | Juno Grove |

Hard rules for the list you show:
- **No two names share an ending** (last 2–3 letters) unless the user asked for that family.
- **No style above two names**, and no language above half the list.
- `screen_names.py` flags repeated endings and one-language lists (`ENDINGS` / `MIX` lines): fix them
  before showing anything.

Generate wide privately first (aim for 30–50 PASS names across the styles):
```bash
pip install wordfreq   # once
python3 scripts/combine.py --a kin,dil,casa --b amore,nido,cara --both-ways --screen --avoid "<taken>"
python3 scripts/screen_names.py -f mine.txt --avoid "<taken>"     # hand-made coined/English/short names
```
`combine.py` only joins the roots you give it: feed it roots from several languages, and write the
coined, English and short names by hand. It cannot add variety its roots don't have.

## 3. Shortlist by ear
Say each aloud. Prefer names with a second reading (Kinamore = "kin and more"). Drop anything you'd
have to spell on a phone call. Keep a WARN only if you can say why it's fine.

## 4. Checks: one name per search
Combined `"A" OR "B" OR "C"` searches miss things: search each finalist on its own. Run every row of
`references/checks.md` on the best 5–8: exact name, app stores, sound-alike spellings, famous owners,
bad meanings in the buyers' languages, and the **trademark register in the product's class** (fresh
fruit = class 31, apps = 9 + 42). Domains (`scripts/check_domains.py`) only when the thing will have a
website; say so when skipped. Feed every brand found into `--avoid` and re-screen.

## 5. Present
- **Round one:** the spread as a table grouped by style: name · style · meaning · clash found · verdict.
  Lead with one pick and why in a line, then let the user point ("more like Sunvale", "only coined").
  No questions.
- **Round two onwards:** go deep in the style the user pointed at, still with varied endings.
- Name what wasn't checked (the trademark register is a link for the user to search, not verified).
  Tell the user to buy domains and file the mark before announcing it; you can't do either.

## If the user suggests a name
Run steps 3–4 on it immediately and give a straight yes/no with the evidence. If it fails, say what
killed it and offer the closest name that passed.
