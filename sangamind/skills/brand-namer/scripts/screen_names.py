#!/usr/bin/env python3
"""Screen candidate brand names BEFORE spending time on domains and searches.

Rejects the patterns that keep wasting naming rounds:
  - plain dictionary words (Tether, Twofold): taken everywhere
  - "autocorrect" names: a real word with a letter dropped/swapped (Tethr, Twyne, Withly->with)
  - sound-alikes of common words or of names you list with --avoid (Kinlo ~ Kynlo, Parakin ~ Parkin)
  - hard to spell after hearing it once, too long, hard to say

Usage:
  python3 screen_names.py kinamore tethr parakin yoursly
  python3 screen_names.py -f names.txt --avoid paramore,kynlo,parkin
Exit code 0 always; read the verdict column. Needs: pip install wordfreq (falls back to a tiny list).
"""
import argparse
import re
import sys

LANGS = ["en", "es", "it", "pt", "fr", "de"]  # a plain word in any of these is rejected


# Romanised Hindi/Urdu words people type in English letters (wordfreq's Hindi list is Devanagari).
HINDI_ROMAN = set("""prem pyar pyaar ishq mohabbat dil sneh saath sath sang milan apna apne parivar ghar
dost yaar jaan saathi sathi khushi rishta pyara pyari chahat ulfat dhadkan sapna aangan""".split())


def load_words():
    try:
        from wordfreq import top_n_list
    except ImportError:
        print("! wordfreq not installed (pip install wordfreq): real-word checks are weak", file=sys.stderr)
        return {"en": set("love with kin pair tether twine near close keep hold".split())}, set()
    words = {l: set(top_n_list(l, 40000 if l == "en" else 20000)) for l in LANGS}
    common_en = set(top_n_list("en", 15000))
    return words, common_en


def phonetic(s: str) -> str:
    """Rough sound key: how a name is likely heard, not spelled."""
    s = s.lower()
    for a, b in [("ph", "f"), ("ck", "k"), ("qu", "kw"), ("x", "ks"), ("c", "k"), ("y", "i"),
                 ("ee", "i"), ("ea", "i"), ("oo", "u"), ("ou", "u"), ("z", "s"), ("w", "v"), ("th", "t")]:
        s = s.replace(a, b)
    s = re.sub(r"(.)\1+", r"\1", s)          # double letters sound single
    s = re.sub(r"e$", "", s) if len(s) > 4 else s  # silent final e
    return s


def edits1(w: str):
    letters = "abcdefghijklmnopqrstuvwxyz"
    splits = [(w[:i], w[i:]) for i in range(len(w) + 1)]
    deletes = [a + b[1:] for a, b in splits if b]
    swaps = [a + b[1] + b[0] + b[2:] for a, b in splits if len(b) > 1]
    replaces = [a + c + b[1:] for a, b in splits if b for c in letters]
    inserts = [a + c + b for a, b in splits for c in letters]
    return set(deletes + swaps + replaces + inserts)


def say_score(n: str):
    """Problems saying or spelling it after hearing it once."""
    issues = []
    if len(n) > 9:
        issues.append(f"long ({len(n)} letters)")
    if len(n) < 4:
        issues.append("very short: almost certainly taken")
    if re.search(r"[bcdfghjklmnpqrstvwxz]{4,}", n):
        issues.append("4+ consonants in a row: hard to say")
    if not re.search(r"[aeiouy]", n):
        issues.append("no vowels")
    if re.search(r"(ph|y[^aeiou]|ae|oe|ie$|ey$|q[^u]|x)", n):
        issues.append("spelling not obvious from sound (ph/y/ae/x…)")
    if re.search(r"(\w)\1\1", n):
        issues.append("triple letter")
    return issues


_BIGRAMS = None


def rare_joins(n, words):
    """Letter pairs English (and Spanish/Italian) words almost never use: they read as clumsy."""
    global _BIGRAMS
    if _BIGRAMS is None:
        from collections import Counter
        c = Counter()
        for l in ("en", "es", "it"):
            for w in words.get(l, ()):
                if w.isalpha():
                    c.update(w[i:i + 2] for i in range(len(w) - 1))
        _BIGRAMS = c
    total = sum(_BIGRAMS.values()) or 1
    return [n[i:i + 2] for i in range(len(n) - 1) if _BIGRAMS[n[i:i + 2]] / total < 0.00025]


def screen(name, words, common_en, avoid):
    n = re.sub(r"[^a-z]", "", name.lower())
    rejects, warns = [], []

    hits = [l for l in LANGS if n in words.get(l, ())] + (["hi"] if n in HINDI_ROMAN else [])
    if hits:
        rejects.append(f"already a word/name in {','.join(hits)} (dictionary or a famous brand): taken/generic")

    # Typo-words: one edit from a real word AND said the same way (Twyne~twine, Lyft~lift), or a real
    # word with a vowel dropped (below). One letter off but sounding different is fine (Zillow, Figma).
    near = sorted(w for w in edits1(n) & words.get("en", common_en) if len(w) >= 5 and w != n)
    same_sound = [w for w in near if phonetic(w) == phonetic(n)]
    if same_sound and not hits:
        rejects.append(f"sounds exactly like '{same_sound[0]}' misspelled: reads as a typo/autocorrect")
    elif near and not hits:
        warns.append(f"one letter from '{near[0]}': fine if it sounds distinct, say it aloud")

    # vowel-dropped words: tethr -> tether, flickr -> flicker
    if not hits:
        for i in range(len(n) + 1):
            for v in "aeiou":
                w = n[:i] + v + n[i:]
                if w in words.get("en", common_en) and len(w) >= 5:
                    rejects.append(f"'{w}' with a vowel dropped: reads as a typo")
                    warns[:] = [x for x in warns if not x.startswith("one letter from")]
                    break
            else:
                continue
            break

    # Flickr-style: a word + "r" with the e dropped (stackr, scannr)
    if not hits and len(n) > 4 and n.endswith("r") and n[-2] not in "aeiouy" and n[:-1] in words.get("en", common_en):
        rejects.append(f"'{n[:-1]}' + dropped-e 'r' (Flickr style): reads as a typo, dated")

    key = phonetic(n)
    for a in avoid:
        if phonetic(a) == key or a in edits1(n) or n in edits1(a):
            rejects.append(f"sounds/looks like '{a}' (from --avoid)")
    sound_twins = [w for w in common_en if len(w) >= 4 and phonetic(w) == key and w != n]
    if sound_twins and not hits:
        warns.append(f"sounds like '{sound_twins[0]}'")

    cliche = re.search(r"(ly|ify|io|hub|ster|able|zilla|ster|sy)$", n)
    if cliche:
        warns.append(f"overused startup ending '-{cliche.group(1)}': crowded, check stores hard")

    bad = rare_joins(n, words)
    if bad:
        warns.append(f"clumsy join {', '.join(sorted(set(bad)))}: hard to read/say")
    if re.search(r"(aa|ii|uu|[aeiou]{3})", n):
        warns.append("vowels collide: say it aloud, try eliding one")

    # every real word inside it is fine (kin+amore) but flag ones a reader may misread
    warns += say_score(n)

    verdict = "REJECT" if rejects else ("WARN" if warns else "PASS")
    return verdict, rejects + warns


def main():
    p = argparse.ArgumentParser()
    p.add_argument("names", nargs="*")
    p.add_argument("-f", "--file")
    p.add_argument("--avoid", default="", help="comma list of brands/names it must not resemble")
    a = p.parse_args()
    names = list(a.names)
    if a.file:
        names += [l.strip() for l in open(a.file) if l.strip() and not l.startswith("#")]
    if not names:
        p.error("give names or -f file")
    words, common_en = load_words()
    avoid = [x.strip().lower() for x in a.avoid.split(",") if x.strip()]
    order = {"PASS": 0, "WARN": 1, "REJECT": 2}
    rows = sorted(((screen(n, words, common_en, avoid), n) for n in dict.fromkeys(names)), key=lambda r: order[r[0][0]])
    width = max(len(n) for n in names)
    for (verdict, why), n in rows:
        print(f"{verdict:6}  {n:<{width}}  {'; '.join(why)}")
    for line in spread_check([n for (v, _), n in rows if v != "REJECT"]):
        print(line)


def spread_check(names):
    """A shortlist is one idea repeated when its names share endings or all end in the same vowel.
    (Dec 2026: Suryora/Hadora/Rangora and Sonabagh/Suryavan/Kiranvan were each rejected as one name.)"""
    out, keep = [], [re.sub(r"[^a-z]", "", n.lower()) for n in names]
    if len(keep) < 3:
        return out
    for k in (3, 2):
        groups = {}
        for orig, n in zip(names, keep):
            groups.setdefault(n[-k:], []).append(orig)
        limit = 1 if k == 3 else 2
        for end, group in sorted(groups.items()):
            if len(group) > limit:
                out.append(f"ENDINGS -{end}: {', '.join(group)} - keep at most {limit} with this ending")
    vowel = {}
    for orig, n in zip(names, keep):
        if n[-1] in "aeiou":
            vowel.setdefault(n[-1], []).append(orig)
    for v, group in vowel.items():
        if len(group) > len(keep) / 2:
            out.append(f"MIX: {len(group)} of {len(keep)} end in '{v}' - the list sounds like one language; add coined, English and short names")
    return out


if __name__ == "__main__":
    main()
