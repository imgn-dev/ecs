# Progress

**Phase 3 – Milestone 2, implemented and reviewed; at its code gate.** The owner approved Milestone 1 at its code
gate on 2026-12-03. Milestone 2 (structural changes, stores and tags) follows its [plan](plans/milestone-2.md),
without a plan gate, at the owner's request.

- Done: steps 1–4 (runtime, processor, end-to-end tests, benchmarks), merged; the full reactor build passes. Every
  gated ratio is met, 31 of 31, and Milestone 1's 24 of 24 on the same build ([results](benchmarks/milestone-2.md));
  the `CommandsBenchmark` thresholds are the owner's of 2026-12-04, kept after a re-run against a `shapeBaseline`
  that reuses its lookups as the flush does ([benchmark-criteria](decisions/benchmark-criteria.md)).
- Done: step 5, the records (plan, milestone, decisions, benchmark results).
- Done: the [implementation review](reviews/milestone-2-implementation-review.md) (no blocker, 1 major, 4 minors),
  every finding fixed on branch `m2-fixes`.
- Next: the code gate.
- Milestones 4–13 are revised for component-shapes before their own plans. Milestone 14 (the guide) comes last.
- Dependency: inject 0.2.1-SNAPSHOT (fixes gathered for one inject release; pinned once released).
- x86-64 (AVX2 or wider) is unmeasured.

- Milestone: [milestone-2.md](milestones/milestone-2.md); Milestone 1: [plan](plans/milestone-1.md),
  [results](benchmarks/milestone-1.md)
- Vision: [vision.md](vision.md) (edited only with the owner's approval); decisions: [DECISIONS.md](DECISIONS.md)

**Git:** repository `ecs/`, worktree branch `ecs-design` in `ecs/.claude/worktrees/ecs-design/`.
