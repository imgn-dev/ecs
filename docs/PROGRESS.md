# Progress

**Phase 3 – Milestone 1, step 4: implementation, stopped at the spike gate (awaiting the owner).** Implementation
steps 1 (build scaffolding) and 2 (spike) are done. On aarch64 accessors win (G = 3.44, [3.27, 3.61]); x86-64 is
unmeasured, so the owner decides: supply x86-64 numbers, or decide on the aarch64 result. Also put to the owner: the
allocation criterion, which JMH's `-prof gc` cannot apply to slow benchmarks.

- Spike report: [benchmarks/milestone-1-spike.md](benchmarks/milestone-1-spike.md)
- Milestone: [milestone-1.md](milestones/milestone-1.md); plan: [plans/milestone-1.md](plans/milestone-1.md);
  implementation notes: [plans/milestone-1-notes.md](plans/milestone-1-notes.md)
- Milestones: [index](milestones/index.md) (13 documents, approved by the owner)
- Vision: [vision.md](vision.md) (approved); decisions: [DECISIONS.md](DECISIONS.md)

**Next:** flyweights chosen → step 3 (runtime). Accessors chosen → revise the vision, the records and Milestones 1–3
(and 4–13 before their plans) before any code generation.

**Git:** repository `ecs/`, worktree branch `ecs-design` in `ecs/.claude/worktrees/ecs-design/`; `main` holds one root
commit with the skeleton and the vision; later work commits on `ecs-design`.
