# Increment record — Record progress and Review history — 2026-12-14

## What was built

| Layer | Result |
| --- | --- |
| Domain rules | Decimal validation, replacement progress and newest-first finalized history. |
| Database and repository | Guarded save to an open occurrence; history read; acknowledgement and suppression of that habit's pending/retryable notification events in one transaction. |
| Execution and coordination | Per-habit command admission and foreground catch-up before commands, including a file-backed contention scenario. |
| ViewModels and UI | Restorable Record progress sheet, discard and late-period handling, Overview feedback, Review history and acknowledgement retry. |

## Scope delivered

The [state map](record-progress-screen-state-map.md) names each included state and its test: S4, S25–S29, S51–S62, S7, S68–S69, S99–S102, S112–S115, and the loading, read-failure, unavailable and acknowledgement-failure support states. S112 remains the existing empty Review. Edit, Retire, retired Review, target-change and badge history rows, notification posting and Android cancellation remain deferred; their existing placeholders remain where applicable. No schema, build configuration, dependency or SDK change was made.

## Verification

| Check | Result |
| --- | --- |
| Host | `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` passed; 193 host tests, 0 failures, 0 skipped. Relevant classes include repository (20), progress VM (7), Review VM (5), progress commands (2), progress policy (4), history selector (1) and coordination graph (4). |
| API 24 | `ANDROID_SERIAL=emulator-5556 ./gradlew :app:connectedDebugAndroidTest`: 98 passed on pane-owned `habit_api24`, SQLite 3.9.2; file database WAL and in-memory database memory journal. |
| API 36 | `./gradlew :app:pixel2Api36DebugAndroidTest`: 98 passed on pane-owned `pixel2Api36`, serial emulator-5556 for the final run, SQLite 3.44.3; WAL and memory journals respectively. |
| File-backed scenarios | Shared repository, occurrence guard, acknowledgement and progress contention scenarios ran on both tiers. The contention test uses two Room instances, a held gate and a clock crossing the boundary; it observes activity on the second instance and a late result. It does **not** associate each query with the command thread or independently prove the precise wait point of that command. Existing gate-order scenarios separately check gate/clock ordering for reconciliation. |
| Lint | 0 errors, 17 warnings, 1 hint. Accepted existing warnings: OldTargetApi (SDK change out of scope); RedundantLabel (existing manifest); AndroidGradlePluginVersion (Gradle and AGP updates); GradleDependency (Compose BOM and four lifecycle artifacts); NewerVersionAvailable (Kotlin Compose plugin, four Hilt artifacts, Robolectric, MockK); DataExtractionRules (existing pre-Android 12 backup configuration). Dependency and configuration changes are outside this increment. |
| Mutations | In disposable copies, reversed history order failed `HistorySelectorTest`; removed OPEN guard failed `ProgressScenarios`; removed suppression habit filter failed acknowledgement scope; removed habit ID from admission key failed `ProgressCommandsTest`; forced restored late flag false failed the late restoration assertion; reset the draft on explicit rebind failed the retained-text assertion. Each baseline and restored test passed. |
| Independent check | No independent review in this builder item; the reviewer pane performs the separate review. |

The first hosted Android run, 49316449404 at `36b1f3a`, passed host and API 34 but failed one of 98 API 24 tests: `loadingToOpenSettlesWithSaveReachable` asserted before the sheet's delayed expansion completed. The follow-up test advances the Compose clock past the settling interval before scrolling to and asserting the button; no production code was changed for that failure. The final PR checks show the subsequent hosted result.

### Device inspection

Both emulators were started and stopped by the builder; the creator's API 34 Pixel 9 was not altered. Manual inspection of the real app covered S4, S27 and S52 on API 24 light; S61 on API 24 light; S4, S5, S7, S56–S59, S68–S69 and S113 on API 36 in the available light/dark captures. API 24 large font at 200% with the keyboard was inspected; controls require scrolling, which the Compose test also exercises. API 36 light/dark settings were restored. The AndroidRuntime error log from the last API 36 capture session contained no entries; this is not a complete scan of every earlier session.

Process restoration used Recents after `am kill`, not force-stop. On API 36, an invalid `1e3` draft and a custom-day `5` draft survived process death; advancing the clock while the latter was dead restored the closed period with its draft and next start. On API 24 the custom-day draft likewise restored after `am kill --user 0` and advancing the clock; the test required temporarily restarting owned-device adbd as root, so the observed process absence after the command does not isolate whether that restart contributed. Time, automatic time, font size and device root state were restored before shutdown.

The local evidence includes genuine app captures captioned by state, API and theme above, plus **controlled Compose test-rendered** captures on API 36 in light and dark for S4, S27, S52, S100, S101, S56, S61, read failure, S7 and S112. These render actual composables with supplied test state; they do not prove the end-to-end route or system-bar styling. The creator's existing S112 UI was also preserved. Captures are held locally for creator review, not committed or uploaded: on 2026-12-14 the lead corrected the queue envelope's contradictory attachment wording and directed captions only in the PR.

Compared with the approved mockups, history rows use text without colored outcome icons; Back to Overview scrolls with history rather than staying fixed; the read-failure sheet uses left-aligned text without an alert icon; the saving button shows text without a spinner; device time format and weekday can wrap the header; and API 24 uses a dark navigation bar. These are visible differences, not claims of pixel equivalence. Synthetic test captures do not configure system-bar colors like the real activity.

## Decisions taken while building

| Decision | Where | Why |
| --- | --- | --- |
| D12: acknowledgement failure shows history, “Missed results were not cleared.” and Retry; no cleared line before commit | [Plan](record-progress-plan.md), state map, Review VM/UI | Creator answer, 2026-12-14; preserves the Overview missed count until acknowledgement succeeds. |
| E2: suppress only this habit's PENDING/RETRYABLE events transactionally with acknowledgement | Plan, repository and tests | Lead answer, 2026-12-14, applying the existing architecture; notification posting and Android cancellation remain deferred. |
| Rebinding a late draft preserves its typed value until an explicit save | Progress VM and test | Prevents loss of the restored draft; no automatic save. |
| Screenshots held locally; captions in PR | This record and PR | Lead correction, 2026-12-14. |

## Interpretations to confirm

No new product question remains from this build. The creator should review the visible mockup differences and local screenshots alongside the PR.

## Not covered

Notification posting and cancellation, target and badge history, retired Review and Edit/Retire need their later increments. TalkBack and physical rotation were not manually exercised. Error, saving and unavailable states are automated or test-rendered rather than induced end-to-end. The 300 ms saving-state test verifies the displayed wait after the delay, not an independent before-delay timing boundary. The contention trace's exact gate-wait limitation is described above. The repository graph was refreshed structurally; document semantic extraction was not independently refreshed and HTML generation skipped a graph over its size limit.

## Document corrections found

| Document and text | Kind | Where handled |
| --- | --- | --- |
| Handoff progress.010, review.004, review.014 and S7/S68 history order | Sync correction | Separate sync commit, following approved D1, D2 and D7. |
| Plan E2 and D12; state map acknowledgement failure | Decision record and sync | Separate sync commit, reflecting the lead and creator answers above. |
| Queue screenshot attachment wording | Process correction | Lead answer directs local-only screenshots and caption list, recorded here. |

## Next increment

1. Independent PR review and creator approval; creator merges after the required checks.
2. Continue the approved roadmap for Edit/Retire, richer history and notifications when their increments are planned.
