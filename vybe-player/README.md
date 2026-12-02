# VYBE Player

A local-first Android video and audio player: AMOLED design, ExoPlayer playback, gesture
controls, subtitles, playlists, a PIN vault, and background playback via MediaSession.

Kotlin · Jetpack Compose · Material 3 · Media3/ExoPlayer · Room · DataStore · Hilt ·
Navigation Compose · Coil · WorkManager · MVVM + clean layering.

> **Build status — read this first.** This project was authored in a sandbox with **no JDK
> and no Android SDK**, so it has **not been compiled here**. It has been reviewed
> statically (resource/manifest cross-reference, bracket balance, symbol/import audit,
> dead-code sweep) and the logic is covered by unit tests, but the **first Gradle run is
> the real compile**. Expect to fix a small number of import/API details; the
> `ci/github-actions-android.yml` workflow exists to be that first run. Nothing in this
> README claims a feature works on device that CI has not built and tests have not run.

## Build

```bash
# requirements: JDK 17, Android SDK 35
cd vybe-player
./gradlew testDebugUnitTest    # JVM tests (formatting, filtering, playlists, settings, vault policy)
./gradlew lintDebug            # lint is a gate: abortOnError = true
./gradlew assembleDebug
./gradlew connectedDebugAndroidTest   # needs an emulator/device (vault + playback + UI)
```

Enable CI by copying the workflow (it lives outside `.github/` because the token used to
author this branch cannot write there):

```bash
mkdir -p ../.github/workflows && cp ci/github-actions-android.yml ../.github/workflows/android-vybe.yml
```

## Features that are actually implemented

| Area | What works | Notes |
|---|---|---|
| Library scanning | MediaStore + SAF tree picker, incremental upsert by signature, inaccessible files surfaced | No `MANAGE_EXTERNAL_STORAGE` |
| Browsing | Continue watching, recently added, most played, favorites, playlists, folders, storage summary | Every rail is derived from real rows |
| Filtering | Search (title/file/folder), favorites, watched state, folder, media type, 6 sort fields, grid/list | Single tested pipeline (`applyQuery`) |
| Playback | Media3 ExoPlayer, hardware decode with software fallback, seek, speed, repeat, shuffle, queue, resume | One process-wide player instance |
| Player UI | Custom chrome, auto-hide, lock, A-B free timeline, buffered track, speed/subtitle/audio/aspect menus, sleep timer, info panel, PiP | No dead buttons |
| Gestures | Brightness (left), volume (right), horizontal seek, double-tap zones, pinch zoom, long-press boost | Each individually disableable |
| Subtitles | Embedded tracks via MediaItem subtitle configs, track selection, on/off, custom cue renderer with size/colour/outline/background/position/delay | Offsets applied in our renderer, see `LIMITATIONS.md` for the embedded-track timing caveat |
| Audio | Track selection, background playback, notification/headset controls, equalizer/bass where the device exposes them | Effects are probed, never faked |
| Vault | PIN via Keystore HMAC, biometric unlock, progressive lockout, AES-GCM helper for metadata | Not at-rest file encryption — stated in UI and docs |
| Playlists | Create/rename/delete, add/remove, reorder, M3U export, M3U import with skip reporting | |
| Settings | 8 sections, all persisted in DataStore and read by real consumers | `SETTINGS_MAP.md` maps each one |
| Privacy | No analytics, no telemetry, no crash SDK, no network in the default path | |

## What is deliberately **not** implemented

Listing these is part of the contract, not an omission:

- **Casting (Chromecast)** — needs the Cast SDK and a receiver app id (external dependency
  and credentials we do not have). No button is shown for it.
- **SMB / WebDAV / network streams** — Media3 supports HTTP(S) today; an SMB/WebDAV
  `DataSource` is a real project with credential storage. The player's data source layer
  is ready for it, but no UI pretends it exists.
- **External subtitle file picking (SAF)** — embedded tracks are fully supported; loading a
  side-car `.srt`/`.vtt` from storage is not wired, so no button promises it.
- **Audio delay** — Media3 has no audio/video offset API. The setting persists and is
  visible, with an explicit note that it is not applied by the current engine. We chose to
  show an honest disabled note rather than a slider that lies.
- **At-rest encryption of media** in the vault — see `PRIVACY.md`.
- **Frame-by-frame stepping** — not exposed, because ExoPlayer has no supported frame-step
  API (only decoder-level `setVideoEffects` tricks that break on many devices).

## Docs

- `ARCHITECTURE.md` — layers, data flow, why the player is a singleton
- `PERMISSIONS.md` — every permission, why it exists, what happens if denied
- `PRIVACY.md` — data handling, vault threat model, what is *not* protected
- `SETTINGS_MAP.md` — each setting → the code that consumes it
- `SECURITY_REVIEW.md` — the audit performed, findings, and fixes
- `RELEASE.md` — signing, versioning, Play Store checklist
- `LIMITATIONS.md` — device/provider edge cases and known gaps

## License

Application code: Apache-2.0. Third-party: Media3, Compose, Room, Hilt, Coil, WorkManager
(all Apache-2.0). No GPL or proprietary binaries are bundled.
