# Progress

**Phase 3 – complete: all 14 milestones implemented, verified and recorded.** The owner approved Milestone 3 on
2026-12-07, accepted the cursor gap, and asked to run every remaining milestone to the end with no gates and no
questions, using at most three agents at a time. Milestones 1 to 13 are implemented, tested, benchmarked, reviewed,
fixed and recorded; the guide (Milestone 14) is written, reviewed and carries the latest benchmark numbers. The final
`./mvnw clean verify` passes (b4c6714). Each
`docs/plans/milestone-N.md` carries its "Plan check amendments"; the checks and reviews are in `docs/reviews/`.

| Milestone | Plan | Plan check | Runtime | Processor | End to end | Benchmarks | Review | Fixes | Records |
|---|---|---|---|---|---|---|---|---|---|
| 1–3 | done | done | done | done | done | done | done | done | done |
| 4 | done | done | done | done | done | done | done | done | done |
| 5 | done | done | done | done | done | done (thresholds partly set from measurement) | done | done | done |
| 6 | done | done | done | done | done | done (thresholds partly set from measurement) | done | done | done |
| 7 | done | done | done | done | done | done (thresholds partly set from measurement) | done | done | done |
| 8 | done | done | done | done | done | done (thresholds partly set from measurement) | done | done | done |
| 9 | done | done | done | done | done | done (thresholds partly set from measurement) | done | done | done |
| 10 | done | done | done | none needed | done | done (thresholds partly set from measurement) | done | done | done |
| 11 | done | done | done | done | done | done (thresholds partly set from measurement) | done | done | done |
| 12 | done | done | done | done | done | done (thresholds partly set from measurement) | done | done | done |
| 13 | done | done | done | done (legacy path removed) | done | done (thresholds partly set from measurement) | done | done | done |
| 14 (guide) | done | done | skeleton and all 19 pages done | — | — | — | done | done | done |

- Benchmarks run one milestone at a time on a quiet machine; JMH holds `/tmp/jmh.lock`, so verifies meanwhile use
  `-DargLine=-Djmh.ignoreLock=true`.
- Records (step 5) for Milestones 4–12 are written; benchmark results go with each benchmark step.
- For Milestone 13 and the guide: a user module that exports a package holding hosts needs `requires transitive
  be.imgn.ecs` ([processor-on-ecs](decisions/processor-on-ecs.md)).
- Dependency: inject 0.2.1-SNAPSHOT, for its unreleased fixes and per-injector condition properties
  ([engine-composition](decisions/engine-composition.md)). x86-64 is unmeasured.
- Vision: [vision.md](vision.md) (edited only with the owner's approval); decisions: [DECISIONS.md](DECISIONS.md)

**Git:** repository `ecs/`, worktree branch `ecs-design` in `ecs/.claude/worktrees/ecs-design/`; sub-branches
`m<N>-<step>` under `.claude/worktrees/`, squashed onto `ecs-design`. Nothing is pushed.
