# Progress

**Phase 3 – Milestones 4–13 in flight, pipelined.** The owner approved Milestone 3 on 2026-12-07, accepted the cursor
gap, and asked to run every remaining milestone to the end with no gates and no questions, using at most three agents
at a time. Plans for Milestones 4–13 are written and checked (each `docs/plans/milestone-N.md` carries its "Plan check
amendments"; checks in `docs/reviews/milestone-N-plan-check.md`).

| Milestone | Plan | Plan check | Runtime | Processor | End to end | Benchmarks | Review | Fixes | Records |
|---|---|---|---|---|---|---|---|---|---|
| 1–3 | done | done | done | done | done | done | done | done | done |
| 4 | done | done | done | done | done | done | done | done | done |
| 5 | done | done | done | done | done | done (thresholds partly set from measurement) | done | done | done except benchmark results |
| 6 | done | done | done | done | done | done (thresholds partly set from measurement) | done | done | done except benchmark results |
| 7 | done | done | done | done | done | done (thresholds partly set from measurement) | done | done | done except benchmark results |
| 8 | done | done | done | done | done | done (thresholds partly set from measurement) | done | done | done except benchmark results |
| 9 | done | done | done | done | done | done (thresholds partly set from measurement) | done | done | done except benchmark results |
| 10 | done | done | done | none needed | done | done (thresholds partly set from measurement) | done | done | done except benchmark results |
| 11 | done | done | done | done | done | to do | done | done | done except benchmark results |
| 12 | done | done | done | done | done | to do | done | done | done except benchmark results |
| 13 | done | done | done | done (legacy-path cleanup after the benchmarks merge) | running | to do | to do | to do | to do |
| 14 (guide) | done | done | skeleton running; pages to do | — | — | — | to do | to do | to do |

- Benchmarks run one milestone at a time on a quiet machine; JMH holds `/tmp/jmh.lock`, so verifies meanwhile use
  `-DargLine=-Djmh.ignoreLock=true`.
- Records (step 5) for Milestones 4–12 are written; benchmark results go with each benchmark step.
- For Milestone 13 and the guide: a user module that exports a package holding hosts needs `requires transitive
  be.imgn.ecs` ([processor-on-ecs](decisions/processor-on-ecs.md)).
- Dependency: inject 0.2.1-SNAPSHOT. x86-64 is unmeasured.
- Vision: [vision.md](vision.md) (edited only with the owner's approval); decisions: [DECISIONS.md](DECISIONS.md)

**Git:** repository `ecs/`, worktree branch `ecs-design` in `ecs/.claude/worktrees/ecs-design/`; sub-branches
`m<N>-<step>` under `.claude/worktrees/`, squashed onto `ecs-design`. Nothing is pushed.
