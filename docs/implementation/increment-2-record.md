# Increment 2 record — record progress — 2026-12-03

Built on branch `dryrun/increment-2-record-progress` from `main` at `6645746`, following the approved
[plan](increment-2-plan.md) and [screen-state map](increment-2-screen-state-map.md), bottom-up. Dates follow the
machine and emulator clocks. Sources: the [architecture](../architecture/habit-tracker-v1-architecture.md), the
[LLD](../design/habit-tracker-v1-low-level-design.md), the [prototype handoff](../prototypes/HANDOFF.md) and the
[design direction](../prototypes/notes/DESIGN.md).

## What was built

| Layer | Result |
| --- | --- |
| 1. Domain rules | `ProgressData` read model and `ProgressAssembler`: open, closed, no open period, not open now and unavailable, derived for the exact bound occurrence. |
| 2. Database and repository | No schema change (version 2). Progress update guarded by habit and `status = 'OPEN'`; `SaveProgress` runs gate, snapshot, catch-up, exact-occurrence checks and replace in one transaction; `observeProgress`; a committed rejection still signals `boundaryChanges`. |
| 3. Execution and coordination | Admission key `progress.save:{habitId}`; accepted saves run in the application scope; `ForegroundCoordinator.awaitCatchUp()` before the first read. |
| 4. ViewModels and UI | `RecordProgressViewModel` (draft under `progress.typed` and `progress.occurrenceId`), the modal sheet and discard dialog at `record-progress/{habitId}`, "Total saved" on Overview, strings. |

## Scope delivered

Record progress: S4, S25, S27, S28, S51–S53, S55–S57, S60, S61, S99–S101 and S113's screen. Overview entry and
results: S3, S24, S5, S26, S29, S54, S58, S59, S62, S102, S114, S115. Loading, read failure, no open period, not
open now, unavailable and restoration states. Habit review (S7, S112 and its Record progress button) stays a
placeholder; the return from a review entry is covered by a navigation test.

## Verification

Run from `764e0fb`, the last commit that changes the app.

| Check | Result |
| --- | --- |
| Host tests (`:app:testDebugUnitTest`) | 204 passed, 0 failed; `main` at `6645746` has 159. Increment suites: `RecordProgressViewModelTest` 20, `ProgressCoordinationTest` 8, `ProgressAssemblerTest` 8, progress scenarios in `RoomHabitRepositoryTest`. |
| API 24 (`habit_api24` AVD, SQLite 3.9.2, WAL) | 107 instrumented passed, 0 failed. |
| API 36 (Gradle Managed Device `pixel2Api36`, SQLite 3.44.3, WAL) | 107 instrumented passed, 0 failed. |
| Shared scenarios on the file-backed database | Progress replace, late and rejected saves, rollback, foreign and inactive habits, clock moved back, reopen, same balance whichever command catches up, and a late save racing catch-up on two database instances. |
| `:app:lintDebug`, `:app:assembleDebug` | Pass. 0 errors, 17 warnings and 1 hint: 14 dependency or build-tool version checks, `OldTargetApi`, `RedundantLabel`, `DataExtractionRules`, and the `TrimLambda` hint. None is in a file added by this increment. |
| Harness check (`.agents/scripts/check_harness.py`) | Static validation passes. |
| Independent check | Not run. |

### Mutation checks

Each was made in a disposable copy.

| Rule removed | Failing test |
| --- | --- |
| Save the captured occurrence (current substituted) | 5 repository tests |
| `status = 'OPEN'` in the progress update | `progressUpdateGuardsFinalizedAndForeignRows` |
| Ticker signal after a rejected save (signal only on success) | the ticker test in `ProgressCoordinationTest` |
| Restored draft keeps its saved occurrence | `aDraftRestoredAfterItsPeriodEndedStaysBoundToThatPeriod` |
| Re-settling the sheet after its rise | `RecordProgressSheetNoAnimationTest` (`afterOneFrame`) |

The first-focus fix has no separate mutation: `openingTheSheetLeavesTheKeyboardClosed` failed before it was made.

### Defects found by running the app

| Found | Cause | Fix and evidence |
| --- | --- | --- |
| The sheet could open mostly below the screen, with Save out of reach | Content grew as the sheet finished rising and it kept the old position | Re-settle after each new kind of content. Instrumented test; 16 reopenings on API 24 landed in the same place. |
| The same after process death, still present with the first fix | The stranded sheet reads current `Expanded`, target `Hidden`; the re-settle checked the target only | Check either value. With temporary logging, 9 of 10 restores on API 24 hit the state and all 9 recovered. No automated test: the timing did not reproduce under the Compose test clock. |
| On API 24 the keyboard opened over Overview and the first Back only hid it | Android 7 focuses a new window's first focusable control | The heading takes first focus. Instrumented test. This was also why two Back tests passed only on a fresh keyboard process. |
| White navigation icons on the light sheet on API 24 | API 24–25 cannot draw dark navigation icons | The sheet's window darkens the bar. Seen on API 24. |

### Device inspection

No device was attached when the work started and the creator named none. Both emulators were started for this task
and stopped afterwards: `habit_api24` (API 24, 1080×1920) and `Pixel_9_API_VanillaIceCream` (reports API 34). Clock,
font scale, animation scales, night mode and app locale were restored; the app was removed from the second.

| Check | API 24 | API 34 |
| --- | --- | --- |
| Record, lower correction, zero (card and stored row) | Seen | Record seen |
| Invalid input | `1e3` | `3.25` under `de-DE` |
| Unsaved changes: Back, Close, swipe, outside tap; Keep editing, Discard | All | Back, Keep editing |
| Process death (`am kill`, reopened from Recents, new process) | Valid draft, invalid draft, period closed while dead | Valid draft |
| Period ends with the sheet open | Seen | Seen, also with the keyboard open |
| Closed with nothing due next (Custom) | — | S61 |
| Move retained text to the current period, then save | Seen; only the new row changed | — |
| Comma-decimal locale | — | `7,5` saved and prefilled |
| Dark mode | Not available | S3, S4, S56, S61 |
| 200% font | Every control reachable by scrolling, keyboard up included | S4 |
| Accessibility tree | Controls carry text or a description | — |
| Mockup comparison (S4, S56, S61, light and dark) | — | Layout, order, copy and colour roles match |

The API 24 crash log had no `FATAL EXCEPTION`; nor did the API 34 crash log. On API 24, `am kill` needs
`--user 0`. The API 34 image is a production build, so its clock was set with `cmd alarm set-time`.

Curated images (outside the repository, to be attached to the pull request): S4 light and dark; S27; S52; S5 "Total
saved"; S56 ended on screen; S56 dark; S61 light and dark; restored invalid draft; restored after the period closed;
moved to the current period; 200% font; comma decimal saved.

## Decisions taken while building

| Decision | Where | Why |
| --- | --- | --- |
| `ModalBottomSheet` inside a `dialog` destination meets the dirty check, so decision 2 stands | `HabitTrackerNavHost` | Proved by tests and on both emulators |
| Re-settle the sheet 500 ms after each new kind of content | `RecordProgressSheet` | Works around the stranded position without replacing the component |

## Interpretations to confirm

I-1 to I-8 in the [plan](increment-2-plan.md#interpretations-added-while-building).

## Not covered

| Not covered | Note |
| --- | --- |
| Habit review and its Record progress button | Later increment |
| Notification dispatch, and the check that after-commit port calls survive a cleared ViewModel | Waits for the dispatcher |
| Manual TalkBack pass | Only the accessibility tree was read |
| Saving, failed save, read failure, no open period, not open now, unavailable on a running app | Tests only |
| A restored sheet can sit low for about half a second before it settles | Seen in the logged restores |
| With hardware-style key input (seen with `adb input text`), the closed state moves focus to the drag handle, which shows its "Drag handle" tooltip. It did not appear when the total was typed on the on-screen keyboard | It is visible in the closed-state captures made that way (S56 dark, S61); physical keyboards not tried |
| API 36 visual check | API 36 ran the instrumented suite only |

## Document corrections found

| Document and text | Kind | Where handled |
| --- | --- | --- |
| Increment 1 review: heading and paragraph said the fixes were not pushed; one retro linked to that heading | Sync correction | Own commit in this increment |
| Increment 2 screen-state map: planned test names, no device column, earlier state types | Sync correction | Same commit |
| Increment 2 plan: interpretations were not recorded | Sync correction | Same commit |

## Next increment

1. Habit review (S7, S112), including its Record progress entry and miss acknowledgement.
2. Edit and retirement.
3. Notification dispatcher and workers.
