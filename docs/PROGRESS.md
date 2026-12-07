# Progress

**Phase 3 – Milestones 4–13 in flight, pipelined.** The owner approved Milestone 3 on 2026-12-07, accepted the cursor
gap, and asked to run every remaining milestone to the end with no gates and no questions, using at most three agents
at a time. Plans for Milestones 4–13 are written and checked (each `docs/plans/milestone-N.md` carries its "Plan check
amendments"; checks in `docs/reviews/milestone-N-plan-check.md`).

| Milestone | Runtime | Processor | End to end | Benchmarks | Review | Fixes |
|---|---|---|---|---|---|---|
| 4 | done | done | done | measuring (m4-bench) | done | done; `processor-on-ecs.md` with the records |
| 5 | done | done | done | after M4's | done | 2–6 done; 1 (remove `GeneratedSystem(SystemInfo)`) after M4's benchmarks |
| 6 | done | done | done | after M4's | [done](reviews/milestone-6-implementation-review.md) | done |
| 7 | done | done | done | after M4's | [done](reviews/milestone-7-implementation-review.md) | 2–6 done |
| 8 | done | done | running (m8-e2e) | — | — | — |
| 9 | processor running (m9-processor) | | | | | |
| 10–13 | planned | | | | | |
| 14 | the guide, planned last | | | | | |

- Benchmarks run one milestone at a time on a quiet machine; JMH holds `/tmp/jmh.lock`, so verifies meanwhile use
  `-DargLine=-Djmh.ignoreLock=true`.
- Records (step 5) per milestone: benchmark results, `DECISIONS.md` lines, decision-record amendments, milestone sketch
  amendments.
- Open issue: an anonymous class implementing a `@Component` interface in user code makes a processor generate a
  reference to `Outer$1`, which does not compile (seen in `ecs-tests`, worked around with a named class); to
  investigate with Milestone 8's review.
- Dependency: inject 0.2.1-SNAPSHOT. x86-64 is unmeasured.
- Vision: [vision.md](vision.md) (edited only with the owner's approval); decisions: [DECISIONS.md](DECISIONS.md)

**Git:** repository `ecs/`, worktree branch `ecs-design` in `ecs/.claude/worktrees/ecs-design/`; sub-branches
`m<N>-<step>` under `.claude/worktrees/`, squashed onto `ecs-design`. Nothing is pushed.
