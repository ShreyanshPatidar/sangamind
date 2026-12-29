"""Export the delivery kit from the approved logo: colour variants, PNG sizes, web/app icons.

Usage:
  python kit.py --mark symbol.svg --lockup lockup.svg --brand "#RRGGBB" --tile "#RRGGBB" \
      --tile-mark white --out logo-kit
  Optional: --favicon-mark symbol-small.svg   (a simplified drawing for 16-48 px)
            --name "Product Name"              (for the web manifest)

Every colour comes from the arguments: the kit never invents a brand colour.
"""
import argparse
import json
import re
import shutil
import tempfile
from pathlib import Path

from PIL import Image

from _render import render_svg

MARK_PNG = (16, 32, 48, 64, 128, 256, 512, 1024)
LOCKUP_PNG = (128, 256, 512)          # heights
COLOR_PROPS = ("fill", "stroke", "stop-color")


def recolour(svg_text, colour):
    """Flatten every paint in the SVG to one colour (keeps 'none' and transparency)."""
    def attr(m):
        val = m.group(3).strip().lower()
        return m.group(0) if val in ("none", "transparent") else f'{m.group(1)}={m.group(2)}{colour}{m.group(2)}'

    def style(m):
        val = m.group(2).strip().lower()
        return m.group(0) if val in ("none", "transparent") else f"{m.group(1)}:{colour}"

    props = "|".join(COLOR_PROPS)
    out = re.sub(rf'\b({props})\s*=\s*(["\'])(.*?)\2', attr, svg_text)
    out = re.sub(rf'\b({props})\s*:\s*([^;"\']+)', style, out)
    # shapes with no fill at all default to black: give the root a fill so they follow too
    out = re.sub(r"<svg\b", f'<svg fill="{colour}"', out, count=1) if 'fill="' not in out.split(">", 1)[0] else out
    return out


def luminance(hex_):
    r, g, b = (int(hex_.lstrip("#")[i:i + 2], 16) / 255 for i in (0, 2, 4))
    lin = lambda c: c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4
    return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)


def contrast(a, b):
    la, lb = sorted((luminance(a), luminance(b)), reverse=True)
    return (la + 0.05) / (lb + 0.05)


def contrast_report(brand, tile_hex, tile_mark):
    """Stop before exporting icons nobody can see. Graphics need 3:1 (WCAG 1.4.11)."""
    problems = []
    for name, surface in (("white", "#FFFFFF"), ("black", "#000000")):
        c = contrast(brand, surface)
        print(f"  brand {brand} on {name}: {c:.2f}:1 {'ok' if c >= 3 else 'LOW - use the black/white version there'}")
    mark_hex = {"white": "#FFFFFF", "black": "#000000", "brand": brand}.get(tile_mark)
    if mark_hex:
        c = contrast(mark_hex, tile_hex)
        print(f"  app-icon mark ({tile_mark}) on tile {tile_hex}: {c:.2f}:1")
        if c < 3:
            problems.append(f"the {tile_mark} mark on tile {tile_hex} is {c:.2f}:1 (needs 3:1): pick another --tile-mark or --tile")
    return problems


def tile(png_mark, size, bg_hex, scale):
    bg = tuple(int(bg_hex.lstrip("#")[i:i + 2], 16) for i in (0, 2, 4))
    t = Image.new("RGBA", (size, size), bg + (255,))
    m = Image.open(png_mark).convert("RGBA")
    box = m.getchannel("A").getbbox()
    if box:
        m = m.crop(box)
    m.thumbnail((round(size * scale), round(size * scale)), Image.LANCZOS)
    t.alpha_composite(m, ((size - m.width) // 2, (size - m.height) // 2))
    return t


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--mark", required=True, help="the symbol / icon SVG (square)")
    ap.add_argument("--lockup", help="symbol + name SVG")
    ap.add_argument("--wordmark", help="name-only SVG")
    ap.add_argument("--favicon-mark", help="simplified symbol for 16-48 px")
    ap.add_argument("--brand", required=True, help="main brand colour, hex")
    ap.add_argument("--tile", required=True, help="app-icon background colour, hex")
    ap.add_argument("--tile-mark", default="white", choices=["white", "black", "brand", "original"],
                    help="how the mark is drawn on the app-icon tile")
    ap.add_argument("--name", default="", help="product name for site.webmanifest")
    ap.add_argument("--out", default="logo-kit")
    ap.add_argument("--force", action="store_true", help="export even if the contrast check fails")
    a = ap.parse_args()

    print("Contrast:")
    problems = contrast_report(a.brand, a.tile, a.tile_mark)
    if problems and not a.force:
        raise SystemExit("STOP  " + "\n      ".join(problems) + "\n      (--force to export anyway)")

    out = Path(a.out)
    svg_dir, png_dir, web_dir = out / "svg", out / "png", out / "web"
    for d in (svg_dir, png_dir, web_dir):
        d.mkdir(parents=True, exist_ok=True)

    sources = {"mark": a.mark, "lockup": a.lockup, "wordmark": a.wordmark}
    variants = {"black": "#000000", "white": "#FFFFFF", "brand": a.brand}
    made = {}
    for key, src in sources.items():
        if not src:
            continue
        text = Path(src).read_text(encoding="utf-8")
        shutil.copy(src, svg_dir / f"{key}.svg")
        made[(key, "original")] = svg_dir / f"{key}.svg"
        for vname, col in variants.items():
            p = svg_dir / f"{key}-{vname}.svg"
            p.write_text(recolour(text, col), encoding="utf-8")
            made[(key, vname)] = p

    for s in MARK_PNG:
        render_svg(made[("mark", "original")], png_dir / f"mark-{s}.png", s)
    for key in ("lockup", "wordmark"):
        if (key, "original") in made:
            for h in LOCKUP_PNG:
                for v in ("original", "white", "black"):
                    suffix = "" if v == "original" else f"-{v}"
                    render_svg(made[(key, v)], png_dir / f"{key}{suffix}-h{h}.png", h)

    fav_src = Path(a.favicon_mark) if a.favicon_mark else made[("mark", "original")]
    shutil.copy(fav_src, web_dir / "favicon.svg")
    with tempfile.TemporaryDirectory() as tmp:
        big = render_svg(fav_src, Path(tmp) / "fav.png", 256)
        Image.open(big).convert("RGBA").save(web_dir / "favicon.ico", sizes=[(16, 16), (32, 32), (48, 48)])
        on_tile = made[("mark", a.tile_mark)]
        tpng = render_svg(on_tile, Path(tmp) / "tile.png", 1024)
        tile(tpng, 180, a.tile, 0.70).convert("RGB").save(web_dir / "apple-touch-icon.png")
        tile(tpng, 192, a.tile, 0.70).save(web_dir / "icon-192.png")
        tile(tpng, 512, a.tile, 0.70).save(web_dir / "icon-512.png")
        # maskable: Android crops to a circle inside the inner 80 %, so keep the mark small
        tile(tpng, 512, a.tile, 0.55).save(web_dir / "icon-maskable-512.png")

    manifest = {
        "name": a.name, "short_name": a.name,
        "icons": [
            {"src": "/icon-192.png", "sizes": "192x192", "type": "image/png"},
            {"src": "/icon-512.png", "sizes": "512x512", "type": "image/png"},
            {"src": "/icon-maskable-512.png", "sizes": "512x512", "type": "image/png", "purpose": "maskable"},
        ],
        "theme_color": a.brand, "background_color": a.tile,
    }
    (web_dir / "site.webmanifest").write_text(json.dumps(manifest, indent=2), encoding="utf-8")
    (web_dir / "head.html").write_text(
        '<link rel="icon" href="/favicon.ico" sizes="48x48">\n'
        '<link rel="icon" href="/favicon.svg" type="image/svg+xml">\n'
        '<link rel="apple-touch-icon" href="/apple-touch-icon.png">\n'
        '<link rel="manifest" href="/site.webmanifest">\n', encoding="utf-8")

    files = sorted(p.relative_to(out).as_posix() for p in out.rglob("*") if p.is_file())
    print(f"{out.resolve()}  ({len(files)} files)")
    for f in files:
        print("  " + f)


if __name__ == "__main__":
    main()
