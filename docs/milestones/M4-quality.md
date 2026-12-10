# M4 — Quality control

LT8 Milestone 4. Branch `m4-quality`, run on 2026-12-10 against the debug build, on the API 37 Pixel 7 emulator (`Akadi_Pixel_7`).

## Checks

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

**Not applicable yet:** there's no network code, so the no-network, timeout, error-envelope and malformed-JSON checks wait for sync (specs baseline D1/D2).

**Not run:** API 26 emulator (no system image installed; it's about a 1 GB SDK download), tablet profile and a physical device.

## Defects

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

## Known issues kept

- In landscape and on wide screens, content stretches to the full width, with no maximum width.
- Notifications, Wake Lock and the focus intervals table are not built (all optional in spec v1.1).
