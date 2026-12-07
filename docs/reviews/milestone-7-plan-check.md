# Milestone 7: plan check

A separate agent checked [the plan](../plans/milestone-7.md) against [the milestone](../milestones/milestone-7.md),
the vision, change-detection.md and Milestones 4–6's plans. No blocker; every finding is folded into the plan's
"Plan check amendments".

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | Stamping covered only `apply` runs and `addValue`; `createInto`, `addFrom` and appended rows could read stale stamps. | Every add path stamps; `append` initialises the cells. |
| 2 | major | Pass start keyed on pooled cursors only; a dedicated cursor would restart the pass. | Per-query open count over both kinds. |
| 3 | major | Non-regression gated benchmarks the milestone doesn't, with a fully fenced counter on every run. | Only `IterationBenchmark` gated; weakest correct ordering. |
| 4 | major | Filter-only components had no id in the generated system. | Constructor ids from `create`. |
| 5 | minor | One touched flag moved every tracked component's latest stamp. | One flag per component. |
| 6 | minor | Catch conditions unstated. | Tracked, accessor members, present. |
| 7 | minor | No seam for clamp and wrap tests. | Package-private seam. |
| 8 | minor | Comparing writes tested only with hand-written stores. | `ecs-tests` case through a generated store. |
| 9 | minor | Remove-then-re-add stamping undecided. | Fresh add; recorded in change-detection.md. |
