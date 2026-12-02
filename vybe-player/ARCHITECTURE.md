# Architecture

## Layers

```
ui/            Compose screens + ViewModels (no Android data APIs touched directly)
   ↓ intents / StateFlow
playback/      PlayerController (single source of truth), MediaSessionService, Equalizer
   ↓
data/          MediaRepository, PlaylistRepository, VaultManager, SettingsRepository
   ↓
db/ + media/   Room DAOs/entities, MediaStore + SAF scanning, MetadataProbe
```

Dependencies point downward only. `ui` never imports `ExoPlayer`; `data` never imports
Compose. Hilt wires the graph in `di/AppModule.kt`.

## Why the player is a process singleton

`SinglePlayer` owns exactly one `ExoPlayer`, created lazily and released by the
`MediaSessionService`. Every screen reads it through `PlayerController`.

The alternative — a player per screen or per ViewModel — is the most common way Android
media apps end up with two audio streams playing and leaked video surfaces. It is also why
the `PlayerController.state` snapshot exists: the UI projects engine truth
(`isPlaying`, `playWhenReady`, `playbackState`, buffered position) instead of keeping its
own copy of "am I playing". That specific bug (UI flag drifting from the engine after
audio-focus loss or headphone unplug) is designed out rather than patched.

## Playback flow

1. `PlayerViewModel.prepareIfNeeded()` resolves the queue from ids, reads the resume point
   from `playback_state`, and calls `PlayerController.playQueue`.
2. `PlayerController` builds `MediaItem`s (with subtitle configurations), applies
   repeat/shuffle/speed from settings, `prepare()`s and starts.
3. A single `Player.Listener` publishes every state change into `_state`. There is no
   polling loop and no per-frame recomposition of the tree.
4. `persistCurrent()` throttles progress writes to ≤1 per 3 s and marks completion at 95%.
5. Leaving the screen persists immediately; the service keeps the session alive so audio
   continues and the notification stays truthful.

## Media discovery

- **MediaStore** for scoped, system-indexed media (no broad storage permission).
- **SAF trees** for anything the system does not index; grants are persisted at pick time.
- Scanning is identical for both: produce `MediaEntity` candidates, then upsert only rows
  whose *signature* (size, modified time, folder, accessibility) changed. Files that
  vanish are removed; files that became unreadable are marked `isInaccessible` and kept,
  so a permission blip never destroys playlist membership or watch history.
- Metadata (codecs, frame rate, embedded subs) is probed lazily by `MetadataProbe` for the
  info panel — never guessed from the file name and never computed during list scrolling.

## Database

Room, `exportSchema = true` (commit `app/schemas`). Five tables: `media_items`,
`playback_state`, `playlists`, `playlist_items`, `excluded_folders`. Foreign keys cascade
so deleting media cannot orphan playlist rows. No `fallbackToDestructiveMigration` — a
schema change must ship a `Migration` and a test.

## Threading

- All Room and content-resolver work is on `Dispatchers.IO` (injected as `@IoDispatcher`
  so tests can substitute).
- Compose reads `StateFlow` via `collectAsStateWithLifecycle`.
- `ScanWorker` runs long scans under WorkManager with exponential backoff and a 3-attempt
  cap, so a revoked grant cannot spin forever.

## State that must survive

| State | Mechanism |
|---|---|
| Settings | DataStore (single source, clamped on read) |
| Watch progress | Room `playback_state`, cascade-deleted with the media |
| Player queue | `PlayerRoute(queueIds)` + `PlayerController.currentQueue` |
| Screen scroll/selection | Nav back-stack save/restore per tab |
| Vault unlock | in-memory flag only, cleared on process death by design |
