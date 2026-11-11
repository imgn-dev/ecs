# Progress

**Phase 3 – Milestone 1, spike gate: awaiting the owner's approval of the component-shape proposal.** Steps 1
(build scaffolding) and 2 (spike) are done. The owner's direction: components are whatever the user wants (fields,
accessors, or both); the docs may guide towards the faster accessors but never force them; the only restriction is
that the type is not `final`. The proposal: [component-shapes](decisions/component-shapes.md) (status proposed).
`vision.md` is restored to the text the owner approved (`main`). The milestones still carry Phase 2 details that
conflict with it; they await the owner's decision, item by item, and the vision is not edited meanwhile.

- Spike report: [benchmarks/milestone-1-spike.md](benchmarks/milestone-1-spike.md); implementation notes:
  [plans/milestone-1-notes.md](plans/milestone-1-notes.md)
- Milestone: [milestone-1.md](milestones/milestone-1.md); plan: [plans/milestone-1.md](plans/milestone-1.md)
- Vision: [vision.md](vision.md) (approved; never edited without the owner's explicit request); decisions:
  [DECISIONS.md](DECISIONS.md)

**Next:** once the owner approves the proposal, write the vision change (§3.2, §4.1, §4.3, §10.1) and the
Milestone 1–3 changes it implies, then re-plan Milestone 1 steps 3–7 (plan gate). Also pending: the allocation gate
(the owner chose exact per-thread counts over JMH's `-prof gc`), recorded with the same change.

**Git:** repository `ecs/`, worktree branch `ecs-design` in `ecs/.claude/worktrees/ecs-design/`; `main` holds one root
commit with the skeleton and the vision; later work commits on `ecs-design`.
