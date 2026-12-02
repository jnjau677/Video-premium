# Permissions

VYBE requests the minimum needed for each capability, at the moment it is needed.

| Permission | Why | If denied |
|---|---|---|
| `READ_MEDIA_VIDEO` (API 33+) | Read indexed videos via MediaStore | Library shows empty state with a Settings shortcut; SAF folders still work |
| `READ_MEDIA_AUDIO` (API 33+) | Read indexed audio | Audio tab shows empty state |
| `READ_EXTERNAL_STORAGE` (`maxSdkVersion=32`) | Legacy equivalent on API ≤32 | Same as above |
| `POST_NOTIFICATIONS` (API 33+) | Media notification / transport controls | Playback still works; no notification controls |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Keep a MediaSession alive during background audio | Background playback unavailable |
| `USE_BIOMETRIC` | Optional vault unlock | PIN still works |

## Deliberately **not** requested

- `MANAGE_EXTERNAL_STORAGE` — not needed; scanning uses MediaStore + SAF.
- `WRITE_EXTERNAL_STORAGE` — deletes/renames go through MediaStore or the SAF provider.
- `RECORD_AUDIO`, `CAMERA`, `LOCATION`, `READ_CONTACTS`, `ACCESS_NETWORK_STATE` beyond
  Media3's own needs — never used, never declared.
- `INTERNET` is declared because Media3 and Coil are present, but the default app path is
  fully offline: no requests are made unless a future network source is configured.

## Deletion and rename semantics

- **MediaStore items**: `ContentResolver.delete/update` on our own rows. On API 30+ this
  succeeds without a permission for files the app can see; on older devices a
  `RecoverableSecurityException` is caught and surfaced as "the system denied deletion"
  rather than crashing.
- **SAF items**: `DocumentsContract.deleteDocument/renameDocument`, which the provider
  authorises because the user granted the tree.
- Every destructive action requires an explicit confirmation dialog and reports the
  outcome. There is no silent delete.

## Runtime request flow

The app checks capability, not just permission: if a permission is granted but the
provider returns nothing (e.g. external storage ejected), the UI shows the empty state with
a retry rather than an error the user cannot act on.
