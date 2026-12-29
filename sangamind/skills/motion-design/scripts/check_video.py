#!/usr/bin/env python3
"""Measure a rendered motion piece and draw its frame sheet. Needs ffmpeg and ffprobe.

    python check_video.py out/final.mp4 --shape 16:9 --seconds 30 --hold 26-30

Prints PASS or FAIL per check and writes <video>-sheet.png beside the video. Exit code 1 if anything
fails, 2 if the file can't be read. Passing means nothing is measurably wrong: still look at the sheet.
"""
import argparse
import json
import math
import re
import subprocess
import sys
from fractions import Fraction
from pathlib import Path

sys.stdout.reconfigure(encoding="utf-8")

FLAT_SPREAD = 6    # luma levels between a frame's darkest and brightest parts; under this it is one colour
FLASH_JUMP = 40    # luma levels the whole frame must jump, and come back from, to count as a flash
FLASH_FRAMES = 3
MIN_HOLD = 1.0     # seconds of stillness allowed without declaring a --hold
SHEET_COLUMNS, SHEET_MAX = 6, 60


def run(*args):
    try:
        r = subprocess.run(args, capture_output=True, text=True, encoding="utf-8", errors="replace")
    except FileNotFoundError:
        sys.exit(f"{args[0]} not found: install ffmpeg first")
    return r.returncode, r.stdout, r.stderr


def span(text):
    m = re.fullmatch(r"(\d+(?:\.\d+)?)-(\d+(?:\.\d+)?)", text)
    if not m or float(m[1]) >= float(m[2]):
        raise argparse.ArgumentTypeError(f"'{text}' should be start-end in seconds, like 26-30")
    return float(m[1]), float(m[2])


def shape(text):
    m = re.fullmatch(r"(\d+):(\d+)", text)
    if not m or not int(m[1]) or not int(m[2]):
        raise argparse.ArgumentTypeError(f"'{text}' should look like 16:9")
    return int(m[1]) / int(m[2])


def inside(start, end, spans, slack=0.15):
    return any(a - slack <= start and end <= b + slack for a, b in spans)


def at(times):
    shown = ", ".join(f"{t:.2f}s" for t in times[:6])
    return shown + (f" and {len(times) - 6} more" if len(times) > 6 else "")


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("video", type=Path)
    p.add_argument("--shape", type=shape, default="16:9")
    p.add_argument("--seconds", type=float, help="length asked for in the brief")
    p.add_argument("--fps", type=float, default=30)
    p.add_argument("--hold", type=span, action="append", default=[], help="planned still stretch, e.g. 26-30")
    p.add_argument("--blank", type=span, action="append", default=[], help="planned empty stretch")
    p.add_argument("--silent", action="store_true", help="the piece has no sound on purpose")
    p.add_argument("--draft", action="store_true", help="rough cut: 720p is enough")
    p.add_argument("--lufs", type=float, default=-14)
    a = p.parse_args()

    if not a.video.is_file():
        print(f"no such file: {a.video}")
        sys.exit(2)
    code, out, err = run("ffprobe", "-v", "error", "-show_streams", "-show_format", "-of", "json", str(a.video))
    info = json.loads(out or "{}")
    video = next((s for s in info.get("streams", []) if s["codec_type"] == "video"), None)
    audio = next((s for s in info.get("streams", []) if s["codec_type"] == "audio"), None)
    if code or not video:
        print(f"can't read a video in {a.video}: {err.strip()[:200]}")
        sys.exit(2)

    results = []
    def add(name, ok, note):
        results.append((name, bool(ok), note))

    w, h = int(video["width"]), int(video["height"])
    seconds = float(info["format"]["duration"])

    wrong = []
    if video["codec_name"] != "h264":
        wrong.append(f"video is {video['codec_name']}, not h264")
    if video.get("pix_fmt") != "yuv420p":
        wrong.append(f"pixel format is {video.get('pix_fmt')}, not yuv420p")
    if video.get("color_range") == "pc":
        wrong.append("full colour range, convert to tv")
    if audio and audio["codec_name"] != "aac":
        wrong.append(f"audio is {audio['codec_name']}, not aac")
    add("format", not wrong, "; ".join(wrong) or "h264, yuv420p" + (", aac" if audio else ""))

    real, avg = Fraction(video["r_frame_rate"]), Fraction(video["avg_frame_rate"])
    steady = abs(real - avg) < Fraction(1, 100)
    add("frame rate", steady and abs(float(avg) - a.fps) < 0.05,
        f"{float(avg):.2f} fps" + ("" if steady else f", not constant (nominal {float(real):.2f})"))

    need = 720 if a.draft else 1080
    add("shape", abs(w / h - a.shape) < 0.01 and min(w, h) >= need, f"{w}x{h}")

    if a.seconds:
        add("length", abs(seconds - a.seconds) <= a.seconds * 0.05, f"{seconds:.2f}s, asked for {a.seconds:g}s")
    else:
        add("length", True, f"{seconds:.2f}s (give --seconds to check it)")

    # One decode for blank, flash and frozen. 8-bit luma whatever the source.
    _, out, err = run("ffmpeg", "-hide_banner", "-nostats", "-i", str(a.video), "-an", "-vf",
                      "scale=480:-2,format=yuv420p,signalstats,metadata=print:file=-,"
                      f"freezedetect=n=0.0005:d={MIN_HOLD}", "-f", "null", "-")
    times = [float(t) for t in re.findall(r"pts_time:([\d.]+)", out)]
    def stat(key):
        return [float(v) for v in re.findall(rf"signalstats\.{key}=([\d.]+)", out)]
    low, high, mean = stat("YMIN"), stat("YMAX"), stat("YAVG")
    if not times or not len(times) == len(low) == len(high) == len(mean):
        print("ffmpeg could not measure the frames:\n" + err[-600:])
        sys.exit(2)

    blank = [t for t, lo, hi in zip(times, low, high) if hi - lo < FLAT_SPREAD and not inside(t, t, a.blank, 0.02)]
    add("blank", not blank, f"flat frame at {at(blank)}" if blank else "none")

    flash, i = [], 1
    while i < len(mean):
        jump = mean[i] - mean[i - 1]
        back = next((j for j in range(i + 1, min(i + FLASH_FRAMES + 1, len(mean)))
                     if abs(jump) >= FLASH_JUMP and abs(mean[j] - mean[i - 1]) < abs(jump) / 3), None)
        if back:
            flash.append(times[i])
        i = back or i + 1
    add("flash", not flash, f"at {at(flash)}" if flash else "none")

    starts = [float(s) for s in re.findall(r"freeze_start: ?([\d.]+)", err)]
    ends = [float(s) for s in re.findall(r"freeze_end: ?([\d.]+)", err)]
    ends += [seconds] * (len(starts) - len(ends))
    still = [(s, e) for s, e in zip(starts, ends) if not inside(s, e, a.hold)]
    add("frozen", not still, ", ".join(f"{s:.2f}-{e:.2f}s" for s, e in still) +
        " doesn't move: fix it, or declare it with --hold" if still else "none" + (" outside the holds" if a.hold else ""))

    if a.silent:
        add("sound", audio is None, "none, as planned" if not audio else "--silent was given but there is an audio track")
    elif not audio:
        add("sound", False, "no audio track (use --silent if that's the plan)")
    else:
        _, _, err = run("ffmpeg", "-hide_banner", "-nostats", "-i", str(a.video), "-vn", "-af", "ebur128=peak=true",
                        "-f", "null", "-")
        summary = err[err.rfind("Summary:"):]
        def level(pattern):
            m = re.search(pattern, summary)
            return float(m[1]) if m else -math.inf
        lufs, peak = level(r"I:\s+(-?[\d.]+) LUFS"), level(r"Peak:\s+(-?[\d.]+) dBFS")
        add("loudness", abs(lufs - a.lufs) <= 1, f"{lufs:.1f} LUFS, target {a.lufs:g}")
        add("peak", peak <= -1, f"{peak:.1f} dBTP, limit -1")

    step = max(1 / 3 if seconds < 10 else 1, seconds / SHEET_MAX)   # a sting needs more than one frame a second
    rows = math.ceil(math.ceil(seconds / step) / SHEET_COLUMNS)
    sheet = a.video.with_name(a.video.stem + "-sheet.png")
    code, _, err = run("ffmpeg", "-y", "-v", "error", "-i", str(a.video), "-an", "-vf",
                       f"fps={1 / step:.6f},scale=320:-2,tile={SHEET_COLUMNS}x{rows}:padding=6:margin=6:color=gray",
                       "-frames:v", "1", str(sheet))
    add("sheet", not code and sheet.exists(), f"{sheet} (one frame every {step:.2g}s): open it" if not code else err[:200])

    for name, ok, note in results:
        print(f"{'PASS' if ok else 'FAIL'}  {name:<10} {note}")
    sys.exit(0 if all(ok for _, ok, _ in results) else 1)


if __name__ == "__main__":
    main()
