# Sample Habit Tracker — Agent Guide

Shared instructions for Codex and Claude Code. Codex reads this file directly; Claude Code imports it from `CLAUDE.md`.

## Project snapshot

- Android app written in Kotlin with Jetpack Compose and Material 3.
- The primary module is `:app`.
- Application package: `com.codetutor.samplehabittrackerapp`.
- Minimum supported Android version: API 24.

## Working conventions

- Keep changes focused on the requested feature or fix; preserve unrelated local work.
- Prefer idiomatic Kotlin and Compose. Keep UI state explicit and make composables small and testable.
- Put production Kotlin under `app/src/main/java/` and unit tests under `app/src/test/java/`.
- Add or update tests when behavior changes, especially for business logic and state transformations.
- Do not add dependencies, change SDK levels, or alter Gradle configuration unless the task requires it.

## AI harness

Before creating, editing, moving, or renaming skills, roles, templates, supporting
resources, or harness entry points, read the shared [authoring standard](.agents/authoring.md)
and complete its validation and evidence checklist before handoff.

Read the shared [AI harness index](.agents/README.md) to select the applicable
workflow, then follow its linked canonical skill, role, and templates. The index
is the shared starting point for Codex and Claude; keep workflow routing there
and method instructions in their existing skills.

For repository orientation, feature planning, implementation impact, debugging,
code review, test discovery, documentation, architecture, and handoffs, start
with the shared [Graphify guidance](.agents/skills/ht-graphify/SKILL.md) when a
current graph is available. Use graph results to locate evidence and verify
material conclusions against current source. If the graph is unavailable or
stale, state that limitation and continue with direct inspection. Existing
workflow decision gates and approved documents retain their authority.

## Useful commands

Run commands from the repository root:

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
```

For instrumented tests, the API 36 tier runs on a Gradle Managed Device:

```bash
./gradlew :app:pixel2Api36DebugAndroidTest
```

The API 24 tier (mandatory for SQL guard and migration evidence) needs the
`habit_api24` AVD booted and pinned to its serial; see
[the foundation record](docs/implementation/foundation.md#api-24-on-apple-silicon):

```bash
ANDROID_SERIAL=<serial of the habit_api24 AVD> ./gradlew :app:connectedDebugAndroidTest
```

## Continuous integration

- `harness-check.yml` validates the harness. `android-tests.yml` runs assemble, host tests and lint on every app change, and the
  instrumented suite on API 24 and API 34 (x86_64 images on hosted runners).
- Pull requests are merged only after review and the creator's approval; do not stack them or merge them yourself.

## Before handing work back

- Run the narrowest relevant Gradle checks when the local Android toolchain is available.
- Summarize changed files, validation performed, and anything that still needs a device, emulator, or product decision.

## Pane team and queue

In Herdr, this workspace can deliver an increment with three panes. The lead's method is
[pane team](.agents/skills/ht-pane-team/SKILL.md).

| Pane | Agent name | Does |
| --- | --- | --- |
| Lead | `sample-habit-tracker/lead` | Plans increments with the user, hands out every item, verifies every reply, asks the user at each gate |
| Builder | `sample-habit-tracker/builder` | Builds one approved increment to an open pull request, then addresses its review |
| Reviewer | `sample-habit-tracker/reviewer` | Reviews the pull request on a different tool from the builder, posts the review, re-reviews fixes |

Every pane follows these rules:

- Only the lead hands out work and talks to the Herdr coordinator. Builder and reviewer never message each other.
- A worker does only the queue item it was sent, within the actions its envelope lists. A question, a scope change or
  a choice the documents do not settle goes back as `Status: partial` with a recommendation. If the user answers you
  in your pane, record the answer and its date in your reply.
- Reply by writing `.herdr/queue/replies/<id>.md` (as `<id>.md.tmp`, then renamed) in the format of the
  [queue item template](.agents/templates/pane-queue-item-template.md). Then report with the line the envelope
  gives, `herdr-orch notify-lead "Reply ready: <id> (<status>)" --path <reply file>` (the coordinator's shared helper
  protocol), and say in your pane only that the reply is written, with the report ID and delivery status.
- One writer per checkout. The builder holds the main checkout while it has an item. The reviewer never writes to the
  repository and builds in a copy outside it. The lead writes to the checkout only when no builder holds it.
- No pane merges. The user merges.

`.herdr/` (queue, status notes, outcomes, team record) is local runtime data and stays out of Git.

## Herdr status note and checkpoint (v2)

When you run inside Herdr (the `HC_TERMINAL_ID` environment variable is set), keep a status note that is also your **checkpoint**: a short record of the task you are working on now, good enough for a fresh session (after `/clear`, a lost conversation or a switch to another agent kind) to carry on without the user re-explaining. The coordinator, `board` and the Herdr Agents panel read its top lines; the harness reads its header block to check it against git. Nobody else reads the rest unless the user asks. This applies to every agent in this workspace, including helpers a lead starts.

- **File:** `.herdr/status/<HC_TERMINAL_ID>.md` in your project folder, for example `.herdr/status/t5.md`. Create the folder if it is missing. The file is local; keep it out of Git. Write it as a regular file, not a link.
- **One task:** the checkpoint describes what you are working on now. It points into your workspace's own tracking (an issue, plan item, queue entry or request ID); it does not replace it.

### Format

```markdown
Goal: Ship FR-65 export retries
State: Retry queue merged; backoff tests failing on CI
Next: Fix the flaky timer in test_backoff
Needs you: Keep 3 retries or raise to 5?        (only when blocked on the user)

Agent: youtube-creator-ops/builder
Task: GH #151 (FR-65)
Revision: 7
Updated: 2026-11-25T10:42+05:30
Branch: fr-65-retries
HEAD: 3c9e1a2

## Acceptance
- Retries survive a worker restart; CI green
## Done
- Retry queue (PR #150, merged)
## In flight
- [unknown] CI run 8812 after force-push
- [known] Local test_backoff fails: timer flake
## Decisions
- Exponential backoff, cap 5 min (user, 2026-11-24)
## Tests run
- `pytest tests/test_backoff.py`: 1 failed (timer)
## Next steps
- Pin the timer; re-run CI
```

- **Status lines** (first, unchanged from v1): `Goal:` what you are working on, `State:` what is done and in progress, `Next:` the next step or what blocks you. One short line each.
- **Header block**, one `Key: value` line each:
  - `Agent:` your logical name, `<workspace>/<role>`. A lead is `<workspace>/lead`. A helper's name is given by its lead, which writes the helper's first checkpoint with this line; keep the line as it is. If you have no name yet, leave the line out.
  - `Task:` the reference in your workspace's own tracking. The harness copies this line into its index, so in a private workspace (financial-analysis, career) use an opaque reference such as an ID, never a description.
  - `Revision:` a number; add 1 every time you rewrite the checkpoint.
  - `Updated:` when you wrote it, as an ISO 8601 time with a zone (`2026-11-25T10:42+05:30`). The harness takes the age from the file's own time; this line is your record.
  - `Branch:` and `HEAD:` the git branch and short commit you were on when you wrote it. Leave them out outside git.
- **Sections**, in this order, short bullets: `## Acceptance` (what "done" means), `## Done`, `## In flight` (each item starts `[known]` or `[unknown]`: is its outcome known? Something started but not confirmed, such as a CI run, a deploy or a push, is `[unknown]`), `## Decisions` (with who decided and when), `## Tests run` (command and result), `## Next steps`.

### When to write it

Rewrite it (and bump `Revision`) when you start a task, reach a milestone, finish, or get stuck; when the harness asks (the shutdown stop message, before a handoff); and before you would lose context (a planned `/clear`). Do not update it on every turn.

### When you start or are re-oriented

If you are told your checkpoint exists (after `/clear`, compaction, a crash or a fresh start), read it before continuing. It is a claim, not proof: check `Branch`, `HEAD` and the `[unknown]` items against the repo and the real state, fix the checkpoint if it is wrong, then carry on from `Next steps`.

### Compacting and clearing

When an agent is compacted or cleared is decided by each workspace's own rules; the coordinator sets no rule for agents to adopt (the user's decision, 2026-11-26). In herdr-coordinator the user compacts and clears agents by hand. The `herdr-orch` operations stay available: the user can ask root to run one.

### When you need the user

If you have a question tool that waits for the answer, use it. Otherwise add a `Needs you: <the question, on one line>` line right after `Next:`, ask the same question in your reply, and stop. The user answers in your pane. Remove that line when you continue.

### What the harness does with it

It reads only the header block and counts `[unknown]` items; it stores that metadata (name, task reference, revision, time, branch, HEAD, flags) in a local index, never the text. `board`, the closing report and the resume plan show the checkpoint's age and flags: **stale** when the branch or HEAD has moved since it was written or you have worked about 20 turns since the revision, and the number of `[unknown]` items. A flag is a reminder; nothing blocks on it. The harness never writes your checkpoint.
