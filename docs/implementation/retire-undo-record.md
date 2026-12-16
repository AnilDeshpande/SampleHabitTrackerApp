# Increment record — Retire a habit with Undo — 2026-12-16

## What was built

| Layer | Result |
| --- | --- |
| Domain | Remaining seconds round up and clamp at zero. |
| Database and repository | Confirmation catches up before freezing, sets the ten-second deadline and suppresses the habit's unsent events; Undo conditionally restores before catch-up. The overview reads a retired count with its snapshot. |
| Coordination | Independent per-habit Confirm and Undo keys; committed boundary changes re-arm the existing ticker. |
| UI | Card action, confirmation dialog, persisted-deadline countdown and Undo, retired empty copy, D10 failures and retry. |

## Scope delivered

S76–S80 and S84. Retired habits remains a placeholder; S81–S83, S85–S87, S108–S111, notification posting and Android cancellation remain deferred. No schema, dependency, SDK or Gradle change.

## Verification

| Check | Result |
| --- | --- |
| Host | `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:pixel2Api36DebugAndroidTest`: 186 host tests passed; assemble passed. The later removal of the unused placeholder string was followed by assemble and lint. |
| API 24 | `habit_api24`, emulator-5556, API 24, SQLite 3.9.2, WAL: 42 SQL-facing tests passed, including shared file-backed scenarios. One earlier completed run failed at test-class initialization (incorrect return type), fixed before the passing focused and final runs. One earlier install attempt was interrupted before tests. |
| API 36 | `pixel2Api36`, managed emulator-5556 (serial reused after API 24 stopped), API 36, SQLite 3.44.3, WAL: full suite 92 passed. Focused UI suite 21 passed after visual fixes. |
| Lint | 0 errors, 17 warnings, 1 hint. Existing warnings: target API 36 (1), redundant label (1), newer Gradle/AGP (2), Compose BOM/lifecycle updates (5), newer Kotlin/Hilt/Robolectric/MockK (7), backup configuration (1); hint is the existing `trim` lambda. They are outside this slice; no SDK, dependency or manifest changes were authorized. |
| Mutations | Disposable copies: rounding down instead of up failed at 8,001 ms; catch-up before conditional restore failed the elapsed-period finalization assertion; aliasing Undo to the Confirm key failed admission; suppressing the confirm-error state failed the explicit dialog-error assertion. Baselines and restored tests passed. |
| Independent check | Not run. The separate reviewer owns independent review. |

The deadline test uses two file-backed database instances on IO threads at the deadline and checks the persisted outcome; it does not establish the exact lock-wait interleaving. The strengthened unsent-event assertions ran in the final API 24 suite.

### Device inspection

The creator's API 34 emulator-5554 was untouched. The builder started API 24 in Herdr terminal t3t and the Pixel 2 API 36 AVD in t3v (emulator-5558 for captures); both were stopped. API 36 settings were restored to their original animation scales (0), font scale (1.0) and night mode (yes). Captures were read on the smallest-screen tier and remain local:

- S76 active card, light; S76 active card, dark; S76 active card at 200% text, light.
- S77 confirmation, light; S77 confirmation, dark.
- S78 pending and countdown, light; S78 pending and countdown, dark.
- S80 retirement complete, light; S80 retirement complete, dark.

Compared with the approved interpretation, the real captures use a fresh 0-point, 10-minute habit without a prior result instead of the illustrated 10-point, 15-minute history; Android uses 12-hour time and three-button system navigation, and the native dialog typography/spacing differs. The large-text capture is scrolled and shows the persistent Create action, unlike the mockup crop. The light S76 capture briefly includes the existing “Habit saved” snackbar. During inspection an 11-second initial countdown and two actions sharing a 200% row were found and corrected; regression tests cover the clock sample and row positions. A nested dialog scrim was replaced with a single destination window. The app log had no fatal exception or app ANR. No new restorable input was added, so the capture rule does not require a process-death image; the rebuilt countdown is tested against an advanced clock. TalkBack and physical rotation were not manually exercised.

## Decisions taken while building

| Decision | Where | Why |
| --- | --- | --- |
| D1–D9 | Approved plan and map, 2026-12-16 | Creator-approved slice and lead-owned engineering details. |
| D10 | Plan and map, creator, 2026-12-16 | Keep failed confirmation or Undo retryable; show read failure with Retry and Cancel. |

## Interpretations to confirm

None identified beyond the recorded design interpretation and D1–D10.

## Not covered

The device race test proves the deadline result, not a forced gate-wait trace. Android notification cancellation, late-Undo messaging, multiple-pending visual coverage and retired-history screens are deferred. Review round 1 completed against `96cbff3`; F-01 is addressed by `c40c0fb`. At `69bb088`, hosted host and API 34 jobs passed, while the API 24 runner failed before test execution during emulator installation; details are below. Graphify's code graph was refreshed; semantic document extraction was not.

## Document corrections found

| Document | Kind | Where handled |
| --- | --- | --- |
| Plan and screen-state map: failure recovery was silent | Creator decision | D10 documentation commit. |

## Next increment

Retired list and read-only history, with the other deferred states planned separately.

## Review round 1

Reviewer: `sample-habit-tracker/reviewer`, Claude Sonnet 5.5, high. Review posted as GitHub review 6366328441 (`COMMENT`) against `96cbff375b2e8e85d40c302ce274a9a602a210b9`. The creator's Critical/High-only decision (2026-12-16) applies to this round.

| Finding | Severity / merge impact | Outcome | Evidence |
| --- | --- | --- | --- |
| [F-01](https://github.com/AnilDeshpande/SampleHabitTrackerApp/pull/14#discussion_r4942003006) | High / blocks merge | Fixed in `c40c0fb1d84402d739c48938c02ad355d2720cff`; test lifecycle stabilization in `1b4f389f97e75c20b746d077112f29a7543ee8b2`. The dialog is height-bounded; title, body and failure text scroll above the action row. | `RetirementDialogLayoutTest.actionsStayVisibleAndContentScrollsAt200PercentInBothOrientations`: 8 cases on `pixel2Api36` at font scale 2.0; Cancel and Retire each remain at least 48dp, displayed, clickable and on-screen. Scrolling leaves their positions fixed. Full API 36 suite: 93 passed. Captures: landscape 200% long name; portrait 200% long name with confirm failure. |
| F-02 | Medium / not merge-blocking | Deferred by the creator's Critical/High-only decision. | No code change. |
| F-03 | Medium / not merge-blocking | Deferred by the creator's Critical/High-only decision. | No code change. |
| F-04 | Low / not merge-blocking | Deferred by the creator's Critical/High-only decision. | No code change. |
| F-05 | Low / not merge-blocking | Deferred by the creator's Critical/High-only decision. | No code change. |

| Fix publication | State |
| --- | --- |
| Pushed branch head | `69bb0883a2032c9788f59656e7a0ddcf5c3287de` (at CI run 49746528911). |
| CI at `69bb088` | Run 49746528911: host job 153247404779 and API 34 job 153247404875 passed. API 24 job 153247404247 failed before tests launched: adb reported the emulator offline, then `ShellCommandUnresponsiveException` occurred while installing the split APK. This run provides no API 24 test result. The harness workflow 49746528942 passed. |
| Local API 36 | Full `pixel2Api36DebugAndroidTest`: 93 passed, including the 8 F-01 cases at font scale 2.0. |
| F-01 thread | Open; one reply with fix commit and test will be posted below the review. |
| Independent re-review | Pending the reviewer pane's bounded re-review. |
