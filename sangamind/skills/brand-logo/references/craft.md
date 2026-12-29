# Craft: building a logo that holds up

## SVG construction
- Describe the construction in words before writing it: primitives, grid unit, radii, angles.
- Canvas `viewBox="0 0 512 512"`, mark kept inside a ~448 box (32 px margin) so tiles and favicons
  don't touch the edge. Lockups: height 512, width as needed.
- Flat `fill`, no strokes in final files where possible (outline strokes to shapes; strokes scale
  oddly in some tools). If strokes stay: one width across the mark, `stroke-linecap/linejoin` set.
- Angles from 0/15/30/45/60/90. Radii from a small set (e.g. 16/32/64). Near-misses (44°) look like
  mistakes.
- Circles and arcs with `<circle>` or `A` commands, not Bézier approximations.
- Negative space is real holes: one path, `fill-rule="evenodd"`, not a white shape on top (white
  shapes break on dark backgrounds and in one-colour).
- Group meaningfully: `<g id="symbol">`, `<g id="wordmark">`, so "make the symbol bigger" is easy.
- Nothing finer than 1/48 of the box; gaps at least that wide too. 16 px is the test.

## Optical corrections (where AI-drawn marks look amateur)
- Round and pointed shapes overshoot flat ones by 1-3 % to look the same size.
- Centre optically: a hair above geometric centre; triangles sit lower than their box suggests.
- Horizontals look heavier than verticals at the same width: thin them slightly.
- The reversed (white on dark) version looks bolder: thin it 2-4 % if it glows.
- Where curves meet straights, ease the join; a kink at the tangent shows at large sizes.

## Wordmarks
- Pick the typeface for the adjectives, then customise one thing: a cut terminal, a join between two
  letters, a ligature, a letter's counter shaped like the symbol. One change, not five.
- Spacing is optical: round letters (O, C) need less space than straight ones (H, I). Use `--kern`
  pairs and look at the render; tracking for all-caps is usually +0.04 to +0.12 em.
- Lowercase reads friendly, caps read solid; mixed case only when the name has a clear second word.
- Check each changed letter at first glance: if a modified "a" reads as "o", undo it.
- To change a letter, delete its `<path id="lN-x">` and draw the replacement from primitives at the
  same position, stroke width matched to the font's stem (measure it from the path: stem x to x).
  Swapping a whole letter (open-ring o, half-disc i-dot) is reliable; nudging Bézier points is not.
- A change only counts if it survives 32 px on the board. Wordmark details smaller than the stem
  width disappear: they're invisible at app sizes.

## Colour
- Form first, colour last. The mark must work in black.
- 1 brand colour + neutrals is normal; 2 if there's a reason; 3 rarely.
- Contrast: 3:1 minimum for the mark against its background, 4.5:1 for any small text in it.
- Check the category: if every competitor is blue, blue makes you invisible.
- Give HEX + RGB always; CMYK and a Pantone match only when it will be printed.

## Category clichés (banned unless given a genuinely new form)
| Category | Clichés |
|---|---|
| Finance / fintech | upward arrow, shield, globe, coin, blue |
| Tech / SaaS / AI | hexagon, circuit lines, brain, spark, gradient blob, purple-blue |
| Food / fresh produce | leaf, sun over field, smiling fruit, green + orange |
| Health | cross, heart with pulse line, caring hands |
| Real estate / building | house roof, key, skyline |
| Education | open book, graduation cap, owl, lightbulb |
| Media / video | play triangle, film strip, camera lens |
| Logistics | swoosh, arrow, truck, globe |
| Fitness | flexed arm, flame, lightning |
For a category not listed, write its clichés down before drawing. If your first idea is on the list,
it was everyone's first idea.

## Mark-type choice
- Long or hard name → a symbol or lettermark carries recognition; the wordmark sits beside it.
- Short, distinctive name → a strong wordmark may be the whole logo.
- App-first product → the symbol must work alone in a rounded square at 48 px.
- Packaging or signage → emblems and wordmarks earn their detail; check the smallest print size.
- Many sub-brands coming → pick a system: shared symbol, varied wordmark (or the reverse).

## Final checklist
- [ ] `svg_check.py --final` passes on every delivered SVG
- [ ] Board: reads at 16 px, works in one colour and reversed, no accidental shapes
- [ ] No live text, no rasters, no filters
- [ ] Symbol, wordmark, horizontal and stacked lockups exist and share one spacing rule
- [ ] Colours given as codes, contrast checked
- [ ] Fonts and licences named
- [ ] Trademark and reverse-image search handed to the user as their step
