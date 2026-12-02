# Android client — improvement plan, round 2

Companion to `android/README.md` (which describes what is built) and
`../IMPROVEMENTS.md` (round 1, written against the web app). This round is a critique of
`android/` **as it now exists in this repo** — self-review included, because the app was
never compiled and the first CI run will surface real errors.

Every claim below was verified against the tree; counts are from `grep`, not memory.

---

## Part 0 — The honest framing

Round 1 said the web app had three identities that disagreed. The Android client has the
opposite problem: it is **coherent but unproven**.

- 1,956 lines, 11 Kotlin files, 4 Gradle files, 26 resources.
- **0 compilation runs.** No JDK/Android SDK in the authoring sandbox.
- **1 JVM test file** (5 tests), **0 instrumented tests**, **0 lint config**.

So the highest-value work is not features — it is **getting to a first green build and
keeping it green**, then closing the correctness gaps a reviewer can already see. I've put
my own code's most likely defects first, because they are cheap to fix now and expensive
to debug through CI.

---

## Part 1 — My own code: the things most likely to be wrong

These are ordered by how confident I am that they are real.

### 1.1 `isPlaying` can desynchronise from ExoPlayer (high confidence)
`PlayerScreen.kt` owns `var isPlaying` and only ever writes it in three places: the item
reset (`false`), the user toggling (`!isPlaying`), and `onEnded` (`false`). ExoPlayer's
`onIsPlayingChanged` reports the buffer and progress but **never feeds the flag back**.

Consequences, all reachable:
- Player pauses itself (audio focus loss, `ON_STOP` on backgrounding, headphone unplug via
  `setHandleAudioBecomingNoisy`) → UI still shows the pause icon.
- Autoplay reaches the end of the playlist and the player stops → `onEnded` fires, but any
  state ExoPlayer changes internally is invisible.
- Tapping play while buffering flips the icon even if playback doesn't start.

**Fix:** make ExoPlayer the single source of truth.

```kotlin
// PlayerSurface
override fun onIsPlayingChanged(isPlaying: Boolean) { currentOnIsPlaying(isPlaying) }
//                                              ^ new callback, same shape as onError

// PlayerScreen
var isPlaying by rememberSaveable { mutableStateOf(false) }   // wish → player
var actualIsPlaying by remember { mutableStateOf(false) }     // player → UI
// draw the icon from actualIsPlaying, write the wish from user input
```

Two variables, not one: one is the *intent* (`playWhenReady`), one is the *fact*. Conflating
them is what makes "pause button does nothing until you tap twice" bugs.

### 1.2 Audio focus and wake lock are not configured (high confidence)
`grep -c "setAudioAttributes\|AudioManager\|audioFocus"` → **0**.

Without `AudioAttributes`, ExoPlayer refuses to request audio focus, so:
- music keeps playing over an incoming call,
- it doesn't duck for navigation prompts,
- it doesn't pause when another app starts playback — the exact behaviour Android users
  judge a player by on first use.

Also: `WAKE_LOCK` is declared in the manifest but **never used**, and `media3-session` is a
dependency with no `MediaSession` behind it. The permission is currently dead weight and
the dependency is 400 KB of unused code.

**Fix (~15 lines):**

```kotlin
ExoPlayer.Builder(context)
    .setAudioAttributes(
        AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(if (video.isAudio) C.AUDIO_CONTENT_TYPE_MUSIC else C.AUDIO_CONTENT_TYPE_MOVIE)
            .build(),
        /* handleAudioFocus = */ true
    )
    .setHandleAudioBecomingNoisy(true)
    .setWakeMode(C.WAKE_MODE_NETWORK)   // justifies the WAKE_LOCK permission
    .build()
```

Note `video` is a parameter, so either rebuild the player per item (don't) or set
`contentType` once to `MOVIE` and accept it. Simpler: use `USAGE_MEDIA` + `MOVIE` globally;
the distinction matters only for volume-curve shaper apps. Then either wire
`MediaSessionService` (Part 3) or delete `media3-session`.

### 1.3 The buffered track lies (medium-high)
`reportBuffer()` returns `bufferedPosition / duration`, but `positionMs` is only sampled at
2 Hz **while playing**. When paused or when the player is idle, the last fraction is frozen
and the seek bar shows storage that may no longer exist. Worse: after a seek, ExoPlayer's
`bufferedPosition` legitimately jumps *backwards*, and the UI shows a full bar until the
next tick.

**Fix:** report on `onEvents` (which fires for seek/position-discontinuity) rather than
relying on the ticker, and treat `0` as "unknown" rather than "nothing buffered".

### 1.4 `VideoRepository.loadVideos()` has no timeout on the response body (medium)
`connectTimeout(10s)` and `readTimeout(30s)` are set, which is fine — but the coroutine has
no cancellation hook, so leaving the screen mid-fetch doesn't cancel the call. `viewModelScope`
cancels the *coroutine*, and OkHttp's `execute()` is blocking inside `withContext(Dispatchers.IO)`,
so the socket survives. Use `enqueue` + `suspendCancellableCoroutine`, or (better) switch the
whole repository to `suspend`-friendly `okhttp` idioms, or drop OkHttp for a 20-line
`HttpURLConnection` wrapper since the payload is one GET.

### 1.5 `rememberSaveable` on `volume`/`bufferFraction` is inconsistent (low)
`volume` uses `remember` (restored from prefs — correct), `bufferFraction` uses `remember`
(correct), but `muted`, `fullscreen`, `subtitlesOn`, `showPlaylist` use `rememberSaveable`.
On process death, the player is recreated from scratch but the UI claims "fullscreen,
subtitles on, muted" — a state the new player doesn't have. Subscribe those flags to the
player, or restore them into the player on `LaunchedEffect`.

### 1.6 Dead code I shipped (low, but it's mine)
- `PlayerViewModel.previous()` — **0 call sites**. Either wire a "previous" control into the
  overlay (there is room next to the 10s skip) or delete it.
- `clearPosition()` — never called. Resume positions accumulate in SharedPreferences forever,
  one key per video id. Call it when playback passes ~95%, so "resume" means "resume".
- `qualities` / `selectedQuality` — only rendered when `qualities.size > 1`, and the bundled
  playlist has exactly one quality per item, so the quality menu is **unreachable in the
  offline path**. That's honest, but it means the "real quality selector" claim in the
  README is only exercised against a backend that emits quality labels.

### 1.7 13 UI strings and 13 accessibility labels are hardcoded (low, but a real cost)
`strings.xml` has **one** entry. Every `contentDescription = "Play $title"`, every
"Up next", "Autoplay", "Backend unreachable" is a Kotlin literal. This is invisible in
English and blocking for any translation, and it prevents `android:text` lint checks from
catching longer-locale truncation. ~30 strings, one file move.

---

## Part 2 — Tests and tooling: the gap that matters most

The app is **1 test file for ~2,000 lines**, with the untested parts being exactly the
parts most likely to break.

### 2.1 Add instrumented tests for the transport (highest value)
`androidTest/` is empty while `ui-test-junit4` is already a dependency. The three tests that
would have caught the bugs in Part 1:

```kotlin
@get:Rule val rule = createComposeRule()

@Test fun play_toggle_reaches_the_player() { /* assert playWhenReady flipped via a fake */ }
@Test fun playlist_click_replaces_the_media_item() { /* assert ExoPlayer.mediaItemCount/currentMediaItemIndex */ }
@Test fun orientation_change_preserves_position() { /* rotate, assert not 0 */}
```

Use **`androidx.media3:media3-test-utils`** and a `FakeExoPlayer` / the built-in
`ExoPlayer` with a `FakeMediaSourceFactory`, so tests run on an emulator without network.
Alternatively `Robolectric` keeps them on the JVM and in CI's fast path.

### 2.2 Lint should be a gate, not advice
`android { lint { … } }` appears nowhere, so `./gradlew lint` isn't in CI and the default
`abortOnError` hides nothing but reports nothing either. Add:

```kotlin
lint {
    warningsAsErrors = false
    abortOnError = true
    checkDependencies = true
    // NewApi is the one that catches API-gated calls like the PiP branch
    disable += setOf("GradleDependency", "AndroidGradlePluginVersion")
}
```

and one CI step `./gradlew lintDebug`. Cost: ~40 lines of reports on first run, then it
catches exactly the class of error this project can't see without an SDK.

### 2.3 Pin dependencies in a version catalog
All versions are inline strings in `app/build.gradle.kts` (compileSdk 35, Media3 1.5.1,
Compose BOM 2024.12.01, Kotlin 2.0.21). One `gradle/libs.versions.toml` removes the risk of
the Compose compiler plugin and the Compose BOM drifting apart, and makes the AGP/Gradle
matrix visible in one screen. This matters *because* the first build happens in CI.

### 2.4 Make CI actually run
Two limits today, both real:
- The workflow lives at `android/ci/github-actions-android.yml`, **not** in
  `.github/workflows/`, because this session's token can't write there. Someone must copy
  it once (command is in `android/README.md`).
- It has **no dependency caching for the Gradle *wrapper*** on first run and no
  `gradle/actions/setup-gradle@v4` — the cache block is hand-rolled and only keys on
  gradle files, not on the wrapper distribution. `gradle/actions/setup-gradle` does both
  correctly and reports build scans in the PR.

Also missing: `ANDROID_SDK_LICENSE` acceptance is handled by `android-actions/setup-android`,
fine — but `assembleRelease` with R8 on a project that has never been compiled will almost
certainly fail on missing keep rules before it fails on anything interesting. Do
`assembleDebug` → `lintDebug` → `assembleRelease` as separate steps so the failure is
attributable.

### 2.5 Add a smoke screenshot
`shot` (paparazzi-style) or a single `createComposeRule` screenshot of `PlayerScreen` in
light + dark + landscape would make review possible without an emulator. Also cheap:
`@Preview` functions are currently absent entirely — Compose previews are the closest thing
this project has to a compiler for layout.

---

## Part 3 — Product gaps that are now the real backlog

With the web app's bugs fixed, these become the reasons a user would pick a different app.

| # | Gap | Why it matters | Size |
|---|---|---|---|
| **3.1** | **No `MediaSessionService`** | Playback dies when the app backgrounds (we pause on `ON_STOP`). No notification, no lockscreen, no Bluetooth transport, no Android Auto. `media3-session` is already a dependency and the manifest is already shaped for it. | M |
| **3.2** | **No Casting** | Google Cast is what "premium video" means on Android TV/phone. `media3-cast` + a `MediaRouteButton`. | M |
| **3.3** | **No PiP mode awareness** | `supportsPictureInPicture` and `enterPictureInPictureMode` are wired, but there is **no `onPictureInPictureModeChanged`** (0 hits). In PiP the full overlay — seek bar, volume, menus — is drawn into a 16:9 thumbnail and taps hit hidden controls. Must hide the overlay when `isInPictureInPictureMode`. | S |
| **3.4** | **Edge-to-edge without insets** | `enableEdgeToEdge()` is called, and the fullscreen path *hides* insets, but nothing ever applies `WindowInsets.safeDrawing` padding. In portrait, the title row starts under the status bar and the bottom controls risk the gesture bar. | S |
| **3.5** | **No offline downloads** | The web app's download button was cross-origin-broken; I removed it rather than fake it. The honest native replacement is ExoPlayer's `DownloadManager` (`media3-exoplayer` already ships it) — this is also the only genuine justification for a native app over a PWA. | L |
| **3.6** | **No background/foreground resume check** | Leaving and returning re-creates the `Activity`; `positionMs` restores via Preferences but `isPlaying` does not, so returning always lands paused mid-video. Deliberate (`ON_STOP` pauses) but there is no "tap to resume where you left off" affordance. | S |
| **3.7** | **Cleartext HTTP globally enabled** | `usesCleartextTraffic="true"` is for `10.0.2.2` dev only. Ship a `network_security_config.xml` scoped to `10.0.2.2` and `localhost`, and set `usesCleartextTraffic="false"`. Play Store review flags blanket cleartext. | S |
| **3.8** | **Debug-signed release** | `signingConfig = signingConfigs.getByName("debug")` makes `assembleRelease` runnable — good for CI, unacceptable for distribution. Move to `keystore.properties` + GitHub secrets (`KEYSTORE_B64`, `STOREPASS`, …). | S |
| **3.9** | **`minSdk 26` with no `@RequiresApi` audit** | PiP is guarded, `setAutoEnterEnabled` is guarded to 31 — but nothing enforces that at build time. Lint's `NewApi` (Part 2.2) is the enforcement mechanism. | S |
| **3.10** | **Adaptive icon only, no monochrome layer** | Android 13 themed icons need `<monochrome>`; without it the icon is the odd one out in a themed launcher. One-line addition to both adaptive-icon XMLs. | XS |
| **3.11** | **No tablet/foldable layout** | Portrait stacks video over details; landscape goes full-immersive. A 10" tablet in landscape should show player + playlist side by side (the web app's `lg:flex-row` split, done with `WindowSizeClass`). | M |
| **3.12** | **Playlist state is not shared** | `PlayerViewModel` is created per `PlayerScreen`; nothing survives `Activity` recreation except SharedPreferences. Hoist to `activityViewModels()` or add `SavedStateHandle`. | S |

---

## Part 4 — Architecture: the two abstractions I'd add, and one I'd remove

### 4.1 Inject the repository instead of constructing it (small, high leverage)
`PlayerViewModel` does `private val repository = VideoRepository()`. That single line makes
the offline path untestable and pins `BuildConfig.API_BASE_URL` at construction. A
`ViewModelProvider.Factory` taking `(repository, preferences)` is ~20 lines and makes 2.1's
tests possible. No Hilt needed at this size — a manual factory beats a DI framework for
eleven files.

### 4.2 Give the player a real interface seam
`PlayerScreen` holds `var playerRef by remember { mutableStateOf<ExoPlayer?>(null) }` and
calls `seekTo` through it. That is an escape hatch around the Compose state model, and it is
why `isPlaying` drifted (1.1). Replace with a small `PlayerController` interface exposing
`play/pause/seek/setSpeed/setVolume/state: StateFlow<PlaybackState>`; the ExoPlayer-backed
implementation lives in `PlayerSurface`. Compose then reads one `PlaybackState` and the
"wish vs fact" bug becomes structurally impossible.

### 4.3 Remove `org.json` hand-parsing if the backend grows
It's the right call **now** (one flat array, no codegen, no extra dependency). It stops being
the right call the moment the API returns nested/optional shapes — `VideoRepository` already
handles `optJSONArray` nullability with `?.let`, which is where silent data loss starts. Have
the backend serve `quality` on `sources[]` (which the Android model already reads and the web
app ignores) and put a contract test on both sides.

---

## Part 5 — Suggested sequence

| Step | Contents | Why first |
|---|---|---|
| **0. Green build** | Run CI, fix whatever breaks, add `lintDebug` to the gate | Nothing else can be trusted until this is green |
| **1. Player truth** | 1.1 (isPlaying), 1.2 (audio focus), 1.3 (buffered), 1.4 (cancellation) | These are the difference between "demo" and "player" |
| **2. PiP + insets** | 3.3, 3.4 | Currently visibly wrong, cheap to fix |
| **3. Tests** | 2.1 (transport tests), 2.2 (lint), 2.3 (catalog) | Locks in step 1 |
| **4. Background playback** | 3.1 MediaSessionService, then 3.6 | The single biggest user-visible upgrade |
| **5. Distribution** | 3.7, 3.8, 3.10 | Required before anyone else installs it |
| **6. Differentiators** | 3.5 (downloads), 3.2 (Cast), 3.11 (tablet) | Only after the basics are trustworthy |

---

## Part 6 — What I would not do

- **Don't add Hilt/Koin.** Eleven files, one screen. A manual factory is the right size.
- **Don't add a second HTTP client.** OkHttp is already there; Coil brings its own. One more
  (Retrofit/Ktor) buys codegen you don't need for one endpoint.
- **Don't build a music-only mode.** `isAudio` is handled by one branch and an icon; splitting
  the UI by media type doubles the surface for no user gain.
- **Don't chase Compose Multiplatform** to "share code" with the web app. The shared surface is
  one JSON DTO; the UI is fundamentally different. Share the *API contract* (Part 4.3), not the UI.
- **Don't add push notifications, accounts, or analytics** before 3.1. There is no backend
  identity to attach them to.

---

## Part 7 — Bottom line

The Android client already fixes the web app's four ship-blockers by construction. Its own
risks are different in kind: **it has never been compiled, it has one test, and its playback
state model has a known seam where UI and player can disagree.**

The next unit of work is not a feature. It is: *make CI green, then make ExoPlayer the single
source of truth for play/pause and buffering.* Everything in Part 3 is worth doing after
that — and 3.1 (background playback) is the one that turns this from a nice demo into an app
someone would keep installed.
