# Checking a finalist (do every row; a name is "clear" only when all pass)

| # | Check | How | Kill it if |
|---|---|---|---|
| 1 | Screener | `scripts/screen_names.py` with `--avoid` = every brand found so far | REJECT |
| 2 | Domains | `scripts/check_domains.py` (or browser fallback below) | name.com AND name.app both taken |
| 3 | Exact-name web | web search `"Name"` and `"Name" app` | a company/app/brand in any related field |
| 4 | App stores | search `"Name" app` + check apps.apple.com and play.google.com results | any app with that name |
| 5 | Sound-alikes | search 2–3 spellings that *sound* the same (Kinlo → Kynlo, Kinloh) | a same-sounding product nearby |
| 6 | Famous owner | is it a band, celebrity, show, drug, product? (Paramore, Parkin) | yes |
| 7 | Bad meanings | Spanish, Italian, Portuguese, French, Hindi slang, medical terms (Paramour = secret lover) | rude, medical, negative |
| 8 | Trademark | USPTO: https://tmsearch.uspto.gov (word, class 9 + 42) · India: https://tmsearch.ipindia.gov.in | live mark in class 9/42, or a famous mark in any class |

Feed every brand found in rows 3–6 back into `--avoid` for the next batch.

Report the evidence per name (what was searched, what came back). Never call a name "clear"
or "free" from memory or from one check.

## Domains: reading the results
- 404 / "FREE" = nobody has registered it. 200 = registered, even if no site loads.
- A registered domain pointed at Vercel/Netlify DNS = someone is building on it. Treat as taken.
- Short .coms (≤6 letters) are almost all registered or parked. Plan for name.app + getname.com,
  and count a free name.com as a real bonus.
- Registrar search pages (Porkbun, Namecheap) often show a captcha. Don't use them for checking.

## Browser fallback (when the shell can't reach registries, e.g. a cloud sandbox)
Open a tab on the registry itself (same-origin, so no CORS block), then run in the page:

.app / .dev: navigate to `https://pubapi.registry.google/rdap/domain/example.app`, then
```js
const sleep=ms=>new Promise(r=>setTimeout(r,ms)), out={};
for (const n of ['name1','name2']) { out[n]=(await fetch(`/rdap/domain/${n}.app`)).status; await sleep(900); }
JSON.stringify(out)   // 404 free, 200 taken, 429 slow down and retry
```
.com: navigate to `https://rdap.verisign.com/com/v1/domain/google.com`, then
```js
const out={}; for (const n of ['name1','getname1']) out[n]=(await fetch(`/com/v1/domain/${n}.com`)).status;
JSON.stringify(out)
```
Close the tab when done.
