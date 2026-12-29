# Checks

Two kinds: what the script measures and what only eyes can judge. A clean script run means "nothing
measurably wrong". It never means "good".

## Measured: `scripts/check_video.py`

| Check | Passes when |
|---|---|
| format | H.264 with AAC, 8-bit 4:2:0, standard colour range |
| frame rate | constant, and the rate asked for |
| shape | the asked shape, short side at least 1080 px (`--draft` allows 720) |
| length | within 5% of the asked seconds |
| blank | no frame is a single flat colour |
| flash | no bright or dark jump that returns within three frames |
| frozen | no still stretch over a second, except the holds you declare |
| loudness | -14 LUFS, give or take 1 |
| peak | true peak no higher than -1 dBTP |

**Declare your holds.** A logo that sits still for its last three seconds is design, not a fault:
`--hold 2-5`. Declaring it also makes you confirm it was on purpose. `--silent` is for a piece with no
sound; `--blank 0-0.2` allows a deliberate empty moment.

## By eye

| Look for | At | How |
|---|---|---|
| Every word, name and number is right | words, frames, rough cut, final | Read it aloud against the brief and its source. Letter by letter for names. |
| It fits the time | words | Spoken: words ÷ 2.5 = seconds, within 10%. On screen: words ÷ 3, plus 1 second. |
| Words clear of the edges and the app's buttons | frames, rough cut, final | 5% in all round; bottom fifth clear on vertical. |
| Nothing collides or gets clipped | frames, rough cut, final | Check mid-move too, not only the settled frames. |
| Text is readable at its worst moment | frames, rough cut, final | 4.5:1 contrast on the frame where the background is least helpful. |
| Every cut has a carrier | cuts, rough cut | Step through the six frames around each cut. |
| Sound and picture agree | rough cut, final | A hit or a key word is within two frames of its picture. |
| Every spoken word is clear | final | Listen once on phone speakers. |
| It works muted, and at phone size | rough cut, final | Shrink the sheet to a third. Is the idea still there? |
| It looks like this brand and nobody else | frames | Cover the logo. Could it be a competitor's? Then it isn't finished. |

Then run anything in the user's own `CHECKS.md`.
