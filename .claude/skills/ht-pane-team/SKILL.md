---
name: ht-pane-team
description: "Run this workspace's three-pane team in Herdr as its lead: plan an increment with the creator, hand the build and the review to a builder pane and a reviewer pane through the local queue, verify every reply against git, the pull request and CI, relay findings, keep the creator's gates, and reset the panes between increments. Also runs a local dry run on a branch without pushing. Use in the lead pane when the creator wants an increment delivered by the pane team."
---

Read [the canonical skill](../../../.agents/skills/ht-pane-team/SKILL.md) and follow it for the request as the lead
pane. The builder and reviewer panes take their roles from the skills they run. Resolve supporting files
from `.agents/skills/ht-pane-team/` relative to the repository root. The canonical method owns behavior and gates.
