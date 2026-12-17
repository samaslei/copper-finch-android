# Milestone 2 — Project Foundation

LT8 Procedure 5, step 8. Branch `feat/m2-foundation`, stacked on PR #2 (`feat/b3-home-subjects`).
Decisions follow the recommendations in `copper-finch-specs/Development/android-baseline.md`
(team approval 2026-12-10).

## Toolchain

See the Versions table in `README.md`. Application ID, namespace and `versionName` are unchanged.
Added dependencies, each needed for this milestone:

| Dependency | Why |
| --- | --- |
| Room 2.8.5 (runtime, ktx, compiler via KSP 2.3.15) | Guest data on the device (SR1, SR2) |
| Room Gradle plugin | Exports the schema to `app/schemas/` for migration tests |
| kotlinx-coroutines-test 1.9.0 | View model tests; matches the app's coroutines version |
| androidx.test ext-junit 1.3.0, runner 1.7.0, room-testing, Compose ui-test | Instrumented tests |

No network permission and no API client were added: the journey is guest-only until the
team settles how Android authenticates to the API (baseline D1, D2).

## Selected journey

**Clean launch → start a semester → add a subject → enter and save midterm and final grades → see standing and term GWA**,
all on-device.

| Layer | Implemented |
| --- | --- |
| Screens | Empty Home ("Start your semester"), New semester sheet, empty term ("No subjects … yet"), Add subject, Subjects (with Add subject button and "Start a new semester"), existing Home and Subject detail |
| States | Loading (spinner), empty (no term, no subjects), validation (blank or long name, long code, units outside 1–6, duplicate semester), failed write (snackbar "That change wasn't saved. Try again."), refused edit (archived semester), failed load (error screen) |
| State holder | `AkadiViewModel`: `state: StateFlow<AkadiUiState>`, `messages: Flow<String>`, `createTerm`, `addSubject`, `setMidterm`, `setFinal`, `resolveInc`, `setWeights`, `setDropped`, `loadSample` (debug) |
| Repository | `AkadiRepository` / `RoomAkadiRepository`: `terms`, `createTerm`, `addSubject`, `editSubject`, `resolveInc`, `loadSample` |
| Storage | Room `akadi.db` v1: `terms`, `subjects`, `subject_grades`, columns named as in db-schema v1.0.0 |
| Backend endpoints | None called yet. Rows are shaped for `POST /api/sync/{terms,subjects,subject_grades}` and the server's GWA rules |

## Tests

| Kind | Tests | Result (2026-12-10) |
| --- | --- | --- |
| JVM unit (`testDebugUnitTest`) | Grading engine, 5 vector files, B3 sample numbers, view model (loading, empty, refused, failed write, create term + add subject), row mappers (completed, in progress, INC, resolved INC 2.13 vector, DRP, weights), validation | 35 passed |
| Instrumented (`connectedDebugAndroidTest`, Pixel 7 API 37 emulator) | Repository: clean start, journey to term GWA 1.88 surviving a database reopen, one current term, refusals, INC resolution 1.85, DRP, archived lock, sample data; UI: clean launch → New semester → Add subject → subject detail | 9 passed |
| Lint (`lintDebug`) | — | 0 errors, 2 warnings (newer Compose BOM and coroutines-test available; held to keep versions matched) |

## Assumptions

- Guest-first: no sign-in or sync in this milestone; the server rules are followed so a later
  sync needs no data rewrite.
- A new semester becomes the current one, matching `POST /api/terms/<uuid>/set-current`.
- Units are whole numbers 1–6 in the form, stored as `numeric(4,2)` text ("3.00").

## Drift and risks

| Item | Detail | Follow-up |
| --- | --- | --- |
| Local-only columns | `terms.school_year_start`, `terms.semester`, `subjects.shape`, `subject_grades.inc_period` have no server column | Propose a schema migration (v1.0.3) before sync |
| INC model | App resolves only the INC period; the API still treats `inc_resolved_grade` as the subject grade | API change in `logic/grading.py` + specs (baseline D5) |
| JDK | Built and tested with Microsoft OpenJDK 17, not Oracle JDK 21/25 | Install Oracle JDK and rebuild; no code change expected |
| SDK 37 vs handout 36 | Kept for Material 3 Expressive | Confirm with instructor |
| Stacked PRs | Needs PR #1 and #2 merged first | Merge in order |
| Archive / finish semester | Locking is enforced, but there is no "Finish this semester" action yet | Milestone 3 |

## Unresolved decisions

1. Android to API authentication and real sign-in (baseline D1, D2).
2. Schema migration for the local-only columns above.
3. Fractional units (e.g. 1.5): the form allows whole numbers only.
