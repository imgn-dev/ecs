# Milestone 9: implementation review

A separate agent reviewed the processor (a1517c3), runtime (93bfceb) and end-to-end tests (6069863) against
[the plan](../plans/milestone-9.md) and [the milestone](../milestones/milestone-9.md), as the code stands after
Milestones 10–13. No blocker, no major.

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | minor | Flush remapping reads two per-component arrays for every operation, beyond the plan's one read (`CommandBuffer:473`). | Fixed: `referenceColumns` is read first and `relationTarget` only for a component with reference columns (a relationship's target is one of them), so a plain operation costs one read. |
| 2 | minor | `addValue` reads two arrays on its new-row path; `destroyRow` re-reads `relations` (`WorldImpl:905`, `:931`). | Fixed: `destroyRow` takes the `relations` `destroyEntity` read; `addValue` reads `relationTargets` once. |
| 3 | minor | `@EntityRef` on a field of a non-final system host compiles silently (`ReferenceStep:90`). | Fixed: a field of a type declaring systems or observers is an error naming the host; other non-final classes stay accepted, since a component in another compilation may extend them. Test: `RelationErrorsTest.entityRefOnAFieldOfAHost`. |
| 4 | minor | "World unchanged" assertions in `RelationshipAddsTest` don't check the row, table or links. | Fixed: the misnamed `tables` is `entities`, and the test compares the cursor order of every labelled entity before and after (another entity sits after the one added to, so leaving and regaining its row shows), besides the walks under the live target. |
| 5 | minor | `processor-on-ecs.md` doesn't exist. | Written: [processor-on-ecs](../decisions/processor-on-ecs.md), `ChildOf` included. |
