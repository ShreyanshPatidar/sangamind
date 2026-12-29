# Craft

Defaults that keep a piece from looking generated. Break one on purpose, never by accident.

## Look: write `LOOK.md` first

Half a page, before any frame:

- **Colour.** One background, one or two quiet neutrals, one loud colour. The loud colour is a
  pointer: in any frame it sits on the thing to look at, and nowhere else.
- **Type.** One family for headlines, at most one more for everything else, both licensed. Sizes step by
  a fixed ratio (1.25 is a good start). On a wide frame a headline is at least 5% of the height; on a
  vertical one, larger still, because it is watched at arm's length on a phone.
- **Shape.** Pick a side and stay there: round or sharp, flat or deep, thin line or thick.
- **Source limits.** Note the real pixel size of every supplied image. A logo enlarged past its own size
  goes soft and it shows, so ask for the vector early.

Take colours and fonts from the brand's own files. Never eyeball a hex code from a screenshot.

**The generic look to avoid:** purple-to-blue gradients, glowing orbs, floating glass cards, particles
for no reason, everything centred, every element fading up by the same 20 pixels.

## Frame

- One thing to look at. If two things compete, one belongs in the next beat.
- Keep words 5% in from every edge and moving action 3.5% in. On vertical video leave the bottom fifth and
  right edge clear: the app draws its buttons and caption there.
- Line things up to a grid. Left-align text unless it is a single centred line.
- Words over a picture need calm behind them: a plate, a gradient or an empty part of the shot.

## Time

- With a voice, the voice is the clock (about 150 words a minute). Without one, the music's beat is.
- Words stay up long enough to be read by someone who has never seen them: a second to find them, plus
  a second for every three words, counted from when they stop moving.
- **Stillness is part of the design.** After the main idea lands, let it sit. If everything always moves,
  nothing is important.
- The first frame already has something in it. The last frame is settled, so it can be cut or held.

## Movement

- Things arrive fast and settle, and leave slowly and speed up. Even speed is for machines and clocks.
- A group arrives as a ripple, two to four frames apart, in the order it should be read.
- Let moves overlap: the next begins while the last is settling. Start-stop-start-stop reads as slides.
- Give it weight. Big things move slower and overshoot less than small ones.
- Move for a reason: to show where something came from, what it belongs to, or what changed.

## Cuts

Something crosses every cut: a shape that becomes the next shape, a line the eye follows, a camera
move that continues, a colour that fills the frame and turns into the next background. Write it down as
*carrier → lands on*. "The orange dot drops, becomes the O → lands on 'open'."

A cross-fade is the answer only when nothing connects the two ideas, which usually means the order is wrong.
No empty frames, no flash of white, no dip to black between ideas.

## Sound

- Most pieces are watched muted first, so they must work without it. Then sound makes them feel expensive.
- Score the moments that matter, roughly one action in five. A whoosh on everything is noise.
- A hit is placed on the frame the thing *lands*, not the frame it starts moving.
- Under a voice, music sits about 18 dB lower. If you notice the music, it is too loud.
- Music needs a licence that covers the use. For effects, `explainer-video/tools/openverse.py` in this
  plugin searches openly licensed recordings and logs the credit.

## Remotion

- Frame 40 must look the same every time it is drawn. So everything is computed from the current frame:
  no clocks or timeouts, `random('seed')` instead of `Math.random()`, and all assets local.
- Give each beat its own scene file. Keep all timings together in `src/timing.ts` and all colours, fonts
  and sizes in `src/look.ts`. A scene containing a bare number or hex code is a bug.
- Clamp `interpolate()` at both ends, or values run past their targets.
- Check a beat with stills before rendering it: its start, its middle and its settled frame.
  `npx remotion still src/index.ts Main out/f040.png --frame=40` (`Main` is your composition's id)
- Final: `npx remotion render src/index.ts Main ../out/silent.mp4 --codec=h264 --crf=16`, then add the
  sound and set the standard colour range in one go. Without this step colours can shift between players:

```bash
ffmpeg -i out/silent.mp4 -i assets/mix.wav -map 0:v -map 1:a \
  -vf "scale=in_range=full:out_range=tv,format=yuv420p" -color_range tv \
  -c:v libx264 -crf 16 -c:a aac -b:a 192k -ar 48000 -movflags +faststart out/final.mp4
```
  Use `in_range=full` only if the render really is full range (`ffprobe` shows `pc` or `yuvj420p`).
  Then compare one brand colour in the MP4 against its hex code.
