# Increment record — Habit review with no finalized results — 2026-12-04

Built on `codex/habit-review-empty` from the creator-approved [plan](habit-review-empty-plan.md)
and [state map](habit-review-empty-screen-state-map.md). The creator requested implementation after
reviewing the S112 Material 3 mockup. The approved green palette and dynamic-colour-off choice remain.

## What was built

| Layer | Result |
| --- | --- |
| Domain | `HabitReviewSelector` classifies the selected active habit as unavailable, no finalized results, or deferred history; tracking requires an open occurrence. |
| Repository | Review observes the existing transactionally consistent Overview snapshot, mapped to the route habit ID and re-emitted after invalidation. No schema change. |
| Coordination | Existing foreground catch-up and ticker are reused. A real-Room shared scenario exercises the catch-up pipeline and Review observation. |
| UI | Review ViewModel and Compose screen, selected-habit navigation, retry and support states, accessible loading/error/action semantics, and progress-placeholder return to Overview. |

## Scope delivered

S112, entered from Overview, with its current-period and no-current-occurrence variants, loading,
read error and retry, missing/ineligible habit, Back, and a truthful placeholder if finalized results
already exist or appear while open. Record progress opens its existing placeholder and returns to
Overview on app-bar or system Back. All history presentations, actual progress entry and saving,
notification/retired entry, and `AcknowledgeMisses` remain deferred. The acknowledgement omission
is the explicit temporary gap against the full Review contract described in the approved plan.

## Verification

| Check | Result |
| --- | --- |
| Build, host tests and lint | `:app:assembleDebug`, `:app:testDebugUnitTest` (169 tests), and `:app:lintDebug` passed. Lint reported 0 errors, 18 warnings and 1 hint. |
| API 24 | Full connected suite passed: 76 tests on the separately started `habit_api24` AVD. The shared Review SQL scenario used file-backed WAL, platform SQLite 3.9.2. |
| API 36 | Full `:app:pixel2Api36DebugAndroidTest` suite passed: 76 tests. The shared Review SQL scenario used file-backed WAL, platform SQLite 3.44.3. |
| Mutations | In disposable copies: removing the finalized-result guard failed `finalizedResultNeverAppearsAsEmptyHistory`; substituting unavailable for every repository projection failed the selected-habit assertion; skipping reconciliation failed `reviewReflectsForegroundCatchUp`; changing the empty title failed the on-device `emptyReviewShowsProgressAndOpensRecord` assertion. The unchanged baselines passed. |
| Independent verification | Not run; no independent review is claimed. |

### Device inspection

The developer-started API 24 AVD showed the S112 light screen and the actual Review → progress
placeholder → system Back → Overview journey. A separately started API 36 Pixel 2 AVD showed dark
mode and 200% text. On API 36, after Home and a background delay, `am kill` removed the process;
opening the retained task from Recents produced a new PID (1734 → 2601) and restored Review. The
API 36 crash buffer contained no fatal exceptions. Temporary screenshots are kept outside the repo:
S112 light, S112 dark, 200% text, and restored Review. Settings were restored and only the emulators
started for this work were stopped. The pre-existing emulator was not driven.

The loading, read-error, missing-habit, no-current-occurrence and deferred-history presentations were
exercised by automated UI/ViewModel tests; they were not separately inspected as manual screenshots.
Large-font Compose coverage scrolls to the empty message. Both configured device profiles are 1080×1920
at 420 dpi; neither is a distinct smaller physical-size profile.

## Decisions and interpretations

- The progress card and calendar icon follow the creator-reviewed S112 mockup. Non-Daily periods use
  “Current period”; a missing open period uses “No current occurrence”. The history placeholder says
  “Habit history is not available yet.” These strings remain draft copy.
- The Record progress screen remains a placeholder. Back from that placeholder after Review entry
  pops to Overview; the navigation test uses two habits to verify the selected destination.
- The existing Overview observation is reused for Review; it supplies a consistent per-habit selection
  without a migration or new database table.

## Not covered and document corrections

History, acknowledgement, notification entry, actual progress saving, and their eventual full contracts
remain deferred. No independent review, PR, push or CI run is claimed. Exceptional states listed above
lack manual screenshots, and there is no additional device profile smaller than the two configured tiers.
The LLD and handoff's acknowledgement-on-open requirement is a substantive contract that remains in
force; the limited increment does not amend it. No approved document was changed to suggest otherwise.
The next increment's scope is for the creator to choose.

Lint warnings comprise 14 dependency or tool-version notices, one target-API notice, one existing
backup-rule notice, one redundant label, and one now-unused Review placeholder string. The hint is a
trim-lambda simplification. Version and target changes are outside the approved increment; the remaining
notices do not block these checks and are recorded for review rather than treated as fixed.

## PR 7 review remediation — 2026-12-05

The earlier verification section describes the original author run, before PR publication. [PR 7](https://github.com/AnilDeshpande/SampleHabitTrackerApp/pull/7) is open against base `6645746c95684101e33a0a43cbd532b0e9ec9077`; the [independent COMMENT review](https://github.com/AnilDeshpande/SampleHabitTrackerApp/pull/7#pullrequestreview-6191429721) assessed `f16c30acf8591de8d63f3cbf3aedd6fb406a6e1c` as PASS WITH FINDINGS, with CI the sole merge blocker. Fix commit `89e80bc` follows that reviewed SHA. The earlier statements that no review, PR, push or CI existed are historical.

### Finding register

| ID | Reviewed location | Requirement and merge impact | Evidence and acceptance |
| --- | --- | --- | --- |
| F-01 | [CI run 47359519051](https://github.com/AnilDeshpande/SampleHabitTrackerApp/actions/runs/47359519051), attempt 1 | Required CI green or creator accepts flake; blocks merge. | CI: host 168/169 and API 24 74/76, gate-order tests; API 34 and harness passed. Reviewer reported similar earlier device failures on main and Increment 1, and could not reproduce host failure. New head CI pending; rerun failed jobs once only if gate-order failures recur. |
| F-02 | [ViewModel line 77, right](https://github.com/AnilDeshpande/SampleHabitTrackerApp/pull/7#discussion_r4801676020) | LLD foreground/start and Overview-open triggers; nit, not blocking. | Reviewer mutation removing Review-entry catch-up survived tests; creator decided 2026-12-05 to reply only, keep call, no test. Review-entry trigger is outside approved contract. |
| F-03 | [RepositoryScenarios line 76, right](https://github.com/AnilDeshpande/SampleHabitTrackerApp/pull/7#discussion_r4801676027) | Approved plan Layer 3: real boundary propagation and lifetime evidence; should fix, not blocking. | Reviewer scratch probe passed both transitions; committed shared real-ticker, real-Room continuing-subscriber scenarios required on host and API 24, plus first-emission mutation. |
| F-04 | [HabitReviewNavigationTest line 70, right](https://github.com/AnilDeshpande/SampleHabitTrackerApp/pull/7#discussion_r4801676041) | Prototype S112–S115: placeholder app-bar close returns to Overview; nit. | Reviewer found only system Back covered end to end. Click app-bar Back and assert Overview route. |
| F-05 | strings.xml:102 and ViewModel:27, right | Architecture file layout and unused resource cleanup; optional nit. | Reviewer identified unused placeholder and state file placement. Remove unreferenced string and move state without behavior change. |

### Fix and publication status

| ID | Status and fix | My verification | Publication and independent re-review |
| --- | --- | --- | --- |
| F-01 | Pending new-head CI; no gate code changed. | Host full suite 171/171, API 24 and API 36 each 78/78; see device details below. | [General comment](https://github.com/AnilDeshpande/SampleHabitTrackerApp/pull/7#issuecomment-7432224294); CI pending, creator decides if a persistent gate flake is acceptable. |
| F-02 | Creator decision: no code or test change. | LLD confirms process foreground/start and Overview-open triggers; no Review-entry test claimed. | [Reply](https://github.com/AnilDeshpande/SampleHabitTrackerApp/pull/7#discussion_r4809170874); thread open. |
| F-03 | `89e80bc`: two shared scenarios observe a real ticker and Room; first also cancels subscriber and observes another finalization. | Host, API 24 and API 36 passed. Mutating each Review stream to `take(1)` caused both named transition assertions to fail; restored source passed full host and API 24. | [Reply](https://github.com/AnilDeshpande/SampleHabitTrackerApp/pull/7#discussion_r4809171137); thread open; independent re-review pending. |
| F-04 | `89e80bc`: after the system Back path, re-enter Review and use placeholder app-bar Back, asserting Overview route. | API 24 and API 36 suites passed. | [Reply](https://github.com/AnilDeshpande/SampleHabitTrackerApp/pull/7#discussion_r4809171438); thread open; independent re-review pending. |
| F-05 | `89e80bc`: removed sole unused placeholder string and moved UI state to `HabitReviewUiState.kt`. | Reference search found only the declaration; build and host tests passed. | [General comment](https://github.com/AnilDeshpande/SampleHabitTrackerApp/pull/7#issuecomment-7432224294); independent re-review pending. |

My checks on `89e80bc`: `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug` passed (171 host tests); API 24 `habit_api24` serial `emulator-5554`, 78 tests, platform SQLite 3.9.2, WAL; `python3 .agents/scripts/check_harness.py` passed static checks. `graphify update .` completed structural extraction; generated HTML was skipped due to graph size, and semantic document coverage was not refreshed. API 36 managed device: 78 tests, platform SQLite 3.44.3, WAL. Lint reported 0 errors, 17 warnings and 1 hint. All three threads are open; no resolution or merge authorized.

Remote read-back on 2026-12-05 at pushed head `de772b08786beaf72cad3abbabf710c53175c610` confirmed all four replies and all three inline threads open. The later record-only commit contains this read-back. CI was still running at read-back.

### Additional CI failure and cleanup correction

CI [run 47481082017, attempt 1](https://github.com/AnilDeshpande/SampleHabitTrackerApp/actions/runs/47481082017) at `a31a92c` found new evidence. The host job could not resolve the existing `org.gradle.toolchains.foojay-resolver-convention` plugin during settings evaluation, so host tests did not run in that CI job. API 24 and 34 each reported a gate-order failure; API 24 additionally crashed during `reviewFollowsGateOnlyClockBack` with `RejectedExecutionException` from Room's shutting-down transaction executor. This was a new test-cleanup problem, separate from the known gate-order failures. Attempt 2 was requested once under the creator's rerun rule: host passed; both API 24 gate-order cases and the API 34 contender case failed again, and API 24 repeated the Review-test Room shutdown crash. No further rerun is authorized.

Fix `30fefb0` waits for the new Review scenario's application coroutine scope to cancel and join before closing Room. My subsequent full host build/test/lint passed (171 tests), and full instrumented suites passed on API 24 and API 36 (78 tests each; platform SQLite 3.9.2 and 3.44.3 respectively). The harness static check passed and `graphify update .` was rerun. These local successes do not establish that the hosted crash is fixed; CI on the new head must verify it. No gate code or gate test was changed.

On 2026-12-05 GitHub read-back at `1f2b8cdfce04a7e572e6daa9a117d87817d93bcd` confirmed the [F-03 follow-up](https://github.com/AnilDeshpande/SampleHabitTrackerApp/pull/7#discussion_r4809226886) and updated [F-01/F-05 comment](https://github.com/AnilDeshpande/SampleHabitTrackerApp/pull/7#issuecomment-7432224294). New-head CI was pending at read-back; all inline threads remain open.

### F-01 gate-order follow-up — 2026-12-08

The creator authorized a test repair after [CI run 47482272668](https://github.com/AnilDeshpande/SampleHabitTrackerApp/actions/runs/47482272668) at `4277a3484835c48e92ee70e80704a37bd917cb27`. The host and harness passed. Both API 24 and API 34 finished 77/78, each failing the contender test with the same five-line trace from the gate DAO's nested transaction. The earlier Review test shutdown crash did not recur.

The trace parser counted an `END` even when its `BEGIN` came before `trace.clear()`. Room's asynchronous invalidation refresh can leave this tail at the start of the trace. The resulting negative depth caused the parser to select the nested gate DAO transaction and omit the outer transaction's clock read. Fix `719c19d92ea813beaf6859899eea57fd11646447` ignores an unmatched `END` at depth zero. Production still acquires the gate before capturing the clock. The existing assertions for SQL order, the waiting contender's later timestamp, and the gate version remain in place.

| Evidence | Result |
| --- | --- |
| Deterministic replay, before and after | The shared regression replayed a clipped invalidation trace. Before the fix, the host test failed with the same `clock read present. contender A` assertion and five-line fragment as CI. With the guard in place, it retained the outer transaction and passed. |
| Mutation | Temporarily moving the production reconciliation clock snapshot ahead of gate acquisition failed both real-Room host tests at the gate-before-clock assertion. The mutation was reverted before full verification. |
| Local host | `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug` passed. 172 tests passed. Lint reported 0 errors, 17 warnings and 1 hint. |
| Local devices | `habit_api24` (`emulator-5554`): 79/79, platform SQLite 3.9.2, WAL. `pixel2Api36`: 79/79, platform SQLite 3.44.3, WAL. |
| Harness and graph | `python3 .agents/scripts/check_harness.py` passed static validation. `graphify update .` refreshed the code graph. |
| Hosted verification and review | The [PR checks](https://github.com/AnilDeshpande/SampleHabitTrackerApp/pull/7/checks) will capture hosted verification on the published head. Independent re-review and the creator's merge decision follow. |

[CI run 47971915236](https://github.com/AnilDeshpande/SampleHabitTrackerApp/actions/runs/47971915236) at `3ca906a` passed host, harness and API 34. API 24 passed the contender test but failed the second-command lookup in the other gate-order test. That trace contained both gate-before-clock sequences and an extra `BEGIN` without a matching `END` inside the capture. Room logs the start before SQLite executes it, and the invalidation refresh runs asynchronously. Counting nesting across all threads of an instance let that entry hide the second complete command.

Follow-up `6c352f9` tracks transaction nesting by Room instance and executing thread. The contention check uses the selected commands' boundaries in the original trace order. The new deterministic replay failed with `no command transaction 1 for A` before this change and passed afterward. The clock-before-gate mutation still failed both real-Room tests. On the follow-up my build, lint and 173 host tests passed. API 24 passed 80/80 on SQLite 3.9.2 in WAL mode. API 36 passed 80/80 on SQLite 3.44.3 in WAL mode. The static harness check passed. Graphify was refreshed again. The [PR checks](https://github.com/AnilDeshpande/SampleHabitTrackerApp/pull/7/checks) track the published revision.
