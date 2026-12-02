# PremiumVideoPlayer — Improvement Plan

Companion to [`ANALYSIS.md`](ANALYSIS.md). That file catalogues what is wrong; this one
proposes what to change, in what order, and why. Findings are referenced as `B6`, `H3`,
etc.

Guiding principle: **this is 2,000 lines of app code, so every recommendation is sized
to that reality.** The biggest single win is deleting things, not adding them.

---

## Part 0 — The one-line diagnosis

The app has three separate identities stacked on top of each other and they don't agree:

1. a **real player** (good playback hook, correct traversal defence),
2. a **Replit demo skin** (theme JSON, icon font, sample URLs — works only on Replit),
3. a **full-stack SaaS scaffold** (Postgres, Drizzle, Passport, sessions — zero users).

Every improvement below is really a decision about which of the three this project
wants to be. My recommendation: **be #1, harden it, and cut #2 and #3 down to what it
actually needs.** The alternative — grow it into #3 — is a different, much larger
project and should be a deliberate choice, not an accident.

---

## Part 1 — Ship-blockers (~4–6 hours)

### 1.1 Restore the design token layer (fixes `B1`)
Replace `client/src/index.css` with an explicit token block and drop the Replit theme
plugin from `vite.config.ts` and `package.json`.

```css
@tailwind base;
@tailwind components;
@tailwind utilities;

@layer base {
  :root {
    --background: 0 0% 100%;
    --foreground: 222.2 47.4% 11.2%;
    --primary: 222.2 47.4% 11.2%;        /* from theme.json */
    --primary-foreground: 210 40% 98%;
    --secondary: 210 40% 96.1%;
    --secondary-foreground: 222.2 47.4% 11.2%;
    --muted: 210 40% 96.1%;
    --muted-foreground: 215.4 16.3% 46.9%;
    --accent: 217.2 91.2% 59.8%;         /* the blue the volume slider hardcodes */
    --accent-foreground: 222.2 47.4% 11.2%;
    --destructive: 0 84.2% 60.2%;
    --border: 214.3 31.8% 91.4%;
    --input: 214.3 31.8% 91.4%;
    --ring: 222.2 47.4% 11.2%;
    --radius: 0.5rem;
    --player-bg: 0 0% 0%;                /* replaces the undefined bg-control-bg */
    --text-on-player: 0 0% 100%;
  }

  .dark {
    --background: 222.2 47.4% 11.2%;
    --foreground: 210 40% 98%;
    --primary: 210 40% 98%;
    --secondary: 217.2 32.6% 17.5%;
    --accent: 217.2 91.2% 59.8%;
    --border: 217.2 32.6% 17.5%;
    --player-bg: 0 0% 0%;
  }
}
```

Then add the missing Tailwind colours next to the existing ones in `tailwind.config.ts`,
because the app already *uses* these class names and they currently do nothing:

| Class in code | Uses | Fix |
|---|---|---|
| `bg-control-bg` | 4 | add `"control-bg": "hsl(var(--player-bg))"` |
| `text-neutral` | 3 | add `neutral` or (preferred) change to `text-foreground` |
| `bg-opacity-*` on `bg-secondary` | 7 | works only if `secondary` is an hsl triple — it now is |

**Also worth doing here:** the app's dark player chrome over a light `theme.json` page is
an accidental look. Pick one: dark-immersive (`add dark` on `<html>`) or light-document.
The `professional` variant in `theme.json` implies the former.

### 1.2 Icons: delete the glyph font, don't install it (fixes `B2`)
21 `material-icons` spans are more cheaply replaced than satisfied. `lucide-react` is
already a dependency, already used in `VideoPlayer.tsx` and `not-found.tsx`, and is
tree-shaken. The mapping is one-to-one:

| `material-icons` | lucide |
|---|---|
| `play_arrow` / `pause` | `Play` / `Pause` (or `PlayCircle`) |
| `replay_10` / `forward_10` | `RotateCcw` / `RotateCw` with a "10" badge |
| `volume_up` / `volume_down` / `volume_off` | `Volume2` / `Volume1` / `VolumeX` |
| `fullscreen` / `fullscreen_exit` | `Maximize` / `Minimize` |
| `subtitles` | `Subtitles` |
| `picture_in_picture_alt` | `PictureInPicture2` |
| `playlist_play` | `ListVideo` |
| `settings` | `Settings` |
| `thumb_up` / `thumb_down` | `ThumbsUp` / `ThumbsDown` |
| `share` | `Share2` |
| `playlist_add` | `ListPlus` |
| `help_outline` | `CircleHelp` |

Removing `@material-symbols/font-400` also removes a ~1 MB font download the app never
triggers.

### 1.3 Make the playlist actually switch media (fixes `B6`)
Cheapest correct fix, in `VideoPlayer.tsx:177`:

```tsx
<video key={currentVideo.id} … >
```

Remounting guarantees a new resource selection. The alternative (keep the node, call
`videoRef.current.load()`) is fewer DOM operations but needs a `useEffect` **and** keeps
the old `currentTime` semantics subtle. At 8 items, remount is the right trade — and it
also resets `showSubtitles` state and buffering cleanly, which is what the user expects.

While in there: replace the hardcoded `style={{ aspectRatio: isAudio ? "16/9" : "16/9" }}`
with a single `aspect-video` class, and give the `<audio>` branch a real `key` too.

### 1.4 Green the typecheck (fixes `B4`)
- `server/vite.ts:42` → `allowedHosts: true` fails against Vite's newer `ServerOptions`.
  Either cast (`as unknown as ServerOptions`) or use `allowedHosts: [/* preview host */]`.
  Since `allowedHosts: true` is a deliberate sandbox choice, an explicit comment beats a
  silent cast.
- `server/storage.ts:32` → the sample data's `subtitles?: SubtitleTrack[]` is
  `undefined`-able while the Drizzle row is `| null`. Normalize in the sample data
  (`subtitles: video.subtitles ?? null`) or loosen the `Video` client type to
  `subtitles?: SubtitleTrack[] | null`. Do the latter if `DbStorage` will ever exist.

### 1.5 Declare `nanoid` (fixes `B3`)
It resolves to **3.3.8** transitively today. Add `"nanoid": "^3.3.8"` explicitly.
Better: delete the cache-busting hack entirely — `template.replace('src="/src/main.tsx"',
…)` exists to defeat Replit's aggressive caching and is unnecessary elsewhere. Removing
it removes the dependency.

---

## Part 2 — Correctness (~2 days)

### 2.1 Time/duration safety (fixes `H1`)
`progress = currentTime / video.duration` produces `NaN` before `loadedmetadata`.
Introduce one guard and one formatter, used everywhere:

```ts
// client/src/lib/time.ts
export const isTime = (n: number) => Number.isFinite(n) && n >= 0;
export const ratio = (cur: number, dur: number) => (isTime(dur) && dur > 0 ? Math.min(1, cur / dur) : 0);
export const formatTime = (s: number) => {
  if (!isTime(s)) return "00:00";
  const h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), sec = Math.floor(s % 60);
  return h > 0
    ? `${h}:${String(m).padStart(2, "0")}:${String(sec).padStart(2, "0")}`
    : `${String(m).padStart(2, "0")}:${String(sec).padStart(2, "0")}`;
};
```

Delete the three duplicated `formatTime` implementations (`VideoControls.tsx:37`,
`ProgressBar.tsx:23`, `Playlist.tsx:17`). That duplication is exactly how the playlist
badge and the player clock drift apart — the player uses real metadata, the playlist
uses the hardcoded `duration` field. Once `useVideoPlayer` reports duration, feed it back
into the current playlist row rather than trusting the seed number.

### 2.2 Stop hijacking the keyboard (fixes `H2`)
The `window`-level listener calls `preventDefault()` unconditionally. Two lines fix 90%:

```ts
const el = e.target as HTMLElement;
if (el.isContentEditable || /^(INPUT|TEXTAREA|SELECT)$/.test(el.tagName)) return;
if (document.querySelector('[role="dialog"]')) return;
```

Plus: only `preventDefault` for keys the player handles **when the player container has
focus or the event isn't on a scrollable element** — otherwise arrow keys can't scroll
the page. Making the player container `tabIndex={0}` and attaching the listener there
instead of `window` is the cleaner end state.

### 2.3 Harden the media route (fixes `H3`)
The traversal check is good; the range handling is not. Sketch:

```ts
const size = (await fs.promises.stat(mediaPath)).size;
const range = req.headers.range;
if (!range) {
  res.writeHead(200, { "Content-Length": size, "Content-Type": ct, "Accept-Ranges": "bytes",
    "Cache-Control": "public, max-age=31536000, immutable" });
  return fs.createReadStream(mediaPath).on("error", next).pipe(res);
}
const m = /^bytes=(\d*)-(\d*)$/.exec(range);
if (!m) return res.status(416).set("Content-Range", `bytes */${size}`).end();
let start = m[1] ? Number(m[1]) : 0;
let end   = m[2] ? Number(m[2]) : size - 1;
if (m[1] === "" && m[2]) { start = Math.max(0, size - Number(m[2])); end = size - 1; } // suffix
if (start > end || start >= size) {
  return res.status(416).set("Content-Range", `bytes */${size}`).end();
}
end = Math.min(end, size - 1);
```

Also: support `HEAD`, add `X-Content-Type-Options: nosniff`, and make sure a client
`abort` doesn't leave the read stream open (`res.on("close", () => stream.destroy())`).
Subtitles deserve a `Cache-Control` header too, and `Access-Control-Allow-Origin: *` if
the VTT is ever fetched from another origin — which it currently is (`w3schools.com`)
without `crossOrigin` on the `<video>`, so the sample captions will not render. Ship a
local `.vtt` under `media/subtitles/` instead.

### 2.4 Fix the error handler and logger (fixes `H4`, `H5`)
`server/index.ts:42-48` throws after responding. It should be:

```ts
app.use((err, _req, res, next) => {
  if (res.headersSent) return next(err);
  req.log?.error(err);
  res.status(err.status ?? 500).json({ message: err.status ? err.message : "Internal Server Error" });
});
```

And the request logger should log `method path status duration` — not
`JSON.stringify(body)` truncated to 80 chars. That stringify is pure cost on every API
call and becomes an information leak the moment auth exists.

### 2.5 Config over hardcoding (fixes `H6`)
`const port = 5000` → `Number(process.env.PORT) || 5000`, and drop `reusePort` unless
Replit actually needs it (it hides "port already in use", which is worse than a crash).
This is the single change that makes the app deployable on Vercel/Fly/Render.

### 2.6 Download button (fixes `H8`)
`link.download` is ignored cross-origin. Either proxy the download through
`/api/download/:id` (which also gives you a stable, self-hosted filename — for `audio`
items the current code produces `.mp3` from a SoundHelix URL whose extension is already
correct, but for signed URLs it would guess wrong), or be honest and label the button
"Open source". Proxying is ~15 lines given the existing stream helper.

---

## Part 3 — Cut the weight (~1 day, biggest ratio of value to effort)

### 3.1 Choose one storage story (fixes `H7` + the "Postgres is fiction" finding)
Two coherent options — currently it's neither:

| Option | Do | Cost | When to pick |
|---|---|---|---|
| **A. Demo app** | Delete `drizzle.config.ts`, `shared/schema.ts`, `@neondatabase/serverless`, `drizzle-orm`, `passport*`, `express-session`, `memorystore`, `connect-pg-simple`, `ws`, the `users` table and `IStorage`'s user methods. Move `sampleVideos` into `server/seed.ts` so the server stops importing client code. | ~1 h | No upload/auth planned — **my recommendation for now** |
| **B. Real product** | Keep the schema, add `DbStorage implements IStorage`, pick a provider (`supabase` is already connected in this workspace and gives you Postgres + storage + auth in one), add `POST /api/videos`, and delete `MemStorage` from the production path. | 2–3 days | Uploads are the actual goal |

Option A shrinks the dependency list from 63 to ~25 and removes the server→client import
(`server/storage.ts:2`), which is the single most architecturally wrong line in the repo.

### 3.2 Delete what nothing imports
Verified zero references: `framer-motion`, `react-icons`, `date-fns`,
`@neondatabase/serverless`, `@material-symbols/font-400`, `passport`, `passport-local`,
`express-session`, `memorystore`, `connect-pg-simple`. Plus **35 of 47** `ui/` components
are never imported — only `button`, `skeleton`, `dialog`, `tooltip`, `toggle`, `toaster`,
`toast`, `sheet`, `separator`, `label`, `input`, `card` are used.

That's roughly a third of `node_modules` (364 MB today) and 4,000 lines of code nobody
reads. Do it with a script, not by hand, and re-run `npm run build` after.

Note `use-toast.ts` exists and `<Toaster />` is mounted in `App.tsx`, but **no component
ever calls `toast()`** — there is no feedback path for any action. Either wire it to the
error cases (download failure, playback error, no subtitles) or remove both.

### 3.3 Repo hygiene
- Move `_extracted/PremiumVideoPlayer/*` to the repo root; **delete `PremiumVideoPlayer.zip`**.
- Don't carry the nested `.git` (632 KB, 9 commits, three of them empty merges). Squash.
- Rename `package.json` from `rest-express` to `premium-video-player`.
- Add `.env.example`, a real `README.md`, `.nvmrc`, and `.github/workflows/ci.yml` running
  `npm ci && npm run check && npm run build` — that single workflow would have caught
  B3, B4 and B1.

---

## Part 4 — Make it feel premium (what the name promises)

The current UI is a competent YouTube clone. "Premium" usually means the things below,
in rough order of perceived quality per hour of work:

1. **Real quality ladder.** Replace the fake `1080p` button with a menu built from
   `media.sources[]` grouped by `quality`, and reflect the *actual* playing level. This
   requires adding `quality` to `MediaSource` — a 3-line type change that makes an inert
   button real.
2. **Thumbnail scrub preview.** `ProgressBar` already renders a preview *time* on hover.
   Extend it to a real sprite or an off-screen `<video>` seek — this is the single most
   visible "premium player" tell.
3. **Keyboard-first polish.** A dimmed "press ?" hint, a visible shortcut toast on
   action ("Volume 60%", "1.5×", "10s →"), and a seek ripple. Cheap, reads as considered.
4. **Memory.** Persist `volume`, `playbackRate`, `autoplay`, and per-item `currentTime`
   in `localStorage` (there is currently *zero* persistence — verified). Resume-on-return
   is a hallmark of paid players.
5. **Picture-in-Picture** — the button exists and is dead; `requestPictureInPicture()` is
   ~10 lines plus an `aria-label`.
6. **Captions done properly.** A track picker, `default` flag, persisted choice, and a
   local VTT. Right now the toggle flips every track to `showing` at once and the sample
   track is cross-origin-broken.
7. **Loading/empty/error states.** `Home.tsx` handles loading and empty, but there is no
   error branch — a failed `/api/videos` renders "No videos available", which is a lie.
   Add `isError` + retry.
8. **Mobile**: the volume slider is `opacity-0` until hover, so it is unreachable on
   touch (`VolumeControl.tsx:41`). On coarse pointers, render it always-visible or drop it
   in favour of the hardware buttons.

---

## Part 5 — Accessibility (currently ~zero, cheap to fix)

- **~30 icon-only buttons have no `aria-label`.** All of them need one:
  `aria-label={`Play ${currentVideo.title}`}` etc. This is the highest-value hour in the
  whole document.
- **Progress bar is a `<div onClick>`** — no `role="slider"`, no `aria-valuemin/max/now`,
  no `tabIndex`, no arrow-key seeking, no visible focus ring. It is the primary control
  and it is keyboard-inaccessible.
- **`<audio className="hidden">`** has no controls and no `aria-label`; screen readers get
  nothing. The surrounding card should expose the player state in text.
- **Focus management** for the shortcuts `Dialog` (Radix handles it — keep it).
- **Colour contrast**: `text-gray-400` on `bg-primary` (11.2% lightness) is roughly
  4.0:1 at best, below AA for body text. `text-gray-300` is fine.
- **`prefers-reduced-motion`**: the buffering spinner and opacity transitions should
  respect it.

Add `eslint-plugin-jsx-a11y` — there is no lint config at all today, so this is a
from-scratch setup and a good forcing function.

---

## Part 6 — Suggested sequence

| Sprint | Contents | Outcome |
|---|---|---|
| **0. Resurrect** (½ day) | 1.1 → 1.5 | App looks correct off Replit, playlist works, CI-able typecheck |
| **1. Correct** (2 days) | 2.1 → 2.6 | No NaN, no keyboard hijack, valid range serving, deployable |
| **2. Reduce** (1 day) | 3.1 (option A) → 3.3 | ~25 deps, repo at root, CI green |
| **3. Elevate** (2–3 days) | Part 4 items 1, 2, 4, 5 | Justifies the word "premium" |
| **4. Prove** (1 day) | Part 5 + a smoke test (Vitest + Testing Library for `useVideoPlayer`, supertest for the range route) | Accessible and regression-proof |

Sprints 0–2 are the real work and are all subtraction plus small, local patches. Sprint
3 is where taste enters. Sprint 4 is what stops it from rotting again.

---

## Part 7 — What I would *not* do

- **Don't add more UI primitives.** 47 are installed, 12 are used, and the player itself
  needs none of them.
- **Don't reach for a player library** (video.js, Plyr, Vidstack) unless the roadmap
  needs DASH/HLS/DRM — the custom hook is the best code in the repo and the differentiator
  if this is meant to be a portfolio piece.
- **Don't build auth yet.** There is no user-scoped data. Auth without a write path is
  pure liability.
- **Don't migrate off Vite or Express.** Neither is the problem; the Replit coupling is.
- **Don't rewrite `VideoPlayer.tsx`.** It's 383 lines and reads fine. Split the sideways
  rail into `SideControls.tsx` when you touch it, not before.
