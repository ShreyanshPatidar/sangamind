---
name: brand-logo
description: Design a logo and brand identity that is actually usable - no questions first, round one is a spread of six concepts across different mark types (wordmark, lettermark, abstract symbol, pictorial, emblem, combination) drawn as clean SVG, rendered and tested at real sizes before anyone sees them, then a full kit for the chosen one (colour variants, lockups, favicon and app icons, usage rules). Also writes prompts for AI image generators that keep the brand consistent and never ask them for the logo or its text. Use for "make a logo", "design a logo", "brand identity", "brand kit", "app icon", "favicon", "logo ideas", "redesign my logo", "brand images", "generate images for the brand".
when_to_use: Use whenever a product, app, company, channel or brand needs a logo, mark, icon, favicon, lockup, colour palette or brand kit, or an existing logo needs critique or a refresh; also when brand images, social posts, banners or mockups must be generated with an AI image model and stay on-brand. Typically follows brand-namer once a name is picked.
---

# Brand logo

The goal is one mark the user can live with for years: simple, distinct, readable at 16 px, and
just as good in one colour. Two ways a round fails:
1. **Logos shown before they're tested.** Drawing SVG is drawing blind. Never show a concept you
   haven't rendered, looked at, and run through `board.py`. Anything untested is labelled untested.
2. **One idea shown six times.** Six circles with a letter in them are one concept. Variety of mark
   type and idea is the job, exactly like a naming round.

## 1. No questions. Read the brief from what's already said
Take the name (exact spelling and case), what it is, who it's for, where the logo will mostly live
(app icon, packaging, signage, video, website), and any colours or assets that already exist. If
there's a repo or site, read its theme/tokens and existing assets first. Fill the rest with defaults
and **state the assumptions in one line** above the board. Ask only if the name itself is unknown.

Before drawing, write privately: 3-5 adjectives, the category's clichés (they're banned unless given
a fresh form, see `references/craft.md`), and a word map of nouns and metaphors from the name, the
offer and the promise. The ideas come from the intersections.

## 2. Round one is always a type spread
Six concepts, **one per mark type**, each a different idea:

| Type | What it is | Fails when |
|---|---|---|
| Wordmark | The name set in type, one letter or join customised | it's a stock font with nothing changed |
| Lettermark | Initial(s) built into a mark | it's a letter in a circle |
| Abstract symbol | A shape that carries the feeling, not the product | it needs a paragraph to explain |
| Pictorial | A real object, drawn with a twist | it's clip art (a leaf for organic, a cart for shopping) |
| Emblem / badge | Name inside a contained shape | text gets too small to read under 64 px |
| Combination | Symbol + name, with a link between them (shared stroke, negative space) | the two parts just sit side by side |

Write each as one sentence first. If the sentence could describe a competitor's logo, it isn't a
concept. Build all six only after each sentence passes.

## 3. Build in SVG, black first
Rules and recipes: `references/craft.md`. The short version:
- `viewBox="0 0 512 512"` for symbols, height 512 for lockups; no width/height; flat black fills;
  no colour until the form works. Few anchors, exact angles, consistent stroke and radius.
- **Never hand-draw letters.** Set them in a real typeface with `scripts/wordmark.py`. It outlines
  the text (one `<path id="l0-o">` per letter, short coordinates), so nothing depends on installed
  fonts. To customise, replace a whole letter with drawn geometry (an `o` becomes an open ring)
  rather than editing curve points: there's no boolean tool, and point edits look lumpy.
- Text on a curve (emblems): no tool for it. Keep emblem text straight, or set each letter separately
  and rotate it with `transform`; either way emblem text is unreadable under 64 px, so say so.
- Save each iteration as its own file (`b-lettermark-v2.svg`); don't overwrite.

```bash
python scripts/wordmark.py "Name" --google "Family Name" --weight 600 --tracking 0.02 -o word.svg
python scripts/svg_check.py concepts/*.svg            # FAIL must be fixed, WARN needs a reason
python scripts/_render.py concepts/*.svg --size 512   # then open the PNGs and LOOK at them
```
On Windows use `python`, not `python3`. Scripts need Pillow and fontTools (`pip install pillow fonttools`,
plus `uharfbuzz` for font kerning) and Chrome or Edge for rendering.

## 4. Test, fix, test again (at least two loops)
```bash
python scripts/board.py concepts/a.svg ... concepts/f.svg --names "A Wordmark" ... --notes "one line" ... --recommend 2 --greyscale -o board.png
```
Open `board.png` and judge every row: does it read at 16 px? Does the blurred squint silhouette still
look distinct? Still itself in one colour and reversed?
Any accidental shape when tiny, mirrored or upside down? Do modified letters still read as the
letter? Clean junctions, no slivers? Then the honest tests: would you mistake it for a famous logo
(if it feels familiar and isn't yours, it's someone else's), and is it more than the product drawn?
Fix and re-run until every concept you show passes. Drop a concept rather than show a weak one.
Expect the first board to fail: in testing, round one held a watering can that read as a padlock (handle
on top = shackle), a "clock quarter" that read as Pac-Man, a one-detail wordmark change invisible
below 32 px, and rings that merged at 16 px. None of that shows in SVG code; all of it shows on the board.
Common fixes: fewer, thicker parts for 16 px; move the part that creates the false reading; make
the wordmark's one change bigger and tie it to the symbol.

## 5. Present round one
Show `board.png` (greyscale: colour starts taste debates before the form is settled), then per
concept: letter · type · the one-sentence idea · one honest risk. Lead with your pick and why in a
line. Let the user point ("more like B", "combine A's letter with E's shape"). No questions list.
Round two onwards: go deep in the chosen direction with 3-4 real variations, still tested on the board.

## 6. The kit (only after a direction is picked)
1. Final geometry plus optical fixes; a simplified small-size cut if 16 px loses detail.
2. Colour: 1-2 brand colours with contrast checked against the surfaces they'll sit on. If the
   project has design tokens, take colours from them; never invent a second source of truth.
3. Lockups: horizontal, stacked, symbol-only, wordmark-only, with fixed size and spacing ratios.
4. Export: `python scripts/kit.py --mark mark.svg --lockup lockup.svg --brand "#RRGGBB" --tile "#RRGGBB" --name "Product Name" --out logo-kit`
   (black/white/brand SVGs, PNG sizes, favicon.ico/svg, apple-touch, 192/512/maskable icons, manifest, head tags).
   It checks contrast first (brand on white/black, mark on tile, 3:1 for graphics) and stops on an
   invisible icon. The `brand` variant flattens to one colour: a two-colour mark ships its own original.
5. A one-page usage sheet: clear space (measured from a logo element), minimum sizes, colour codes
   (HEX/RGB, plus CMYK if it will be printed), approved backgrounds, and 4-5 misuses (stretch, recolour,
   effects, busy photo, rotated).
Run `svg_check.py --final` on every delivered SVG and look at the kit PNGs before calling it done.

## 7. Brand images with AI image models
Logos are drawn in SVG, never generated by an image model: they misspell names, invent letterforms
and can't make a vector. Image models do the *surroundings*: mockups, social backgrounds, banners,
product scenes. Read `references/images.md` before writing any image prompt. The rule that matters:
prompt for an empty space where the logo goes, then composite the real SVG/PNG on top.

## Critique or redesign of an existing logo
Run the existing file through `svg_check.py` and `board.py` first, then name what to keep (the
recognised part: colour, shape, a letter) and what fails, with the board as evidence. A refresh keeps
the equity; only propose a full rebrand when the old mark fails the board tests.

## Honesty
- No trademark clearance: tell the user to search the register in the right class and do a reverse
  image search before printing anything. You can't do either for them.
- Name every font used and its licence (`wordmark.py --google` fonts are OFL/Apache, safe for logos).
- Say what you couldn't render or test. Never claim a board you didn't open.
