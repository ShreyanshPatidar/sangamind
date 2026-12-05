#!/usr/bin/env python3
"""Mass-produce combination names from two root lists, then screen them.

Techniques (each output is tagged):
  compound   A+B whole                     kin + amore    -> kinamore
  overlap    A and B share letters, merge  amor + orbit   -> amorbit   (the shared "or" once)
  clip       A cut to its first syllable+B luce + kin     -> lukin
  elide      A ends in a vowel, drop it    casa + amore   -> casamore

Usage:
  python3 combine.py --a kin,dil,luce,casa --b amore,amor,luce,nido,cara
  python3 combine.py --a kin --b amore,cara --screen --avoid kynlo     # screen in one go
Prints names 5-10 letters long, deduped. Pipe to screen_names.py or use --screen.
"""
import argparse
import re
import subprocess
import sys
from pathlib import Path

V = "aeiou"


def first_syllable(w):
    m = re.match(r"[^aeiou]*[aeiou]+[^aeiou]?", w)
    return m.group(0) if m and len(m.group(0)) < len(w) else w


def combos(a, b):
    out = {}
    if a == b:
        return out
    out[a + b] = "compound"
    for k in range(min(len(a), len(b)) - 1, 0, -1):          # longest shared edge first
        if a.endswith(b[:k]) and k >= 1 and len(a) > k and len(b) > k:
            out.setdefault(a + b[k:], "overlap")
            break
    if a[-1] in V and b[0] in V:
        out.setdefault(a[:-1] + b, "elide")
    c = first_syllable(a)
    if c != a:
        out.setdefault(c + b, "clip")
    return out


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--a", required=True, help="comma list: first-part roots")
    p.add_argument("--b", required=True, help="comma list: second-part roots")
    p.add_argument("--both-ways", action="store_true", help="also try B+A")
    p.add_argument("--min", type=int, default=5)
    p.add_argument("--max", type=int, default=10)
    p.add_argument("--screen", action="store_true", help="run screen_names.py on the result")
    p.add_argument("--avoid", default="")
    x = p.parse_args()
    A = [s.strip().lower() for s in x.a.split(",") if s.strip()]
    B = [s.strip().lower() for s in x.b.split(",") if s.strip()]
    pairs = [(a, b) for a in A for b in B] + ([(b, a) for a in A for b in B] if x.both_ways else [])
    names = {}
    for a, b in pairs:
        for n, how in combos(a, b).items():
            if x.min <= len(n) <= x.max and not re.search(r"(.)\1\1", n):
                names.setdefault(n, f"{how}: {a}+{b}")
    if not x.screen:
        for n, how in sorted(names.items()):
            print(f"{n:<12} {how}")
        return
    cmd = [sys.executable, str(Path(__file__).with_name("screen_names.py")), *names]
    if x.avoid:
        cmd += ["--avoid", x.avoid]
    res = subprocess.run(cmd, capture_output=True, text=True)
    for line in res.stdout.splitlines():
        name = line.split()[1] if len(line.split()) > 1 else ""
        print(f"{line}   [{names.get(name, '')}]")
    sys.stderr.write(res.stderr)


if __name__ == "__main__":
    main()
