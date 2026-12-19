# M3 — Application development

LT8 Milestone 3. This record was written on 2026-12-19, after the work was merged, against version `ACN.01.0.008` plus the fixes listed in `M4-quality.md`.

## The journey

**Clean launch → start a semester → add a subject → enter grades → see the term GWA → sign in → the records are backed up and come back on another phone.**

The GWA is worked out on the phone, so everything up to signing in works offline and without an account.

| Step | Screen | Code |
| --- | --- | --- |
| Clean launch, guide or skip | Welcome, guide | `ui/screens/start/` |
| Start a semester | New semester sheet | `ui/screens/start/StartScreens.kt` |
| Add a subject | Add subject | `ui/screens/addsubject/AddSubjectScreen.kt` |
| Enter grades or scores | Subject | `ui/screens/subject/` |
| See the GWA and what's needed | Home, Subjects | `ui/screens/home/`, `ui/screens/subjects/` |
| Sign in with an emailed code | Profile, sign-in sheet | `ui/screens/profile/SignInSheet.kt` |
| Back up and restore | Profile | `data/sync/Sync.kt` |

Schedule, Focus, reminders, feedback and account deletion were added in the same milestone. Each has its own issue and pull request.

## States

| State | What the student sees | Checked by |
| --- | --- | --- |
| Loading | A spinner until the records are read; "Syncing…" while backing up | `AkadiStateTest`, code review |
| Empty | Home offers to start a semester; lists say what to add | `LaunchTest.cleanLaunchToFirstSubject`, `cleanStartHasNoTerm` |
| Invalid input | The form names the problem, such as a blank name or a duplicate semester | `ValidationTest`, `duplicateTermAndInvalidSubjectAreRefused` |
| Failed save | "That change wasn't saved. Try again." | `AkadiStateTest` |
| Failed request | The reason shows on Profile or in the sheet, and the record stays on the phone | `SyncTest`, `AuthTest`, `FeedbackTest` |
| Retry | Sync now, and automatic sync after changes and on return; a failed report keeps its text | `offlineSlowOrRefusedKeepsTheRecordAndBacksItUpLater`, `FeedbackSheetTest` |
| Accessibility | Labelled controls, text size and high contrast settings, status read aloud | `NarrowScreenTest`, `HighContrastTest` |

## Data functions and endpoints

| Function | Endpoint |
| --- | --- |
| `SupabaseAuth` (request code, verify code, refresh, sign out) | Supabase Auth: `otp`, `verify`, `token?grant_type=refresh_token`, `logout` |
| `Sync` (push and pull) | `POST` and `GET /api/sync/<table>` |
| `deleteAccount` | `POST /api/account/delete` |
| Feedback | `POST /api/feedback` |

The contracts are in `copper-finch-specs/Design/api/api-reference.md`. The app sends the student's own sign-in token with each API call. It holds no proxy key and no service key.

## Tests

| Kind | Where | What it covers |
| --- | --- | --- |
| Unit | `app/src/test` | Grading rules and shared vectors, validation, sync rows, sign-in replies, reminders, schedule rules |
| On-device | `app/src/androidTest` | Launch to first subject, GWA surviving a restart, database upgrades, two phones syncing, consent, feedback, narrow screens |

The totals and results are in `M4-quality.md`. The sync tests use a fake server, so they never touch real accounts.

## Unresolved

1. Sign-in and sync with a real account on two phones still need a manual check by the team.
2. There's no data export in the app.
3. The focus chime only plays while the Focus screen is open.
