# Screen-state map — Retire a habit with Undo

Approved with the [increment plan](retire-undo-plan.md) on 2026-12-16. Rows are the implementation and test contract for the slice.

## State ownership

| Class | Owner and restoration |
| --- | --- |
| Durable | Room: habit status, retirement deadline, frozen occurrence, notification event states. Never copied into saved state. |
| Restorable input | None. The dialog's `habitId` is its route argument; no new saved-state key. |
| Derived | Pending row's remaining seconds (saved deadline and clock, D4); dialog content and eligibility (D7); S80 versus S1 empty copy (retired count, D3). |
| Transient effect | Confirm and Undo results, dialog close, navigation. Never restored or replayed. |
| Visual-only | Dialog visibility (the navigation back stack restores it), scroll. |

## Map

| Frame | State / trigger | Owner and state | Source / operation | Required test |
| --- | --- | --- | --- | --- |
| S76 | ACTIVE habit card with Retire habit (D1, D8) | `OverviewViewModel`: `Content` | Observable overview read | Compose: button present on each active card, label, 200% font on smallest screen, no truncation |
| S77 | Retire habit tapped | `RetireHabitViewModel`: `Confirm(name)` | Route `retirement-confirm/{habitId}` as a dialog destination | Compose: title "Retire Meditation?", copy, Cancel first, Retire |
| S77 → S84 | Cancel, Back or outside tap | Navigation effect | No command submitted | ViewModel/Compose: no repository call; card unchanged |
| S77 → S78 | Retire | `retirement.confirm:{habitId}` | `ConfirmRetirement`: gate, snapshot, catch-up, ACTIVE → PENDING, deadline now + 10 s, suppress events (D6) | Repository: freeze, deadline, suppression; ViewModel: closes on commit |
| S77 | Habit not ACTIVE (D7) | `RetireHabitViewModel`: `Unavailable` → close | Observable habit read; conditional update | Repository: no change when not ACTIVE; ViewModel: closes |
| S77 | Dialog read fails (D10) | `RetireHabitViewModel`: read error | No command until read succeeds | ViewModel/Compose: error, Retry and Cancel |
| S77 | Confirm command fails (D10) | `RetireHabitViewModel`: failure | Failed transaction; dialog remains | ViewModel/Compose: error and Retire retries |
| S78 | Undo command fails (D10) | `OverviewViewModel`: row failure | Failed transaction; row remains | ViewModel/Compose: error and Undo retries until deadline |
| S78 | Pending row | `OverviewViewModel`: `PendingRetirementUi(id, name, deadline)`; seconds derived per tick | Overview read + 1 s UI tick | Rule host test; Compose: "Undo available: 8 seconds", plural, dark |
| S78 → S79 | Undo before deadline | `retirement.undo:{habitId}` | `UndoRetirement`: conditional restore when now < deadline, then catch-up | Repository: run/streak/open period resumed; elapsed frozen period finalizes once |
| S78 → S80 | 10 seconds expire | `BoundaryTicker` catch-up | Expired retirement settles; frozen occurrence CANCELLED, 0 points | Virtual-time ticker test; repository: points, streak unchanged |
| S78 | Undo at/after deadline (D5) | Command reports late | Same catch-up retires the habit | Repository: late undo rejected, habit RETIRED; race at deadline instant on API 24 |
| S80 | No active or pending, ≥1 retired (D3) | `OverviewViewModel`: `Content` empty with retired flag | Retired count read | Compose: "No active habits" / "Retired history is still available."; S1 copy when none retired |
| S78, S80 → placeholder | Retired habits | Navigation effect | Existing placeholder | Existing navigation test still passes |
| S78 after recreation | Process death or restart | Derived from saved deadline | Countdown resumes, never restarts at 10 | ViewModel test with advanced clock |
