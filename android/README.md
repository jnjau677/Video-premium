# Premium Video Player — native Android

Kotlin + Jetpack Compose + Media3 (ExoPlayer). Same playlist and visual language as the
web client, rebuilt as a native app rather than a WebView wrapper.

> **Build status:** this project was authored in a sandbox with **no JDK and no Android
> SDK**, so it has *not* been compiled here. Everything else has been verified by static
> review (resource/manifest cross-reference, bracket balance, unused-import sweep).
> `.github/workflows/android.yml` compiles it on every push and uploads the APKs — run
> that first, and treat the first CI run as the real smoke test.

## Build

Requirements: JDK 17, Android SDK (compileSdk 35), Gradle via the bundled wrapper.

```bash
cd android
./gradlew assembleDebug        # app/build/outputs/apk/debug/
./gradlew assembleRelease      # debug-signed, R8-minified
./gradlew testDebugUnitTest    # JVM tests, no emulator needed
./gradlew installDebug         # to a connected device/emulator
```

Point the app at your backend at build time:

```bash
./gradlew assembleDebug -PapiBaseUrl="http://192.168.1.20:5000"
```

Default is `http://10.0.2.2:5000` — the emulator's alias for the host machine — which is
where the Express dev server listens. Cleartext HTTP is enabled for that reason; tighten
`usesCleartextTraffic` and add a `network_security_config.xml` before shipping.

If `/api/videos` is unreachable the app falls back to the bundled playlist and shows an
"offline" banner, so it is demoable with no server running.

## Layout

```
app/src/main/kotlin/com/premium/videoplayer/
├── MainActivity.kt                 edge-to-edge Compose host
├── data/
│   ├── model/Video.kt              mirrors the web client's Video/MediaSource types
│   ├── VideoRepository.kt          GET /api/videos (OkHttp + org.json, no codegen)
│   └── SampleVideos.kt             offline fallback playlist
├── ui/
│   ├── PlayerViewModel.kt          playlist state, prefs, selection
│   ├── PlayerScreen.kt             portrait + landscape/fullscreen layouts
│   ├── components/PlayerSurface.kt ExoPlayer in an AndroidView, lifecycle-aware
│   ├── components/PlayerOverlay.kt custom transport controls, fully labelled
│   └── theme/Theme.kt              palette ported from the web design tokens
└── util/
    ├── TimeFormat.kt               one formatter (seconds *and* millis)
    └── PlayerPreferences.kt        volume, speed, autoplay, resume position
```

## What this fixes relative to the web app

Every item is a finding from `../ANALYSIS.md`:

| Web issue | Native behaviour |
|---|---|
| **B6** playlist switches the title but not the media | `LaunchedEffect(video.id, sourceUrl)` re-prepares ExoPlayer; there is no "source children only evaluated once" trap |
| **B1** Tailwind tokens undefined, UI unstyled off Replit | `Theme.kt` defines the palette in code — no plugin, no external theme JSON |
| **B2** 21 icons render as words | Material Icons Extended via `material-icons-extended`; no glyph font needed |
| **H1** `NaN%` before metadata, duplicated `formatTime` | `TimeFormat` is the only formatter; duration falls back to the seed while ExoPlayer has none |
| **H2** keyboard hijack | N/A natively; hardware media keys/Bluetooth go through `handleAudioBecomingNoisy` + pause-on-`ON_STOP` |
| **H4/H5** server-side | N/A — native clients skip CORS entirely |
| **H8** `download` ignored cross-origin | fullscreen + PiP replace it; no fake download button |
| **A11y** ~30 unlabelled icon buttons, unreachable volume on touch | every control has `contentDescription`; the volume slider is always visible |
| dead "1080p" button | real quality menu, shown only when `sources[].quality` has >1 value |
| dead PiP button | `enterPictureInPictureMode` with 16:9 ratio |
| no persistence | volume, speed, autoplay and per-item resume position in SharedPreferences |
| no error state | `onPlayerError` → retry banner; `Home` empty state → retry button |

Not carried over: hardcoded subtitle URL from `w3schools.com` (cross-origin-broken on the
web), the `nanoid` cache-bust hack, the Drizzle/Passport scaffold.

## Tests

`app/src/test/kotlin/.../PlaylistParsingTest.kt` pins the JSON contract with the Express
backend (same payload the web client reads): video + audio items, highest-quality
selection, unknown-quality fallback, and time formatting including negative and
millisecond inputs. Runs on the JVM, so CI needs no emulator.

## Known gaps

- **Not compiled here** (see top). Expect a round of import/dependency fixes on first CI run.
- Release is **debug-signed** so `assembleRelease` works out of the box — replace
  `signingConfig` with a real keystore before publishing.
- `minSdk 26`; PiP's `setAutoEnterEnabled` is guarded to API 31+.
- The `media3-session` dependency is not wired to a `MediaSessionService` yet, so
  notification/lockscreen transport controls are the next step (needs a foreground service
  and `MediaSession`; the manifest permissions are already declared).
- HLS/DASH dependencies are included, but the playlist only ships progressive MP4/MP3.
- No offline download (the web app's download button was cross-origin-broken; a real
  `DownloadManager` implementation is the honest replacement).
