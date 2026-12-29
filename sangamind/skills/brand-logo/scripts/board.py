"""One image that shows every concept the way a logo actually gets used.

Per concept, one row: on light, squint (blurred silhouette), one-colour, reversed, true 64/32/16 px, and the 16 px
render blown up so you can see whether the idea survives a favicon.

Usage:
  python board.py a.svg b.svg c.svg --names "A Orbit" "B Monogram" "C Seal" \
      --notes "one line idea" "..." "..." --recommend 1 -o board.png
"""
import argparse
import tempfile
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

from _render import render_svg

CELL_W, CELL_H = 260, 200
GAP = 16
LABEL_W = 300


def font(size, bold=False):
    for name in (("arialbd.ttf", "DejaVuSans-Bold.ttf") if bold else ("arial.ttf", "DejaVuSans.ttf")):
        try:
            return ImageFont.truetype(name, size)
        except OSError:
            continue
    return ImageFont.load_default(size=size)


def hex_rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def solid(img, rgb):
    """Every non-transparent pixel becomes one colour: the one-colour / reversed test."""
    flat = Image.new("RGBA", img.size, rgb + (255,))
    flat.putalpha(img.getchannel("A"))
    return flat


def fit(img, w, h):
    im = img.copy()
    im.thumbnail((w, h), Image.LANCZOS)
    return im


def at_height(img, h):
    w = max(1, round(img.width * h / img.height))
    return img.resize((w, h), Image.LANCZOS)


def cell(bg, art, w=CELL_W, h=CELL_H, pad=24):
    c = Image.new("RGBA", (w, h), bg + (255,))
    a = fit(art, w - 2 * pad, h - 2 * pad)
    c.alpha_composite(a, ((w - a.width) // 2, (h - a.height) // 2))
    return c


def squint_cell(bg, art, ink):
    """Blurred silhouette: is the shape still distinct when detail is gone?"""
    c = cell(bg, solid(art, ink))
    return c.filter(ImageFilter.GaussianBlur(9))


def sizes_cell(bg, art, ink):
    c = Image.new("RGBA", (CELL_W, CELL_H), bg + (255,))
    x, y = 20, 40
    wide = art.width / art.height > 1.6          # lockups and wordmarks: stack them, smaller heights
    for s in ((32, 24, 16) if wide else (64, 32, 16)):
        a = at_height(art, s)
        if wide:
            c.alpha_composite(a, (x, y))
            ImageDraw.Draw(c).text((x + a.width + 10, y + s // 2 - 7), f"{s}px", fill=ink, font=font(13))
            y += s + 22
            continue
        c.alpha_composite(a, (x, (CELL_H - s) // 2 - 10))
        ImageDraw.Draw(c).text((x, CELL_H // 2 + 40), f"{s}px", fill=ink, font=font(13))
        x += a.width + 28
    return c


def zoom_cell(bg, art, ink):
    small = at_height(art, 16)
    big = small.resize((small.width * 7, small.height * 7), Image.NEAREST)
    c = cell(bg, big, pad=30)
    ImageDraw.Draw(c).text((10, CELL_H - 22), "16px, zoomed", fill=ink, font=font(13))
    return c


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("svgs", nargs="+")
    ap.add_argument("--names", nargs="*", default=[])
    ap.add_argument("--notes", nargs="*", default=[])
    ap.add_argument("--recommend", type=int, default=0, help="1-based index of the pick")
    ap.add_argument("--light", default="#FFFFFF", help="light test surface")
    ap.add_argument("--dark", default="#141414", help="dark test surface")
    ap.add_argument("--ink", default="#111111", help="one-colour test ink")
    ap.add_argument("--greyscale", action="store_true", help="show the main cells in grey (judge form, not colour)")
    ap.add_argument("-o", "--out", default="board.png")
    a = ap.parse_args()

    light, dark, ink = hex_rgb(a.light), hex_rgb(a.dark), hex_rgb(a.ink)
    label_ink = (90, 90, 90)
    heads = ["On light", "Squint", "One colour", "Reversed", "Real sizes", "Favicon"]

    rows = []
    with tempfile.TemporaryDirectory() as tmp:
        for i, s in enumerate(a.svgs):
            png = render_svg(s, Path(tmp) / f"{i}.png", 512)
            art = Image.open(png).convert("RGBA")
            bbox = art.getchannel("A").getbbox()
            if bbox:
                art = art.crop(bbox)
            else:
                print(f"WARN  {s}: rendered empty")
            main_art = art.convert("LA").convert("RGBA") if a.greyscale else art
            if a.greyscale:
                main_art.putalpha(art.getchannel("A"))
            rows.append((s, [
                cell(light, main_art), squint_cell(light, art, ink),
                cell(light, solid(art, ink)), cell(dark, solid(art, light)),
                sizes_cell(light, art, label_ink), zoom_cell(light, art, label_ink),
            ]))

    W = LABEL_W + len(heads) * (CELL_W + GAP) + GAP
    head_h = 50
    H = head_h + len(rows) * (CELL_H + GAP) + GAP
    board = Image.new("RGBA", (W, H), (236, 236, 236, 255))
    d = ImageDraw.Draw(board)
    for j, h in enumerate(heads):
        d.text((LABEL_W + j * (CELL_W + GAP) + 6, 18), h, fill=label_ink, font=font(16, True))
    for i, (s, cells) in enumerate(rows):
        y = head_h + i * (CELL_H + GAP)
        letter = chr(65 + i)
        name = a.names[i] if i < len(a.names) else Path(s).stem
        note = a.notes[i] if i < len(a.notes) else ""
        title = name if name[:2] == f"{letter} " else f"{letter}  {name}"
        d.text((GAP, y + 8), title, fill=(20, 20, 20), font=font(20, True))
        if a.recommend == i + 1:
            d.text((GAP, y + 38), "RECOMMENDED", fill=(20, 110, 60), font=font(14, True))
        words, line, ly = note.split(), "", y + 66
        for w in words:
            if d.textlength(line + " " + w, font=font(14)) > LABEL_W - 2 * GAP:
                d.text((GAP, ly), line.strip(), fill=label_ink, font=font(14))
                line, ly = "", ly + 20
            line += " " + w
        if line:
            d.text((GAP, ly), line.strip(), fill=label_ink, font=font(14))
        for j, c in enumerate(cells):
            board.alpha_composite(c, (LABEL_W + j * (CELL_W + GAP), y))
    board.convert("RGB").save(a.out)
    print(Path(a.out).resolve())


if __name__ == "__main__":
    main()
