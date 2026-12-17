# copper-finch-android
The Android application for Copper Finch (**Akadi: Student Hub**).

Kotlin + Jetpack Compose, Material 3. Application ID and namespace `com.akadi.studenthub`.

## Versions

| Item | Version | Notes |
| --- | --- | --- |
| Application ID / namespace | `com.akadi.studenthub` | Do not change; it is the Play identity |
| `versionName` / `versionCode` | `ACN.01.0.001` / `1` | Format from `copper-finch-specs/Deployment/git-guidelines.md` |
| `minSdk` | 26 (Android 8.0) | Same as the LT8 handout |
| `targetSdk` | 37 | Handout says 36; see below |
| `compileSdk` | 37.2 | Handout says 36; see below |
| JDK | 17 or newer (21 or 25 recommended) | Bytecode targets Java 17 |
| Gradle (wrapper) | 9.9.3 | Pinned in `gradle/wrapper/gradle-wrapper.properties` |
| Android Gradle Plugin | 9.5.3 | Built-in Kotlin support |
| Kotlin | 2.5.0 | |
| KSP | 2.3.15 | Room's annotation processor |
| Compose BOM | 2026.11.01 | Material 3 1.5 (Expressive shapes) |
| Room | 2.8.5 | On-device guest data |

**Why SDK 37 and not 36:** the Compose BOM in use needs `compileSdk` 37.1 or newer for
Material 3 Expressive (the B3 shapes). Dropping to 36 means an older BOM without those shapes.
Google Play only sets a minimum target level, so 37 also meets it.

**JDK:** the handout asks for Oracle JDK 25 (or 21). Any JDK 17+ builds this project; set
`JAVA_HOME` and Android Studio's *Gradle JDK* to the same one.

## Requirements

- A JDK as above with `JAVA_HOME` set
- Android Studio (or the SDK command-line tools) with **Android API 37.2**
- `local.properties` pointing at your SDK (Android Studio writes it for you):

  ```
  sdk.dir=C\:/Users/<you>/AppData/Local/Android/Sdk
  ```

No secrets are needed to build or test. Signing keys (`*.p12`, `*.jks`, `*.keystore`,
`keystore.properties`) are ignored by git and must never be committed.

## Build and test

```
./gradlew testDebugUnitTest          # JVM: grading engine, vectors, mappers, validation, view model
./gradlew connectedDebugAndroidTest  # emulator/device: Room repository + clean-launch UI journey
./gradlew assembleDebug              # app/build/outputs/apk/debug/app-debug.apk
./gradlew lintDebug
```

Debug builds show **Load sample semesters** on the empty Home screen to fill the app with the
B3 mockup data. Release builds start empty.

## Sign-in

Profile → **Sign in with email** uses Supabase Auth email one-time codes. A build needs the project URL
and its publishable key, passed as Gradle properties or environment variables (never committed):

```powershell
./gradlew installDebug -Pakadi.supabaseUrl=https://<project>.supabase.co -Pakadi.supabaseKey=sb_publishable_...
```

or `AKADI_SUPABASE_URL` / `AKADI_SUPABASE_KEY`. Without them the app stays guest-only and says so. The
session is encrypted with an Android Keystore key (`data/auth/Account.kt`) and refreshed before it expires;
app backups are off, so it never leaves the device. Email OTP must be turned on in the Supabase dashboard.

## Sync

Signed in, the app backs records up to the Copper Finch API and keeps them in sync (`data/sync/`). Set the API
URL with `-Pakadi.apiUrl=https://…` or `AKADI_API_URL`. Sync runs at app start, right after sign-in and on
Profile → **Sync now**: it pushes rows changed since the last push (terms, subjects, grades, work items,
focus sessions, parents first), then pulls the server's changes with its `since`/`after` cursor. The newer
`updated_at` wins. Columns the server doesn't have (subject shape, term year and semester, INC period, focus
resume time) stay on the phone, and are derived for rows the phone hasn't seen. Guest records and each account's records live in separate databases (`data/Spaces.kt`:
`akadi.db` for the guest, `akadi-<user id>.db` per account, each with its own sync state), so signing in
never uploads or merges guest records: the app switches to the account's space, and signing out brings
the guest's records back.

Server changes ship first: run the schema migration in Supabase, deploy the API, then release the app.
If the app is still newer than the server, sync doesn't fail. Records the server can't take yet (a table
it doesn't have, or a column it refuses) wait on the phone, Profile says how many, and they back up in
full once the server is updated. Profile → **Delete account…** deletes the account and
its backup through `POST /api/account/delete`, then clears the phone.

## Versioning

Builds follow the specs git guidelines (`Deployment/git-guidelines.md`, Part 2): `ACN.0X.Y.00Z`.
The parts live at the top of `app/build.gradle.kts`.

- `00Z` (Patch) is the weekly build. It goes up by one for each ISO week with commits, counted from
  the week of the first commit (2026-W46 = `001`). Raise it in the first commit of a new week.
- `Y` (Minor) opens a maintenance lifecycle after a production release and resets `00Z` to `001`.
- `0X` (Major) starts a new approved requirements cycle and resets `Y` and `00Z`.
- `versionCode` is `0X × 10000 + Y × 1000 + 00Z`, so it always increases.
- Release-testing candidates add a label: `./gradlew bundleRelease -Pacn.label=rc` gives
  `ACN.01.0.003rc`. Use `a`, `b` or `rc`, then `a2`, `rc2` … for corrected candidates.
- Weekly tags (`ACN.01.0.001` …) mark the last commit of each finished ISO week. They're cut on
  Friday from 5:00 PM and never moved.

## Release

`./gradlew bundleRelease` signs with the team's upload key when one is configured, and builds
unsigned otherwise. Credentials come from a git-ignored `keystore.properties` (copy
`keystore.properties.example`) or the `AKADI_STORE_FILE`, `AKADI_STORE_PASSWORD`,
`AKADI_KEY_ALIAS` and `AKADI_KEY_PASSWORD` environment variables. Never commit the key or its
passwords, and don't upload a build without team approval. Steps and the release record are in
`docs/milestones/M5-release.md`.

## Layout

| Path | What |
| --- | --- |
| `AkadiApplication.kt` | App container: one Room database and repository |
| `data/AkadiViewModel.kt` | Screen state (`Loading` / `Ready` / `Failed`) and write actions; refusals go to a snackbar |
| `data/AkadiRepository.kt`, `RoomAkadiRepository.kt`, `SpaceRepository.kt`, `Spaces.kt` | Records (terms, subjects, grades, work items, focus sessions, class times), one space for the guest and one per account |
| `data/local/` | Room tables mirroring the server's `terms`, `subjects`, `subject_grades`, `work_items`, `focus_sessions` (schemas and migrations in `app/schemas/`) |
| `data/WorkItems.kt`, `Focus.kt`, `Settings.kt` | Tasks and exam rules, focus timing, saved preferences |
| `data/Validation.kt` | Add subject and new term rules |
| `data/Models.kt`, `SampleData.kt` | App models and the B3 sample data |
| `grading/` | Offline grading engine (1.00–5.00 scale, GWA, needed grade, standing) |
| `ui/theme/` | B3 palette, Material 3 scheme, Bricolage Grotesque + Figtree |
| `ui/shapes/` | Each subject's shape and colors, built on Material 3 `MaterialShapes` |
| `ui/navigation/` | Five tabs plus Add subject and Subject detail routes |
| `ui/screens/start/` | Loading, empty and error states; New semester sheet |
| `ui/screens/addsubject/` | Add subject form |
| `ui/screens/` (home, subjects, subject, tasks, focus, profile) | One package per screen |
| `res/font/`, `licenses/fonts/` | Variable fonts from google/fonts and their SIL Open Font License 1.1 texts |
| `src/test/resources/grading-vectors/` | Grading vectors from samaslei/Akadi-student-hub (not yet shared with the API; see specs baseline D8) |
| `docs/milestones/` | LT8 milestone records |

## Grading and storage rules in this build

- Default midterm/final weights are **40/60** (`PH_STANDARD_1_5` in the specs schema).
- A subject's grade row is `completed` once both periods have a grade, so the server's GWA
  rules count the same subjects the app does.
- INC is stored as `grade_status = inc` with the INC period left empty; resolving it fills
  `inc_resolved_grade`, which replaces only that period. INC can still be resolved in an
  archived semester; every other edit there is refused.
- INC **lapse to 5.00 is off** (`IncLapse.Disabled`) until the specs define its trigger,
  student notice and correction path (business logic v1.1, rule 6).
- Guest data stays on the device and is excluded from Android cloud backup and device
  transfer because grades are sensitive personal information.

## Commits

Follow `copper-finch-specs/Deployment/git-guidelines.md`:
`copper-finch-app/<feature>: Imperative summary` (50 characters or fewer).
