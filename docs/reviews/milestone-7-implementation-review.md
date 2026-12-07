# Milestone 7: implementation review

A separate agent reviewed the runtime (2f125f1), processor (79713c9) and end-to-end tests (23eb2e3) against
[the plan](../plans/milestone-7.md) and [the milestone](../milestones/milestone-7.md). No blocker.

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | Steps 4 (benchmarks) and 5 (records) not done yet. | Pending: benchmarks run one milestone at a time after Milestone 4's. |
| 2 | minor | `$copyInChanged` (`ImplGenerator:265`) writes member by member; a throwing getter leaves a changed row unstamped. | Fixed: every member is read before any cell is written; `ComponentGenerationTest` expects that shape and `ecs-tests` writes a hand-written accessor value whose second getter throws (row unchanged, unstamped). |
| 3 | minor | `WorldImpl.cursorReturned` and `World.query` builds advance the counter without a clamp check. | Fixed: `clampIfDue()` before the build's advance and before `World.commands()` is applied; two unit tests failed before the fix. |
| 4 | minor | Clamp and advance-point unit tests weaker than specified (idle query, query last start, rejected tick from a running system, advances at `world.commands()` flush and mid-group `@Flush`). | Fixed: unit tests for an idle world query across the clamp, a query's last start clamped to F − 1, a tick rejected from a running system, and the advances at the last cursor close and at a mid-group `@Flush`. |
| 5 | minor | Filtered cursors re-read stamp columns per row (`QueryState:228`). | Fixed: a filtered cursor, and `count()`, fill a holder of stamp columns once per table and test rows from it. |
| 6 | minor | Unfiltered `Cursor.next()` tests `filtered` per call (`Cursor:75`). | Fixed: `next()` compares the row with a bound that is the table size for an unfiltered cursor and 0 for a filtered one, whose slow path tests the filters; no flag is read per call. |
