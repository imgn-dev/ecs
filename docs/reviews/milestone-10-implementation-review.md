# Milestone 10: implementation review

A separate agent reviewed the runtime (ec0f3c0) and end-to-end tests (d60114a) against
[the plan](../plans/milestone-10.md) and [the milestone](../milestones/milestone-10.md), as the code stands after
Milestones 11–13. No blocker, no major.

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | minor | `derive()` and `build()` carry relationship targets unchecked, so a template whose target died builds; `with` and snapshot reads refuse a dead target. | Pending. |
| 2 | minor | `spawnInto`'s one-at-a-time fallback is tested only through dead template targets (not an observed removal, not a dead per-spawn target). | Pending. |
| 3 | minor | The equivalence suite never removes the template's own relationship. | Pending. |
| 4 | minor | Test gaps: accessor-shape provisional reference in `with`, template tables vs systems built later, state checks from a real system and observer, no stamp columns on template tables, spawns from a `@Parallel` chunk buffer. | Pending. |
| 5 | minor | The copy memo holds one entry: interleaved recipes re-plan every spawn (no allocation). | Noted for `TemplateBenchmark`; no change. |
| 6 | minor | The fallback evaluates `targetsAlive()` twice. | No change. |
