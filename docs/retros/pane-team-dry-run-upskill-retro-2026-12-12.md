# Pane team dry run upskill retro — 2026-12-12

**Status: built in the same change.** The creator asked for this retro on 2026-12-12 and for its harness changes to go
straight to `main`. This retro covers the first run of the [pane team](../../.agents/skills/ht-pane-team/SKILL.md)
method on 2026-12-11 and 2026-12-12. The increment was the empty Retired habits screen (S116 → S117 → S118). It was built
and reviewed locally on `dry-run/retired-empty` and then published as
[PR #9](https://github.com/AnilDeshpande/SampleHabitTrackerApp/pull/9). The dry-run branch and its pull request are to be
discarded. A first version of these lessons was proposed in
[PR #10](https://github.com/AnilDeshpande/SampleHabitTrackerApp/pull/10). This change carries them to `main` instead,
together with the missing mockup step.

## What ran

| Pane | Tool and model | Items |
| --- | --- | --- |
| Lead | Claude Code, `claude-opus-5-5`, high | Planning with the creator; every hand-out and verification |
| Builder | Claude Code, `claude-sonnet-5-5`, high | `build-retired-empty-01` (four layers and the record), `address-dry-retired-empty-01` (review round 1), `build-retired-empty-02` (two wording fixes, push, pull request, CI) |
| Reviewer | Codex CLI, `gpt-6.2-sol`, high | `review-dry-retired-empty-01` (full review), `rereview-dry-retired-empty-01` (bounded re-review), `review-pr9-01` (published the review) |

- **Six queue items**, each with a reply file and a `Reply ready` message to the lead. Builder and reviewer never
  messaged each other.
- **The creator answered three times at the lead:**
  1. the plan and the tool choice;
  2. the review's findings;
  3. the end-of-run choices: fix two wording slips, publish the branch, and write the lessons.
- **The review was independent.** In its own copy, the reviewer reran:
  - the build;
  - 191 host tests;
  - 100 instrumented tests on API 24 and 100 on API 36;
  - four pass–fail–pass mutations.

  It also captured 13 screenshots.
- **The review raised six findings, none blocking.** One had a product effect: a brief "No retired habits" can show
  before the entry catch-up settles. The creator accepted the current behaviour for it.
- **CI passed** on the final head, on API 24 and API 34.

## What worked

- **The queue carried every hand-off without loss.** A short task naming the sent file was enough for a new pane and
  for an idle one.
- **Different tools for builder and reviewer gave a real second look.** The reviewer reproduced a timing issue on
  unmodified code that the builder's tests could not see.
- **The creator's gates stayed in the lead pane.** The workers asked nothing in their panes.
- **Starting the reviewer when its first item was ready** kept it from sitting idle through the build.

## The missing mockup

**What happened.**
- The plan's design lock said: "the Retired habits screen has no separate render in the design note, so its layout is
  an implementation interpretation."
- No mockup of S117 was made. The creator first saw the screen's layout in the reviewer's screenshots, after the
  code was written.
- The creator approved the plan as a whole. Nobody asked them, as a separate question, whether they wanted to see
  this screen before it was built.

**Why.** Two texts allowed the skip, and the lead read them as permission:
- [Increment planning](../../.agents/skills/ht-increment-planning/SKILL.md#4-design-lock) asked for a mockup only "when
  the handoff has no approved visual direction". Here, the palette and the theme were already approved.
- The [design note](../prototypes/notes/DESIGN.md) said other screens "are designed as they are built".

An approved theme is not an approved screen. The previous increment had already shown the better practice: the empty
Review screen (S112) got its own mockup during planning. The builder, the reviewer and the first version of this retro
did not notice the gap either. The creator raised it.

**Change (the creator's decision, 2026-12-12).** The increment-planning flow creates mockups, and the creator sees
them before anything is handed to a builder.

| Where | Change |
| --- | --- |
| [Increment planning](../../.agents/skills/ht-increment-planning/SKILL.md) step 4 | Every screen the increment builds or changes gets a mockup: HTML rendered to PNG with headless Chrome, light and dark, real copy and tokens, with each layout-changing state side by side. A screen is skipped only when the creator says so, and their answer is recorded. |
| Increment planning step 6 and the stopping boundary | The mockup pictures are shown with the plan and approved together with it. They are saved under `docs/prototypes/exports/` and committed with the plan. Planning is not finished until the mockups are approved. |
| [Increment plan template](../../.agents/templates/increment-plan-template.md) | The design lock lists the mockup of every included screen, or the creator's answer that a screen needs none. |
| [Pane team](../../.agents/skills/ht-pane-team/SKILL.md) steps 2, 4, 6 and 7 | Nothing goes to a builder before the mockups are approved. The build item names them. The lead compares the builder's screenshots with them. The review item asks the reviewer to check the built screens against them. |
| [Screen implementation](../../.agents/skills/ht-screen-implementation/SKILL.md) inputs, [increment implementation](../../.agents/skills/ht-increment-implementation/SKILL.md) stage table, [harness index](../../.agents/README.md) | They name the approved mockups. |
| [Design note](../prototypes/notes/DESIGN.md) | "Designed as they are built" is replaced by the planning-time mockup rule, and the S112 mockup is listed. |

## The other lessons, and the change made

| Observation | Change |
| --- | --- |
| The plan said the screen shows only the settled state (D4), while the screen-state map allowed an intermediate one. The review caught it as F-01. | Planning step 6 and pane team step 2: before asking for approval, check that the plan and the map agree on every decision. |
| The method said to start the reviewer at step 3, before any review item existed. | Pane team step 3: start the reviewer when its first item is ready, unless a matching reviewer is already running. Keep the first task short and point it at the sent file. |
| The builder's local test result files were about 8 minutes older than its last code commit. The lead noticed this from the file times and told the reviewer to rerun the tests. | Pane team step 6: local results older than the last code commit are not evidence for it. |
| The first pull request body promised a CI comment the builder was not allowed to post. It also showed a local temporary path in a public repository. The lead corrected both. | Pane team step 6: check the body for local paths and for promised actions the builder may not take. |
| The re-review found two new wording slips in the fix's documents, which the lead's own check had missed. The method did not say what happens to findings raised by a re-review. | Pane team step 10: report them to the creator. A documents-only fix is verified by the lead, with no further re-review. A code or test fix gets one more bounded re-review. |
| The method said nothing about publishing a dry run. | Pane team, dry run section: a "Publishing a dry run" rule. |
| The reviewer replied `partial` for a finished review because questions for the creator remained. The template did not define the statuses. | Queue item template: definitions for `completed`, `partial`, `blocked` and `failed`. |

## Not changed

- The three-pane shape, the tool split, the queue layout and the creator's gates worked as written.
- Device ownership stayed with the harness skills. Only the pane holding the current item used an emulator, and the
  creator's own device was never touched.
- The API 24 emulator image cannot switch to dark mode, so dark mode was checked on API 36 only. That limitation
  belongs to the device-tier record.
- The Codex runtime probe for `ht-pane-team` fails intermittently with "applicable role does not match canonical
  links", on the unchanged skill too. It is left for a separate fix.

## Next run

The next increment run by the pane team is the test of this change. It passes if:
- the creator sees light and dark mockups of every included screen with the plan;
- the build item names those mockups;
- the review compares the built screens with them.
