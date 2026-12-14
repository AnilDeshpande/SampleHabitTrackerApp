# Increment plan — Record progress and Habit review history — 2026-12-14

Approved by the project creator on 2026-12-14, with its screen-state map and mockups. Builds bottom-up: domain rules, database and repository, execution
and coordination, then ViewModels and UI. Each layer ends at a checkpoint with evidence and one commit.
Delivered by the [pane team](../../.agents/skills/ht-pane-team/SKILL.md): a builder pane builds to an open
pull request, a reviewer pane on the other tool reviews, and the creator merges.

## Sources and authority

- [PRD](../prds/habit-tracker-v1-prd.md): FR-004 progress replaces the period total, FR-007 chronological
  review of finalized outcomes, FR-009 the in-app miss indicator stays until the user opens that habit's review.
- [Architecture](../architecture/habit-tracker-v1-architecture.md) and
  [LLD](../design/habit-tracker-v1-low-level-design.md): `SaveProgress(habitId, occurrenceId, rawText)` with gate,
  snapshot, catch-up and the exact-occurrence check; `AcknowledgeMisses` in its own transaction without the
  reconciliation gate; `progress.typed` and `progress.occurrenceId` saved-state keys; admission keys
  `progress.save:{habitId}` and `misses.ack:{habitId}`; Record progress as its own destination that may render as a sheet.
- [ADR 0001](../adr/0001-deterministic-on-device-tracking.md), [ADR 0002](../adr/0002-global-catch-up-and-occurrence-continuity.md),
  [ADR 0004](../adr/0004-hilt-dependency-injection.md).
- [Prototype handoff](../prototypes/HANDOFF.md): Record progress state model and copy (progress.001–033), Habit review
  S7 and S68 (review.002–005, 013–015), Overview S5, S26, S29, S54, S58, S59, S62, S69, S102, S114, S115.
- [Design direction](../prototypes/notes/DESIGN.md): green Material 3 theme, light and dark, dynamic colour off.
- Prior work: [habit review empty plan](habit-review-empty-plan.md) and record (S112 built, history placeholder and
  acknowledgement deferred as a disclosed gap). PR #6 (an earlier Record progress dry run, closed unmerged) is a
  reference for risks only; none of its interpretations are approved unless repeated below.

## Branch and commit policy

`feature/record-progress` from an up-to-date `main` (1391e7c, equal to `origin/main` after a fetch on 2026-12-14). No
dependency on an open PR. First commit: this plan, the screen-state map and the approved mockups. Then one commit
per layer, a separate sync-correction commit for the handoff copy decisions, and the increment record. The builder
may push the branch, open the pull request and reply to review threads (creator, 2026-12-14); it never resolves threads or merges. The creator approves the merge.

## Decisions

Answered by the creator on 2026-12-14: Codex Terra builds and Claude Opus reviews; the scope is Record progress in full plus Habit review history with misses
acknowledged on opening; notifications, target-change history and badges wait.

| # | Decision | Kind | Recommendation | Owner | Blocks merge? | Accepted answer and source |
| --- | --- | --- | --- | --- | --- | --- |
| D1 | Order of results in Review | Product | Newest first. The prototype draws S68 oldest first; with a growing list the latest result should be visible without scrolling. Alternative: oldest first as drawn | Creator | Yes | Accepted as recommended (creator, 2026-12-14) |
| D2 | One row format for every result: "11 Oct · 12 / 10 minutes" over "Success · +10 points" | Product | Use one format (S7 draws "target 10 · total 12", S68 "0 / 10 · Missed"). Sync correction to review.004 and review.014 | Creator | Yes | Accepted as recommended (creator, 2026-12-14) |
| D3 | When misses are acknowledged | Product | Every time Review opens for an active habit, including a restore after process death. A miss that finalizes while Review stays open is listed and stays counted until the next opening. Alternative: also acknowledge while open | Creator | Yes | Accepted as recommended (creator, 2026-12-14) |
| D4 | "No unacknowledged misses" line in Review | Product | Show it only when the habit's history has at least one miss. Alternative: always, or never | Creator | No | Accepted as recommended (creator, 2026-12-14) |
| D5 | Keyboard when the sheet opens | Product | Does not open; the user taps the field (as drawn; the Overview stays visible). Alternative: focus the field and raise the keyboard | Creator | No | Accepted as recommended (creator, 2026-12-14) |
| D6 | Save failure (S101) | Product | The error card at the top; the main button becomes Retry; text and Close stay. Alternative: keep "Save total" beside a Retry link | Creator | No | Accepted as recommended (creator, 2026-12-14) |
| D7 | Header in the invalid state (S27 draws "Current period") | Product | Always show the bound period's dates and end, in every open state. Sync correction to progress.010 | Creator | No | Accepted as recommended (creator, 2026-12-14) |
| D8 | Swipe down or tap outside the sheet | Product | Same as Close: closes at once when unchanged, asks "Discard changes?" when changed | Creator | Yes | Accepted as recommended (creator, 2026-12-14) |
| D9 | Read failure in the sheet | Product | "Could not load this habit" / "Nothing was changed." with Retry and Close (copy is an interpretation) | Creator | No | Accepted as recommended (creator, 2026-12-14) |
| D10 | "Total saved" snackbar | Product | On Overview after any committed save, from Overview or from Review (S5, S102, S114); none after Close or a late rejection | Creator | No | Accepted as recommended (creator, 2026-12-14) |
| D11 | Next start in S61 | Product | A date only ("Mon 12 Oct"), as drawn | Creator | No | Accepted as recommended (creator, 2026-12-14) |
| D12 | Acknowledgement failure in Review | Product | Show history with “Missed results were not cleared.” and Retry; retry acknowledgement; hide the cleared line until a commit | Creator | No | Accepted (creator, 2026-12-14) |
| E1 | Schema | Engineering | No change: `occurrences.progress` and `missAcknowledgedAtEpochMillis` exist in schema v2 with their index. A real migration if that proves wrong | Lead | Yes if a change is needed | Accepted as recommended (creator, 2026-12-14) |
| E2 | Notification acknowledgement | Engineering | Suppress this habit's PENDING/RETRYABLE outbox events transactionally with acknowledgement. Posting and Android cancellation remain deferred to the notification increment; FR-009's notification part stays a disclosed gap | Lead | No, disclosed | Suppression confirmed by lead, 2026-12-14; cancellation deferral accepted by creator, 2026-12-14 |
| E3 | History read | Engineering | A new per-habit observable read (finalized occurrences, newest first) replaces the `HistoryUnavailable` placeholder; S112 stays for zero results | Lead | Yes | Accepted as recommended (creator, 2026-12-14) |
| E4 | Validation | Engineering | Validate in the screen for the inline error, and again in the command with the shared validator | Lead | No | Accepted as recommended (creator, 2026-12-14) |
| E5 | Sheet mechanics | Engineering | Record progress stays its own destination rendered as a modal sheet over the screen that opened it. PR #6 found `ModalBottomSheet` settle and restore issues; the builder records how it handles them | Lead | No | Accepted as recommended (creator, 2026-12-14) |

## Scope

| Included (S-numbers and states) | Built to final contract now | Deferred, and what it becomes now |
| --- | --- | --- |
| Record progress: S4, S25, S27, S28, S51, S52, S53, S55, S56, S57, S60, S61, S99, S100, S101, S113, plus loading, read failure and unavailable habit | `SaveProgress` with gate, snapshot, catch-up, exact-occurrence and `ACTIVE` checks; admission key; draft restore bound to its occurrence; late rejection that commits catch-up | — |
| Overview returns: S5, S26, S29, S54, S58, S59, S62, S102, S114, S115, and S69 after Review | "Total saved" one-shot result; existing card content | — |
| Habit review: S7, S68 (history, newest first), S112 kept, S113 entry | `AcknowledgeMisses` on opening, own transaction, admission key; history read | S37, S42 target-change rows (no Edit yet), S75 badge row, S71 notification entry, S82 retired review: not shown; Edit, Retire and Retired habits stay placeholders |

Closed loops: Overview → Record progress → Overview; Overview → Review (results, misses cleared) → Overview;
Overview → Review → Record progress → Overview.

## Layers and checkpoints

| Layer | Build | Checkpoint evidence |
| --- | --- | --- |
| 1. Domain rules | Progress read model and `SaveProgressResult` (saved, late with final result, no current occurrence, invalid, unavailable); history row model and order; acknowledgement eligibility | Host tests: replace not add, zero and lower totals valid, decimal syntax and precision as target, late result carries the final outcome, newest-first order, misses counted per habit |
| 2. Database and repository | `observeProgress(habitId, occurrenceId?)`, `saveProgress`, `observeHistory(habitId)`, `acknowledgeMisses(habitId)`; update guarded by habit and `OPEN` | Real in-memory Room tests; the same SQL scenarios on file-backed API 24 (record the SQLite version); rejection still commits catch-up; acknowledgement changes no result, points or streak |
| 3. Execution and coordination | `progress.save:{habitId}` and `misses.ack:{habitId}` through the command runner; ticker re-arm after commits | Virtual-time tests: duplicate taps rejected, leaving the screen does not cancel a save, boundary during a held transaction rejects the old occurrence |
| 4. ViewModels and UI | `RecordProgressViewModel` and sheet, discard dialog, Review history and acknowledgement, Overview snackbar, navigation with Review-entry return | ViewModel and Compose tests for every map row on API 24 and API 36, at 200% font; process-death restore with `am kill`; screenshots compared with the mockups |

## Screen-state map

See the [screen-state map](record-progress-screen-state-map.md).

## Design lock

Green tokens from `ui/theme/Color.kt`, light and dark, dynamic colour off. Approved mockups (interpretations, not
pixel specifications), 412×732 dp:

- `docs/prototypes/exports/m3-mockup-s4-s113-progress.png` — S4, S27, S52, S100, S101, S56, S61, S113, read failure
- `docs/prototypes/exports/m3-mockup-s7-s68-review.png` — S7, S68
- `docs/prototypes/exports/m3-mockup-s5-s69-overview.png` — S5, S59, S69

S112 keeps its approved mockup (`m3-mockup-s112.png`). Copy stays draft.

## Device tiers

`habit_api24` AVD (mandatory minimum API, SQL and UI evidence, serial pinned); `pixel2Api36` managed device for the
API 36 suite; CI runs API 24 and API 34. Both local profiles are 1080×1920 at 420 dpi (about 411×731 dp), the smallest
available. The API 34 Pixel 9 AVD is the creator's and is not altered. Android Studio supports AGP through 9.3.0;
no build configuration change.

## Process

Per layer: short design note, build, named tests, a mutation check on the subtle rule (exact occurrence, `OPEN`
guard, acknowledgement leaving points alone, newest-first order), device evidence where needed, `graphify update .`,
commit. The increment record, screenshots against the mockups, and the pull request close it out.
