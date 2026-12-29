# Brand images with AI image models

Image models (Gemini/Imagen, GPT image, Midjourney, Flux, Ideogram, Recraft and the rest) are good at
scenes, textures, products and light. They are bad at three things a brand depends on: exact text,
exact shapes and exact colours. Plan around that instead of re-rolling.

## The rules
1. **Never ask the model for the logo or the brand name.** It will misspell it, redraw the mark, or
   make something close enough to cause confusion. The real logo is composited afterwards.
2. **Prompt for the empty space.** Say where the logo or headline will go: "plain unbranded white
   carton, front face blank and facing camera" or "clean empty area in the upper left third for a logo".
3. **Say "no text, no letters, no logos, no watermarks"** in every prompt (and as a negative prompt
   where the tool has one). Background signage is where stray letters creep in.
4. **Give colours as words AND codes.** Models read "deep forest green (#RRGGBB)" better than a
   code alone. Expect drift; fix colour in compositing, not by re-rolling.
5. **One style block, reused verbatim.** Write the brand's style once (below) and paste it into every
   prompt so a set of images looks like one brand, not ten.
6. **Aspect ratio from the destination**, not the default square: 1:1 post, 4:5 feed, 9:16 story or
   short, 16:9 banner or thumbnail, 3:1 or 4:1 web hero.
7. **Real people and real brands:** don't generate recognisable real people, other companies' logos or
   products, or fake reviews/testimonials. Keep models generic.

## The style block (write once per brand)
```
Style: [photography | flat illustration | 3D render | paper-cut | line art], [lighting: soft daylight /
studio softbox / golden hour], [palette: <colour name> (#RRGGBB) dominant, <colour> (#RRGGBB) accent,
warm neutrals], [mood: 3 brand adjectives], [composition: generous negative space, single subject,
eye-level], [texture/finish]. No text, no letters, no logos, no watermarks.
```

## Prompt shape
```
<Subject and action, concrete>. <Setting>. <Where the empty space for the logo/headline is>.
<Camera/framing: close-up, 3/4 view, 50mm, shallow depth of field>. <Style block>. Aspect <ratio>.
```
Example (generic): "A plain unbranded kraft paper bag on a light oak table, front face of the bag
blank and facing camera. Morning window light from the left. Clean empty wall above the bag for a
headline. 3/4 view, 50mm, shallow depth of field. <style block>. Aspect 4:5."

## Compositing the real logo
- Use the kit's PNG (transparent) or SVG. Place it on the blank area with the clear-space rule from the
  usage sheet. On photos, use the one-colour white or black version if the brand colour fights the image.
- For packaging or signage, match perspective (a slight skew) and add a faint multiply/shadow so it sits
  on the surface; keep it legible, never distorted.
- Headlines: set them in the brand typeface yourself (HTML/SVG), never inside the model.
- Pillow is enough for flat placement; for perspective use a browser page (CSS transforms) and screenshot
  it with headless Chrome, as `_render.py` does.

## Quality check before handing over
- Zoom to 100 %: hands, edges and product details are where models fail.
- No stray letters or pseudo-logos anywhere in the frame.
- Colours sit close to the palette next to the logo; correct if not.
- The set looks like one brand side by side (same light, palette, angle family).
