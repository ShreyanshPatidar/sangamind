"""Lint logo SVGs before anyone sees them.

FAIL = must fix before showing. WARN = fix, or be able to say why it's fine.
Usage: python svg_check.py a.svg b.svg [--final]
  --final  treat live <text> as FAIL (a delivered logo must not depend on an installed font)
"""
import argparse
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

COLOR_ATTRS = ("fill", "stroke", "stop-color")


def local(tag):
    return tag.rsplit("}", 1)[-1]


def colours_of(el):
    found = set()
    for a in COLOR_ATTRS:
        v = el.get(a)
        if v:
            found.add(v.strip().lower())
    style = el.get("style") or ""
    for a in COLOR_ATTRS:
        for m in re.finditer(rf"{a}\s*:\s*([^;]+)", style):
            found.add(m.group(1).strip().lower())
    return {c for c in found if c not in ("none", "transparent", "currentcolor", "inherit") and not c.startswith("url(")}


def check(path, final):
    out = []
    try:
        root = ET.parse(path).getroot()
    except ET.ParseError as e:
        return [("FAIL", f"not valid XML: {e}")]

    vb = root.get("viewBox")
    if not vb:
        out.append(("FAIL", "no viewBox: it will not scale cleanly"))
        vw = vh = None
    else:
        _, _, vw, vh = (float(x) for x in re.split(r"[\s,]+", vb.strip()))
    if root.get("width") or root.get("height"):
        out.append(("WARN", "fixed width/height on <svg>: drop them, keep the viewBox"))

    tags = [local(e.tag) for e in root.iter()]
    if "text" in tags:
        out.append(("FAIL" if final else "WARN",
                    "live <text>: convert to paths with wordmark.py (font won't exist on other machines)"))
    for bad, why in (("image", "embedded raster"), ("filter", "filter effect"), ("mask", "mask"),
                     ("foreignObject", "foreignObject"), ("script", "script")):
        if bad in tags:
            out.append(("FAIL", f"<{bad}> ({why}): logos are flat vector shapes"))
    if any(t in tags for t in ("linearGradient", "radialGradient")):
        out.append(("WARN", "gradient: the mark must also work flat; ship a flat version too"))

    for e in root.iter():
        href = e.get("href") or e.get("{http://www.w3.org/1999/xlink}href") or ""
        if href.startswith(("http", "data:", "file:")):
            out.append(("FAIL", f"external/embedded reference: {href[:40]}"))
            break

    cols = set()
    for e in root.iter():
        cols |= colours_of(e)
    if len(cols) > 3:
        out.append(("WARN", f"{len(cols)} colours ({', '.join(sorted(cols))}): aim for 1-2, 3 max"))

    if vw and vh:
        short = min(vw, vh)
        for e in root.iter():
            sw = e.get("stroke-width")
            if sw and e.get("stroke", "none") != "none":
                try:
                    if float(re.sub(r"[a-z%]+$", "", sw)) < short / 48:
                        out.append(("WARN", f"hairline stroke {sw} (< 1/48 of the box): vanishes at 16 px"))
                        break
                except ValueError:
                    pass
        for e in root.iter():
            if local(e.tag) == "rect":
                try:
                    w = float(e.get("width", "0").rstrip("%")) if not e.get("width", "").endswith("%") else 1e9
                    h = float(e.get("height", "0").rstrip("%")) if not e.get("height", "").endswith("%") else 1e9
                except ValueError:
                    continue
                if w >= vw * 0.98 and h >= vh * 0.98 and not e.get("rx"):
                    out.append(("WARN", "full-canvas background rect: logo should sit on transparency "
                                        "(make the tile a separate app-icon file)"))
                    break

    d_total = sum(len(e.get("d", "")) for e in root.iter() if local(e.tag) == "path")
    nodes = len(re.findall(r"[MLHVCSQTAZmlhvcsqtaz]", "".join(e.get("d", "") for e in root.iter())))
    if nodes > 400:
        out.append(("WARN", f"{nodes} path commands: likely too detailed to read small or to remember"))
    if d_total == 0 and not any(t in tags for t in ("circle", "rect", "ellipse", "polygon", "path", "text")):
        out.append(("FAIL", "no drawable shapes"))
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("svgs", nargs="+")
    ap.add_argument("--final", action="store_true")
    a = ap.parse_args()
    worst = 0
    for s in a.svgs:
        res = check(s, a.final)
        if not res:
            print(f"PASS  {s}")
            continue
        for level, msg in res:
            print(f"{level}  {Path(s).name}: {msg}")
            worst = max(worst, 2 if level == "FAIL" else 1)
    sys.exit(1 if worst == 2 else 0)


if __name__ == "__main__":
    main()
