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
