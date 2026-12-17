# Increment plan — Retire a habit with Undo — 2026-12-16

Approved by the project creator on 2026-12-16, with decisions D1–D9 as recommended. This is a plan only; build bottom-up with one commit per applicable layer.

## Sources and authority

- [PRD](../prds/habit-tracker-v1-prd.md) FR-010, [architecture](../architecture/habit-tracker-v1-architecture.md)
  (`ConfirmRetirement`, `UndoRetirement`, retirement resolution, undo versus expiry),
  [LLD](../design/habit-tracker-v1-low-level-design.md) (`RetireHabitViewModel`, command keys
  `retirement.confirm:{habitId}` and `retirement.undo:{habitId}`, C-001 undo ordering, C-002 admission) and
  [ADR 0002](../adr/0002-global-catch-up-and-occurrence-continuity.md) govern behavior.
- The [prototype handoff](../prototypes/HANDOFF.md), page "Retire, undo or keep history", defines S76–S80 and S84
  and their copy. The approved mockup below overrides the S76 sketch for the Retire habit placement (D1).
- The [design direction](../prototypes/notes/DESIGN.md) locks the green Material 3 theme, light and dark, dynamic
  colour off.

## What main already has (74485c1)

| Already on main | Missing for this slice |
| --- | --- |
| `HabitStatus` ACTIVE / PENDING_RETIREMENT / RETIRED; deadline and retired-at columns with schema guards | `ConfirmRetirement` and `UndoRetirement` repository commands |
| Catch-up finalizes expired retirements and cancels the frozen occurrence (`TrackingEngine`) | Command keys and `boundaryChanges` emission so the ticker re-arms on the new deadline |
| Catch-up plans and finalizes ACTIVE habits only (frozen occurrence is not scored) | Retire habit action on the Overview card (none today; the card has Record progress and Review habit) |
| `nextBoundary()` includes the earliest retirement deadline; `BoundaryTicker` fires at it | Confirmation dialog (`retirement-confirm/{habitId}` is a placeholder screen) |
| Overview read model lists pending retirements with their deadline | Pending row countdown and Undo (today it shows only "Meditation · Retirement pending") |
| — | S80 empty-state copy when only retired habits remain |

## Scope

| Included | Deferred or placeholder |
| --- | --- |
| S76 → S77 → S78 → S79 (Undo in time) or S80 (10 seconds expire); S77 Cancel/Back → S84 | S81–S83 retired list and read-only review (Retired habits stays the existing placeholder) |
| `ConfirmRetirement` (catch-up, ACTIVE → PENDING with deadline now + 10 s, suppress unsent notification events) and `UndoRetirement` (conditional restore before catch-up) to their final contract | S85–S87 Undo at/after deadline message (late Undo is handled safely but shows no message, D5) |
| Countdown from the saved deadline, so it survives recreation and restart | S108–S111 several pending rows (the list already renders each row; no extra work or evidence) |
| | Android notification cancellation and all notification work (D6) |

S79 and S84 look exactly like S76: the card returns unchanged.

## Decisions (approved as recommended by the creator, 2026-12-16)

| ID | Decision | Kind; owner | Recommendation (alternative) | Blocks merge? |
| --- | --- | --- | --- | --- |
| D1 | Where Retire habit goes | Product; creator | The last action in each active card's action row: a text button in the error colour, "Retire habit", screen-reader label "Retire Meditation". The row is a `FlowRow`: on a Pixel 2-width screen it already wraps to its own line at default size, and at 200% font each action sits on its own line with a full 48 dp touch target and nothing truncated. The S77 dialog guards against a mis-tap. (Alternatives: an overflow ⋮ menu in the card header, which hides the action; a separate red button under the card as sketched, which detaches it from its habit once there are several cards.) | Yes |
| D2 | S78's "No active Meditation / Global points retained" card | Product; creator | Omit it: the active card disappears, the points card shows the retained balance and the pending row names the habit. (Alternative: render it as an extra card.) | No |
| D3 | S80 copy | Product; creator | When nothing is active or pending and at least one habit is retired: "No active habits" / "Retired history is still available.", with Create habit and Retired habits. With no retired habits the S1 copy stays. Needs a retired-habit count read, no schema change. (Alternative: always S1 copy.) | No |
| D4 | Countdown | Engineering; lead | "Undo available: N seconds", N = remaining time rounded up, plural strings ("1 second"), ticking once a second from the saved deadline; the row leaves when the expiry catch-up commits. Not announced every second to screen readers; the Undo button reads "Undo retirement of Meditation". | No |
| D5 | Undo at or after the deadline | Product; creator | The command reports late Undo, catch-up retires the habit and the row disappears; no message (S86 deferred). (Alternative: build S86 now.) | No |
| D6 | Notifications | Engineering; lead | `ConfirmRetirement` marks the habit's PENDING/RETRYABLE notification events SUPPRESSED in its transaction (approved contract, one SQL update). Android notification cancellation is deferred with notifications. | No |
| D7 | Habit not ACTIVE when the dialog opens or Retire is tapped | Engineering; lead | The dialog closes without a command; a confirm that finds the habit not ACTIVE changes nothing and returns to Overview. | No |
| D8 | Which cards offer Retire | Engineering; lead | Every ACTIVE habit, whatever its period state; with no open occurrence nothing is frozen or cancelled. | No |
| D10 | Command and dialog-read failures | Product; creator, 2026-12-16 | Confirm failure keeps the dialog open with “Retirement could not be completed. Try again.” and Retire retries. Undo failure keeps the pending row with “Undo could not be completed. Try again.” and Undo retries while timely; D5 applies at expiry. Dialog read failure shows “Try again to load your saved habits.” with Retry and Cancel; no command is submitted until the read succeeds. | No |
| D9 | Schema | Engineering; lead | No change: the columns, statuses and guards exist. A change found necessary needs a real migration and the creator's approval. | Yes if needed |

## Layers and checkpoints

| Layer | Builds | Checkpoint |
| --- | --- | --- |
| 1. Domain rules | Remaining-seconds rule (pure, rounds up, never negative) | Host tests at 10 000, 8 001, 1, 0 and negative ms |
| 2. Database and repository | `confirmRetirement`, `undoRetirement`, conditional DAO updates, event suppression, retired-count read | Room in-memory tests: confirm freezes the open occurrence; timely Undo resumes it and a run/streak is unchanged; Undo after the frozen period's end finalizes it once; expiry cancels it with 0 points; late Undo is rejected and retires; Cancel sends nothing. API 24 file-backed: confirm/undo/expiry SQL and the undo-versus-expiry race at the deadline instant |
| 3. Execution and coordination | Command keys through `CommandRunner`; `boundaryChanges` after confirm and undo commits | Virtual-time test: ticker re-arms at the new deadline and retires the habit; confirm and undo keys are independent |
| 4. ViewModels and UI | Retire habit action (D1), `RetireHabitViewModel` and the dialog destination, pending row with countdown and Undo, S80 copy, strings | ViewModel tests; Compose tests on the smallest screen including 200% font for S76 and S78; screenshots per the capture rule |

Device budget: per the device tiers skill (API 24 runs SQL-facing tests only, boots once, at most three local runs);
screenshots per the capture rule: light and dark of S76, S77, S78 and S80 on the smallest-screen tier, plus S76 at
200% font (D1).

## Design lock

[m3-mockup-s76-s80-retire.png](../prototypes/exports/m3-mockup-s76-s80-retire.png) and
[its source](../prototypes/exports/m3-mockup-s76-s80-retire.html): S76, S77, S78, S80 light; S78 dark; S76 at 200%
font. An interpretation, not a pixel specification. It overrides the S76 sketch for the button placement.

## Process

Branch `feature/retire-undo` from up-to-date `main`; the plan, map and mockup are its first commit. One commit per
layer after its checkpoint, an increment record, then a pull request. Do not touch PR #12 or its branch.
