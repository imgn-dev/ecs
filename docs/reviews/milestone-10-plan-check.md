# Milestone 10: plan check

A separate agent checked [the plan](../plans/milestone-10.md) and the revised milestone against
[the milestone](../milestones/milestone-10.md), the vision, templates.md and Milestones 5–9's plans. The revision's
three changes of meaning (spawn runs coalesce with following adds and removes; a `REMOVE` spawn with a dead target
goes straight into the table without the relationship; one cell copy per column) contradict neither the vision nor
templates.md. No blocker; every finding is folded into the plan's "Plan check amendments".

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | major | `DESTROY_SOURCE` linked a relationship to a dead target before destroying. | Never linked. |
| 2 | major | A bare spawn reused a stale copy memo. | Skips remapping and `copyAdded`. |
| 3 | minor | Coalesced spawn runs under-tested. | Equivalence tests. |
| 4 | minor | `drain()` must clear spawns. | Named. |
| 5 | minor | Null template could throw NPE before the recording ISE. | Unwrap after the check. |
| 6 | minor | `copyRow` checks masks per spawn. | Checked once at build. |
| 7 | minor | `transitionCount()` public only for a test. | Dropped. |
| 8 | minor | Order and benchmark/test details only referenced. | Spelled out. |
