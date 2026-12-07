# Milestone 9: implementation review

A separate agent reviewed the processor (a1517c3), runtime (93bfceb) and end-to-end tests (6069863) against
[the plan](../plans/milestone-9.md) and [the milestone](../milestones/milestone-9.md), as the code stands after
Milestones 10–13. No blocker, no major.

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | minor | Flush remapping reads two per-component arrays for every operation, beyond the plan's one read (`CommandBuffer:473`). | Pending. |
| 2 | minor | `addValue` reads two arrays on its new-row path; `destroyRow` re-reads `relations` (`WorldImpl:905`, `:931`). | Pending. |
| 3 | minor | `@EntityRef` on a field of a non-final system host compiles silently (`ReferenceStep:90`). | Pending. |
| 4 | minor | "World unchanged" assertions in `RelationshipAddsTest` don't check the row, table or links. | Pending. |
| 5 | minor | `processor-on-ecs.md` doesn't exist. | Pending: written with the records. |
