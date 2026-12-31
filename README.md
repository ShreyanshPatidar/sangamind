# Sangamind

**A Claude plugin marketplace — 21 skills and a Claude Code mod, in one install.**

*Sangamind = Sangam ("confluence") + mind.* A curated set of skills for Claude across chat (web,
desktop, mobile), Cowork and Claude Code, plus **SwitchMod**, a Claude Code mod where every feature
is a switch.

---

## What's inside

Two plugins:

### `sangamind` — the skills
Works wherever Claude runs. A few highlights:

| Skill | Does |
|---|---|
| **ui-design** | One design workflow: placement → direction → build → audit → look. Anti-generic taste rules, a 74-system design library with a token mixer, accessibility + Web Interface Guidelines checks, and a "premium = evidence of thought" pass. |
| **transcribe** | Turn any link into English text — videos/audio (YouTube, Instagram, X, TikTok, podcasts) are transcribed; articles and text posts have their page text fetched. Then it sums up the content and gets on with the work in it. |
| **debug** | Find the root cause before fixing — bound the problem, get evidence, don't guess. |
| **advisor** | Blunt-advisor mode: challenge assumptions, tag claims Certain/Likely/Guessing, disagree with a reason. |
| **verify** | Run the check before claiming "done" — evidence before assertions. |
| **review-intake** | Handle review feedback with rigor, not performative agreement. |
| **risk-review** | Review a change by how much it can hurt: a per-repo risk list, a fresh second reviewer only for money, auth, data and secrets, and a slips log that grows the list from what broke after shipping. |
| **skill-writer** | Write, structure and fix Claude skills. |
| **ship-audit** | One pre-launch audit, four areas — legal/privacy, accessibility (WCAG 2.2 AA), security & shipping readiness (RLS, secrets, tested restore, money-as-integers), and consumer store/marketing basics. Picks the areas that fit what's shipping. |
| **brand-namer** | Name a product or brand and prove it's free: combination and wordplay names from any language (never a plain word or a typo-word), a screener for real words and sound-alikes, .com/.app checks at the registries, then app stores, famous owners, bad meanings and trademarks. |
| **brand-logo** | Design a logo that holds up: six concepts across different mark types, drawn as SVG and tested at real sizes before you see them, then a full kit (colours, lockups, favicon, app icons). |
| **indas-ui-helper** | Build and debug screens with the indas-ui library: setup, components, theming, dashboards and the DataGrid. |
| **motion-design** | Short designed videos (logo stings, reels, demos): the look is approved on stills before anything moves, and a script measures the finished file. Remotion, local. |
| **explainer-video** | Turn a script into a narrated, animated explainer (Remotion, local). |

Plus a **creator toolkit**. Cross-platform (YouTube, Reels, Shorts, TikTok): `creator-script`
(scored hooks + script), `creator-cut` (tighten a take + carve Shorts), `creator-package`
(title + thumbnail), `creator-viral` (find the winning formula), `creator-comment` (reply in your
voice). YouTube-specific: `yt-publish` (description/tags/chapters + a channel audit) and
`yt-strategy` (2026 playbook + upload planning + Studio retention diagnostics).

### `switchmod` — the Claude Code mod
Claude Code only. One mod, every feature a toggle: usage meter, output viewer, work log, hide secrets,
guards against repeated failures / risky commands / edit collisions / overlapping test runs, an
other-chats line, and a dev-server watch.

### Optional extra: Sangavox (Android)
Not a plugin, nothing loads into Claude. An Android app: say "Hey Claude", "Hey Gemini" or "Hey Jarvis"
(your pick of the two) and that app opens in voice mode, screen off included. Offline wake word.
APK on the **hey-assistant** release; details in [`extras/hey-assistant`](extras/hey-assistant/README.md).

---

## Install

It's a Claude plugin marketplace. Add it, then install the plugins you want:

```
/plugin marketplace add ShreyanshPatidar/sangamind
/plugin install sangamind@sangamind
/plugin install switchmod@sangamind
```

Some skills need tools on the machine:
- **transcribe** — Claude Code on a computer with Python, `yt-dlp`, `faster-whisper` and `ffmpeg`.
- **motion-design / explainer-video** — Remotion and related local tooling.

Skills without extra tooling work in Claude chat (web, desktop, mobile) and Cowork too.

---

## Layout

```
sangamind/      the skills plugin (skills/<name>/SKILL.md each)
switchmod/      the Claude Code mod
hookify/        hookify rule files
extras/         optional extras, not part of any plugin (hey-assistant: Android wake-word app)
docs/           notes, including LEARNINGS.md (log for future skill upgrades)
.claude-plugin/ marketplace manifest
```

## License & use

Free to use, change and share for **noncommercial** purposes, under the
[PolyForm Noncommercial License 1.0.0](LICENSE.md). For commercial use, ask Shreyansh Patidar first.

Third-party material keeps its own license, which this one does not replace. Individual skills under
`references/` and `library/` carry their upstream licenses (see each skill's `licenses/` or `Sources` section) — e.g. ui-design bundles material from
Anthropic's frontend-design skill (Apache-2.0), the taste-skill (MIT), and VoltAgent's design library
(MIT); debug, verify and review-intake are adapted from the superpowers plugin
([MIT](sangamind/licenses/superpowers-MIT.txt)). Keep those notices when reusing.

---

*Maintained by Shreyansh Patidar. Contributions and issues welcome.*
