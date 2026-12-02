# Known limitations

Honest list, verified against the code. Anything here is either blocked by a platform API
or deliberately out of scope — none of it is presented as working in the UI.

## Platform blocks

| Item | Why | What the app does instead |
|---|---|---|
| **Audio/video delay offset** | Media3 has no per-track timing API; the only route is a custom `AudioSink`/renderer fork | Setting persists and is labelled "not applied by the current engine" |
| **Per-track subtitle delay** | Same reason — Media3 renders cues on the frame timeline | Cue offset is applied in our overlay renderer for side-loaded cues; embedded tracks are shown unshifted, and the UI says which |
| **Frame-by-frame stepping** | No supported ExoPlayer API; decoder tricks break on many devices | Not exposed |
| **True subtitle font family** | Compose text styling on embedded cues requires replacing Media3's `SubtitleView` | Size/colour/outline/background/position persist; font *family* is limited to the platform sans stack |
| **Equalizer isolation** | `android.media.audiofx` binds to an audio session; ExoPlayer does not expose its session id | Effects attach to session 0 (output mix) and the Settings copy says so |
| **Dolby Vision / HDR10+** | Requires licensed decoders and device support | `Capabilities` reports what the device actually advertises; no "HDR" badge is faked |

## Product scope

- **Casting** (Cast SDK needs a receiver app id + licensing).
- **SMB / WebDAV** (needs a real protocol data source and credential storage).
- **At-rest encryption of media** (vault gates access; it does not encrypt files).
- **Cloud sync / backup** (explicitly off: `allowBackup=false`).
- **External subtitle file picking** — the pipeline is ready, the picker is not wired, so
  no button promises it.

## Provider/device edge cases

- Some DocumentsProviders report `length()`/`lastModified()` as 0 — the UI shows "Unknown"
  rather than "0 B".
- MediaStore can return rows for files on ejected/unmounted volumes; these are marked
  `isInaccessible` on scan and shown with an "Unavailable" thumbnail.
- Deleting a MediaStore item the app does not own throws `RecoverableSecurityException` on
  API 29; the flow surfaces the system message instead of retrying blindly.
- Some devices report no `METADATA_KEY_CAPTURE_FRAMERATE`; the info panel shows "Unknown".

## Build-time caveat

The project has never been compiled in this environment (no JDK/Android SDK). Static
review and unit tests cover logic, not API signatures. See `README.md` for the exact
statement and `ci/github-actions-android.yml` for the first real build.
