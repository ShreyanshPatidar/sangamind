"""Shared helper: render an SVG to a transparent PNG with headless Chrome/Edge.

Chrome is the renderer because it is already on every machine we use and draws SVG exactly as a
browser will. No cairo, no Inkscape.
"""
import os
import shutil
import subprocess
import tempfile
from pathlib import Path

CANDIDATES = [
    os.environ.get("CHROME_PATH", ""),
    r"C:\Program Files\Google\Chrome\Application\chrome.exe",
    r"C:\Program Files (x86)\Google\Chrome\Application\chrome.exe",
    r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
    r"C:\Program Files\Microsoft\Edge\Application\msedge.exe",
    "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
    "google-chrome", "chromium", "chromium-browser", "chrome",
]


def find_browser():
    for c in CANDIDATES:
        if not c:
            continue
        p = shutil.which(c) or (c if Path(c).exists() else None)
        if p:
            return p
    raise SystemExit("No Chrome/Edge found. Set CHROME_PATH to the browser executable.")


def svg_aspect(svg_path):
    """Width/height ratio from the viewBox (1.0 if none)."""
    import re
    text = Path(svg_path).read_text(encoding="utf-8", errors="ignore")
    m = re.search(r'viewBox\s*=\s*["\']\s*([-\d.eE]+)[\s,]+([-\d.eE]+)[\s,]+([-\d.eE]+)[\s,]+([-\d.eE]+)', text)
    if not m:
        return 1.0
    w, h = float(m.group(3)), float(m.group(4))
    return w / h if h else 1.0


def render_svg(svg_path, out_png, height, width=None, pad=0.0):
    """Render svg_path into out_png, `height` px tall (width from the viewBox unless given).

    pad: fraction of the box left empty on each side (0.1 = 10 %).
    Background is transparent.
    """
    svg_path = Path(svg_path).resolve()
    if width is None:
        width = max(1, round(height * svg_aspect(svg_path)))
    inner_w, inner_h = width * (1 - 2 * pad), height * (1 - 2 * pad)
    html = f"""<!doctype html><html><head><style>
html,body{{margin:0;padding:0;background:transparent;overflow:hidden}}
body{{width:{width}px;height:{height}px;display:flex;align-items:center;justify-content:center}}
img{{width:{inner_w}px;height:{inner_h}px;object-fit:contain;display:block}}
</style></head><body><img src="{svg_path.as_uri()}"></body></html>"""
    out_png = Path(out_png).resolve()
    out_png.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        page = Path(tmp) / "page.html"
        page.write_text(html, encoding="utf-8")
        cmd = [
            find_browser(), "--headless=new", "--disable-gpu", "--hide-scrollbars",
            "--force-device-scale-factor=1", "--default-background-color=00000000",
            "--allow-file-access-from-files", f"--user-data-dir={tmp}/profile",
            f"--window-size={width},{height}", f"--screenshot={out_png}", page.as_uri(),
        ]
        subprocess.run(cmd, check=True, capture_output=True, timeout=60)
    if not out_png.exists():
        raise SystemExit(f"Render failed for {svg_path}")
    return out_png


if __name__ == "__main__":
    import argparse
    ap = argparse.ArgumentParser(description="Render SVG(s) to transparent PNG with headless Chrome.")
    ap.add_argument("svgs", nargs="+")
    ap.add_argument("--size", type=int, default=512, help="height in px")
    ap.add_argument("--out-dir", default="renders")
    a = ap.parse_args()
    for s in a.svgs:
        out = Path(a.out_dir) / (Path(s).stem + f"-{a.size}.png")
        print(render_svg(s, out, a.size))
