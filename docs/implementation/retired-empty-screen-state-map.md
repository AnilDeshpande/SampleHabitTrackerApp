# Screen-state map — Retired habits with no retired habits

Approved with the [increment plan](retired-empty-plan.md). Rows below are the implementation and test
contract for this slice; the retained list, retired review and retirement remain deferred.

## State types

| Class | Owner | Restoration |
| --- | --- | --- |
| Durable | Room `habits` rows with status `RETIRED` | Reloaded; never copied into saved state |
| Restorable input | None. `RetiredHabitsViewModel` has no saved-state key (LLD) | — |
| Derived | Empty or not-empty selection, loading and read error, from the observed read and the current operation | Recomputed; never saved |
| Transient navigation | Back to Overview: a direct navigation callback for the button and the top-bar Back, the NavHost's own pop for system Back (not an effect type) | Never restored or replayed |
| Visual-only | Scroll | May be lost |

## Map

| Prototype frame | Screen and state | Trigger | State model case | Classification and source | Command or read | Test that proves it | Seen on a device |
| --- | --- | --- | --- | --- | --- | --- | --- |
| S116 | Overview, no active habits | Tap "Retired habits" | (existing Overview) | Transient effect | Navigate to `retired-habits` | Navigation test: the action opens Retired habits | Manually on API 24 |
| S117 | Retired habits, no retired habits | Screen opens; read returns none | `Empty` | Derived from the durable read | `observeRetiredHabits()` after catch-up request | Repository test (empty, active only, pending only); ViewModel test; Compose test for title, heading, body and button copy | Manually: API 24 light and API 36 light and dark (the API 24 image cannot switch to night mode); 200% font on API 24 |
| S117 interpretation (D1) | Retired habits, one or more retired | Read returns at least one, on entry or while open | `RetainedListUnavailable` | Derived from the durable read | Same read | Repository and ViewModel tests for entry and live transition; Compose test shows no "No retired habits" claim | Automated on both tiers; no manual screenshot |
| Support (D3) | Loading | Initial read pending | `Loading` | Derived from the operation | — | Compose loading-delay test | Automated on both tiers |
| Support (D3) | Read failed, Retry | Read throws; user taps Retry | `ReadError` then a fresh read | Derived from the operation | Retry restarts the read | ViewModel failure, retry and recovery tests; Compose test; no false empty state | Automated on both tiers |
| Support (D4) | Expired pending retirement settled on entry | Screen opens after a deadline passed | `Empty` → `RetainedListUnavailable`; the `Empty` state can be seen while the entry catch-up runs (creator, 2026-12-11) | Derived from the read, which changes once catch-up settles the habit | `requestCatchUp()` on entry; the read does not wait for it | Real-Room coordination test; ViewModel test that catch-up is requested | Automated (host and API 24) |
| S117 → S118 | Back to Overview | "Back to Overview", top-bar Back or system Back | The button and the top-bar Back use the screen's direct navigation callback; system Back is the NavHost's own pop | Transient navigation | Pop to the Overview entry; all three return to the same Overview entry | Compose callback tests for the button and the top-bar Back; navigation tests for all three, system Back by `systemBackReturnsToTheEmptyOverview` | Manually on API 24 |

## State and effect types

```kotlin
data class RetiredHabit(val habitId: Long, val name: String, val frequency: Frequency, val retiredAtEpochMillis: Long)

sealed interface RetiredHabitsSelection {
    data object Empty : RetiredHabitsSelection
    data class RetainedListUnavailable(val count: Int) : RetiredHabitsSelection   // D1
}

sealed interface RetiredHabitsUiState {
    data object Loading : RetiredHabitsUiState
    data object ReadError : RetiredHabitsUiState
    data object Empty : RetiredHabitsUiState                     // S117
    data object RetainedListUnavailable : RetiredHabitsUiState   // D1; no tracking controls
}
// No effect type: the button and the top-bar Back call the screen's navigation callback; system Back is the NavHost's pop.
```

## Saved-state keys

| ViewModel | Key | Type and contract |
| --- | --- | --- |
| `RetiredHabitsViewModel` | none | The LLD assigns it no restorable input |

## Navigation

| Route | Screen or placeholder | Arguments | Result handed back |
| --- | --- | --- | --- |
| `retired-habits` | `RetiredHabitsScreen` (replaces the placeholder) | none | none |
| `habit-review/{habitId}` from Retired habits | Not reachable in this slice (no list rows) | — | — |

## Gaps

S81 Retained habits, S83 Back from retired review, S87 Expired habit retained and S82 Read-only retired
history have no rows: they need the retained list and retirement, which are deferred. The D1 state stands
in for any non-empty case.
