# M5 — Release preparation

LT8 Milestone 5. Branch `release-signing`.

## What's in place

- The release build type shrinks code and resources with R8 (`isMinifyEnabled`, `isShrinkResources`).
- Release signing reads the upload key from `keystore.properties`, then from `AKADI_*` environment variables (see `keystore.properties.example`). With neither set, `bundleRelease` still builds, but unsigned.
- `.gitignore` covers `keystore.properties`, `*.jks`, `*.keystore`, `*.p12` and `*.pfx`.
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

3. Check the version parts in `app/build.gradle.kts` (see Versioning in the README), and pass the candidate label: `-Pacn.label=rc`.
4. Build the bundle: `./gradlew clean bundleRelease -Pacn.label=rc`
5. Check the signature: `jarsigner -verify -verbose -certs app/build/outputs/bundle/release/app-release.aab`
6. Record the checksum: `Get-FileHash app/build/outputs/bundle/release/app-release.aab -Algorithm SHA256`
7. Fill in the record below. Upload only after the team approves.

## Release record

| Field | Value |
| --- | --- |
| AAB path | `app/build/outputs/bundle/release/app-release.aab` |
| SHA-256 | _(from step 6)_ |
| versionName / versionCode | `ACN.01.0.003rc` / `10003` (build with `-Pacn.label=rc`) |
| Signed by | _(certificate subject from step 5)_ |
| Release notes | Guest mode: semesters and subjects, enter and revise midterm/final grades with INC and DRP, GWA, final-grade planner, tasks with exams and quizzes, Pomodoro and stopwatch, profile settings. |
| Known issues | No sign-in or sync yet (specs baseline D1/D2). No account-deletion route (D3); Clear all data covers guest data. No reminders or dark theme. |
| Team approval to upload | _(name, date)_ |
