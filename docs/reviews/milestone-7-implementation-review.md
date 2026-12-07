# Milestone 7: implementation review

A separate agent reviewed the runtime (2f125f1), processor (79713c9) and end-to-end tests (23eb2e3) against
[the plan](../plans/milestone-7.md) and [the milestone](../milestones/milestone-7.md). No blocker.

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | Steps 4 (benchmarks) and 5 (records) not done yet. | Pending: benchmarks run one milestone at a time after Milestone 4's. |
| 2 | minor | `$copyInChanged` (`ImplGenerator:265`) writes member by member; a throwing getter leaves a changed row unstamped. | Pending: read every member into locals first. |
| 3 | minor | `WorldImpl.cursorReturned` and `World.query` builds advance the counter without a clamp check. | Pending: `clampIfDue()` before each. |
| 4 | minor | Clamp and advance-point unit tests weaker than specified (idle query, query last start, rejected tick from a running system, advances at `world.commands()` flush and mid-group `@Flush`). | Pending. |
| 5 | minor | Filtered cursors re-read stamp columns per row (`QueryState:228`). | Pending: cache per table on `advance()`. |
| 6 | minor | Unfiltered `Cursor.next()` tests `filtered` per call (`Cursor:75`). | Pending: checked by the `CursorScanBenchmark` before/after ratio. |
