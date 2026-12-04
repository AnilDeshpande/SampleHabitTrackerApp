# Increment plan — Habit review with no finalized results — 2026-12-04

Approved by the project creator on 2026-12-04. This is a plan only. Build bottom-up, with
checkpoints and one commit per applicable layer; do not start implementation under the planning skill.

## Sources and authority

- [PRD](../prds/habit-tracker-v1-prd.md), [architecture](../architecture/habit-tracker-v1-architecture.md),
  [LLD](../design/habit-tracker-v1-low-level-design.md),
  [ADR 0001](../adr/0001-deterministic-on-device-tracking.md),
  [ADR 0002](../adr/0002-global-catch-up-and-occurrence-continuity.md) and
  [ADR 0004](../adr/0004-hilt-dependency-injection.md) govern tracking, state, persistence and wiring.
- The [prototype handoff](../prototypes/HANDOFF.md) defines S112, its copy and the Review → Record
  progress → Overview transition. Its Review family also includes history and acknowledgement, explicitly
  deferred by the creator for this slice.
- The [design direction](../prototypes/notes/DESIGN.md) locks the green Material 3 theme, light and dark,
  with dynamic colour off. Copy remains draft. The [foundation](foundation.md) and
  [Increment 1 record](increment-1-record.md) describe the existing implementation and device tiers;
  the [Increment 1 review](increment-1-review.md) qualifies its evidence.

The handoff, architecture and LLD require acknowledgement on every Review entry. Its omission here is
an approved **temporary implementation gap**, not a change to those documents or a claim that the full
Review contract is complete. A later increment must implement and verify that contract. Do not silently
stub acknowledgement or claim it occurred. Any proposed permanent behavior or contract change is a
substantive correction requiring the owning document workflow and creator approval. A purely stale
description made true to the approved behavior is a sync correction, made in its own increment commit.

## Branch and commit policy

Use `codex/habit-review-empty`, branched from an up-to-date `main`; verify remote freshness before
branching. Do not stack on an unmerged dependency. The checkout was clean on `main`, equal to the locally
recorded `origin/main` at planning time; remote freshness was not established. No merge without creator
approval. Produce one commit per applicable layer after its checkpoint and a separate sync-correction
commit if needed.

## Decisions

The creator approved the following scope and recommendations on 2026-12-04 in the planning conversation.

| Decision | Kind and owner | Accepted answer and alternative | Blocks merge? |
| --- | --- | --- | --- |
| Results already exist or appear while Review is open | Product; creator | Show an explicitly deferred history placeholder with Back; never present S112's no-results claim. Alternative: show a false empty state or implement history now. | Yes |
| Record progress from S112 | Product; creator | Route the selected habit to the existing progress placeholder; closing it after Review entry returns to Overview. Alternative: implement progress now. | Yes |
| Missing habit or unavailable current occurrence | Engineering; implementation owner | Show a recoverable unavailable state for a missing/ineligible habit; show accurate no-current-occurrence copy and offer tracking only when eligible. Alternative: stale data or an ineligible action. | Yes |
| History and miss acknowledgement | Product scope; creator | Defer all history states and acknowledgement, including notification suppression and indicator clearing. Alternative: implement the full Review contract now. The approved documents remain authoritative for eventual completion. | Yes for declaring full Review complete; this limited slice may merge with the gap disclosed. |
| Schema | Engineering; implementation owner | Existing schema v2 is expected to suffice. If a schema change proves necessary, plan a real migration from the current version before implementing it. Alternative: destructive recreation. | Yes if a change is needed |

## Scope

| Included | Built to contract in this slice | Deferred or placeholder |
| --- | --- | --- |
| Overview's Review action → S112 → Back to Overview; loading, retryable read failure, missing/ineligible habit and no-current-occurrence handling; a transition away from S112 when a result finalizes. | Selected route ID, accurate observable reads, existing global catch-up and boundary coordination, lifecycle-aware navigation and state restoration. | S7, S37, S42, S68, S71, S75, S82 and all other history states; notification and retired-habit entry; `AcknowledgeMisses`, notification suppression and clearing miss indicators. Existing history becomes an explicit history-unavailable placeholder. |
| S112 Record progress action when eligible. | Pass the same habit ID; closing the placeholder from Review returns to Overview. | S113–S115 real progress entry, saving and associated states; retain the progress placeholder. |

The delivered closed loop is Overview → empty Review → Overview. The progress action reaches the
existing placeholder; it is not a complete progress-saving journey. Other declared destinations remain
as in Increment 1. See the [screen-state map](habit-review-empty-screen-state-map.md) for every included
state and its evidence.

## Layers and checkpoints

| Layer | Build | Checkpoint evidence |
| --- | --- | --- |
| 1. Domain rules | Minimal read model and derived eligibility for this slice; reuse existing pure rules. | Host tests distinguish zero from finalized results, including boundary and eligibility cases. |
| 2. Database and repository | Observe a consistent per-habit snapshot of existing habit and occurrence data. No migration anticipated. | Real in-memory Room tests for empty, finalized, missing and updated data; SQL-facing cases on file-backed API 24, recording API and SQLite version. |
| 3. Execution and coordination | Reuse the real foreground catch-up and boundary ticker; no acknowledgement command. | Virtual-time/boundary tests show reconciliation propagates changes and existing work is not owned by Review's lifetime. |
| 4. ViewModels and UI | Review state, retry, navigation, placeholder transition, accessible Compose UI and strings. | ViewModel and Compose tests for the map on all required tiers, including the smallest screen; device inspection, light/dark, 200% font, accessibility and recreation. |

## Design lock

Use the approved green tokens and light/dark Material 3 direction, dynamic colour off. S1/S2 renders in
the design note are interpretations, not pixel specifications; S112 follows the existing theme and
handoff copy. The history-unavailable and exceptional-state copy are implementation interpretations,
not approved final localization.

## Device tiers and environment

Use `habit_api24` for mandatory minimum-API SQL and UI evidence and `pixel2Api36` for the managed API 36
suite. Identify and name the smallest available screen before Compose testing, and run the tests there;
scroll before asserting visibility. The project retrospective identifies the API 34 Pixel 9 AVD as the
creator's device: do not alter it. The API 24 and Pixel 9 AVD definitions exist locally; connected-device
status could not be verified because sandbox restrictions prevented `adb` from starting. The foundation
records Android Studio support through AGP 9.3.0; do not change build configuration for this slice.

## Process

Before each layer, record its design; implement and run its named tests, including a meaningful mutation
check for the empty/finalized distinction, then commit at the checkpoint. Use real rules and Room; fake
only appropriate external-effect ports. Run the narrow relevant Gradle checks, assemble, host tests and
lint, plus the required device suites. Inspect actual screens and record evidence, process recreation and
limitations in an increment record. Refresh the repository graph as appropriate after relevant changes.
The graph query during planning did not identify useful S112 relationships; conclusions were verified by
direct inspection of the handoff, design, architecture, LLD and current code.
