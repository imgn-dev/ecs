# Progress

**Phase 3 – Milestone 1, at the code gate.** Steps 1–7 of the [plan](plans/milestone-1.md) are done: runtime,
processor, end-to-end tests and benchmarks, built on [component-shapes](decisions/component-shapes.md). All 23 gated
benchmark ratios are met on the aarch64 machine ([results](benchmarks/milestone-1.md)); every allocation test reads
exactly 0 bytes; the [implementation review](reviews/milestone-1-implementation-review.md) is resolved.

- Awaiting: the owner's code-gate review of Milestone 1.
- Next, after the gate: Milestone 2 (structural changes, stores and tags): its plan, then implementation. Milestones
  4–13 are revised for component-shapes before their own plans. Milestone 14 (the guide) comes last.
- Dependency: inject 0.2.1-SNAPSHOT (fixes gathered for one inject release; pinned once released).
- x86-64 (AVX2 or wider) is unmeasured.

- Milestone: [milestone-1.md](milestones/milestone-1.md); notes: [plans/milestone-1-notes.md](plans/milestone-1-notes.md)
- Vision: [vision.md](vision.md) (edited only with the owner's approval); decisions: [DECISIONS.md](DECISIONS.md)

**Git:** repository `ecs/`, worktree branch `ecs-design` in `ecs/.claude/worktrees/ecs-design/`.
