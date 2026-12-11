# Increment record — Retired habits with no retired habits — 2026-12-11

Built on the local branch `dry-run/retired-empty` from the creator-approved [plan](retired-empty-plan.md) and
[screen-state map](retired-empty-screen-state-map.md) (decisions D1–D7 accepted by the creator, 2026-12-11). This is the
**pane team dry run**: local commits only, nothing pushed, no pull request. Builder: Claude Sonnet 5.5 in the builder
pane; queue item `build-retired-empty-01`. The approved green Material 3 theme, light and dark, dynamic colour off, is
unchanged.

## What was built

| Layer | Commit | Result |
| --- | --- | --- |
| 1. Domain rules | `71ad440` | `RetiredHabit` read model and a pure `RetiredHabitsSelector`: `Empty` for none, `RetainedListUnavailable(count)` for any retired habit (D1). No Android imports. |
| 2. Database and repository | `31fe18b` | `HabitDao.retired()` (status `RETIRED` only, ordered by `habitId`) and `HabitRepository.observeRetiredHabits()`, which emits when the retired result changes (it refreshes on `habits` table invalidation, where a newer refresh may replace one in progress; an equal result is not emitted again; corrected in review rounds 1 and 2). A mapper rejects a `RETIRED` row with no retirement time. No schema change; the database stays at version 2. |
| 3. Execution and coordination | `171a28a` | No production code: reuses `ForegroundCoordinator.requestCatchUp()` and `TrackingCatchUp`. One shared real-Room scenario proves an expired pending retirement reads as empty until catch-up settles it, then the retired read re-emits it, once. |
| 4. ViewModels and UI | `1ff2948` | `RetiredHabitsUiState`, `RetiredHabitsViewModel` (no saved-state key; requests catch-up on creation; Loading, ReadError with Retry), stateless `RetiredHabitsScreen`, `RetiredHabitsRoute` wired into the nav graph in place of the placeholder, string resources. `placeholder_retired_habits` removed (D6). |

## Scope delivered

S116 (Overview "Retired habits" action, existing) → S117 Retired habits with no retired habits → S118 Back to Overview,
by the top-bar Back, the "Back to Overview" button and system Back. Support states: Loading (indicator only after
300 ms), ReadError with Retry (never a false empty state), and the D1 "retired list not built yet" state for any
non-empty case, on entry or while the screen is open. Deferred, and what stands in: the retained list and its rows
(S81, S83, S87), read-only retired review (S82), retirement and Undo (S76–S80, S86). Nothing in this slice can retire a
habit, so the D1 state is reachable only through the repository tests, the ViewModel tests and the navigation test that
writes the database directly.

## Verification

| Check | Result |
| --- | --- |
| Build, host tests, lint | `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug` passed on `1ff2948`. 191 host tests (173 before; +18: `RetiredHabitsSelectorTest` 4, six new shared repository scenarios in `RoomHabitRepositoryTest` (23 tests), `RetiredHabitsViewModelTest` 8). Lint: 0 errors, 17 warnings, 1 hint, the same counts as the previous increment; none is in the new files. |
| API 24 device tier | `habit_api24` AVD started by this pane, serial `emulator-5554`, API 24, platform SQLite 3.9.2, WAL on the file-backed database. Full connected suite on `1ff2948`: 100 tests, 0 failures (80 before; +20: six shared repository scenarios, `RetiredHabitsScreenTest` 10, `RetiredHabitsNavigationTest` 4). Pinned with `ANDROID_SERIAL`. No `FATAL EXCEPTION` or ANR in logcat. |
| API 36 device tier | `:app:pixel2Api36DebugAndroidTest` on `1ff2948`: 100 tests, 0 failures. Platform SQLite 3.44.3, WAL; the six new repository scenarios logged `api=36`. No `FATAL EXCEPTION` in the run's logcat files. |
| Shared scenarios on the file-backed database | The six new repository scenarios run identically on the in-memory host database and on the file-backed database on both devices. |
| Mutation checks | See the table below. |
| Independent verification | Not run; no independent review is claimed. The reviewer pane reviews `627a6e0..1ff2948` separately. |

### Mutation checks

Each mutation was made in the working copy with a saved backup, run, and restored from the backup (`git diff` showed only
the intended production change afterwards). They were **not** run in disposable copies as the method prefers; no
mutation was committed or carried into a commit. A test "caught" the mutation only if it failed at the intended assertion.

| Rule | Mutation | Result |
| --- | --- | --- |
| Selector: any retired habit is not empty (L1) | Selector always returns `Empty` | `RetiredHabitsSelectorTest`: 3 of 4 failed at the expected selection. Caught. |
| Only `RETIRED` counts (D2) (L2) | DAO selects `RETIRED` and `PENDING_RETIREMENT` | First attempt failed only on the mapper's `checkNotNull` (a pending row has no retirement time): partial evidence. Repeated with the mapper guard also relaxed: `retiredHabitsExcludeActiveAndPendingRetirement` failed at "a pending retirement is not yet retired" and `retiredHabitsReEmitWhenAHabitBecomesRetired` at its empty precondition. Caught. |
| A failed read is an error, not empty (L2) | Repository swallows the read failure into an empty list | `retiredHabitsReadFailureSurfacesAsAnError` failed at "the read must fail, not report an empty list". Caught. |
| Catch-up settles expired retirements (L3) | `TrackingCatchUp.run()` stops reconciling | `catchUpSettlesAnExpiredPendingRetirementIntoTheRetiredRead` failed at `retiredCount` (expected 1, was 0); the existing `reviewReflectsForegroundCatchUp` failed too. Caught. |
| ViewModel requests catch-up on entry (D4) (L4) | `init { coordinator.requestCatchUp() }` removed | `openingTheScreenRequestsCatchUpSoAnExpiredRetirementIsSettled` and `openingTheScreenRequestsExactlyOneCatchUp` failed by timing out while waiting for the expected state or call; the wait is the behaviour assertion, but the failure message is a timeout. Caught. |
| ViewModel never shows a failed read as empty (D3) (L4) | `catch` emits `Empty` instead of `ReadError` | `failedReadIsAnErrorNeverEmptyAndRetryRecovers` and `aFailureAfterAnEmissionIsAlsoAnError` failed (timed out waiting for `ReadError`). Caught. |
| Screen never claims the list is empty when it is not built (D1) (L4) | Not-built state uses the "No retired habits" title | `retainedListUnavailableNeverClaimsTheListIsEmpty` failed, but at `performScrollTo` on the expected "Retired habits are saved" text rather than at the `doesNotExist` assertion: caught, partial on the exact assertion. |
| Back to Overview button calls back (D5) (L4) | Button `onClick` does nothing | `backToOverviewButtonCallsItsHandlerOnce` (expected 1, was 0) and `retainedListUnavailableStillOffersBack` (expected 2, was 1) failed. Caught. |

### Device inspection

Devices and owners: API 24 `habit_api24` (serial `emulator-5554`, started and stopped by this pane) and the API 36
Pixel 2 managed-device AVD (booted directly, serial `emulator-5554` at that time, started and stopped by this pane; the
managed suite itself ran before, on its own instance). The creator's API 34 Pixel 9 AVD was not touched. At the end
`adb devices` listed no devices and no emulator process was running. Animation scales, font scale and night mode were
restored; the shell `adb root` used on API 24 was undone with `adb unroot`.

| State | Device and mode | Seen |
| --- | --- | --- |
| S116 Overview, no active habits | API 24, light | Yes. "Retired habits" text button below "Create habit". |
| S117 No retired habits | API 24 light; API 36 light and dark | Yes. Title, icon, heading, body and "Back to Overview" as in the handoff copy. |
| S117 at 200% font | API 24 light; API 36 dark | Yes. Copy reflows; the button is fully visible without scrolling on the 1080×1920 profiles. |
| S117 → S118 by button, system Back and top-bar Back | API 24 | Yes, each lands on the empty Overview. S118 also seen in dark on API 36. |
| Process death | API 24 | On S117, Home, then a real `kill -9` as root (plain `am kill` left the process alive; pid 4631 gone), then the retained task from Recents: new pid 4853, S117 restored. |
| Dark mode | API 36 only | `cmd uimode night` is not implemented on the API 24 image and the `ui_night_mode` setting had no effect, so API 24 dark could not be driven. |
| Loading, ReadError, the D1 state | Automated only | Not seen manually, as the map specifies. |

Logs: no `FATAL EXCEPTION` and no ANR on either device during the manual session. Curated screenshots are kept outside the
repository (the pane's scratch folder `evidence-retired-empty/`); captions: S116 overview empty light API 24; S117 retired
empty light API 24; S117 light at 200% font API 24; S118 after button Back API 24; S117 after process death API 24; S117
light, dark, dark at 200% font API 36; S118 dark API 36. They are not committed.

## Decisions taken while building

| Decision | Where | Why |
| --- | --- | --- |
| The retired read refreshes on invalidation of `habits` only, not `occurrences` or `app_state` | `RoomHabitRepository.observeRetiredHabits()` | The retired list depends only on habit rows; `markRetired` writes `habits`. |
| A `RETIRED` row without `retiredAtEpochMillis` fails the read instead of being hidden or defaulted | `HabitEntity.toRetiredHabit()` | The schema guard forbids it, so it is corruption; the user sees ReadError, never a false empty list. |
| Repository read-failure scenario renames the `habits` table | `RepositoryScenarios.retiredHabitsReadFailureSurfacesAsAnError` | Produces a real SQLite error with real Room; no mock. Passes on SQLite 3.9.2 and 3.44.3. |
| The selector is built inside the ViewModel, not injected | `RetiredHabitsViewModel` | It is a stateless pure class, as `HabitReviewSelector` is in the repository; keeps the Hilt graph unchanged. |

## Interpretations to confirm

| Choice | Where | Alternative |
| --- | --- | --- |
| The "Back to Overview" button and the top-bar Back use the screen's direct callback, and system Back is the NavHost's own pop; each pops one entry and returns to the same Overview entry. There is no ViewModel effect type, although the state map lists a "BackToOverview" effect | `RetiredHabitsRoute`, nav graph | A one-shot effect emitted by the ViewModel. Not needed while Back makes no decision; matches the Habit review slice. |
| Back pops one entry rather than popping to the `overview` route by name | `HabitTrackerNavHost` | `popBackStack(Routes.OVERVIEW, false)`. Equivalent today because Overview is the only entry point; revisit when S86 adds another. |
| The D1 state shows the title "Retired habits are saved" and body "The list of retired habits is not built yet.", plus a "Back to Overview" button | `strings.xml`, `RetiredHabitsScreen` | Different wording, or top-bar Back only. Marked as interpretation copy in `strings.xml`. |
| Read-error copy "Could not load retired habits." and loading description "Loading retired habits" | `strings.xml` | Different wording; modelled on the Review slice. |
| S117 layout (icon, heading, body, button, centred) mirrors the Habit review empty block | `RetiredHabitsScreen` | The design note has no S117 render, so the layout is an implementation interpretation. |
| The "Back to Overview" button is shown for the empty and the D1 state but not for ReadError or Loading (top-bar Back is always present) | `RetiredHabitsScreen` | A Back button on every state. |

## Not covered

- The retained list (S81, S83, S87), retired review (S82), retirement and Undo: out of scope. The D1 state stands in for
  any non-empty case and was not seen manually.
- CI (API 24 and API 34 on hosted runners) did not run: nothing is pushed. `android-tests.yml` runs
  `:app:connectedDebugAndroidTest` on both, so the new tests are picked up without a workflow change.
- No screen smaller than 1080×1920 exists in the configured profiles; the 200% font scale and scrolling stand in for a
  small screen. Dark mode was seen on API 36 only. Rotation was not checked. The creator's API 34 Pixel 9 was not used.
- The navigation test `anExpiredPendingRetirementEndsInTheNotBuiltStateAfterEntryCatchUp` (renamed in review round 1) cannot attribute the settlement
  to the Retired habits screen alone, because Overview also requests catch-up when it opens. The ViewModel tests prove
  the screen's own request.
- Mutation checks ran in the working copy with restores, not in disposable copies (see above).
- No independent verification was run.

## Document corrections found

| Document and text | Kind | Where handled |
| --- | --- | --- |
| [Prototype handoff](../prototypes/HANDOFF.md) copy `overview.063` ("No active habits", S116) and `overview.083` ("Create a habit or browse retired history.") differ from the built Overview empty state ("Start your first habit" / "Create a habit with a measurable target."). Existing, not introduced here. | Substantive for copy: owner decides whether the code or the handoff changes | Not changed. Creator, 2026-12-11 (review round 1, F-03): left for a separate change later |
| State map, row S117, "Seen on a device": "API 24 and 36, light and dark" cannot be met for dark on the API 24 image | Sync correction: the cell should say dark on API 36 | Done in `8209a1d` (review round 1) |
| State map "Transient effect: Back to Overview" and the "One-shot navigation: BackToOverview" type | Sync correction: describe it as a navigation callback (see Interpretations) | Done in `8209a1d` (review round 1) |

## Review round 1

Reviewer: Codex gpt-6.2-sol, item `review-dry-retired-empty-01`, at `53712cb`. Verdict: PASS WITH FINDINGS, merge-blocking: no.
The creator answered on 2026-12-11 (given to the lead after the review): accept the brief switch for F-01; accept the D1
wording, the loading and error wording, the S117 layout as draft copy, Back to Overview as a direct navigation callback
(all three Back paths, as refined in F-06 below), dark mode seen on API 36 only, and the existing Overview copy as built.

| ID | Finding | Creator's answer (2026-12-11) | Fix |
| --- | --- | --- | --- |
| F-01 | The entry catch-up request does not hold the first read, so "No retired habits" can show before the settled not-built state; the navigation test name claimed "never shown as empty". | Accept the brief switch. No production change. | `6cf596c` renames the test to `anExpiredPendingRetirementEndsInTheNotBuiltStateAfterEntryCatchUp` and corrects its comment. `8209a1d` appends the answer to D4 in the plan and corrects the D4, layer 3 and map wording. |
| F-02 | `observeRetiredHabits()` is described as re-emitting after every committed change, but `distinctUntilChanged()` suppresses equal results. | Not asked; a wording fix with no behaviour change. | `6cf596c` corrects the KDoc. `8209a1d` corrects the plan's scope row. |
| F-03 | Overview empty-state copy differs from the handoff draft (`overview.063`, `overview.083`). | Left for a separate change later. | None. `strings.xml` is unchanged. |
| F-04 | Deprecated Hilt and Compose test helpers. | Informational. | None. Keep the real navigation, state and large-font assertions when the helpers are migrated. |
| Map sync | Back recorded as a direct navigation callback, not an effect type; S117 seen on API 24 light and API 36 light and dark. | Accepted. | `8209a1d`. |

### Re-review and the documents-only fix

Bounded re-review of the fix delta by the same reviewer (Codex gpt-6.2-sol, item `rereview-dry-retired-empty-01`, at `549603a`) closed F-01 to F-04 and raised two documentation-only findings. The creator decided on 2026-12-12: the builder fixes F-05 and F-06 in one documents-only commit that the lead verifies (no further re-review, because no code or test changes), and the branch becomes a pull request against `main`.

| ID | Finding | Creator's decision (2026-12-12) | Fix |
| --- | --- | --- | --- |
| F-05 | This record said the retired query "re-reads on every committed change". `RoomHabitRepository.observeRetiredHabits()` uses a Room invalidation flow with `mapLatest`, so a newer refresh may cancel one in progress. | Fix the wording, documents only. | Layer 2 row now says it refreshes on `habits` table invalidation (a newer refresh may replace one in progress) and emits when the retired result changes. The matching interpretation row says "refreshes". The plan has no "re-reads" sentence. |
| F-06 | The map and this record said all three Back paths use the direct navigation callback. System Back is handled by the NavHost, and has its own test. | Fix the wording, documents only. | The map's S117 → S118 row and state-class row, this record's Back interpretation, and the plan's screen-state line say the button and the top-bar Back use the screen's direct callback and system Back is the NavHost's own pop (`systemBackReturnsToTheEmptyOverview`); all three return to the same Overview entry. |

Verification after the fixes, on `6cf596c` (the later commits change documents only): `./gradlew :app:assembleDebug :app:testDebugUnitTest`
passed with 191 host tests, 0 failures. `RetiredHabitsNavigationTest` on `habit_api24` (API 24, serial `emulator-5554`,
started and stopped by this pane): 4 tests, 0 failures, including the renamed one. The full instrumented suites were not
rerun: the change renames one test and edits a comment and a KDoc. No push, no pull request.

## Next increment

1. Retirement and Undo (S76–S80, S86), which makes the D1 state reachable in the running app.
2. The retained list (S81, S83, S87) replacing the D1 state, and read-only retired review (S82).
3. Decide what happens to this dry-run branch: open it as a real pull request, or delete it (the creator's decision).
