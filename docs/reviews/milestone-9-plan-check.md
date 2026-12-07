# Milestone 9: plan check

A separate agent checked [the plan](../plans/milestone-9.md) against [the milestone](../milestones/milestone-9.md),
the vision, relationships.md and Milestones 5–8's plans. No blocker; every finding is folded into the plan's
"Plan check amendments".

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | Remapping before a create run is applied throws on a value naming the run's own entity. | Remap inside the run, after the operand resolves. |
| 2 | major | Non-regression omitted most Milestone 1–2 gates. | All rerun. |
| 3 | major | No module-path test of `ChildOf` from user code. | `ModuleLayer` test in `ecs-tests`. |
| 4 | minor | Destruction worklist could overflow. | Dedup at push. |
| 5 | minor | Unlinked marker ambiguous with zero-filled arrays. | `0` is unlinked. |
| 6 | minor | Destroy fast path unstated. | Skips the worklist. |
| 7 | minor | Stale sentence about `StoreSupport` methods. | Void. |
| 8 | minor | Remapping order vs skipped runs. | After the operand resolves. |
