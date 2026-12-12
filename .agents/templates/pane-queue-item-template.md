# Pane queue item

The lead adds the envelope below to the end of every prompt it sends to a builder or reviewer pane, and saves the whole
prompt as `.herdr/queue/sent/<id>.md`. The worker answers with a reply in the format that follows. The method is
[pane team](../skills/ht-pane-team/SKILL.md).

## Envelope

---

**Queue item `<id>`**, from the lead pane `<lead terminal>`, written `<date, time and zone>`.

- **You are** `sample-habit-tracker/<builder or reviewer>`. Write your checkpoint with this name and `Task: <id>`.
- **Authorized actions:** `<exact list, for example "commit on <branch>; push it and open the PR against main" or
  "local commits only, no push" or "post this review on PR <N>" or "reply to the review threads, do not resolve them">`.
  Anything else is not authorized.
- **Not yours to decide:** merging (the creator merges), resolving threads, product decisions, changes to approved
  scope or documents, and anything the sources do not settle. Stop and reply `Status: partial` with the question and
  your recommendation.
- **If the creator answers you in your pane,** act on it and record the answer, its date and what it changed in your reply.
- **Checkout:** `<builder: the main checkout, branch <branch>; reviewer: read-only; build and mutate in a copy under
  $TMPDIR/sample-habit-tracker-review/<id>, made with git archive, with local.properties copied in>`.
- **Attribution:** use the commit and pull request attribution lines your own session provides.
- **Do not** message other panes, start agents, merge, or push to `main`.
- **Reply:** write `<repository>/.herdr/queue/replies/<id>.md.tmp`, then rename it to `<id>.md`.
- **Report:** When the task is complete or blocked, run
  `herdr-orch notify-lead "Reply ready: <id> (<status>)" --path <repository>/.herdr/queue/replies/<id>.md`.
  Include the report ID and delivery status in your final reply: in your pane, say only that the reply for `<id>` is
  written, with the report ID and delivery status `notify-lead` printed. If `notify-lead` fails, run
  `hc send <lead terminal> "Reply ready: <id> (<status>)"` instead and say so.

---

## Reply

Status values: `completed` when the item's work is done, even if questions for the creator remain (list them under
Questions and decisions); `partial` when the work stopped short and waits on an answer; `blocked` when it could not
start or go on (for example the checkout or the pull request did not match the item); `failed` when it ran and did not
succeed.

```markdown
Status: completed | partial | blocked | failed
PR: #<N> at <full head SHA>            (build and address items; "none, dry run at <SHA>" in a dry run)
Verdict: <verdict>; merge-blocking: <yes or no>   (review and re-review items)

## Result
What was done, in plain words, with the branch, commits and links.

## Evidence
Commands run and their results (counts, devices with serials and API levels, CI runs by ID). Label results that
came from CI or from another pane, and say what you did not run and why.

## Findings
Review items: the finding register rows or a link to the posted review. Address items: each finding ID with its
fix commit, test and thread reply.

## Questions and decisions
Questions for the creator with your recommendation. Answers the creator gave in this pane, with dates.

## Not done
Anything left, and any action you were not authorized to take.
```
