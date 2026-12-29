"""Set a word in a real font and save it as outlined SVG paths (no live <text>).

Hand-drawing letters in SVG code is where AI logos look amateur. Start from a proper typeface,
outline it, then customise one or two letters by editing the paths.

Usage:
  python wordmark.py "Name" --google "Family Name" --weight 700 --tracking 0.02 -o word.svg
  python wordmark.py "NAME" --font C:/path/Font.ttf --tracking 0.12 --kern "AV=-0.03" -o word.svg
  python wordmark.py --list "Inter"        # show the files a Google family has

--google downloads from the google/fonts repo (OFL/Apache, so logo use is allowed) into a cache.
--tracking and --kern are in em (0.05 = 5 % of the font size). Kerning comes from the font when
uharfbuzz is installed (pip install uharfbuzz); otherwise only --kern pairs apply, so check spacing
by eye on the render.
"""
import argparse
import json
import re
import sys
import urllib.error
import urllib.request
from pathlib import Path

from fontTools.pens.boundsPen import BoundsPen
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTFont

CACHE = Path.home() / ".cache" / "brand-logo" / "fonts"
API = "https://api.github.com/repos/google/fonts/contents/{lic}/{slug}"
RAW = "https://raw.githubusercontent.com/google/fonts/main/{lic}/{slug}/{file}"


def _list_dir(lic, slug):
    """Directory listing from the GitHub API; falls back to the gh CLI when anonymous calls are
    rate-limited (60 an hour). Returns None if the folder doesn't exist."""
    url = API.format(lic=lic, slug=slug)
    try:
        req = urllib.request.Request(url, headers={"User-Agent": "brand-logo-skill"})
        with urllib.request.urlopen(req, timeout=20) as r:
            return json.load(r)
    except urllib.error.HTTPError as e:
        if e.code == 404:
            return None
        if e.code not in (403, 429):
            raise
    import shutil
    import subprocess
    if not shutil.which("gh"):
        raise SystemExit("GitHub rate limit hit and no gh CLI to fall back on: wait an hour or pass --font")
    r = subprocess.run(["gh", "api", url.replace("https://api.github.com/", "")], capture_output=True, text=True)
    if r.returncode != 0:
        if "404" in r.stderr or "Not Found" in r.stderr:
            return None
        raise SystemExit(f"gh api failed: {r.stderr.strip()[:200]}")
    return json.loads(r.stdout)


def google_files(family):
    slug = re.sub(r"[^a-z0-9]", "", family.lower())
    listing = CACHE / f"{slug}.listing.json"          # cached so repeat runs make no API calls
    if listing.exists():
        lic, files = json.loads(listing.read_text())
        return lic, slug, files
    for lic in ("ofl", "apache", "ufl"):
        items = _list_dir(lic, slug)
        if not items:
            continue
        files = [i["name"] for i in items if i["name"].lower().endswith((".ttf", ".otf"))]
        if files:
            CACHE.mkdir(parents=True, exist_ok=True)
            listing.write_text(json.dumps([lic, files]))
            return lic, slug, files
    raise SystemExit(f"'{family}' not found in google/fonts (use the exact family name from fonts.google.com)")


def google_font(family, italic):
    lic, slug, files = google_files(family)
    pick = [f for f in files if ("Italic" in f) == italic] or files
    variable = [f for f in pick if "[" in f]
    regular = [f for f in pick if re.search(r"-(Regular|Bold)\.", f)]
    name = (variable or regular or pick)[0]
    dest = CACHE / name
    if not dest.exists():
        CACHE.mkdir(parents=True, exist_ok=True)
        req = urllib.request.Request(RAW.format(lic=lic, slug=slug, file=urllib.request.quote(name)),
                                     headers={"User-Agent": "brand-logo-skill"})
        with urllib.request.urlopen(req, timeout=60) as r:
            dest.write_bytes(r.read())
    return dest, lic


def shaped_advances(font_path, text, location):
    """(glyph_name, x_advance_units) using HarfBuzz when available, else cmap + hmtx."""
    try:
        import uharfbuzz as hb
        blob = hb.Blob.from_file_path(str(font_path))
        face = hb.Face(blob)
        f = hb.Font(face)
        if location:
            f.set_variations(location)
        buf = hb.Buffer()
        buf.add_str(text)
        buf.guess_segment_properties()
        hb.shape(f, buf, {"kern": True, "liga": False})
        tt = TTFont(font_path)
        order = tt.getGlyphOrder()
        return [(order[i.codepoint], p.x_advance) for i, p in zip(buf.glyph_infos, buf.glyph_positions)], True
    except ImportError:
        tt = TTFont(font_path)
        cmap = tt.getBestCmap()
        gs = tt.getGlyphSet(location=location or None)
        out = []
        for ch in text:
            g = cmap.get(ord(ch))
            if g is None:
                raise SystemExit(f"Font has no glyph for {ch!r}")
            out.append((g, gs[g].width))
        return out, False


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("text", nargs="?")
    src = ap.add_mutually_exclusive_group()
    src.add_argument("--font", help="path to a .ttf/.otf you are licensed to use in a logo")
    src.add_argument("--google", help="Google Fonts family name, e.g. 'DM Serif Display'")
    ap.add_argument("--list", metavar="FAMILY", help="list the font files of a Google family and exit")
    ap.add_argument("--italic", action="store_true")
    ap.add_argument("--weight", type=float, help="wght axis value for variable fonts (100-900)")
    ap.add_argument("--width", type=float, help="wdth axis value for variable fonts")
    ap.add_argument("--tracking", type=float, default=0.0, help="extra space between letters, in em")
    ap.add_argument("--kern", action="append", default=[], help="pair adjust, e.g. AV=-0.04 (em); repeatable")
    ap.add_argument("--fill", default="currentColor", help="fill colour (default currentColor)")
    ap.add_argument("--height", type=float, default=200, help="ink height of the word in SVG units")
    ap.add_argument("-o", "--out", default="wordmark.svg")
    a = ap.parse_args()

    if a.list:
        lic, slug, files = google_files(a.list)
        print(f"{lic}/{slug}:", *files, sep="\n  ")
        return
    if not a.text or not (a.font or a.google):
        ap.error("give the text and --font or --google")

    if a.google:
        path, lic = google_font(a.google, a.italic)
        licence_note = f"{a.google} ({lic.upper()}, logo use allowed)"
    else:
        path, licence_note = Path(a.font), f"{Path(a.font).name} (check its licence allows logo use)"

    tt = TTFont(path)
    axes = {ax.axisTag for ax in tt["fvar"].axes} if "fvar" in tt else set()
    location = {}
    if a.weight is not None:
        if "wght" in axes:
            location["wght"] = a.weight
        else:
            print("WARN  not a variable-weight font: --weight ignored (pick the static weight file)", file=sys.stderr)
    if a.width is not None and "wdth" in axes:
        location["wdth"] = a.width

    upm = tt["head"].unitsPerEm
    gs = tt.getGlyphSet(location=location or None)
    glyphs, shaped = shaped_advances(path, a.text, location)
    pairs = {}
    for k in a.kern:
        pair, val = k.split("=")
        pairs[pair] = float(val) * upm

    # pass 1: where each glyph goes, and the bounds of the whole word (font units, y flipped)
    offsets, x = [], 0.0
    bounds = BoundsPen(gs)
    for i, (g, adv) in enumerate(glyphs):
        offsets.append(x)
        gs[g].draw(TransformPen(bounds, (1, 0, 0, -1, x, 0)))
        x += adv + a.tracking * upm
        if i + 1 < len(a.text):
            x += pairs.get(a.text[i:i + 2], 0)
    if not bounds.bounds:
        raise SystemExit("Nothing drawn")
    x0, y0, x1, y1 = bounds.bounds

    # pass 2: draw scaled so the word is --height units tall, origin at 0,0, short numbers,
    # one <path> per letter with an id, so a single letter can be found and customised
    s = a.height / (y1 - y0)
    pad = round(a.height * 0.04)
    ntos = lambda v: (f"{v:.1f}".rstrip("0").rstrip(".")) or "0"
    paths = []
    for i, ((g, _), off) in enumerate(zip(glyphs, offsets)):
        pen = SVGPathPen(gs, ntos=ntos)
        gs[g].draw(TransformPen(pen, (s, 0, 0, -s, s * (off - x0) + pad, -s * y0 + pad)))
        d = pen.getCommands()
        if d:
            ch = a.text[i] if i < len(a.text) and a.text[i].isalnum() else "x"
            paths.append(f'  <path id="l{i}-{ch}" d="{d}"/>')
    vw, vh = round(s * (x1 - x0)) + 2 * pad, a.height + 2 * pad
    body = "\n".join(paths)
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {vw} {vh}">\n'
           f'<g id="wordmark" fill="{a.fill}">\n{body}\n</g>\n</svg>\n')
    Path(a.out).write_text(svg, encoding="utf-8")
    print(f"{Path(a.out).resolve()}  font: {licence_note}  kerning: {'font' if shaped else 'manual only'}")


if __name__ == "__main__":
    main()
