# Progress

**Phase 3 – Milestone 1, spike gate: revisions for the accessor model, in review.** The owner chose accessors (aarch64
result alone) and made exact per-thread allocation counts the allocation gate. The vision, the records and Milestones
1–3 are revised for it; next, separate-agent reviews (the vision, each of Milestones 1–3, then an audit of the set),
fixes, and the owner's gate on the revisions.

- Decisions: [accessor-components](decisions/accessor-components.md),
  [benchmark-gates](decisions/benchmark-gates.md); index: [DECISIONS.md](DECISIONS.md)
- Revised: [vision.md](vision.md), [milestone-1.md](milestones/milestone-1.md),
  [milestone-2.md](milestones/milestone-2.md), [milestone-3.md](milestones/milestone-3.md),
  [milestones index](milestones/index.md)
- Spike report: [benchmarks/milestone-1-spike.md](benchmarks/milestone-1-spike.md); implementation notes:
  [plans/milestone-1-notes.md](plans/milestone-1-notes.md)
- The Milestone 1 plan ([plans/milestone-1.md](plans/milestone-1.md)) is written for flyweights: steps 3–7 are re-planned
  after this gate (compliance check, then the plan gate); steps 1–2 are done.

**Next:** reviews of the revisions; then the gate. Milestones 4–13 are revised before their plans.

**Git:** repository `ecs/`, worktree branch `ecs-design` in `ecs/.claude/worktrees/ecs-design/`; `main` holds one root
commit with the skeleton and the vision; later work commits on `ecs-design`.
