#!/usr/bin/env python3
"""Check domain registration at the registries themselves (RDAP), not a registrar's search page.

RDAP answers 404 = not registered (free to buy), 200 = registered (taken). No API keys, no captchas.
Registrar "premium" pricing isn't visible here: a free domain can still cost more than normal.

Usage:
  python3 check_domains.py kinamore yoursly                 # .com .app + getX.com tryX.com
  python3 check_domains.py kinamore --tlds com,app,io,co
  python3 check_domains.py -f names.txt --no-prefixes

If this machine can't reach the registries (sandbox/firewall: every result shows "error"),
use the browser fallback in references/checks.md.
"""
import argparse
import json
import sys
import time
import urllib.error
import urllib.request
from concurrent.futures import ThreadPoolExecutor

DIRECT = {
    "com": "https://rdap.verisign.com/com/v1/domain/{d}",
    "net": "https://rdap.verisign.com/net/v1/domain/{d}",
    "app": "https://pubapi.registry.google/rdap/domain/{d}",
    "dev": "https://pubapi.registry.google/rdap/domain/{d}",
    "page": "https://pubapi.registry.google/rdap/domain/{d}",
}
FALLBACK = "https://rdap.org/domain/{d}"  # redirects to the right registry for any TLD


def lookup(domain: str) -> str:
    tld = domain.rsplit(".", 1)[-1]
    url = DIRECT.get(tld, FALLBACK).format(d=domain)
    for attempt in range(4):
        try:
            req = urllib.request.Request(url, headers={"Accept": "application/rdap+json", "User-Agent": "brand-namer/1"})
            with urllib.request.urlopen(req, timeout=15) as r:
                body = json.loads(r.read() or b"{}")
                exp = next((e["eventDate"][:10] for e in body.get("events", []) if e.get("eventAction") == "expiration"), "")
                return f"taken{(' (expires ' + exp + ')') if exp else ''}"
        except urllib.error.HTTPError as e:
            if e.code == 404:
                return "FREE"
            if e.code == 429:
                time.sleep(2 * (attempt + 1))
                continue
            return f"error {e.code}"
        except Exception as e:  # network blocked, timeout
            if attempt == 3:
                return f"error ({type(e).__name__})"
            time.sleep(1)
    return "error (rate limited)"


def main():
    p = argparse.ArgumentParser()
    p.add_argument("names", nargs="*")
    p.add_argument("-f", "--file")
    p.add_argument("--tlds", default="com,app")
    p.add_argument("--prefixes", default="get,try", help="checked on .com only")
    p.add_argument("--no-prefixes", action="store_true")
    a = p.parse_args()
    names = list(a.names)
    if a.file:
        names += [l.strip() for l in open(a.file) if l.strip() and not l.startswith("#")]
    if not names:
        p.error("give names or -f file")
    tlds = [t.strip(". ") for t in a.tlds.split(",") if t.strip()]
    prefixes = [] if a.no_prefixes else [x for x in a.prefixes.split(",") if x]

    jobs = []
    for n in dict.fromkeys(x.lower() for x in names):
        jobs += [(n, f"{n}.{t}") for t in tlds]
        jobs += [(n, f"{px}{n}.com") for px in prefixes]
    with ThreadPoolExecutor(max_workers=4) as ex:
        results = list(ex.map(lambda j: (j[0], j[1], lookup(j[1])), jobs))

    by_name = {}
    for n, d, r in results:
        by_name.setdefault(n, []).append((d, r))
    errors = 0
    for n, rows in by_name.items():
        core = [r for d, r in rows if d.split(".")[0] == n]
        tag = "★ ALL CORE FREE" if core and all(r == "FREE" for r in core) else ""
        print(f"\n{n} {tag}")
        for d, r in rows:
            errors += r.startswith("error")
            print(f"  {d:<28} {r}")
    if errors == len(results):
        print("\n! Every lookup failed: this machine can't reach the registries. Use the browser fallback "
              "in references/checks.md.", file=sys.stderr)


if __name__ == "__main__":
    main()
