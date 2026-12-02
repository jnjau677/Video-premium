# Video-premium

Two clients for the same playlist, plus the analysis that motivated them.

| Path | What it is |
|---|---|
| `_extracted/PremiumVideoPlayer/` | The original web app extracted from `PremiumVideoPlayer.zip` (React + Express + TS) |
| `android/` | Native Android client — Kotlin, Jetpack Compose, Media3/ExoPlayer |
| `ANALYSIS.md` | Code review of the web app, severity-ranked with file:line references |
| `IMPROVEMENTS.md` | Prioritised improvement plan (ship-blockers → debt → premium polish) |

## Run the web app

```bash
cd _extracted/PremiumVideoPlayer
npm install
npm run dev     # http://localhost:5000
```

## Build the Android app

```bash
cd android
./gradlew assembleDebug      # needs JDK 17 + Android SDK
./gradlew testDebugUnitTest  # JVM tests, no emulator
```

See [`android/README.md`](android/README.md) for the API URL override, layout, and the
list of web-app issues the native client fixes. The Android project was authored without a
JDK/Android SDK in the sandbox, so `.github/workflows/android.yml` is the first real
compile — it builds debug + release APKs and runs the unit tests on every push.

## Known issues in the web client

The four ship-blockers are undefined Tailwind CSS variables (styling exists only via the
Replit theme plugin), a missing icon font, playlist switching that never reloads the
`<video>` element, and an undeclared `nanoid` dependency. Details in `ANALYSIS.md`.
