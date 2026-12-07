# Progress

**Phase 3 – Milestones 4–13 in flight, pipelined.** The owner approved Milestone 3 on 2026-12-07, accepted the cursor
gap, and asked to run every remaining milestone to the end with no gates and no questions, using at most three agents
at a time. Plans for Milestones 4–13 are written and checked (each `docs/plans/milestone-N.md` carries its "Plan check
amendments"; checks in `docs/reviews/milestone-N-plan-check.md`).

| Milestone | Plan | Plan check | Runtime | Processor | End to end | Benchmarks | Review | Fixes | Records |
|---|---|---|---|---|---|---|---|---|---|
| 1–3 | done | done | done | done | done | done | done | done | done |
| 4 | done | done | done | done | done | done | done | done | to do |
| 5 | done | done | done | done | done | running | done | 5 of 6 (the last in the benchmark fork) | to do |
| 6 | done | done | done | done | done | running | done | done | to do |
| 7 | done | done | done | done | done | running | done | done | to do |
| 8 | done | done | done | done | done | running | done | done | to do |
| 9 | done | done | done | done | done | running | running | to do | to do |
| 10 | done | done | done | none needed | running | running | to do | to do | to do |
| 11 | done | done | done | done | to do | to do | to do | to do | to do |
| 12 | done | done | done | done | to do | to do | to do | to do | to do |
| 13 | done | done | done | done (legacy-path cleanup after the benchmarks merge) | to do | to do | to do | to do | to do |
| 14 (guide) | to do | to do | — | — | — | — | to do | to do | to do |

- Benchmarks run one milestone at a time on a quiet machine; JMH holds `/tmp/jmh.lock`, so verifies meanwhile use
  `-DargLine=-Djmh.ignoreLock=true`.
- Records (step 5) per milestone: benchmark results, `DECISIONS.md` lines, decision-record amendments, milestone sketch
  amendments.
- For Milestone 13 and the guide: a user module that exports a package holding hosts needs `requires transitive
  be.imgn.ecs`, since generated public classes use ecs and inject types (javac `[exports]` lint under `-Werror`).
- Dependency: inject 0.2.1-SNAPSHOT. x86-64 is unmeasured.
- Vision: [vision.md](vision.md) (edited only with the owner's approval); decisions: [DECISIONS.md](DECISIONS.md)

**Git:** repository `ecs/`, worktree branch `ecs-design` in `ecs/.claude/worktrees/ecs-design/`; sub-branches
`m<N>-<step>` under `.claude/worktrees/`, squashed onto `ecs-design`. Nothing is pushed.
