# Increment plan — Retired habits with no retired habits — 2026-12-11

Approved by the project creator on 2026-12-11. Builds bottom-up: domain rules, database and
repository, execution and coordination, then ViewModels and UI. Each layer ends at a checkpoint with
evidence and one commit. This increment is also the **pane team dry run**: it is built and reviewed on a
local branch that is not pushed (see [Branch and commit policy](#branch-and-commit-policy)).

## Sources and authority

- The [prototype handoff](../prototypes/HANDOFF.md) defines the journey "Find retired history when the
  list is empty" (S116 → S117 → S118), the Retired habits destination (state families EmptyList,
  RetainedList, ReturnedFromReview) and the S117 copy `retired.001`, `retired.005`–`retired.007`
  (draft). Retired review is read-only and there is no reactivation in V1.
- The [PRD](../prds/habit-tracker-v1-prd.md) FR-007 and FR-010/FR-011: a retired habit keeps its history
  and is absent from the active Overview; a pending retirement is not yet retired.
- The [architecture](../architecture/habit-tracker-v1-architecture.md) names `RetiredHabitsScreen`,
  `RetiredHabitsViewModel` and `RetiredHabitsUiState` ("never exposes tracking controls"), the
  `retired-habits` route and the `RETIRED` status with `retiredAtEpochMillis` non-null.
- The [LLD](../design/habit-tracker-v1-low-level-design.md) state ownership for Retired Habits: retired
  records are durable; list/empty state and routing eligibility are derived; navigation is a transient
  effect; scroll is visual-only. `RetiredHabitsViewModel` has no saved-state key.
- [ADR 0002](../adr/0002-global-catch-up-and-occurrence-continuity.md) (catch-up settles expired pending
  retirements) and [ADR 0004](../adr/0004-hilt-dependency-injection.md) (Hilt wiring).
- The [design direction](../prototypes/notes/DESIGN.md): green Material 3, light and dark, dynamic colour
  off. The [foundation](foundation.md), [Increment 1 record](increment-1-record.md) and
  [Habit review empty record](habit-review-empty-record.md) describe the code and device tiers this
  builds on; the Review screen's Loading, ReadError and deferred-history pattern is reused.

No conflict between these documents was found for this slice.

## Branch and commit policy

Team for the dry run (creator, 2026-12-11): Claude Sonnet builds, Codex Sol reviews, both the latest version at high effort.

Local branch `dry-run/retired-empty` from `main` at `1ed34a3` (the PR #8 merge, equal to `origin/main`
after a fetch on 2026-12-11). The lead commits this plan and the screen-state map as the branch's first
commit. The builder then adds one commit per layer after its checkpoint.

**Dry run:** local commits only. No push, no pull request, no GitHub comments. The review pins
`<plan commit>..<builder head>` on the local branch. What happens to the branch afterwards (open it as a
real pull request, or delete it) is the creator's decision at the end of the dry run.

## Decisions

| Decision | Kind | Recommendation | Owner | Blocks merge? | Accepted answer and source |
| --- | --- | --- | --- | --- | --- |
| D1. A retired habit exists on entry or appears while the screen is open (S81, S83, S87 are not in this slice) | Product | Show an explicit "retired list not built yet" state with Back. Never show the S117 "No retired habits" claim when one exists. Alternative: build a basic list now (grows the slice into the retirement increment's work). | Creator | Yes | Show the "not built yet" state (creator, 2026-12-11). |
| D2. What counts as retired | Engineering | Only status `RETIRED`. A `PENDING_RETIREMENT` habit stays on Overview (S78) and does not make the list non-empty. | Implementation owner | Yes | Recommendation accepted (creator, 2026-12-11). |
| D3. Loading and read failure on this screen (the handoff lists only EmptyList for S117) | Engineering | Reuse the Review pattern: Loading shown only after the existing delay, ReadError with Retry, never a false empty state. | Implementation owner | Yes | Recommendation accepted (creator, 2026-12-11). |
| D4. Catch-up on entry | Engineering | Request a foreground catch-up when the screen opens (as Overview and Review do), so a pending retirement whose deadline passed is settled by that catch-up and the screen then shows the settled state. The request is made when the screen opens; the first read does not wait for it, so "No retired habits" can show briefly before the settled state. | Implementation owner | No | Recommendation accepted (creator, 2026-12-11). Review round 1, F-01 (creator, 2026-12-11): accept the brief switch from "No retired habits" while catch-up runs; no production change. |
| D5. Back paths | Product | Top-bar Back, the "Back to Overview" button and system Back all return to the Overview entry that opened the screen (S118). | Creator | Yes | Recommendation accepted (creator, 2026-12-11). |
| D6. Copy and the old placeholder string | Engineering | Use the handoff's draft copy as string resources: title "Retired habits", heading "No retired habits", body "Retired habits will remain here for review.", button "Back to Overview". Interpretation copy for the not-built and error states is marked as such. Remove the now-unused `placeholder_retired_habits` string. | Implementation owner | No | Recommendation accepted (creator, 2026-12-11). |
| D7. Ordering of retired habits | Engineering | Not needed while the list is not shown. The query orders by `habitId` for determinism; the retained-list increment decides display order. | Implementation owner | No | Recommendation accepted (creator, 2026-12-11). |

## Scope

| Included (S-numbers and states) | Built to final contract now | Deferred, and what it becomes now |
| --- | --- | --- |
| S116 Overview "Retired habits" action (exists) → S117 Retired habits, no retired habits → S118 Back to Overview. Support states: Loading, ReadError with Retry, retained-list-not-built (D1). | The `retired-habits` destination, its ViewModel and UI state, an observable read of `RETIRED` habits that emits when the retired result changes (an equal result is not emitted again), catch-up on entry, navigation back to Overview. | S81, S83, S87 (the retained list and its rows), S82 read-only retired review, retirement itself (S76–S80), late Undo's "View retired habits" entry (S86). The non-empty case shows the D1 state. |

This is the nearest closed loop of the journey: Overview → Retired habits (empty) → Overview. No new
command, no schema change, no change to tracking rules.

## Layers and checkpoints

| Layer | Build | Checkpoint evidence |
| --- | --- | --- |
| 1. Domain rules | A minimal retired-habit read model (id, name, frequency, retired time) and a pure selection: `Empty` when there are none, `RetainedListUnavailable` otherwise. No Android imports. | Host tests: zero habits, only active, only pending retirement (empty), one retired (not empty), retired plus active. |
| 2. Database and repository | `HabitDao` observable query for status `RETIRED` (ordered by `habitId`); `HabitRepository.observeRetiredHabits()` mapped to the domain model. No migration: schema stays at version 2. | Real in-memory Room tests: empty database, active and pending excluded, a habit that becomes `RETIRED` (through the existing `markRetired` path) makes the flow re-emit, a read failure surfaces as an error. The same query on a file-backed database on API 24 (`habit_api24`), with API level and `sqlite_version()` logged. |
| 3. Execution and coordination | Reuse `ForegroundCoordinator.requestCatchUp()` and the existing catch-up; no new runner key, no new worker. | A real-Room test: a pending retirement whose deadline has passed is settled by catch-up and the Retired habits read moves from empty to not-empty (the screen can show empty first, then the settled state). The ViewModel requests catch-up on creation. |
| 4. ViewModels and UI | `RetiredHabitsUiState` and `RetiredHabitsViewModel` (no saved-state key); `RetiredHabitsScreen` with top bar and Back, the S117 empty content, Loading, ReadError and the D1 state; nav graph wiring replacing the placeholder; strings. | ViewModel tests from repository emissions to UI state, including failure, retry and live transition. Compose tests for every row of the screen-state map, at 200% font scale with scrolling. API 24 and the API 36 managed device run the instrumented suite. S117 inspected on a device in light and dark. |

## Screen-state map

See the [screen-state map](retired-empty-screen-state-map.md). State types: `Loading`, `ReadError`,
`Empty`, `RetainedListUnavailable`. Back to Overview is not an effect type: the button and the top-bar Back use the screen's direct navigation callback, and system Back is the NavHost's own pop; all three return to the same Overview entry (review rounds 1 and 2, creator, 2026-12-11 and 2026-12-12).

## Design lock

The approved green Material 3 theme, light and dark, dynamic colour off, as already built. S117 follows
the existing theme and the handoff copy; the Retired habits screen has no separate render in the design
note, so its layout is an implementation interpretation. Copy is draft.

## Device tiers

- `habit_api24` AVD: mandatory minimum API for the SQL-facing query and the UI suite, pinned with
  `ANDROID_SERIAL`.
- `pixel2Api36` Gradle Managed Device: API 36 suite.
- The creator's API 34 Pixel 9 AVD is not altered.
- Both configured profiles are 1080×1920 at 420 dpi; there is no smaller profile, so the Compose tests
  scroll before asserting and run at 200% font scale. The record states this limit.
- CI (API 24 and API 34) does not run in the dry run because nothing is pushed.

## Process

Per layer: a short design note, build, the named tests, a meaningful mutation check (for example,
counting `PENDING_RETIREMENT` as retired must fail a test), device evidence where named, `graphify update .`,
then one commit. Run `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` and the two
device suites. Close out with `docs/implementation/retired-empty-record.md`. Do not build the retained
list, retirement, or retired review.
