# M4 — Quality control

LT8 Milestone 4. There were two rounds: 2026-12-10, before the app had network code, and 2026-12-19, on `ACN.01.0.008` plus the fixes found in that round.

## Round 2: 2026-12-19

### Results

| Check | How | Result |
| --- | --- | --- |
| Unit tests | `testDebugUnitTest` | 161 passed |
| Lint | `lintDebug` | No errors, 19 warnings |
| On-device tests, minimum API | Android 8.0 (API 26) emulator, 360dp wide | 53 passed |
| On-device tests, target API | Android 17 (API 37) Pixel 7 emulator | 53 passed |
| Manual run, minimum API | Every tab on API 26 | **Defect 6** found and fixed, no crash |
| Large screen | API 26 emulator set to 800 × 1280dp, then landscape | Every tab opens in portrait; Home and Schedule checked in landscape. No crash, but content stretches to the full width |
| No network | Emulator with no connection, sign-in | "Couldn't reach the sign-in service. Check your connection and try again." The email stays in the field |
| Offline, slow and refused sync | `offlineSlowOrRefusedKeepsTheRecordAndBacksItUpLater` (fake server) | The record stays on the phone, the reason shows, and the next sync sends it |
| Unauthorized | `FeedbackTest` (fake server answers 401) | The sign-in is refreshed once, then the student is asked to sign in again |
| Malformed replies | Wrong-format tests in `SyncTest`, `AuthTest` and `FeedbackTest` | **Defect 5** found and fixed |
| Denied permission | Notifications refused on API 37 | The class is still saved, nothing crashes, and the app doesn't ask again |
| Lifecycle | `SheetStateTest` | Sheets keep their record and typed text through rotation |
| Upgrade | `MigrationTest`, and the release build of 007 updated to 008 | Records kept |
| Physical devices | Two team members used the latest published build, `ACN.01.0.008`, on their own phones (reported 2026-12-20) | Redmi Note 14 4G: works well. Samsung Galaxy A25: works fine. No problems reported |

### Defects

5. **An unreadable reply counted as a finished backup.**
   - Symptom: if something other than Akadi's server answered with a success code, such as a host's own page, the app showed the records as backed up, or a feedback report as sent. The same kind of reply passed as success during sign-in.
   - Evidence before: the three wrong-format tests failed on 008. After: all pass on both emulators.
   - Root cause: a success reply without readable content was treated as empty instead of as an error.
   - Fix: `AkadiApi` and `SupabaseAuth` refuse a reply they can't read, and a backup must report one result for each record sent.
   - Records already marked by mistake are sent once more after the update (`updatingResendsARecordWronglyMarkedAsBackedUp`).
   - This was found by testing. No student has reported it.
6. **The focus clock had flat edges on Android 8.**
   - Evidence before: two sides of the circle were cut off on API 26. After: the circle is whole.
   - Root cause: Android 8 clips wrongly when the clipped layer is tilted.
   - Fix: `ShapeBadge` draws its shape instead of clipping to it.
   - Checked by eye on API 26. There's no automatic test for it.

### Remaining risks

- The physical device runs were general use, not a step-by-step script. Their Android versions weren't noted.
- Real sign-in and sync on two phones still need a manual check.
- Someone who refuses notifications isn't told that class reminders won't show.
- On a 411dp phone, the Assignment tab in the add sheet shortens to "Assig…" while Class is selected. Screen readers still get the full name.
- Wide screens have no maximum content width.

## Round 1: 2026-12-10

Branch `m4-quality`, against the debug build, on the API 37 Pixel 7 emulator (`Akadi_Pixel_7`).

### Checks

| Check | How | Result |
| --- | --- | --- |
| Small screen (≤ 360dp) | `adb shell wm density 480` (1080 px → 360dp) | **Defect 1** found and fixed |
| Large text | `adb shell settings put system font_scale 2.0` | **Defects 2 and 3** found and fixed |
| Screen reader labels | `uiautomator dump` and the Compose semantics tree | **Defect 4** found and fixed |
| Rotation | Planner target set to 2.75, then rotate to landscape | Target and screen kept |
| Process death | App in background, `adb shell am kill`, relaunch | Restored to Subject detail with the 2.75 target |
| App killed mid-session | Focus Pomodoro running, `am force-stop`, relaunch | Clock still correct (time comes from stored timestamps) |
| Empty data | Fresh install, and after Clear all data | Start screens on every tab, no crash |
| Upgrade without data loss | `MigrationTest`: version 1 database with a term, migrated to 3 and validated | Pass |
| Release build (R8) | Signed with a throwaway key, installed, core flows run | Pass, see `M5-release.md` |

**Not run in this round:** network checks, because there was no network code yet; API 26; a large screen. Round 2 covers them.

### Defects in round 1

Each defect was fixed at its root in shared code, with a regression test in `NarrowScreenTest`. Each test failed before its fix and passes after.

1. **Planner chips clipped grades at 360dp.**
   - Symptom: "2.25" showed as "2.2", which looks like a real but wrong target.
   - Root cause: `MorphChip` text with `maxLines = 1` wrapped onto a hidden second line.
   - Fix: chip labels shrink to fit (`TextAutoSize`, minimum 10sp), with slightly tighter padding. The Tasks type row wraps instead of squeezing.
   - Test: `plannerChipsFitAt360dp`, which checks that no target label has visual overflow.
2. **Sheet actions unreachable with large text.**
   - Symptom: at 2× text, the New task sheet's **Add task** button was below the screen, and the sheet couldn't scroll.
   - Fix: `AkSheet`, used by every sheet, now scrolls.
   - Test: `sheetActionsReachableWithLargeText` ("no parent layout with a Scroll" before the fix).
3. **Bottom bar labels broke mid-word with large text** ("Subjec / ts").
   - Fix: labels stay on one line and shrink to fit.
4. **Extended FABs had no accessible name.**
   - Symptom: TalkBack read "Button" for Focus, Add subject and Add task. The Material extended FAB left its text out of the merged node.
   - Fix: one shared `AkFab` sets its label as the button's description and replaces the three copies.
   - Test: the large-text test above opens the sheet through the FAB's accessible label.

### Known issues kept in round 1

- In landscape and on wide screens, content stretches to the full width, with no maximum width.
- Wake Lock and the focus intervals table are not built (optional in spec v1.1). Class reminders were added later.
