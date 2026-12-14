# Screen-state map — Record progress and Habit review history

Approved with the [increment plan](record-progress-plan.md) by the project creator on 2026-12-14. One row per state of every included
screen; nothing is built or called done unless its row has a test. Decision numbers (D1–D11, E1–E5) are the plan's.

## State types

| Class | Owner | Restoration |
| --- | --- | --- |
| Durable | Room: occurrences (progress, result, points, acknowledgement), habits, points | Reloaded; never copied into saved state |
| Restorable input | `RecordProgressViewModel` handle: `progress.typed`, `progress.occurrenceId` | Restored after process death; written on each input event |
| Derived | Period header, target, field error, eligibility, late result, history rows and order, "No unacknowledged misses" | Recomputed; never saved |
| Transient effect | Navigation, "Total saved", discard dialog request after Back | Never restored or replayed |
| Visual-only | Cursor, sheet offset, history scroll | May be lost |

## Map

| Prototype frame | Screen and state | Trigger | State model case | Classification and source | Command or read | Test that proves it | Seen on a device |
| --- | --- | --- | --- | --- | --- | --- | --- |
| S4, S99 | Record progress: open period, saved total in field | Overview Record progress | `Open(draft = saved total)` | Durable occurrence; draft initialized with its ID on first load | `observeProgress` | VM: first load binds text and occurrence together; Compose: header, target, helper | API 24, API 36, mockup compared |
| S25, S28 | Lower total, zero | Edit and Save | `Open` | Restorable input | `SaveProgress` | Repo: replaces, lower and zero valid; VM: Save enabled | API 24 |
| S27 | Invalid total | Text not a nonnegative decimal (D7 header keeps dates) | `Open(error = InvalidDecimal)` | Derived from typed text | none; command validates again (E4) | VM and Compose: error shown, text kept, nothing saved | API 24 |
| S51, S53 | Changed draft; editing continued | Type, then Keep editing | `Open(dirty = true)` | Derived: typed ≠ loaded | — | VM: dirty flag; dialog Keep editing keeps text | API 24 |
| S52 | Discard changes? | Back, Close, swipe, outside tap with changes (D8) | dialog over `Open` | Transient effect | — | Compose: each route asks once; unchanged closes at once | API 24 |
| S54, S115 | Overview after Discard / Close unchanged | Discard or Close | Overview unchanged | Durable unchanged | — | Navigation test: return target, no snackbar | API 24 |
| S100 | Saving | Save | `Open(saving = true)` | Runner busy state for `progress.save:{habitId}` | `SaveProgress` | VM: second tap rejected; Compose: wait shown after 300 ms | Automated |
| S101 | Save failed; draft kept | Transaction fails | `Open(saveError = true)`, button Retry (D6) | Transient error over restorable input | `SaveProgress` retry | VM: failure keeps text, Retry resubmits same occurrence | Automated |
| S5, S102, S114 | Overview "Total saved" | Commit | Overview result | Transient effect (D10) | — | Navigation: from Overview and from Review both land on Overview with one snackbar; not replayed on recreation | API 24 |
| S26, S29 | Overview corrected / zero total | Commit | Overview card | Durable | `observeOverview` | Compose on existing card | Automated |
| S55 | Draft across midnight | Period ends with sheet open | `Open` for old occurrence | Restorable input bound to old ID | ticker + catch-up | VM: binding unchanged at boundary | API 24 |
| S56 | Closed period; text retained | Late Save | `LateClosed(finalResult, retainedText)` | Durable final result; restorable text | `SaveProgress` → late | Repo: rejection commits catch-up only; VM: text kept, nothing rebound | API 24 or 34 |
| S57 | Current period chosen | Record for current period | `Open` bound to new ID | Deliberate rebind of restorable input | `observeProgress` | VM: rebinds only on the action; no auto-submit | Automated |
| S58, S59 | Overview after S57 save / S56 Close | Save or Close | Overview card | Durable | — | Navigation test | Automated |
| S60, S61 | Custom day draft; closed, no current period | Restore on a later day; late Save | `LateClosed(next = date)` (D11) | Restorable input; derived next start | `SaveProgress` → no current occurrence | VM restore after `am kill`; Compose next start date | API 24 (`am kill`) |
| S62 | Overview next selected day | Close | Overview card | Durable | — | Existing card test | Automated |
| S113 | Entered from review | Review Record progress | `Open` over Review | Same as S4 | — | Navigation: Save and Close pop to Overview | API 24 |
| Support | Loading, read failure, unavailable habit | Read pending / fails / habit not active | `Loading`, `ReadError` (D9), `Unavailable` | Derived | Retry re-reads | VM and Compose | Automated |
| S7 | Review with results, newest first (D1, D2) | Overview Review habit | `History(rows, today?)` | Durable occurrences; derived order | `observeHistory` | Repo: only finalized rows of that habit, newest first; Compose row copy | API 24, API 36, mockup compared |
| S68 | Misses acknowledged on opening (D3, D4) | Open Review with misses | `History(acknowledgedLine = true)` | Durable acknowledgement timestamp | `AcknowledgeMisses` | Repo: sets timestamps only, points/results/streak unchanged; VM: once per opening, again after restore | API 24 |
| Support | Review acknowledgement failed | Acknowledgement transaction fails on opening | History or Empty with failure note and Retry (D12) | Durable history remains readable; transient failure, no cleared line | Retry `AcknowledgeMisses` | VM: failure retains count and history; retry clears; Compose: note and Retry | Automated |
| S69 | Overview miss count 0 | Back | Overview card | Durable | `observeOverview` | End-to-end: count 1 → open Review → Back → 0 | API 24 |
| S112 | No finalized results (kept) | Open with zero results | `Empty` | as built | — | Existing tests stay green | Existing evidence |

## State and effect types

```kotlin
sealed interface RecordProgressUiState {
    data object Loading; data object ReadError; data object Unavailable
    data class Open(val header: PeriodHeader, val target: String, val unit: String, val typed: String,
                    val error: ProgressError?, val dirty: Boolean, val saving: Boolean, val saveFailed: Boolean)
    data class LateClosed(val ended: PeriodHeader, val finalTotal: String, val result: OccurrenceResult,
                          val pointsEffect: Long, val retainedText: String, val current: PeriodHeader?, val nextStart: LocalDate?)
}
sealed interface RecordProgressEffect { data object Saved; data object Closed; data object ConfirmDiscard }

// Habit review adds, replacing HistoryUnavailable:
data class History(val name: String, val frequency: Frequency, val unit: String, val activeRun: Int,
                   val successStreak: Int, val showNoMissesLine: Boolean, val acknowledgementFailed: Boolean,
                   val today: TodayUi?, val rows: List<ResultRowUi>)
```

## Saved-state keys

| ViewModel | Key | Type and contract |
| --- | --- | --- |
| `RecordProgressViewModel` | `progress.typed` | `String`, exact raw text including invalid input |
| `RecordProgressViewModel` | `progress.occurrenceId` | `Long`, the occurrence the draft belongs to; absent until first load |
| `HabitReviewViewModel` | none | Route `habitId`; acknowledgement repeats on each opening and is idempotent |

## Navigation

| Route | Screen or placeholder | Arguments | Result handed back |
| --- | --- | --- | --- |
| `record-progress/{habitId}` | Record progress sheet (replaces placeholder) | `habitId` | `overview.totalSaved` to Overview's entry; from Review, pop to Overview |
| `habit-review/{habitId}` | Review with history | `habitId` | — |
| Edit, Retirement, Retired habits | Placeholders (unchanged) | `habitId` | — |

## Gaps

S37, S42 (target changes need Edit), S75 (badge row), S70–S72 (notifications), S82–S83 (retired review): deferred by
the creator on 2026-12-14.
