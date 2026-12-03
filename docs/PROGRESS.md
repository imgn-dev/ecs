# Progress

**Phase 3 – Milestone 1, implementation (steps 3 and 4 in parallel).** The owner approved the vision for
[component-shapes](decisions/component-shapes.md), accepted all Phase 2 deltas, ruled `final` instance fields a compile
error, and asked to go straight to implementation (no milestones or plan gate unless something blocks). Milestones 1–3
and the [Milestone 1 plan](plans/milestone-1.md) are revised and reviewed
([review](reviews/milestones-1-3-shapes-review.md)).

- Step 3 (runtime, `ecs`): branch `m1-runtime` in `.claude/worktrees/m1-runtime`.
- Step 4 (processor, `ecs-processor`): branch `m1-processor` in `.claude/worktrees/m1-processor`.
- Next: merge both into `ecs-design`, then step 5 (end to end), step 6 (benchmarks and report), step 7 (records),
  implementation review, code gate.

- Milestone: [milestone-1.md](milestones/milestone-1.md); notes: [plans/milestone-1-notes.md](plans/milestone-1-notes.md)
- Vision: [vision.md](vision.md) (edited only with the owner's approval); decisions: [DECISIONS.md](DECISIONS.md)

**Git:** repository `ecs/`, worktree branch `ecs-design` in `ecs/.claude/worktrees/ecs-design/`; step branches are
squashed and merged into it.
