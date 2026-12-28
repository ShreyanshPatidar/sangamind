#!/usr/bin/env node
// visual_check.mjs — look at a page before calling visual work done.
//
//   node visual_check.mjs <url | file.html> [--out <folder>] [--wait <ms>] [--only desktop|mobile]
//
// Opens the page at desktop (1440x900) and phone (390x844) width in headless Chromium, saves a full-page
// screenshot of each, and flags what eyes miss on a quick glance:
//   CUT       text clipped by its box (overflow hidden / ellipsis) or running past the right edge
//   SCROLL-X  the page is wider than the screen (sideways scrolling on a phone)
//   OVERLAP   two pieces of text drawn on top of each other
//   CONTRAST  text too faint on its background (WCAG: 4.5:1, or 3:1 for large text)
//   TINY      text under 12px
// Flags are found from the rendered page, so a clean run means "nothing obvious", not "looks good":
// open the screenshots and look at them. Exit code 1 when anything is flagged.
// Needs Playwright: `npm i -D playwright && npx playwright install chromium` (or run with npx).
import { mkdirSync } from "node:fs";
import { createRequire } from "node:module";
import { resolve, join } from "node:path";
import { pathToFileURL } from "node:url";

// Playwright is installed in the project being checked, not beside this script, so look there first.
let chromium;
for (const from of [join(process.cwd(), "package.json"), import.meta.url]) {
  try { ({ chromium } = createRequire(from)("playwright")); break; } catch (e) { if (e.code !== "MODULE_NOT_FOUND") throw e; }
}
if (!chromium) {
  console.error("Playwright not found. In your project folder run: npm i -D playwright && npx playwright install chromium");
  process.exit(2);
}

const args = process.argv.slice(2);
const target = args.find((a) => !a.startsWith("--") && !/^\d+$/.test(a) && !["desktop", "mobile"].includes(a));
if (!target) {
  console.error("usage: node visual_check.mjs <url | file.html> [--out <folder>] [--wait <ms>] [--only desktop|mobile]");
  process.exit(2);
}
const opt = (name, def) => { const i = args.indexOf(`--${name}`); return i >= 0 ? args[i + 1] : def; };
const out = resolve(opt("out", "visual-check"));
const wait = Number(opt("wait", "800"));
const only = opt("only", null);
const url = /^https?:\/\//.test(target) ? target : pathToFileURL(resolve(target)).href;
mkdirSync(out, { recursive: true });

const VIEWPORTS = [
  { name: "desktop", width: 1440, height: 900, mobile: false },
  { name: "mobile", width: 390, height: 844, mobile: true },
].filter((v) => !only || v.name === only);

// Runs inside the page: returns flags found in the rendered DOM.
function inspect() {
  const flags = [];
  const vw = document.documentElement.clientWidth;
  const label = (el) => {
    const t = (el.innerText || el.getAttribute("aria-label") || el.tagName).trim().replace(/\s+/g, " ");
    return `"${t.slice(0, 40)}${t.length > 40 ? "…" : ""}"`;
  };
  const visible = (el) => {
    const s = getComputedStyle(el);
    if (s.visibility === "hidden" || s.display === "none" || Number(s.opacity) === 0) return false;
    const r = el.getBoundingClientRect();
    return r.width > 0 && r.height > 0;
  };
  // elements that hold text themselves (not only through children)
  const texty = [...document.querySelectorAll("body *")].filter((el) =>
    visible(el) && [...el.childNodes].some((n) => n.nodeType === 3 && n.textContent.trim().length > 1));

  const rgba = (c) => { const m = c.match(/rgba?\(([^)]+)\)/); if (!m) return null; const p = m[1].split(/[ ,/]+/).filter(Boolean).map(Number); return { r: p[0], g: p[1], b: p[2], a: p[3] ?? 1 }; };
  const lum = ({ r, g, b }) => { const f = (v) => { v /= 255; return v <= 0.03928 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4; }; return 0.2126 * f(r) + 0.7152 * f(g) + 0.0722 * f(b); };
  const ratio = (a, b) => { const [x, y] = [lum(a), lum(b)].sort((p, q) => q - p); return (x + 0.05) / (y + 0.05); };
  // the solid colour behind an element, or null when an image / gradient is behind it (not judged)
  const background = (el) => {
    let layers = [];
    for (let e = el; e; e = e.parentElement) {
      const s = getComputedStyle(e);
      if (s.backgroundImage && s.backgroundImage !== "none") return null;
      const c = rgba(s.backgroundColor);
      if (c && c.a > 0) { layers.push(c); if (c.a >= 1) break; }
    }
    let base = { r: 255, g: 255, b: 255 };
    for (const c of layers.reverse()) base = { r: c.r * c.a + base.r * (1 - c.a), g: c.g * c.a + base.g * (1 - c.a), b: c.b * c.a + base.b * (1 - c.a) };
    return base;
  };

  if (document.documentElement.scrollWidth > vw + 1)
    flags.push(`SCROLL-X  page is ${document.documentElement.scrollWidth}px wide on a ${vw}px screen`);

  const boxes = [];
  for (const el of texty) {
    const s = getComputedStyle(el);
    const r = el.getBoundingClientRect();
    const size = parseFloat(s.fontSize);
    // clipped text
    const clips = /hidden|clip/.test(s.overflowX + s.overflow) || s.textOverflow === "ellipsis";
    if (clips && el.scrollWidth > el.clientWidth + 1) flags.push(`CUT       ${label(el)} is clipped (${el.scrollWidth}px of text in a ${el.clientWidth}px box)`);
    else if (clips && el.scrollHeight > el.clientHeight + 2 && s.overflowY !== "auto" && s.overflowY !== "scroll") flags.push(`CUT       ${label(el)} is cut off at the bottom`);
    if (r.right > vw + 1 && r.left < vw) flags.push(`CUT       ${label(el)} runs past the right edge (to ${Math.round(r.right)}px of ${vw}px)`);
    // tiny text
    if (size < 12) flags.push(`TINY      ${label(el)} is ${size}px`);
    // contrast
    const fg = rgba(s.color), bg = background(el);
    if (fg && bg && fg.a > 0.1) {
      const large = size >= 24 || (size >= 18.66 && Number(s.fontWeight) >= 700);
      const need = large ? 3 : 4.5;
      const got = ratio(fg, bg);
      if (got < need) flags.push(`CONTRAST  ${label(el)} is ${got.toFixed(1)}:1 (needs ${need}:1)`);
    }
    boxes.push({ el, r });
  }
  // overlapping text (one element inside another is fine; two separate pieces crossing is not)
  for (let i = 0; i < boxes.length; i++) for (let j = i + 1; j < boxes.length; j++) {
    const a = boxes[i], b = boxes[j];
    if (a.el.contains(b.el) || b.el.contains(a.el)) continue;
    const w = Math.min(a.r.right, b.r.right) - Math.max(a.r.left, b.r.left);
    const h = Math.min(a.r.bottom, b.r.bottom) - Math.max(a.r.top, b.r.top);
    if (w <= 2 || h <= 2) continue;
    const small = Math.min(a.r.width * a.r.height, b.r.width * b.r.height) || 1;
    if ((w * h) / small > 0.2) flags.push(`OVERLAP   ${label(a.el)} and ${label(b.el)} are drawn over each other`);
  }
  return [...new Set(flags)];
}

// Playwright's own Chromium first; if it isn't downloaded, an installed Chrome / Edge, or CHROME_PATH.
async function launch() {
  const tries = [{}];
  if (process.env.CHROME_PATH) tries.unshift({ executablePath: process.env.CHROME_PATH });
  tries.push({ channel: "chrome" }, { channel: "msedge" });
  let first;
  for (const t of tries) {
    try { return await chromium.launch(t); } catch (e) { first ??= e; }
  }
  console.error(`No browser could start. Run \`npx playwright install chromium\`, or set CHROME_PATH to a Chrome/Chromium binary.\n${first?.message?.split("\n")[0] ?? ""}`);
  process.exit(2);
}
const browser = await launch();
let total = 0;
try {
  for (const v of VIEWPORTS) {
    const page = await browser.newPage({ viewport: { width: v.width, height: v.height }, isMobile: v.mobile, hasTouch: v.mobile, deviceScaleFactor: 1 });
    await page.goto(url, { waitUntil: "networkidle", timeout: 60_000 }).catch(() => page.goto(url, { waitUntil: "load", timeout: 60_000 }));
    await page.waitForTimeout(wait);
    const shot = join(out, `${v.name}.png`);
    await page.screenshot({ path: shot, fullPage: true });
    const flags = await page.evaluate(inspect);
    total += flags.length;
    console.log(`${v.name} ${v.width}x${v.height}: ${flags.length ? `${flags.length} flag(s)` : "clean"}  → ${shot}`);
    for (const f of flags.slice(0, 60)) console.log(`  ${f}`);
    if (flags.length > 60) console.log(`  … ${flags.length - 60} more`);
    await page.close();
  }
} finally {
  await browser.close();
}
console.log(total ? `${total} flag(s): fix them, or say why each is fine, then look at the screenshots` : "visual check: clean (now look at the screenshots)");
process.exit(total ? 1 : 0);
