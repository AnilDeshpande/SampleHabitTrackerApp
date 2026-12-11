# Pane team dry run retro — 2026-12-12

**Status: proposal for creator review.** This retro covers the first run of the
[pane team](../../.agents/skills/ht-pane-team/SKILL.md) method, on 2026-12-11 and 2026-12-12. The increment was the
empty Retired habits screen (S116 → S117 → S118). It was built and reviewed locally on `dry-run/retired-empty`, and
then, by the creator's choice, published as [PR #9](https://github.com/AnilDeshpande/SampleHabitTrackerApp/pull/9).
The method changes this retro proposes are in the same pull request.

## What ran

| Pane | Tool and model | Items |
| --- | --- | --- |
| Lead | Claude Code, `claude-opus-5-5`, high | Planning with the creator; every hand-out and verification |
| Builder | Claude Code, `claude-sonnet-5-5`, high | `build-retired-empty-01` (four layers and the record), `address-dry-retired-empty-01` (review round 1), `build-retired-empty-02` (two wording fixes, push, pull request, CI) |
| Reviewer | Codex CLI, `gpt-6.2-sol`, high | `review-dry-retired-empty-01` (full review), `rereview-dry-retired-empty-01` (bounded re-review), `review-pr9-01` (published the review) |

Six queue items, each with a reply file and a `Reply ready` message to the lead. Builder and reviewer never messaged
each other. The creator answered three times at the lead: the plan and the tool choice; the review's findings; and
the end-of-run choices (fix two wording slips, publish the branch, write this retro).

The review was independent: the reviewer reran the build, 191 host tests, 100 instrumented tests on API 24 and 100 on
API 36 in its own copy, ran four pass–fail–pass mutations and captured 13 screenshots. It raised six findings, none
blocking. The creator accepted the current behaviour for the one with a product effect (a brief "No retired habits"
before the entry catch-up settles). CI on the final head passed on API 24 and API 34.

## What worked

- The queue carried every hand-off without loss. A short task naming the sent file was enough for a new pane and for
  an idle one; no doorbell script was needed.
- Different tools for builder and reviewer gave a real second look: the reviewer reproduced a timing issue on
  unmodified code that the builder's tests could not see.
- The dry run kept the creator's gates in the lead pane. The workers asked nothing in their panes.
- Starting the reviewer only when its first item was ready kept it from sitting idle through the build.

## What we learned, and the change proposed

| Observation | Change |
| --- | --- |
| The lead's plan said the screen shows only the settled state (D4), while the screen-state map allowed an intermediate one. The review caught it as F-01. | Step 2: check that the plan and the map agree on every decision before asking for approval. |
| The method said to start the reviewer at step 3, before any review item exists. | Step 3: start the reviewer when its first item is ready, unless a matching one is running. Keep the first task short and point it at the sent file. |
| The builder's local test result files were about 8 minutes older than its last code commit. The lead noticed from file times and told the reviewer to rerun. | Step 6: local results older than the last code commit are not evidence for it; say so in the review item. |
| The first pull request body promised a CI comment the builder was not allowed to post, and showed a local temp path in a public repository. The lead corrected both. | Step 6: check the body for local paths and for promised actions the builder may not take. |
| The re-review, sent because the fix renamed a test, found two new wording slips in the fix's documents that the lead's own check had missed. The method did not say what happens to findings raised by a re-review. | Step 10: report them to the creator; a documents-only fix is verified by the lead with no further re-review; a code or test fix gets one more bounded re-review. |
| The method said nothing about publishing a dry run. The creator chose to, and it took one builder item and one reviewer item. | Dry run section: a "Publishing a dry run" rule with both items. |
| The reviewer replied `partial` for a finished review because creator questions remained; the template did not define the statuses. | Queue item template: define `completed`, `partial`, `blocked` and `failed`. |

## Not changed

- The three-pane shape, the tool split, the queue layout and the creator's gates worked as written.
- Device ownership stayed with the harness skills, as the creator decided. Only the pane holding the current item
  used an emulator, and the creator's own device was never touched.
- The API 24 emulator image cannot switch to dark mode, so dark was checked on API 36 only. That limitation belongs to
  the device-tier record, not this method.
