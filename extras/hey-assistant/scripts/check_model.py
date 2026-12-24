"""Checks a Vosk model hears each wake phrase (and ignores other speech) in grammar mode.

Usage: python check_model.py MODEL_DIR WAV_DIR
WAV_DIR holds 16 kHz mono WAVs named after what they say, e.g. "hey claude.wav".
Exit code 0 only if every wake-phrase WAV is heard as that phrase and no other WAV is.
"""
import json
import os
import sys
import wave

from vosk import KaldiRecognizer, Model, SetLogLevel

PHRASES = ["hey claude", "okay claude", "hey cloud", "okay cloud", "hey clod", "okay clod",
           "hey gemini", "okay gemini", "hey jarvis", "okay jarvis"]
CLAUDE_ALIASES = {"hey cloud": "hey claude", "okay cloud": "okay claude", "hey clod": "hey claude", "okay clod": "okay claude"}


def grammar() -> str:
    # Keep in step with Phrases.kt: phrases, then decoys, then [unk].
    src = open(os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "java",
                            "com", "sangamind", "heyassistant", "Phrases.kt"), encoding="utf-8").read()
    decoys = src.split("val DECOYS = listOf(")[1].split(")")[0]
    words = [w.strip().strip('"') for w in decoys.replace("\n", " ").split(",") if w.strip()]
    return json.dumps(PHRASES + words + ["[unk]"])


def heard(model: Model, path: str) -> str:
    rec = KaldiRecognizer(model, 16000, grammar())
    rec.SetWords(True)
    with wave.open(path, "rb") as w:
        while True:
            data = w.readframes(4000)
            if not data:
                break
            rec.AcceptWaveform(data)
    return json.loads(rec.FinalResult()).get("text", "").strip()


def main() -> int:
    SetLogLevel(-1)
    model = Model(sys.argv[1])
    ok = True
    for name in sorted(os.listdir(sys.argv[2])):
        said = name[:-4]
        got = heard(model, os.path.join(sys.argv[2], name))
        got_as = CLAUDE_ALIASES.get(got, got)
        good = (got_as == said) if said in PHRASES else (got not in PHRASES)
        ok &= good
        print(f"{'OK  ' if good else 'FAIL'} said '{said}' -> heard '{got}'")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
