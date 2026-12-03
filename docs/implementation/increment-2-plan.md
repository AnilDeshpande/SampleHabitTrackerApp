# Increment 2 plan — record progress — 2026-12-02

Approved by the project creator on 2026-12-02 ("approve with recommendations"). Builds bottom-up: domain, database and repository, execution
and coordination, ViewModels and UI. Each layer ends at a checkpoint with evidence and one commit.

## Sources and authority

| Source | What it decides here |
| --- | --- |
| PRD FR-003, FR-012; domain rules "Progress", "Finalization"; "Late progress" | Replace-not-add; zero valid; late total not saved, final result shown, typed value retained. |
| Architecture, `SaveProgress` command | Gate, snapshot, reconcile, locate, validate, replace; rejection carries the closed result. |
| LLD: screen coverage, route and key registers, restoration, `progress.save:{habitId}`, verification obligations | State ownership, exact occurrence identity, accepted work outlives the screen. |
| Prototype handoff (locked 2026-10-11) | Frames, transitions, draft copy, ModalBottomSheet mapping. |
| Increment 1 review decisions (2026-11-21) | Decimal grammar, period range and end display, Retry on failure. |
| Design direction | Green Material 3, dynamic colour off. |

No source conflict affects behaviour. The knowledge graph query returned nothing relevant, so claims here come
from direct reading of the sources.

## Branch and commit policy

Base: `main` at `6645746` (matches `origin/main`; PR #3 is merged, so nothing is stacked). Branch: see decision 1.
One commit per layer, document sync corrections in their own commit. The creator approves any merge.

## Scope

| Included | Built to final contract now | Deferred, and what it stays |
| --- | --- | --- |
| Record progress: S4, S25, S27, S28, S51–S53, S55–S57, S60, S61, S99–S101, S113. Overview entry and results: S3, S24, S5, S26, S29, S54, S58, S59, S62, S102, S114, S115. Also loading, read failure, unavailable and restoration states. | `SaveProgress` with full catch-up, exact-occurrence eligibility and all rejections (including non-active habits); `progress.save:{habitId}`; return to Overview from any entry. | Habit review (S7, S112 and its Record progress button) stays a placeholder; edit, retirement, acknowledgement, notification dispatch and workers are unchanged. |

The closed loop is Overview → Record progress → Overview. S113–S115 are the same screen and return contract; the
Review button that reaches them arrives with Habit review, so a navigation test covers the return now.

## Decisions

The creator accepted every recommendation on 2026-12-02. The alternative in parentheses was not taken.

| # | Decision | Kind | Recommendation (alternative) | Owner | Blocks merge? | Accepted answer |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | Branch | Engineering | Use the current `dryrun/increment-2-record-progress` (new `feature/increment-2-record-progress`) | Creator | No | Recommendation, 2026-12-02 |
| 2 | Presentation | Product design | Modal bottom sheet over a visible Overview; swipe, scrim, Back and Close share the dirty check (full screen) | Creator | Yes | Recommendation, 2026-12-02 |
| 3 | Field on open | Product | Prefill the saved total; empty when it is 0 (always empty; always show 0) | Creator | Yes | Recommendation, 2026-12-02 |
| 4 | Period ends while the screen is open | Product | Show the closed state as soon as Room shows it finalized; Save covers a delayed ticker (only after Save, as S55→S56 draws) | Creator | Yes | Recommendation, 2026-12-02 |
| 5 | Closed state controls | Product | Retained text is read-only until "Record for current period"; Close leaves without a discard dialog, as S59 and S61 draw (editable; confirm) | Creator | Yes | Recommendation, 2026-12-02 |
| 6 | Closed and error copy | Product | "That period has ended"; "Success · +N points", "Missed · −N point(s)" or "Missed"; helper "Retained; <period> cannot be changed"; empty "Enter a total"; invalid "Use a nonnegative decimal"; digit-limit errors as Create habit | Creator | No | Recommendation, 2026-12-02 |
| 7 | Period heading | Product | Daily: name · date · ends date time. Others: name · start – end · ends date time (extends review decision 4) | Creator | No | Recommendation, 2026-12-02 |
| 8 | Save feedback | Product | "Total saved" on Overview after every successful save; none if the user left while saving | Creator | No | Recommendation, 2026-12-02 |
| 9 | Failed save | Product | Inline "Could not save total. Your input is retained. Nothing was saved." and the button reads Retry | Creator | No | Recommendation, 2026-12-02 |
| 10 | States with no frame | Product | No open period on entry: status, next start, Close. Bound period not started (clock moved back): "That period is not open now", next start, Close. Habit missing or not active: "This habit can't be tracked", Close. Read failure: "Could not load this habit", Try again, Close | Creator | Yes | Recommendation, 2026-12-02 |
| 11 | Overview card | Product | No change; S26's "Target not yet met" is not added, the total and absent "Target met" line state it (add the line) | Creator | No | Recommendation, 2026-12-02 |
| 12 | Ticker re-arm | Engineering | Signal `boundaryChanges` after every committed `SaveProgress` transaction, rejections included, because their catch-up commits | Creator | No | Recommendation, 2026-12-02 |
| 13 | Catch-up before first read | Engineering | Await it through `ForegroundCoordinator` in the application scope; failure shows the read error | Creator | No | Recommendation, 2026-12-02 |

## Interpretations added while building

The approved documents were silent on these. None was put to the creator before building; each needs confirmation.

| # | Choice | Where | Alternative |
| --- | --- | --- | --- |
| I-1 | The sheet is a dialog destination that hosts `ModalBottomSheet`; the host window adds no dimming of its own | `HabitTrackerNavHost`, `RecordProgressRoute` | A full destination that draws Overview behind it |
| I-2 | Swipe is vetoed through `confirmValueChange`; one screen instance sends at most one leave effect, and a return from a departed entry does nothing | `RecordProgressSheet`, `RecordProgressViewModel`, `returnToOverview` | Let each path navigate on its own |
| I-3 | Opening the sheet does not open the keyboard; the heading takes the window's first focus | `RecordProgressContent` | Focus the total and open the keyboard on entry |
| I-4 | "No occurrence today" only for a Custom habit on an unselected day; otherwise "No current occurrence" | `RecordProgressViewModel` | One wording for both |
| I-5 | The next start is shown as a date, as the design render draws it | `RecordProgressSheet` | Date and time |
| I-6 | Retained text reads "Still bound to <period>" when a current period exists, otherwise "Retained; <period> cannot be changed" | `RecordProgressSheet` | The second wording in both cases |
| I-7 | The screen validates the total before submitting; the repository validates again inside the command | `RecordProgressViewModel.onSave` | Submit and show the repository's rejection |
| I-8 | On API 24 and 25 the sheet darkens the navigation bar, which cannot draw dark icons there | `RecordProgressSheet` | Leave the white icons on the light bar |

## Layers and checkpoints

| Layer | Build | Checkpoint evidence |
| --- | --- | --- |
| 1. Domain | `SaveProgressResult`, `ProgressData` read model, a pure assembler deriving open / closed / not-open / unavailable and next start; reuse `validateProgress` | Host tests: each derived state; success, miss and zero-point miss; Custom off-day; gap; clock moved back; comma and dot locales |
| 2. Database and repository | No schema change (version 2, no migration). Conditional progress update (`status = 'OPEN'`, matching habit); `saveProgress`; `observeProgress`; shared scenarios | R-memory and R-file at API 24 and 36: replace not add; zero; late at and after the end; never touches the new occurrence; foreign, missing and non-active; rejected save still commits catch-up; failure rolls back; gate before snapshot SQL trace; same balance whichever command catches up |
| 3. Execution | Admission key; awaitable catch-up; ticker signal (decision 12) | Duplicate in-flight rejected; key released on commit, rejection and failure; clearing the ViewModel mid-save still commits; execution after midnight rejects the captured ID; ticker re-arms |
| 4. ViewModel and UI | `RecordProgressViewModel`, sheet, discard dialog, route replacing the placeholder, "Total saved" result to the Overview entry, strings | ViewModel tests from events to state, including restoration; Compose tests on the smallest screen and 200% font; navigation return test; mockup comparison; device checks below |

First step of layer 4: prove the sheet destination (dismiss veto, IME, restoration). If `ModalBottomSheet` cannot
meet the dirty check inside a destination, return with the evidence before changing decision 2.

Mutation checks: substitute the current occurrence for the captured ID; drop the `OPEN` predicate; rebind the
saved ID on restore. Each must fail a named test, then pass when restored.

## Screen-state map

[increment-2-screen-state-map.md](increment-2-screen-state-map.md).

## Design lock

Carried forward: green Material 3, dynamic colour off. Reference render for S4, S56 and S61 in light and dark:
[image](../prototypes/exports/m3-mockup-record-progress.png) and
[source](../prototypes/exports/m3-mockup-record-progress.html). It is an interpretation, not a pixel specification,
and is recorded in [DESIGN.md](../prototypes/notes/DESIGN.md#record-progress-increment-2).

## Device tiers

| Device | Use |
| --- | --- |
| `habit_api24` AVD, 1080×1920 | Mandatory minimum API; smallest screen for Compose tests; platform SQLite evidence |
| Gradle Managed Device `pixel2Api36` | Instrumented suite |
| `Pixel_9_API_VanillaIceCream` AVD | Visual and manual checks; record the API level it reports |

No device was attached at planning time, and the creator has not named a device of their own; ask before using a
device that is already running. Android Studio 2026.1; AGP stays 9.3.0.

Device checks: record, correct, zero; invalid input; `am kill` restore with a valid draft, an invalid draft and a
period that closes while dead; swipe-away; period boundary with the screen open; comma-decimal locale; light, dark,
200% font; accessibility tree names.

## Sync corrections (inside the increment, own commit)

- `DESIGN.md`: the Record progress design lock, added at approval; commit it with the plan.
- `increment-1-review.md`: the heading "Resolution of the review findings (local, not pushed)" is stale; the fixes
  are on `main`.

## Not covered

Habit review and its entry button; notification dispatch (so the LLD's check that after-commit port calls survive a
cleared ViewModel waits for the dispatcher); manual TalkBack pass.

## Process

Per layer: short design note, build, named tests, mutation check on the subtle rule, device evidence where needed,
`graphify update .`, commit. Baseline test counts are recorded before layer 1. Record and evidence at close-out.
