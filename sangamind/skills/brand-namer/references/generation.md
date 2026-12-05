# Generating names that survive

Most names die because they're the first idea everyone has. Go past the obvious on purpose.

## Step 1: territories, not names
Write 4–6 *feelings or metaphors* for the product before any name. For a closeness app:
"keeping someone near", "a thread between two people", "home", "a promise kept".
Each territory gives its own batch. One territory = one batch of ~10.

## Step 2: build from roots (any language, never used plainly)
Spanish, Italian, Latin, Greek, Portuguese, French, Hindi/Sanskrit/Urdu, English: all allowed as
**ingredients**. A root is never the name on its own: no direct words in any language
(not "Amore", not "Prem", not "Tether"). Every name is a combination, blend or wordplay.
For a US audience, lean on roots an American can say and half-recognise (amore, luce, casa);
Hindi roots work best fused so the result still reads easily in English (kin+saath → Kinsaath? say
it aloud first).

| Feeling | Roots |
|---|---|
| love, care | amor, amore, cara/caro, caritas, philo-, agape, querida |
| together, with | con-, co-, sym-/syn-, juntos, insieme, cum, -ensemble |
| near, close | cerca, vicino, prope, prox-, para- (beside) |
| keep, hold | tenere, ten-, serva, custos, guard |
| home, hearth | casa, domus, foco/focus (hearth), lar |
| link, thread | filo, nexus, vinc- (bind), liga, nodo |
| light, warmth | luce, lumen, calor, sol |
| people, kin | kin, gens, familia, tribu, apna, parivar |
| love (Hindi/Urdu) | prem, pyar, ishq, sneh, dil |
| together (Hindi) | saath, sang, milan |

## Step 3: techniques (`scripts/combine.py` does the first four; wordplay is yours)
- **Compound**: short English word + root → kin+amore = Kinamore. The best results today.
- **Blend**: overlap two words at a shared sound → amor+orbit = Amorbit.
- **Clipped root + vowel ending**: vinculum → Vinca, Vincu; proximo → Proxa.
- **Invented, pronounceable**: CV-CV(-CV) shapes (Ka-mo-ra, Lu-ve-na): easiest to own.
- **Wordplay**: a pun or double meaning that still spells cleanly (Kinamore = "kin" + "amore" and
  "kin, and more"). Look for the second reading on purpose.
- **Cross-language fusion**: one English root + one foreign root, or two foreign roots
  (dil + amore → Dilamore). Check it doesn't land on an existing word in either language.
- **Never a plain word**, foreign or English. Contigo, Insieme, Saath unchanged = rejected.

## Hard rules (the screener enforces most)
- No plain dictionary word in any language (en/es/it/pt/fr/de/hi…): always taken, and not ownable.
- No "autocorrect" names: a real word with a vowel dropped or letter swapped (Tethr, Twyne,
  Flickr). They read as typos, and the real word owns search.
- No overused endings: -ly, -ify, -io, -hub, -sy. Crowded; only keep if everything else is clear.
- 5–9 letters. Spellable after hearing it once (no y-for-i, ph, ae, x tricks).
- Must sound fine said out loud: Parakin → "Parkin" (a drug). Say every finalist aloud.
- Covers the whole product, not one slice (a "couples" word for an app that also does family,
  accountability and AI is too narrow).

## Worked example (closeness app, December 2026)
Territories: love, kin/people, home, near. Roots A: kin, dil, casa, luce. Roots B: amore, nido,
cara, orbit. `combine.py --screen` → 20 PASS. By ear: Kinamore (second meaning "kin and more"),
Casamore (home + love), Dilamore. Domains: kinamore.com + .app free. Searches: no app, no brand,
no sound-alike. Lost on the way: Kinlo (Kynlo + kinlo.com skincare), Parakin (sounds like Parkin,
a drug), Paramore (the band), Tethr (typo of tether, several Tethr apps).
