# Privacy and the vault threat model

## What the app collects

**Nothing leaves the device.** There is no analytics SDK, no crash reporter, no ad library
and no backend. Library data, history and settings live in a local Room database and
DataStore. `android:allowBackup="false"` and the extraction rules exclude databases,
preferences and files from cloud backup and device transfer.

Logging is deliberately minimal: playback errors log the Media3 error code and the
filename's last path segment (`…/clip.mp4`), never a full URI or a vault path.

## Vault: what it actually protects

**Storage**

- The PIN is never stored. Setup derives `HMAC-SHA256(keystoreKey, salt ‖ pin)` and stores
  only the salt and the MAC.
- The HMAC key lives in the Android Keystore (`vybe_vault_pin_key_v1`), non-exportable and
  hardware-backed where the device provides a TEE/StrongBox.
- An AES-256-GCM key (`vybe_vault_aes_key_v1`) is available for encrypting any vault
  metadata that must be at rest.
- Failed attempts are counted; after three failures the gate applies a progressive lockout
  (30 s per additional failure, capped at 15 minutes).

**What that means in practice**

| Attacker | Outcome |
|---|---|
| Someone who picks up the unlocked phone and opens the app | Blocked by the PIN gate |
| Someone who copies `vybe.db` off the device | Cannot brute-force offline without the Keystore key — the MAC is useless elsewhere |
| Malware with the app's own privileges on the unlocked device | **Can** call the Keystore; a 4–8 digit PIN is brute-forceable given unlimited attempts. Lockout slows this; it does not make it impossible |
| Anyone with root / a forensic image of the unlocked device | **Can** bypass the gate and read media files |

**Therefore:** the vault hides items from the library and gates the UI. It does **not**
encrypt media files at rest. That is stated on the vault screen and in Settings rather than
implied. If you need at-rest confidentiality for specific files, move them into an
app-private encrypted container first — a feature this build does not ship.

**Recovery:** there is none. Forgetting the PIN means clearing the vault (which deletes
the Keystore key). A recovery path that works for a legitimate user also works for an
attacker, so we chose to have none and say so up front.

## Network

- Release builds set `usesCleartextTraffic="false"` and allow only HTTPS
  (`network_security_config.xml` trusts system CAs only).
- Debug builds opt into cleartext so a local dev server on `10.0.2.2` is reachable; this
  is scoped to the `debug` source set and cannot reach a release APK.
- If network sources are added later, credentials must go to the Keystore/EncryptedPrefs —
  the codebase has no plaintext-credential path today.

## User control

- Clear watch history / favourites: Settings → Privacy (Room rows only).
- Vault: enable, set PIN, biometric toggle, auto-lock timeout, full reset.
- Uninstall removes everything: the database, DataStore and Keystore aliases.
