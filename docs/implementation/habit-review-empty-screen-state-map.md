# Screen-state map — Habit review with no finalized results

Approved with the [increment plan](habit-review-empty-plan.md) on 2026-12-04. Rows below are the
implementation and test contract for the scoped slice; history and acknowledgement remain deferred.

## State ownership

| Class | Owner and restoration |
| --- | --- |
| Durable | Room habit and occurrence data; reload from the database, never copy into saved state. |
| Restorable input | None for Review. Navigation restores its `habitId` route argument; no new application-owned saved-state key. |
| Derived | Screen content, current occurrence, no-finalized-results condition, eligibility, loading and errors derive from reads, current operation, clock and locale as applicable. |
| Transient effect | Back and Record progress navigation are one-off events, never restored or replayed. |
| Visual-only | Scroll and other presentation details belong to Compose and must not determine commands. |

## Map

| Prototype frame | State / trigger | Owner and state | Source / operation | Required test | Device evidence |
| --- | --- | --- | --- | --- | --- |
| S112 | Open selected active habit; no finalized periods | `HabitReviewViewModel`: `Empty` | Route ID plus observable Room snapshot; render name, frequency, empty title and explanatory copy. | Repository and ViewModel tests for the exact habit and zero finalized results; Compose test for copy. | Manually inspected on API 24 and 36. |
| S112 | Current occurrence open | `Empty` with current progress and eligible action | Current occurrence's stored total, target and unit; eligibility derived from current state. | Mapping and Compose tests use real data, not hardcoded example values. | Manually inspected on API 24 and 36. |
| S112 interpretation | No current occurrence or tracking ineligible | `Empty` with accurate no-current-occurrence presentation and action availability | Stored schedule/lifecycle and current eligibility. | Custom off-day and ineligible-action tests. | Automated Compose test on both tiers; no manual screenshot. |
| Support state | Initial read pending | `Loading` | Current observation operation. | Compose loading-delay test. | Automated Compose test on both tiers; no manual screenshot. |
| Support state | Read fails; user retries | `ReadError` | Repository read failure; retry starts a fresh read. | Failure, retry and recovery tests; no false empty presentation. | Automated tests on device and host; no manual screenshot. |
| Support state | Habit missing or no longer eligible for this route | `Unavailable` | Missing or changed durable habit; Back to Overview. | Missing ID and active-to-pending-retirement transition tests; stale data is not shown. | Automated tests on device and host; no manual screenshot. |
| Deferred history placeholder | Finalized result exists on entry or appears while open | `HistoryUnavailable` | Observable finalized occurrence after reconciliation. | Repository and ViewModel tests for entry and live transition; Compose test verifies no empty-results claim. | Automated tests on device and host; no manual screenshot. |
| S112 → Overview | Back | Navigation event | Pop Review to invoking Overview. | Compose Back callback test. | Automated on both tiers; no separate manual screenshot. |
| S112 → progress placeholder | Eligible user selects Record progress | Navigation event | Same route habit ID; close from this entry returns to Overview. | End-to-end test verifies selected Review habit, progress route ID and return destination. | Manually inspected on API 24; automated on both tiers. |

## State and effect sketch

```kotlin
sealed interface HabitReviewUiState {
    data object Loading : HabitReviewUiState
    data object ReadError : HabitReviewUiState
    data object Unavailable : HabitReviewUiState
    data class Empty(/* habit identity, frequency, optional current progress and eligibility */) : HabitReviewUiState
    data object HistoryUnavailable : HabitReviewUiState
}
// One-shot navigation: BackToOverview, OpenRecordProgress(habitId).
```

The names and field structure are a design sketch. The implementation must derive values from the
repository and current operation; it must not save database copies or replay navigation after recreation.

## Navigation and gaps

| Route | Destination | Argument and return |
| --- | --- | --- |
| `overview` | Existing Overview | Review selects a habit. |
| `habit-review/{habitId}` | S112 and scoped support/placeholder states | Selected ID; Back to Overview. |
| `record-progress/{habitId}` | Existing placeholder | Same ID; close after Review entry returns to Overview. Actual progress entry is deferred. |

The handoff's history families, acknowledgement on any entry, notification deep link and retired-habit
entry are deliberately outside this map's implemented slice. S112 has no save operation, input draft,
discard confirmation or saving state. These omissions do not change their eventual approved contracts.
