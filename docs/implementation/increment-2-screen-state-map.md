# Screen-state map — Increment 2, record progress

Test suites and device evidence are as built (see the [increment record](increment-2-record.md)).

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

VM = `RecordProgressViewModelTest`; UI = `RecordProgressSheetTest`; Rise = `RecordProgressSheetNoAnimationTest`;
R = the progress scenarios in `RoomHabitRepositoryTest` (host) and `RepositoryDeviceTest` (devices);
A = `ProgressAssemblerTest`; C = `ProgressCoordinationTest`; N = `RecordProgressReturnTest`.
Device: 24 = the `habit_api24` AVD; 34 = the `Pixel_9_API_VanillaIceCream` AVD, which reports API 34; "tests only" =
not reached on a running app.

| Frame | State | Trigger | Model case | Command or read | Test | Device |
| --- | --- | --- | --- | --- | --- | --- |
| — | Loading (indicator after 300 ms) | Open | `Loading` | await catch-up, `observeProgress` | UI, Rise, C | tests only (logged during restores on 24, not captured) |
| — | Read failed | Read or catch-up fails | `ReadError` | Retry reads again | VM, UI, C | tests only |
| S3, S24 | Entry from card | Record progress | route `record-progress/{habitId}` | — | N | 24, 34 |
| S4 | Open total | First load | `Open` | binds ID and text together | VM, UI | 24, 34 (light, dark, 200%) |
| S25 | Lower replacement | Edit | `Open`, dirty | `SaveProgress` | R, VM | 24 |
| S27 | Invalid | Save `1e3` | `Open(error)` | none | VM, UI | 24 |
| S28 | Zero valid | Edit to 0 | `Open` | `SaveProgress` | R, VM | 24 |
| S51 | Unsaved | Edit | `Open`, dirty | — | VM | 24 |
| S52 | Discard? | Back, Close, swipe, scrim | `Open(showDiscardDialog)` | — | VM, UI | 24 (all four), 34 (Back) |
| S53 | Keep editing | Keep editing | `Open`, text intact | — | VM, UI | 24, 34 |
| S55 | Draft before boundary | Period still open | `Open` | — | VM | 24, 34 |
| S56 | Closed, current period exists | Finalized (observed or late Save) | `Closed(result, currentOccurrenceId)` | read bound ID | R, A, VM, UI | 24, 34 (light, dark) |
| S57 | Current period chosen | Record for current period | `Open` on new ID, text kept | writes `progress.occurrenceId`; no save | VM, UI | 24 |
| S60 | Selected-day draft | Open Custom day | `Open` | — | VM | 34 |
| S61 | Closed, none current | Finalized | `Closed(result, nextStartsAt)` | read bound ID | R, A, VM, UI | 34 (light, dark) |
| S99 | Ready | Open | `Open(Idle)` | — | UI | 24, 34 |
| S100 | Saving | Save | `Open(Saving)` | runner key | VM, UI, C | tests only |
| S101 | Failed, draft kept | Transaction fails | `Open(Failed)` | Retry submits on tap | R, VM, UI | tests only |
| S113 | Entered from review | Route from review | `Open` | — | N | tests only; the entry button belongs to Habit review |
| S5, S26, S29, S58, S102, S114 | Saved, back on Overview | Commit | effect `Saved` | result key on the Overview entry | VM, N | 24, 34 (from the card) |
| S54, S59, S62, S115 | Closed without save | Discard or Close | effect `Close` | nothing written | VM, N | 24 (discard, close after a closed period) |
| — | No open period on entry | Stale or review entry | `NoOpenPeriod(nextStartsAt)` | read | A, VM, UI | tests only |
| — | Bound period not started | Clock moved back | `NotOpenNow(nextStartsAt)` | read | R, A, VM, UI | tests only |
| — | Unavailable | Missing, foreign, cancelled, not active | `Unavailable` | read | R, A, VM, UI | tests only |
| — | Restored, still open | Process death | `Open`; error recomputed if dirty and invalid | catch-up then compare ID | VM | 24 (valid and invalid draft), 34 |
| — | Restored, period closed | Process death | `Closed` with retained text | catch-up then read bound ID | VM | 24 |
| — | Left while saving | Back during save | leaves; save commits | application scope | VM, C | tests only |

## State and effect types

```kotlin
sealed interface RecordProgressUiState {
  data object Loading
  data object ReadError
  data class Open(name, period: PeriodUi, targetText, unit, typed, error: DecimalError?,
                  submission: Idle | Saving | Failed, isDirty, showDiscardDialog)
  data class Closed(period: PeriodUi, result: ClosedResultUi, retained: String,
                    currentOccurrenceId: Long?, noOccurrenceToday, nextStartsAt: Instant?)
  data class NoOpenPeriod(noOccurrenceToday, nextStartsAt: Instant?)
  data class NotOpenNow(nextStartsAt: Instant)
  data object Unavailable
}
sealed interface RecordProgressEffect { data object Close; data object Saved }

sealed interface SaveProgressResult {
  Saved; InvalidInput(error); PeriodClosed(occurrence); NotOpenNow; Unavailable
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
