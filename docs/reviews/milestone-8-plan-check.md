# Milestone 8: plan check

A separate agent checked [the plan](../plans/milestone-8.md) against [the milestone](../milestones/milestone-8.md),
the vision, batched-observers.md and Milestones 5–7's plans. No blocker; every finding is folded into the plan's
"Plan check amendments".

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | System-only processor checks (aspects, values, filters, misplaced annotations, kind rule) would reject valid observers. | Each exempted, with a test. |
| 2 | major | The observer match array could be read past its end. | Grows for every table. |
| 3 | major | Add/create dedup by entity index drops events after index reuse. | Dedup on the full handle; none for creates. |
| 4 | major | Create runs still coalesced, losing add-then-remove events. | Split like other runs. |
| 5 | minor | Passes need a buffer drain. | `CommandBuffer.drain()`. |
| 6 | minor | Side buffers outside `track()`. | Reached by `track()`. |
| 7 | minor | Destroy hook costs a scan. | Per-table flag. |
| 8 | minor | Per-operation presence only for tracked components. | Also for observed adds. |
| 9 | minor | `observers(context)` order vs `built()`. | Before. |
| 10 | minor | `ObserverInfo.all()` default couldn't exclude `@Nullable`. | Redefined; `withAspect` chained. |
| 11 | minor | `begin()`/`since()` for query-only filters. | Generated. |
| 12 | minor | Between-ticks failure path doesn't exist yet. | Added, with cleanup. |
