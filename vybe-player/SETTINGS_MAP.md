# Settings → behaviour map

Every setting below is persisted in DataStore and read by the consumer named here. A
setting with no consumer would be a lie in the UI, so this table is also the checklist used
before adding a switch.

| Setting | Consumer (file) | Effect |
|---|---|---|
| `defaultSpeed` | `PlayerController.playQueue`, `PlayerScreen` long-press release | Initial playback rate; restored after a temporary boost |
| `seekIntervalSec` | `PlayerScreen` seek buttons, double-tap zones | ±N seconds |
| `autoPlayNext` | `PlayerController.onEnded` → `ViewModel.onEnded` | Advance queue or stop at end |
| `resumePlayback` | `PlayerController.resumePosition` | Resume stored position on reopen |
| `lockOnStart` | `PlayerScreen` initial `locked` | Start with controls locked |
| `defaultAspect` | `PlayerScreen` `resizeMode` | Fit / Fill / Stretch / Crop |
| `orientation` | `PlayerScreen` `requestedOrientation` | Auto / force landscape / force portrait |
| `repeatMode` | `PlayerController.playQueue`, repeat button | Off / one / all |
| `shuffle` | `PlayerController.playQueue`, shuffle button | Engine shuffle order |
| `backgroundPlayback` | `PlayerScreen.onLeavePlayer`, service foreground policy | Keep audio when leaving the player |
| `gesturesEnabled` | `GestureLayer` (rebinds via `pointerInput` keys) | Master gesture switch |
| `brightnessGesture` | `GestureLayer` vertical drag (left half) | Screen brightness |
| `volumeGesture` | `GestureLayer` vertical drag (right half) | Music stream volume |
| `seekGesture` | `GestureLayer` horizontal drag | Scrub with preview |
| `doubleTapGesture` | `GestureLayer` tap detector | Double-tap seek/play-pause |
| `longPressSpeed` + multiplier | `GestureLayer` → `PlayerViewModel.setSpeed` | Temporary boost while held |
| `pinchZoom` | `GestureLayer` transform detector → `scale` modifier | 1×–3× zoom |
| `gestureSensitivity` | `GestureLayer` drag math | Scales swipe delta |
| `subtitleLanguage` | `PlayerController` track auto-selection | Preferred track |
| `subtitleFontScale` / `color` / `outline` / `background` / `position` | `SubtitleOverlay` | Presentation of rendered cues |
| `subtitleDelayMs` | `SubtitleOverlay` (delays/shortens cue display) | Real shift for rendered cues; embedded tracks share the same renderer |
| `audioDelayMs` | Settings UI only | **Not applied by Media3** — the UI says so, no fake control |
| `equalizerPreset` / `bassBoost` | `EqualizerController` | Real `android.media.audiofx` effects, probed first |
| `themeMode` | `MainActivity` → `VybeTheme` | System / Dark / AMOLED / Light |
| `accent` | `VybeTheme` color scheme | Accent palette |
| `layout` / `gridSize` | `LibraryScreen` | Grid vs list, column count |
| `animationsEnabled` | `VybeTheme` (reduce-motion) | Short-circuits transitions |
| `sortField` / `sortAscending` | `MediaRepository.applyQuery` | Ordering everywhere |
| `lastScanAt` | Home + Settings Library section | "Last scan" display |
| `vaultEnabled` / `vaultBiometric` / `vaultAutoLockSeconds` | `VaultScreen`, `VaultManager`, Settings → Privacy | Gate behaviour |

## Deliberately not a setting

- Frame-rate / "force HDR" toggles: the platform decides, and a switch that changes nothing
  is worse than no switch.
- Decoder selection: ExoPlayer already falls back automatically; exposing renderer names
  would be a support burden with no user benefit beyond diagnostics, which the info panel
  shows read-only.
