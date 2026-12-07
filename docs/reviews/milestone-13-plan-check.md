# Milestone 13: plan check

A separate agent checked [the plan](../plans/milestone-13.md) and the revised milestone against
[the milestone](../milestones/milestone-13.md), the vision, the decision records, inject's sources and Milestones
6–12's plans. Every finding is folded into the plan's "Plan check amendments".

| # | Severity | Finding | Resolution |
|---|---|---|---|
| 1 | blocker | "A host excluded by `hosts` is still constructed" contradicts vision §4.1 and the lazy `Provider<Host>`. | Never constructed; fixed in milestone and plan. |
| 2 | major | POMs miss used artifacts (`inject`, `archunit`); `dependency:analyze` fails. | Declared. |
| 3 | major | Builds guard breaks Milestone 6's one shared slot local. | Slot resolved lazily once per contribution. |
| 4–10 | minor | `LAYOUT_HASH` compile error, ordering checks after creation, wrong 7-parameter reason, null `groupType`, allow-list entries, child-JVM reason, benchmark host names. | All folded in. |
