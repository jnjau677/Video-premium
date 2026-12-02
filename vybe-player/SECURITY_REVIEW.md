# Security & stability review

Adversarial pass over the code as written. Each entry: what I looked for, what I found,
what was changed. Findings are only marked *fixed* when the fix is in this tree.

Environment note: this review is **static** (no JDK/Android SDK available). Dynamic
findings — real ANRs, decoder crashes on specific files — require the CI build and a
device; `LIMITATIONS.md` records those as unverified rather than passed.

## 1. Standalone players / duplicate playback

**Looked for:** more than one `ExoPlayer` construction site.
**Found:** exactly one (`SinglePlayer`), injected as a `@Singleton`. Screens receive it via
`PlayerController`; no screen builds its own.
**Fixed/verified:** `grep -c "ExoPlayer.Builder"` → 1.

## 2. Lifecycle leaks

| Risk | Status |
|---|---|
| Player released on every screen exit | Avoided: the session service owns it for the process lifetime; `PlayerController` never calls `release()` |
| `MediaMetadataRetriever` leaked on probe failure | Fixed: `runCatching { release() }` in `finally` |
| `MediaExtractor` leaked | Fixed: released in `finally` on every path |
| Audio effects leaked | Fixed: `EqualizerController.release()`; effects are process-scoped and probed once |
| Bitmap/thumbnail memory | Bounded: Coil memory cache 15%, disk cache 256 MB |
| Coroutine scopes outliving the VM | `viewModelScope` everywhere except `PlayerController`'s own scope, which is process-scoped by design |

## 3. Vault bypass

**Looked for:** any path to vaulted rows that skips the gate.

| Vector | Finding | Action |
|---|---|---|
| Library/home rails | Initially **open**: vault membership was a flag but queries returned everything | **Fixed**: every library-facing DAO query now has `isVaulted = 0`; vault rows are only reachable through `observeVaulted()` behind the gate |
| Playing a vaulted file from a stale queue | Initially **open**: a queue built before vaulting would still play it | **Fixed**: `playQueue` filters `isVaulted` items (defence in depth) |
| Unlock flag surviving process death | Would have been a bypass if persisted | **Fixed**: unlock state is in-memory only; killing the app re-locks |
| Brute force | 4–8 digit PIN | Progressive lockout after 3 failures (30 s → 15 min cap), attempt counter persisted |
| Offline attack with a DB copy | MAC keyed by non-exportable Keystore secret | Salted HMAC-SHA256; a stolen DB is useless without the device |
| PIN in plaintext | — | Never stored; instrumented test asserts preferences contain no PIN |
| Constant-time comparison | — | Implemented and unit-tested (early-exit compare would leak a prefix) |

**Residual risk, stated not hidden:** an attacker with the unlocked device and the app's
privileges can call the Keystore and brute-force a short PIN. Lockout slows this; nothing
short of a longer passphrase or hardware attestation makes it infeasible. Vault membership
also does **not** encrypt the media bytes — see `PRIVACY.md`.

## 4. Untrusted intents and URIs

**Found:** the manifest declared a `VIEW` filter for `video/*`/`audio/*` while nothing
consumed `intent.data` safely.
**Fixed:** `MainActivity.handleViewIntent` requires `ACTION_VIEW`, a `content`/`file`
scheme, and a resolved MIME type of `video/*` or `audio/*`; anything else is dropped. It
never takes a *persistable* grant from an untrusted sender.

Also checked: no `intent.data!!`; every URI parse is wrapped in `runCatching`; SAF grants
are taken with `FLAG_GRANT_READ_URI_PERMISSION` only.

## 5. Storage / path safety

- No `MANAGE_EXTERNAL_STORAGE`, no `WRITE_EXTERNAL_STORAGE`, no `getExternalStorageDirectory`.
- Deletes go through `ContentResolver.delete`/`DocumentsContract.deleteDocument`; the app
  cannot touch files it was not granted.
- The scanner caps traversal depth (24) so a hostile tree cannot cause unbounded recursion.
- File-name validation on rename rejects `/` and NUL (path-injection guard).
- `network_security_config` forbids cleartext in release; debug-only overlay enables it.

## 6. Database consistency

- Foreign keys with `ON DELETE CASCADE` on `playlist_items` and `playback_state`, so
  removing media cannot orphan rows or leave a playlist pointing at nothing.
- `reorder` is transactional and renumbers 0..n-1; a partial failure cannot interleave.
- No `fallbackToDestructiveMigration`: a schema change without a migration fails loudly
  instead of silently deleting the user's history.
- Unique index on playlist name and media URI prevents duplicate rows.

## 7. Null / malformed input

- `MetadataProbe` returns an empty `Info` on any failure — malformed files cannot crash
  the library or the info panel.
- `Fmt` never divides by zero and never prints `NaN` (unit-tested).
- Settings reads clamp every value (unit-tested), so corrupt DataStore cannot produce a
  0×-speed player.
- `playQueue`/`seekTo` coerce indices and positions; empty queues are no-ops.

## 8. Playback recovery

- `PlaybackException` is classified: I/O and HTTP failures are retryable, decoder/format
  failures are not, and the UI only offers Retry when it can help.
- The service never throws on a bad file; it logs the error code and keeps the session.
- `onTaskRemoved` stops the service when nothing is playing, preventing a zombie
  notification.

## 9. Accessibility

- Every icon-only control has `contentDescription` or an exposed label.
- Touch targets are ≥48 dp (Material defaults).
- The player's seek bar is a Material `Slider` (keyboard/switch accessible), not a bare
  pointer-input box.
- Reduce-motion: `MotionPolicy` short-circuits animation durations.
- Contrast: text tokens are ≥ 4.5:1 on their surfaces in both themes (AMOLED uses #F7F7F8
  on #000000; secondary #A9A9B2 on #0A0A0B).

## 10. Things I could not verify here

- Actual decode of every codec on every device.
- Keystore behaviour on devices without a TEE (test provided, must run on hardware).
- ANR risk during very large scans (bounded by WorkManager + `@IoDispatcher`, but
  unmeasured).
- Whether OEM battery managers kill the media service (a real-world support issue).

These are the first items to run through the CI build and a device matrix in `RELEASE.md`.
