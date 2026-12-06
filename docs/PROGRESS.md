# Progress

**Phase 3 – Milestone 3, implemented and reviewed; at its code gate.** The owner approved Milestone 2 at its code
gate on 2026-12-06 and asked for Milestone 3 without a plan gate. Milestone 3 (aspects and queries) follows its
[plan](plans/milestone-3.md).

- Done: steps 1–4 (runtime, processor, end-to-end tests, benchmarks), merged; the full reactor build passes from a
  local repository without `be.imgn.ecs` artifacts. Every gate is met, 49 of 49, Milestones 1 and 2's included, and
  the non-regression of `WorldChurnBenchmark` and `CommandsBenchmark`, 8 of 8 ([results](benchmarks/milestone-3.md)).
  `QueryBenchmark` scan and `CursorScanBenchmark` thresholds were set from measurement, 0.10 and 0.20 against the
  milestone's 0.70; `pairs` measured 0.10, below its 0.50 flag ([benchmark-criteria](decisions/benchmark-criteria.md)).
- Done: step 5, the records (plan, milestone sketch, decisions, benchmark results).
- Done: the [implementation review](reviews/milestone-3-implementation-review.md) (no blocker, 3 majors, 7 minors),
  every finding resolved or recorded.
- Next: the code gate. Awaiting the owner: whether to add a counted iteration (per-table row ranges or a generated
  query loop) to close the cursor gap, or accept it.
- Milestones 4–13 are revised for component-shapes before their own plans. Milestone 14 (the guide) comes last.
- Dependency: inject 0.2.1-SNAPSHOT (fixes gathered for one inject release; pinned once released).
- x86-64 (AVX2 or wider) is unmeasured.

- Milestone: [milestone-3.md](milestones/milestone-3.md); Milestone 2: [plan](plans/milestone-2.md),
  [results](benchmarks/milestone-2.md)
- Vision: [vision.md](vision.md) (edited only with the owner's approval); decisions: [DECISIONS.md](DECISIONS.md)

**Git:** repository `ecs/`, worktree branch `ecs-design` in `ecs/.claude/worktrees/ecs-design/`.
