"""
Transcribe any video or audio link to English text.

Works for anything yt-dlp can read: YouTube, Instagram, X/Twitter, Facebook, TikTok, Vimeo,
podcasts, direct media files (~1,800 sites). Always outputs English: Hindi, Hinglish or any
other language is translated by Whisper itself.

  1. Captions first. If the video already has English captions (common on YouTube), they are
     used as-is: seconds instead of minutes, and no model run at all.
  2. Otherwise the audio is downloaded and run through faster-whisper with task="translate".

Gentle on the machine by design: the process drops itself to below-normal priority and uses
half the CPU cores, so the rest of the computer stays usable while it runs.

Usage:
  python transcribe.py <url> [--model small] [--cookies-browser chrome|edge|firefox] [--out DIR]

Prints the path of the transcript file on the last line: "TRANSCRIPT: <path>".
"""

import argparse
import glob
import os
import re
import shutil
import subprocess
import sys
import tempfile
from datetime import datetime
from pathlib import Path

DEFAULT_OUT = Path.home() / "Transcripts"
# Windows without Developer Mode cannot symlink the model cache; it still works, just noisily.
os.environ.setdefault("HF_HUB_DISABLE_SYMLINKS_WARNING", "1")
FFMPEG_DIR: str | None = None  # set in main() by find_tools()


def be_gentle() -> int:
    """Below-normal priority, half the cores. Returns the thread count to give Whisper."""
    try:
        if os.name == "nt":
            import ctypes

            BELOW_NORMAL = 0x00004000
            ctypes.windll.kernel32.SetPriorityClass(ctypes.windll.kernel32.GetCurrentProcess(), BELOW_NORMAL)
        else:
            os.nice(10)
    except Exception:
        pass
    return max(1, (os.cpu_count() or 2) // 2)


def find_tools() -> str | None:
    """
    ffmpeg (and deno, which yt-dlp needs for YouTube) wherever they are, even when this process
    was started before they were installed and so never saw them on PATH. Returns ffmpeg's folder.
    """
    local = os.environ.get("LOCALAPPDATA", "")
    ffmpeg = shutil.which("ffmpeg")
    if not ffmpeg and local:
        found = glob.glob(os.path.join(local, "Microsoft", "WinGet", "Packages", "*FFmpeg*", "**", "bin", "ffmpeg.exe"), recursive=True)
        ffmpeg = found[0] if found else None
    if not shutil.which("deno") and local:
        found = glob.glob(os.path.join(local, "Microsoft", "WinGet", "Packages", "*Deno*", "**", "deno.exe"), recursive=True)
        if found:
            os.environ["PATH"] = os.path.dirname(found[0]) + os.pathsep + os.environ.get("PATH", "")
    if ffmpeg:
        os.environ["PATH"] = os.path.dirname(ffmpeg) + os.pathsep + os.environ.get("PATH", "")
    return os.path.dirname(ffmpeg) if ffmpeg else None


def slug(text: str) -> str:
    return re.sub(r"[^A-Za-z0-9]+", "-", text).strip("-")[:60] or "transcript"


def ydl_opts(workdir: str, cookies_browser: str | None) -> dict:
    opts = {
        "quiet": True,
        "no_warnings": True,
        "noprogress": True,
        "outtmpl": os.path.join(workdir, "media.%(ext)s"),
        "noplaylist": True,
    }
    if cookies_browser:
        opts["cookiesfrombrowser"] = (cookies_browser,)
    if FFMPEG_DIR:
        opts["ffmpeg_location"] = FFMPEG_DIR
    return opts


def captions(url: str, workdir: str, cookies_browser: str | None):
    """English captions if the site has them. Returns (title, lines) or (title, None)."""
    import yt_dlp

    opts = ydl_opts(workdir, cookies_browser) | {
        "skip_download": True,
        "writesubtitles": True,
        "writeautomaticsub": True,
        "subtitleslangs": ["en", "en-US", "en-GB", "en-IN"],
        "subtitlesformat": "vtt",
    }
    with yt_dlp.YoutubeDL(opts) as ydl:
        info = ydl.extract_info(url, download=True)
    title = (info or {}).get("title") or "video"
    files = glob.glob(os.path.join(workdir, "*.vtt"))
    if not files:
        return title, None
    lines, last = [], None
    for block in Path(files[0]).read_text(encoding="utf-8", errors="ignore").split("\n\n"):
        m = re.search(r"(\d+):(\d+):(\d+)\.\d+ -->", block) or re.search(r"(\d+):(\d+)\.\d+ -->", block)
        if not m:
            continue
        parts = [int(x) for x in m.groups()]
        secs = parts[0] * 3600 + parts[1] * 60 + parts[2] if len(parts) == 3 else parts[0] * 60 + parts[1]
        text = " ".join(l for l in block.splitlines() if "-->" not in l and l.strip() and not l.startswith(("WEBVTT", "Kind:", "Language:")))
        text = re.sub(r"<[^>]+>", "", text).strip()
        # Auto-captions repeat each line as it scrolls; keep only what is new.
        if text and text != last:
            lines.append((secs, text))
            last = text
    return title, lines or None


def download_audio(url: str, workdir: str, cookies_browser: str | None):
    import yt_dlp

    opts = ydl_opts(workdir, cookies_browser) | {
        "format": "bestaudio/best",
        "postprocessors": [{"key": "FFmpegExtractAudio", "preferredcodec": "mp3", "preferredquality": "64"}],
    }
    with yt_dlp.YoutubeDL(opts) as ydl:
        info = ydl.extract_info(url, download=True)
    audio = glob.glob(os.path.join(workdir, "media.mp3")) or glob.glob(os.path.join(workdir, "media.*"))
    if not audio:
        raise RuntimeError("The audio could not be downloaded from that link.")
    info = info or {}
    return info.get("title") or "video", audio[0], (info.get("description") or "").strip()


def frames_sheet(url: str, workdir: str, cookies_browser: str | None, out_png: Path) -> Path | None:
    """
    For a video with no speech (music-only reels, screen recordings): a 5x2 contact sheet of evenly
    spaced frames, so Claude can look at what is shown. None if the video can't be fetched.
    """
    import yt_dlp

    opts = ydl_opts(workdir, cookies_browser) | {
        "format": "worstvideo[height>=360]/best[height>=360]/worst",
        "outtmpl": os.path.join(workdir, "frames.%(ext)s"),
    }
    try:
        with yt_dlp.YoutubeDL(opts) as ydl:
            ydl.extract_info(url, download=True)
        video = glob.glob(os.path.join(workdir, "frames.*"))
        if not video:
            return None
        probe = subprocess.run(
            ["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", video[0]],
            capture_output=True, text=True, check=True,
        )
        every = max(float(probe.stdout.strip() or 10) / 10, 0.2)
        subprocess.run(
            ["ffmpeg", "-v", "error", "-y", "-i", video[0], "-vf", f"fps=1/{every:.3f},scale=360:-1,tile=5x2",
             "-frames:v", "1", str(out_png)],
            check=True,
        )
        return out_png if out_png.exists() else None
    except Exception as e:
        print(f"(could not make a frame sheet: {str(e).splitlines()[0][:120]})", file=sys.stderr)
        return None


def whisper_english(audio: str, model_size: str, threads: int):
    from faster_whisper import WhisperModel

    model = WhisperModel(model_size, device="cpu", compute_type="int8", cpu_threads=threads)
    segments, info = model.transcribe(audio, task="translate", vad_filter=True)
    return info.language, [(int(s.start), s.text.strip()) for s in segments if s.text.strip()]


def stamp(secs: int) -> str:
    h, rem = divmod(secs, 3600)
    m, s = divmod(rem, 60)
    return f"{h}:{m:02d}:{s:02d}" if h else f"{m:02d}:{s:02d}"


def browser_cookies(browser: str | None):
    """Load the named browser's cookies so logged-in pages (e.g. X) can be fetched. None on failure."""
    if not browser:
        return None
    try:
        import browser_cookie3  # optional

        return getattr(browser_cookie3, browser)()
    except Exception:
        return None


def fetch_text(url: str, cookies_browser: str | None):
    """
    Fallback when a link has no video/audio: fetch the page and pull its readable text.
    Returns (title, text) or raises. Good for articles, blog posts and open social posts.
    X/Twitter and other login-walled sites usually need --cookies-browser to return anything.
    """
    import requests
    from bs4 import BeautifulSoup

    headers = {
        # A real browser UA; many sites return an empty shell to the default python UA.
        "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
        "(KHTML, like Gecko) Chrome/130.0 Safari/537.36",
        "Accept-Language": "en-US,en;q=0.9",
    }
    r = requests.get(url, headers=headers, cookies=browser_cookies(cookies_browser), timeout=30)
    r.raise_for_status()
    soup = BeautifulSoup(r.text, "html.parser")

    title = (soup.title.string.strip() if soup.title and soup.title.string else "") or "page"
    # Prefer the social/article summary when the body is JS-rendered (common on X).
    meta = soup.find("meta", attrs={"property": "og:description"}) or soup.find("meta", attrs={"name": "description"})
    meta_text = (meta.get("content") or "").strip() if meta else ""

    for tag in soup(["script", "style", "noscript", "nav", "header", "footer", "aside", "form", "svg"]):
        tag.decompose()
    main = soup.find("article") or soup.find("main") or soup.body or soup
    body_text = re.sub(r"\n{3,}", "\n\n", main.get_text("\n", strip=True))

    # Keep whichever gives us real content. On JS-only pages the body is thin, so the meta wins.
    text = body_text if len(body_text) > len(meta_text) else meta_text
    if not text or len(text) < 20:
        text = meta_text or body_text
    if not text.strip():
        raise RuntimeError("the page has no readable text")
    return title, text.strip()


def main() -> int:
    ap = argparse.ArgumentParser(description="Transcribe a video or audio link to English.")
    ap.add_argument("url")
    ap.add_argument("--model", default="small", help="tiny | base | small | medium | large-v3 (bigger = better Hindi, slower)")
    ap.add_argument("--cookies-browser", default=None, help="Use this browser's sign-in for private posts: chrome, edge, firefox")
    ap.add_argument("--no-captions", action="store_true", help="Skip existing captions and always run speech-to-text")
    ap.add_argument("--text-only", action="store_true", help="Skip audio/video; just fetch the page's text (articles, posts)")
    ap.add_argument("--out", default=str(DEFAULT_OUT))
    a = ap.parse_args()

    global FFMPEG_DIR
    threads = be_gentle()
    FFMPEG_DIR = find_tools()
    if not FFMPEG_DIR:
        print("FAILED: ffmpeg is not installed. Install it with: winget install Gyan.FFmpeg", file=sys.stderr)
        return 1
    workdir = tempfile.mkdtemp(prefix="transcribe-")
    try:
        title, lines, source, language = "video", None, "", ""
        text_body = None  # set only when we fall back to fetching page text
        media_err = None  # why the media download failed, if it did
        no_speech = False  # media downloaded, but Whisper heard nothing
        caption = ""  # the post's own text, from the site
        if not a.no_captions:
            try:
                title, lines = captions(a.url, workdir, a.cookies_browser)
                source = "captions (English)"
            except Exception as e:  # Captions are a shortcut; any failure falls through to Whisper.
                print(f"(no usable captions: {str(e).splitlines()[0][:120]})", file=sys.stderr)
        if not lines and not a.text_only:
            try:
                print("Downloading audio…", file=sys.stderr)
                title, audio, caption = download_audio(a.url, workdir, a.cookies_browser)
            except Exception as e:  # No video/audio (e.g. a text post) → fall back to reading the page text.
                media_err = str(e).splitlines()[0][:200]
                print(f"(no video/audio: {media_err[:120]}) — reading page text instead…", file=sys.stderr)
            else:
                print(f"Transcribing to English with Whisper '{a.model}' on {threads} threads (low priority)…", file=sys.stderr)
                language, lines = whisper_english(audio, a.model, threads)
                source = f"speech-to-text, Whisper {a.model}, spoken language: {language}, translated to English"
                no_speech = not lines
        if not lines and not no_speech:
            # Text fallback, only when there was no media at all: an article, blog post or text-only post.
            try:
                title, text_body = fetch_text(a.url, a.cookies_browser)
            except Exception as e:
                why = f"no video or audio could be downloaded ({media_err})" if media_err else "no video or audio here"
                raise RuntimeError(f"{why}, and {str(e).splitlines()[0][:120]}") from None
            source = "page text (no audio/video on this link)"

        out_dir = Path(a.out)
        out_dir.mkdir(parents=True, exist_ok=True)
        path = out_dir / f"{datetime.now():%Y-%m-%d_%H%M}_{slug(title)}.txt"
        body = [f"Title: {title}", f"Link: {a.url}", f"Source: {source}", ""]
        sheet = None
        if no_speech:
            print("No speech in this video (music or silence) — making a frame sheet to look at instead…", file=sys.stderr)
            sheet = frames_sheet(a.url, workdir, a.cookies_browser, path.with_name(path.stem + "_frames.png"))
            body[2] = "Source: no speech in this video (music or silence); what it shows is in the frame sheet"
            body.append(f"Post caption:\n{caption}" if caption else "Post caption: (none)")
            if sheet:
                body.append(f"\nFrame sheet (10 evenly spaced frames): {sheet}")
        elif text_body is not None:
            body.append(text_body)
        else:
            if caption:
                body += [f"Post caption:\n{caption}", "", "Transcript:"]
            body += [f"[{stamp(t)}] {text}" for t, text in lines]
        path.write_text("\n".join(body) + "\n", encoding="utf-8")
        if sheet:
            print(f"FRAMES: {sheet}")
        print(f"TRANSCRIPT: {path}")
        return 0
    except Exception as e:
        msg = str(e).splitlines()[0][:300]
        hint = ""
        # Network blocks first: a proxy/firewall 403 also contains "403", but cookies won't fix it.
        if re.search(r"proxy|tunnel connection failed|max retries exceeded|connectionerror|"
                     r"name or service not known|getaddrinfo|nodename nor servname|timed out|"
                     r"network is unreachable|connection refused", msg, re.I):
            host = re.search(r"host='([^']+)'", msg) or re.search(r"https?://([^/\s]+)", a.url)
            where = host.group(1) if host else "that site"
            hint = (f"  This machine can't reach {where} (network or firewall block, not a login problem). "
                    "Run it on a computer with normal internet access; cookies won't help.")
        elif re.search(r"log ?in|private|cookies|sign in|rate.?limit|402|403", msg, re.I):
            hint = "  This link needs a signed-in account: rerun with --cookies-browser chrome (or edge/firefox). Chrome must be closed for that on Windows."
        print(f"FAILED: {msg}{hint}", file=sys.stderr)
        return 1
    finally:
        shutil.rmtree(workdir, ignore_errors=True)


if __name__ == "__main__":
    sys.exit(main())
