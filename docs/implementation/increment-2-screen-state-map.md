# Screen-state map — Increment 2, record progress

Tests are planned names of suites; none exist yet. "Device" is filled during the build.

## State types

| Value | Class | Owner |
| --- | --- | --- |
| Typed total, bound occurrence ID | Restorable input | `progress.typed`, `progress.occurrenceId` |
| Habit, occurrences, results | Durable | Room |
| Period state, heading, error, dirty, eligibility, next start, saving | Derived | Room, input, clock, locale, runner key |
| Close, "Total saved" result | Transient effect | ViewModel to navigation |
| Discard dialog, failed flag, show-errors flag | Screen instance only, not saved | ViewModel |
| Cursor, scroll, sheet position | Visual-only | Compose |

## Map

VM = ViewModel tests; UI = Compose tests; R = repository scenarios; N = navigation test.

| Frame | State | Trigger | Model case | Command or read | Test | Device |
| --- | --- | --- | --- | --- | --- | --- |
| — | Loading (indicator after 300 ms) | Open | `Loading` | await catch-up, `observeProgress` | VM, UI | |
| — | Read failed | Read or catch-up fails | `ReadError` | Retry reads again | VM, UI | |
| S3, S24 | Entry from card | Record progress | route `record-progress/{habitId}` | — | N | |
| S4 | Open total | First load | `Open` | binds ID and text together | VM, UI | |
| S25 | Lower replacement | Edit | `Open`, dirty | `SaveProgress` | R, VM | |
| S27 | Invalid | Save `1e3` | `Open(error)` | none | VM, UI | |
| S28 | Zero valid | Edit to 0 | `Open` | `SaveProgress` | R, VM | |
| S51 | Unsaved | Edit | `Open`, dirty | — | VM | |
| S52 | Discard? | Back, Close, swipe, scrim | `Open(discardDialog)` | — | VM, UI | |
| S53 | Keep editing | Keep editing | `Open`, text intact | — | VM, UI | |
| S55 | Draft before boundary | Period still open | `Open` | — | VM | |
| S56 | Closed, current period exists | Finalized (observed or late Save) | `Closed(result, current)` | read bound ID | R, VM, UI | |
| S57 | Current period chosen | Record for current period | `Open` on new ID, text kept | writes `progress.occurrenceId`; no save | VM, UI | |
| S60 | Selected-day draft | Open Custom day | `Open` | — | VM | |
| S61 | Closed, none current | Finalized | `Closed(result, nextStart)` | read bound ID | R, VM, UI | |
| S99 | Ready | Open | `Open(Idle)` | — | UI | |
| S100 | Saving | Save | `Open(Saving)` | runner key | VM, UI | |
| S101 | Failed, draft kept | Transaction fails | `Open(Failed)` | Retry submits on tap | R, VM, UI | |
| S113 | Entered from review | Route from review | `Open` | — | N | |
| S5, S26, S29, S58, S102, S114 | Saved, back on Overview | Commit | effect `Saved` | result key on the Overview entry | VM, N, UI | |
| S54, S59, S62, S115 | Closed without save | Discard or Close | effect `Close` | nothing written | VM, N | |
| — | No open period on entry | Stale or review entry | `NoOpenPeriod(nextStart)` | read | VM, UI | |
| — | Bound period not started | Clock moved back | `NotOpenNow(nextStart)` | read | R, VM | |
| — | Unavailable | Missing, foreign, cancelled, not active | `Unavailable` | read | R, VM, UI | |
| — | Restored, still open | Process death | `Open`; error recomputed if dirty and invalid | catch-up then compare ID | VM | |
| — | Restored, period closed | Process death | `Closed` with retained text | catch-up then read bound ID | VM | |
| — | Left while saving | Back during save | leaves; save commits | application scope | VM | |

## State and effect types

```kotlin
sealed interface RecordProgressUiState {
  data object Loading
  data object ReadError
  data class Open(heading: PeriodHeading, targetText, unit, typed, error: DecimalError?,
                  submission: Idle | Saving | Failed, isDirty, showDiscardDialog)
  data class Closed(heading, result: ClosedResult, retained: String,
                    current: CurrentPeriod?, nextStartsAt: Instant?)
  data class NoOpenPeriod(name, nextStartsAt)
  data class NotOpenNow(name, nextStartsAt)
  data object Unavailable
}
sealed interface RecordProgressEffect { data object Close; data object Saved }

sealed interface SaveProgressResult {
  Saved; InvalidInput(error); PeriodClosed(closed); NotOpenNow; Unavailable
}
```

Instants and local dates reach the screen unformatted so a zone or 12/24-hour change reformats them.
Dirty compares the typed text with the bound occurrence's saved total as the field would prefill it.

## Saved-state keys

| ViewModel | Key | Contract |
| --- | --- | --- |
| `RecordProgressViewModel` | `progress.typed` | Exact raw text. |
| `RecordProgressViewModel` | `progress.occurrenceId` | Bound occurrence; changes only on first load or "Record for current period". |

## Navigation

| Route | Screen | Argument | Result handed back |
| --- | --- | --- | --- |
| `record-progress/{habitId}` | Record progress sheet | positive `Long` | "Total saved" flag on the Overview entry; always returns to Overview |
| `habit-review/{habitId}` | Placeholder, unchanged | | |

## Gaps

S7 and S112 belong to Habit review. S113's entry button arrives with that screen.
