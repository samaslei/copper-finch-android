# copper-finch-android
The Android application for Copper Finch (**Akadi: Student Hub**).

Kotlin + Jetpack Compose, Material 3. Application ID `com.akadi.studenthub`.

## Requirements

- JDK 17 (`winget install Microsoft.OpenJDK.17`) with `JAVA_HOME` set
- Android Studio (or the SDK command-line tools) with **Android API 37.2**
- `local.properties` pointing at your SDK (Android Studio writes it for you):

  ```
  sdk.dir=C\:/Users/<you>/AppData/Local/Android/Sdk
  ```

## Build and test

```
./gradlew testDebugUnitTest   # grading engine + shared vectors
./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
./gradlew lintDebug
```

## Layout

| Path | What |
| --- | --- |
| `ui/theme/Tokens.kt` | `--cf-*` design tokens from `copper-finch-specs/Design/UI/UX/design-system.md` |
| `ui/theme/Palette.kt` | B3 "Shape library" colors (approved mockup) |
| `ui/theme/Theme.kt` | Material 3 color scheme, type scale and shapes; Bricolage Grotesque (display) and Figtree (body) |
| `ui/shapes/` | Each subject's shape and colors, built on Material 3 `MaterialShapes` |
| `ui/navigation/` | Five top-level destinations: Home, Subjects, Focus, Tasks, Profile |
| `ui/screens/` | Home, Subjects and Subject detail; the rest are placeholders for now |
| `data/` | Subject and term models, guest sample data, in-memory view model |
| `res/font/`, `licenses/fonts/` | Variable fonts from google/fonts and their SIL Open Font License 1.1 texts |
| `grading/` | Offline grading engine for guests (1.00–5.00 scale, GWA, needed grade, standing) |
| `src/test/resources/grading-vectors/` | Shared grading vectors, also used by the Python API |

## Grading rules in this build

- Default midterm/final weights are **40/60** (`PH_STANDARD_1_5` in the specs schema).
- INC **lapse to 5.00 is off** by default (`IncLapse.Disabled`) until the specs define its
  trigger, student notice and correction path (business logic v1.1, rule 6).
  The engine still implements it so the shared vectors pass.
- Guest data is excluded from Android cloud backup and device transfer because grades are
  sensitive personal information.

## Commits

Follow `copper-finch-specs/Deployment/git-guidelines.md`:
`copper-finch-app/<feature>: Imperative summary` (50 characters or fewer).
