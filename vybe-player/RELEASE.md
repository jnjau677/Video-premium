# Release checklist

## Signing

`app/build.gradle.kts` reads an optional `keystore.properties` at the repository root:

```properties
storeFile=/absolute/path/to/release.jks
storePassword=…
keyAlias=vybe
keyPassword=…
```

- If the file is absent, `assembleRelease` produces an **unsigned** APK (it does not
  silently fall back to a debug key, which would be unshippable and misleading).
- Keep the keystore out of git (`.gitignore` covers `*.keystore`, `*.jks`,
  `keystore.properties`).
- In CI, materialise the keystore from a secret:

```bash
echo "$KEYSTORE_B64" | base64 -d > release.jks
printf 'storeFile=%s\nstorePassword=%s\nkeyAlias=%s\nkeyPassword=%s\n' \
  "$PWD/release.jks" "$STORE_PASS" "$KEY_ALIAS" "$KEY_PASS" > keystore.properties
```

## Versioning

`versionCode` / `versionName` in `app/build.gradle.kts`. Bump `versionCode` for every
upload. Room schema changes require a `Migration` + migration test (`exportSchema = true`,
schemas committed under `app/schemas`).

## Pre-flight

```bash
./gradlew lintDebug            # gate: abortOnError = true
./gradlew testDebugUnitTest
./gradlew connectedDebugAndroidTest
./gradlew assembleRelease
```

## Play Store data-safety answers (accurate for this build)

- No data collected, no data shared, no advertising ID.
- No analytics or crash SDK bundled.
- Media access is local-only; nothing is uploaded.
- Vault PIN is not transmitted or stored.

## Device matrix worth testing manually

- Android 8 (API 26): no PiP auto-enter, no `READ_MEDIA_*` — legacy permission path.
- Android 11: `RecoverableSecurityException` on delete of non-owned MediaStore rows.
- Android 13+: notification permission prompt; media permissions split by type.
- Android 14/15: foreground service type declared; `POST_NOTIFICATIONS` denial path.
- A device with no TEE and one with StrongBox: both must accept the Keystore HMAC.
- A large library (5k+ items): thumbnail cache bounded at 256 MB, scan incremental.
