# Video-premium

Two clients for the same playlist, plus the analysis that motivated them.

| Path | What it is |
|---|---|
| `web/` | The original web app, extracted from the uploaded zip (React + Express + TS) |
| `android/` | Earlier slim native client (Kotlin + Compose + Media3) |
| `vybe-player/` | **VYBE Player** — full product build: library, gestures, vault, playlist, docs, tests |
| `ANALYSIS.md` | Code review of the web app, severity-ranked with file:line references |
| `IMPROVEMENTS.md` | Improvement plan for the **web** client (round 1) |
| `android/IMPROVEMENTS.md` | Improvement plan for the **Android** client (round 2, self-review) |

## Run the web app

```bash
cd web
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
JDK/Android SDK in the sandbox, so CI is the first real compile. The workflow is at
`android/ci/github-actions-android.yml`; copy it to `.github/workflows/android.yml` to
enable it (it builds debug + release APKs and runs the unit tests on every push).

## Known issues in the web client

The four ship-blockers are undefined Tailwind CSS variables (styling exists only via the
Replit theme plugin), a missing icon font, playlist switching that never reloads the
`<video>` element, and an undeclared `nanoid` dependency. Details in `ANALYSIS.md`.
