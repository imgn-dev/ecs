# Milestone 5: plan check

A separate agent checked [the plan](../plans/milestone-5.md) against [the milestone](../milestones/milestone-5.md)
and Milestone 4's plan. No blocker; every finding is folded into the plan's "Plan check amendments".

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | Standalone systems kept out of `Schedule` would also leave Milestone 4's engine-build checks (host presence, precise targets) blind to them. | The checks see every `SystemInfo`; only graph nodes exclude standalone systems. |
| 2 | minor | The interim one-argument `GeneratedSystem` constructor leaves a non-null host unset. | Host `@Nullable` until step 2. |
| 3 | minor | A system's own tick: shared helper or one-element group path was unclear. | Shared helper, flag checked outside, group loop untouched. |
| 4 | minor | The `HostStep` places that must see `@Standalone` were not listed. | Listed, each tested. |
| 5 | minor | Which field carries an activation operation's target was unclear. | Slot indexes `switches`; operand 0; cleared with the buffer. |
| 6 | minor | `flush = true` with a null group was accepted. | Rejected. |
