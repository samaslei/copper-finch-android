# M5 — Release preparation

LT8 Milestone 5. Branch `release-signing`.

## What's in place

- The release build type shrinks code and resources with R8 (`isMinifyEnabled`, `isShrinkResources`).
- Release signing reads the upload key from `keystore.properties`, then from `AKADI_*` environment variables (see `keystore.properties.example`). With neither set, `bundleRelease` still builds, but unsigned.
- `.gitignore` covers `keystore.properties`, `*.jks`, `*.keystore`, `*.p12`, `*.pfx` and `*.pem`.
- **Checked with a throwaway PKCS#12 key**, created outside the repository and deleted afterwards:
  - `bundleRelease` and `assembleRelease` built, and the signatures verified (`jarsigner -verify`, `apksigner verify`).
  - The minified APK installed on the API 37 emulator. Creating a semester, running a focus session and adding a deadline all worked, and the data was still there after a force-stop.

## Steps for the real build (team member who holds the key)

1. Keep `release-key.p12` outside the repository. Don't send it or its passwords through chat or email.
2. Set the credentials for this shell only:

   ```powershell
   $env:AKADI_STORE_FILE = "C:\secure\release-key.p12"
   $env:AKADI_KEY_ALIAS = "<alias>"
   $env:AKADI_STORE_PASSWORD = Read-Host "Store password"
   $env:AKADI_KEY_PASSWORD = Read-Host "Key password"
   ```

3. Check the version parts in `app/build.gradle.kts` (see Versioning in the README). For a test candidate, add a label such as `-Pacn.label=rc`.
4. Build the bundle: `./gradlew clean bundleRelease`
5. Check the signature: `jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab`
6. Record the checksum: `Get-FileHash app/build/outputs/bundle/release/app-release.aab -Algorithm SHA256`
7. Fill in the record below. Upload only after the team approves.

## Release record

| Field | Value |
| --- | --- |
| versionName / versionCode | `ACN.01.0.008` / `10008` |
| Source | Tag `ACN.01.0.008`, commit `18d7c2b` |
| AAB path | `app/build/outputs/bundle/release/app-release.aab` |
| AAB SHA-256 | `84d0807dcac55e5c3eff21cca5168065cb99bd94ebc4772559794f99306bc62e` |
| APK SHA-256 | `f0d9bcdec3cb244073e6164a8764901efe11a5543387ce34834344e2bf95b19d` |
| Signed by | CN=Akadi, OU=Copper Finch |
| Certificate SHA-256 | `0db262454b13e3f9f000a608484980da211c933c45df2e3b74ae705e505f0e9e` |
| Release notes | `copper-finch-specs/Deployment/releases/ACN/ACN.01.0.008.md` |
| GitHub release | [ACN.01.0.008](https://github.com/samaslei/copper-finch-android/releases/tag/ACN.01.0.008) |
| Google Play | Not uploaded |
| Team approval to upload | _(name, date)_ |

The key is the team's own and stays outside the repository. Its passwords aren't written in any file here.

**Checked:**
- The AAB's signature, version, SDK levels and source commit.
- `upload_certificate.pem` was exported on 2026-12-20 and its SHA-256 matches the certificate that signed the AAB. It's kept with the key, outside the repository. To export it again, the key holder runs this and types the password when asked:

  ```powershell
  keytool -exportcert -rfc -keystore C:\secure\release-key.p12 -storetype PKCS12 -alias akadi -file C:\secure\upload_certificate.pem
  ```

- The release APK updated 007 to 008 on an emulator. The records were kept and every tab opened.
- An app built from the AAB itself was not installed.

**Known issues in 008:**
- An unreadable server reply can be taken as a finished backup, and the focus clock has flat edges on Android 8. Both are fixed after 008 (defects 5 and 6 in `M4-quality.md`) and need a new release.
- There's no data export in the app.
- The focus chime only plays while the Focus screen is open.

**Still open:**
- The team decides whether and when to upload to Google Play.
